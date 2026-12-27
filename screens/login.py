import sys,json,urllib.request,subprocess as sp,time
import dev; from dev import *
dev.P='app.wakt'
P='app.wakt'
def ctl(m=None): return json.load(urllib.request.urlopen('http://127.0.0.1:54321/ctl'+(f'?m={m}' if m else '')))
def rev(): sp.run(['adb','reverse','tcp:54321','tcp:54321'],capture_output=True)
R=[]
def who():
    """What Settings says about the account, once the app has settled."""
    sh('am','start','-n','app.wakt/app.wakt.MainActivity'); time.sleep(3)
    L=(('Test Person','SIGNED IN'),('Your sign-in ended','ENDED'),('Not signed in','SIGNED OUT'))
    for i in range(12):
        r=next((v for l,v in L if find(l)),None); print('  look',i,r,flush=True)
        if r and i: return r
        if not r and not tap('Settings',exact=True,wait=4): time.sleep(1)
    return '?'
def note(step):
    w=who(); shot(step.replace(' ','-')); c=ctl(); R.append((step,w,c['anon'])); print('RESULT',NAME,'|',step,'|',w,'| new guest accounts:',c['anon'],flush=True)
def stop(): sh('am','force-stop',P); time.sleep(1)
def home(): sh('input','keyevent','3'); time.sleep(2)
def ahead(h): sh('date','@'+str(int(sh('date','+%s'))+int(h*3600))); time.sleep(1)
def jobs():
    import re
    for j in set(re.findall(r'JOB #u0a\d+/(\d+)',sh('dumpsys','jobscheduler',P))): sh('cmd','jobscheduler','run','-f',P,j)
def fresh(apk):
    sp.run(['adb','uninstall',P],capture_output=True); ctl('reset'); print(sp.run(['adb','install','-g',apk],capture_output=True,text=True).stdout.strip()); rev()
    sh('am','start','-n','app.wakt/app.wakt.MainActivity'); time.sleep(12); stop(); prefs(**{k:v for k,v in BASE.items() if k!='theme_mode'}); ctl('ok')
    sh('am','start','-n','app.wakt/app.wakt.MainActivity'); time.sleep(14); note('signed in')
def basics():
    stop(); note('closed and reopened')
    stop(); ctl('down'); ahead(2); who(); time.sleep(20); note('2 hours later with no internet')
    ctl('ok'); time.sleep(25); jobs(); time.sleep(10); note('internet back')
def blip():
    """The connection is bad for the first seconds after opening, then fine."""
    stop(); ctl('blip'); ahead(2); sh('am','start','-n','app.wakt/app.wakt.MainActivity'); time.sleep(30); ctl('ok'); time.sleep(20); note('opened on a shaky connection')
    stop(); note('and opened again after that')
def busy():
    stop(); ctl('busy'); ahead(2); who(); time.sleep(12); ctl('ok'); time.sleep(20); note('server too busy for a while')
NAME=sys.argv[1]
setup(net=True); clock('122910002026.00')
if NAME=='old':
    fresh('old.apk'); basics(); blip()
    fresh('old.apk'); busy()
else:
    fresh('old.apk'); print(sp.run(['adb','install','-r','-g','new.apk'],capture_output=True,text=True).stdout.strip()); rev(); note('updated over the old app')
    stop(); note('closed and reopened')
    ahead(50); stop(); note('2 days later')
    stop(); sp.run(['adb','reboot']); time.sleep(20); sp.run(['adb','wait-for-device']); 
    for _ in range(90):
        if sh('getprop','sys.boot_completed').strip()=='1': break
        time.sleep(2)
    time.sleep(10); sp.run(['adb','root'],capture_output=True); time.sleep(6); rev(); clock('010509002027.00'); time.sleep(20); note('phone restarted')
    stop(); ctl('revoked'); ahead(3); who(); time.sleep(15); note('server really ended the sign-in')
json.dump(R,open(f'{OUT}/results.json','w'))
