/* RetroVision web 2.3: the Android TV look on top of the web engine in index.html (which keeps sources, player, guide, Plex login).
   Home = Cinema.java, store = Yvonne.java. Works with keyboard/remote, mouse and touch. Setting "Biograf-layout" switches back. */
"use strict";
const cineOn=()=>S.get("cinema",true);
const tr=s=>{if(!S.get("en",false)||!s)return s;return EN[s]||(s.startsWith("Sæson ")?"Season "+s.slice(6):s.replace(/: TIL$/,": ON").replace(/: FRA$/,": OFF"))};
const el=(h)=>{const d=document.createElement("div");d.innerHTML=h;return d.firstElementChild};
const css=u=>u?`background-image:url('${String(u).replace(/['"\\()<>\s]/g,c=>"%"+c.charCodeAt(0).toString(16).padStart(2,"0"))}')`:"";
const media=it=>it&&!["action","msg"].includes(it.kind);
const isShow=it=>it.kind==="plex"&&it.plexType==="show",isSer=it=>it.kind==="plex"&&["show","episode"].includes(it.plexType);
const poster=it=>it.poster||it.img,low=it=>((it.genre||"")+" "+(it.sub||"")+" "+(it.group||"")).toLowerCase();
const shuffled=(a,r=Math.random)=>{a=[...a];for(let i=a.length-1;i>0;i--){const j=Math.floor(r()*(i+1));[a[i],a[j]]=[a[j],a[i]]}return a};
const uniqBy=(a,f=key)=>{const s=new Set();return a.filter(x=>!s.has(f(x))&&s.add(f(x)))};

/* ---------- richer Plex items: picture, poster, genre (same fields as the TV app) ---------- */
{const p0=Plex.item;Plex.item=function(m,g){const it=p0.call(this,m,g);if(!it)return it;
  const art=m.art||m.grandparentArt,th=m.type==="episode"?m.grandparentThumb||m.thumb:m.type==="season"?m.parentThumb||m.thumb:m.thumb;
  if(art)it.art=this.photo(art,1280,720);if(th)it.poster=this.photo(th,360,540);
  it.genre=(m.Genre||[]).slice(0,2).map(x=>x.tag).join(", ");it.director=((m.Director||[])[0]||{}).tag||"";it.rating=m.contentRating||"";return it}}

/* ---------- own lists: REC catalogue cards, collections, history of opened titles ---------- */
const X={
  recs:()=>Object.values(S.get("yvrec",{})).sort((a,b)=>b.ts-a.ts).map(x=>x.it),isRec:it=>!!S.get("yvrec",{})[key(it)],
  addRec(it){const r=S.get("yvrec",{});if(r[key(it)])return false;r[key(it)]={it,ts:Date.now(),nm:""};S.set("yvrec",r);return true},
  delRec(it){const r=S.get("yvrec",{});delete r[key(it)];S.set("yvrec",r)},
  nm:it=>(S.get("yvrec",{})[key(it)]||{}).nm||"",rename(it,n){const r=S.get("yvrec",{});if(r[key(it)]){r[key(it)].nm=n;S.set("yvrec",r)}},
  cols:()=>Object.keys(S.get("yvcol",{})).sort((a,b)=>a.localeCompare(b,"da")),col:n=>Object.values(S.get("yvcol",{})[n]||{}).sort((a,b)=>b.ts-a.ts).map(x=>x.it),
  inCol:(n,it)=>!!(S.get("yvcol",{})[n]||{})[key(it)],
  toggleCol(n,it){const c=S.get("yvcol",{});c[n]=c[n]||{};const k=key(it),on=!c[n][k];if(on)c[n][k]={it,ts:Date.now()};else{delete c[n][k];if(!Object.keys(c[n]).length)delete c[n]}S.set("yvcol",c);return on},
  seen:()=>new Set(S.get("hist",[])),
  status(it,h=X.seen()){const r=Store.res(it);return r&&r.p||it.kind==="plex"&&it.offset>0?1:h.has(key(it))?2:0}
};
{const p0=play;play=(l,i)=>{const it=l[i];if(media(it)&&!["live","rvch"].includes(it.kind)){const k=key(it);S.set("hist",[k,...S.get("hist",[]).filter(x=>x!==k)].slice(0,300))}return p0(l,i)}}
const STAT=["ikke startet","i gang","åbnet før"];
function later(){const h=X.seen(),o=[[],[],[]];for(const it of uniqBy([...Store.favs(),...X.recs()]))if(it.kind!=="live")o[X.status(it,h)].push(it);return o}

/* ---------- shelves the TV app also has: daily finds, tonight, recommended, Danish films ---------- */
const evening=()=>{const h=new Date().getHours();return h>=19||h<4};
async function ofDay(k,shift,make){const d=new Date(Date.now()-shift*3600e3).toDateString(),c=S.get("day_"+k,{});if(c.d===d&&c.i&&c.i.length)return c.i;const i=await make();if(i.length)S.set("day_"+k,{d,i});return i}
let filmMemo=null;
/* a random, genre-tagged sample of the user's films; public-domain films when there is no Plex */
const films=()=>filmMemo=filmMemo||(async()=>{
  if(!Plex.ok())return await search(Q_FILM,"downloads desc",120,"Aftenens bio",false);
  let l=[];for(const d of ((await Plex.get("/library/sections")).Directory||[]).filter(d=>d.type==="movie").slice(0,3))l=l.concat(await Plex.items(`/library/sections/${d.key}/all?type=1&sort=random&X-Plex-Container-Start=0&X-Plex-Container-Size=150`,d.title));
  return l.filter(x=>x.genre)})().catch(e=>{filmMemo=null;throw e});
function taste(){const w={};for(const it of [...Store.resList(),...Store.favs(),...X.recs()])for(const g of (it.genre||"").toLowerCase().split(","))if(g.trim())w[g.trim()]=(w[g.trim()]||0)+1;return w}
const byTaste=l=>{const w=taste();return l.map(it=>[it,(1+(it.genre||"").toLowerCase().split(",").reduce((s,g)=>s+(w[g.trim()]||0),0))*(.3+Math.random())]).sort((a,b)=>b[1]-a[1]).map(x=>x[0])};
const pick=async(n,min)=>{const h=X.seen();return byTaste((await films()).filter(x=>!h.has(key(x))&&(!min||x.duration>=min*6e4||!Plex.ok()))).slice(0,n)};
const daily=()=>ofDay("disc",0,async()=>{const old=new Set(S.get("disc_seen",[])),l=(await pick(60,0)).filter(x=>!old.has(key(x))).slice(0,5);S.set("disc_seen",[...l.map(key),...old].slice(0,300));return l});
async function danish(){let l=[];for(const d of ((await Plex.get("/library/sections")).Directory||[]).filter(d=>d.type==="movie"))for(const c of (await Plex.get(`/library/sections/${d.key}/country`)).Directory||[])
  if(/^(denmark|danmark)$/i.test(c.title))l=l.concat(await Plex.items(`/library/sections/${d.key}/all?type=1&country=${String(c.key).split("=").pop()}&X-Plex-Container-Start=0&X-Plex-Container-Size=60`,"Dansk film"));return shuffled(l)}

