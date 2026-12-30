/* ---- réglages gardés sur ce téléphone ---- */
const DEF=()=>({vibre:1,son:1,tele:1,glitch:50,taille:45,fil:50,sombre:62,humour:60,franchise:90,hue:{},nom:{},pos:{},wh:456,wt:45,parle:1,taches:[],pr:[],modules:[],dis:[],perf:[],cor:[],liensM:[]});
let S=DEF();try{S=Object.assign(S,JSON.parse(localStorage.getItem('appli1')||'{}'))}catch(_){}
let gT;const garde=()=>{clearTimeout(gT);gT=setTimeout(()=>{try{localStorage.setItem('appli1',JSON.stringify(S))}catch(_){}},250)};
/* ---- sons, vibrations ---- */
let ac=null;addEventListener('pointerdown',()=>{try{ac=ac||new (window.AudioContext||window.webkitAudioContext)();if(ac.state==='suspended')ac.resume()}catch(_){}},true);
function bip(a,b,d,v,ty){if(!S.son||!ac||ac.state!=='running')return;const t=ac.currentTime,o=ac.createOscillator(),q=ac.createGain();o.type=ty||'square';o.frequency.setValueAtTime(a,t);o.frequency.exponentialRampToValueAtTime(b,t+d);q.gain.setValueAtTime(v,t);q.gain.exponentialRampToValueAtTime(.0001,t+d);o.connect(q).connect(ac.destination);o.start(t);o.stop(t+d)}
function souffle(d,v){if(!S.son||!ac||ac.state!=='running')return;const n=ac.sampleRate*d|0,b=ac.createBuffer(1,n,ac.sampleRate),x=b.getChannelData(0);for(let i=0;i<n;i++)x[i]=(Math.random()*2-1)*(1-i/n)**2;const o=ac.createBufferSource(),q=ac.createGain();q.gain.value=v;o.buffer=b;o.connect(q).connect(ac.destination);o.start()}
const SON={cran:()=>bip(2100,900,.012,.016),prend:()=>bip(700,1300,.045,.045),vue:()=>{souffle(.14,.06);bip(1500,70,.16,.045)},ok:()=>{bip(520,540,.05,.04);setTimeout(()=>bip(880,900,.09,.04),70)},tombe:()=>bip(300,90,.09,.05,'sine')};
const pont=o=>{if(window.Pont)Pont.dire(JSON.stringify(o))};const vibre=m=>{if(S.vibre)pont({a:'vibre',m:[].concat(m)})};
let motT;const dire=t=>{$('mot').textContent=t;$('mot').classList.add('on');clearTimeout(motT);motT=setTimeout(()=>$('mot').classList.remove('on'),1600)};
let choc=0;const secoue=v=>{if(!calme)choc=Math.max(choc,v)};

/* ---- état ---- */
let W=0,H=0,D=1,N=[],hubs=[],liens=[],etat='idees',vue='reseau',focus=null,sel=null,mienne=false,edit=false,grand=false;
let yaw=.5,pit=-.32,z=1,bz=1,px=0,py=0,butR=null,elan=null,mel=1,A=null,gy=0,gv=0,gmax=0,prise=null,cible=null,nU=0;
const VUES=['reseau','etages','grille'],TAU=6.28319,RY=.92;
const teinte=h=>S.hue[h.cle]??h.auto, nomDe=h=>S.nom[h.cle]||h.cle;

/* ---- le réseau : centre, catégories, idées, idées proches ---- */
const al=i=>{const x=Math.sin(i*127.1+3.7)*43758.5;return x-Math.floor(x)},pl=(a,b,k)=>a.map((u,i)=>u+b[i]*k),jt=(d,k,s)=>d.map((u,i)=>u+(al(s*3+i)-.5)*2*k);
function relier(){const vieux=liens.filter(l=>l.main);N.forEach((a,i)=>{a.i=i;a.sim=N.map((b,j)=>{let s=0;for(let k=0;k<a.f.length;k++)s+=(a.f[k]-b.f[k])**2;return[j,Math.round(100*(1-Math.min(1,Math.sqrt(s/a.f.length)*1.6)))]}).filter(q=>q[0]!==i).sort((p,q)=>q[1]-p[1])});liens=vieux}
const voisins=i=>{const m=liens.filter(l=>l.a===i||l.b===i).map(l=>l.a===i?l.b:l.a);return[...new Set([...m,...N[i].sim.slice(0,8).map(x=>x[0])])]};
function batir(){
  const noms=[...new Set(N.map(n=>n.cat))];hubs=noms.map((c,i)=>({cle:c,m:N.filter(n=>n.cat===c),i}));
  const k=hubs.length;hubs.forEach((h,i)=>{h.d=nrm(jt(k<4?[Math.cos(i*TAU/k),.3*(i%2?1:-1),Math.sin(i*TAU/k)]:fib(i,k),.1,i+500));h.p0=h.d.map(u=>u*(.48+al(i+9)*.08));h.q=[...h.p0]});
  [...hubs].sort((a,b)=>Math.atan2(a.d[2],a.d[0])-Math.atan2(b.d[2],b.d[0])).forEach((h,i)=>h.auto=Math.round((214+i*360/k)%360));
  const M=[],nm=N.length>30?4:N.length>10?2:1;
  hubs.forEach(h=>{const m=Math.min(nm,h.m.length);h.m.forEach((n,x)=>{n.hub=h;n.niv=x<m?1:2;if(n.niv===1)M.push(n)})});
  // les idées principales entourent leur catégorie, les autres suivent la plus ressemblante
  const lib=M.map((_,i)=>fib(i,M.length)),pique=d=>{let b=0,v=-9;lib.forEach((q,i)=>{const e=sc(q,d);if(e>v){v=e;b=i}});return lib.splice(b,1)[0]};
  for(let r=0;r<nm;r++)hubs.forEach(h=>{const n=h.m[r];if(n&&n.niv===1){n.pa=h;n.d=nrm(jt(pl(pique(h.d),h.d,.35),.13,n.i));n.p0=n.d.map(u=>u*(.72+al(n.i)*.13))}});
  hubs.forEach(h=>{const t=h.m.filter(n=>n.niv===1),c=new Map(t.map(n=>[n,0])),mx=Math.ceil((h.m.length-t.length)/t.length);h.m.filter(n=>n.niv===2).forEach(n=>{const q=n.sim.map(x=>N[x[0]]).find(o=>c.has(o)&&c.get(o)<mx)||t[0],x=c.get(q);c.set(q,x+1);n.pa=q;n.d=nrm(jt(pl(q.d,fib(x,Math.max(4,mx)),.5),.12,n.i+77));n.p0=n.d.map(u=>u*(.92+al(n.i+31)*.15))})});
  for(let t=0;t<40;t++)for(let i=0;i<N.length;i++)for(let j=i+1;j<N.length;j++){const a=N[i],b=N[j],v=[a.p0[0]-b.p0[0],a.p0[1]-b.p0[1],a.p0[2]-b.p0[2]],l=Math.hypot(...v)||.01,m=2.5/Math.sqrt(N.length);if(l<m){const q=(m-l)/l*.25,ra=Math.hypot(...a.p0),rb=Math.hypot(...b.p0);a.p0=nrm(pl(a.p0,v,q)).map(u=>u*ra);b.p0=nrm(pl(b.p0,v,-q)).map(u=>u*rb)}}
  hubs.forEach((h,i)=>{const d=k<3?[(i*2-1)*(k-1)*.8,0,.1]:h.d;h.pj=[d[0]*.74,d[1]*.98,d[2]*.74];const u=k>8?.24:.31;h.m.forEach((n,x)=>{n.dj=nrm(jt(fib(x,h.m.length),.16,n.i+211));n.pj=pl(h.pj,n.dj,u*(.72+al(n.i+91)*.55))})});
  ponts=[];const vu=new Set();hubs.forEach(a=>[...hubs].filter(b=>b!==a).sort((x,y)=>Math.hypot(...pl(x.pj,a.pj,-1))-Math.hypot(...pl(y.pj,a.pj,-1))).slice(0,2).forEach(b=>{const c=[a.i,b.i].sort().join();if(!vu.has(c)){vu.add(c);ponts.push([a,b])}}));
  // quelques idées ressemblent à celles d'une autre catégorie : elles font le lien
  hubs.forEach(h=>h.m.map(n=>[n,n.sim.find(q=>N[q[0]].hub!==h)]).filter(q=>q[1]).sort((a,b)=>b[1][1]-a[1][1]).slice(0,2).forEach(([n,q])=>ponts.push([n,N[q[0]]])));
  N.forEach(n=>{n.q=n.q||[...n.p0];n.sx??=0;n.sy??=0;n.a??=1;n.vieux??=false});placer()}
const cyl=(r,y,a)=>[Math.sin(a)*r,y,Math.cos(a)*r];let pyr=new Map(),ponts=[],piv=[0,0,0];const J=()=>vue==='reseau'&&etat!=='maison';
function autour(d){const u=Math.abs(d[1])<.9?[0,1,0]:[1,0,0],a=nrm([u[1]*d[2]-u[2]*d[1],u[2]*d[0]-u[0]*d[2],u[0]*d[1]-u[1]*d[0]]),b=[d[1]*a[2]-d[2]*a[1],d[2]*a[0]-d[0]*a[2],d[0]*a[1]-d[1]*a[0]];return(r,t)=>d.map((v,i)=>v*Math.cos(r)+(a[i]*Math.cos(t)+b[i]*Math.sin(t))*Math.sin(r))}
function placer(){pyr.clear();const j=J();N.forEach(n=>n.qt=j?n.pj:n.p0);hubs.forEach(h=>h.qt=j?h.pj:h.p0);if(j)return;
  if(vue==='etages'){
    if(focus){const pris=new Set([focus.i]);focus.qt=[0,-1.12,0];pyr.set(focus.i,{l:0});let rg=[{i:focus.i,a:0,e:TAU}];
      [[5,.5,-.42],[2,.85,.24],[2,1,.9]].forEach(([k,r,y],l)=>{const s=[];rg.forEach(p=>{const c=voisins(p.i).concat(N[p.i].sim.map(x=>x[0])).filter((j,x,t)=>!pris.has(j)&&t.indexOf(j)===x).slice(0,k);c.forEach((j,x)=>{pris.add(j);const a=p.a+(l?(x+.5)/c.length-.5:x/c.length)*p.e;pyr.set(j,{l:l+1,p:p.i});N[j].qt=cyl(r,y,a);s.push({i:j,a,e:p.e/c.length})})});rg=s})}
    else{let i0=0;const n=N.length;hubs.forEach(h=>{const m=h.m.filter(x=>x.niv===1),L=h.m.length;h.qt=cyl(.62,-.62,(i0+L/2)/n*TAU);let x0=i0;m.forEach(p=>{const e=h.m.filter(x=>x.pa===p),c=(x0+(e.length+1)/2)/n*TAU;p.qt=cyl(.86,-.02,c);e.forEach((q,x)=>q.qt=cyl(.94+.1*(x%2),.56+.3*(x%3)/2+.12*(x%2),(x0+x+1)/n*TAU));x0+=e.length+1});i0+=L})}}
  else if(vue==='reseau'){if(focus){const f=autour(focus.d);focus.qt=focus.d;voisins(focus.i).slice(0,6).forEach((j,i)=>N[j].qt=f(.36,i/6*TAU+.3))}
    else if(sel){const f=autour(sel.d);sel.m.forEach((n,i)=>n.qt=f(.155*Math.sqrt(i+.8)*Math.min(1,5/Math.sqrt(sel.m.length+1)),i*2.39996))}}}
