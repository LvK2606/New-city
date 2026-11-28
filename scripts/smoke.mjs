import {chromium} from 'playwright';
import {spawn} from 'node:child_process';
import {mkdir} from 'node:fs/promises';
import assert from 'node:assert/strict';
const server=spawn('python3',['-m','http.server','8080','--bind','127.0.0.1','--directory','dist']);
let browser;
try{
  await mkdir('artifacts',{recursive:true});
  browser=await chromium.launch({args:['--enable-webgl','--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  const page=await browser.newPage({viewport:{width:1280,height:800}});
  const errors=[];page.on('pageerror',e=>errors.push(String(e)));
  await page.goto('http://127.0.0.1:8080',{waitUntil:'domcontentloaded',timeout:60000});
  await page.waitForFunction(()=>window.__cityReady===true,{},{timeout:120000});
  await page.locator('#step').click();
  const result=await page.evaluate(()=>{
    const a=window.__cityApi;
    const s=JSON.parse(a.Start());const before=JSON.parse(a.Stats());
    const road=a.Road(s.x,s.z,s.x+3,s.z,0);
    const after=JSON.parse(a.Stats());
    const snapshot=a.Save();const restore=a.Load(snapshot);
    return {road,restore,before,after,now:JSON.parse(a.Stats())};
  });
  assert.equal(result.road,true);assert.equal(result.restore,true);
  assert.ok(result.after.money<result.before.money);
  assert.equal(result.after.money,result.now.money);assert.ok(result.now.tick>=1);
  await page.screenshot({path:'artifacts/desktop.png'});
  await page.setViewportSize({width:390,height:844});
  await page.screenshot({path:'artifacts/mobile-viewport.png'});
  assert.deepEqual(errors,[]);
  console.log(JSON.stringify(result));
}finally{await browser?.close();server.kill();}
