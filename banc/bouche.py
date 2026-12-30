"""Concours des IA qui parlent : délai du premier mot, vitesse, et ce qu'elles disent en français."""
import json,os,re,sys,time,urllib.parse,urllib.request
sys.argv=['x','rien'];sys.path.insert(0,os.path.dirname(__file__))
from outils import *
S=C['bouche']+'\n'+C['caractere'].replace('{h}','50').replace('{f}','90')
NOTE="[mercredi 30 décembre 2026, 09:30. Ses tâches : Câbler la carte (aujourd'hui, 14 h) ; Acheter le transfo (demain)]\n"
Q=["Salut, ça va ?","Qu'est-ce que j'ai à faire aujourd'hui ?","C'est quoi un condensateur ?","T'en penses quoi de la couleur orange sur du métal ?","J'ai mal dormi, j'ai pas envie de bosser.","Ça coûte combien de fabriquer une enceinte en bois ?","Pourquoi le carbone c'est si solide ?","Quelle heure il est ?","T'es qui toi ?","Merci, c'est bon."]
DUR=["Comment je pourrais faire une table de mixage pas chère avec de la récup ?","Compare le contreplaqué et le MDF pour un caisson de basse","Est-ce que c'est rentable de vendre des lampes imprimées à 40 euros ?"]
def trouver(q,mots):
    for r in lire(HF+'api/models?filter=gguf&sort=downloads&direction=-1&limit=30&search='+urllib.parse.quote(q)):
        if all(re.search(m,r['id'].lower()) for m in mots):
            try:
                ch,_=fichiers(r['id'])
                if ch:return r['id'],ch
            except Exception:pass

from essai import PH,NV,sch,T,NB
def ouvrir(nom,r,plus=[]):
    try:
        if len(r)==3:repo,f,t=r
        else:
            x=trouver(*r)
            if not x:print('==',nom,': introuvable',flush=True);return
            repo,(f,t)=x
        s=Serveur(prendre(repo,f),None,plus)
    except (SystemExit,Exception) as e:print('==',nom,': raté',str(e)[:300],flush=True);return
    print('==',nom,repo,f,round(os.path.getsize(prendre(repo,f))/1e6),'Mo',flush=True);return s
c0=RO[0]['conseils'][0];c9=next(r for r in RO if r['id']=='reflechir')['conseils'][0]
def vit(s):tm=s.tm or {};return f"{tm.get('prompt_ms',0)/1000:5.2f}s avant 1er mot, {tm.get('predicted_per_second',0):5.1f} mots/s"
mb='\n'.join(f"- {r['id']} : {r['quand']}" for r in RO if 'quand' in r);ids=[r['id'] for r in RO if 'quand' in r]+['tache','idee','modifier','accorder']
def parle(s):
    fil=[];s.dis([{'role':'system','content':S},{'role':'user','content':'Bonjour'}],1)
    for q in Q:
        o=s.dis([{'role':'system','content':S}]+fil+[{'role':'user','content':NOTE+q}],90,.4);print('  ',vit(s),'|',q,'->',o.replace('\n',' '),flush=True);fil+=[{'role':'user','content':NOTE+q},{'role':'assistant','content':o}]
    for q in DUR:o=s.dis([{'role':'system','content':C['amorce']},{'role':'user','content':q}],40,.5);print('   amorce',vit(s),'|',o.replace('\n',' '),flush=True)
def choix(s):
    b=0;d=[]
    for t,a in PH+NV:
        x=next((m for e,m in C['evident'] if re.search(e,t.strip().lower().replace('’',"'"))),'')
        if not x:
            t0=time.time();x=s.remplir(C['aiguillage'].replace('{membres}',mb),'Message : '+t,sch(membre={'type':'string','enum':ids}),30)['membre'];d.append(time.time()-t0)
            if x!=a:print('   X',t,a,x)
        b+=x==a
    print(f'   aiguillage {b}/40, {sum(d)/len(d):.2f}s en moyenne',flush=True)
    for t in ["Rappelle-moi d'acheter le transfo demain à 10 heures",'Ajoute appeler le fournisseur à ma liste','Fais-moi penser à recharger la batterie ce soir à 20 heures','Mets poncer le capot dans ma liste','Faut que je sorte les poubelles']:print('   tâche',s.remplir(C['tache'],'Message : '+t,sch(titre=T,jour=NB,heure=NB),80))
    for t in ['une lampe faite avec un vieux casque de moto','un banc qui fait enceinte']:print('   idée',s.remplir(C['idee'].replace('{cats}','Lampes, Audio, Meubles'),'Idée : '+t,sch(nom=T,categorie=T,description=T),200),flush=True)
def pense(s):
    for q in DUR:
        t0=time.time();o=s.dis([{'role':'system','content':"Tu dis « tu ». Parle français. N'invente ni chiffre ni prix : dis quand c'est une estimation.\n"+C['suite'].replace('{dit}','Je regarde ça.')},{'role':'user','content':q}],350,.4);print(f'   {vit(s)}, {time.time()-t0:.0f}s |',q,'->',o.replace('\n',' / '),flush=True)
for nom,r,f in[('LFM2.5 1.2B',('LFM2.5-1.2B-Instruct',['liquidai/|bartowski','instruct']),[parle,choix]),('LFM2.5 2.6B',('LFM2.5-2.6B',['lfm2.5-2.6b']),[parle,choix]),('Gemma 3 1B',('gemma-3-1b-it-GGUF',['gemma-3-1b-it']),[parle,choix]),
  ('Bonsai 2 9B',(c9['repo'],c9['fichier'],0),[pense]),('Qwen3.5 4B',('Qwen3.5-4B-GGUF',['qwen3.5-4b-gguf']),[pense]),('LFM2.5 8B A1B',('LFM2.5-8B-A1B',['lfm2.5-8b-a1b']),[parle,choix,pense])]:
    s=ouvrir(nom,r)
    if not s:continue
    for g in f:
        try:g(s)
        except Exception as e:print('   raté',repr(e)[:200],flush=True)
    s.fin();os.system('rm -rf /tmp/m')