const angles=d=>{const q=Math.hypot(d[0],d[2]),y=Math.atan2(-d[0],d[2])-yaw;return[yaw+Math.atan2(Math.sin(y),Math.cos(y)),Math.atan2(d[1],q)]};
function face(d){elan=null;butR=vue==='etages'?[angles(d)[0],-.24]:angles(d);if(calme){[yaw,pit]=butR;butR=null}}
function transition(){N.forEach(n=>{n.x0=n.sx;n.y0=n.sy;n.s0=n.ss||4});mel=calme?1:0}
function centrer(n){focus=n;n.vieux=false;sel=null;placer();if(vue==='grille'){vue='reseau';transition();onglets();placer()}if(vue==='reseau')face(n.dj);bz=vue==='etages'?1:3.5;px=py=0;fiche(n)}
function lacher(){const h=J()&&focus.hub;focus=null;if(h)sel=h;placer();bz=h?2.7:1;fiche(null)}
function choisir(h){focus=null;fiche(null);sel=sel===h?null:h;placer();if(sel){if(vue==='grille'){vue='reseau';transition();onglets();placer()}face(vue==='etages'?h.qt:h.pj);bz=vue==='etages'?1:2.7}else bz=1;SON.prend();vibre(10)}
function changer(v){if(v===vue)return;focus=sel=null;fiche(null);transition();vue=v;gy=gv=0;bz=1;px=py=0;placer();onglets();if(v==='etages')butR=[yaw,-.24];if(v==='reseau')butR=[yaw,-.32];SON.vue();vibre(15);secoue(1)}

/* ---- où dessiner : l'appli ou le widget ---- */
function zone(){const P=S.pos.reseau||{x:0,y:0,s:1};
  if(etat==='maison'){const r=$('widget').getBoundingClientRect();if(grand)return{x:r.left+r.width/2,y:r.top+r.height*.45,R:Math.min(r.width*.42,r.height*.36)};const q=$('wi').getBoundingClientRect();return{x:q.left+q.width/2,y:q.top+q.height*.45,R:Math.min(q.width*.42,q.height*.41)}}
  if(focus)return vue==='etages'?{x:W/2,y:96+(H-96-316)/2,R:Math.min(W*.36,(H-96-316)*.37)}:{x:W/2,y:74+(H-74-316)/2,R:W*.4};
  const h=H-206-104;if(vue==='etages')return{x:W/2+P.x,y:150+(H-150-100)/2+P.y,R:Math.min(W*.4,(H-250)*.36)*P.s};
  return{x:W/2+P.x,y:(sel?120:150)+(H-(sel?120:150)-104)/2+P.y,R:Math.min(W*.45,h*.44)*P.s}}

/* ---- dessin ---- */
const te=(h,l,a,s=78)=>`hsla(${h},${s}%,${l}%,${a})`;
function poser(o){const q=[o.q[0]-piv[0],o.q[1]-piv[1],o.q[2]-piv[2]],cy=Math.cos(yaw),sy=Math.sin(yaw),cp=Math.cos(pit),sp=Math.sin(pit),X=q[0]*cy+q[2]*sy,Z0=-q[0]*sy+q[2]*cy,Y=q[1]*cp-Z0*sp,Z=q[1]*sp+Z0*cp,k=3.6/(3.6-Z);o.k=k;o.z=Z;return[A.x+px+X*A.R*z*k*.96,A.y+py+Y*A.R*RY*z*k*.96]}
function fil(a,b,ax,ay,bx,by,c,l){g.strokeStyle=c;g.lineWidth=l;g.beginPath();g.moveTo(ax,ay);g.quadraticCurveTo((ax+bx)/2-(by-ay)*.08,(ay+by)/2+(bx-ax)*.08,bx,by);g.stroke()}
let ET=[],tri=0,der=0,cran=0;
function dessine(dt,t){
  g.setTransform(D,0,0,D,0,0);g.clearRect(0,0,W,H);const e=A.R/164,nu=vue!=='grille',ar=vue==='etages'&&!!focus,jv=J(),im=!nu?1:vue==='etages'?(focus?1:pas(z,1.15,1.7)):jv?pas(z,1.9,2.6):focus?1:pas(z,1.3,2),T=.45+S.taille/82,FL=.35+S.fil/77;
  const vz=focus?new Set(voisins(focus.i).slice(0,6)):null,sm=sel?new Set(sel.m):null,vif=n=>n===focus||n===prise||(ar?pyr.has(n.i):vz?vz.has(n.i):sm?sm.has(n):false);
  if(nu){hubs.forEach(h=>[h.sx,h.sy]=poser(h))}
  const col=5,cel=(W-32)/col;if(!nu){let y=136-gy;hubs.forEach(h=>{h.ty=y;y+=34;h.m.forEach((n,i)=>{n.gx=16+cel*(i%col+.5);n.gyy=y+cel*(Math.floor(i/col)+.5)});y+=Math.ceil(h.m.length/col)*cel+18});gmax=Math.max(0,y+gy-(H-120))}
  const em=mel<1?1-(1-mel)**3:1;
  N.forEach(n=>{let x,y,s;if(nu){[x,y]=poser(n);const f=n.z;const pt=(n.niv===1?8.2:5.8)*T*n.k*(.7+.3*f)*(e<.8?.72:1)*Math.sqrt(z)*(n.gt=lerp(n.gt||.8,.65+al(n.i+3)*.7,1)),tu=Math.min(150,(n.niv===1?31:26)*Math.pow(z,.95)*n.k*(.55+S.taille/100)*(e<.8?.8:1));n.im=jv?im*(vif(n)?1:pas(f,-.2,.15)):vif(n)?Math.max(im,sm&&nu&&!focus?pas(z,1.1,1.5):im):im*pas(f,-.35,.25);if(jv){const b=(n.niv===1?1.25:1)*(.8+.45*al(n.i+3))*n.k*(.55+S.taille/100);s=lerp(9.5*Math.pow(z,.9)*b,16.5*z*b*(n===focus?1.75:1),n.im)}else s=lerp(pt,tu*(ar?[1.9,1.35,1,.85][(pyr.get(n.i)||{l:3}).l]*1.05:n===focus?1.5:1),n.im)}else{x=n.gx;y=n.gyy;n.z=1;n.k=1;n.im=1;s=cel*.86}
    if(n!==prise){n.sx=lerp(n.x0??x,x,em);n.sy=lerp(n.y0??y,y,em)}n.ss=lerp(n.s0??s,s,em);if(mel>=1)n.x0=n.y0=n.s0=undefined;
    const ce=Math.hypot(x-A.x,(y-A.y)/RY)/(A.R*z),pr=!nu?pas(y,96,140)*(1-pas(y,H-150,H-90)):jv?borne((n.z+1.5)/1.7,.3,1):n.z<0?borne((n.z+1.05)/1.2,.12,1)*borne((ce-.25)/.6,.15,1):borne((n.z+1.35)/1.7,.5,1);
    const ta=vif(n)?1:ar?0:focus||sel?pr*(jv?sel&&!sel.rech?.4:.16:.13):pr*(n.vieux&&!jv?.4:1);n.a=lerp(n.a,ta,Math.min(1,dt/90))});
  // fils
  const fa=o=>borne((o.z+.55)/1.25,.06,1);
  if(ar){pyr.forEach((v,i)=>{if(v.p===undefined)return;const a=N[v.p],b=N[i];fil(a,b,a.sx,a.sy,b.sx,b.sy,te(teinte(b.hub),70,b.z>-.2?.95:.4),(v.l===1?2.2:1.3)*FL)})}
  else if(jv){liensJ(t,em,FL,vif);QS=[...hubs].sort((a,b)=>a.z-b.z)}
  else if(nu&&!focus){const o={q:[0,vue==='etages'?-1.12:0,0]},[x,y]=poser(o),d=sel?.12:1;hubs.forEach(h=>{const c=teinte(h),v=!sel||sel===h?1:d;fil(o,h,x,y,h.sx,h.sy,te(c,66,Math.min(1,fa(h)*1.1)*v*em),2*FL*e)});
    N.forEach(n=>{const c=teinte(n.hub),p=n.pa,v=!sel||sm.has(n)?1:d;if(sel&&sm.has(n)&&vue==='reseau')return;fil(p,n,p.sx,p.sy,n.sx,n.sy,te(c,66,fa(n)*(n.niv===1?.9:.7)*v*em),(n.niv===1?1.25:.85)*FL*Math.max(.7,e))});
    g.fillStyle='#fff';g.globalAlpha=d*em;g.beginPath();g.arc(x,y,3.6*e+.6,0,7);g.fill();g.globalAlpha=1}
  if(focus&&!ar)[...vz].forEach(j=>{const b=N[j],mn=liens.some(l=>l.a===focus.i&&l.b===j||l.b===focus.i&&l.a===j);g.setLineDash(mn?[]:[6,5]);g.strokeStyle=te(teinte(b.hub),74,.95);g.lineWidth=1.6*FL;g.beginPath();g.moveTo(focus.sx,focus.sy);g.lineTo(b.sx,b.sy);g.stroke();g.setLineDash([])});
  // titres de la grille
  ET=[];if(!nu)hubs.forEach(h=>{const y=h.ty+14,a=pas(y,92,124)*(1-pas(y,H-150,H-100))*em;if(a<.02)return;g.globalAlpha=a;g.textBaseline='middle';g.textAlign='left';g.font='600 16px Plex';g.fillStyle=te(teinte(h),80,1);g.fillText(nomDe(h),20,y);const w=g.measureText(nomDe(h)).width;g.font='12px Plex';g.fillStyle='#ffffffb0';g.fillText(h.m.length,30+w,y+1);g.globalAlpha=1;ET.push([20,y-18,w+30,36,h])});
  // points au loin, images de près
  const fr=S.glitch/100*1.7,L=[...N].filter(n=>n!==focus&&n!==prise).sort((a,b)=>(vif(a)-vif(b))||a.z-b.z);if(focus)L.push(focus);if(prise&&prise!==focus)L.push(prise);
  for(const n of L){const x=n.sx,y=n.sy,s=n.ss;if(n.a<.03||x<-s||x>W+s||y<-s||y>H+s)continue;const c=teinte(n.hub);
    if(etat!=='maison'&&nu){if(jv)while(QS.length&&(QS[0].z<n.z||n===focus))soleil(QS.shift(),t,em);bille(n,x,y,s,c,jv,vif(n));continue}
    if(n.im<.98){const r=Math.max(1.1,(n.im>.02?Math.min(s,12):s)/2),a=n.a*(1-pas(n.im,.5,1));if(fr>.3){g.globalAlpha=a*.75;g.fillStyle='#ff3b30';g.beginPath();g.arc(x-fr,y,r,0,7);g.fill();g.fillStyle='#2f7bff';g.beginPath();g.arc(x+fr,y,r,0,7);g.fill()}g.globalAlpha=a;g.fillStyle=te(c,94,1);g.beginPath();g.arc(x,y,r,0,7);g.fill()}
    if(n.im>.02){g.globalAlpha=n.a*pas(n.im,0,.6);const h=s/2;g.imageSmoothingEnabled=s*D>70;g.drawImage(s*D>70||vif(n)?n.src:n.b1,x-h,y-h,s,s);const fo=n===focus||n===prise||n===cible;g.strokeStyle=fo?'#fff':te(c,72,.8);g.lineWidth=fo?2.4:1;g.beginPath();g.roundRect(x-h,y-h,s,s,s*.24);g.stroke()}g.globalAlpha=1}
  // catégories
  if(jv)soleils(t,em,vif);else if(nu&&!focus){hubs.forEach(h=>{const c=teinte(h),r=(vue==='etages'?7:9)*(.9+.35*al(h.i+4))*h.k*Math.max(.62,e)*Math.min(1.5,Math.sqrt(z)),a=(sel&&sel!==h?.2:sel&&vue==='reseau'?0:borne((h.z+1.2)/1.2,.45,1))*em;if(a<.02)return;g.globalAlpha=a;g.fillStyle=te(c,66,.2);g.beginPath();g.arc(h.sx,h.sy,r*1.65,0,7);g.fill();g.fillStyle=te(c,68,1);g.beginPath();g.arc(h.sx,h.sy,r,0,7);g.fill();g.globalAlpha=1});etiquettes(dt,t,e,em)}
  if(ar){g.font='12px Plex';g.textAlign='left';g.textBaseline='middle';[['Idée',-1.12],['Proches',-.42],['Ensuite',.24],['Plus loin',.9]].forEach(([w,y])=>{const Y=A.y+y*A.R*RY*.96*Math.cos(pit);g.lineWidth=4;g.strokeStyle='#14181acc';g.strokeText(w,14,Y);g.fillStyle='#ffffffc0';g.fillText(w,14,Y)})}
  parasites(dt,t)}
