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
def walk(lang,T):
    scroll_to(T['card']); shot(lang+'-card1'); tap(T['next']); shot(lang+'-card2-button')
    b=find(T['card']); y=b[1]+350 if b else 1200
    sh('input','swipe','900',str(y),'150',str(y),'200'); time.sleep(2); shot(lang+'-card3-swiped')
    tap(T['expl'],wait=3); shot(lang+'-reader'); sh('input','keyevent','4'); time.sleep(2)
    tap(T['all'],wait=3); shot(lang+'-list'); sh('input','keyevent','4'); time.sleep(2)
    tap(T['quran'],exact=True,wait=3); shot(lang+'-surahs'); tap(T['s1'],wait=4); shot(lang+'-surah1'); scr(900); tap(T['notes']); shot(lang+'-notes')
    sh('input','keyevent','4'); time.sleep(2); tap(T['today'],exact=True,wait=3)
walk('en',dict(card='Hadith for today',next='Next hadith',expl='Explanation',all='See all',quran='Quran',s1='Al-Fa',notes="Translator",today='Today'))
sh('cmd','locale','set-app-locales',P,'--locales','bn'); time.sleep(5)
sh('am','force-stop',P); sh('am','start','-n',P+'/app.wakt.MainActivity'); time.sleep(8); shot('bn-today')
print([x[:2] for x in ui() if x[1]])
walk('bn',dict(card='আজকের হাদিস',next='পরের হাদিস',expl='ব্যাখ্যা',all='সব দেখুন',quran='কুরআন',s1='ফাতিহা',notes='টীকা',today='আজ'))
sh('cmd','locale','set-app-locales',P,'--locales','en'); time.sleep(4)
sh('am','force-stop',P); sh('am','start','-n',P+'/app.wakt.MainActivity'); time.sleep(8)
tap('Settings',exact=True,wait=3)
for _ in range(3): scr(1100)
shot('settings'); scroll_to('Sources'); tap('Sources',exact=True,wait=3); shot('sources')
