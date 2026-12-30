"""Essaie les vraies IA avec les vraies consignes de l'appli : fichiers trouvés, aiguillage, tâches, modification, image, écoute."""
import json,os,re,subprocess,sys,time,urllib.request,urllib.parse,base64
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__)));A=R+'/app/src/main/assets/';C=json.load(open(A+'consignes.json'));RO=json.load(open(A+'roles.json'))
HF='https://huggingface.co/';rate=[]
def ok(t,v,d=''):print(('ok   ' if v else 'RATE ')+t,d,flush=True);v or rate.append(t)
def lire(u):return json.load(urllib.request.urlopen(urllib.request.Request(u,headers={'User-Agent':'x'}),timeout=40))
def fichiers(repo,voix=False):
    l=[];yeux=None;ny=99;ch=None;nc=99
    for f in lire(HF+f'api/models/{repo}/tree/main?recursive=true'):
        p=f['path'];b=p.lower()
        if not b.endswith('.gguf') or re.search(r'-\d{5}-of-\d{5}',b) or 'imatrix.gguf' in b:continue
        if 'mmproj' in b:
            n=0 if 'q8' in b else 2 if 'bf16' in b else 1 if 'f16' in b else 3
            if n<ny:ny=n;yeux=(p,f['size'])
            continue
        o=['q8_0','q6_k','q5_k_m','q4_k_m'] if voix else ['pq2_0','q4_k_m','q4_k_s','q4_0','iq4','q5_k_m','q5','q6','q8_0'];n=next((i for i,x in enumerate(o) if x in b),50)
        if n<nc:nc=n;ch=(p,f['size'])
        l.append(p)
    return ch,yeux
def catalogue():
    for r in RO:
        for c in r.get('conseils',[]):
            try:
                if c.get('fichier'):
                    n=[f['path'] for f in lire(HF+f"api/models/{c['repo']}/tree/main?recursive=true")];ok(f"{r['nom']} : {c['nom']}",c['fichier'] in n and c.get('yeux',c['fichier']) in n)
                else:
                    ch,y=fichiers(c['repo'],r['moteur']=='voix');ok(f"{r['nom']} : {c['nom']}",ch and ch[1]<5e9,f"{ch} yeux={y}")
            except Exception as e:ok(f"{r['nom']} : {c['nom']}",False,str(e)[:200])
    q=lire(HF+'api/models?filter=gguf&sort=downloads&direction=-1&limit=25&search='+urllib.parse.quote('qwen uncensored'));ok('recherche',len(q)>5 and 'id' in q[0] and 'downloads' in q[0])
def prendre(repo,f):
    d='/tmp/m/'+repo.replace('/','_')+'__'+f.replace('/','_');os.makedirs('/tmp/m',exist_ok=True)
    if not os.path.exists(d):subprocess.run(['curl','-fsSL','--retry','3','-o',d,HF+repo+'/resolve/main/'+f],check=True)
    return d
class Serveur:
    def __init__(s,m,y=None,plus=[]):
        s.p=subprocess.Popen([os.environ['LLAMA'],'-m',m,'-c','8192','-np','1','-t','4','--host','127.0.0.1','--port','18101','--api-key','k','--jinja','-ngl','0']+(['--mmproj',y,'--no-mmproj-offload'] if y else [])+plus,stdout=open('/tmp/s.log','w'),stderr=subprocess.STDOUT)
        for _ in range(600):
            try:urllib.request.urlopen('http://127.0.0.1:18101/health',timeout=2);return
            except Exception:
                if s.p.poll() is not None:break
                time.sleep(.5)
        print(open('/tmp/s.log').read()[-2500:]);raise SystemExit('moteur mort')
    def dis(s,ms,max=300,t=.1,schema=None):
        b=dict(messages=ms,max_tokens=max,temperature=t,top_p=.9,top_k=20,stream=True,cache_prompt=True,chat_template_kwargs={'enable_thinking':False})
        if schema:b['response_format']={'type':'json_schema','json_schema':{'name':'r','strict':True,'schema':schema}}
        r=urllib.request.Request('http://127.0.0.1:18101/v1/chat/completions',json.dumps(b).encode(),{'Content-Type':'application/json','Authorization':'Bearer k'});o='';tm=None
        for l in urllib.request.urlopen(r,timeout=900):
            l=l.decode().strip()
            if not l.startswith('data:') or l.endswith('[DONE]'):continue
            j=json.loads(l[5:]);tm=j.get('timings') or tm
            for c in j.get('choices',[]):o+=c.get('delta',{}).get('content') or ''
        s.tm=tm;return o.strip()
    def remplir(s,cons,msg,sch,max=200):return json.loads(s.dis([{'role':'system','content':cons},{'role':'user','content':msg}],max,.1,sch))
    def fin(s):s.p.kill();s.p.wait()
