'use strict';
const {test}=require('node:test');const assert=require('node:assert/strict');
const vm=require('node:vm');const fs=require('node:fs');const path=require('node:path');
function load(folder,helper) {
  const calls=[];
  const profile={nickname:'Synthetic',language:'bn',fcmToken:'PRIVATE_TARGET'};
  const snap=data=>({exists:!!data,data:()=>data,get:key=>data?.[key],id:'u'});
  const doc=name=>({get:async()=>snap(name.includes('/blocks/')?null:profile)});
  const db={doc,collection:()=>({doc})};
  const chain={document:()=>chain,onCreate:fn=>fn,onUpdate:fn=>fn,schedule:()=>chain,timeZone:()=>chain,onRun:fn=>fn};
  const functions={firestore:chain,pubsub:chain,logger:{info(){},warn(){},error(){}}};
  const modules={
    'firebase-functions/v1':functions,'firebase-admin/app':{getApps:()=>[{}],initializeApp(){}},
    'firebase-admin/firestore':{getFirestore:()=>db,FieldValue:{},Timestamp:{}},
    'firebase-admin/messaging':{getMessaging:()=>({send:()=>{throw Error('UNTRACKED_SEND');}})},
    'firebase-admin/database':{getDatabase:()=>({})},
    './push-observability':{sendTracked:async options=>{calls.push(options);return 'accepted';}},
    './round-robin':{},'./prize-allocation':{}
  };
  const exports={};const context={exports,module:{exports},console:{log(){},warn(){},error(){}},Date,
    require:name=>{if(!Object.hasOwn(modules,name)) throw Error('UNEXPECTED_IMPORT '+name);return modules[name];}};
  const source=folder==='send-invite-notification'?'sendInviteNotification.js':'index.js';
  vm.runInNewContext(fs.readFileSync(path.join(__dirname,'../functions',folder,source),'utf8')+
    (helper?`\nmodule.exports.helper=${helper};`:''),context);
  return {calls,exports,snap};
}
test('invite sender retains expiry/routing and uses tracked recipient/logical invitation ID',async()=>{
  const f=load('send-invite-notification');
  await f.exports.sendInviteNotification({data:()=>({from:'sender',to:'u',tournamentId:'cup'}),
    ref:{get:async()=>f.snap({status:'pending',expireAt:{toMillis:()=>Date.now()+300000}})}},{params:{inviteId:'inv'}});
  assert.equal(f.calls.length,1);const call=f.calls[0];
  assert.equal(call.uid,'u');assert.equal(call.kind,'invite');assert.equal(call.key,'inv');assert.equal(call.tournamentId,'cup');
  assert.equal(call.message.data.inviteId,'inv');assert.ok(call.message.android.ttl>0);assert.ok(call.message.android.ttl<=180000);
});
test('tournament start sender retains localized data-only payload and tracks each participant',async()=>{
  const f=load('start-tournament','sendNotificationsToParticipants');
  await f.exports.helper({id:'cup',collection:()=>({get:async()=>({empty:false,docs:[{id:'u'}]})})},'Synthetic Cup');
  assert.equal(f.calls.length,1);const call=f.calls[0];assert.equal(call.kind,'tournament_started');assert.equal(call.uid,'u');assert.equal(call.key,'cup');
  assert.equal(call.message.data.tournamentId,'cup');assert.equal(call.message.notification,undefined);
});
test('winner helper retains business route and delegates only notification to shared tracking',async()=>{
  const f=load('on-tournament-complete','notifyWinner');await f.exports.helper('u','cup','Synthetic Cup');
  assert.equal(f.calls.length,1);const call=f.calls[0];assert.equal(call.kind,'tournament_winner');assert.equal(call.uid,'u');assert.equal(call.key,'cup');assert.equal(call.message.data.type,'tournament_winner');
});
test('packaged functions receive canonical tracking implementation after any wildcard copy',()=>{
  for(const name of ['send_invite_notification','start_tournament','support_tickets','on_tournament_complete']) {
    const yaml=fs.readFileSync(path.join(__dirname,'../../gcp/cloud-build/deploy_'+name+'.yaml'),'utf8');
    const canonical=yaml.indexOf('cp /workspace/soccer/firebase/push-observability/tracking.js');assert.ok(canonical>=0,name);
    const glob=yaml.indexOf('/*.js');if(glob>=0) assert.ok(glob<canonical,'canonical module must override development wrapper');
  }
});
