const C="rv-2.4-i1",SHELL=["./","vhs/hero.webp","vhs/case0.webp","vhs/case1.webp","vhs/case2.webp","vhs/case3.webp","vhs/stack0.webp","vhs/stack1.webp","vhs/stack2.webp","vhs/empty0.webp","vhs/empty1.webp","vhs/empty2.webp","vhs/counter.webp","vhs/back.webp","vhs/board.webp","index.html","cinema.css","cinema.js","en.js","icon.png","icon-192.png","icon-512.png","banner.png","manifest.webmanifest"];
self.addEventListener("install",e=>{e.waitUntil(caches.open(C).then(c=>c.addAll(SHELL)));self.skipWaiting()});
self.addEventListener("activate",e=>{e.waitUntil(caches.keys().then(k=>Promise.all(k.filter(x=>x!==C).map(x=>caches.delete(x)))));self.clients.claim()});
self.addEventListener("fetch",e=>{const u=new URL(e.request.url);if(e.request.method!=="GET"||u.origin!==location.origin)return;
  e.respondWith(fetch(e.request).then(r=>{const cp=r.clone();caches.open(C).then(c=>c.put(e.request,cp));return r}).catch(()=>caches.match(e.request)))});