T={'type':'string'};NB={'type':'integer'}
def sch(**k):return{'type':'object','properties':k,'required':list(k),'additionalProperties':False}
PH=[('Salut, ça va ?','cerveau'),("Qu'est-ce que j'ai à faire aujourd'hui ?",'cerveau'),("C'est quoi un condensateur ?",'cerveau'),('Rappelle-moi d\'acheter le transfo demain à 10 heures','tache'),('Ajoute appeler le fournisseur à ma liste','tache'),('Faut que je pense à poncer la table ce soir','tache'),
 ('Comment on dit merci beaucoup en japonais ?','traduire'),('Traduis en anglais : je cherche un transformateur de 18 volts','traduire'),('Écris le code ESP32 pour faire clignoter une LED','coder'),('Fais-moi un boîtier en OpenSCAD de 10 par 5 centimètres','coder'),
 ('Combien ça coûterait de fabriquer une enceinte en bois avec un vieux haut-parleur, et comment je m\'y prends ?','reflechir'),('Compare le contreplaqué et le MDF pour un caisson de basse','reflechir'),('Fais-moi un plan étape par étape pour transformer un vieil iPod en lecteur bluetooth','reflechir'),
 ('Note cette idée : une lampe faite avec un vieux casque de moto','idee'),('J\'ai une idée, une table basse en résine et carbone','idee'),('Mets le fond plus sombre','modifier'),('Ajoute un bouton pour noter une idée en haut de l\'écran','modifier'),('Agrandis les images dans l\'appli','modifier'),('Accorde-toi à mon téléphone','accorder'),('Teste quelle vitesse est la meilleure pour ma puce','accorder')]
# Phrases jamais utilisées pour écrire les consignes : c'est elles qui comptent.
NV=[('T\'en penses quoi de la couleur orange sur du métal ?','cerveau'),('Il me reste quoi à faire ce soir ?','cerveau'),('Pourquoi le carbone c\'est si solide ?','cerveau'),('Merci, c\'est bon','cerveau'),('Faut que j\'aille chercher le colis demain','tache'),('Mets poncer le capot dans ma liste','tache'),('Fais-moi penser à recharger la batterie ce soir à 20 heures','tache'),
 ('Ça se dit comment scie sauteuse en anglais ?','traduire'),('Je voudrais ce texte en espagnol : la livraison arrive lundi','traduire'),('Un programme Arduino qui lit un capteur de température','coder'),('Corrige ce code, il affiche rien : print(x','coder'),('Comment je pourrais faire une table de mixage pas chère avec de la récup ?','reflechir'),('Est-ce que c\'est rentable de vendre des lampes imprimées à 40 euros ?','reflechir'),
 ('Garde ça : une radio en forme de galet','idee'),('Nouvelle idée, un banc qui fait enceinte','idee'),('Le texte est trop petit, agrandis-le','modifier'),('Coupe les vibrations','modifier'),('Je veux un bouton pour ouvrir mon planning','modifier'),('Optimise-toi pour ma puce Snapdragon','accorder'),('Trouve le réglage le plus rapide pour mon Poco','accorder')]