{const load0=load;load=function(t){load0(t);if(!cineOn())return;const l=st.rows[t];
  if(t===T.NOW){
    const get=s=>{const i=l.findIndex(r=>r.title.startsWith(s));return i<0?null:l.splice(i,1)[0]};
    const a=[get("Plex · Fortsæt"),Store.resList().length?get("Fortsæt hvor du slap"):(get("Fortsæt hvor du slap"),null)];
    if(a[0])a[0].title="Fortsæt med at se";
    if(evening())a.push(asyncRow(t,"I aften · udvalgt til dig",()=>ofDay("eve",5,()=>pick(10,60)),"Ingen film fundet til i aften"));
    a.push(asyncRow(t,"Dagens 5 opdagelser",daily,"Dagens opdagelser er ikke klar endnu"));
    if(Plex.ok())a.push(asyncRow(t,"Anbefalet til dig",()=>pick(24,0),"Se lidt først, så lærer vi din smag"));
    const n=get("Plex · Nyligt tilføjet");if(n){n.title="Nyligt tilføjet";a.push(n)}
    if(Plex.ok())a.push(asyncRow(t,"Dansk kultur · film og historier",danish,"Ingen danske film fundet på din Plex"));
    l.unshift(...a.filter(Boolean));if(!Store.live().length)get("Senest sete kanaler");
  }
  if(t===T.FAV){const s=later();[2,0,1].forEach(i=>{if(s[i].length)l.unshift(mkRow("Se senere · "+STAT[i],s[i],""))})}
  render()}}
{const ext0=ext;ext=a=>{switch(a){
  case"tg_cinema":S.set("cinema",!cineOn());CN.home=null;CN.hero=true;st.loaded.fill(false);apply();setTab(T.NOW);toast(cineOn()?"Biograf-layout":"Klassisk RetroVision-menu");return true;
  case"tg_en":S.set("en",!S.get("en",false));CN.home=null;load(T.SET);return true;
  case"tg_tick":S.set("tick",!S.get("tick",true));load(T.SET);return true;
  case"tg_amb":S.set("amb",!S.get("amb",true));load(T.SET);return true;
  case"yvonne":yvOpen();return true;
  case"search_all":searchAll();return true}return ext0(a)}}
{const l0=load;load=function(t){l0(t);if(t!==T.SET)return;st.rows[t].unshift({title:"Tema · udseende",vhs:false,col:0,items:[act("tg_cinema","Biograf-layout: "+(cineOn()?"TIL":"FRA"),"Som på Android TV · FRA = klassisk menu","▣"),act("tg_en","Language: "+(S.get("en",false)?"English":"Dansk"),"Menu, hylder og knapper","EN"),act("tg_tick","Infobånd: "+(S.get("tick",true)?"TIL":"FRA"),"Vejr og hvad der sendes nu","≋"),act("tg_amb","Pauseskærm med billeder: "+(S.get("amb",true)?"TIL":"FRA"),"Filmbilleder når skærmen står stille","▨")]});render()}}

/* ---------- home ---------- */
const CN={hero:true,btn:0,feat:0,featAt:Date.now(),side:null,cur:"Opdag/Hjem",home:null,cards:new WeakMap(),want:null,bg:""};
const root=el(`<div id="cine" hidden><div class="cbg"><i></i><i></i></div><div id="cScan"></div><div id="cScroll"><div id="cHero"></div><div id="cRows"></div></div><div id="tick" hidden></div><button id="mb" aria-label="Menu"><i></i><i></i><i></i></button></div>`);
const yv=el(`<div id="yv" hidden><div id="yBg"><i class="pl"></i><i class="pic"></i><i class="pic"></i></div><div id="yTop"></div><div id="yBody"><div id="yHero"></div><div id="ySh"></div></div></div>`);
const side=el(`<div id="side" hidden></div>`),amb=el(`<div id="amb" hidden><i></i><i></i><div><span></span><b></b></div></div>`);
for(const x of [root,yv,side,amb])$("stage").insertBefore(x,$("ov"));

const cats=()=>{const n=(l,t,k="")=>({l,t,k}),a=(l,x)=>({l,a:x}),o=[
  ["Opdag",[n("Hjem",T.NOW),n("Anbefalet",T.NOW,"Anbefalet")]],
  ["Se",[n("Film",T.FILM),n("Serier",T.SER),n("YouTube",T.ARC,"YouTube"),n("Live TV",T.LIVE),n("Musik",T.MUS),n("Dokumentar",T.DOC)]],
  ["Mit bibliotek",[Plex.ok()?n("Plex-bibliotek",T.FILM,"Plex"):a("Plex-bibliotek","plex_login"),a("Yvonnes Video","yvonne"),n("VHS-butik",T.VHS),n("Ønskeliste",T.FAV),n("Fortsæt med at se",T.NOW,"Fortsæt"),n("Arkiv",T.ARC)]],
  ["Mit RetroVision",[n("Personalisering",T.SET,"Tema"),n("Indstillinger",T.SET,"Kilder"),a("Hent Android TV-app","apk")]]];
  if(!Plex.ok())o[0][1].pop();return o};
