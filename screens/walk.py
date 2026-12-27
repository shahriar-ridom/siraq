from dev import *
setup(); prefs(**BASE)
clock('122914202026.00'); start(12); shot('day-top')
for i in range(3): scr(1300); shot(f'day-scroll{i}')
for t in ('Quran','Dhikr','Journey'): tap(t,exact=True); shot(t)
prefs(**{**BASE,'theme_mode':'DARK'}); clock('122920102026.00'); start(); shot('night-top'); scr(1300); shot('night-scroll')
clock('122923402026.00'); start(); shot('late-top')
