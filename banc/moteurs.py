"""Quel moteur fait tomber le téléphone virtuel ? Chacun seul, puis ensemble, sans l'appli."""
import os,subprocess,time
P='fr.sou.testvitesse'
def adb(c,t=60):
    try:return subprocess.run('adb '+c,shell=True,capture_output=True,text=True,timeout=t).stdout.strip()
    except subprocess.TimeoutExpired:return 'delai'
print(adb('install -r a.apk',300));subprocess.Popen('while true; do adb wait-for-device; adb logcat -b all -v time >> /tmp/lc.txt 2>/dev/null; echo ===COUPURE $(date +%T) >> /tmp/lc.txt; sleep 1; done',shell=True)
os.system('curl -fsSLo /tmp/p.gguf https://huggingface.co/LiquidAI/LFM2-350M-GGUF/resolve/main/LFM2-350M-Q4_K_M.gguf; curl -fsSLo /tmp/e.gguf https://huggingface.co/handy-computer/cohere-transcribe-2.0-nano-gguf/resolve/main/cohere-transcribe-2.0-nano-Q8_0.gguf')
for f in('p','e'):adb(f'push /tmp/{f}.gguf /data/local/tmp/{f}.gguf',200)
def lib():return os.path.dirname(adb(f'shell pm path {P}').replace('package:',''))+'/lib/x86_64'
boot=lambda:adb('shell cat /proc/sys/kernel/random/boot_id')
L=lambda port,np,t:f'{{lib}}/libllama_server.so -m p.gguf -c {8192*np} -np {np} -t {t} --host 127.0.0.1 --port {port} --jinja --device none -ngl 0'
E='(echo; sleep 40) | {lib}/libecoute.so e.gguf 4'
for nom,l in[('écoute seule',[E]),('bouche seule',[L(18103,1,3)]),('cerveau seul',[L(18101,2,4)]),('bouche + cerveau',[L(18103,1,3),L(18101,2,4)]),('les trois',[E,L(18103,1,3),L(18101,2,4)])]:
    b=boot();d=lib();t0=time.time()
    for i,c in enumerate(l):subprocess.Popen(['adb','shell',f'cd /data/local/tmp; LD_LIBRARY_PATH={d} timeout 45 sh -c "{c.replace("{lib}",d)}" > s{i}.log 2>&1'])
    r=[]
    for k in range(8):time.sleep(5);r.append(adb('shell "grep MemAvail /proc/meminfo"',10).split()[1:2]+[adb('shell "curl -s -m 2 http://127.0.0.1:18101/health; curl -s -m 2 http://127.0.0.1:18103/health"',12)])
    ok=boot()==b;print('==',nom,'TIENT' if ok else 'REDÉMARRÉ, raison : '+adb('shell getprop sys.boot.reason.last')+' '+adb('shell getprop ro.boot.bootreason'),r,flush=True)
    for i in range(len(l)):print('   ',adb(f'shell tail -4 /data/local/tmp/s{i}.log')[-500:].replace('\n',' / '),flush=True)
    if not ok:adb('wait-for-device');time.sleep(45)
    time.sleep(8)
t=open('/tmp/lc.txt',errors='ignore').read().split('\n')
for i,x in enumerate(t):
    if '===COUPURE' in x:print('\n'.join(t[max(0,i-45):i+1]))