/* billes en pointillés, comme dans la vidéo : fabriquées une fois par couleur */
const BI=new Map();function sprite(c,g0){const k=Math.round(c)+'_'+g0;if(BI.has(k))return BI.get(k);if(BI.size>60)BI.clear();const n=144,q=toile(n),x=q.getContext('2d'),m=n/2,R=40;let G=x.createRadialGradient(m,m,g0===2?2:R*.8,m,m,m);G.addColorStop(0,te(c,g0===2?82:62,g0===2?.5:g0?.34:.2));G.addColorStop(.35,te(c,60,g0===2?.26:g0?.14:.07));G.addColorStop(1,te(c,55,0));x.fillStyle=G;x.fillRect(0,0,n,n);
  if(g0!==2){G=x.createRadialGradient(m,m,0,m,m,R);G.addColorStop(0,te(c,g0?88:72,1));G.addColorStop(.28,te(c,g0?70:52,1,60));G.addColorStop(.75,te(c,38,.96,56));G.addColorStop(1,te(c,54,.96,58));x.fillStyle=G;x.beginPath();x.arc(m,m,R,0,7);x.fill();for(let i=0;i<150;i++){const p=fib(i,150);if(p[2]<0)continue;x.fillStyle=te(c,88,.35+.6*al(i));x.beginPath();x.arc(m+p[0]*R*.95,m+p[1]*R*.95,.6+al(i+9)*1.1,0,7);x.fill()}x.strokeStyle=te(c,78,.9);x.lineWidth=1.6;x.beginPath();x.arc(m,m,R,0,7);x.stroke()}BI.set(k,q);return q}
function rond(n){if(n.rond)return n.rond;const s=n.src.width,q=toile(s),x=q.getContext('2d');x.beginPath();x.arc(s/2,s/2,s/2,0,7);x.clip();x.drawImage(n.src,-s*.06,-s*.06,s*1.12,s*1.12);const G=x.createRadialGradient(s*.4,s*.35,s*.1,s/2,s/2,s*.52);G.addColorStop(0,'rgba(255,255,255,.14)');G.addColorStop(.6,'rgba(0,0,0,0)');G.addColorStop(1,'rgba(0,0,0,.5)');x.fillStyle=G;x.fillRect(0,0,s,s);return n.rond=q}
let NL=[],QS=[];
function bille(n,x,y,s,c,jv,v){const d=s*144/80,o=n.vieux&&!v;g.globalAlpha=n.a*(o?1:.95);g.drawImage(sprite(c,o?2:0),x-d/2,y-d/2,d,d);
  if(n.im>.02&&!o){g.globalAlpha=n.a*pas(n.im,.1,.8);g.imageSmoothingEnabled=true;g.drawImage(rond(n),x-s/2,y-s/2,s,s);const f=n===focus||n===prise||n===cible;g.strokeStyle=f?'#fff':te(c,74,.95);g.lineWidth=f?2.6:1.3;g.beginPath();g.arc(x,y,s/2,0,7);g.stroke()}
  g.globalAlpha=1;if(jv&&n.a>.5&&s>17)NL.push(n)}
function liensJ(t,em,FL,vif){const al1=(a,b)=>borne((Math.min(a.z,b.z)+1.25)/1.5,.12,1)*em*(sel&&!sel.rech&&a!==sel&&b!==sel&&a.hub!==sel&&b.hub!==sel?.3:focus&&a!==focus&&b!==focus?.3:sel&&sel.rech?.35:1),tr=(a,b,c,l,k)=>{g.strokeStyle=te(c,64,al1(a,b)*k,62);g.lineWidth=l*FL;g.beginPath();g.moveTo(a.sx,a.sy);g.lineTo(b.sx,b.sy);g.stroke()};
  const w=Math.pow(z,.35);ponts.forEach(([a,b],i)=>tr(a,b,teinte(a.hub||a),(a.hub?1:1.5)*w,a.hub?.55:.85));N.forEach(n=>tr(n.hub,n,teinte(n.hub),1.05*w,.8));liens.forEach(l=>tr(N[l.a],N[l.b],48,1.8*w,1));
  if(calme||!N.length)return;for(let i=0;i<34;i++){const u=t/1900+i*.41,k=Math.floor(u),e=u-k,x=(k*37+i*53)%(N.length+ponts.length),[a,b]=x<N.length?[N[x].hub,N[x]]:ponts[x-N.length];g.globalAlpha=al1(a,b);g.fillStyle=te(teinte(a.hub||a),86,1);g.beginPath();g.arc(lerp(a.sx,b.sx,e),lerp(a.sy,b.sy,e),1.7*w,0,7);g.fill()}g.globalAlpha=1}
function soleil(h,t,em){const c=teinte(h),r=11.5*h.k*Math.pow(z,.62)*(.9+.3*al(h.i+4)),d=r*2*144/80,on=!sel&&!focus||sel===h||sel&&sel.rech,a=(on?borne((h.z+1.6)/1.5,.5,1):focus&&focus.hub===h?.6:.3)*em;h.r=r;g.globalAlpha=a;g.drawImage(sprite(c,1),h.sx-d/2,h.sy-d/2,d,d);g.strokeStyle=te(c,78,.85);g.lineWidth=1;for(let i=0;i<3;i++){g.beginPath();g.ellipse(h.sx,h.sy,r*(1.35+i*.1),r*(1.35+i*.1)*Math.abs(Math.cos(t/2600+i*1.1+h.i))*.9+r*.12,t/5200*(i%2?1:-1)+i*1.05+h.i,0,7);g.stroke()}g.globalAlpha=1}
function soleils(t,em,vif){const ord=[...hubs].sort((a,b)=>a.z-b.z);QS.forEach(h=>soleil(h,t,em));QS=[];
  const pr=[];g.textAlign='center';g.textBaseline='top';g.lineJoin='round';const ec=(x,y,w,h)=>pr.some(p=>Math.abs(p[0]-x)<(p[2]+w)/2+3&&Math.abs(p[1]-y)<(p[3]+h)/2);
  [...ord].reverse().forEach(h=>{const on=!sel&&!focus||sel===h||sel&&sel.rech;if(focus&&!on||h.sx<-40||h.sx>W+40)return;const f=borne(12.5*Math.pow(z,.3)*h.k,12,19),y=h.sy+h.r*1.45+3,n=nomDe(h).toUpperCase();g.font=`600 ${f}px Plex`;const w=g.measureText(n).width;if(!on||ec(h.sx,y+f/2,w,f))return;pr.push([h.sx,y+f/2,w,f+4]);g.globalAlpha=em*borne((h.z+1.7)/1.4,.5,1);g.shadowColor=te(teinte(h),70,1);g.shadowBlur=9*D;g.fillStyle='#fff';g.fillText(n,h.sx,y);g.shadowBlur=0;g.shadowColor='transparent';g.globalAlpha=1;ET.push([h.sx-w/2-10,y-8,w+20,f+18,h])});
  NL.sort((a,b)=>b.z-a.z).forEach(n=>{const f=borne(n.ss*.27,10.5,14),y=n.sy+n.ss/2+4;g.font=`${n===focus?'600 ':''}${f}px Plex`;const w=g.measureText(n.nom).width;if(ec(n.sx,y+f/2,w,f)||NL.some(m=>m!==n&&m.z>n.z-.25&&Math.abs(m.sx-n.sx)<m.ss/2+w*.3&&Math.abs(m.sy-y-f/2)<m.ss/2))return;pr.push([n.sx,y+f/2,w,f]);g.globalAlpha=em*borne((n.a-.4)*2,.2,1)*pas(n.ss,17,24);g.lineWidth=3;g.strokeStyle='#0c1012b0';g.strokeText(n.nom,n.sx,y);g.fillStyle='#f2f7f8';g.fillText(n.nom,n.sx,y)});NL=[];g.globalAlpha=1;g.textBaseline='middle'}
