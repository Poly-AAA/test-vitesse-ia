"""La vraie appli, les vraies IA, une vraie voix dans le micro : du téléchargement jusqu'à la réponse."""
import base64,json,os,subprocess,sys,time,urllib.request,websocket
P='fr.sou.testvitesse';rate=[]
def sh(c,t=120):
    try:return subprocess.run(c,shell=True,capture_output=True,text=True,timeout=t).stdout.strip()
    except subprocess.TimeoutExpired:return ''
adb=lambda c,t=120:sh('adb '+c,t)
def ok(t,v,d=''):print(('ok   ' if v else 'RATE ')+t,str(d)[:600],flush=True);v or rate.append(t)
def photo(n):sh(f'adb exec-out screencap -p > /tmp/{n}.png; convert /tmp/{n}.png -resize 300x -quality 60 /tmp/{n}.jpg');print('PHOTO',n,base64.b64encode(open(f'/tmp/{n}.jpg','rb').read()).decode() if os.path.exists(f'/tmp/{n}.jpg') else '',flush=True)
print(adb('install -r a.apk',400));adb('shell settings put global hide_error_dialogs 1');adb(f'shell pm grant {P} android.permission.RECORD_AUDIO');
time.sleep(30);adb('logcat -c');adb(f'shell am start -W -n {P}/.HubActivity');time.sleep(12)
class Page:
    def __init__(s):s.n=0;s.go()
    def go(s):
        for _ in range(20):
            pid=adb(f'shell pidof {P}').split(' ')[0]
            adb(f'forward tcp:9222 localabstract:webview_devtools_remote_{pid}')
            try:
                u=json.load(urllib.request.urlopen('http://127.0.0.1:9222/json',timeout=5))[0]['webSocketDebuggerUrl'];s.w=websocket.create_connection(u,timeout=60,suppress_origin=True);return
            except Exception as e:last=e;time.sleep(2)
        raise SystemExit('page introuvable '+repr(last))
    def js(s,e):
        for k in range(2):
            try:
                s.n+=1;s.w.send(json.dumps({'id':s.n,'method':'Runtime.evaluate','params':{'expression':e,'returnByValue':True}}))
                while True:
                    m=json.loads(s.w.recv())
                    if m.get('id')==s.n:
                        r=m['result'];
                        if 'exceptionDetails' in r:raise RuntimeError(r['exceptionDetails'].get('exception',{}).get('description','')[:300])
                        return r['result'].get('value')
            except (OSError,websocket.WebSocketException):
                if k:raise
                s.go()
    def cdp(s,m,**k):
        s.n+=1;s.w.send(json.dumps({'id':s.n,'method':m,'params':k}))
        while json.loads(s.w.recv()).get('id')!=s.n:pass
p=Page();pont=lambda o:p.js('Pont.dire('+json.dumps(json.dumps(o))+')')
CROCHET="window.EV=[];const v0=window.__pont;window.__pont=h=>{EV.push({q:Date.now(),...h,l:undefined,roles:h.roles?h.roles.map(r=>[r.id,r.s]):undefined});if(EV.length>1500)EV.splice(0,500);v0(h)}";p.js(CROCHET)
dis=lambda:json.loads(p.js("JSON.stringify((JSON.parse(localStorage.appli1||'{}').dis)||[])"))
def ev(noms,t,depuis=0):
    fin=time.time()+t
    while time.time()<fin:
        l=json.loads(p.js(f"JSON.stringify(EV.filter(e=>{json.dumps(noms)}.includes(e.e)&&e.q>{depuis}))"))
        if l:return l[-1]
        time.sleep(1)
photo('1depart')
IA=['cerveau','bouche','ecouter']
pont({'a':'autoIA','k':'autoExamen','v':False})
# Ce téléphone virtuel calcule 20 fois moins vite qu'un vrai : une toute petite IA tient les deux rôles. On vérifie la chaîne, pas la justesse.
[pont({'a':'choisir','role':r,'nom':'Petite','repo':'LiquidAI/LFM2-350M-GGUF','fichier':'LFM2-350M-Q4_K_M.gguf','yeux':None,'go':.23,'prendre':False}) for r in('cerveau','bouche')];time.sleep(2)
for r in IA:pont({'a':'telecharger','role':r})
t0=time.time();et={}
while time.time()-t0<900:
    pont({'a':'etat'});time.sleep(5);e=ev(['etat'],10)
    if e:et=dict(e['roles'])
    if all(et.get(r,{}).get('etat')=='pret' for r in IA):break
