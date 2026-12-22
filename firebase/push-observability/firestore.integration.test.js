'use strict';
const { test, before, beforeEach, after } = require('node:test');
const assert = require('node:assert/strict');
const req = require('node:module').createRequire(require('node:path').resolve(__dirname, '../functions/push-observability/package.json'));
const { initializeApp, deleteApp } = req('firebase-admin/app');
const { getFirestore, FieldValue } = req('firebase-admin/firestore');
const { sendTracked, handlers, identifier, RETENTION_MS } = require('./tracking');
if (!/^127\.0\.0\.1:\d+$/.test(process.env.FIRESTORE_EMULATOR_HOST || '')) throw Error('LOCAL_EMULATOR_REQUIRED');
const projectId='demo-soccer-push-observability';let app,db,at,sends,service;
class HttpsError extends Error { constructor(code,message){super(message);this.code=code;} }
const stamp=()=>Date.parse('2026-12-21T12:00:00Z');
before(()=>{app=initializeApp({projectId},'push-observability-test');db=getFirestore(app);});
beforeEach(async()=>{
  const r=await fetch(`http://${process.env.FIRESTORE_EMULATOR_HOST}/emulator/v1/projects/${projectId}/databases/(default)/documents`,{method:'DELETE'});assert.ok(r.ok);
  await db.doc('users/u').set({nickname:'Synthetic'});at=stamp();sends=[];service=handlers(db,FieldValue,HttpsError,()=>at);
});
after(async()=>{await db.terminate();await deleteApp(app);});
const send=(overrides={})=>sendTracked({db,FieldValue,uid:'u',kind:'invite',key:'one',tournamentId:'cup',
  messaging:{send:async m=>{sends.push(m);return 'projects/demo/messages/one';}},
  message:{fid:'SECRET_TARGET',data:{type:'invite',body:'PRIVATE_MESSAGE'},android:{priority:'high',ttl:300000}},now:()=>at,...overrides});
const ack=(stage='received',extra={},uid='u')=>service.acknowledge({messageId:identifier('invite','one','u'),stage,
  permission:'enabled',channel:'enabled',analyticsAllowed:true,...extra},{auth:{uid}});
const record=async()=> (await db.doc('pushDeliveries/'+identifier('invite','one','u')).get()).data();
test('FCM acceptance records send metadata and stable payload ID, never message text or registration',async()=>{
  await send();const d=await record();assert.equal(d.attemptCount,1);assert.ok(d.fcmAcceptedAt);
  assert.equal(d.userId,'u');assert.equal(d.tournamentId,'cup');assert.equal(sends[0].data.pushKind,'invite');
  assert.equal(sends[0].data.pushMessageId,identifier('invite','one','u'));
  assert.equal(d.clientReceipt,undefined);assert.equal(d.clientTap,undefined);
  for(const secret of ['SECRET_TARGET','PRIVATE_MESSAGE']) assert.ok(!JSON.stringify(d).includes(secret));
});