def extraire(t):
    t=t.replace('’',"'")
    for k,l in C['langues'].items():
        m=re.search(r"\s*(,\s*)?\b(en|vers l'|vers le|dans la langue)\s*"+k+r"\b",t,re.I)
        if m:
            x=(t[:m.start()]+' '+t[m.end():]).strip();x=re.sub(C['trad'],'',x,count=1,flags=re.I);x=re.sub(r'^[\s:,«"]+|[\s»"]+$','',x)
            if re.search('comment|on dit|se dit',t.lower()):x=re.sub(r'\s*\?+$','',x)
            return l,x
def traduire():
    for t,l,x in[('Comment on dit merci beaucoup en japonais ?','Japanese','merci beaucoup'),('Ça se dit comment scie sauteuse en anglais ?','English','scie sauteuse'),('Traduis en anglais : je cherche un transformateur de 18 volts','English','je cherche un transformateur de 18 volts'),('Je voudrais ce texte en espagnol : la livraison arrive lundi','Spanish','la livraison arrive lundi'),('Traduis-moi « où est la gare ? » en italien','Italian','où est la gare ?')]:ok('demande lue',extraire(t)==(l,x),extraire(t))
    c=next(r for r in RO if r['id']=='traduire')['conseils'][0];ch,_=fichiers(c['repo']);s=Serveur(prendre(c['repo'],ch[0]))
    for t,m in[('Comment on dit merci beaucoup en japonais ?','ありがと'),('Traduis en anglais : je cherche un transformateur de 18 volts','transformer')]:
        l,x=extraire(t);r=s.dis([{'role':'user','content':C['traduction'].replace('{langue}',l).replace('{texte}',x)}],300,.3);ok('traduction',m in r.lower(),r)
    s.fin()
def cerveau():
    c=RO[0]['conseils'][0];s=Serveur(prendre(c['repo'],c['fichier']),prendre(c['repo'],c['yeux']))
    mb='\n'.join(f"- {r['id']} : {r['quand']}" for r in RO if 'quand' in r);ids=[r['id'] for r in RO if 'quand' in r]+['tache','idee','modifier','accorder']
    for titre,L,mini in[('connues',PH,.9),('nouvelles',NV,.8)]:
        b=0
        for t,a in L:
            t0=time.time();x=next((m for e,m in C['evident'] if re.search(e,t.strip().lower().replace('’',"'"))),'');h='règle' if x else 'IA'
            if not x:x=s.remplir(C['aiguillage'].replace('{membres}',mb),'Message : '+t,sch(membre={'type':'string','enum':ids}),30)['membre']
            b+=x==a;print('    ','=' if x==a else 'X',f'{a:10}{x:10}{h:6}',f'{time.time()-t0:.1f}s',t)
        ok(f'aiguillage, phrases {titre} : {b}/{len(L)}',b>=len(L)*mini)
    for t,j,h,m in[("Rappelle-moi d'acheter le transfo demain à 10 heures",1,10,'transfo'),('Ajoute appeler le fournisseur à ma liste',0,-1,'fournisseur'),('Fais-moi penser à recharger la batterie ce soir à 20 heures',0,20,'batterie')]:
        x=s.remplir(C['tache'],'Message : '+t,sch(titre=T,jour=NB,heure=NB),80);ok('tâche',x['jour']==j and x['heure']==h and m in x['titre'].lower(),x)
    x=s.remplir(C['idee'].replace('{cats}','Lampes, Audio, Meubles'),'Idée : une lampe faite avec un vieux casque de moto',sch(nom=T,categorie=T,description=T),200);ok('idée rangée','ampe' in x['categorie'],x)
    r=s.dis([{'role':'system','content':C['cerveau']+'\n'+C['caractere'].replace('{h}','60').replace('{f}','90')+'\n\nCe que tu sais de lui :\nTâches : Câbler la carte (aujourd\'hui, 14 h) ; Acheter le transfo (demain)'},{'role':'user','content':"Qu'est-ce que j'ai à faire aujourd'hui ?"}],200,.6);ok('sait lire les tâches, dit tu','carte' in r.lower() and 'vous' not in r.lower(),r);print('     vitesse serveur',s.tm and s.tm.get('predicted_per_second'))
    s.fin()