function featured(){const l=[];for(const r of st.rows[st.tab].slice(0,4))for(const it of r.items)if(media(it)&&(it.art||it.img)&&l.length<8)l.push(it);return uniqBy(l)}
const heroItem=()=>{if(!CN.hero)return focused();const f=featured();return f.length?f[CN.feat%f.length]:null};
const playLabel=it=>!media(it)?"Åbn":["live","rvch"].includes(it.kind)?"Se kanal":isShow(it)?"Se afsnit":isTape(it)&&Store.rentLeft(it)<=0?"Lej båndet":X.status(it)===1?"Fortsæt":"Afspil";
const KIND=it=>it.kind==="plex"?(it.plexType==="show"?"Serie":it.plexType==="episode"?"Afsnit":"Film"):it.kind==="arch"?(it.vhs?"VHS":"Arkivfilm"):it.kind==="live"||it.kind==="rvch"?"Kanal "+it.num:"RetroVision";
function backdrop(host,it){const u=it?it.art||poster(it):"";if(!u||CN.bg===u)return;CN.bg=u;const im=new Image();im.onload=()=>{if(CN.bg!==u)return;const [a,b]=host.querySelectorAll("i"),n=a.classList.contains("on")?b:a,o=n===a?b:a;n.style.cssText=css(u);n.className="on"+(it.art?"":" soft");o.classList.remove("on")};im.src=u}
function heroDraw(){const it=heroItem(),f=featured(),h=$("cHero");
  if(!it){h.innerHTML=`<h1>${esc(tr(TABS[st.tab]==="NU"?"Hjem":TABS[st.tab]))}</h1>`;return}
  const on=CN.hero&&!CN.side,b=(i,c,x,t)=>`<button data-h="${i}" class="${c}${on&&CN.btn===i?" f":""}" title="${esc(t||"")}">${x}</button>`,sub=(it.sub||"").split(" · ").filter(Boolean).slice(0,2);
  h.innerHTML=`<h1 class="${it.title.length>34?"l":""}">${esc(it.title)}</h1><div class="m">${it.kind==="plex"?"<b>P</b>":""}${esc([tr(KIND(it)),(it.genre||"").split(",")[0],...sub].filter(Boolean).join(" · "))}</div><div class="d">${esc(it.desc||"")}</div>
<div class="pills">${b(0,"p","▶ "+esc(tr(playLabel(it))))}${b(1,"","ⓘ "+esc(tr("Mere info")))}${b(2,"r",`<span class="lamp${Store.isFav(it)?" on":""}"></span>`,tr(Store.isFav(it)?"GEMT PÅ KASSETTE":"GEM PÅ KASSETTE"))}${b(3,"r","›","Næste")}<div class="dots">${f.map((x,i)=>`<i class="${i===CN.feat%f.length?"on":""}"></i>`).join("")}</div></div>`;
  backdrop(root.querySelector(".cbg"),it)}
function cardEl(it,i){const r=Store.res(it),p=r&&r.d?r.p/r.d:it.offset&&it.duration?it.offset/it.duration:0,u=it.kind==="action"?"":it.img;
  return `<div class="cc" data-i="${i}"><div class="im${u?it.kind==="live"?" fit":"":" no"}" style="${css(u)}">${u?"":`<span>${it.glyph?esc(it.glyph)+"<br>":""}${esc(tr(it.title))}</span>`}${it.kind==="rvch"||it.kind==="live"?`<div class="n">${it.kind==="rvch"?"RV":""}${it.num}</div>`:""}${p>0?`<div class="pr"><i style="width:${Math.min(100,p*100)}%"></i></div>`:""}</div><div class="t">${esc(X.nm(it)||tr(it.title))}</div><div class="s">${esc(tr(it.sub||""))}</div></div>`}
function rowEl(r){let c=CN.cards.get(r);if(!c){c={e:el(`<div class="cr"><h3></h3><div class="tr"></div></div>`)};CN.cards.set(r,c);c.e._r=r}
  const sig=r.title+S.get("en",false);if(c.items!==r.items||c.sig!==sig){c.items=r.items;c.sig=sig;c.e.firstChild.textContent=tr(r.title);c.e.lastChild.innerHTML=r.items.slice(0,120).map(cardEl).join("")}return c.e}
function scrollRow(tr_,i,instant){const c=tr_.children[i];if(!c)return;tr_.scrollTo({left:Math.max(0,c.offsetLeft-tr_.clientWidth*.3),behavior:instant?"auto":"smooth"})}
function renderCine(){
  $("stage").classList.toggle("off",!Store.crt());root.hidden=false;
  const rows=st.rows[st.tab],box=$("cRows"),want=rows.map(rowEl);
  if(CN.want&&CN.want.t===st.tab){const i=rows.findIndex(r=>r.title.includes(CN.want.k));if(i>=0){st.rowIdx[st.tab]=i;CN.hero=false;if(!rows[i].items[0].title.startsWith("Indlæser"))CN.want=null;CN.jump=true}else if(Date.now()>CN.want.u)CN.want=null}
  if(box.children.length!==want.length||want.some((e,i)=>box.children[i]!==e))box.replaceChildren(...want);
  const cr=curRow(),act_=!CN.hero&&!CN.side&&!st.ov;
  want.forEach(e=>{const cur=e._r===cr&&act_;e.classList.toggle("cur",cur);const o=e.querySelector(".cc.f"),n=cur?e.lastChild.children[Math.min(e._r.col,e._r.items.length-1)]:null;if(o!==n){if(o)o.classList.remove("f");if(n)n.classList.add("f")}});
  root.querySelector(".cbg").classList.toggle("dim",!CN.hero);
  heroDraw();sideDraw();if(!yv.hidden)yvDraw();renderOv();
  const f=CN.hero?"hero":st.tab+":"+st.rowIdx[st.tab]+":"+(cr?cr.col:0);
  if(f!==CN.last||CN.jump){const by=CN.key||CN.jump;CN.last=f;CN.jump=false;if(by){if(CN.hero)$("cScroll").scrollTo({top:0});else if(cr){const e=rowEl(cr);$("cScroll").scrollTo({top:Math.max(0,e.offsetTop-stageH()*.28)});scrollRow(e.lastChild,cr.col)}}}
}
{const r0=render;render=function(){if(cineOn())renderCine();else r0()}}
const stageH=()=>parseFloat(getComputedStyle($("stage")).height);
function navTo(e,c){CN.side=null;CN.cur=c+"/"+e.l;if(e.a){doAction(e.a);render();return}CN.hero=true;CN.btn=0;CN.feat=0;CN.featAt=Date.now();CN.key=CN.jump=true;if(e.k)CN.want={t:e.t,k:e.k,u:Date.now()+15000};yvClose();setTab(e.t)}
{const s0=setTab;setTab=function(t){st.inTabs=false;s0(t)}}

