/* ---- lien avec le téléphone ---- */
let RL=[],triN=0,libreGo=0,joint=false,membreV=null;
const roleP=id=>{const r=RL.find(r=>r.id===id);return !!r&&r.s.etat==='pret'};
const go=v=>v>=1?v.toFixed(1).replace('.',',')+' Go':Math.max(1,Math.round(v*1000))+' Mo';
const contexte=()=>{const jo=["aujourd'hui",'demain','plus tard'],l=[];const t=S.taches.slice(-40);if(t.length)l.push('Tâches : '+t.map(t=>`${t.t} (${jo[Math.min(2,t.j)]}${t.h!=null?', '+t.h+' h':''}${t.ok?', fait':''})`).join(' ; '));if(S.pr.length)l.push('Projets : '+S.pr.map(p=>`${p.n} (${p.f} étapes sur ${p.e.length}${p.e[p.f]?', ensuite : '+p.e[p.f]:''})`).join(' ; '));if(focus&&focus.id)l.push(`Idée affichée à l'écran : ${focus.nom}. ${focus.desc||''}`);return l.join('\n')};
const reg=()=>{const o={};['taille','fil','glitch','sombre','humour','franchise','son','vibre','tele','parle'].forEach(k=>o[k]=S[k]);return JSON.stringify(o)};
function demander(t,role,continu){texteB='';quiR='';etatV('pense');joint=false;pont({a:'ecrire',t,role:role||'',continu:!!continu,parle:!!S.parle,humour:S.humour,franchise:S.franchise,contexte:contexte(),reglages:reg()})}
const noter=(q,t,m)=>{S.dis.push({q,t,m});if(S.dis.length>80)S.dis.splice(0,S.dis.length-80);garde();if(pageK==='discussion')pDis()};