def modifier():
    c=next(r for r in RO if r['id']=='coder')['conseils'][0];s=Serveur(prendre(c['repo'],c['fichier']));E=lambda *v:{'type':'string','enum':list(v)};b=0
    S={'taille':45,'fil':50,'glitch':50,'sombre':62,'humour':60,'franchise':90,'son':1,'vibre':1,'tele':1,'parle':1}
    L=[('Mets le fond plus sombre','reglage',lambda x:x['cle']=='sombre' and x['valeur']>62),('Coupe les sons','reglage',lambda x:x['cle']=='son' and x['valeur']==0),('Moins de glitch','reglage',lambda x:x['cle']=='glitch' and x['valeur']<50),('Agrandis les images de mes idées','reglage',lambda x:x['cle']=='taille' and x['valeur']>45),
       ('Ajoute un bouton pour ouvrir mes tâches','bouton',lambda x:x['page']=='faire'),('Je veux un bouton pour ouvrir mon planning','bouton',lambda x:x['page']=='planifier'),('Mets un bouton qui demande une idée de lampe','bouton',lambda x:x['action']=='demander'),
       ('Mets le menu du bas plus gros','style',lambda x:x['element']=='menu' and 'size' in x['css']),('Écris les titres en orange','style',lambda x:x['element']=='titres' and 'color' in x['css'])]
    for t,g,f in L:
        try:
            a=s.remplir(C['modifier'],'Demande : '+t,sch(genre=E('reglage','style','bouton','autre'),nom=T),80);k=a['genre']
            q={'reglage':sch(cle=E(*S),valeur={'type':'integer','minimum':0,'maximum':100}),'style':sch(element=E('menu','haut','notification','boule','fiche','titres','texte','boutons','verre'),css=T),'bouton':sch(texte=T,action=E('page','tache','demander'),page=E('projets','faire','planifier','perso','ia','discussion','reglages','aucune'),valeur=T),'autre':sch(js=T)}[k]
            x=s.remplir(C['mod_'+k].replace('{S}',json.dumps(S)),'Demande : '+t,q,300);v=k==g and f(x)
        except Exception as e:v=False;a={};x=str(e)[:200]
        b+=v;print('    ','=' if v else 'X',t,json.dumps([a,x],ensure_ascii=False)[:330])
    ok(f'modifier : {b}/{len(L)}',b>=len(L)*.75)
    x=s.remplir(C['mod_autre'],'Demande : fais tourner la boule quand il est midi',sch(js=T),900)['js'];open('/tmp/j.js','w').write('new Function("Appli",'+json.dumps(x)+')');ok('code libre valide',subprocess.run(['node','/tmp/j.js'],capture_output=True).returncode==0,x[:300]);s.fin()
def voir():
    c=next(r for r in RO if r['id']=='voir')['conseils'][0];ch,y=fichiers(c['repo']);s=Serveur(prendre(c['repo'],ch[0]),prendre(c['repo'],y[0]))
    from PIL import Image,ImageDraw
    im=Image.new('RGB',(640,640),'#d8d2c4');d=ImageDraw.Draw(im);d.polygon([(220,250),(420,250),(480,400),(160,400)],fill='#e0702a');d.rectangle((310,400,330,560),fill='#333');d.ellipse((230,545,410,590),fill='#333');im.save('/tmp/l.jpg')
    m=[{'type':'image_url','image_url':{'url':'data:image/jpeg;base64,'+base64.b64encode(open('/tmp/l.jpg','rb').read()).decode()}},{'type':'text','text':'Décris et range cette image.'}]
    x=s.remplir(C['image'].replace('{cats}','aucune'),m,sch(nom=T,categorie=T,description=T),260);ok('image décrite en français',re.search('lamp|orange|abat',json.dumps(x,ensure_ascii=False).lower()),x);s.fin()
