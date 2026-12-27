import sys
from dev import *
SUN={k:v for k,v in BASE.items() if k!='theme_mode'}
def type_(s): sh('input','text',s.replace(' ','%s')); time.sleep(2.5)
def field(): tap('Search by topic','বিষয় দিয়ে',wait=1.5)
def a():
    prefs(**SUN); clock('122914202026.00'); start(18); shot('day-top')
    tap('On time',wait=3); shot('day-logged'); scr(1300); shot('day-scroll'); scr(1300); shot('day-scroll2')
    tap('Quran',exact=True,wait=3); shot('read'); tap('Hadith',exact=True,wait=4); shot('hadith-start')
    field(); type_('patiance'); time.sleep(3); shot('hadith-patiance'); sh('input','keyevent','4'); time.sleep(1); shot('hadith-patiance2')
    tap('Clear',wait=2); tap('Parents',exact=True,wait=3); shot('hadith-parents')
    back(); tap('All topics',wait=3); shot('hadith-topics'); back()
    field(); type_('charity'); sh('input','keyevent','4'); time.sleep(1); shot('hadith-charity'); scr(500)
    b=(540,1200); sh('input','tap','540','1300'); time.sleep(3); shot('hadith-reader'); back(); shot('back-to-results')
    for t in ('Dhikr','Journey'): tap(t,exact=True,wait=3); shot(t)
    tap('Progress',exact=True,wait=3); shot('progress')
    tap('Today',exact=True,wait=3)
    for _ in range(3): sh('input','swipe','540','700','540','1900','200'); time.sleep(1)
    tap('Settings',wait=3); shot('settings')
def b():
    prefs(**SUN); clock('122907002026.00'); start(18); shot('sunrise')
    for c,n in (('122916502026.00','near-sunset'),('122917102026.00','sunset'),('122917302026.00','dusk'),('122920102026.00','night'),('122923402026.00','late'),('123004402026.00','before-fajr')):
        clock(c); start(12); shot(n)
        if n in('night','late'): scr(1300); shot(n+'-scroll'); scr(1300); shot(n+'-scroll2')
        if n=='night':
            tap('Quran',exact=True,wait=3); shot('night-read'); tap('Hadith',exact=True,wait=4); shot('night-hadith'); tap('Journey',exact=True,wait=3); tap('Progress',exact=True,wait=3); shot('night-progress')
    clock('010113302027.00'); start(12); shot('friday'); scr(1100); shot('friday-scroll')
    sh('pm','revoke',P,'android.permission.ACCESS_COARSE_LOCATION'); prefs(onboarded=True,tour_seen=True); clock('122910002026.00'); start(12); shot('no-location'); scr(1100); shot('no-location-scroll')
def c():
    prefs(**SUN); clock('122914202026.00'); lang('bn'); start(18); shot('bn-day'); scr(1300); shot('bn-scroll'); scr(1300); shot('bn-scroll2')
    tap('কুরআন',exact=True,wait=3); shot('bn-read'); tap('হাদিস',exact=True,wait=4); shot('bn-hadith')
    tap('পিতা-মাতা',exact=True,wait=3); shot('bn-parents'); back(); tap('সব বিষয়',wait=3); shot('bn-topics'); back()
    field(); type_('sobor'); sh('input','keyevent','4'); time.sleep(1); shot('bn-sobor')
    tap('যাত্রা',exact=True,wait=3); shot('bn-journey')
    clock('122920102026.00'); start(12); shot('bn-night')
    sh('settings','put','system','font_scale','1.6'); clock('122914202026.00'); start(12); shot('bn-big'); scr(1100); shot('bn-big-scroll'); tap('কুরআন',exact=True,wait=3); tap('হাদিস',exact=True,wait=4); shot('bn-big-hadith')
    lang('en'); start(10); shot('en-big'); scr(1100); shot('en-big-scroll')
    # The tour over the new home page.
    sh('settings','put','system','font_scale','1.0'); prefs(**{**SUN,'tour_seen':False}); start(12)
    for i in range(13):
        shot(f"tour{i}")
        if not tap("Next",exact=True,wait=2.5): break
        
setup(); {'a':a,'b':b,'c':c}[sys.argv[1]]()
