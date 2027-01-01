// Web version test in Chrome with made-up Plex/archive data (no real servers). Run: PLAYWRIGHT=<path> OUT=<dir> node tests/web_test.js
const {chromium}=require(process.env.PLAYWRIGHT||'playwright');const http=require('http'),fs=require('fs'),path=require('path');
const D=path.join(__dirname,'..','docs');
http.createServer((q,r)=>{const f=path.join(D,q.url==='/'?'index.html':q.url.split('?')[0]);if(!fs.existsSync(f)){r.writeHead(404);return r.end()}r.writeHead(200,{'content-type':{'.html':'text/html','.js':'text/javascript','.css':'text/css'}[path.extname(f)]||'application/octet-stream'});r.end(fs.readFileSync(f))}).listen(8123);
const OUT=process.env.OUT||'/tmp';const hue=i=>(i*47)%360,svg=(i,w,h,t)=>`<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}"><defs><linearGradient id="a" x2="1" y2="1"><stop stop-color="hsl(${hue(i)},55%,45%)"/><stop offset="1" stop-color="hsl(${hue(i)+60},50%,18%)"/></linearGradient></defs><rect width="100%" height="100%" fill="url(#a)"/><circle cx="60%" cy="40%" r="${h*.25}" fill="hsl(${hue(i)+30},70%,60%)"/><text x="50%" y="85%" font-size="${h*.09}" fill="#fff" text-anchor="middle" font-family="sans-serif">${t}</text></svg>`;
const G=[['Drama'],['Action','Thriller'],['Comedy'],['Science Fiction'],['Horror'],['Family','Animation']];
const mv=i=>({type:'movie',ratingKey:100+i,title:['Testfilm ','Langfilm med en meget lang titel nummer ','Prøve '][i%3]+i,summary:'En opdigtet beskrivelse til test af layoutet. Den er lang nok til at fylde mere end en linje, så vi kan se om teksten bliver klippet pænt.',thumb:'/t/'+i,art:'/a/'+i,year:1950+i%70,duration:(70+i%60)*6e4,Genre:G[i%6].map(tag=>({tag})),Director:[{tag:'Instruktør '+i}],contentRating:'dk/11',viewOffset:i%9===0?1e6:0,Media:[{Part:[{key:'/p/'+i}]}]});
const sh=i=>({type:'show',ratingKey:900+i,title:'Serie '+i,summary:'Testserie',thumb:'/t/'+(50+i),art:'/a/'+(50+i),year:2010+i,leafCount:20,Genre:[{tag:'Drama'}]});
const ep=(s,e,k)=>({type:'episode',ratingKey:5000+s*100+e,grandparentTitle:'Serie '+k,parentIndex:s,index:e,title:'Afsnit '+e,grandparentThumb:'/t/'+(50+k),grandparentArt:'/a/'+(50+k),duration:3e6,viewOffset:s===2&&e===3?5e5:0,Media:[{Part:[{key:'/p/x'}]}]});
async function route(r){const u=new URL(r.request().url()),j=o=>r.fulfill({json:o,headers:{'access-control-allow-origin':'*'}}),n=(a,f)=>Array.from({length:a},(_,i)=>f(i));
 if(u.host==='localhost:8123')return r.continue();
 if(u.host==='plex.test'){const p=u.pathname;
  if(p.startsWith('/photo')){const i=+(/(\d+)$/.exec(u.searchParams.get('url'))||[0,1])[1],w=+u.searchParams.get('width'),h=+u.searchParams.get('height');return r.fulfill({body:svg(i,w,h,'#'+i),contentType:'image/svg+xml'})}
  if(p==='/library/sections')return j({MediaContainer:{Directory:[{key:'1',type:'movie',title:'Film'},{key:'2',type:'show',title:'TV Shows'}]}});
  if(p.endsWith('/country'))return j({MediaContainer:{Directory:[{title:'Denmark',key:'169'}]}});
  if(p.includes('allLeaves'))return j({MediaContainer:{Metadata:[1,2,3].flatMap(s=>n(8,e=>ep(s,e+1,2)))}});
  if(p.includes('sections/2'))return j({MediaContainer:{Metadata:n(14,sh)}});
  if(p.includes('onDeck'))return j({MediaContainer:{Metadata:[mv(9),mv(18),ep(1,2,3)]}});
  return j({MediaContainer:{Metadata:n(60,mv)}})}
 if(u.host==='archive.org'&&u.pathname.includes('advancedsearch'))return j({response:{docs:n(30,i=>({identifier:'arch'+i,title:'Arkivfilm '+i,year:1930+i,description:'Public domain',runtime:'1:10:00',downloads:9}))}});
 if(u.host==='archive.org')return r.fulfill({body:svg(+(/(\d+)/.exec(u.pathname)||[0,3])[1]+20,320,240,'ARKIV'),contentType:'image/svg+xml'});
 if(u.host.includes('open-meteo'))return j({current:{time:'2026-12-22T05:00',temperature_2m:3.2,weather_code:3,wind_speed_10m:6,relative_humidity_2m:80},daily:{temperature_2m_max:[5],temperature_2m_min:[1],weather_code:[3],precipitation_sum:[0]}});
 if(u.host.includes('iptv-org'))return r.fulfill({body:'#EXTM3U\n#EXTINF:-1 group-title="DK",Kanal Et\nhttps://x.test/1.m3u8\n#EXTINF:-1 group-title="DK",Kanal To\nhttps://x.test/2.m3u8'});
 return r.abort()}
