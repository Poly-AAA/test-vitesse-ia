"""Outils communs aux bancs : trouver, télécharger et lancer une IA."""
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