ok('téléchargements par l\'appli',all(et.get(r,{}).get('etat')=='pret' for r in IA),{r:et.get(r) for r in IA});photo('2telecharge')
def sonde():
    """L'écoute seule, sans l'écran : combien de temps, et ce qu'elle dit."""
    print('     processeur',adb('shell "grep -o -w -E \'avx2|avx|sse4_2|fma\' /proc/cpuinfo | sort | uniq -c"').replace('\n',' '),'| mémoire',adb('shell "grep -E \'MemTotal|MemAvail\' /proc/meminfo"').replace('\n',' '))
    print('     programmes',adb('shell "ps -A -o RSS,PCPU,NAME,ARGS | grep -E \'llama|ecoute|transcribe\' | grep -v grep"')[:600])
    subprocess.run([sys.executable,'-m','piper','-m','/tmp/fr_FR-siwis-medium.onnx','-c','/tmp/fr_FR-siwis-medium.onnx.json','-f','/tmp/v0.wav'],input='Bonjour, il fait beau.',text=True,check=True,capture_output=True)
    sh('ffmpeg -loglevel error -y -i /tmp/v0.wav -ar 16000 -ac 1 /tmp/s.wav; adb push /tmp/s.wav /data/local/tmp/s.wav; adb shell chmod 644 /data/local/tmp/s.wav')
    lib=os.path.dirname(adb(f'shell pm path {P}').replace('package:',''))+'/lib/x86_64';m=adb(f'shell "ls /sdcard/Android/data/{P}/files/*cohere* /sdcard/Android/data/{P}/files/*/*cohere*" 2>/dev/null').split('\n')[0]
    adb(f'shell cp {m} /data/local/tmp/m.gguf',200)
    t0=time.time();o=adb("shell 'cd /data/local/tmp; date +%T; (echo /data/local/tmp/s.wav; echo /data/local/tmp/s.wav) | LD_LIBRARY_PATH="+lib+" timeout 200 "+lib+"/libecoute.so m.gguf 4 2>&1 | while read l; do echo $(date +%T) $l; done | tail -14; rm m.gguf'",230);print('     écoute seule',f'{time.time()-t0:.0f}s',m[-40:],o[-900:],flush=True)
    print('     journal oreille',adb(f'shell run-as {P} tail -5 cache/oreille.log')[-500:],flush=True)
def tourne():
    adb('root');time.sleep(3)
    print('     tourne :',adb('shell "ps -A -o PID,STAT,PCPU,RSS,WCHAN,ARGS | grep -E \'llama|ecoute.so|testvitesse\' | grep -v grep"')[:1500],flush=True)
    a=adb(f'shell "debuggerd -j $(adb shell pidof {P} | cut -d" " -f1)"') if 0 else adb('shell debuggerd -j '+adb(f'shell pidof {P}').split(' ')[0],60)
    for b in a.split('\n\n'):
        if 'fr.sou.testvitesse' in b or '"main"' in b:print('     PILE '+'\n       '.join(b.strip().split('\n')[:16]),flush=True)
    for x in adb('shell pidof libllama_server.so').split():print('     MOTEUR',x,adb('shell debuggerd -b '+x,60)[:2600],flush=True)
    p.go()
