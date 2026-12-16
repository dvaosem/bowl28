/* Bowl28 offline cache: page network-first (4 s timeout), photos cache-first. Bump CACHE on asset changes. */
const CACHE='bowl28-v1';
const PAGE='/bowl28.html';
self.addEventListener('install',e=>{
  self.skipWaiting();
  e.waitUntil(caches.open(CACHE).then(c=>c.add(new Request(PAGE,{cache:'reload'}))).catch(()=>{}));
});
self.addEventListener('activate',e=>{
  e.waitUntil(caches.keys().then(ks=>Promise.all(ks.filter(k=>k.startsWith('bowl28-')&&k!==CACHE).map(k=>caches.delete(k)))).then(()=>self.clients.claim()));
});
self.addEventListener('fetch',e=>{
  const req=e.request,u=new URL(req.url);
  if(req.method!=='GET'||u.origin!==location.origin)return;
  const isPage=u.pathname===PAGE,isImg=u.pathname.startsWith('/bowl28/img/');
  if(!isPage&&!isImg)return;
  if(isImg){
    e.respondWith(caches.match(req).then(h=>h||fetch(req).then(r=>{if(r.ok){const c=r.clone();caches.open(CACHE).then(x=>x.put(req,c))}return r})));
    return;
  }
  e.respondWith(new Promise(res=>{
    let done=false;
    const fromCache=()=>caches.match(PAGE).then(h=>{if(!done&&h){done=true;res(h)}return h});
    const t=setTimeout(fromCache,4000);
    fetch(req).then(r=>{
      clearTimeout(t);
      if(r.ok){const c=r.clone();caches.open(CACHE).then(x=>x.put(PAGE,c))}
      if(!done){done=true;res(r)}
    }).catch(()=>{clearTimeout(t);fromCache().then(h=>{if(!done){done=true;res(h||Response.error())}})});
  }));
});
