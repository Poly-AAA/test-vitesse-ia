"""Essaie l'écran dans un navigateur tactile, avec un faux téléphone à la place d'Android."""
import asyncio,json,os,sys
from playwright.async_api import async_playwright
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__)));A=R+'/app/src/main/assets/';S=sys.argv[1] if len(sys.argv)>1 else '/tmp/ec';os.makedirs(S,exist_ok=True)
CSP="default-src 'self' 'unsafe-inline' 'unsafe-eval' data: blob:; connect-src 'none'; form-action 'none'; frame-src 'none'"
FAUX="""window.FAUX=1;window.L=[];window.R=%s.map(r=>({...r,examen:/cerveau|coder|voir|reflechir/.test(r.id),notes:r.id==='cerveau'?[{ia:'Bonsai 2 · 2B',juste:12,total:14,sec:1.1,vit:0,rates:['Un truc']},{ia:'LFM2.5 · 1.2B',juste:8,total:14,sec:.7,vit:0,rates:['Un truc']}]:[],note:r.id==='cerveau'?{ia:'Bonsai 2 · 2B',juste:12,total:14,sec:1.1,vit:0,rates:['Un truc']}:undefined,precedent:r.id==='cerveau'?{nom:'LFM2.5 · 1.2B'}:undefined,modele:r.conseils?{...r.conseils[0]}:undefined,s:{etat:/chat|voix/.test(r.moteur)?(/cerveau|reflechir|coder/.test(r.id)?'pret':'absent'):r.moteur,go:1.2}}));
const E=o=>setTimeout(()=>window.__pont(o),5);window.IDEES=window.IDEES||[];
window.Pont={dire(s){const o=JSON.parse(s);if(o.a!=='vibre')L.push(o);const et=()=>E({e:'etat',roles:R,libre:120,temp:31});
 if(o.a==='pret'){E({e:'idees',l:IDEES});et()}if(o.a==='etat')et();
 if(o.a==='telecharger'||o.a==='choisir'){const r=R.find(r=>r.id===o.role);if(o.a==='choisir')r.modele={nom:o.nom,repo:o.repo,fichier:o.fichier};r.s={etat:'charge',fait:.4,go:1.1};et()}
 if(o.a==='chercher')E({e:'resultats',q:o.q,l:[{repo:'bob/Super-Modele-GGUF',dl:123456,aime:9},{repo:'eve/Autre-GGUF',dl:12,aime:0}]});
 if(o.a==='fichiers')E({e:'fichiers',repo:o.repo,choix:{f:'m-Q4_K_M.gguf',go:2.7},yeux:{f:'mmproj.gguf',go:.6},l:[{f:'m-Q4_K_M.gguf',go:2.7},{f:'m-Q8_0.gguf',go:9.4},{f:'m-Q2.gguf',go:1.4}]});
 if(o.a==='membre'){R.push({id:'m1',nom:o.nom,sert:o.quand,moteur:'chat',ajoute:true,s:{etat:'absent'}});et()}
 if(o.a==='ecoute')E({e:'ecoute'});if(o.a==='finEcoute'){E({e:'pense'});E({e:'entendu',t:'bonjour toi',continu:false})}
 if(o.a==='ecrire'){E({e:'toi',t:o.t});E({e:'pense'});if(/fond/.test(o.t)){E({e:'module',nom:'Fond plus sombre',demande:o.t,reglages:{sombre:90},css:'#note{color:red!important}',js:"Appli.bouton('Salut',()=>Appli.dire('Coucou'))"});E({e:'pause'})}
  else if(/casse/.test(o.t)){E({e:'module',nom:'Cassé',demande:o.t,reglages:{},css:'',js:'x('});E({e:'pause'})}
  else{setTimeout(()=>E({e:'mot',t:'Voici une réponse',qui:'Cerveau'}),60);setTimeout(()=>{E({e:'mesure',quoi:'choix',qui:'Bonsai 2B',sec:.9,vit:0,note:'cerveau',temp:33,libre:5.2});E({e:'mesure',quoi:'réponse',qui:'Bonsai 2B',sec:2.1,vit:38.4,note:'1er mot 0,4 s',temp:35,libre:5})},150);setTimeout(()=>E({e:'fin',t:'Voici une réponse.\\n```cpp\\nint a=1;\\n```\\nEt voilà.',qui:'Cerveau',sec:2.1,vit:30}),160);setTimeout(()=>E({e:'pause'}),1300)}}
 if(o.a==='supprimerIdee')E({e:'enlevee',id:o.id});
}};"""%open(A+'roles.json').read()
async def main():
  err=[]
  async with async_playwright() as p:
    b=await p.chromium.launch();c=await b.new_context(viewport={'width':400,'height':820},device_scale_factor=2,has_touch=True,is_mobile=True);pg=await c.new_page();pg.set_default_timeout(5000)
    pg.on('pageerror',lambda e:err.append(e.stack[:500]));pg.on('console',lambda m:m.type=='error' and 'favicon' not in m.text and err.append(m.text[:300]))
    async def sert(r):
      u=r.request.url.split('?')[0]
      if u.endswith('index.html'):await r.fulfill(body=open(A+'index.html').read(),content_type='text/html',headers={'Content-Security-Policy':CSP})
      elif '/idees/' in u:await r.fulfill(path=S+'/im.jpg',content_type='image/jpeg')
      else:await r.fulfill(status=404)
    await c.route('**/*',sert);await c.add_init_script(FAUX)
    from PIL import Image,ImageDraw
    im=Image.new('RGB',(600,400),'#a05030');ImageDraw.Draw(im).ellipse((150,50,450,350),fill='#e0c080');im.save(S+'/im.jpg')
    n=[0]
    async def shot(w=500):n[0]+=1;await pg.wait_for_timeout(w);await pg.screenshot(path=f'{S}/{n[0]:02d}.png')
    J=lambda e:pg.evaluate(e);dern=lambda a:J(f"L.filter(o=>o.a==='{a}').pop()")
    def ok(t,v):print(('ok   ' if v else 'RATE ')+t);v or err.append(t)
    await pg.goto('https://appli.local/index.html');await shot(1200)
    ok('exemples au départ',await J("__t().N.length")==168)
    await pg.tap('[data-p=ia]');await shot();ok('équipe affichée',await pg.locator('.lg',has_text='Réfléchir').count()==1)
    await pg.tap('.lg:has-text("Cerveau")');await shot(400);ok('comparaison à l\'examen',await pg.locator('#mtete .lg',has_text='12 sur 14').count()==1 and await pg.locator('#mtete .lg',has_text='LFM2.5').count()==1);await pg.tap('button:has-text("Revenir à")');ok('retour à l\'ancienne',(await dern('revenir'))['role']=='cerveau');await pg.tap('#px');await pg.wait_for_timeout(200)
    await pg.tap('.lg:has-text("Voir")');await shot();await pg.tap('button:text-is("Télécharger")');await shot(300);ok('téléchargement demandé',(await dern('telecharger'))['role']=='voir')
    ok('barre de progression',await pg.locator('.av').count()==1)
    await pg.fill('input.ch','uncensored');await pg.press('input.ch','Enter');await shot(300);await pg.tap('#trouve .lg:first-child');await shot(400)
    await pg.tap('#trouve .lg:has-text("Q8_0")');await pg.wait_for_timeout(150);ok('trop gros refusé',await dern('choisir') is None)
    await pg.tap('#trouve .lg:first-of-type');await pg.wait_for_timeout(150);x=await dern('choisir');ok('modèle au choix installé avec ses yeux',x and x['fichier']=='m-Q4_K_M.gguf' and x['yeux']=='mmproj.gguf')
    await pg.tap('#px');await pg.wait_for_timeout(200);await pg.tap('text=Nouveau membre');await pg.fill('input.ch','Imprimeur');await pg.fill('textarea.ch','régler une imprimante 3D');await pg.tap('text=Créer');await shot(400);ok('membre ajouté',await pg.locator('.lg',has_text='Imprimeur').count()==1)
    await pg.tap('#px');await pg.wait_for_timeout(300)
    bb=await pg.locator('#orbe').bounding_box();X,Y=bb['x']+bb['width']/2,bb['y']+bb['height']/2
    await pg.touchscreen.tap(X,Y);await shot(300);ok('écoute',await J("__t().et")=='ecoute');await J("__pont({e:'charge',nom:'Cerveau'});__pont({e:'pas',t:'question 1'})");ok('réveil du cerveau : écoute intacte',await J("__t().et")=='ecoute');await J("__pont({e:'niveau',v:.6})");await pg.touchscreen.tap(X,Y);await shot(500);ok('réponse vocale',await J("__t().et")=='repond');x=await dern('ecrire');ok('texte entendu envoyé avec réglages',x['t']=='bonjour toi' and x['humour']==60)
    await pg.wait_for_timeout(1300);ok('retour au calme',await J("__t().et")=='pause')
    await J("__pont({e:'tache',titre:'Acheter le transfo',jour:1,heure:10})");ok('tâche ajoutée',(await J("__t().taches"))[-1]['h']==10)
    await pg.tap('[data-p=perso]');await shot(300);await pg.tap('text=Briefing');await pg.wait_for_timeout(200);x=await dern('ecrire');ok('briefing connaît les tâches','Acheter le transfo' in x['contexte'])
    await pg.wait_for_timeout(1500);bx=await pg.locator('#menu .bar').bounding_box();cd=await c.new_cdp_session(pg)
    T=lambda t,q:cd.send('Input.dispatchTouchEvent',{'type':t,'touchPoints':q})
    await T('touchStart',[{'x':200,'y':bx['y']+4}])
    for i in range(12):await T('touchMove',[{'x':200,'y':bx['y']-i*30}]);await pg.wait_for_timeout(16)
    await T('touchEnd',[]);await shot(500);await pg.tap('#volet button:first-of-type');await shot(400);ok('code affiché',await pg.locator('#corps pre').count()>0)
    await pg.tap('.ac:text-is("Demander à Claude") >> nth=-1');ok('demande préparée pour Claude','Ma demande' in (await dern('partager'))['t']);await pg.tap('.ac:text-is("Corriger") >> nth=-1');await pg.fill('#corps textarea','Plus court, une phrase.');await pg.tap('button:text-is("Garder")');await pg.wait_for_timeout(200)
    await pg.fill('#saisie textarea','mets le fond plus sombre');await shot(200);await pg.tap('[aria-label=Envoyer]');await shot(600);await pg.tap('text=Garder');await pg.wait_for_timeout(200);ok('correction donnée à l\'IA','Plus court' in (await dern('ecrire'))['contexte']);ok('bouton ajouté par l\'IA',await pg.locator('#plusb button').count()==1);await shot(300)
    await pg.tap('#plusb button');await pg.wait_for_timeout(100);ok('il marche',await J("document.getElementById('mot').textContent")=='Coucou')
    await J("__pont({e:'module',nom:'Cassé',demande:'casse',reglages:{},css:'',js:'x('})");await pg.wait_for_timeout(200);ok('code cassé refusé',await pg.locator('#pan:visible').count()==0)
    await pg.wait_for_timeout(500);await pg.goto('https://appli.local/index.html');await pg.wait_for_timeout(800);ok('changement gardé après relance',await pg.locator('#plusb button').count()==1)
    await pg.goto('https://appli.local/index.html?secours');await pg.wait_for_timeout(800);ok('mode secours le coupe',await pg.locator('#plusb button').count()==0)
    await pg.tap('[data-p=reglages]');await shot(400);await J("__pont({e:'erreur',t:'Essai raté'})");await pg.tap('.lg:has-text("Performances")');await shot(400);ok('équipe jugée',await pg.locator('#corps .lg',has_text='convient').count()>=1);await pg.tap('.lg:has-text("Changer d\'IA")');ok('changement auto réglable',(await dern('autoIA'))['v']==False);ok('mesures affichées',await pg.locator('#corps em',has_text='2,1 s').count()==1 and 'Erreurs : 1' in await pg.inner_text('#corps'));await pg.tap('text=Envoyer à Claude');ok('mesures à envoyer','38,4 tokens/s' in (await dern('partager'))['t']);await pg.tap('#px');await pg.wait_for_timeout(200);await pg.locator('text=Changements faits').scroll_into_view_if_needed();await shot(300);await pg.tap('#px')
    for i in range(7):await J("__pont({e:'idee',i:{id:%d,nom:'%s',cat:'%s',desc:'Une belle forme ronde.',lien:'https://exemple.fr',image:%s}})"%(i+1,['Lampe','Enceinte','Vase','Ampli','Table','Radio','Note courte'][i],['Lampes','Audio','Vases','Audio','Meubles','Audio','Notes'][i],'false' if i>5 else 'true'));await pg.wait_for_timeout(120)
    await J("__pont({e:'ajoutees',n:7})");await shot(1500);ok('7 idées à lui, exemples partis',await J("__t().N.length")==7)
    await J("__pont({e:'rangee',i:{id:1,nom:'Lampe pliée',cat:'Lampes',desc:'Papier plié',image:true},reste:0})");await pg.wait_for_timeout(500)
    q=(await J("__t().ET"));e=next(e for e in q if e[4]=='Audio');await pg.touchscreen.tap(e[0]+e[2]/2,e[1]+e[3]/2);await shot(1500)
    N=await J("__t().N");i=max(range(7),key=lambda k:N[k][2]);await pg.touchscreen.tap(*N[i][:2]);await shot(1300);ok('fiche ouverte',await pg.locator('#fiche:visible').count()==1);ok('description','ronde' in await pg.inner_text('#fdesc'))
    await pg.tap('#fsup');await pg.wait_for_timeout(500);ok('suppression',await J("__t().N.length")==6)
    for k in['projets']:
      await pg.tap(f'[data-p={k}]');await pg.fill('input.ch','Ampli');await pg.press('input.ch','Enter');await pg.fill('input.ch','Percer');await pg.press('input.ch','Enter');await pg.fill('input.ch','Souder');await pg.press('input.ch','Enter');await shot(300);ok('projet et étapes',await pg.locator('#corps .lg').count()==2)
    for _ in range(3):await J("__retour()")
    ok('retour Android sort à la fin',await J("__retour()")==False)
    r=await J("fetch('https://example.com').then(()=>1).catch(()=>0)");ok('la page ne peut pas aller sur internet',r==0);err[:]=[e for e in err if 'example.com' not in e]
    await b.close()
  o=Image.new('RGB',(8*410,-(-n[0]//8)*830),'red')
  for k in range(n[0]):i=Image.open(f'{S}/{k+1:02d}.png').convert('RGB');i.thumbnail((400,820));o.paste(i,((k%8)*410,(k//8)*830))
  o.save(S+'/all.png');print(n[0],'captures');print('\n'.join(['ERREURS']+err) if err else 'AUCUNE ERREUR');sys.exit(bool(err))
asyncio.run(main())
