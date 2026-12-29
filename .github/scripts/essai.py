import subprocess,time,json,os,re,xml.etree.ElementTree as ET
from xml.sax.saxutils import escape
os.makedirs('shots',exist_ok=True); bad=[]
def sh(c,**k): return subprocess.run(c,shell=True,capture_output=True,text=True,**k).stdout
def adb(c): return sh('adb shell '+c)
D=40*60000; now=int(time.time()*1000)
def P(v,m,t,n,pos,dur,ago,s=None,e=None):
    x=dict(videoId=v,metaId=m,type=t,name=n,position=pos,duration=dur,updatedAt=now-ago*3600000)
    if s: x.update(season=s,episode=e)
    return x
prog=[P('tt1951265','tt1951265','movie','Film commence',D//2,D,1),P('tt0903747:1:1','tt0903747','series','Serie entre deux',D*95//100,D,2,1,1),
 P('tt7366338:1:5','tt7366338','series','Serie terminee',D*95//100,D,3,1,5),P('tt0944947:1:2','tt0944947','series','Serie en cours',D//4,D,4,1,2),P('tt0111161','tt0111161','movie','Film fini',D*92//100,D,5)]
def seed(kids):
    adb('am force-stop app.tvo.tv')
    v={'profiles':json.dumps([dict(id='p',name='Test',color=0xFF3B82F6,admin=not kids,kids=kids)]),'progress_p':json.dumps(prog),'library_p':json.dumps([dict(id='tt0111161',type='movie',name='Film fini',addedAt=1)])}
    open('/tmp/tvo.xml','w').write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>"+''.join(f'<string name="{k}">{escape(x)}</string>' for k,x in v.items())+'</map>')
    sh('adb push /tmp/tvo.xml /data/local/tmp/tvo.xml'); adb('chmod 644 /data/local/tmp/tvo.xml')
    # Verdicts Kids : « Serie en cours » refusée (plus de 8 ans), le reste autorisé
    v={'movie/tt1951265':1,'series/tt0903747':1,'series/tt0944947':0,'movie/tt0111161':1}
    open('/tmp/kids.xml','w').write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>"+''.join(f'<long name="{k}" value="{now*2+o}" />' for k,o in v.items())+'</map>')
    sh('adb push /tmp/kids.xml /data/local/tmp/kids.xml'); adb('chmod 644 /data/local/tmp/kids.xml')
    adb("run-as app.tvo.tv mkdir -p shared_prefs"); adb("run-as app.tvo.tv cp /data/local/tmp/kids.xml shared_prefs/tvo_kids_1.xml"); adb("run-as app.tvo.tv cp /data/local/tmp/tvo.xml shared_prefs/tvo.xml")
def dump():
    for _ in range(4):
        adb('uiautomator dump /sdcard/u.xml'); sh('adb pull /sdcard/u.xml /tmp/u.xml')
        try: return ET.parse('/tmp/u.xml').getroot()
        except Exception: time.sleep(1)
def texts(): return [n.get('text') for n in dump().iter('node') if n.get('text')]
def foc():
    for n in dump().iter('node'):
        if n.get('focused')=='true': return ' '.join(x.get('text') or x.get('content-desc') or '' for x in n.iter('node')).strip()
    return ''
def key(*k):
    for x in k: adb(f'input keyevent {x}'); time.sleep(.9)
UP,DOWN,LEFT,RIGHT,OK,BACK=19,20,21,22,23,4
def shot(n): sh(f'adb exec-out screencap -p > shots/{n}.png')
def check(n,c,x=''):
    print(('OK    ' if c else 'ECHEC ')+n,x,flush=True)
    if not c: bad.append(n)
def start(ui,wait=22):
    adb('am force-stop app.tvo.tv'); adb(f'am start -n app.tvo.tv/.MainActivity --es tvo_test_type home --es tvo_test_id x --es tvo_test_ui {ui}'); time.sleep(wait)
def tab(name):
    start('grid')
    key(UP,UP,UP,UP); key(*[LEFT]*6)
    for _ in range(9):
        f=foc(); print('   onglet:',f,flush=True)
        if f.lower()==name.lower(): key(OK); time.sleep(7); return True
        key(RIGHT)
    return False
sh('adb install -r -g app/build/outputs/apk/debug/app-debug.apk')
if os.environ['PART']=='std':
    seed(False); start('grid'); shot('1-accueil')
    for _ in range(12):
        pr=json.loads(re.search(r'name="progress_p">(.*?)</string>',adb('run-as app.tvo.tv cat shared_prefs/tvo.xml'),re.S).group(1).replace('&quot;','"').replace('&amp;','&'))
        if any(x['videoId']=='tt0903747:1:2' for x in pr): break
        time.sleep(6)
    check('épisode suivant noté', any(x['videoId']=='tt0903747:1:2' and x['duration']==0 for x in pr), [x['videoId'] for x in pr])
    check('série terminée non relancée', not any(x['metaId']=='tt7366338' and x['videoId']!='tt7366338:1:5' for x in pr))
    check('onglet Films',tab('Films')); t=texts(); shot('2-films'); check('Films à terminer','Films à terminer' in t and 'Film commence' in t,t)
    check('onglet Séries',tab('Séries')); t=texts(); shot('3-series'); check('Séries à terminer','Séries à terminer' in t and 'Serie entre deux' in t and any('Épisode suivant' in x for x in t) and 'Serie en cours' in t and 'Serie terminee' not in t,t)
    check('onglet Ma liste',tab('Ma liste')); t=texts(); shot('4-liste'); check('Ma liste',all(x in t for x in('Film commence','Serie entre deux','Serie en cours','Film fini')) and 'Serie terminee' not in t,t)
    start('classic'); shot('5-classique'); 
else:
    seed(True); start('grid'); shot('6-kids'); check('Kids Ma liste onglet',tab('Ma liste')); t=texts(); shot('7-kids-liste'); check('Kids Ma liste',all(x in t for x in('Film commence','Serie entre deux')) and 'Serie en cours' not in t,t)
    check('Kids onglet',tab('Kids')); t=texts(); shot('8-kids-page'); check('Kids continuer','Continuer à regarder' in t and 'Film commence' in t and 'Serie en cours' not in t,t)
crash=adb('logcat -d -b crash'); check('aucun plantage','app.tvo.tv' not in crash,crash[-1500:])
print('RESULTAT', bad or 'TOUT OK',flush=True); raise SystemExit(1 if bad else 0)