def ecoute():
    c=next(r for r in RO if r['id']=='ecouter')['conseils'][0];ch,_=fichiers(c['repo'],True);m=prendre(c['repo'],ch[0])
    v=prendre('rhasspy/piper-voices','fr/fr_FR/siwis/medium/fr_FR-siwis-medium.onnx');j=prendre('rhasspy/piper-voices','fr/fr_FR/siwis/medium/fr_FR-siwis-medium.onnx.json')
    subprocess.run([sys.executable,'-m','piper','-m',v,'-c',j,'-f','/tmp/a.wav'],input="Rappelle-moi d'acheter le transformateur demain à dix heures.",text=True,check=True);subprocess.run('ffmpeg -loglevel error -y -i /tmp/a.wav -ar 16000 -ac 1 /tmp/b.wav',shell=True,check=True);t=time.time()
    r=subprocess.run([os.environ['TRANSCRIBE'],'-m',m,'-l','fr','--timestamps','none','--threads','4','--backend','cpu','-q','-o','/tmp/e.txt','/tmp/b.wav'],capture_output=True,text=True)
    x=open('/tmp/e.txt').read().strip() if os.path.exists('/tmp/e.txt') else r.stderr[-500:];ok('écoute en français','demain' in x.lower() and 'transform' in x.lower(),f'{x} ({time.time()-t:.1f}s)')
def examen():
    X=json.load(open(A+'examen.json'));mb='\n'.join(f"- {r['id']} : {r['quand']}" for r in RO if 'quand' in r);ids=[r['id'] for r in RO if 'quand' in r]+['tache','idee','modifier','accorder']
    for id,ias in[('cerveau',[0,1]),('coder',[0]),('reflechir',[0]),('traduire',[0]),('voir',[0,1]),('libre',[0])]:
        ro=next(r for r in RO if r['id']==id)
        for i in ias:
            c=ro['conseils'][i];f,y=(c.get('fichier'),c.get('yeux')) if c.get('fichier') else (lambda q:(q[0][0],q[1] and q[1][0]))(fichiers(c['repo']))
            s=Serveur(prendre(c['repo'],f),prendre(c['repo'],y) if y and id=='voir' else None);b=0;L=X[id]
            for q in L:
                if id=='cerveau':r=s.remplir(C['aiguillage'].replace('{membres}',mb),'Message : '+q[0],sch(membre={'type':'string','enum':ids}),30)['membre'];v=r==q[1]
                else:
                    m=q[0]
                    if id=='traduire':l,x=m.split('|');m=C['traduction'].replace('{langue}',l).replace('{texte}',x)
                    if id=='voir':
                        from PIL import Image,ImageDraw
                        im=Image.new('RGB',(448,448),'white');d=ImageDraw.Draw(im);k={'rouge':'#D02020','bleu':'#2040D0','vert':'#20A040','jaune':'#F0C818'}[m.split('|')[0]];g=m.split('|')[1]
                        d.ellipse((94,94,354,354),fill=k) if g=='rond' else d.rectangle((104,104,344,344),fill=k) if g=='carre' else d.polygon([(224,80),(364,340),(84,340)],fill=k);im.save('/tmp/f.jpg')
                        m=[{'type':'image_url','image_url':{'url':'data:image/jpeg;base64,'+base64.b64encode(open('/tmp/f.jpg','rb').read()).decode()}},{'type':'text','text':'Quelle est la forme et quelle est sa couleur ? Réponds en français, en une phrase.'}]
                    r=s.dis([{'role':'user','content':m}],60 if id in('traduire','voir') else 220,0);v=all(re.search(e,r,re.I|re.S) for e in q[1:])
                b+=bool(v);v or print('     raté :',str(q[0])[:60],'→',r.replace('\n',' ')[:170])
            ok(f"examen {id}, {c['nom']} : {b}/{len(L)}",b>=len(L)*(.7 if i==0 else 0));s.fin()
for n in sys.argv[1:] or['catalogue','ecoute','cerveau','traduire','voir','modifier','examen']:
    print('==',n)
    try:globals()[n]()
    except SystemExit as e:ok(n,False,str(e))
    except Exception as e:ok(n,False,repr(e)[:400])
print('RATÉS :',rate if rate else 'aucun');sys.exit(bool(rate))
