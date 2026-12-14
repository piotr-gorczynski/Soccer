const test = require("node:test");
const assert = require("node:assert/strict");
const { projectTournament, findPromotion, projectGlobalTournament, findGlobalPromotion } = require("./promotion");
const now=1_000_000;
test("Global projection contains no cash claims or private data", () => {
  const data=tournament({visibleInFlavours:["global"],prizePool:{enabled:false},privateEmail:"private"});
  const offer=projectGlobalTournament("cup",data,now);
  assert.equal(offer.market,"global");assert.equal(offer.name,"Kickoff Cup");
  assert.deepEqual(Object.keys(offer).sort(),["id","market","name","registrationDeadlineMillis","regulationId"].sort());
  assert.ok(!JSON.stringify(offer).includes("private"));
  assert.ok(projectGlobalTournament("cup",{...data,visibleInFlavours:undefined},now));
});
test("Global hides BD-only, cash, full, expired and non-registering tournaments", () => {
  const data=tournament({visibleInFlavours:["global"],prizePool:{enabled:false}});
  for(const change of [{visibleInFlavours:["bangladesh"]},{prizePool:{enabled:true}},
    {participantsCount:20},{registrationDeadline:{toMillis:()=>now}},{status:"running"},{regulation:"bad/path"}])
    assert.equal(projectGlobalTournament("cup",{...data,...change},now),null);
});
test("Global loader selects earliest open Global tournament without reading players", async () => {
  const data=tournament({visibleInFlavours:["global"],prizePool:{enabled:false}});
  const db={collection:name=>{assert.equal(name,"tournaments");return {where:(...args)=>{
    assert.deepEqual(args,["status","==","registering"]);return {get:async()=>({docs:[
      {id:"later",data:()=>({...data,registrationDeadline:{toMillis:()=>now+5000}})},
      {id:"first",data:()=>data},{id:"bd",data:()=>tournament()}]})};
  }}}};
  assert.deepEqual((await findGlobalPromotion(db,now)).map(t=>t.id),["first","later"]);
});
test("public endpoint partitions cache by controlled market and keeps BD default", async () => {
  const vm=require("node:vm"),fs=require("node:fs");
  let bdCalls=0,globalCalls=0;
  const context={exports:{},Date,require:name=>{
    if(name==="firebase-functions/v2/https")return {onCall:(_,handler)=>handler,HttpsError:Error};
    if(name==="firebase-admin/app")return {initializeApp:()=>{}};
    if(name==="firebase-admin/firestore")return {getFirestore:()=>({})};
    if(name==="./promotion")return {
      findPromotion:async()=>{bdCalls++;return [{id:"bd",registrationDeadlineMillis:Date.now()+60000}]},
      findGlobalPromotion:async()=>{globalCalls++;return [{id:"global",registrationDeadlineMillis:Date.now()+60000}]}
    };
    throw Error("unexpected dependency");
  }};
  vm.runInNewContext(fs.readFileSync(require.resolve("./index"),"utf8"),context);
  const handler=context.exports.getBangladeshTournamentPromotion;
  const [global,bd]=await Promise.all([handler({data:{market:"global"}}),handler({data:{}})]);
  assert.equal(global.tournament.id,"global");assert.equal(bd.tournament.id,"bd");
  assert.equal((await handler({data:{market:"unsupported"}})).tournament.id,"bd");
  assert.equal((await handler({data:{market:"global"}})).tournament.id,"global");
  assert.equal(bdCalls,1);assert.equal(globalCalls,1);
});
function tournament(changes={}) {
  return { name:"Kickoff Cup", status:"registering", visibleInFlavours:["bangladesh"],
    maxParticipants:20, participantsCount:1, registrationDeadline:{toMillis:()=>now+1000},
    regulation:"rules", prizePool:{enabled:true,currency:"BDT",awards:[{place:1,amount:1000}]}, ...changes };
}
test("public projection contains only allowlisted tournament metadata", () => {
  const value=projectTournament("cup",tournament({email:"private",participants:["private"],wallet:"private"}),now);
  assert.deepEqual(Object.keys(value).sort(),["id","name","regulationId","firstPrize","currency","registrationDeadlineMillis"].sort());
  assert.equal(value.firstPrize,1000);
  assert.ok(!JSON.stringify(value).includes("private"));
});
test("amount is derived from first-place award, not total pool or a constant", () => {
  const value=projectTournament("cup",tournament({prizePool:{enabled:true,currency:"BDT",totalAmount:9000,awards:[{place:2,amount:1000},{place:1,amount:2300}]}}),now);
  assert.equal(value.firstPrize,2300);
});
test("expired, full, ended, missing or Global-only offers are hidden", () => {
  for(const change of [{status:"running"},{status:"ended"},{visibleInFlavours:["global"]},
    {registrationDeadline:{toMillis:()=>now}},{registrationDeadline:null},{participantsCount:20},
    {participantsCount:-1},{maxParticipants:0},{regulation:"bad/path"},{name:""}]) {
    assert.equal(projectTournament("cup",tournament(change),now),null);
  }
});
test("no cash prize, invalid currency and missing first-place award cannot advertise cash", () => {
  for(const pool of [null,{enabled:false,currency:"BDT",awards:[{place:1,amount:1000}]},
    {enabled:true,currency:"USD",awards:[{place:1,amount:1000}]},
    {enabled:true,currency:"BDT",awards:[{place:2,amount:1000}]},
    {enabled:true,currency:"BDT",awards:[{place:1,amount:0}]}]) {
    assert.equal(projectTournament("cup",tournament({prizePool:pool}),now),null);
  }
});
test("all eligible tournaments are returned in deadline order and invalid regulation is skipped", async () => {
  const docs=[{id:"later",data:()=>tournament({regulation:"good",registrationDeadline:{toMillis:()=>now+3000}})},
    {id:"earlier",data:()=>tournament({regulation:"invalid"})},
    {id:"first",data:()=>tournament({regulation:"good",registrationDeadline:{toMillis:()=>now+2000}})}];
  const db={collection:name=>name==="tournaments" ? {where:(field,op,value)=>{
    assert.deepEqual([field,op,value],["visibleInFlavours","array-contains","bangladesh"]);
    return {get:async()=>({docs})};
  }} : {doc:id=>({get:async()=>({data:()=>({status:"active",market:id==="good"?"BD":"US",minimumAge:18,prizeRules:{cashPrizesEnabled:true}})})})}};
  assert.deepEqual((await findPromotion(db,now)).map(t=>t.id),["first","later"]);
});
test("empty collection returns no promotion", async () => {
  const db={collection:()=>({where:()=>({get:async()=>({docs:[]})})})};
  assert.deepEqual(await findPromotion(db,now),[]);
});

test("payout projection returns only configured supported identifiers without changing eligibility", async () => {
  for (const [configured, expected] of [
    [["bkash"], ["bkash"]],
    [["rocket", "bkash", "rocket", "nagad", { account: "private" }], ["rocket", "bkash"]],
    [["nagad"], []],
    [undefined, []]
  ]) {
    const db = { collection: name => name === "tournaments"
      ? { where: () => ({ get: async () => ({ docs: [{ id: "cup", data: tournament }] }) }) }
      : { doc: () => ({ get: async () => ({ data: () => ({
        status: "active", market: "BD", minimumAge: 18,
        prizeRules: { cashPrizesEnabled: true, payoutMethods: configured, wallet: "private" }
      }) }) }) } };
    assert.deepEqual(await findPromotion(db, now), [{
      ...projectTournament("cup", tournament(), now), minimumAge: 18, payoutMethods: expected
    }]);
  }
});
