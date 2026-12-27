"""Drives the emulator: seeds the app's settings, sets the clock, taps by label, takes pictures."""
import subprocess as sp, re, time, struct, os
P='app.wakt.sandbox'
_run=sp.run
def run(*a,**k):
    try: return _run(*a,**{'timeout':90,**k})
    except sp.TimeoutExpired: print('timeout',a[0][:4],flush=True); return sp.CompletedProcess(a[0],1,'' if k.get('text') else b'','')
sp.run=run
def sh(*a): return sp.run(['adb','shell',*a],capture_output=True,text=True).stdout
def vint(n):
    o=b''
    while True:
        b=n&127; n>>=7; o+=bytes([b|(128 if n else 0)])
        if not n: return o
def ld(f,b): return vint(f<<3|2)+vint(len(b))+b
def prefs(**kw):
    out=b''
    for k,v in kw.items():
        val=(b'\x08'+vint(int(v))) if isinstance(v,bool) else (b'\x18'+vint(v)) if isinstance(v,int) else (b'\x39'+struct.pack('<d',v)) if isinstance(v,float) else ld(5,v.encode())
        out+=ld(1,ld(1,k.encode())+ld(2,val))
    open('/tmp/p','wb').write(out)
    sh('am','force-stop',P); sp.run(['adb','push','/tmp/p','/data/local/tmp/p'],capture_output=True)
    uid=sh('stat','-c','%U:%G',f'/data/data/{P}').strip()
    print(sh(f'mkdir -p /data/data/{P}/files/datastore; cp /data/local/tmp/p /data/data/{P}/files/datastore/wakt_settings.preferences_pb; chown -R {uid} /data/data/{P}/files; restorecon -R /data/data/{P}/files; ls -l /data/data/{P}/files/datastore'))
BASE=dict(onboarded=True,tour_seen=True,latitude=23.8103,longitude=90.4125,location_label='Dhaka',theme_mode='LIGHT')
def ui():
    for _ in range(4):
        sh('uiautomator','dump','/sdcard/u.xml'); x=sh('cat','/sdcard/u.xml')
        if '<node' in x: return [(m[0],m[1],tuple(map(int,re.findall(r'\d+',m[2])))) for m in re.findall(r'text="([^"]*)".*?content-desc="([^"]*)".*?bounds="([^"]*)"',x)]
        time.sleep(1)
    return []
OUT=os.environ.get('OUT','screens/out'); os.makedirs(OUT,exist_ok=True); n=[0]
def shot(name):
    n[0]+=1; open(f'{OUT}/{n[0]:02}-{name}.png','wb').write(sp.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout); print('shot',name,flush=True)
def find(*labels,exact=False):
    u=ui()
    for l in labels:
        for t,d,b in u:
            if (l in(t,d)) if exact else (l in t or l in d): return b
def tap(*labels,wait=2,**k):
    b=find(*labels,**k)
    if b: sh('input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2)); time.sleep(wait)
    print('tap',labels,bool(b),flush=True); return bool(b)
def scr(d=700): sh('input','swipe','540',str(1200+d//2),'540',str(1200-d//2),'500'); time.sleep(1.2)
def back(): sh('input','keyevent','4'); time.sleep(2)
def lang(l): sh('cmd','locale','set-app-locales',P,'--locales',l); time.sleep(3)
def clock(s): sh('date',s); time.sleep(1); print(sh('date').strip())
def start(wait=7): sh('am','force-stop',P); sh('am','start','-n',P+'/app.wakt.MainActivity'); time.sleep(wait)
def setup(net=False):
    sp.run(['adb','root'],capture_output=True); time.sleep(5)
    if not net: sh('svc','wifi','disable'); sh('svc','data','disable')
    sh('settings','put','global','auto_time','0'); sh('settings','put','global','auto_time_zone','0')
    sh('cmd','alarm','set-timezone','Asia/Dhaka'); sh('setprop','persist.sys.timezone','Asia/Dhaka')
    sh('settings','put','global','sysui_demo_allowed','1')
    sh('pm','grant',P,'android.permission.POST_NOTIFICATIONS'); sh('pm','grant',P,'android.permission.ACCESS_COARSE_LOCATION')