p.js("window.N0=EV.length;__pont({e:'pause'})");pont({'a':'pret'})
t0=time.time()
while time.time()-t0<100 and int(p.js("EV.filter(e=>e.quoi==='réveil').length") or 0)<2:time.sleep(4)
time.sleep(5);print('     réveil',f'{time.time()-t0:.0f}s',p.js("EV.filter(e=>e.quoi==='réveil').length"),flush=True);tourne()
def dire(t,i):
    subprocess.run([sys.executable,'-m','piper','-m','/tmp/fr_FR-siwis-medium.onnx','-c','/tmp/fr_FR-siwis-medium.onnx.json','-f',f'/tmp/v{i}.wav'],input=t,text=True,check=True,capture_output=True)
    sh(f'ffmpeg -loglevel error -y -i /tmp/v{i}.wav -af adelay=600 -ar 16000 -ac 1 -f s16le /tmp/m{i}.raw; adb push /tmp/m{i}.raw /data/local/tmp/micro.raw; adb shell chmod 644 /data/local/tmp/micro.raw')
    n=len(dis());d=p.js('Date.now()');b=json.loads(p.js("JSON.stringify((r=>[r.x+r.width/2,r.y+r.height/2,innerWidth])(document.getElementById('orbe').getBoundingClientRect()))"))
    X,Y=b[0],b[1];p.cdp('Input.dispatchTouchEvent',type='touchStart',touchPoints=[{'x':X,'y':Y}]);time.sleep(.08);p.cdp('Input.dispatchTouchEvent',type='touchEnd',touchPoints=[]);e=ev(['ecoute','manque'],15,d);print('     écoute lancée',e and e['e'],p.js('[__t().et,innerWidth,innerHeight,document.hidden].join()'),flush=True)
    time.sleep(3);etat=p.js("document.getElementById('bulle').textContent");nv=p.js(f"EV.filter(e=>e.e==='niveau'&&e.q>{d}).length+' niveaux, max '+Math.max(0,...EV.filter(e=>e.e==='niveau'&&e.q>{d}).map(e=>e.v))");time.sleep(.2)          # aucun second appui : la phrase doit se finir toute seule
    e=ev(['fin','erreur','muet','module'],60,d) or (tourne() or ev(['fin','erreur','muet','module'],140,d));time.sleep(3);l=dis()[n:]
    print('     ',time.strftime('%H:%M:%S'),nv,'| écran :',etat,'| force',p.js(f"JSON.stringify(EV.filter(e=>e.q>{d}&&e.quoi==='écoute').map(e=>e.note))"),'| suite :',p.js(f"EV.filter(e=>e.q>{d}&&!['niveau','mot','etat'].includes(e.e)).map(e=>e.e+(e.quoi?':'+e.quoi+' '+e.sec.toFixed(2)+'s '+(e.note||''):'')).join(' > ')"),flush=True)
    return e,l,d
e,l,d=dire("C'est quoi un condensateur ?",1);ok('question à la voix, réponse',e and e['e']=='fin' and any('condensateur' in x['t'].lower() for x in l if x['q']=='moi'),l);photo('3question')
e,l,d=dire("Rappelle-moi d'acheter le transformateur demain à dix heures.",2);T=json.loads(p.js("JSON.stringify(JSON.parse(localStorage.appli1).taches||[])"));ok('tâche dictée',any('transfo' in x['t'].lower() and x['j']==1 and x['h']==10 for x in T),[l,T])
e,l,d=dire("Mets le fond plus sombre.",3);ok('elle se modifie',e and e['e']=='module' and e.get('reglages',{}).get('sombre',0)>62,e or l);photo('4modifie')
p.js("[...document.querySelectorAll('#pan button')].find(b=>b.textContent==='Garder')?.click()")
def ecrire(t,**k):
    n=len(dis());d=p.js('Date.now()');pont({'a':'ecrire','t':t,'role':'','parle':False,'humour':50,'franchise':90,'contexte':'','reglages':'{}',**k});e=ev(['fin','erreur','module'],240,d);time.sleep(1);return e,dis()[n:]
e,l=ecrire("Note cette idée : une lampe faite avec un vieux casque de moto");ok('idée gardée',e and e['e']=='fin' and p.js("__t().N.length")>=1,l)
for r in['cerveau']:
    d=p.js('Date.now()');pont({'a':'examen','role':r});e=ev(['fin','erreur'],900,d);ok('examen '+r,e and e['e']=='fin',e and e.get('t'));photo('5examen_'+r)
e,l,d=dire("Pourquoi le carbone est si solide ?",4);ok('réponse du tac au tac',e and e['e']=='fin' and e.get('qui')=='Discuter',l);photo('6tac')
ok('toujours vivante',bool(adb(f'shell pidof {P}')))
print('== journal');print('\n'.join(x for x in adb('logcat -d').split('\n') if any(k in x for k in['AndroidRuntime','I page','W page','FATAL','FortifyRuntime',' DEBUG ']))[-5000:])
print('RATÉS :',rate or 'aucun');sys.exit(bool(rate))