function nomPose(h,x,y,al0,sous){g.globalAlpha=al0;g.textAlign='center';g.textBaseline='middle';g.font='600 14.5px Plex';g.lineWidth=4;g.lineJoin='round';g.strokeStyle='#12161899';const n=nomDe(h),w=g.measureText(n).width;g.strokeText(n,x,y);g.fillStyle=te(teinte(h),81,1);g.fillText(n,x,y);if(sous){g.font='11.5px Plex';g.fillStyle='#ffffffb8';g.fillText(h.m.length+(h.m.length>1?' idées':' idée'),x,y+15)}g.globalAlpha=1;if(al0>.4)ET.push([x-w/2-12,y-15,w+24,sous?42:30,h])}
function etiquettes(dt,t,e,em){ // les noms sortent du réseau, tirés par un trait
  if(etat==='maison'&&!grand)return;const loin=vue==='reseau'&&!sel?1-pas(z,1.3,1.6):0,pet=etat==='maison';
  if(sel){nomPose(sel,A.x,Math.max(136,A.y-(vue==='etages'?A.R*RY*1.2:A.R*RY*z*1.22*Math.sin(.155*Math.sqrt(sel.m.length)*Math.min(1,5/Math.sqrt(sel.m.length+1)))+46)),em,true);if(vue==='reseau')return}
  if(loin<1&&!sel||vue==='etages')hubs.filter(h=>h!==sel&&h.z>-.45).sort((a,b)=>b.z-a.z).forEach(h=>{const y=h.sy-20;if(ET.some(q=>Math.abs(q[0]+q[2]/2-h.sx)<q[2]/2+nomDe(h).length*4.6&&Math.abs(q[1]+15-y)<26))return;nomPose(h,borne(h.sx,50,W-50),y,(sel?.35:1)*(vue==='etages'?1:1-loin)*em)});
  if(loin<.02||pet&&W<330)return;
  if(t-tri>450||!hubs[0]||hubs[0].fx===undefined){tri=t;const o=[...hubs].sort((a,b)=>(a.sy+(a.ht?-14:14))-(b.sy+(b.ht?-14:14))),m=Math.floor(o.length/2);[o.slice(0,m),o.slice(m)].forEach((l,b)=>{l.sort((a,c)=>a.sx-c.sx).forEach((h,i)=>{h.ht=!b;const w=Math.min(W-36,440)/l.length;h.fx=W/2-Math.min(W-36,440)/2+w*(i+.5)*(pet&&b?.76:1)-A.x;h.fy=b?1:-1})})}
  const Hh=A.R*RY*1.1+(pet?24:40);hubs.forEach(h=>{const k=h.lx===undefined?1:1-Math.exp(-dt/170);h.lx=lerp(h.lx??h.fx,h.fx,k);h.ly=lerp(h.ly??h.fy,h.fy,k);const x=A.x+h.lx,y=A.y+h.ly*Hh+(h.ly<0?-8:4),y1=y+(h.ly<0?(pet?14:28):-14),d=h.ly<0?1:-1,c=teinte(h);g.globalAlpha=loin*em*Math.min(1,Math.abs(h.ly)*1.6);g.strokeStyle=te(c,72,.95);g.lineWidth=1;g.beginPath();g.moveTo(x-20,y1);g.lineTo(x+20,y1);g.moveTo(x,y1);g.lineTo(x,y1+12*d);const v=[h.sx-x,h.sy-(y1+12*d)],l=Math.hypot(...v)||1,r=13*Math.max(.7,e)*h.k;g.lineTo(h.sx-v[0]/l*r,h.sy-v[1]/l*r);g.stroke();g.beginPath();g.arc(h.sx,h.sy,r,0,7);g.stroke();g.globalAlpha=1;nomPose(h,x,y,loin*em*Math.min(1,Math.abs(h.ly)*1.6),!pet)})}
const tmp=document.createElement('canvas'),tg=tmp.getContext('2d');let par=[],parT=0,bd=[];
function parasites(dt,t){const F=S.glitch/100;if(F<.02||calme)return;if(t-parT>110){parT=t;const n=Math.round(F*9*(1+choc*2));par=[...Array(n)].map(()=>[A.x+(Math.random()-.5)*A.R*2.7,A.y+(Math.random()-.5)*A.R*2.7,5+Math.random()**2*44,.1+Math.random()*.32]);if(Math.random()<.035*F)choc=Math.max(choc,.35);bd=choc>.05?[...Array(Math.ceil(choc*6*F+.5))].map(()=>[A.y+(Math.random()-.5)*A.R*2.1,3+Math.random()*16*F,(Math.random()-.5)*60*choc*F]):[]}
  g.fillStyle='#e4eef3';par.forEach(p=>{g.globalAlpha=p[3];g.fillRect(p[0],Math.round(p[1]),p[2],1)});g.globalAlpha=1;
  for(const[y,h,d]of bd){const Y=Math.round(y*D),Hh=Math.max(1,Math.round(h*D));if(Y<0||Y+Hh>cv.height)continue;tmp.width=cv.width;tmp.height=Hh;tg.drawImage(cv,0,Y,cv.width,Hh,0,0,cv.width,Hh);g.setTransform(1,0,0,1,0,0);g.clearRect(0,Y,cv.width,Hh);g.drawImage(tmp,Math.round(d*D),Y);g.globalCompositeOperation='lighter';g.globalAlpha=.3;g.drawImage(tmp,Math.round((d+5)*D),Y);g.globalAlpha=1;g.globalCompositeOperation='source-over';g.setTransform(D,0,0,D,0,0)}choc=Math.max(0,choc-dt/520)}
function tour(t){const dt=Math.min(40,t-der||16);der=t;requestAnimationFrame(tour);
  const Z=zone(),k=calme||!A?1:1-Math.exp(-dt/110);A=A?{x:lerp(A.x,Z.x,k),y:lerp(A.y,Z.y,k),R:lerp(A.R,Z.R,k)}:Z;
  energie(t,dt);if(edit)cadres();if(etat==='atelier')return;
  if(!doigts.size||mode!=='zoom'){z=Math.abs(z-bz)<.002?bz:z*Math.exp(Math.log(bz/z)*k);if(bz<1.2||focus){px*=1-k*.6;py*=1-k*.6}}
  if(butR){yaw=lerp(yaw,butR[0],k);pit=lerp(pit,butR[1],k);if(Math.abs(yaw-butR[0])+Math.abs(pit-butR[1])<.002)butR=null}
  else if(elan&&!doigts.size){yaw+=elan.x*dt;pit=borne(pit+elan.y*dt,-1.45,1.45);const f=Math.exp(-dt/480);elan.x*=f;elan.y*=f;if(Math.hypot(elan.x,elan.y)<.00012)elan=null}
  else if(!doigts.size&&!calme&&!focus&&etat!=='page')yaw+=dt*(sel?.00007:.00011);
  if(vue==='grille'){if(!doigts.size){gy+=gv*dt;gv*=Math.exp(-dt/320)}if(!doigts.size||true)gy=borne(gy,0,gmax||0)}
  const kq=calme?1:1-Math.exp(-dt/140);N.forEach(n=>{if(n.att>0){n.att-=dt;if(n.att<=0){SON.tombe();vibre(6)}return}for(let i=0;i<3;i++)n.q[i]+=(n.qt[i]-n.q[i])*kq});hubs.forEach(h=>{for(let i=0;i<3;i++)h.q[i]+=(h.qt[i]-h.q[i])*kq});
  const pv=J()?focus?focus.q:sel&&!sel.rech?sel.q:[0,0,0]:[0,0,0],kv=calme?1:1-Math.exp(-dt/150);piv=piv.map((v,i)=>lerp(v,pv[i],kv));
  if(mel<1)mel=Math.min(1,mel+dt/560);const cn=Math.round(yaw/.24);if(cn!==cran){cran=cn;if(doigts.size||elan){SON.cran();if(doigts.size)vibre(3)}}
  dessine(dt,t)}

/* ---- gestes sur le réseau ---- */
const doigts=new Map();let mode=null,dep=null,min=0,tourne=0,avertit=0;
function sous(x,y,sauf){let r=null,d=1e9;for(const n of N){if(n===sauf||n.a<.12)continue;const e=Math.hypot(n.sx-x,n.sy-y),m=Math.max(n.ss*.6,n.im>.5?16:13),v=e-n.a*14-n.z*3;if(e<m&&v<d){d=v;r=n}}return r}
const surNom=(x,y)=>{const e=ET.find(e=>x>e[0]-4&&x<e[0]+e[2]+4&&y>e[1]-6&&y<e[1]+e[3]+6);if(e)return e[4];if(vue==='grille'||focus)return null;let r=null,d=22;for(const h of hubs){const q=Math.hypot(h.sx-x,h.sy-y);if(q<d&&h.z>-.5){d=q;r=h}}return r};
const vise=(x,y)=>{const n=sous(x,y),h=J()&&n&&n.im>.5&&Math.hypot(n.sx-x,n.sy-y)<n.ss/2?null:surNom(x,y);return[h,h?null:n]};
const paire=()=>{const[a,b]=[...doigts.values()];return{d:Math.hypot(a.x-b.x,a.y-b.y),t:Math.atan2(b.y-a.y,b.x-a.x),x:(a.x+b.x)/2,y:(a.y+b.y)/2}};
const dansW=(x,y)=>{const r=$('widget').getBoundingClientRect();return x>r.left&&x<r.right&&y>r.top&&y<(grand?r.bottom:$('wi').getBoundingClientRect().bottom)&&(grand||x<$('wi').getBoundingClientRect().right)};
const ZG=[cv,$('widget')],sur=(t,f)=>ZG.forEach(z=>z.addEventListener(t,f));
sur('pointerdown',e=>{if(e.target.closest('#wl'))return;e.preventDefault();$('cherche').blur();if(edit||etat==='maison'&&!doigts.size&&!dansW(e.clientX,e.clientY))return;try{e.currentTarget.setPointerCapture(e.pointerId)}catch(_){}
  doigts.set(e.pointerId,{x:e.clientX,y:e.clientY});butR=elan=null;clearTimeout(min);const x=e.clientX,y=e.clientY;
  if(doigts.size===1){mode='attente';dep={x,y,vx:0,vy:0,lt:e.timeStamp};gv=0;if(etat==='maison')return;const[h,n]=vise(x,y);
    min=setTimeout(()=>{if(mode!=='attente')return;if(h){mode='fini';vibre(20);SON.ok();palette(h)}else if(n){mode='prise';prise=n;vibre(18);SON.prend()}else if(!focus&&(!sel||J()&&!sel.rech)&&vue!=='grille'){mode='fini';vibre([20,40,20]);SON.ok();modifier(true)}},h||n?420:620)}
  else if(doigts.size===2&&mode!=='prise'){const p=paire();mode='deux';dep={...p,z0:z,ld:p.d,lt:p.t,lx:p.x,ly:p.y,rot:0};tourne=0}});
sur('pointermove',e=>{const f=doigts.get(e.pointerId);if(!f)return;const dx=e.clientX-f.x,dy=e.clientY-f.y;f.x=e.clientX;f.y=e.clientY;
  if(mode==='attente'&&Math.hypot(f.x-dep.x,f.y-dep.y)>9){clearTimeout(min);mode='bouge';}
  if(mode==='bouge'){const d=Math.max(1,e.timeStamp-dep.lt);dep.lt=e.timeStamp;if(vue==='grille'){gy-=dy;dep.vy=lerp(dep.vy,-dy/d,.4)}else{const q=A.R*z*1.05;yaw+=dx/q;pit=borne(pit-dy/q,-1.45,1.45);dep.vx=lerp(dep.vx,dx/q/d,.4);dep.vy=lerp(dep.vy,-dy/q/d,.4)}}
  if(mode==='prise'){prise.sx=f.x;prise.sy=f.y;const c=sous(f.x,f.y,prise);if(c!==cible){cible=c;if(c)vibre(8)}}
  if(/deux|zoom|rotation/.test(mode)&&doigts.size>=2){const p=paire();let r=p.t-dep.lt;r=Math.atan2(Math.sin(r),Math.cos(r));dep.rot+=r;dep.lt=p.t;const zz=Math.abs(Math.log(p.d/dep.d));
    if(mode==='deux'){if(zz>.13)mode='zoom';else if(Math.abs(dep.rot)>.26&&dep.d>80&&etat!=='maison'){mode='rotation';dep.rot=Math.sign(dep.rot)*.5}}
    if(mode==='rotation'){const q=Math.trunc(dep.rot/.5);if(q!==tourne){const v=VUES[(VUES.indexOf(vue)+Math.sign(q-tourne)+3)%3];tourne=q;changer(v);dire({reseau:'Réseau',etages:'Étages',grille:'Grille'}[v])}}
    if(mode==='zoom'){if(etat==='maison'){if(!grand&&p.d>dep.d*1.25){grandir(true);mode='fini'}else if(grand&&p.d<dep.d/1.3&&z<1.1){grandir(false);mode='fini'}}
      if(mode==='zoom'&&vue!=='grille'){const nz=borne(z*p.d/dep.ld,.7,7),q=nz/z;px=(p.x-A.x)-(p.x-A.x-px)*q+(p.x-dep.lx);py=(p.y-A.y)-(p.y-A.y-py)*q+(p.y-dep.ly);z=bz=nz;if(z<1.25){px*=.85;py*=.85}if(vue==='reseau'){if(focus&&z<2.2){focus=null;fiche(null)}if(sel&&!sel.rech&&z<1.35)sel=null}}}
    dep.ld=p.d;dep.lx=p.x;dep.ly=p.y}});
