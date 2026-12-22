'use strict';
const {test}=require('node:test');const assert=require('node:assert/strict');
const {parse,summarize,report}=require('./report');
const date=n=>({toMillis:()=>n,toDate:()=>new Date(n)});
test('report validates environment, bounded limits and one safe filter',()=>{
  assert.equal(parse(['dev','--limit','10','--tournament-id','cup']).limit,10);
  for(const args of [[],['stage'],['prod','--limit','501'],['dev','--token','secret'],['dev','--uid','../u'],['dev','--uid','u','--tournament-id','cup']]) assert.throws(()=>parse(args));
});
test('per-message and aggregate distinguish unknown, FCM acceptance, receipt and tap without content or identities',()=>{
  const records=[{id:'one',data:{userId:'PRIVATE_UID',token:'SECRET',body:'PRIVATE_BODY',deleteAfter:date(300),fcmAcceptedAt:date(100),attemptCount:1}},
    {id:'two',data:{deleteAfter:date(300),fcmAcceptedAt:date(100),clientTap:{observedAt:date(110)}}},
    {id:'three',data:{deleteAfter:date(300),lastErrorCode:'messaging/server-unavailable',clientReceipt:{observedAt:date(120),permission:'disabled'}}},
    {id:'expired',data:{deleteAfter:date(150)}}];
  const result=summarize(records,200);
  assert.deepEqual(result.aggregate,{messages:3,fcmAccepted:2,fcmNotConfirmed:1,fcmErrorsRecorded:1,receiptObserved:1,receiptUnknown:2,tapObserved:1,tapUnknown:2});
  assert.equal(result.messages[1].clientReceipt,'unknown');
  for(const secret of ['PRIVATE_UID','SECRET','PRIVATE_BODY','expired']) assert(!JSON.stringify(result).includes(secret));
});
test('read-only report exposes truncation, explicit environment and no unbounded queries',async()=>{
  let limit;
  const query={orderBy:()=>query,limit:n=>{limit=n;return query;},
    get:async()=>({docs:[1,2].map(n=>({id:String(n),data:()=>({deleteAfter:date(300)})}))})};
  const db={collection:name=>{assert.equal(name,'pushDeliveries');return query;}};
  const result=await report(db,parse(['dev','--limit','1']),200);
  assert.equal(limit,2);assert.equal(result.truncated,true);assert.equal(result.project,'soccer-dev-1744877837');assert.equal(result.messages.length,1);
});