test('Firestore rules deny direct client reads and writes even for the intended authenticated recipient',async()=>{
  await send();
  const endpoint=`http://${process.env.FIRESTORE_EMULATOR_HOST}/v1/projects/${projectId}/databases/(default)/documents/pushDeliveries/${identifier('invite','one','u')}`;
  // Emulator-only unsigned identity; never sent to any cloud service.
  const encode=value=>Buffer.from(JSON.stringify(value)).toString('base64url');
  const token=encode({alg:'none',typ:'JWT'})+'.'+encode({sub:'u',user_id:'u',aud:projectId,
    iss:`https://securetoken.google.com/${projectId}`,iat:Math.floor(Date.now()/1000),exp:Math.floor(Date.now()/1000)+3600})+'.';
  for(const headers of [{},{Authorization:'Bearer '+token}]) {
    assert.equal((await fetch(endpoint,{headers})).status,403);
    assert.equal((await fetch(endpoint,{method:'PATCH',headers:{...headers,'Content-Type':'application/json'},
      body:JSON.stringify({fields:{clientTap:{stringValue:'forged'}}})})).status,403);
  }
});
test('receipt and tap are independent idempotent observations and do not imply reading',async()=>{
  await send();assert.deepEqual(await ack('tapped'),{ok:true,duplicate:false});
  assert.equal((await record()).clientReceipt,undefined);
  await ack();assert.equal((await ack()).duplicate,true);
  const d=await record();assert.ok(d.clientReceipt.observedAt);assert.ok(d.clientTap.observedAt);
  assert.equal(d.read,undefined);assert.equal(d.clientReceipt.acknowledgedAfterExpiry,false);
});
test('another account, signed-out client, deleted profile and denied consent cannot acknowledge',async()=>{
  await send();await assert.rejects(ack('received',{},'other'),e=>e.code==='permission-denied');
  await assert.rejects(service.acknowledge({},{}),e=>e.code==='unauthenticated');
  await assert.rejects(ack('received',{analyticsAllowed:false}),e=>e.code==='invalid-argument');
  await db.doc('users/u').update({accountDeleted:true});await assert.rejects(ack(),e=>e.code==='permission-denied');
  assert.equal((await record()).clientReceipt,undefined);
});
test('strict schema rejects contents, identifiers, display claims and unsupported stages',async()=>{
  await send();for(const extra of [{body:'private'},{uid:'u'},{token:'secret'},{stage:'read'},
    {stage:'displayed'},{permission:'granted'},{channel:'invented'},{messageId:'forged'}])
    await assert.rejects(ack('received',extra),e=>e.code==='invalid-argument');
});
test('duplicates and concurrent acknowledgments preserve first timestamp',async()=>{
  await send();const outcomes=await Promise.all([ack(),ack(),ack()]);
  assert.equal(outcomes.filter(o=>!o.duplicate).length,1);const first=(await record()).clientReceipt.observedAt.toMillis();
  at+=1000;await ack();assert.equal((await record()).clientReceipt.observedAt.toMillis(),first);
});
test('disabled notifications still allow receipt observation without claiming display or tap',async()=>{
  await send();await ack('received',{permission:'disabled',channel:'disabled'});
  assert.equal((await record()).clientReceipt.permission,'disabled');assert.equal((await record()).clientTap,undefined);
});
test('late/offline receipt is distinct from expiry and cannot revive expired invitation',async()=>{
  await send();at+=600000;await ack();assert.equal((await record()).clientReceipt.acknowledgedAfterExpiry,true);
  assert.equal((await db.collection('invitations').get()).size,0);
});
test('unknown expiry remains unknown when caller supplies no TTL',async()=>{
  await send({message:{token:'secret',data:{type:'invite'}}});await ack();assert.equal((await record()).validUntil,null);
  assert.equal((await record()).clientReceipt.acknowledgedAfterExpiry,null);
});
test('expired retention rejects acknowledgments and cleanup removes only expired records',async()=>{
  await send();at+=RETENTION_MS+1;await assert.rejects(ack(),e=>e.code==='failed-precondition');
  assert.equal((await service.cleanup()).deleted,1);assert.equal((await service.cleanup()).deleted,0);
});
test('transient send failure records controlled code, releases lease and preserves delivery error handling',async()=>{
  await assert.rejects(send({messaging:{send:async()=>{throw Object.assign(Error('SECRET_TARGET'),{code:'messaging/server-unavailable'});}}}));
  let d=await record();assert.equal(d.lastErrorCode,'messaging/server-unavailable');assert.equal(d.leaseUntil,0);
  assert.equal(d.fcmAcceptedAt,undefined);assert.ok(!JSON.stringify(d).includes('SECRET_TARGET'));
  await send();d=await record();assert.equal(d.attemptCount,2);assert.ok(d.fcmAcceptedAt);
});
test('retry after accepted send does not resubmit FCM',async()=>{
  await send();await send();assert.equal(sends.length,1);assert.equal((await record()).attemptCount,1);
});
test('concurrent sends claim one lease; client dedup remains required for uncertain acceptance',async()=>{
  await Promise.allSettled([send(),send()]);assert.equal(sends.length,1);
});
