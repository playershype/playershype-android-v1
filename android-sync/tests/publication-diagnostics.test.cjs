const {test}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const vm=require('node:vm');
const path=require('node:path');
const source=fs.readFileSync(path.join(__dirname,'../assets/publication-diagnostics.js'),'utf8');
test('Admin diagnostics are manual, read-only and render with textContent',async()=>{
 const calls=[], handlers={}, output={textContent:''};
 const buttons=[{disabled:false},{disabled:false}];
 const ctx={document:{getElementById(id){
  if(id==='publicationDiagnostics')return {querySelectorAll:()=>buttons};
  if(id==='publicationDiagnosticsOutput')return output;
  return {addEventListener:(name,fn)=>handlers[id]=fn};
 }},HypeAndroid:{async request(action){calls.push(action);return JSON.stringify({
  lastAttempt:{stage:'CONFIRM_REF',state:'CONFIRMATION_PENDING',target:'both',elapsedMs:1000,packageBytes:1048576},
  ...(action==='publisherReadback'?{readback:{dashboard:{state:'REVISION_MATCH',revision:'pub-demo'},app:{state:'READ_FAILED'},relationship:'READ_INCOMPLETE',checkedAt:'now',durationMs:100}}:{})
 })}}};
 ctx.window=ctx;
 vm.runInNewContext(source,ctx);
 assert.deepEqual(calls,[]);
 await handlers.publicationDiagnosticsLocal();
 assert.deepEqual(calls,['publisherDiagnostics']);
 assert.match(output.textContent,/Confirmación pendiente/);
 await handlers.publicationDiagnosticsRemote();
 assert.deepEqual(calls,['publisherDiagnostics','publisherReadback']);
 assert.match(output.textContent,/Lectura incompleta/);
 assert.match(output.textContent,/no confirma GitHub Pages/);
 assert.ok(buttons.every(x=>!x.disabled));
});
test('Public surface does not register any handler',()=>{
 vm.runInNewContext(source,{document:{getElementById:()=>null}});
});