function fin(e){if(!doigts.has(e.pointerId))return;const f=doigts.get(e.pointerId);doigts.delete(e.pointerId);clearTimeout(min);
  if(mode==='prise'&&!doigts.size){const n=prise,c=e.type==='pointercancel'?null:cible;prise=cible=null;transitionUn(n);if(c){const k=liens.findIndex(l=>l.a===n.i&&l.b===c.i||l.b===n.i&&l.a===c.i);if(k>=0){liens.splice(k,1);dire('Lien enlevé')}else{liens.push({a:n.i,b:c.i,main:1});dire('Reliées')}S.liensM=liens.filter(l=>l.main&&N[l.a].id&&N[l.b].id).map(l=>[N[l.a].id,N[l.b].id]);garde();SON.ok();vibre([15,40,15]);centrer(c)}}
  else if(mode==='attente'&&e.type==='pointerup'){if(etat==='maison'){const n=grand&&sous(f.x,f.y);entrer();if(n)centrer(n)}
    else{const[h,n]=vise(f.x,f.y);if(h)choisir(h);else if(n){SON.prend();vibre(8);centrer(n)}else if(focus)lacher();else if(sel)choisir(sel)}}
  else if(mode==='bouge'&&!doigts.size){if(vue==='grille')gv=e.timeStamp-dep.lt<60?dep.vy:0;else if(e.timeStamp-dep.lt<60&&!calme)elan={x:dep.vx,y:dep.vy}}
  else if(mode==='zoom'&&!doigts.size&&z<1.12)bz=1;
  mode=doigts.size?'attend':null}
const transitionUn=n=>{const v=n.sx,w=n.sy;N.forEach(m=>{m.x0=m.sx;m.y0=m.sy;m.s0=m.ss});n.x0=v;n.y0=w;mel=calme?1:0};
for(const t of['pointerup','pointercancel'])sur(t,fin);
cv.addEventListener('wheel',e=>{e.preventDefault();if(vue==='grille')gy+=e.deltaY;else bz=borne(bz*Math.exp(-e.deltaY*.0016),.7,7)},{passive:false});
for(const t of['touchstart','touchmove','contextmenu'])for(const i of['c','orbe','menu','volet','cadres','wi'])$(i).addEventListener(t,e=>i==='menu'&&t==='touchstart'||i==='volet'&&t==='touchstart'||e.preventDefault(),{passive:false});

/* ---- haut, notifications, menu, volet ---- */
const SV=p=>`<svg viewBox="0 0 24 24">${p}</svg>`,I={reseau:SV('<circle cx="12" cy="12" r="2.5"/><circle cx="5" cy="5" r="1.7"/><circle cx="19" cy="6" r="1.7"/><circle cx="4.5" cy="17" r="1.7"/><circle cx="18" cy="19" r="1.7"/><path d="m10.200 10.200-4-4M14 10.500l3.600-3.300M9.800 13.200l-3.800 2.900M13.700 13.900l3.200 3.700"/>'),etages:SV('<circle cx="12" cy="4.500" r="2"/><circle cx="6" cy="12" r="2"/><circle cx="18" cy="12" r="2"/><circle cx="3.500" cy="20" r="1.300"/><circle cx="9" cy="20" r="1.300"/><circle cx="15" cy="20" r="1.300"/><circle cx="20.500" cy="20" r="1.300"/><path d="M10.600 6 7.300 10.400M13.400 6l3.300 4.400"/>'),grille:SV('<rect x="4" y="4" width="6.500" height="6.500" rx="1.500"/><rect x="13.500" y="4" width="6.500" height="6.500" rx="1.500"/><rect x="4" y="13.500" width="6.500" height="6.500" rx="1.500"/><rect x="13.500" y="13.500" width="6.500" height="6.500" rx="1.500"/>'),
 loupe:SV('<circle cx="10.500" cy="10.500" r="6.500"/><path d="m15.500 15.500 5 5"/>'),plus:SV('<path d="M12 5v14M5 12h14"/>'),x:SV('<path d="M6 6l12 12M18 6 6 18"/>'),projets:SV('<path d="M12 3l8 4.500v9L12 21l-8-4.500v-9zM4 7.500l8 4.500 8-4.500M12 12v9"/>'),faire:SV('<path d="m4 7 2 2 3-4M4 17l2 2 3-4M13 7h7M13 17h7"/>'),planifier:SV('<rect x="4" y="5" width="16" height="15" rx="3"/><path d="M4 10h16M8.500 3v4M15.500 3v4"/>'),ia:SV('<circle cx="12" cy="12" r="3"/><circle cx="12" cy="4" r="1.700"/><circle cx="19" cy="8" r="1.700"/><circle cx="19" cy="16" r="1.700"/><circle cx="12" cy="20" r="1.700"/><circle cx="5" cy="16" r="1.700"/><circle cx="5" cy="8" r="1.700"/><path d="M12 9V5.700M14.600 10.500l2.900-1.700M14.600 13.500l2.900 1.700M12 15v3.300M9.400 13.500l-2.900 1.700M9.400 10.500 6.500 8.800"/>'),env:SV('<path d="M12 19V5M6 11l6-6 6 6"/>'),img:SV('<rect x="4" y="5" width="16" height="14" rx="3"/><path d="m5 17 5-5 4 4 2-2 3 3"/>'),sup:SV('<path d="M5 7h14M10 4h4M7 7l1 13h8l1-13"/>'),perso:SV('<circle cx="12" cy="8" r="4"/><path d="M4.500 20c1-4 4-5.500 7.500-5.500s6.500 1.500 7.500 5.500"/>'),reglages:SV('<path d="M4 8h9M19 8h1M4 16h1M11 16h9"/><circle cx="16" cy="8" r="2.500"/><circle cx="8" cy="16" r="2.500"/>')};
const el=(t,c,x)=>{const e=document.createElement(t);if(c)e.className=c;if(x!=null)e.textContent=x;return e},bo=(c,x,f,h)=>{const b=el('button',c,x);if(h)b.innerHTML=h;b.onclick=f;return b};
$('vues').append(...VUES.map(v=>{const b=bo('eq','',()=>changer(v),I[v]+`<span>${{reseau:'Idées',etages:'Étages',grille:'Grille'}[v]}</span>`);b.dataset.v=v;b.setAttribute('aria-label',{reseau:'Réseau',etages:'Étages',grille:'Grille'}[v]);return b}));
const onglets=()=>{placeO();document.querySelectorAll('#vues button').forEach(b=>b.setAttribute('aria-pressed',b.dataset.v===vue))};
$('versch').innerHTML=I.loupe;$('plus').innerHTML=I.plus;$('px').innerHTML=$('fx').innerHTML=I.x;$('fsup').innerHTML=I.sup;
$('versch').onclick=()=>{const o=$('cherche').hidden;$('cherche').hidden=!o;$('vues').hidden=o;$('versch').innerHTML=o?I.x:I.loupe;if(o)$('cherche').focus();else{$('cherche').value='';if(sel&&sel.rech)choisir(sel)}};
$('cherche').oninput=()=>{const q=$('cherche').value.trim().toLowerCase();if(!q){if(sel)choisir(sel);return}const m=N.filter(n=>(n.nom+' '+nomDe(n.hub)).toLowerCase().includes(q));dire(m.length+(m.length>1?' images':' image'));focus=null;fiche(null);if(vue==='grille')changer('reseau');if(!m.length)return;sel={rech:1,cle:q,auto:200,m,d:m[0].d,z:1};placer();if(vue==='reseau'){bz=1}};
$('cherche').onkeydown=e=>e.key==='Enter'&&$('cherche').blur();
const PR=()=>S.pr,suiteP=i=>PR()[i]&&PR()[i].e[PR()[i].f];
let NOTES=[],iN=0;const NF=()=>{const l=[];if(!roleP('cerveau'))l.push(['Installe un cerveau pour commencer',()=>membre('cerveau')]);else if(!roleP('ecouter'))l.push(['Installe « Écouter » pour me parler',()=>membre('ecouter')]);if(triN)l.push([triN+(triN>1?' images à ranger : installe « Voir »':' image à ranger : installe « Voir »'),()=>membre('voir')]);if(!mienne)l.push(['Exemples. Touche + pour tes images',()=>$('plus').click()]);
  const t=S.taches.filter(t=>!t.ok&&t.j===0).sort((a,b)=>(a.h??99)-(b.h??99));if(t[0])l.push([(t[0].h!=null?t[0].h+' h : ':'À faire : ')+t[0].t,()=>page('faire')]);PR().forEach((p,i)=>suiteP(i)&&l.push([p.n+' : '+suiteP(i).toLowerCase(),()=>projet(i)]));if(!l.length)l.push(['Rien de prévu. Dis-moi ce que tu veux faire',()=>page('discussion')]);return l};
