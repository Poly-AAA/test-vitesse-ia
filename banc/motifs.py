"""Vérifie toutes les expressions de l'appli avec ICU, le moteur d'Android."""
import json,re,glob,os,sys,icu
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__)));A=R+'/app/src/main/assets/';C=json.load(open(A+'consignes.json'));X=json.load(open(A+'examen.json'));mal=0;n=0
def P(m):
    global mal,n;n+=1
    try:return icu.RegexPattern.compile(m)
    except Exception as e:mal+=1;print('REFUSÉ',m[:90],e)
for m,_ in C['evident']:P(m)
P('(?i)'+C['trad'])
for k in C['langues']:P(r"(?i)\s*(,\s*)?\b(en|vers l'|vers le|dans la langue)\s*"+k+r"\b")
for r in X.values():
    if isinstance(r,list):
        for q in r:
            for m in q[1:]:P('(?is)'+m)
for f in glob.glob(R+'/app/src/main/java/**/*.java',recursive=True):
    s=open(f).read()
    if 'UNICODE_CHARACTER_CLASS' in s:mal+=1;print('OPTION INTERDITE',f)
    for m in re.findall(r'(?:compile|matches|replaceAll|replaceFirst|split)\("((?:[^"\\]|\\.)+)"',s):P(json.loads('"'+m.replace("\\'","'")+'"'))
src=open(R+'/banc/essai.py').read();ns={};i=src.index('PH=[');exec(src[i:src.index('def extraire')],ns);b=0;t=0
for p,a in ns['PH']+ns['NV']:
    v=next((r for m,r in C['evident'] if icu.RegexPattern.compile(m).matcher(p.strip().lower()).find()),None);w=next((r for m,r in C['evident'] if re.search(m,p.strip().lower())),None);t+=1;b+=v==w
    if v!=w:print('DIFFÉRENT',p,v,w)
print(n,'motifs,',mal,'refusés ;',b,'phrases identiques sur',t);sys.exit(bool(mal or b<t))