(async()=>{const b=await chromium.launch({executablePath:'/usr/bin/google-chrome',args:['--no-sandbox']});
 const mk=async(w,h,plex,touch)=>{const c=await b.newContext({viewport:{width:w,height:h},hasTouch:!!touch,serviceWorkers:'block'}),p=await c.newPage();p.errs=[];p.on('pageerror',e=>p.errs.push((e.message+' '+e.stack).slice(0,300)));p.on('console',m=>{if(m.type()==='error'&&!/Failed to load|ERR_/.test(m.text()))p.errs.push(m.text())});await c.route('**/*',route);
  await c.addInitScript(x=>{if(x&&!localStorage.rv_ptok){localStorage.rv_ptok='"t"';localStorage.rv_pbase='"https://plex.test"';localStorage.rv_pname='"Test"'}},plex);await p.goto('http://localhost:8123/');await p.waitForTimeout(2500);return p};
 const s=(p,n)=>p.screenshot({path:OUT+'/w_'+n+'.png'}),k=async(p,...a)=>{for(const x of a){await p.keyboard.press(x);await p.waitForTimeout(60)}},ok=(n,v)=>console.log(v?'PASS':'FAIL',n);
 let p=await mk(1600,900,true);await s(p,'1_hjem');console.log('start errors',p.errs);
 await k(p,'ArrowDown','ArrowDown','ArrowDown','ArrowRight','ArrowRight');await p.waitForTimeout(900);await s(p,'2_raekker');ok('focus on third row, card 3',await p.evaluate(()=>st.rowIdx[0]===2&&document.querySelectorAll('.cc.f').length===1));
 await k(p,'Escape','Escape','Escape');ok('Back opens the menu',await p.evaluate(()=>!!CN.side));await s(p,'3_menu');
 await p.click('text=Mit bibliotek');await p.click('text=Yvonnes Video');await p.waitForTimeout(1500);await s(p,'4_yvonne');ok('store open',await p.evaluate(()=>!yv.hidden&&Y.shelves.length>=3));
 await p.click('#yTop >> text=Film');await p.waitForTimeout(600);await k(p,'ArrowDown','ArrowRight','ArrowRight','ArrowRight','ArrowRight','ArrowRight','ArrowRight','ArrowRight','ArrowRight','ArrowRight');await p.waitForTimeout(1200);await s(p,'5_film');
 await k(p,'Enter','ArrowRight','ArrowRight','Enter');await p.waitForTimeout(300);ok('REC saved',await p.evaluate(()=>X.recs().length===1));await p.waitForTimeout(400);
 await p.click('#yTop >> text=Min kassettesamling');await p.waitForTimeout(400);p.once('dialog',d=>d.accept('Fredagsfilm'));await k(p,'Enter','ArrowRight','ArrowRight','ArrowRight','ArrowRight','Enter');await p.waitForTimeout(200);await s(p,'6a_dialog');await k(p,'Enter');await p.waitForTimeout(400);ok('collection made',await p.evaluate(()=>X.col('Fredagsfilm').length===1));await s(p,'6_samling');
 await p.click('#yTop >> text=Serier');await p.waitForTimeout(500);await k(p,'ArrowRight','ArrowRight','Enter','Enter');await p.waitForTimeout(900);await s(p,'7_saesoner');ok('seasons, at S2E3',await p.evaluate(()=>!!Y.series&&Y.shelves.length===3&&yHero().sub.startsWith('S2E3')));
 await k(p,'Escape');ok('Back leaves the series',await p.evaluate(()=>!Y.series&&!yv.hidden&&yHero().title==='Serie 2'));
 await p.reload();await p.waitForTimeout(2500);ok('REC + collection survive a reload',await p.evaluate(()=>X.recs().length===1&&X.col('Fredagsfilm').length===1));
 await k(p,'Enter');await p.waitForTimeout(600);ok('Afspil opens the player',await p.evaluate(()=>!document.getElementById('player').hidden));await k(p,'Escape');ok('player closes to home',await p.evaluate(()=>document.getElementById('player').hidden&&!root.hidden));
 await p.evaluate(()=>{ext('tg_en')});await p.evaluate(()=>{CN.side=null;setTab(0);sideOpen()});await s(p,'8_english');await p.evaluate(()=>{ext('tg_en');CN.side=null;ext('tg_cinema')});await p.waitForTimeout(500);await s(p,'9_klassisk');ok('classic layout still works',await p.evaluate(()=>root.hidden&&document.querySelectorAll('#rows .row').length>3));
 console.log('errors PC:',p.errs);
 p=await mk(1024,768,true,true);await s(p,'10_ipad');await p.tap('#mb');await p.tap('text=Mit bibliotek');await p.tap('text=Yvonnes Video');await p.waitForTimeout(1200);await p.locator('.ysh .tp').nth(3).tap();await p.waitForTimeout(900);await s(p,'11_ipad_yvonne');console.log('errors iPad:',p.errs);
 p=await mk(768,1024,true,true);await s(p,'12_ipad_staaende');await p.evaluate(()=>yvOpen());await p.waitForTimeout(1200);await s(p,'13_staaende_yvonne');
 p=await mk(390,844,false,true);await s(p,'14_telefon');console.log('errors phone, no Plex:',p.errs);
 // a real phone (isMobile): the page must fit the screen, also after turning it there and back
 {const c=await b.newContext({viewport:{width:375,height:812},isMobile:true,hasTouch:true,serviceWorkers:'block'}),q=await c.newPage();await c.route('**/*',route);await q.goto('http://localhost:8123/');await q.waitForTimeout(2000);
  const fits=()=>q.evaluate(()=>{const r=document.getElementById('stage').getBoundingClientRect(),e=document.documentElement;return r.left>=-1&&r.top>=-1&&r.right<=e.clientWidth+1&&r.bottom<=e.clientHeight+1&&innerWidth<=e.clientWidth+1});
  ok('phone fits',await fits());await q.setViewportSize({width:812,height:375});await q.waitForTimeout(500);ok('phone sideways fits',await fits());await q.setViewportSize({width:375,height:812});await q.waitForTimeout(500);ok('phone turned back fits',await fits())}
 await b.close();process.exit(0)})().catch(e=>{console.log('TESTFEJL',e);process.exit(1)});