const note=()=>{NOTES=NF();iN%=NOTES.length;$('note').firstChild.textContent=NOTES[iN][0];$('note').lastChild.textContent=NOTES.length>1?(iN+1)+' / '+NOTES.length:''};setInterval(()=>{iN++;note()},6500);$('note').onclick=()=>{SON.prend();NOTES[iN][1]()};
const MN=[['projets','Projets',()=>PR().length?PR().length+' en cours':'aucun'],['faire','À faire',()=>{const n=S.taches.filter(t=>!t.ok&&t.j===0).length;return n+" aujourd'hui"}],['planifier','Planifier',()=>{const t=S.taches.filter(t=>!t.ok&&t.j===0&&t.h!=null).sort((a,b)=>a.h-b.h)[0];return t?t.h+':00':'rien de prévu'}],['perso','Perso',()=>'briefing, récap'],['ia','IA',()=>RL.filter(r=>r.s.etat==='pret').length+' prêtes'],['reglages','Réglages',()=>'sons, clics']];
let glisse=false;const MB=MN.map(([k,n])=>{const b=bo('','',()=>{if(!glisse)page(k)},I[k]);b.append(n);b.dataset.p=k;return b});$('menu').lastElementChild.append(...MB);
function volet(o){const v=$('volet');v.textContent='';v.append(el('i','bar'),...[['discussion','Discussion',()=>S.dis.length?'reprendre':'nouvelle'],...MN].map(([k,n,f])=>{const b=bo('','',()=>{if(glisse)return;volet(false);page(k)},I[k]||I.env);b.append(el('b','',n),el('small','',f()));return b}));v.style.transform=o?'none':'';B.classList.toggle('voletee',o);v.inert=!o;if(o){SON.prend();vibre(10)}}
let vo=null;function tireur(e0,ouv){e0.addEventListener('pointerdown',e=>{vo={y:e.clientY,id:e.pointerId,ouv,on:false,vy:0,l:e.clientY,t:e.timeStamp};glisse=false});
  e0.addEventListener('pointermove',e=>{if(!vo||vo.id!==e.pointerId)return;const d=e.clientY-vo.y,v=$('volet');if(!vo.on&&Math.abs(d)>8&&(vo.ouv?d>0:d<0)){vo.on=glisse=true;if(!vo.ouv){volet(true);B.classList.add('voletee')}v.classList.add('tire');try{e0.setPointerCapture(e.pointerId)}catch(_){}}if(vo.on){const h=v.offsetHeight+30;vo.vy=(e.clientY-vo.l)/Math.max(1,e.timeStamp-vo.t);vo.l=e.clientY;vo.t=e.timeStamp;vo.p=borne(vo.ouv?d:h+d*1.25,0,h);v.style.transform=`translateY(${vo.p}px)`}});
  const f=()=>{if(!vo)return;const q=vo;vo=null;if(q.on){const v=$('volet');v.classList.remove('tire');const h=v.offsetHeight+30,o=q.vy<-.25||q.vy<.35&&q.p<h*.6;v.style.transform=o?'none':'';B.classList.toggle('voletee',o);v.inert=!o;vibre(8);setTimeout(()=>glisse=false,60)}};e0.addEventListener('pointerup',f);e0.addEventListener('pointercancel',f)}
tireur($('menu'),false);tireur($('volet'),true);addEventListener('pointerdown',e=>{if(B.classList.contains('voletee')&&!$('volet').contains(e.target)&&!$('menu').contains(e.target))volet(false)},true);

/* ---- écrans ---- */
function etatE(e){etat=e;B.dataset.e=e;B.classList.toggle('sansboule',e==='page'&&pageK==='reglages');$('page').hidden=e!=='page';$('maison').hidden=e!=='maison';$('atelier').hidden=e!=='atelier';B.dataset.p0=e==='page'?pageK:'';$('saisie').hidden=pageK!=='discussion'||e!=='page';if(et==='ecoute')arrete();fondE();if(N.length)placer();document.querySelectorAll('#menu button').forEach(b=>b.setAttribute('aria-pressed',e==='page'&&b.dataset.p===pageK));placeO()}
let fD=-1;const fondE=()=>{const v=etat==='maison'?0:Math.min(.94,S.sombre/100*.9+(etat==='page'?.26:0));if(v===fD)return;fD=v;if(window.Pont&&!window.FAUX){$('fond').style.opacity=0;pont({a:'fond',v})}else $('fond').style.opacity=v};
let pageK='';const co=$('corps'),met=(...e)=>co.append(...e);
function idees(){pageK='';if(etat==='maison')grandir(false);etatE('idees')}
$('px').onclick=()=>{SON.prend();if(retour){const r=retour;retour=null;r()}else idees()};let retour=null;
function page(k,ti){if(focus)lacher();retour=null;pageK=k;etatE('page');$('tete').firstChild.textContent=ti||{projets:'Projets',faire:'À faire',planifier:'À faire',perso:'Perso',reglages:'Réglages',ia:'IA',discussion:'Discussion'}[k];co.textContent='';co.scrollTop=0;SON.prend();vibre(8);({projets:pProjets,faire:()=>pFaire(false),planifier:()=>pFaire(true),perso:pPerso,reglages:pReglages,ia:pIA,discussion:pDis}[k]||(()=>{}))()}
function pProjets(){const d=el('div','rg'),a=champ('Nouveau projet',v=>{PR().push({n:v,k:te(Math.round(al(PR().length+60)*360),72,1),e:[],f:0});garde();SON.ok();projet(PR().length-1)});met(a);PR().forEach((p,i)=>{const b=bo('pj','',()=>projet(i)),j=el('div','jg');j.style.setProperty('--k',p.k);p.e.forEach((_,x)=>j.append(el('i',x<p.f?'ok':'')));b.append(el('b','',p.n),j,el('small','',p.e.length?`${p.f} / ${p.e.length}, `+(suiteP(i)?'ensuite : '+suiteP(i).toLowerCase():'fini'):'Ajoute les étapes'));met(b)});if(!PR().length)met(el('p','petit','Écris un nom de projet, puis ses étapes. Mon IA en tient compte quand tu lui parles.'))}
function champ(p,ok){const a=el('input','eq ch');a.placeholder=p;a.setAttribute('aria-label',p);const d=el('div','rg'),f=()=>{const v=a.value.trim();if(v)ok(v)};a.onkeydown=e=>e.key==='Enter'&&f();const b=bo('ic eq','',f,I.plus);b.setAttribute('aria-label','Ajouter');a.style.flex=1;d.append(a,b);d.ch=a;return d}
function projet(i){const p=PR()[i];page('projets',p.n);retour=()=>page('projets');co.textContent='';const j=el('div','jg');j.style.setProperty('--k',p.k);met(j);const L=el('div');met(L);const maj=()=>{j.textContent='';p.e.forEach((_,x)=>j.append(el('i',x<p.f?'ok':'')));L.textContent='';p.e.forEach((e,x)=>{const l=bo('lg'+(x<p.f?' fait':''),'',()=>{p.f=x<p.f?x:x+1;garde();x<p.f?(SON.ok(),vibre([12,30,12])):SON.prend();maj();note()});l.append(el('i','co',x<p.f?'✓':''),el('span','',e));L.append(l)});L.append(champ('Ajouter une étape',v=>{p.e.push(v);garde();SON.ok();maj();L.querySelector('input').focus()}));const d=el('div','rg');d.append(bo('bt eq','Mode atelier',()=>atelier(i)),bo('bt eq','Supprimer',e=>deux(e.target,()=>{PR().splice(i,1);garde();note();page('projets')})));L.append(d)};maj()}
const deux=(b,f)=>{if(b.dataset.sur)return f();b.dataset.sur=1;const t=b.textContent;b.textContent='Sûr ?';setTimeout(()=>{delete b.dataset.sur;b.textContent=t},2500)};
let veille=null;function atelier(i){try{navigator.wakeLock&&navigator.wakeLock.request('screen').then(v=>veille=v,()=>{})}catch(_){}const z=$('atelier'),maj=()=>{const t=new Date;z.textContent='';z.append(el('h1','',t.getHours()+':'+String(t.getMinutes()).padStart(2,'0')),el('p','',suiteP(i)||PR()[i].n+' : fini'));if(suiteP(i))z.append(bo('eq','Étape faite',()=>{PR()[i].f++;garde();SON.ok();vibre([20,40,20]);note();maj()}));z.append(bo('eq','Quitter',()=>{if(veille){veille.release();veille=null}projet(i)}))};etatE('atelier');maj()}
/* à faire et planning, mêmes tâches partout */
const JR=i=>{const d=new Date;d.setDate(d.getDate()+i);return d};let jS=0;
function ligneT(t,maj){const l=bo('lg'+(t.ok?' fait':''),'',()=>{t.ok=t.ok?0:1;garde();t.ok?(SON.ok(),vibre([12,30,12])):SON.prend();maj()});l.append(el('i','co',t.ok?'✓':''),el('span','',t.t),el('em','',t.h!=null?t.h+':00':t.j===1&&maj===listeW?'demain':''));return l}
function pFaire(plan){co.textContent='';const s=el('div','sg');[['Liste',false],['Planifier',true]].forEach(([n,v])=>{const b=bo('eq',n,()=>{SON.cran();vibre(6);pageK=v?'planifier':'faire';document.querySelectorAll('#menu button').forEach(b=>b.setAttribute('aria-pressed',b.dataset.p===pageK));pFaire(v)});b.setAttribute('aria-pressed',v===plan);s.append(b)});met(s);if(plan)return pPlan();
  const a=el('input','eq');a.id='ajout';a.placeholder='Ajouter une tâche';a.setAttribute('aria-label','Ajouter une tâche');const d=el('div','rg'),ok=()=>{const v=a.value.trim();if(!v)return;S.taches.push({t:v,j:0,h:null,c:Math.round(al(S.taches.length+40)*360)});garde();SON.ok();pFaire(false)};a.onkeydown=e=>e.key==='Enter'&&ok();const b=bo('ic eq','',ok,I.plus);b.setAttribute('aria-label','Ajouter');d.append(a,b);met(d);
  [["Aujourd'hui",t=>t.j===0],['Demain',t=>t.j===1],['Plus tard',t=>t.j>1]].forEach(([n,f])=>{const l=S.taches.filter(f);if(!l.length)return;met(el('h2','',n));l.sort((a,b)=>(a.ok||0)-(b.ok||0)||(a.h??99)-(b.h??99)).forEach(t=>met(ligneT(t,()=>pFaire(false))))})}
function pPlan(){const g0=el('div');g0.id='jours';for(let i=0;i<7;i++){const d=JR(i),b=bo('eq','',()=>{jS=i;SON.cran();vibre(5);pFaire(true)});b.append(d.toLocaleDateString('fr',{weekday:'short'}).slice(0,3),el('b','',d.getDate()));b.setAttribute('aria-pressed',i===jS);g0.append(b)}
  const lb=el('div');lb.id='libres';const he=el('div');he.id='heures';for(let h=6;h<24;h++){const p=el('p','',h+':00');p.dataset.h=h;he.append(p)}const lr=S.taches.filter(t=>!t.ok&&t.h==null);met(g0,el('h2','',lr.length?'À placer, glisse sur une heure':'Glisse une tâche pour la changer d\'heure'),lb,he);
  const bloc=t=>{const b=el('div','tk',t.t);b.style.setProperty('--h',t.c);if(t.h!=null){b.style.top=(t.h-6)*56+3+'px';b.style.height='50px'}
    b.onpointerdown=e=>{e.preventDefault();b.setPointerCapture(e.pointerId);const r=b.getBoundingClientRect(),ox=e.clientX-r.left,oy=e.clientY-r.top;let vis=null;const f=b.cloneNode(true);f.classList.add('pris');f.style.cssText+=`;width:${Math.min(r.width,250)}px;height:50px;left:0;top:0;right:auto`;B.append(f);b.style.opacity=.25;vibre(15);SON.prend();const po=e=>{f.style.left=borne(e.clientX-Math.min(ox,230),4,W-150)+'px';f.style.top=e.clientY-oy-14+'px';const c=co.getBoundingClientRect();if(e.clientY>c.bottom-60)co.scrollTop+=9;if(e.clientY<c.top+50)co.scrollTop-=9;let n=null;he.querySelectorAll('p').forEach(p=>{const q=p.getBoundingClientRect();if(e.clientY>=q.top&&e.clientY<q.bottom&&e.clientY>c.top)n=p});if(n!==vis){vis&&vis.classList.remove('vise');n&&n.classList.add('vise');vis=n;if(n){SON.cran();vibre(6)}}};po(e);b.onpointermove=po;b.onpointerup=b.onpointercancel=e=>{f.remove();if(vis&&e.type==='pointerup'){t.h=+vis.dataset.h;t.j=jS;garde();SON.ok();vibre([12,30,12])}const y=co.scrollTop;pFaire(true);co.scrollTop=y}};return b};
  lr.forEach(t=>lb.append(bloc(t)));S.taches.filter(t=>!t.ok&&t.h!=null&&t.j===jS).forEach(t=>he.append(bloc(t)))}
