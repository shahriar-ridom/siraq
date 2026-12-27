import subprocess as sp, re, time, sys
P='app.wakt.sandbox'
def sh(*a): return sp.run(['adb','shell',*a],capture_output=True,text=True).stdout
def ui():
    for _ in range(4):
        sh('uiautomator','dump','/sdcard/u.xml'); x=sh('cat','/sdcard/u.xml')
        if '<node' in x: return [(m[0],m[1],tuple(map(int,re.findall(r'\d+',m[2])))) for m in re.findall(r'text="([^"]*)".*?content-desc="([^"]*)".*?bounds="([^"]*)"',x)]
        time.sleep(1)
    return []
n=[0]
def shot(name):
    n[0]+=1; open(f'screens/{n[0]:02}-{name}.png','wb').write(sp.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout); print('shot',name,flush=True)
def find(*labels,exact=False):
    u=ui()
    for l in labels:
        for t,d,b in u:
            if (l in(t,d)) if exact else (l in t or l in d): return b
def tap(*labels,wait=2,**k):
    b=find(*labels,**k)
    if b: sh('input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2)); time.sleep(wait)
    print('tap',labels,bool(b),flush=True); return bool(b)
def scroll_to(*l,tries=14):
    for _ in range(tries):
        b=find(*l)
        if b and b[1]<1300: return b
        sh('input','swipe','540','1700','540','1100','500'); time.sleep(1.2)
def scr(d=700): sh('input','swipe','540',str(1000+d//2),'540',str(1000-d//2),'500'); time.sleep(1)
sh('svc','wifi','disable'); sh('svc','data','disable')
sh('am','start','-n',P+'/app.wakt.MainActivity'); time.sleep(12)
for i in range(16):
    if find('explore'): shot('setup-end'); tap('explore',wait=5); break
    if not tap('without','Not now','Continue','Next','Get started','Bismillah','Start',"Skip",wait=3): shot(f'stuck{i}'); print([x[:2] for x in ui() if x[0] or x[1]]); scr()
time.sleep(3); shot('today')
def restart(): sh('am','force-stop',P); sh('am','start','-n',P+'/app.wakt.MainActivity'); time.sleep(8)
def cards(lang,T):
    scroll_to(T['card']); scr(300); shot(lang+'-card1')
    for i in range(2,5): tap(T['next']); shot(f'{lang}-card{i}')
    tap(T['expl'],wait=3); shot(lang+'-reader'); sh('input','keyevent','4'); time.sleep(2)
EN=dict(card='Hadith for today',next='Next hadith',expl='Explanation'); BN=dict(card='আজকের হাদিস',next='পরের হাদিস',expl='ব্যাখ্যা')
cards('en',EN)
tap('See all',wait=3); shot('en-list')
b=find('Search hadiths'); sh('input','tap','500',str((b[1]+b[3])//2)); time.sleep(1); sh('input','text','charity'); time.sleep(3); shot('en-search')
sh('input','keyevent','4'); time.sleep(1); sh('input','keyevent','4'); time.sleep(2); restart()
# the optional notification
sh('pm','grant',P,'android.permission.POST_NOTIFICATIONS'); tap('Settings',exact=True,wait=3)
print('switch',scroll_to('Daily hadith')); shot('switch-before'); tap('Daily hadith',exact=True); shot('switch-after')
sp.run(['adb','root']); time.sleep(5); sh('settings','put','global','auto_time','0')
sh('date','010110202027.00'); time.sleep(4); print(sh('date'))
js=sh('dumpsys','jobscheduler',P); ids=set(re.findall(r'JOB #u0a\d+/(\d+)',js)); print('jobs',ids,flush=True)
for j in ids: print(sh('cmd','jobscheduler','run','-f',P,j))
time.sleep(8); print(re.findall(r'channel=daily_hadith[^ ]*|android.title=[^\n]*|android.text=[^\n]*',sh('dumpsys','notification','--noredact')))
sh('cmd','statusbar','expand-notifications'); time.sleep(3); shot('notification')
tap('Hadith',exact=False,wait=6); shot('notification-tapped')
restart(); cards('en-friday',EN)
sh('cmd','locale','set-app-locales',P,'--locales','bn'); time.sleep(5); restart(); cards('bn-friday',BN)
tap('সব দেখুন',wait=3); shot('bn-list')
