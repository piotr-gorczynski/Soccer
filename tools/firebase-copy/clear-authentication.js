'use strict';

/** Environment cloning is not an account-deletion request. Batch deletion
 * intentionally avoids Auth onDelete triggers that would tombstone copied data.
 * Never fall back to deleteUser(). Stop the copy on any partial failure.
 */
async function clearAuthenticationUsers(targetAuth) {
  let deleted = 0;
  for (;;) {
    const page = await require('./progress').operation('Auth list destination users', () => targetAuth.listUsers(1000));
    if (page.users.length === 0) return { deleted, failed: 0 };
    const uids = page.users.map(user => user.uid);
    const result = await require('./progress').operation('Auth batch delete destination users', () => targetAuth.deleteUsers(uids));
    if (result.failureCount !== 0 || result.successCount !== uids.length) {
      throw new Error('Auth clone cleanup incomplete; copy stopped before importing data.');
    }
    deleted += result.successCount;
  }
}

module.exports = { clearAuthenticationUsers };