function lig(t,p,e){const l=el('div','lg'),s=el('span','',t);if(p)s.append(el('small','',p));l.append(s);if(e)l.append(el('em','',e));return l}
function pPerso(){const d=el('div','rg');d.append(bo('bt eq','Briefing',()=>{const l=S.taches.filter(t=>!t.ok&&t.j===0).sort((a,b)=>(a.h??99)-(b.h??99));demander(l.length?'Fais-moi le briefing de ma journée, court.':'Je n\'ai rien de prévu aujourd\'hui. Propose-moi quoi avancer.','cerveau')}),bo('bt eq','Récap du soir',()=>demander('Fais le récap de ma journée : ce qui est fait, ce qui reste.','cerveau')));met(d,el('h2','','Pas encore branché'),lig('Mails triés','Il faudra ton accord et ta connexion'),lig('Rappels selon le lieu','Demande la position du téléphone'),lig('Pièces à acheter','Il faut d\'abord le membre Internet'))}
function barre(k,t,mi,ma,f){const l=el('label','gl'),r=el('input');r.type='range';r.min=mi;r.max=ma;r.value=S[k];let q=0;r.oninput=()=>{S[k]=+r.value;garde();const x=Math.round((r.value-mi)/(ma-mi)*14);if(x!==q){q=x;SON.cran();vibre(4)}f&&f()};l.append(el('span','',t),r);return l}
function pReglages(){const sw=(k,t,p,f)=>{const l=bo('lg'+(S[k]?' on':''),'',()=>{S[k]=S[k]?0:1;l.classList.toggle('on',!!S[k]);l.setAttribute('aria-checked',!!S[k]);garde();f&&f();SON.prend();vibre(10)}),s=el('span','',t);s.append(el('small','',p));l.setAttribute('role','switch');l.setAttribute('aria-checked',!!S[k]);l.append(s,el('i','sw'));met(l)};
  const li=(t,p,f)=>{const l=bo('lg','',f),s=el('span','',t);s.append(el('small','',p));l.append(s);met(l)};
  met(el('h2','','À essayer'));li('Écran d\'accueil','Aperçu, pas encore un vrai widget',()=>maison());li('Modifier la disposition','Déplacer, agrandir',()=>{idees();if(vue==='grille')changer('reseau');modifier(true)});li('Performances','Temps, vitesse, chauffe, erreurs',pPerf);li('Test de vitesse','L\'ancien écran de mesure',()=>pont({a:'test'}));pCor();pModules();
  met(el('h2','','Sensations'));sw('vibre','Clics','Petites vibrations');sw('son','Sons','Clics de vieille télé');sw('parle','Voix','Elle lit ses réponses');sw('tele','Lignes d\'écran','Façon tube cathodique',tele);
  met(el('h2','','Image'),barre('glitch','Glitch',0,100),barre('taille','Taille idées',0,100),barre('fil','Fils',0,100),barre('sombre','Fond sombre',0,100,fondE),el('h2','','Caractère'),barre('humour','Humour',0,100),barre('franchise','Franchise',0,100),el('h2','','Gestes'));
  [['Un doigt','fait tourner'],['Écarter, pincer','zoome : les billes deviennent tes images'],['Tourner deux doigts','change de vue'],['Taper une image','ouvre sa fiche'],['Taper une catégorie','vole jusqu\'à elle'],['Appui long sur un nom','change sa couleur'],['Appui long sur une image','la relie à une autre'],['Appui long dans le vide','modifie la disposition'],['Monter depuis le menu','ouvre le volet'],['Boule : maintenir','parler, puis glisser en bas pour verrouiller']].forEach(q=>met(lig(...q)));const r=el('div','rg');r.append(bo('bt eq','Tout remettre à zéro',()=>{const g0={};['taches','pr','modules','dis','perf','cor','liensM','hue','nom'].forEach(k=>g0[k]=S[k]);S=Object.assign(DEF(),g0);garde();appliquer();idees();dire('Remis à zéro')}));met(r)}
const tele=()=>$('tele').hidden=!S.tele;

/* ---- fiche ---- */
function fiche(n){const f=$('fiche');B.classList.toggle('fichee',!!n);if(!n){f.hidden=true;placeO();return}const av=f.hidden,x=n.sx,y=n.sy,s=n.ss||20;f.hidden=false;const q=$('fimg').getContext('2d');q.clearRect(0,0,360,360);q.imageSmoothingQuality='high';q.drawImage(n.gros?n.gros():n.src,0,0,360,360);$('fnom').textContent=n.nom;$('fdesc').textContent='';if(n.id){$('fdesc').textContent=n.desc||'Pas encore regardée.';if(n.lien)$('fdesc').append(document.createElement('br'),bo('','Ouvrir le lien',()=>pont({a:'ouvrir',u:n.lien})))}else $('fdesc').textContent='Image d\'exemple.';$('fsup').hidden=!n.id;$('fsup').onclick=()=>pont({a:'supprimerIdee',id:n.id});$('fcat').textContent=nomDe(n.hub);f.style.setProperty('--k',te(teinte(n.hub),80,1));$('fcat').onclick=()=>choisir(n.hub);
  $('fliens').textContent='';voisins(n.i).slice(0,4).forEach(j=>{const o=N[j],k=toile(100);k.getContext('2d').drawImage(o.src,0,0,100,100);const b=bo('','',()=>{SON.prend();vibre(8);centrer(o)});b.setAttribute('aria-label',o.nom);b.append(k);$('fliens').append(b)});
  if(!calme){const r=$('fimg').getBoundingClientRect();$('fimg').animate([{transform:`translate(${x-s/2-r.left}px,${y-s/2-r.top}px) scale(${s/r.width})`},{transform:'none'}],{duration:430,easing:'cubic-bezier(.2,.8,.2,1)'})}placeO()}
$('fx').onclick=()=>{SON.prend();lacher()};

/* ---- couleur d'une catégorie ---- */
function panneau(o){$('pan').hidden=!o;$('pan').textContent=''}
function palette(h){B.classList.add('teinte');panneau(1);const p=$('pan'),nm=el('input');nm.id='cnom';nm.value=nomDe(h);nm.setAttribute('aria-label','Nom de la catégorie');nm.oninput=()=>{S.nom[h.cle]=nm.value.trim();garde()};nm.onkeydown=e=>e.key==='Enter'&&nm.blur();
  const r=toile(276),x=r.getContext('2d');r.id='roue';const de=()=>{x.clearRect(0,0,276,276);for(let i=0;i<180;i++){x.strokeStyle=te(i*2,67,1);x.lineWidth=46;x.beginPath();x.arc(138,138,106,(i*2-91.5)/57.296,(i*2-88)/57.296);x.stroke()}const a=(teinte(h)-90)/57.296,X=138+106*Math.cos(a),Y=138+106*Math.sin(a);x.fillStyle='#fff';x.beginPath();x.arc(X,Y,31,0,7);x.fill();x.fillStyle=te(teinte(h),67,1);x.beginPath();x.arc(X,Y,24,0,7);x.fill()};let q=0;const mt=v=>{S.hue[h.cle]=v;garde();de();const k=Math.round(v/12);if(k!==q){q=k;SON.cran();vibre(4)}};
  const m=e=>{const b=r.getBoundingClientRect();mt(Math.round((Math.atan2(e.clientY-b.top-b.height/2,e.clientX-b.left-b.width/2)*57.296+450)%360))};r.onpointerdown=e=>{r.setPointerCapture(e.pointerId);m(e);r.onpointermove=m};r.onpointerup=r.onpointercancel=()=>r.onpointermove=null;
  const ps=el('div','ps');[8,28,50,130,175,214,265,318].forEach(v=>{const b=bo('','',()=>{mt(v);vibre(8)});b.style.background=te(v,67,1);b.setAttribute('aria-label','Couleur '+v);ps.append(b)});const rc=el('div','rc');rc.append(r,ps);const d=el('div','rg');d.append(bo('bt eq','Automatique',()=>{delete S.hue[h.cle];garde();de();SON.prend()}),bo('bt eq','Terminé',()=>{panneau(0);B.classList.remove('teinte');SON.ok()}));p.append(nm,rc,d);de()}

/* ---- modifier la disposition ---- */
const BL={idees:['haut','note','orbe','reseau'],maison:['wi','wp','wl']};
const P=i=>S.pos[i]=S.pos[i]||{x:0,y:0,s:1};
function appliquer(){for(const i of['haut','note','wi','wp','wl']){const p=S.pos[i],e=$(i);if(e)e.style.transform=p?`translate(${p.x}px,${p.y}px) scale(${p.s})`:''}$('widget').style.height=Math.min(S.wh,H-240)+'px';$('widget').style.setProperty('--wb',1.05-S.wt/100*.8);fondE();tele();placeO()}
function modifier(o){edit=o;B.classList.toggle('edite',o);$('cadres').textContent='';panneau(o);if(!o)return;arrete();
  BL[etat].forEach(i=>{const d=el('div'),h=el('i');d.dataset.b=i;d.append(h);$('cadres').append(d);let q=null;
    d.onpointerdown=e=>{e.stopPropagation();const t=e.target===h;d.setPointerCapture(e.pointerId);const p=P(i),r=d.getBoundingClientRect();q={t,x:e.clientX,y:e.clientY,p:{...p},cx:r.left+r.width/2,cy:r.top+r.height/2};vibre(12);SON.prend()};
    d.onpointermove=e=>{if(!q)return;const p=P(i);if(q.t){const a=Math.hypot(q.x-q.cx,q.y-q.cy),b=Math.hypot(e.clientX-q.cx,e.clientY-q.cy),m=i==='haut'||i==='note'||i==='wl'?1.08:2;p.s=borne(q.p.s*b/a,.55,m)}else{p.x=borne(q.p.x+e.clientX-q.x,-W*.8,W*.8);p.y=borne(q.p.y+e.clientY-q.y,-H*.75,H*.75)}appliquer()};d.onpointerup=d.onpointercancel=()=>{if(q){q=null;garde();vibre(8)}}});
  const p=$('pan'),d=el('div','rg');if(etat==='maison')p.append(barre('wh','Hauteur',300,560,appliquer),barre('wt','Fond sombre',0,100,appliquer));else p.append(barre('taille','Taille idées',0,100),barre('fil','Fils',0,100),barre('glitch','Glitch',0,100));
  d.append(bo('bt eq','Remettre',()=>{BL[etat].forEach(i=>delete S.pos[i]);const f=DEF();(etat==='maison'?['wh','wt']:['taille','fil','glitch']).forEach(k=>S[k]=f[k]);garde();appliquer();SON.prend();modifier(true)}),bo('bt eq','Terminé',()=>{modifier(false);SON.ok();placeO()}));p.append(d)}