/* side menu */
function sideOpen(){const cs=cats();let c=0,s=-1;cs.forEach(([l,e],i)=>e.forEach((x,j)=>{if(l+"/"+x.l===CN.cur){c=i;s=j}}));CN.side={c,s};render()}
function sideDraw(){const m=CN.side;side.hidden=!m;if(!m)return;const f=i=>i?" f":"";
  side.innerHTML=`<div class="pn"><div class="top"><div class="av">R</div><div>RetroVision<small>${hm(Date.now())}</small></div><button class="srch${f(m.c<0)}" data-s="s">⌕</button></div>${cats().map(([l,e],i)=>`<button class="ca${i===m.c?" op":""}${f(i===m.c&&m.s<0)}" data-s="${i}">${esc(tr(l))}</button>${i===m.c?e.map((x,j)=>`<button class="su${f(j===m.s)}" data-s="${i}.${j}">${esc(tr(x.l))}</button>`).join(""):""}`).join("")}</div>`;
  const a=side.querySelector(".f");if(a)a.scrollIntoView({block:"nearest"})}
function sideKey(k){const m=CN.side,cs=cats(),n=m.c>=0?cs[m.c][1].length:0;
  switch(k){case"ArrowUp":if(m.s>=0)m.s--;else if(m.c>=0)m.c--;break;case"ArrowDown":if(m.c<0){m.c=0;m.s=-1}else if(m.s<n-1)m.s++;else if(m.c<cs.length-1){m.c++;m.s=-1}break;
    case"ArrowLeft":if(m.s>=0)m.s=-1;break;case"ArrowRight":case"Enter":if(m.c<0){CN.side=null;searchAll()}else navTo(cs[m.c][1][Math.max(0,m.s)],cs[m.c][0]);return true;
    case"Escape":case"Backspace":CN.side=null;break;default:return false}render();return true}
side.addEventListener("click",e=>{const b=e.target.closest("[data-s]");if(!b){if(!e.target.closest(".pn")){CN.side=null;render()}return}const v=b.dataset.s;if(v==="s"){CN.side=null;render();return searchAll()}const [c,s]=v.split(".");if(s==null){CN.side={c:+c,s:-1};render()}else{const x=cats()[+c];navTo(x[1][+s],x[0])}});
$("mb").onclick=()=>sideOpen();

