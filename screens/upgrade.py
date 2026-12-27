"""Fills the old app with a few days of use, installs the new one over it, and compares what is left.
The phone has no network throughout, so neither app can reach the real server."""
import subprocess as sp,sys,json,time,re,glob
import dev; from dev import *
dev.P=P='app.wakt'; DB=f'/data/data/{P}/databases'
def sql(q):
    r=sp.run(['adb','shell',f'sqlite3 -json {DB}/$(basename $(ls {DB}/*.db | head -1)) "{q}"'],capture_output=True,text=True); return json.loads(r.stdout) if r.stdout.strip().startswith('[') else r.stdout+r.stderr
def state():
    sh('am','force-stop',P); time.sleep(1); names=[t['name'] for t in sql("select name from sqlite_master where type='table' and name not like 'sqlite%' and name not in ('android_metadata','room_master_table')")]
    return {t:sql(f'select * from {t}') for t in names}
def raw(): return sp.run(['adb','exec-out','cat',f'/data/data/{P}/files/datastore/wakt_settings.preferences_pb'],capture_output=True).stdout
def keys(b):
    """name -> value bytes of a preferences file"""
    def v(b,i):
        n=s=0
        while True:
            c=b[i]; i+=1; n|=(c&127)<<s; s+=7
            if c<128: return n,i
    o={}; i=0
    while i<len(b):
        _,i=v(b,i); n,i=v(b,i); e=b[i:i+n]; i+=n; j=1; k,j=v(e,j); name=e[j:j+k].decode(); o[name]=e[j+k:].hex()
    return o
def ver(): return re.findall(r'versionCode=\d+|versionName=\S+|firstInstallTime=.*|signatures=.*',sh('dumpsys','package',P))[:4]
old,new=sys.argv[1:3]
setup(); clock('122110002026.00'); setup()
net=sh('ping','-c','1','-W','3','8.8.8.8'); print('NETWORK','off' if '1 received' not in net else 'ON')
if '1 received' in net: sys.exit('the phone has a network; stopping')
print(sp.run(['adb','install','-g',old],capture_output=True,text=True)); print(ver())
sh('am','start','-n',P+'/app.wakt.MainActivity'); time.sleep(12)
prefs(**{**BASE,'theme_mode':'DARK','display_name':'Test Person','calc_method':'KARACHI','hijri_offset_days':1,'bedtime_minutes':1380})
for d in (22,23,24,25,26,27):
    for t in ('0600','1300','1600','1735','2000'):
        clock(f'12{d}{t}2026.00'); sh('am','start','-n',P+'/app.wakt.MainActivity'); time.sleep(6)
        for _ in range(3):
            if tap('On time',wait=2): break
            scr(350)
        sh('am','force-stop',P)
clock('122721002026.00'); start(8); shot('old-home'); tap('Journey',exact=True,wait=3); shot('old-journey'); tap('Deeds',exact=True,wait=2); shot('old-deeds')
a=state(); ka=keys(raw()); print('BEFORE',{t:len(r) if isinstance(r,list) else r for t,r in a.items()}); print(sorted(ka))
print(sp.run(['adb','install','-r','-g',new],capture_output=True,text=True)); print(ver())
start(14); shot('new-home'); scr(900); shot('new-home2'); tap('Journey',exact=True,wait=3); shot('new-journey'); tap('Progress',exact=True,wait=3); shot('new-progress'); tap('Quran',exact=True,wait=3); tap('Al-Faatiha',wait=4); shot('new-quran'); back(); tap('Hadith',exact=True,wait=4); shot('new-hadith'); tap('Today',exact=True,wait=3); scr(-1500); scr(-1500); tap('Settings',exact=True,wait=3); shot('new-settings')
b=state(); kb=keys(raw()); print('AFTER',{t:len(r) if isinstance(r,list) else r for t,r in b.items()}); print(sorted(kb))
bad=0
for t,r in a.items():
    same=r==b.get(t); print('TABLE',t,'same' if same else 'CHANGED'); 
    if not same: bad+=1; print('  before',json.dumps(r)[:700]); print('  after ',json.dumps(b.get(t))[:700])
for k,x in ka.items():
    if kb.get(k)!=x: bad+=1; print('SETTING changed',k,x,kb.get(k))
print('NEW SETTINGS',[k for k in kb if k not in ka]); print('RESULT differences:',bad)
