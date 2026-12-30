"""Concours des IA qui parlent : délai du premier mot, vitesse, et ce qu'elles disent en français."""
import json,os,re,sys,time,urllib.parse,urllib.request
sys.argv=['x','rien'];sys.path.insert(0,os.path.dirname(__file__))
from outils import *
S=C.get('bouche') or C['cerveau'];S+='\n'+C['caractere'].replace('{h}','50').replace('{f}','90')
CTX="\n\nCe que tu sais de lui :\nTâches : Câbler la carte (aujourd'hui, 14 h) ; Acheter le transfo (demain)\nNous sommes le mercredi 30 décembre 2026, 09:30."
Q=["Salut, ça va ?","Qu'est-ce que j'ai à faire aujourd'hui ?","C'est quoi un condensateur ?","T'en penses quoi de la couleur orange sur du métal ?","J'ai mal dormi, j'ai pas envie de bosser.","Ça coûte combien de fabriquer une enceinte en bois ?","Pourquoi le carbone c'est si solide ?","Raconte-moi une blague courte.","Merci, c'est bon."]
def trouver(q,mots):
    for r in lire(HF+'api/models?filter=gguf&sort=downloads&direction=-1&limit=30&search='+urllib.parse.quote(q)):
        if all(re.search(m,r['id'].lower()) for m in mots):
            try:
                ch,_=fichiers(r['id'])
                if ch:return r['id'],ch
            except Exception:pass
L=[('LFM2.5 1.2B',('LFM2.5-1.2B-Instruct',['instruct'])),('LFM3 1.7B',('LFM3-1.7B',['lfm3-1.7b'])),('Qwen3.5 0.8B',('Qwen3.5-0.8B-GGUF',['qwen3.5-0.8b-gguf'])),('Qwen3.5 2B',('Qwen3.5-2B-GGUF',['qwen3.5-2b-gguf'])),('Gemma 4 E2B',('gemma-4-E2B-it-GGUF',['gemma-4-e2b-it'])),('Gemma 3 1B',('gemma-3-1b-it-GGUF',['gemma-3-1b-it'])),('Ministral 3 3B',('Ministral-3-3B-Instruct-GGUF',['ministral-3-3b-instruct'])),('Bonsai 2 2B',None)]
for nom,r in L:
    try:
        if r is None:c=RO[0]['conseils'][0];repo,f,t=c['repo'],c['fichier'],0
        else:
            x=trouver(*r)
            if not x:print('==',nom,': introuvable');continue
            repo,(f,t)=x
        s=Serveur(prendre(repo,f))
    except (SystemExit,Exception) as e:print('==',nom,': raté',str(e)[:300],flush=True);continue
    print('==',nom,repo,f,round(t/1e6),'Mo',flush=True)
    try:
        fil=[];s.dis([{'role':'system','content':S+CTX},{'role':'user','content':'Bonjour'}],1)
        for q in Q:
            t0=time.time();o=s.dis([{'role':'system','content':S+CTX}]+fil[-6:]+[{'role':'user','content':q}],120,.5);tm=s.tm or {}
            print(f"   {tm.get('prompt_ms',0)/1000:5.2f}s avant 1er mot, {tm.get('predicted_per_second',0):5.1f} mots/s | {q} -> {o}".replace('\n',' '),flush=True);fil+=[{'role':'user','content':q},{'role':'assistant','content':o}]
    except Exception as e:print('   raté',str(e)[:200])
    s.fin();os.system('rm -rf /tmp/m')