function searchAll(){const q=(prompt(tr("Søg")+": film, serie eller kanal","")||"").trim();if(!q)return render();yvClose();const t=T.NOW,e=q.replace(/["()]/g,"");setTab(t);
  st.rows[t]=st.rows[t].filter(r=>!r.title.startsWith("Søgning"));const l=[];
  if(Plex.ok())l.push(asyncRow(t,"Søgning på Plex · "+q,()=>Plex.items("/search?query="+encodeURIComponent(q),"Søgning"),`Intet på Plex matcher "${q}"`));
  l.push(asyncRow(t,"Søgning i VHS & arkiv · "+q,arch(`title:(${e}) AND collection:(feature_films OR SciFi_Horror OR Film_Noir OR Comedy_Films OR classic_cartoons OR classic_tv)`,"downloads desc",30,"Søgning",false),"Intet i arkivet matcher"));
  if(channels.length)l.push(mkRow("Søgning i Live TV · "+q,channels.filter(c=>c.title.toLowerCase().includes(q.toLowerCase())).slice(0,40),"Ingen kanaler matcher"));
  st.rows[t].unshift(...l);st.rowIdx[t]=0;CN.hero=false;CN.jump=true;render()}

function heroBtn(i){CN.btn=i;const it=heroItem();if(!it)return;if(i===3){CN.feat++;CN.featAt=Date.now();render()}else if(i===0)activate(it);else if(i===1)details(it);else{const n=Store.toggleFav(it);st.loaded[T.FAV]=false;toast(n?"Gemt i favoritter":"Fjernet fra favoritter");render()}}
$("cHero").addEventListener("click",e=>{const b=e.target.closest("[data-h]");if(b){CN.hero=true;heroBtn(+b.dataset.h)}});
$("cRows").addEventListener("click",e=>{const c=e.target.closest(".cc"),r=e.target.closest(".cr");if(!c||!r)return;st.rowIdx[st.tab]=st.rows[st.tab].indexOf(r._r);r._r.col=+c.dataset.i;CN.hero=false;CN.key=false;render();const it=r._r.items[+c.dataset.i];if(isTape(it))details(it);else activate(it)});
$("cRows").addEventListener("contextmenu",e=>{const c=e.target.closest(".cc"),r=e.target.closest(".cr");if(!c||!r)return;e.preventDefault();details(r._r.items[+c.dataset.i])});
$("cRows").addEventListener("wheel",e=>{const t=e.target.closest(".tr");if(t&&e.shiftKey){e.preventDefault();t.scrollBy({left:e.deltaY})}},{passive:false});

function cineKey(k){
  if(CN.side)return sideKey(k);if(!yv.hidden)return yvKey(k);
  const rows=st.rows[st.tab];
  if(CN.hero||!curRow()){switch(k){case"ArrowLeft":if(CN.btn>0)CN.btn--;else return sideOpen(),true;break;case"ArrowRight":CN.btn=Math.min(3,CN.btn+1);break;case"ArrowDown":if(rows.length){CN.hero=false;st.rowIdx[st.tab]=0}break;case"ArrowUp":break;
      case"Enter":heroBtn(CN.btn);return true;case"m":case"M":case"i":{const it=heroItem();if(it)details(it);return true}case"Escape":case"Backspace":return sideOpen(),true;default:return false}}
  else{const r=curRow();switch(k){case"ArrowLeft":if(r.col===0)return sideOpen(),true;r.col--;break;case"ArrowRight":r.col=Math.min(r.items.length-1,r.col+1);break;case"ArrowUp":if(st.rowIdx[st.tab]>0)st.rowIdx[st.tab]--;else{CN.hero=true;CN.btn=0}break;
      case"ArrowDown":if(st.rowIdx[st.tab]<rows.length-1)st.rowIdx[st.tab]++;break;case"Enter":{const f=focused();if(f)activate(f);return true}case"m":case"M":case"i":{const f=focused();if(f)details(f);return true}
      case"Escape":case"Backspace":if(st.rowIdx[st.tab]>0)st.rowIdx[st.tab]=0;else{CN.hero=true;CN.btn=0}break;default:return false}}
  CN.key=true;render();CN.key=false;return true}
{const k0=onKey;onKey=function(k){
  if(!amb.hidden){amb.hidden=true;CN.idle=Date.now();return true}
  const lay=!$("player").hidden||!$("off").hidden||!$("rem").hidden||!$("ttx").hidden||!$("guide").hidden||st.busy||st.ov||/^[0-9]$/.test(k);
  return !cineOn()||lay?k0(k):cineKey(k)}}

/* collection dialog uses the normal overlay */
{const b0=button;button=function(b,it){if(it&&it.col){if(b==="LUK")return closeOv();let n=b.replace(/^✓ /,"");if(b==="+ NY SAMLING"){n=(prompt("Ny samling","Fredagsfilm")||"").trim();if(!n)return;if(X.inCol(n,it.col)){toast("Ligger der allerede");return}}
    closeOv();toast(X.toggleCol(n,it.col)?`Lagt i samlingen '${n}'`:`Taget ud af '${n}'`);yvFill(true);render();return}
  const r=b0(b,it);if(!yv.hidden&&!st.ov){yvFill(true);render()}return r}}
{const e0=Plex.episodes;Plex.episodes=function(show){if(!yv.hidden)return yvSeries(show);e0.call(this,show);CN.hero=false;CN.jump=true;render()}}

/* ---------- Yvonnes Video ---------- */
const YT=["Hjem","Min kassettesamling","Film","Serier","Senest tilføjet"],FIL=["alle","film","serier","ikke startet","i gang","åbnet før"],SOR=["dato","titel","kategori"];
const GEN=[["Action & spænding",/action|adventure|eventyr|thriller|spænding|crime|krimi|western|war/],["Komedie",/comedy|komedie|humor/],["Drama",/drama|roman/],["Science fiction",/sci-?fi|science fiction|fantasy/],["Gyser & noir",/horror|gyser|gys|noir|myster/],["Familie",/famil|animation|tegnefilm|cartoon|børn/]];
const Y={tab:0,cur:0,zone:2,btn:0,sh:0,shelves:[],q:"",hits:[],series:null,from:null,sort:0,fil:0,rec:0,bg:"",els:new WeakMap()};
const lab=it=>X.nm(it)||it.title,yHero=()=>{const s=Y.shelves[Y.sh];return s&&s.items.length?s.items[Math.min(s.col,s.items.length-1)]:null};
function yvOpen(t=0){Y.cur=Y.tab=t;Y.zone=2;Y.sh=0;Y.series=null;Y.q="";yv.hidden=false;CN.side=null;for(const x of [T.VHS,T.FILM,T.SER])if(!st.loaded[x])load(x);yvFill();CN.key=true;render();CN.key=false}
function yvClose(){yv.hidden=true;Y.series=null}
const pool=(...t)=>uniqBy(t.flatMap(x=>st.rows[x].flatMap(r=>r.items)).filter(media));
const yearOf=it=>{const m=/\b(19[2-9]\d|20[0-4]\d)\b/.exec((it.sub||"")+" "+it.title);return m?+m[1]:0};
function yvFill(keep){
  const old=Object.fromEntries(Y.shelves.map(s=>[s.t,s])),at=Y.shelves[Y.sh]&&Y.shelves[Y.sh].t,h0=yHero(),L=[];
  const add=(t,items,max=60)=>{const i=uniqBy(items.filter(media)).slice(0,max);if(i.length&&!L.some(x=>x.t===t)){const o=old[t],same=o&&o.items.length===i.length&&o.items.every((x,j)=>key(x)===key(i[j]));if(same)L.push(o);else L.push({t,items:i,col:keep&&o?Math.min(o.col,i.length-1):0})}};
  const keepF=l=>{const h=X.seen();return Y.fil===0?l:l.filter(it=>Y.fil===1?!isSer(it):Y.fil===2?isSer(it):X.status(it,h)===Y.fil-3)};
  const srt=l=>Y.sort===1?[...l].sort((a,b)=>lab(a).localeCompare(lab(b),"da")):Y.sort===2?[...l].sort((a,b)=>isSer(a)-isSer(b)):l,mine=l=>srt(keepF(l));
  const rowsOf=(t,n)=>st.rows[t].slice(0,n+3).forEach(r=>add(r.title,r.items)),neu=()=>[T.VHS,T.FILM,T.SER].flatMap(t=>st.rows[t]).filter(r=>/tilføj|nyt |nye |nyheder|recent|senest/i.test(r.title));
  if(Y.series){const by={};for(const e of Y.series.eps){const m=/^S(\d+)E/.exec(e.sub),k=!m?"Afsnit":m[1]==="0"?"Ekstra":"Sæson "+m[1];(by[k]=by[k]||[]).push(e)}for(const k in by)if(k!=="Ekstra")L.push(old[k]||{t:k,items:by[k],col:0});if(by.Ekstra)L.push(old.Ekstra||{t:"Ekstra",items:by.Ekstra,col:0})}
  else{
    if(Y.q){const w=Y.q.toLowerCase().split(/\s+/);add("Søgeresultater · "+Y.q,[...[...X.recs(),...Store.favs(),...pool(T.FILM,T.SER,T.VHS,T.NOW)].filter(it=>{const x=(it.title+" "+low(it)+" "+X.nm(it)).toLowerCase();return w.every(s=>x.includes(s))}),...Y.hits])}
    switch(Y.cur){
      case 0:add("Fortsæt med at se",[...Store.resList(),...(st.rows[T.NOW].find(r=>r.title==="Fortsæt med at se")||{items:[]}).items]);add("Anbefalet til dig",(st.rows[T.NOW].find(r=>r.title.startsWith("Anbefalet"))||{items:[]}).items);{const f=st.rows[T.FILM].find(r=>media(r.items[0]));if(f)add("Populære film",f.items);const n=neu().find(r=>media(r.items[0]));if(n)add("Senest tilføjet",n.items)}if(L.length<4)rowsOf(T.VHS,4);break;
      case 1:add("Optaget på kassette (REC)",mine(X.recs()));for(const n of X.cols())add("Samling · "+n,mine(X.col(n)));{const f=mine(Store.favs().filter(x=>x.kind!=="live"));add("Film på kassette",f.filter(x=>!isSer(x)));add("Serier på kassette",f.filter(isSer))}add("Mine lejede bånd",mine(Store.rentals()));if(!Y.fil&&L.length<2)rowsOf(T.VHS,3);break;
      case 2:{const a=pool(T.FILM,T.VHS).filter(x=>!isSer(x));for(const [n,r] of GEN)add(n,a.filter(it=>r.test(low(it))));add("Klassikere",a.filter(it=>{const y=yearOf(it);return y>0&&y<1975}));rowsOf(T.FILM,14);break}
      case 3:add("Fortsæt med at se",Store.resList().filter(isSer));rowsOf(T.SER,8);break;
      default:for(const r of neu())add(r.title,r.items);if(!L.length)rowsOf(T.VHS,3)}
  }
  if(!L.length)L.push({t:Y.cur===1?"Ingen kassetter her":"Hylderne fyldes op…",items:[],col:0});
  Y.shelves=L;if(keep){const i=L.findIndex(s=>s.t===at);Y.sh=i>=0?i:Math.min(Y.sh,L.length-1);if(i>=0&&h0){const j=L[i].items.findIndex(x=>key(x)===key(h0));if(j>=0)L[i].col=j}}else Y.sh=0}
/* 2.4: photorealistic tapes. vhs/*.webp are own 3D renders (art/vhs) laid over each film's own artwork. Q: where cover, spine and label lie in them. */
const Q=/*QUADS*/{"hero":{"cover":[0.13579,0.07326,0.42899,0.07099,0.43162,0.82353,0.15011,0.87336],"spine":[0.1144,0.07209,0.12919,0.07318,0.14375,0.87162,0.12911,0.84772],"label":[0.59188,0.55585,0.77892,0.56724,0.77448,0.74559,0.58698,0.73034]},"case0":{"cover":[0.0144,0.00887,0.9856,0.00887,0.9856,0.99113,0.0144,0.99113]}};
const deco=(i,s)=>i%7===4?`<img class="st" src="vhs/stack${(i*31+s)%3}.webp" alt="">`:"";
const insert=(it,t,box)=>{const u=poster(it),L=t.length;return `<div class="ins${u?"":" w n"}" style="${box};--t:${SPINES[hash(key(it))%SPINES.length]};--z:${L>34?6.2:L>18?7.6:9.5}cqh"><b><span>${esc(t)}</span></b>${u?`<img class="${/ytimg\.com/.test(u)?"yt":""}" src="${esc(u)}" alt="" loading="lazy" draggable="false">`:""}</div>`};
const pct=q=>`left:${q[0]*100}%;top:${q[1]*100}%;width:${(q[2]-q[0])*100}%;height:${(q[5]-q[1])*100}%`;
/* the matrix that lays a w × h rectangle on four points (TL TR BR BL) of the 820 × 520 picture */
function warp(q,w,h){const [x0,y0,x1,y1,x2,y2,x3,y3]=q.map((v,i)=>v*(i%2?520:820)),a=x1-x2,b=x3-x2,c=x0-x1+x2-x3,d=y1-y2,e=y3-y2,f=y0-y1+y2-y3,D=a*e-b*d,g=(c*e-b*f)/D,k=(a*f-c*d)/D;
  return `width:${w}px;height:${h}px;transform:matrix3d(${[(x1-x0+g*x1)/w,(y1-y0+g*y1)/w,0,g/w,(x3-x0+k*x3)/h,(y3-y0+k*y3)/h,0,k/h,0,0,1,0,x0,y0,0,1].map(v=>+v.toFixed(9)).join()})`}
yv.addEventListener("load",e=>{const m=e.target,p=m.parentNode;if(p&&p.classList&&p.classList.contains("ins")&&m.naturalWidth>m.naturalHeight*.85)p.classList.add("w")},true);
yv.addEventListener("error",e=>{const m=e.target,p=m.parentNode;if(p&&p.classList&&p.classList.contains("ins")){m.remove();p.classList.add("w","n")}},true);
function shelfEl(s,n){let e=Y.els.get(s);if(e)return e;const stick=it=>{const m=Y.series&&/^S\d+E(\d+) · (.*)/.exec(it.sub);return m?m[1]+". "+m[2]:lab(it)};
  let h="",i=0;for(;i<s.items.length;i++){const it=s.items[i];h+=(i?deco(i,n):"")+`<div class="tp${X.isRec(it)?" rd":""}" data-i="${i}">${insert(it,stick(it),pct(Q.case0.cover))}<img class="ov" src="vhs/case${hash(key(it))%4}.webp" alt=""></div>`}
  for(;i<16;i++)h+=(i?deco(i,n):"")+`<img class="em" src="vhs/empty${i%3?0:i%2?2:1}.webp" alt="">`;
  e=el(`<div class="ysh"><h3></h3><div class="tr">${h}</div><div class="bd"></div></div>`);e._s=s;Y.els.set(s,e);return e}
function yvDraw(){
  $("yTop").innerHTML=`<div class="lg"><span>RETROVISION</span><small>DANMARK · YVONNES VIDEO · VESTERBRO</small></div><div class="yn">${YT.map((t,i)=>`<button data-t="${i}" class="${i===Y.cur?"on":""}${Y.zone===0&&Y.tab===i?" f":""}">${esc(tr(t))}</button>`).join("")}<button data-t="${YT.length}" class="${Y.zone===0&&Y.tab===YT.length?"f":""}${Y.q?" on":""}">⌕ ${esc(Y.q)}</button></div><div class="rec">REC</div><button class="x" data-t="x" aria-label="Luk">✕</button>`;
  const it=yHero(),h=$("yHero");
  if(!it)h.innerHTML=`<div id="yTx"><h1>Yvonnes Video</h1><div class="d">Videobutikken på Vesterbrogade — lej, gem og se, som en fredag aften i 1989.</div></div>`;
  else{const f=i=>Y.zone===1&&Y.btn===i?" f":"",u=poster(it),t=lab(it),mt=[it.sub,it.genre,!/min/.test(it.sub||"")&&it.duration?Math.round(it.duration/6e4)+" min":""].filter(Boolean).join(" · ").replace(/ · /g,"   •   "),B=yBtns(it);
    h.innerHTML=`<div class="box3" style="--t:color-mix(in srgb,${SPINES[hash(key(it))%SPINES.length]} 45%,#1c1815)"><div class="q" style="${warp(Q.hero.cover,330,547)}">${insert(it,t,"inset:0")}</div><div class="q sp" style="${warp(Q.hero.spine,60,547)}"><span>${esc(t.toUpperCase())}</span></div><div class="q lb" style="${warp(Q.hero.label,300,178)}"><div>${esc(t)}</div></div><img class="ov" src="vhs/hero.webp" alt="">${Date.now()-Y.rec<1500?`<div class="rfx">● REC</div>`:""}</div>
<div id="yTx"><h1 class="${t.length>24?"l":""}">${esc(t)}</h1><div class="m">${esc(mt)}</div><div class="d">${esc(it.desc||"Videobutikken på Vesterbrogade — lej, gem og se, som en fredag aften i 1989.")}</div><div class="yb">${B.map((b,i)=>`<button data-b="${i}" class="${i===0?"p":i===2?"rc":""}${f(i)}">${esc(tr(b))}</button>`).join("")}</div></div>`;
    const bg=it.art||u;if(bg&&bg!==Y.bg){clearTimeout(Y.bt);Y.bt=setTimeout(()=>{Y.bg=bg;const im=new Image();im.onload=()=>{if(Y.bg!==bg)return;const [,a,b]=document.querySelectorAll("#yBg i"),n=a.classList.contains("on")?b:a,o=n===a?b:a;n.style.cssText=css(bg);n.classList.add("on");o.classList.remove("on")};im.src=bg},260)}}
  const box=$("ySh"),w=Y.shelves.map(shelfEl);while(w.length<3)w.push(shelfEl(Y["pad"+w.length]=Y["pad"+w.length]||{t:"",items:[],col:0},w.length));
  if(box.children.length!==w.length||w.some((e,i)=>box.children[i]!==e))box.replaceChildren(...w);
  w.forEach((e,i)=>{const cur=i===Y.sh;e.classList.toggle("cur",cur&&Y.zone===2);const H=tr(e._s.t);if(e.firstChild.textContent!==H)e.firstChild.textContent=H;const o=e.querySelector(".tp.f"),n=cur&&Y.zone===2?e.querySelector(`.tp[data-i="${e._s.col}"]`):null;if(o!==n){if(o)o.classList.remove("f");if(n)n.classList.add("f")}
    if(cur&&CN.key){const c=e.querySelector(`.tp[data-i="${e._s.col}"]`),t=e.children[1];if(c)t.scrollTo({left:Math.max(0,c.offsetLeft-t.clientWidth*.45)});$("ySh").scrollTo({top:Y.sh===0?0:e.offsetTop})}});
}
const yBtns=it=>{const b=[isShow(it)?"Se afsnit":isTape(it)&&Store.rentLeft(it)<=0?"Lej båndet":"Afspil",Store.isFav(it)?"På kassetten":"Læg på kassette",X.isRec(it)?"Optaget":"REC"];if(Y.cur===1&&!Y.series)b.push("Omdøb","Samling…","Vis: "+FIL[Y.fil],"Sortér: "+SOR[Y.sort]);return b};
function yRefresh(){Y.els=new WeakMap();yvFill(true);render()}
function yvBtn(i){const it=yHero();if(!it)return;Y.btn=i;
  if(i===0)activate(it);
  else if(i===1){toast(Store.toggleFav(it)?"Lagt på kassette · Min kassettesamling":"Taget af kassetten");st.loaded[T.FAV]=false;yRefresh()}
  else if(i===2){if(X.isRec(it)){if(Y.arm===key(it)&&Date.now()-Y.armT<3000){X.delRec(it);Y.arm=null;toast("Kassetten er fjernet fra samlingen")}else{Y.arm=key(it);Y.armT=Date.now();toast("Allerede optaget · tryk REC igen for at fjerne den");return}}else{X.addRec(it);Y.rec=Date.now();setTimeout(render,1550);toast("Gemt i Min kassettesamling — et katalogkort; intet er optaget")}st.loaded[T.FAV]=false;yRefresh()}
  else if(i===3){if(!X.isRec(it))return toast("Optag den med REC først — så kan kassetten få sit eget navn");const n=prompt("Kassettens navn (tom = filmens titel)",X.nm(it));if(n!==null){X.rename(it,n.trim());yRefresh()}}
  else if(i===4)openOv({...info2("Samling · "+lab(it),"MIN KASSETTESAMLING","Vælg en samling for at lægge båndet i eller tage det ud."),col:it},[...X.cols().slice(0,5).map(n=>(X.inCol(n,it)?"✓ ":"")+n),"+ NY SAMLING","LUK"],"");
  else if(i===5){Y.fil=(Y.fil+1)%FIL.length;Y.sh=0;yvFill();render()}
  else{Y.sort=(Y.sort+1)%SOR.length;yRefresh()}}
function yvTab(i){if(i===YT.length){const q=prompt("Søg i Yvonnes Video (tom = ryd)",Y.q);if(q===null)return;Y.q=q.trim();Y.hits=[];Y.series=null;if(Y.q&&Plex.ok())Plex.items("/search?query="+encodeURIComponent(Y.q),"Søgning").then(l=>{Y.hits=l;yvFill(true);Y.sh=0;render()}).catch(()=>{})}else{Y.q="";Y.cur=i}Y.tab=Y.cur;Y.series=null;Y.sh=0;Y.zone=2;yvFill();CN.key=true;render();CN.key=false}
async function yvSeries(show){toast("Henter sæsoner…");Y.from={k:key(show),t:Y.shelves[Y.sh].t};let eps;try{eps=await Plex.items(`/library/metadata/${show.id}/allLeaves`,show.title)}catch(e){return toast("Plex svarer ikke lige nu")}if(yv.hidden)return;if(!eps.length)return toast("Ingen afsnit fundet");
  Y.series={show,eps};Y.shelves=[];yvFill();Y.zone=2;const h=X.seen();let s0=0,c0=0;done:for(let s=0;s<Y.shelves.length;s++)for(let c=0;c<Y.shelves[s].items.length;c++){const x=X.status(Y.shelves[s].items[c],h);if(x===1){s0=s;c0=c;break done}if(x===2){if(c+1<Y.shelves[s].items.length){s0=s;c0=c+1}else if(s+1<Y.shelves.length){s0=s+1;c0=0}}}
  Y.sh=s0;Y.shelves[s0].col=c0;CN.key=true;render();CN.key=false}
function yvBack(){if(Y.zone===1)Y.zone=2;else if(Y.series){Y.series=null;yvFill();const i=Math.max(0,Y.shelves.findIndex(s=>s.t===Y.from.t));Y.sh=i;Y.shelves[i].col=Math.max(0,Y.shelves[i].items.findIndex(x=>key(x)===Y.from.k));Y.zone=2}else if(Y.zone===2){Y.zone=0;Y.tab=Y.cur}else if(Y.q){Y.q="";yvFill()}else yvClose()}
function yvKey(k){const s=Y.shelves[Y.sh];switch(k){
  case"Escape":case"Backspace":yvBack();break;
  case"ArrowUp":if(Y.zone===2&&Y.sh>0)Y.sh--;else if(Y.zone>0)Y.zone--;if(Y.zone===0)Y.tab=Y.cur;break;
  case"ArrowDown":if(Y.zone<2)Y.zone++;else if(Y.sh<Y.shelves.length-1)Y.sh++;break;
  case"ArrowLeft":if(Y.zone===0)Y.tab=Math.max(0,Y.tab-1);else if(Y.zone===1)Y.btn=Math.max(0,Y.btn-1);else s.col=Math.max(0,s.col-1);break;
  case"ArrowRight":if(Y.zone===0)Y.tab=Math.min(YT.length,Y.tab+1);else if(Y.zone===1)Y.btn=Math.min(yHero()?yBtns(yHero()).length-1:0,Y.btn+1);else s.col=Math.max(0,Math.min(s.items.length-1,s.col+1));break;
  case"Enter":if(Y.zone===0)yvTab(Y.tab);else if(Y.zone===1)yvBtn(Y.btn);else if(yHero()){Y.zone=1;Y.btn=0;CN.key=true;render();CN.key=false}return true;
  case" ":yvBtn(0);return true;case"m":case"M":case"i":if(yHero())details(yHero());return true;default:return false}
  CN.key=true;render();CN.key=false;return true}
yv.addEventListener("click",e=>{const t=e.target.closest("[data-t]"),b=e.target.closest("[data-b]"),c=e.target.closest(".tp");
  if(t){if(t.dataset.t==="x"){if(Y.series)yvBack();else yvClose();render()}else yvTab(+t.dataset.t)}else if(b){Y.zone=1;yvBtn(+b.dataset.b)}
  else if(c){const s=c.closest(".ysh")._s,i=Y.shelves.indexOf(s),n=+c.dataset.i,same=i===Y.sh&&s.col===n&&Y.zone===2;Y.sh=i;s.col=n;Y.zone=2;render();if(same)yvBtn(0)}});
/* new rows from the sources: refill the store once they settle */
{const r0=render;let tm_;render=function(){r0();const n=[T.VHS,T.FILM,T.SER,T.NOW].map(t=>st.rows[t].map(r=>r.items.length).join()).join("|");if(!yv.hidden&&n!==Y.sig){Y.sig=n;clearTimeout(tm_);tm_=setTimeout(()=>{if(!yv.hidden){yvFill(true);render()}},400)}}}

/* ---------- information bar, ambient pictures, size ---------- */
async function tick(){const t=$("tick");if(!S.get("tick",true)||!cineOn()){t.hidden=true;return}const L=[];
  try{const o=await (await fetch("https://api.open-meteo.com/v1/forecast?latitude=55.676&longitude=12.568&current=temperature_2m,weather_code,wind_speed_10m&daily=temperature_2m_max,temperature_2m_min&wind_speed_unit=ms&timezone=Europe%2FCopenhagen&forecast_days=1")).json(),c=o.current,d=o.daily;
    L.push(`København ${Math.round(c.temperature_2m)}° ${wmo(c.weather_code).toLowerCase()} · i dag ${Math.round(d.temperature_2m_min[0])}° til ${Math.round(d.temperature_2m_max[0])}° · vind ${Math.round(c.wind_speed_10m)} m/s · målt kl. ${c.time.split("T")[1]} (Open-Meteo)`)}catch(e){}
  try{(await rvChannels()).forEach(c=>{const p=peek(c.num-1,Date.now(),2);if(p.length)L.push(`${c.title}: ${p[0].it.title}${p[1]?` · kl. ${hm(p[1].start)} ${p[1].it.title}`:""}`)})}catch(e){}
  if(!L.length){t.hidden=true;return}const s=esc(L.join("     •     ")+"     •     ");t.hidden=false;t.style.setProperty("--d",Math.max(40,s.length*.32)+"s");t.innerHTML=`<span>${s+s}</span>`}
CN.idle=Date.now();for(const e of ["keydown","pointerdown","pointermove","wheel","touchstart"])addEventListener(e,()=>{CN.idle=Date.now();if(!amb.hidden&&e!=="keydown")amb.hidden=true},{passive:true,capture:e!=="keydown"});
let ai=0;setInterval(()=>{if(!cineOn()||document.hidden)return;
  const home=yv.hidden&&!CN.side&&!st.ov&&$("player").hidden&&$("guide").hidden&&$("ttx").hidden;
  $("tick").style.visibility=home&&CN.hero?"":"hidden";
  if(home&&CN.hero&&amb.hidden&&Date.now()-CN.featAt>9000){CN.feat++;CN.featAt=Date.now();heroDraw()}
  if(S.get("amb",true)&&$("player").hidden&&$("guide").hidden&&$("ttx").hidden&&$("rem").hidden&&Date.now()-CN.idle>300000){
    const l=pool(T.NOW,T.FILM).filter(x=>x.kind==="plex"&&x.art&&x.rating&&!/18|\bR\b|\bX\b|NC-17|TV-MA|unrated|not rated|\bNR\b/i.test(x.rating)&&!/eroti|adult|voksen/i.test(x.genre||""));if(!l.length)return;
    if(amb.hidden||Date.now()-ai>14000){ai=Date.now();const it=l[Math.floor(Math.random()*l.length)],im=new Image();im.onload=()=>{const [a,b]=amb.querySelectorAll("i"),n=a.classList.contains("on")?b:a,o=n===a?b:a;n.style.cssText=css(it.art);n.classList.add("on");o.classList.remove("on");amb.querySelector("span").textContent=it.title;amb.querySelector("b").textContent=hm(Date.now());if(Date.now()-CN.idle>300000)amb.hidden=false};im.src=it.art}}},1000);
{const f0=fit;fit=function(){const s=$("stage").style;if(!cineOn()){s.width=s.height="";s.removeProperty("--sh");f0();return}
  const E=document.documentElement,W=E.clientWidth,H=E.clientHeight,a=W/H,w=a>=1.15?1920:1200,h=Math.max(1080,Math.min(2600,Math.round(w/a))),k=Math.min(W/w,H/h); // not innerWidth: on phones it grows with whatever sticks out
  s.width=w+"px";s.height=h+"px";s.setProperty("--sh",Math.min(h,1300)+"px");s.left=s.top="50%";s.transformOrigin="center";s.transform=`translate(-50%,-50%) scale(${k})`;$("stage").classList.toggle("por",w===1200)}}
addEventListener("resize",()=>fit());
function apply(){const on=cineOn();document.body.classList.toggle("cine",on);root.hidden=!on;if(!on){yvClose();side.hidden=true;CN.side=null}CN.bg="";fit();tick()}
apply();setInterval(tick,30*60e3);