/* ---- la discussion ---- */
let enC=null;
function bulleD(o){const d=el('div','li'+(o.q==='moi'?' moi':''));d.append(el('small','',o.q==='moi'?'Toi':o.q+(o.m?', '+o.m:'')));(o.t.split(/```\w*\n?/)).forEach((p,i)=>{if(!p.trim())return;if(i%2){d.append(el('pre','',p.replace(/\n$/,'')),bo('bt eq','Copier le code',()=>{pont({a:'copier',t:p});dire('Copié')}))}else d.append(document.createTextNode(p.replace(/\*\*/g,'').trim()))});return d}
function pDis(){if(pageK!=='discussion')return;const v=$('saisie').querySelector('textarea');co.textContent='';if(!S.dis.length)met(el('p','petit','Écris ou parle. Le cerveau choisit qui travaille.\n\nEssaie : « rappelle-moi d\'acheter le transfo demain à 10 h », « comment on dit bonjour en japonais », « mets le fond plus sombre ».'));S.dis.forEach(o=>met(bulleD(o)));enC=null;co.scrollTop=1e9;if(v)return;
  const s=$('saisie'),z=el('div','z eq'),a=el('textarea');a.rows=1;a.placeholder='Écris ici';a.setAttribute('aria-label','Ton message');a.oninput=()=>{a.style.height='auto';a.style.height=Math.min(120,a.scrollHeight)+'px'};z.append(a);const i=bo('ic','',()=>{if(joint){joint=false;pont({a:'detacher'});i.style.color='';dire('Image enlevée')}else pont({a:'joindre'})},I.img);i.id='joindre';i.setAttribute('aria-label','Joindre une image');const e=bo('ic eq','',()=>{const t=a.value.trim();if(!t){if(et!=='pause')arrete();return}a.value='';a.style.height='';i.style.color='';demander(t)},I.env);e.setAttribute('aria-label','Envoyer');e.onmousedown=e.onpointerdown=v=>v.preventDefault();s.append(i,z,e)}

/* ---- l'équipe d'IA ---- */
const ETI={absent:'à télécharger',rate:'téléchargement raté',attend:'attend le réseau',systeme:'voix du téléphone',bientot:'pas encore branché'};
const etR=r=>r.s.etat==='pret'?(r.modele?r.modele.nom:''):r.s.etat==='charge'?`${go(r.s.fait||0)} sur ${r.s.go?go(r.s.go):'…'}`:ETI[r.s.etat]||r.s.etat;
let tE;const suivre=()=>{clearInterval(tE);tE=setInterval(()=>{if(etat==='page'&&pageK==='ia')pont({a:'etat'});else clearInterval(tE)},1500)};
function pIA(){membreV=null;suivre();pont({a:'etat'});listeIA(1)}
let sigL='';function listeIA(f){const g0=JSON.stringify(RL.map(r=>[r.id,r.nom,r.s,r.modele&&r.modele.nom]))+Math.round(libreGo);if(!f&&g0===sigL)return;sigL=g0;const y=co.scrollTop;co.textContent='';const bl=(t,l)=>{if(!l.length)return;met(el('h2','',t));l.forEach(r=>{const b=bo('lg','',()=>membre(r.id)),s=el('span','',r.nom);s.append(el('small','',r.sert));b.append(s,el('em','',r.s.etat==='pret'?'✓ '+etR(r):etR(r)));b.lastChild.style.cssText='max-width:42%;text-align:right';met(b)})};
  bl('Ton équipe',RL.filter(r=>r.s.etat!=='bientot'));const d=el('div','rg');d.append(bo('bt eq','Nouveau membre',nouveau));met(d);bl('Pas encore branchés',RL.filter(r=>r.s.etat==='bientot'));if(libreGo)met(el('p','petit',go(libreGo)+' libres sur le téléphone'));co.scrollTop=y}
function nouveau(){page('ia','Nouveau membre');membreV='+';retour=()=>page('ia');co.textContent='';const n=el('input','eq ch'),q=el('textarea','ch');n.placeholder='Son nom, ex. Imprimeur 3D';q.placeholder='Quand l\'appeler ? Ex. régler une imprimante 3D, choisir un filament';const a=el('div','eq');a.style.margin='12px 0';a.append(q);const d=el('div','rg');d.append(bo('bt eq','Créer',()=>{if(!n.value.trim()||!q.value.trim())return dire('Remplis les deux');pont({a:'membre',nom:n.value.trim(),quand:q.value.trim()});SON.ok();page('ia')}));met(el('p','petit','Le cerveau lui passera la main tout seul. Tu lui choisis ensuite son IA.'),n,a,d)}
function membre(id){const r=RL.find(r=>r.id===id);if(!r)return page('ia');page('ia',r.nom);membreV=id;retour=()=>page('ia');co.textContent='';const m=el('div');m.id='mtete';met(el('p','petit',r.sert),m);enTete(r);
  if(!/chat|voix/.test(r.moteur))return;
  const R=el('div'),voix=r.moteur==='voix';const prendre=(o)=>{pont({a:'choisir',role:id,...o});SON.ok();vibre(15);dire('Choisie : '+o.nom);R.textContent=''};
  met(el('h2','','Conseillées'));(r.conseils||RL.find(x=>x.id==='reflechir')?.conseils||[]).forEach(c=>{const b=bo('lg','',()=>prendre({nom:c.nom,repo:c.repo,fichier:c.fichier||'',yeux:c.yeux||''})),s=el('span','',c.nom);s.append(el('small','',c.repo));b.append(s);met(b)});
  met(el('h2','','Une autre, au choix'));const f=champ('Nom, ou lien Hugging Face',q=>{f.ch.blur();R.textContent='';R.append(el('p','petit','Je cherche…'));pont({a:'chercher',q,voix})});met(f,R);R.id='trouve';R.prendre=prendre;R.voix=voix;if(voix)met(el('p','petit','Ici, il faut un modèle au format transcribe.cpp (dépôts « handy-computer »).'));
  if(r.moteur==='chat'){const c=el('textarea','ch');c.value=r.consigne||'';c.placeholder='Comment il doit se comporter';c.setAttribute('aria-label','Consigne');c.onchange=()=>{pont({a:'consigne',role:id,t:c.value.trim()});r.consigne=c.value.trim();dire('Consigne gardée')};const w=el('div','eq');w.append(c);met(el('h2','','Sa consigne'),w);const d=el('div','rg');if(r.ajoute)d.append(bo('bt eq','Retirer ce membre',()=>pont({a:'retirerMembre',role:id})));met(d)}}
function enTete(r){const m=$('mtete');if(!m)return;const g0=JSON.stringify([r.s,r.modele,r.accord]);if(m.sig===g0)return;m.sig=g0;m.textContent='';if(!r.modele)return;m.append(el('h2','','Son IA'));const l=el('div','lg'),s=el('span','',r.modele.nom||r.modele.repo);s.append(el('small',r.s.etat==='rate'?'k':'',r.s.etat==='pret'?'prête, '+go(r.s.go):etR(r)));l.append(s);m.append(l);if(r.s.etat==='charge'||r.s.etat==='attend'){const a=el('div','av'),i=el('i');i.style.width=(r.s.go?borne(r.s.fait/r.s.go*100,0,100):0)+'%';a.append(i);m.append(a)}
  const d=el('div','rg');if(/absent|rate/.test(r.s.etat))d.append(bo('bt eq','Télécharger',()=>{pont({a:'telecharger',role:r.id});SON.ok();dire('C\'est parti')}));else d.append(bo('bt eq',r.s.etat==='pret'?'Effacer':'Annuler',()=>pont({a:'enlever',role:r.id})));if(r.accord)m.append(el('p','petit',`Réglée pour ton téléphone : ${r.accord.vit.toFixed(1).replace('.',',')} tokens par seconde, ${r.accord.puce?'puce graphique':'processeur, '+r.accord.fils+' cœurs'}`));if(r.s.etat==='pret'&&r.moteur==='chat')d.append(bo('bt eq','Lui parler',()=>{const t=prompt2(r)}));m.append(d);if(r.s.etat==='pret'&&r.moteur==='chat'){const q=el('div','rg');q.append(bo('bt eq','Accorder à mon téléphone',()=>{pont({a:'accorder',role:r.id});page('discussion');dire('Quelques minutes, laisse l\'appli ouverte')}));m.append(q)}}
function prompt2(r){co.textContent='';retour=()=>membre(r.id);met(el('p','petit','Il répond directement, sans passer par le cerveau.'));const f=champ('Ta question pour '+r.nom,v=>{demander(v,r.id);page('discussion')});met(f);f.ch.focus()}
function trouve(h){const R=$('trouve');if(!R)return;R.textContent='';if(h.e==='rate'){R.append(el('p','petit',h.t));return}
  if(h.e==='resultats'){if(!h.l.length)R.append(el('p','petit','Rien trouvé au format GGUF.'));h.l.forEach(m=>{const b=bo('lg','',()=>{R.textContent='';R.append(el('p','petit','Je regarde ses fichiers…'));pont({a:'fichiers',repo:m.repo,voix:R.voix})}),s=el('span','',m.repo.split('/')[1].replace(/-/g,' '));s.append(el('small','',m.repo.split('/')[0]+', '+m.dl.toLocaleString('fr')+' téléchargements'));b.append(s);R.append(b)});return}
  const y=h.yeux,ch=f=>R.prendre({nom:h.repo.split('/')[1].replace(/-?GGUF/i,''),repo:h.repo,fichier:f.f,yeux:y?y.f:'',go:f.go+(y?y.go:0)});const l=[h.choix,...h.l.filter(f=>f.f!==h.choix.f).sort((a,b)=>a.go-b.go)];
  R.append(el('p','petit',h.repo+(y?', voit les images':'')));l.forEach((f,i)=>{const t=f.go+(y?y.go:0),b=bo('lg','',()=>t>8?dire('Trop gros pour ton téléphone'):ch(f)),s=el('span','',i?f.f.split('/').pop():'Le conseillé');s.append(el('small',t>7?'k':'',i?(t>7?'trop gros':''):f.f.split('/').pop()));if(/q4_0/i.test(f.f)&&t<=7)s.append(el('small','','le mieux pour ta puce graphique'));b.append(s,el('em','',go(t)));R.append(b)})}

/* ---- l'appli se modifie elle-même ---- */
let boutonsA=[];
const Appli={dire:t=>dire(String(t)),bouton(t,f){const b=bo('eq',String(t),()=>{SON.prend();vibre(10);try{f()}catch(e){dire('Ce bouton a une erreur')}});$('plusb').append(b);boutonsA.push(b);return b},tache(t){S.taches.push({t:String(t),j:0,h:null,c:Math.round(al(S.taches.length+40)*360)});garde();note()},page:n=>page(String(n)),demander:t=>demander(String(t)),categories:()=>hubs.map(nomDe),couleur(c,h){const x=hubs.find(q=>nomDe(q).toLowerCase()===String(c).toLowerCase());if(x){S.hue[x.cle]=((+h||0)%360+360)%360;garde()}},reglage(k,v){if(k in S&&typeof S[k]==='number')S[k]=+v}};
const styleM=document.head.appendChild(el('style'));
function poserModules(l){boutonsA.forEach(b=>b.remove());boutonsA=[];styleM.textContent='';let casse=[];l.forEach(m=>{if(!m.on)return;styleM.textContent+='\n'+(m.css||'');if(m.js)try{new Function('Appli',m.js)(Appli)}catch(e){casse.push(m);m.err=String(e.message||e)}});appliquer();return casse}
function moduleP(h){const m={nom:(h.nom||'Changement').slice(0,40),demande:h.demande,css:h.css||'',js:h.js||'',reg:{},avant:{},on:1};for(const k in h.reglages||{})if(typeof S[k]==='number'&&S[k]!==+h.reglages[k]){const v=+h.reglages[k];m.avant[k]=S[k];m.reg[k]=/^(son|vibre|tele|parle)$/.test(k)?+!!v:borne(v,0,100)}
  if(!Object.keys(m.reg).length&&!m.css.trim()&&!m.js.trim()){noter('Appli','Je n\'ai pas trouvé quoi changer. Redis-le autrement.');dire('Rien changé');return}
  idees();Object.assign(S,m.reg);const c=poserModules([...S.modules,m]);if(c.includes(m)){Object.assign(S,m.avant);poserModules(S.modules);noter('Appli','Mon code avait une erreur ('+m.err+'). Je n\'ai rien changé.');dire('Raté, rien changé');return}
  const fini=ok=>{panneau(0);B.classList.remove('teinte');if(ok){S.modules.push(m);noter('Appli','Changement gardé : '+m.nom);SON.ok()}else{Object.assign(S,m.avant);poserModules(S.modules);SON.tombe()}garde();appliquer()};
  B.classList.add('teinte');panneau(1);const d=el('div','rg');d.append(bo('bt eq','Enlever',()=>fini(false)),bo('bt eq','Garder',()=>fini(true)));$('pan').append(el('b','',m.nom),el('p','petit',m.demande),d)}
function pModules(){if(!S.modules.length)return;met(el('h2','','Changements faits par l\'IA'));S.modules.forEach((m,i)=>{const l=el('div','lg'+(m.on?' on':'')),s=el('span','',m.nom);s.append(el('small','',m.err&&m.on?'erreur : '+m.err:m.demande));const a=bo('','',()=>{m.on=m.on?0:1;Object.assign(S,m.on?m.reg:m.avant);garde();poserModules(S.modules);page('reglages')},'<i class="sw" style="display:block"></i>'),x=bo('ic','',()=>deux(x,()=>{if(m.on)Object.assign(S,m.avant);S.modules.splice(i,1);garde();poserModules(S.modules);page('reglages')}),I.sup);a.setAttribute('aria-label',m.on?'Couper':'Remettre');x.setAttribute('aria-label','Supprimer');l.append(s,a,x);met(l)})}

/* ---- mes idées ---- */
function vignette(o){const c=toile(360),x=c.getContext('2d'),h=[...(o.cat||'')].reduce((a,b)=>a+b.charCodeAt(0)*7,0)%360;x.fillStyle=`hsl(${h},24%,24%)`;x.fillRect(0,0,360,360);x.fillStyle='#fff';x.font='600 46px Plex';x.textBaseline='top';let l='',y=54;for(const m of(o.nom||'').split(' ')){if(x.measureText(l+m).width>270&&l){x.fillText(l,44,y);y+=58;l='';if(y>250)break}l+=m+' '}x.fillText(l,44,y);return c}
async function versN(o){let c;if(o.image){try{const im=new Image();im.src='idees/'+o.id+'.jpg';await im.decode();c=toile(360);const m=Math.min(im.naturalWidth,im.naturalHeight);c.getContext('2d').drawImage(im,(im.naturalWidth-m)/2,(im.naturalHeight-m)/2,m,m,0,0,360,360)}catch(_){c=null}}const n=noeud(c||vignette(o),o.nom,o.cat||'À trier');return Object.assign(n,{id:o.id,desc:o.desc,lien:o.lien,cle:o.nom})}
const refaire=()=>{const f=focus;focus=sel=null;fiche(null);relier();liens=S.liensM.map(([a,b])=>({a:N.findIndex(n=>n.id===a),b:N.findIndex(n=>n.id===b),main:1})).filter(l=>l.a>=0&&l.b>=0);batir();hubs.forEach(h=>h.fx=undefined);if(f&&N.includes(f))centrer(f);note()};
let file=Promise.resolve();const enFile=f=>file=file.then(f).catch(e=>console.log('idée',e));
const exemples=()=>{mienne=false;N=Array.from({length:168},(_,i)=>{const n=noeud(dessin(i,112),FO[i%6][0]+' '+(Math.floor(i/6)+1),FO[i%6][1]);n.gros=()=>arr(dessin(i,300));return n})};
function ajouteN(n){if(!mienne){N=[];mienne=true}N.push(n);refaire();n.att=200;n.q=[n.p0[0]*.3,-2.6,n.p0[2]*.3];SON.vue()}

/* ---- ce que le téléphone raconte ---- */
window.__pont=h=>{switch(h.e){
  case'etat':RL=h.roles;libreGo=h.libre;note();if(etat==='page'&&pageK==='ia'){if(!membreV)listeIA();else if(membreV!=='+'){const r=RL.find(r=>r.id===membreV);if(r)enTete(r)}}break;
  case'idees':enFile(async()=>{if(!h.l.length)return;const l=[];for(const o of h.l)l.push(await versN(o));N=l;mienne=true;refaire()});break;
  case'idee':enFile(async()=>ajouteN(await versN(h.i)));break;
  case'rangee':enFile(async()=>{const i=N.findIndex(n=>n.id===h.i.id);if(i<0)return;const f=focus===N[i],n=await versN(h.i);n.q=N[i].q;N[i]=n;if(f)focus=n;refaire();triN=0;dire(h.reste?`Rangée, encore ${h.reste}`:'Tout est rangé')});break;
  case'enlevee':enFile(async()=>{N=N.filter(n=>n.id!==h.id);if(!N.length)exemples();refaire();SON.tombe()});break;
  case'ajoutees':idees();dire(h.n>1?h.n+' idées gardées':'Idée gardée');break;
  case'aTrier':triN=h.n;note();break;case'tri':dire('Je regarde tes images');break;case'triFini':break;
  case'ecoute':etatV('ecoute');break;case'niveau':nivM=h.v;break;
  case'entendu':demander(h.t,'',h.continu);break;
  case'toi':noter('moi',h.t);texteB=h.t;etatV('pense');break;
  case'pense':etatV('pense');break;case'pas':quiR='J\'essaie';texteB=h.t;etatV('repond');break;case'charge':chargeN=h.nom;etatV('pense');break;
  case'mot':chargeN='';quiR=h.qui;texteB=h.t;if(et!=='repond')secoue(.4);etatV('repond');if(pageK==='discussion'){const b=co.scrollHeight-co.scrollTop-co.clientHeight<90;if(!enC){enC=el('div','li');met(enC)}enC.textContent='';enC.append(el('small','',h.qui),document.createTextNode(h.t));if(b)co.scrollTop=1e9}break;
  case'fin':chargeN='';quiR=h.qui;texteB=h.t;etatV('repond');noter(h.qui,h.t,h.vit?`${h.sec.toFixed(1).replace('.',',')} s`:'');break;
  case'pause':if(et!=='ecoute'||!tenu){if(!verrou)etatV('pause');else if(et!=='ecoute')etatV('pense')}break;
  case'muet':dire('Rien entendu');if(verrou){verrou=false}break;
  case'micro':dire(h.ok?'Micro prêt, appuie encore':'Micro refusé');arrete();break;
  case'manque':verrou=tenu=false;dire(h.nom+' : pas encore installé');if(h.role==='ecouter'){etatV('pause');membre('ecouter')}break;
  case'tache':S.taches.push({t:h.titre,j:borne(h.jour|0,0,2),h:h.heure>=6&&h.heure<24?h.heure:null,c:Math.round(al(S.taches.length+40)*360)});garde();note();if(pageK==='faire')pFaire(false);if(pageK==='planifier')pFaire(true);break;
  case'module':moduleP(h);break;case'jointe':joint=true;dire('Image jointe');if($('joindre'))$('joindre').style.color='#ffb27a';break;
  case'resultats':case'fichiers':trouve(h);break;
  case'rate':if(h.quoi==='recherche')trouve(h);else dire(h.t);break;
  case'membreRetire':page('ia');break;
  case'erreur':verrou=false;noter('Problème',h.t);dire(h.t.split('\n')[0].slice(0,44));etatV('pause');break}};
window.__retour=()=>{if(B.classList.contains('voletee')){volet(false);return true}if(edit){modifier(false);return true}if(!$('pan').hidden)return true;if(etat==='page'){$('px').onclick();return true}if(etat!=='idees'){idees();return true}if(focus){lacher();return true}if(sel){choisir(sel);return true}if(vue!=='reseau'){changer('reseau');return true}return false};
addEventListener('focusin',e=>B.classList.toggle('clavier',/INPUT|TEXTAREA/.test(e.target.tagName)&&e.target.type!=='range'));addEventListener('focusout',()=>setTimeout(()=>/INPUT|TEXTAREA/.test(document.activeElement.tagName)||B.classList.remove('clavier'),180));
$('plus').onclick=()=>pont({a:'ajouter'});$('plus').setAttribute('aria-label','Ajouter des idées');
const secours=location.search==='?secours';
function demarrer(){if(secours){S.modules.forEach(m=>m.on=0);garde();dire('Changements de l\'IA coupés')}else poserModules(S.modules);pont({a:'pret'})}
