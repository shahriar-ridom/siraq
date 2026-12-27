import sys
from dev import *
SUN={k:v for k,v in BASE.items() if k!='theme_mode'}
BN=('আজকের সুন্নাত','Sunnah of the day')
def scale(x): sh('settings','put','system','font_scale',x)
def bn():
    for _ in range(4):
        lang('bn'); start(9)
        if find('আজ',exact=True): return True
    print('no bangla')
def card(tag,label):
    """The day card closed, open, and its sheet."""
    for _ in range(6):
        b=find(*label)
        if b and b[3]<2050: break
        scr(500)
    shot(tag+'-closed'); tap(*label,wait=2.5); shot(tag+'-open'); scr(500); shot(tag+'-open2')
    scr(300)
    if tap(*MORE,wait=3): shot(tag+'-sheet'); back()
def a():
    prefs(**SUN)
    clock('122720102026.00'); start(16); scr(150); shot('scroll1'); scr(150); shot('scroll2'); scr(300); shot('scroll3')
    sh('settings','put','system','font_scale','1.3'); clock('122723402026.00'); start(10); shot('late-top'); scr(1100); shot('late-card'); scale('1.0')
    for d in ('121020102026','121220102026','121420102026','121620102026','121720102026','121920102026','122220102026','122320102026','122520102026','122720102026','123020102026','010220102027','010520102027','010720102027'):
        clock(d+'.00'); start(11); shot('moon-'+d[:4])
def b():
    prefs(**SUN); sh('settings','put','system','font_scale','1.3'); clock('122718052026.00'); start(18); shot('en-night-top'); card('en-night',('Sunnah of the day',))
    clock('122714202026.00'); start(10); shot('en-day-top'); card('en-day',('Sunnah of the day',))
    scale('1.6'); clock('122720102026.00'); start(10); shot('en-big-top'); card('en-big',('Sunnah of the day',)); scr(900); shot('en-big-rest'); scr(900); shot('en-big-rest2')
    scale('1.0'); clock('122718052026.00'); start(10); shot('en-1x-top'); card('en-1x',('Sunnah of the day',))
def c():
    prefs(**SUN); scale('1.3'); clock('122718052026.00'); start(16); bn(); shot('bn-night-top'); card('bn-night',BN)
    clock('122714202026.00'); start(10); card('bn-day',BN)
    clock('010110002027.00'); start(10); shot('bn-friday-top'); scr(700); shot('bn-friday'); scr(700); shot('bn-friday2')
    scale('1.6'); clock('122720102026.00'); start(10); shot('bn-big-top'); card('bn-big',BN); scr(900); shot('bn-big-rest')
def d():
    prefs(**SUN); scale('1.2'); clock('122718052026.00'); start(18); shot('home'); scr(900); tap('Sunnah of the day',wait=3); scr(250); shot('card-en'); scr(150); shot('card-en2')
    tap(*MORE,wait=3); shot('sheet-en')
MORE=('A day to fast','More about today','Coming up','White days','সামনে','আজকের দিন সম্পর্কে')
setup(); {'a':a,'b':b,'c':c,'d':d}[sys.argv[1]]()
