'use strict';
// Read-only, bounded administrator report. Never calls messaging or writes documents.
const PROJECTS = { dev:'soccer-dev-1744877837', test:'soccer-test-1753740291', prod:'soccer-prod-1754048346' };
function parse(argv) {
  const [environment,...args]=argv;
  if (!PROJECTS[environment] || args.length%2) throw Error('INVALID_ARGUMENTS');
  const options={environment,limit:100};
  for(let n=0;n<args.length;n+=2) {
    const key={'--uid':'uid','--tournament-id':'tournamentId','--message-id':'messageId','--limit':'limit'}[args[n]];
    if(!key || Object.hasOwn(options,key) && key!=='limit') throw Error('INVALID_ARGUMENTS');
    options[key]=args[n+1];
  }
  options.limit=Number(options.limit);
  if(!Number.isInteger(options.limit) || options.limit<1 || options.limit>500) throw Error('INVALID_LIMIT');
  for(const key of ['uid','tournamentId']) if(options[key] && !/^[A-Za-z0-9_-]{1,128}$/.test(options[key])) throw Error('INVALID_FILTER');
  if(options.messageId && !/^p_[a-f0-9]{64}$/.test(options.messageId)) throw Error('INVALID_MESSAGE_ID');
  if([options.uid,options.tournamentId,options.messageId].filter(Boolean).length>1) throw Error('ONE_FILTER_ONLY');
  return options;
}
const iso = value => value?.toDate?.().toISOString() || null;
function summarize(documents,now=Date.now()) {
  const rows=documents.filter(d=>d.data.deleteAfter?.toMillis?.()>now).map(({id,data:d})=>({
    messageId:id,kind:d.kind,tournamentId:d.tournamentId || null,
    createdAt:iso(d.createdAt),lastAttemptAt:iso(d.lastAttemptAt),attempts:d.attemptCount || 0,
    fcmAccepted:!!d.fcmAcceptedAt,fcmAcceptedAt:iso(d.fcmAcceptedAt),lastErrorCode:d.lastErrorCode || null,
    clientReceipt:d.clientReceipt ? { acknowledgedAt:iso(d.clientReceipt.observedAt),permission:d.clientReceipt.permission,
      channel:d.clientReceipt.channel,acknowledgedAfterExpiry:d.clientReceipt.acknowledgedAfterExpiry } : 'unknown',
    clientTap:d.clientTap ? { acknowledgedAt:iso(d.clientTap.observedAt),permission:d.clientTap.permission,
      channel:d.clientTap.channel,acknowledgedAfterExpiry:d.clientTap.acknowledgedAfterExpiry } : 'unknown'
  }));
  const count=fn=>rows.filter(fn).length;
  return { scope:'bounded retained-record sample; not an installation-wide delivery rate',
    aggregate:{messages:rows.length,fcmAccepted:count(d=>d.fcmAccepted),
      fcmNotConfirmed:count(d=>!d.fcmAccepted),fcmErrorsRecorded:count(d=>!!d.lastErrorCode),
      receiptObserved:count(d=>d.clientReceipt!=='unknown'),receiptUnknown:count(d=>d.clientReceipt==='unknown'),
      tapObserved:count(d=>d.clientTap!=='unknown'),tapUnknown:count(d=>d.clientTap==='unknown')},messages:rows };
}
async function report(db,options,now=Date.now()) {
  let docs;
  if(options.messageId) { const doc=await db.doc('pushDeliveries/'+options.messageId).get();docs=doc.exists?[doc]:[]; }
  else {
    let query=db.collection('pushDeliveries');
    if(options.uid) query=query.where('userId','==',options.uid);
    else if(options.tournamentId) query=query.where('tournamentId','==',options.tournamentId);
    // Single-field queries require no new composite index. Natural document order is explicit.
    docs=(await query.orderBy('__name__').limit(options.limit+1).get()).docs;
  }
  return { environment:options.environment,project:PROJECTS[options.environment],
    truncated:docs.length>options.limit,limit:options.limit,order:'document ID',
    ...summarize(docs.slice(0,options.limit).map(d=>({id:d.id,data:d.data()})),now) };
}
async function main() {
  const options=parse(process.argv.slice(2));
  const {initializeApp,applicationDefault,deleteApp}=require('firebase-admin/app');
  const {getFirestore}=require('firebase-admin/firestore');
  const app=initializeApp({credential:applicationDefault(),projectId:PROJECTS[options.environment]});
  try { console.log(JSON.stringify(await report(getFirestore(app),options),null,2)); }
  finally {await deleteApp(app);}
}
if(require.main===module) main().catch(error=>{console.error(/^[A-Z_]+$/.test(error.message)?error.message:'REPORT_READ_FAILED');process.exitCode=1;});
module.exports={parse,summarize,report};
