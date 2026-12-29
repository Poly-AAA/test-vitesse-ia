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
def cerveau():
    c=RO[0]['conseils'][0];s=Serveur(prendre(c['repo'],c['fichier']),prendre(c['repo'],c['yeux']))
    mb='\n'.join(f"- {r['id']} : {r['quand']}" for r in RO if 'quand' in r);ids=[r['id'] for r in RO if 'quand' in r]+['tache','idee','modifier','accorder'];b=0
    for t,a in PH:
        t0=time.time();x=s.remplir(C['aiguillage'].replace('{membres}',mb),'Message : '+t,sch(membre={'type':'string','enum':ids}),30)['membre'];b+=x==a;print('    ','=' if x==a else 'X',f'{a:10}{x:10}',f'{time.time()-t0:.1f}s',t)
    ok(f'aiguillage {b}/{len(PH)}',b>=len(PH)*.8)
    x=s.remplir(C['tache'],'Message : Rappelle-moi d\'acheter le transfo demain à 10 heures',sch(titre=T,jour=NB,heure=NB),80);ok('tâche',x['jour']==1 and x['heure']==10,x)
    x=s.remplir(C['tache'],'Message : Ajoute appeler le fournisseur à ma liste',sch(titre=T,jour=NB,heure=NB),80);ok('tâche sans heure',x['heure']==-1,x)
    x=s.remplir(C['traduire'],'Message : Comment on dit merci beaucoup en japonais ?',sch(langue=T,texte=T),200);ok('demande de traduction','apan' in x['langue'] and 'merci' in x['texte'].lower() and 'japonais' not in x['texte'],x)
    x=s.remplir(C['idee'].replace('{cats}','Lampes, Audio, Meubles'),'Idée : une lampe faite avec un vieux casque de moto',sch(nom=T,categorie=T,description=T),200);ok('idée rangée','ampe' in x['categorie'],x)
    r=s.dis([{'role':'system','content':C['cerveau']+'\n'+C['caractere'].replace('{h}','60').replace('{f}','90')+'\n\nCe que tu sais de lui :\nTâches : Câbler la carte (aujourd\'hui, 14 h) ; Acheter le transfo (demain)'},{'role':'user','content':"Qu'est-ce que j'ai à faire aujourd'hui ?"}],200,.6);ok('sait lire les tâches','carte' in r.lower(),r);print('     vitesse serveur',s.tm and s.tm.get('predicted_per_second'))
    s.fin()
def modifier():
    c=next(r for r in RO if r['id']=='coder')['conseils'][0];s=Serveur(prendre(c['repo'],c['fichier']));n={'type':'integer','minimum':0,'maximum':100}
    S={k:50 for k in['taille','fil','glitch','sombre','humour','franchise']}|{k:1 for k in['son','vibre','tele','parle']}
    m=sch(nom=T,reglages={'type':'object','properties':{k:n for k in S},'additionalProperties':False},css=T,js=T)
    for t,f in[('Mets le fond plus sombre',lambda x:x['reglages'].get('sombre',0)>50),('Coupe les sons',lambda x:x['reglages'].get('son',1)==0),('Ajoute un bouton pour ouvrir mes tâches',lambda x:'Appli.bouton' in x['js']),('Mets le menu du bas plus gros',lambda x:'menu' in x['css'])]:
        try:x=s.remplir(C['modifier'].replace('{S}',json.dumps(S)),'Demande : '+t,m,1200)
        except Exception as e:ok('modifier : '+t,False,str(e)[:200]);continue
        open('/tmp/j.js','w').write('new Function("Appli",'+json.dumps(x['js'])+')');v=subprocess.run(['node','/tmp/j.js'],capture_output=True).returncode==0;ok('modifier : '+t,f(x) and v,json.dumps(x,ensure_ascii=False)[:700])
    s.fin()
def devin():
    g=next(r for r in RO if r['id']=='reflechir')['conseils'][0];c=RO[0]['conseils'][0];m=prendre(g['repo'],g['fichier']);q=[{'role':'user','content':'Explique en français comment marche une enceinte.'}];v=[]
    for x in[[],['-md',prendre(c['repo'],c['fichier']),'-devd','none','-ngld','0','--spec-draft-n-max','6']]:
        s=Serveur(m,plus=x);t=s.dis(q,72,0);v.append(s.tm['predicted_per_second']);print('    ',v[-1],s.tm.get('draft_n'),s.tm.get('draft_n_accepted'),t[:120]);s.fin()
    ok('à deux : le moteur accepte',True,f'{v} (vitesse du serveur, pas du téléphone)')
def voir():
    c=next(r for r in RO if r['id']=='voir')['conseils'][0];ch,y=fichiers(c['repo']);s=Serveur(prendre(c['repo'],ch[0]),prendre(c['repo'],y[0]))
    from PIL import Image,ImageDraw
    im=Image.new('RGB',(640,640),'#d8d2c4');d=ImageDraw.Draw(im);d.polygon([(220,250),(420,250),(480,400),(160,400)],fill='#e0702a');d.rectangle((310,400,330,560),fill='#333');d.ellipse((230,545,410,590),fill='#333');im.save('/tmp/l.jpg')
    m=[{'type':'image_url','image_url':{'url':'data:image/jpeg;base64,'+base64.b64encode(open('/tmp/l.jpg','rb').read()).decode()}},{'type':'text','text':'Décris et range cette image.'}]
    x=s.remplir(C['image'].replace('{cats}','aucune'),m,sch(nom=T,categorie=T,description=T),260);ok('image décrite en français',re.search('lamp|orange|abat',json.dumps(x,ensure_ascii=False).lower()),x);s.fin()
def ecoute():
    c=next(r for r in RO if r['id']=='ecouter')['conseils'][0];ch,_=fichiers(c['repo'],True);m=prendre(c['repo'],ch[0])
    subprocess.run("espeak-ng -v fr -s 145 -w /tmp/a.wav \"Rappelle-moi d'acheter le transformateur demain à dix heures.\" && ffmpeg -loglevel error -y -i /tmp/a.wav -ar 16000 -ac 1 /tmp/b.wav",shell=True,check=True);t=time.time()
    r=subprocess.run([os.environ['TRANSCRIBE'],'-m',m,'-l','fr','--timestamps','none','--threads','4','--backend','cpu','-q','-o','/tmp/e.txt','/tmp/b.wav'],capture_output=True,text=True)
    x=open('/tmp/e.txt').read().strip() if os.path.exists('/tmp/e.txt') else r.stderr[-500:];ok('écoute en français','demain' in x.lower() and 'transform' in x.lower(),f'{x} ({time.time()-t:.1f}s)')
for n in sys.argv[1:] or['catalogue','ecoute','cerveau','voir','modifier','devin']:
    print('==',n)
    try:globals()[n]()
    except SystemExit as e:ok(n,False,str(e))
    except Exception as e:ok(n,False,repr(e)[:400])
print('RATÉS :',rate if rate else 'aucun');sys.exit(bool(rate))
