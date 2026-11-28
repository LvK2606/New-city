import {dotnet} from './_framework/dotnet.js';
import * as T from 'three';
import {OrbitControls} from './vendor/OrbitControls.js';
const $=id=>document.getElementById(id);
const msg=s=>$('notice').textContent=s;
try {
const runtime=await dotnet.withDiagnosticTracing(false).create();
const exp=await runtime.getAssemblyExports(runtime.getConfig().mainAssemblyName);
const api=exp.BrowserCity;
await runtime.runMain();
const scene=new T.Scene();scene.background=new T.Color(0xa9cddd);scene.fog=new T.FogExp2(0xa9cddd,.004);
const renderer=new T.WebGLRenderer({antialias:true,powerPreference:'high-performance'});
renderer.setPixelRatio(Math.min(devicePixelRatio,1.5));renderer.shadowMap.enabled=true;renderer.shadowMap.type=T.PCFSoftShadowMap;
renderer.setSize(innerWidth,innerHeight);$('world').append(renderer.domElement);
const camera=new T.PerspectiveCamera(48,innerWidth/innerHeight,.2,1200);
const controls=new OrbitControls(camera,renderer.domElement);controls.enableDamping=true;controls.maxPolarAngle=Math.PI*.46;controls.minDistance=12;controls.maxDistance=200;
controls.target.set(0,0,0);camera.position.set(45,50,65);
scene.add(new T.HemisphereLight(0xe4f5ff,0x66775a,2.1));
const sun=new T.DirectionalLight(0xffecd2,2.7);sun.position.set(45,80,25);sun.castShadow=true;sun.shadow.mapSize.set(1024,1024);Object.assign(sun.shadow.camera,{left:-65,right:65,top:65,bottom:-65,near:1,far:220});scene.add(sun,sun.target);
const ground=new T.Group();scene.add(ground);
const mat=(color,more={})=>new T.MeshStandardMaterial({color,roughness:.8,...more});
const soil=mat(0x78a666,{vertexColors:true});soil.color.set(0xffffff);
const water=mat(0x397f9e,{roughness:.32,metalness:.12});
const roadmat=mat(0x414a50),lineMat=mat(0xd8d5ac),lotmat=mat(0xaaa99a);
const walls=[null,null,mat(0xd8bd96),mat(0x9ac3ce),mat(0xbb9a82),mat(0x9a9d98),mat(0xe9c09a),mat(0xd2d8d3)];
const roof=mat(0x536576),glass=mat(0x315364,{roughness:.35}),green=mat(0x4d8755),trunk=mat(0x785d42);
const cube=new T.BoxGeometry(1,1,1),cone=new T.ConeGeometry(1,1,4),treegeo=new T.IcosahedronGeometry(1,0);
const dummy=new T.Object3D(),batches=new Map();
let start,center,tiles=new Map(),pending=null,running=false,lastTick=0;
function add(geo,material,x,y,z,sx,sy,sz,rotation=0){const key=geo.uuid+material.uuid;let a=batches.get(key);if(!a)batches.set(key,a={geo,material,items:[]});a.items.push([x,y,z,sx,sy,sz,rotation]);}
function clear(){for(const o of [...ground.children]){ground.remove(o);if(o.isInstancedMesh)o.dispose();else o.geometry.dispose();}batches.clear();}
function hash(x,z){let n=Math.imul(x,374761393)^Math.imul(z,668265263);return ((n^(n>>>13))>>>0)/4294967296;}
function refresh(){clear();const rows=JSON.parse(api.View(center.x,center.z,32));tiles=new Map(rows.map(r=>[r[0]*512+r[1],r]));
const pos=[],colors=[],indices=[];const c=new T.Color();
for(const r of rows){const [x,z,land,y,type,model,level,height,roadType,sw,se,nw,ne]=r;const px=x*4,pz=z*4;
 if(!land){add(cube,water,px+2,-.25,pz+2,4,.2,4);continue;}
 const off=pos.length/3;pos.push(px,sw,pz,px+4,se,pz,px,nw,pz+4,px+4,ne,pz+4);indices.push(off,off+2,off+1,off+1,off+2,off+3);
 c.setHSL(.25+hash(x,z)*.035,.27,.39+hash(z,x)*.12);for(let i=0;i<4;i++)colors.push(c.r,c.g,c.b);
 if(type===1){let ew=[-1,1].some(dx=>tiles.get((x+dx)*512+z)?.[4]===1),ns=[-1,1].some(dz=>tiles.get(x*512+z+dz)?.[4]===1);if(!ew&&!ns)ew=true;const w=roadType===1?3.8:2.9;
 if(ew){add(cube,roadmat,px+2,y+.055,pz+2,4,.08,w);if(!ns)add(cube,lineMat,px+2,y+.11,pz+2,1.8,.025,.055);}
 if(ns){add(cube,roadmat,px+2,y+.055,pz+2,w,.08,4);if(!ew)add(cube,lineMat,px+2,y+.11,pz+2,.055,.025,1.8);}continue;}
 if(type>1){add(cube,lotmat,px+2,y+.08,pz+2,3.65,.16,3.65);
 if(level===0&&type<=4){add(cube,walls[type],px+2,y+.18,pz+2,3.1,.10,3.1);continue;}
 const h=Math.max(.8,height||1.5),w=type===2?2.6:3.1;
 add(cube,walls[type]||walls[7],px+2,y+.15+h/2,pz+2,w,h,w*.85);
 if(type===2&&h<3.4)add(cone,roof,px+2,y+.15+h+.4,pz+2,w*.72,.8,w*.72,Math.PI/4);else add(cube,roof,px+2,y+.15+h,pz+2,w+.12,.15,w*.88);
 for(let fy=.55;fy<h-.2;fy+=.75){for(let j=-1;j<=1;j++){add(cube,glass,px+2+j*.68,y+.15+fy,pz+2+w*.43,.38,.35,.025);add(cube,glass,px+2+w*.51,y+.15+fy,pz+2+j*.61,.025,.35,.35);}}
 }else if(hash(x,z)>.89){add(cube,trunk,px+2,y+.5,pz+2,.17,1,.17);add(treegeo,green,px+2,y+1.4,pz+2,.8,1.05,.8);}
}
const g=new T.BufferGeometry();g.setAttribute('position',new T.Float32BufferAttribute(pos,3));g.setAttribute('color',new T.Float32BufferAttribute(colors,3));g.setIndex(indices);g.computeVertexNormals();const terrain=new T.Mesh(g,soil);terrain.receiveShadow=true;ground.add(terrain);
for(const {geo,material,items} of batches.values()){const m=new T.InstancedMesh(geo,material,items.length);items.forEach(([x,y,z,sx,sy,sz,rot],i)=>{dummy.position.set(x,y,z);dummy.scale.set(sx,sy,sz);dummy.rotation.set(0,rot,0);dummy.updateMatrix();m.setMatrixAt(i,dummy.matrix);});m.castShadow=material!==water;m.receiveShadow=true;ground.add(m);}
updateStats();}
function updateStats(){const s=JSON.parse(api.Stats());$('stats').textContent='₫ '+s.money.toLocaleString('vi-VN')+'  |  Dân '+s.population+'  |  Việc '+s.jobs+'  |  R/C/I '+s.demand.join('/')+'  |  Lượt '+s.tick+'  |  Thu chi '+s.net;for(let i=0;i<3;i++)$('tax'+i).value=s.taxes[i];}
function home(){start=JSON.parse(api.Start());center={x:start.x,z:start.z};const p=new T.Vector3(start.x*4+2,0,start.z*4+2);controls.target.copy(p);camera.position.copy(p).add(new T.Vector3(45,55,60));sun.target.position.copy(p);sun.position.copy(p).add(new T.Vector3(45,80,25));controls.update();refresh();}
function newCity(){running=false;$('pause').textContent='Chạy';pending=null;api.New(+$('style').value,Number($('seed').value)|0,$('sandbox').checked);home();msg('Thành phố mới. Chọn công cụ để xây.');}
for(const b of JSON.parse(api.Catalog())){const o=document.createElement('option');o.value=b.type+':'+b.model;o.textContent=b.name+' · '+b.cost;$('tool').append(o);}
$('new').onclick=()=>{if(confirm('Tạo thành phố mới? Hãy lưu thành phố hiện tại trước.'))newCity();};
$('home').onclick=home;$('toggle').onclick=()=>$('panel').classList.toggle('open');
$('pause').onclick=()=>{running=!running;lastTick=performance.now();$('pause').textContent=running?'Tạm dừng':'Chạy';};
$('step').onclick=()=>{api.Tick();refresh();};$('undo').onclick=()=>{msg(api.Undo()?'Đã hoàn tác':'Không có thao tác');refresh();};
$('loan').onclick=()=>{msg(api.Loan()?'Đã vay':'Không thể vay');updateStats();};
for(let i=0;i<3;i++)$('tax'+i).onchange=e=>{api.Tax(i,+e.target.value);updateStats();};
$('save').onclick=()=>{try{localStorage.setItem('new-city-v20',api.Save());msg('Đã lưu trên trình duyệt');}catch(e){msg('Lưu thất bại: '+e.message);}};
function restore(s){if(!s||!api.Load(s)){msg('Save không hợp lệ');return;}running=false;$('pause').textContent='Chạy';pending=null;home();msg('Đã tải thành phố');}
$('load').onclick=()=>restore(localStorage.getItem('new-city-v20'));
$('export').onclick=()=>{const url=URL.createObjectURL(new Blob([api.Save()],{type:'application/json'}));const a=document.createElement('a');a.href=url;a.download='new-city.json';a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);};
$('import').onclick=()=>$('file').click();$('file').onchange=async e=>{try{const f=e.target.files[0];if(f&&f.size<=16000000)restore(await f.text());else msg('Tệp quá lớn hoặc không có tệp');}catch(err){msg('Không đọc được tệp');}e.target.value='';};
$('tool').onchange=()=>{pending=null;msg('Công cụ: '+$('tool').selectedOptions[0].textContent);};
const ray=new T.Raycaster(),point=new T.Vector2();let down;
renderer.domElement.addEventListener('pointerdown',e=>{down=[e.clientX,e.clientY,e.pointerId];});
renderer.domElement.addEventListener('pointerup',e=>{if(!down||down[2]!==e.pointerId||Math.hypot(e.clientX-down[0],e.clientY-down[1])>7||e.button!==0)return;const b=renderer.domElement.getBoundingClientRect();point.set((e.clientX-b.left)/b.width*2-1,-(e.clientY-b.top)/b.height*2+1);ray.setFromCamera(point,camera);const hits=ray.intersectObject(ground,true);if(!hits.length)return;const x=Math.floor(hits[0].point.x/4),z=Math.floor(hits[0].point.z/4);if(!tiles.has(x*512+z))return;const tool=$('tool').value;let ok=false;
if(tool==='inspect'){msg('Ô '+x+', '+z+' · Loại '+tiles.get(x*512+z)[4]);return;}
if(tool==='road'){if(!pending){pending=[x,z];msg('Chọn điểm cuối đường');return;}ok=api.Road(...pending,x,z,+$('road').value);pending=null;}
else if(tool==='terrain')ok=api.Terraform(x,z,0);else {const [type,model]=tool.split(':').map(Number);ok=api.Build(x,z,type,model);}
msg(ok?'Đã thực hiện':'Không thể xây tại đây / thiếu tiền / chưa mở khóa');refresh();});
window.addEventListener('resize',()=>{camera.aspect=innerWidth/innerHeight;camera.updateProjectionMatrix();renderer.setSize(innerWidth,innerHeight);});
newCity();window.__cityApi=api;window.__cityReady=true;
renderer.setAnimationLoop(()=>{controls.update();const x=Math.max(0,Math.min(511,Math.floor(controls.target.x/4))),z=Math.max(0,Math.min(511,Math.floor(controls.target.z/4)));if(Math.abs(x-center.x)>12||Math.abs(z-center.z)>12){center={x,z};sun.target.position.copy(controls.target);sun.position.copy(controls.target).add(new T.Vector3(45,80,25));refresh();}
if(running&&performance.now()-lastTick>=1500){lastTick=performance.now();api.Tick();refresh();}renderer.render(scene,camera);});
} catch(e){console.error(e);msg('Không khởi tạo được: '+e.message);$('stats').textContent='Lỗi tải WebAssembly / WebGL';}
