const fs=require('node:fs');
(async()=>{
 const targets=await(await fetch('http://127.0.0.1:9234/json')).json();
 const page=targets.find(p=>p.url.endsWith('/PROVADOR.html'));
 if(!page)throw new Error('Provador não aberto');
 const socket=new WebSocket(page.webSocketDebuggerUrl);await new Promise(resolve=>socket.addEventListener('open',resolve,{once:true}));
 let sequence=0;const pending=new Map();
 socket.addEventListener('message',event=>{const response=JSON.parse(event.data);if(response.id&&pending.has(response.id)){pending.get(response.id)(response);pending.delete(response.id)}});
 const call=(method,params={})=>new Promise(resolve=>{const id=++sequence;pending.set(id,resolve);socket.send(JSON.stringify({id,method,params}))});
 const result=await call('Runtime.evaluate',{awaitPromise:true,returnByValue:true,expression:`(async()=>{
  const counts={hair:hair.options.length-1,clothing:clothing.options.length-1};const errors=[];let compositions=0;
  for(const base of ['male','female']){model.value=base;
   for(const id of Array.from(hair.options).map(o=>o.value)){hair.value=id;clothing.value='rea_c001';await render();compositions++;if(!status.textContent.startsWith('Encaixe'))errors.push({base,id,status:status.textContent})}
   hair.value='rea_h013';for(const id of Array.from(clothing.options).map(o=>o.value)){clothing.value=id;await render();compositions++;if(!status.textContent.startsWith('Encaixe'))errors.push({base,id,status:status.textContent})}
  }
  model.value='spirit';await render();const spiritDisabled=hair.disabled&&clothing.disabled;
  model.value='female';hair.value='rea_h013';clothing.value='rea_c001';guide.checked=true;await render();
  return {counts,compositions,errors,spiritDisabled,status:status.textContent};
 })()`});
 if(result.result.exceptionDetails)throw new Error(JSON.stringify(result.result.exceptionDetails));
 const value=result.result.result.value;
 fs.writeFileSync('build/rea-characters/browser-check.json',JSON.stringify(value,null,2));console.log(JSON.stringify(value));
 const shot=await call('Page.captureScreenshot',{format:'png',captureBeyondViewport:true});
 fs.writeFileSync('build/rea-characters/fitting-interactive.png',Buffer.from(shot.result.data,'base64'));
 await call('Browser.close');socket.close();
 if(value.errors.length||!value.spiritDisabled||value.counts.hair!==88||value.counts.clothing!==83)process.exitCode=1;
})().catch(error=>{console.error(error);process.exitCode=1});
