"""The released 1.0.0 finds, downloads and installs the new version by itself."""
import subprocess as sp,re,time,sys,datetime
import dev; from dev import *
dev.P=P='app.wakt'
def ver(): return re.findall(r'versionCode=\d+|versionName=\S+',sh('dumpsys','package',P))[:2]
setup(net=True); print(sp.run(['adb','install','-g',sys.argv[1]],capture_output=True,text=True).stdout)
uid=sh('stat','-c','%u',f'/data/data/{P}').strip()
print(sh('iptables','-I','OUTPUT','1','-m','owner','--uid-owner',uid,'!','-o','lo','!','-d','10.0.2.2','-j','REJECT'), sh('ip6tables','-I','OUTPUT','1','-m','owner','--uid-owner',uid,'!','-o','lo','-j','REJECT')); print(sh('iptables','-L','OUTPUT','-n').splitlines()[:4])
if 'REJECT' not in sh('iptables','-S','OUTPUT') or 'REJECT' not in sh('ip6tables','-S','OUTPUT'): sys.exit('no firewall; stopping')
sh('settings','put','global','http_proxy','10.0.2.2:8899'); sh('appops','set',P,'REQUEST_INSTALL_PACKAGES','allow'); time.sleep(3)
sh('date',datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=6))).strftime('%m%d%H%M%Y.%S'))
start(8); prefs(**{**BASE,'theme_mode':'DARK'}); print('START',ver()); start(20); shot('found'); print([t for t,d,b in ui() if t][:20])
tap('Update',exact=True,wait=6); shot('downloading')
for i in range(20):
    print(i,ver(),flush=True)
    if any('10100' in x for x in ver()): break
    b=find('Update','Install',exact=True)
    if b: shot('confirm'); tap('Update','Install',exact=True,wait=8)
    time.sleep(6)
shot('after'); print('END',ver()); start(12); shot('new')
