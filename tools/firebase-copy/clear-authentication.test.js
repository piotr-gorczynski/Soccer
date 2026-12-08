const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

for (const script of ['copy-prod-to-test', 'copy-test-to-dev']) {
  const { clearAuthenticationUsers } = require(`../${script}/${script}`);

  test(`${script}: deletes multiple pages without individual deletion events`, async () => {
    const accounts = new Map(Array.from({ length: 2005 }, (_, i) => [`u${i}`, {}]));
    const profiles = new Map(accounts);
    let batchCalls = 0;
    const auth = {
      listUsers: async limit => ({ users: [...accounts.keys()].slice(0, limit).map(uid => ({ uid })) }),
      deleteUser: async uid => { profiles.set(uid, { accountDeleted: true }); assert.fail('onDelete must not fire'); },
      deleteUsers: async uids => {
        assert.ok(uids.length <= 1000);
        batchCalls++;
        uids.forEach(uid => accounts.delete(uid));
        return { successCount: uids.length, failureCount: 0, errors: [] };
      },
    };
    assert.deepEqual(await clearAuthenticationUsers(auth), { deleted: 2005, failed: 0 });
    assert.equal(batchCalls, 3);
    assert.equal(accounts.size, 0);
    assert.ok([...profiles.values()].every(value => !value.accountDeleted));
  });

  test(`${script}: empty Auth performs no deletion`, async () => {
    assert.deepEqual(await clearAuthenticationUsers({ listUsers: async () => ({ users: [] }) }),
      { deleted: 0, failed: 0 });
  });

  test(`${script}: partial failure stops without retrying individual deletion`, async () => {
    let reads = 0;
    await assert.rejects(clearAuthenticationUsers({
      listUsers: async () => { reads++; return { users: [{ uid: 'a' }, { uid: 'b' }] }; },
      deleteUsers: async () => ({ successCount: 1, failureCount: 1 }),
      deleteUser: async () => assert.fail('unsafe fallback'),
    }), /cleanup incomplete/);
    assert.equal(reads, 1);
  });

  test(`${script}: SDK failure propagates and aborts copy`, async () => {
    await assert.rejects(clearAuthenticationUsers({
      listUsers: async () => ({ users: [{ uid: 'a' }] }),
      deleteUsers: async () => { throw new Error('test-unavailable'); },
    }), /test-unavailable/);
  });

  test(`${script}: main clears Auth before Firestore and respects dry-run`, () => {
    const source = fs.readFileSync(path.join(__dirname, '..', script, `${script}.js`), 'utf8');
    const main = source.slice(source.indexOf('async function main()'));
    assert.match(main, /if \(\(clearTarget \|\| clearDatabase\) && !dryRun\)/);
    assert.ok(main.indexOf('await clearAuthenticationUsers(') < main.indexOf('await clearEntireFirestoreDatabase('));
    assert.equal((main.match(/await clearAuthenticationUsers\(/g) || []).length, 1);
  });
}
