'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { identifier, sendTracked, handlers } = require('./tracking');
test('message IDs are stable for retries and distinct per kind/version/recipient', () => {
  assert.equal(identifier('invite', 'one', 'u'), identifier('invite', 'one', 'u'));
  for (const [kind, key, uid] of [['invite', 'two', 'u'], ['invite', 'one', 'v'], ['support_reply', 'one', 'u']])
    assert.notEqual(identifier('invite', 'one', 'u'), identifier(kind, key, uid));
  assert.match(identifier('invite', 'one', 'u'), /^p_[a-f0-9]{64}$/);
});
test('invalid inputs never send or read a database', async () => {
  await assert.rejects(sendTracked({ uid: 'u', kind: 'invalid', key: 'one' }), /INVALID_TRACKED_PUSH/);
  const service = handlers({}, {}, class extends Error {});
  await assert.rejects(service.acknowledge({}, {}));
  await assert.rejects(service.acknowledge({ messageId: identifier('invite','one','u'), stage:'received', analyticsAllowed:false }, { auth:{uid:'u'} }));
});
test('unavailable observation storage falls back to original push without trace payload or contents in logs', async () => {
  const message = { token:'SECRET',data:{type:'invite',body:'PRIVATE'} }, logs=[];
  const result = await sendTracked({ db:{collection:()=>({doc:()=>({})}),runTransaction:async()=>{throw Error('SECRET');}},
    messaging:{send:async m=>{assert.equal(m,message);return 'accepted';}},FieldValue:{},uid:'u',kind:'invite',key:'one',message,
    logger:{warn:(text,context)=>logs.push([text,context])} });
  assert.equal(result,'accepted');assert.ok(!JSON.stringify(logs).includes('SECRET'));
});