function cadres(){for(const d of $('cadres').children){const i=d.dataset.b;let r;if(i==='reseau')r={left:Math.max(6,A.x-A.R*1.05),top:A.y-A.R*1.02,width:Math.min(W-12,A.R*2.1),height:A.R*2.04};else r=$(i).getBoundingClientRect();d.style.cssText=`left:${r.left}px;top:${r.top}px;width:${r.width}px;height:${r.height}px;z-index:${i==='reseau'?1:2}`}}

/* ---- écran d'accueil et widget ---- */
$('widget').append(Object.assign(el('div'),{id:'wl'}));
function listeW(){const l=$('wl');l.textContent='';const n=Math.max(1,Math.floor((Math.min(S.wh,H-240)-264)/52));S.taches.filter(t=>t.j<2).sort((a,b)=>(a.ok||0)-(b.ok||0)||a.j-b.j||(a.h??99)-(b.h??99)).slice(0,n).forEach(t=>l.append(ligneT(t,listeW)))}
function grandir(o){if(grand===o)return;grand=o;B.classList.toggle('grand',o);bz=1;SON.prend();vibre(12);secoue(.6);placeO()}
function maison(){if(focus)lacher();sel=null;if(vue!=='reseau'){vue='reseau';transition();onglets()}placer();bz=1;grand=false;B.classList.remove('grand');const t=new Date;$('heure').textContent=t.getHours()+':'+String(t.getMinutes()).padStart(2,'0');$('date').textContent=t.toLocaleDateString('fr',{weekday:'long',day:'numeric',month:'long'});etatE('maison');appliquer();listeW();SON.vue();secoue(.6);dire('Tape le réseau pour ouvrir l\'appli')}
function entrer(){SON.vue();vibre(15);secoue(1);idees()}
$('wm').onclick=()=>{if(grand)grandir(false);modifier(!edit)};

/* ---- boule d'énergie : taper, maintenir, glisser en bas pour verrouiller (voix simulée) ---- */
let et='pause',verrou=false,tenu=false,bt=0,rep=0,amp=0,phase=0,bandes=[0,0,0,0,0],pr=null,force=null;
const ob=$('orbe'),en=ob.firstChild,q2=en.getContext('2d'),PTS=[...Array(430)].map((_,i)=>fib(i,430)),COEUR=[...Array(110)].map((_,i)=>fib(i,110)),AXES=[[1,.3,.2],[-.4,1,.5],[.3,-.6,1],[-1,-.2,.7],[.5,.8,-.6]].map(nrm),FQ=[2.2,3.4,5,7.5,11];
let texteB='';
function placeO(){const p=S.pos.orbe||{x:0,y:0,s:1};let w=108,x=W-w-16,y=108,b;
  if(etat==='maison'){const r=grand?$('widget').getBoundingClientRect():$('wp').getBoundingClientRect();if(grand){w=88;x=r.right-w-8;y=r.bottom-w-8}else{w=Math.min(r.width,r.height*.92)*1.04;x=r.left+(r.width-w)/2;y=r.top+(r.height*.9-w)/2}const l=$('wl').getBoundingClientRect();b=grand?[r.left+18,r.bottom-96,r.width-150,74]:[r.left>W/2-40?24:l.left,l.top,l.width,Math.min(84,l.height)]}
  else if(focus&&!$('fiche').hidden){const r=$('fiche').getBoundingClientRect();x=r.right-w-6;y=r.bottom-w-4;b=[r.left+16,r.bottom-102,r.width-134,88]}
  else if(etat!=='idees'||vue==='grille'){w=88;x=W-w-10;y=H-w-98;b=[14,H-190,W-140,84]}
  else{w*=p.s;x=W-16-54-w/2+p.x;y=108+54-w/2+p.y;b=[26,118,Math.max(150,W-160),84]}
  ob.style.cssText=`left:${x}px;top:${y}px;width:${w}px;height:${w}px`;$('bulle').style.cssText=`left:${b[0]}px;top:${b[1]}px;width:${b[2]}px;height:${b[3]}px`}
function etatV(e){et=e;B.classList.toggle('parle',e!=='pause');$('bulle').hidden=e==='pause';ob.setAttribute('aria-label',e==='pause'?'Parler':'Arrêter');$('bulle').firstChild.textContent={pause:'',ecoute:"Je t'écoute",pense:chargeN?'Je réveille '+chargeN:'Je réfléchis',repond:quiR||'Je réponds'}[e];const d=$('bulle').lastChild;
  if(e==='ecoute')d.textContent=verrou?'Tout le temps. Tape pour arrêter.':tenu?'Glisse vers le bas pour verrouiller.':'Tape encore quand tu as fini.';else if(e==='pense')d.textContent=texteB.slice(-110);else if(e==='repond'){const t=texteB.replace(/```[\s\S]*?(```|$)/g,' (code à l\'écran) ').replace(/[*#`]/g,'');d.textContent=(t.length>120?'…':'')+t.slice(-120)}if(e==='pause'){chargeN='';texteB=''}}
let chargeN='',quiR='';$('bulle').onclick=()=>page('discussion');
function arrete(){const a=et!=='pause';verrou=tenu=false;pr=null;ob.classList.remove('tenu');en.style.transform='';etatV('pause');if(a)pont({a:'stop'})}
const ecouter=()=>{texteB='';chargeN='';etatV('ecoute');pont({a:'ecoute',continu:verrou})},finEc=()=>{etatV('pense');pont({a:'finEcoute'})};
function tape(){if(verrou||et==='repond'||et==='pense')arrete();else if(et==='ecoute')finEc();else ecouter()}
ob.onpointerdown=e=>{e.preventDefault();if(pr||edit)return;try{ob.setPointerCapture(e.pointerId)}catch(_){}pr={y:e.clientY,t:e.timeStamp,av:et};if(!verrou&&et!=='ecoute'){tenu=true;ob.classList.add('tenu');vibre(15);SON.prend();ecouter()}};
ob.onpointermove=e=>{if(!pr||!tenu)return;const d=borne(e.clientY-pr.y,0,60);en.style.transform=`translateY(${d*.6}px)`;if(d>42){verrou=true;tenu=false;pr.fait=1;ob.classList.remove('tenu');en.style.transform='';SON.ok();vibre([20,50,40]);ecouter()}};
ob.onpointerup=e=>{if(!pr)return;const p=pr,l=e.timeStamp-p.t>350,t=tenu;pr=null;tenu=false;ob.classList.remove('tenu');en.style.transform='';if(p.fait)return;if(t){if(l)finEc();else if(p.av!=='pause')arrete();else etatV('ecoute')}else tape()};
ob.onpointercancel=()=>{if(pr&&!pr.fait&&tenu)arrete();pr=null};ob.onkeydown=e=>{if(!e.repeat&&/^( |Enter)$/.test(e.key)){e.preventDefault();tape()}};ob.onclick=e=>{if(!e.detail)tape()};
let nivM=0,d3=0;function energie(t){if(t-d3<30)return;const dt=Math.min(60,t-d3);d3=t;const s=Math.round(en.clientWidth*D);if(!s)return;if(en.width!==s)en.width=en.height=s;
  const T=t/1000,pa=et==='ecoute'||et==='repond',sy=Math.max(0,Math.sin(T*(et==='repond'?8.5:6.7))*.6+Math.sin(T*3.1)*.5+Math.sin(T*13)*.25);amp=lerp(amp,et==='repond'?.35+sy:et==='ecoute'?.1+nivM*1.5:et==='pense'?.18:.05,.35);bandes=bandes.map((b,i)=>lerp(b,pa?amp*(.35+.65*Math.abs(Math.sin(T*(1.7+i*1.3)+i*2))):i<2?amp*.5:amp*.2,.4));phase+=dt*(et==='pense'?.0062:et==='repond'?.0016+amp*.0012:.0007)*(calme?.3:1);
  const c=s/2,r=s*.33*(1+amp*.1),cs=Math.cos(phase),sn=Math.sin(phase),u=s/200;q2.clearRect(0,0,s,s);if(amp>.12){const h=q2.createRadialGradient(c,c,r*.2,c,c,c);h.addColorStop(0,`rgba(215,232,240,${Math.min(.26,amp*.2)})`);h.addColorStop(1,'rgba(215,232,240,0)');q2.fillStyle=h;q2.fillRect(0,0,s,s)}
  const pt=(p,k0)=>{let k=1;for(let i=0;i<5;i++)k+=bandes[i]*.2*Math.sin(FQ[i]*sc(p,AXES[i])*1.6+T*(2+i*1.4));k*=k0;const x=p[0]*cs+p[2]*sn,z=-p[0]*sn+p[2]*cs,y=p[1]*.94-z*.34;return[c+x*r*k,c+y*r*k,p[1]*.34+z*.94]};
  const Q=PTS.map(p=>pt(p,1));q2.strokeStyle='#e6f0f5';q2.lineWidth=D*.45;q2.globalAlpha=borne(.07+amp*.32,0,.55);q2.beginPath();for(let i=0;i+13<Q.length;i++)if(Q[i][2]>-.2){q2.moveTo(Q[i][0],Q[i][1]);q2.lineTo(Q[i+13][0],Q[i+13][1])}q2.stroke();
  q2.fillStyle='#f5f8fa';const po=(a,m)=>{q2.globalAlpha=a[2]>0?1:.34;q2.beginPath();q2.arc(a[0],a[1],Math.max(.5,m*u*(.45+.55*(a[2]+1)/2)*.62),0,7);q2.fill()};Q.forEach(a=>po(a,3));COEUR.forEach(p=>po(pt(p,.4+amp*.1),3.6));q2.globalAlpha=1;if(verrou){q2.strokeStyle='#fff';q2.lineWidth=D*2;q2.beginPath();q2.arc(c,c,s*.475,0,7);q2.stroke()}}

/*APPLI*/
/* ---- départ ---- */
function taille(){W=innerWidth;H=innerHeight;D=Math.min(2.5,devicePixelRatio||1);cv.width=W*D;cv.height=H*D;hubs.forEach(h=>h.fx=undefined);appliquer();if(etat==='maison')listeW()}
addEventListener('resize',()=>{if(document.activeElement&&document.activeElement.tagName==='INPUT'&&innerWidth===W)return;taille()});
const FO=[['Sphère','Sphères'],['Anneau','Anneaux'],['Vase','Vases'],['Onde','Ondes'],['Cube','Cubes'],['Marches','Marches']];
const T0=performance.now();N=Array.from({length:168},(_,i)=>{const n=noeud(dessin(i,112),FO[i%6][0]+' '+(Math.floor(i/6)+1),FO[i%6][1]);n.gros=()=>arr(dessin(i,300));return n});
relier();batir();onglets();volet(false);note();taille();etatE('idees');requestAnimationFrame(tour);demarrer();
const T1=Math.round(performance.now()-T0);window.__t=()=>({T1,etat,vue,z,yaw,pit,focus:focus&&focus.nom,sel:sel&&sel.cle,et,verrou,edit,grand,pageK,pos:S.pos,hue:S.hue,liens:liens.length,taches:S.taches,ET:ET.map(e=>[...e.slice(0,4),e[4].cle]),N:N.map(n=>[n.sx,n.sy,n.a,n.z]),A,m:mel});

