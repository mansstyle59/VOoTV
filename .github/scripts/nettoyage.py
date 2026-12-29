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
import urllib.request
AD=json.load(urllib.request.urlopen('http://localhost:8124/addon/manifest.json')); AD['resources']=[dict(name=n) for n in AD['resources']]
ADS=[dict(url='http://10.0.2.2:8124/addon',manifest=AD),dict(url='http://10.0.2.2:8124/autre',manifest=dict(id='st',name='Deuxieme add-on',resources=[dict(name='stream')],types=['movie']))]
prog=[P('tt1951265','tt1951265','movie','Film commence',D//2,D,1),P('tt0903747:1:1','tt0903747','series','Serie entre deux',D*95//100,D,2,1,1),
 P('tt7366338:1:5','tt7366338','series','Serie terminee',D*95//100,D,3,1,5),P('tt0944947:1:2','tt0944947','series','Serie en cours',D//4,D,4,1,2),P('tt0111161','tt0111161','movie','Film fini',D*92//100,D,5)]
def seed(kids):
    adb('am force-stop app.tvo.tv')
    v={'profiles':json.dumps([dict(id='p',name='Test',color=0xFF3B82F6,admin=not kids,kids=kids),dict(id='q',name='Papa',color=0xFF3B82F6)]),'tmdb_key':'x','addons':json.dumps(ADS),'progress_p':json.dumps(prog),'library_p':json.dumps([dict(id='tt0111161',type='movie',name='Film fini',addedAt=1)])}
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
    key(UP,UP,UP,UP)
    for _ in range(9):
        f=foc(); print('   onglet:',f,flush=True)
        if f.lower()==name.lower(): key(OK); time.sleep(7); return True
        key(RIGHT)
    return False


def every():
    return [x for n in dump().iter('node') for x in (n.get('text'),n.get('content-desc')) if x]
def page(name,n):
    seen=[]
    for i in range(n):
        for x in every():
            if x not in seen: seen.append(x)
        if i%4==0: shot(f'{name}-{i//4}')
        key(DOWN)
    print('   ',name,seen,flush=True); return ' | '.join(seen)
def clean(n,t):
    check(n+' sans Noel',not re.search('Pôle|Noël|La Fête',t)); check(n+' sans adulte ni non traduit',not re.search('Nukitashi|Bentornati|ドラマ',t))
sh('adb install -r -g app/build/outputs/apk/debug/app-debug.apk'); part=os.environ['PART']
if part=='pages':
    seed(False); start('grid',30); shot('accueil'); t=' | '.join(every()); print(t); clean('accueil',t)
    check('onglet Films',tab('Films')); t=page('films',26); clean('Films',t); check('rangees Films','Films français' in t and 'French Stream' in t and 'Dernières sorties' not in t and 'Gros succès' not in t); check('Spider-Man bien nommé','Spider-Man' in t and 'Werwulf : la bête maudite' in t)
    check('onglet Séries',tab('Séries')); t=page('series',26); clean('Séries',t); check('rangees Séries','Séries policières' in t and 'coréennes' not in t); check('Harry Potter reste en serie, nom d origine','Harry Potter' in t and 'la série' not in t)
    check('onglet Kids',tab('Kids')); t=page('kids-adulte',8); clean('Kids adulte',t); check('rien des adultes','Continuer' not in t and 'Film commence' not in t and 'Serie en cours' not in t)
    start('classic',30); shot('classique'); page('classique',8)
elif part=='reglages':
    seed(False); ok=False
    for name in ('Réglages',):
        ok=tab(name)
    shot('reglages-0')
    if not ok:
        for _ in range(4): key(RIGHT); print(foc())
    key(DOWN); key(LEFT); f=foc(); print('rubrique:',f)
    if 'rofil' in f and 'Changer' in f: key(LEFT); print('rubrique:',foc())
    f=''
    for _ in range(9):
        f=foc()
        if f.startswith('Lecture'): print(f); key(RIGHT); time.sleep(1); shot('lecture'); key(LEFT)
        print('  ',f)
        if 'add-on' in f.lower(): break
        key(DOWN)
    check('rubrique Add-ons','add-on' in f.lower(),f)
    time.sleep(1); shot('addons-0'); key(RIGHT); key(DOWN); print(foc()); check('sur l add-on','French Stream' in foc(),foc()); shot('addons-1')
    key(OK); time.sleep(1); t=every(); shot('addons-2'); check('add-on ouvert','État général' in t,t)
    key(DOWN); print(foc()); key(OK); time.sleep(1); shot('addons-3'); check('interrupteur','\"off\":true' in adb('run-as app.tvo.tv cat shared_prefs/tvo.xml').replace('&quot;','\"')); key(LEFT); f=foc(); shot('addons-4'); check('gauche revient a la rubrique','Add-ons' in f,f)
elif part=='sans':
    for kids in (False,True):
        for ui in ('grid','classic'):
            seed(kids); n=('kids' if kids else 'adulte')+'-'+ui; start(ui,30); shot('sans-'+n); t=' | '.join(every()); print(t); check(n+' sans Quoi regarder','Quoi regarder' not in t and len(t)>60)
            for _ in range(4): key(DOWN)
            for _ in range(3): key(RIGHT)
            print('focus',foc()); shot('sans-'+n+'-bas'); check(n+' focus vivant',bool(foc()))
            if ui=='classic':
                for _ in range(5): key(LEFT)
                shot('sans-'+n+'-menu'); t=' | '.join(every()); check(n+' menu',not re.search('Quoi regarder',t)); print(t)
elif part in ('recherche','recherche-kids','recherche-classic'):
    kids='kids' in part; ui='classic' if 'classic' in part else 'grid'; n={'recherche':'r','recherche-kids':'rk','recherche-classic':'rc'}[part]
    def ouvre():
        start(ui,30)
        if ui=='grid':
            key(UP,UP,UP,UP)
            for _ in range(10):
                if 'Recherche' in foc(): break
                key(RIGHT)
        else:
            key(LEFT,LEFT,LEFT); 
            for _ in range(8):
                if 'Recherche' in foc(): break
                key(UP)
        print('menu',foc()); key(OK); time.sleep(5)
    def clavier(): return foc() in list('ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789')+['Espace','Corriger','Tout effacer','Dicter']
    def tape(mot):
        c='abcdefghijklmnopqrstuvwxyz0123456789'
        for x in mot:
            f=foc().lower(); i=c.index(f) if f in c and len(f)==1 else 0; j=c.index(x); d=j//6-i//6; e=j%6-i%6
            key(*([DOWN]*d if d>0 else [UP]*-d),*([RIGHT]*e if e>0 else [LEFT]*-e))
            if foc().lower()!=x: print('   touche ratée',x,foc())
            key(OK)
    seed(kids); ouvre(); shot(n+'-0-vide'); t=' | '.join(every()); print(t); check('arrivee sur la touche A',foc()=='A',foc()); check('pas de recentes','Recherches récentes' not in t)
    mot='toy' if kids else 'harry'
    tape(mot); time.sleep(4); shot(n+'-1-resultats'); t=' | '.join(every()); print(t); check('texte tape',mot in t); check('focus reste au clavier',clavier(),foc())
    check('resultats','résultat' in t and 'Aucun' not in t); check('clavier toujours visible','Espace' in t and 'Tout effacer' in t); check('clavier de la tele ferme','mInputShown=true' not in adb('dumpsys input_method'))
    for _ in range(6):
        if not clavier(): break
        key(RIGHT)
    f=foc(); check('droite va aux resultats',not clavier() and bool(f),f); shot(n+'-2-carte')
    for i in range(5): key(DOWN); g=foc(); print('   bas',g); check('focus vivant '+str(i),bool(g))
    shot(n+'-3-bas'); key(BACK); time.sleep(1); check('retour revient au clavier',clavier(),foc())
    for _ in range(6):
        if not clavier(): break
        key(RIGHT)
    for _ in range(4): key(LEFT)
    if ui=='grid': check('gauche revient au clavier',clavier(),foc())
    else: print('gauche',foc()); key(RIGHT)
    if not clavier(): key(BACK)
    for _ in range(6):
        if not clavier(): break
        key(RIGHT)
    choisi=foc(); key(OK); time.sleep(8); shot(n+'-4-fiche'); print('fiche',every()[:12]); key(BACK); time.sleep(4); shot(n+'-5-retour'); t=' | '.join(every()); check('retour de la fiche : recherche gardee',mot in t and 'Espace' in t); print('focus',foc()); check('focus sur la carte quittee',foc()==choisi,choisi+' / '+foc())
    # Deux autres recherches gardées, puis la page vide
    adb("run-as app.tvo.tv cat shared_prefs/tvo_ui.xml > /dev/null"); print(adb('run-as app.tvo.tv cat shared_prefs/tvo_ui.xml'))
    adb('am force-stop app.tvo.tv'); x=adb('run-as app.tvo.tv cat shared_prefs/tvo_ui.xml'); x=re.sub(r'(<string name="recent_search_p">)[^<]*',r'\g<1>'+mot+'&#10;parrain&#10;spider&#10;un titre vraiment très long pour voir la coupure&#10;shining',x); open('/tmp/ui.xml','w').write(x)
    sh('adb push /tmp/ui.xml /data/local/tmp/ui.xml'); adb('chmod 644 /data/local/tmp/ui.xml'); adb('run-as app.tvo.tv cp /data/local/tmp/ui.xml shared_prefs/tvo_ui.xml')
    ouvre(); shot(n+'-6-recentes'); t=' | '.join(every()); print(t); check('5 recentes','Recherches récentes' in t and 'parrain' in t and 'shining' in t)
    for _ in range(6): key(RIGHT); print('   droite',foc())
    check('droite va a la premiere recente',foc()==mot,foc()); key(RIGHT)
    f=foc(); check('croix atteinte','Effacer «' in f,f); shot(n+'-7-croix'); key(OK); time.sleep(1); g=foc(); shot(n+'-8-effacee'); t=' | '.join(every()); check('une effacee',f not in t and 'Effacer «' in g,g)
    key(LEFT); f=foc(); print('relance',f); check('sur une recente',not clavier() and 'effacer' not in f.lower(),f); key(OK); time.sleep(6); shot(n+'-9-relancee'); print('focus',foc()); t=' | '.join(every()); check('relancee','Recherches récentes' not in t); check('focus vivant apres relance',bool(foc()))
    if not clavier(): key(BACK)
    adb('input text toto'); time.sleep(3); shot(n+'-10-clavier-physique'); print(every()[:8])
elif part=='soiree':
    seed(False); start('grid',30); key(UP,UP,UP); f=''
    def go(want):
        for row in range(8):
            for _ in range(7):
                if want in foc(): return True
                key(RIGHT)
            for _ in range(7): key(LEFT)
            if want in foc(): return True
            key(DOWN)
        return False
    ok=go('Quoi regarder'); check('tuile Quoi regarder',ok,foc()); key(OK); time.sleep(6); shot('soiree-0'); t=every(); print(t)
    check('ambiances',all(x in ' '.join(t) for x in ('Rire','Peur','Suspense','Romance'))); print('focus',foc())
    ok=go('Peur'); check('tuile Peur',ok,foc()); key(OK); time.sleep(9); shot('soiree-peur'); print(every()); key(DOWN); shot('soiree-peur-2')
    key(BACK); time.sleep(3); shot('soiree-1'); print('focus retour',foc())
    adb('am force-stop app.tvo.tv'); adb('am start -n app.tvo.tv/.MainActivity --es tvo_test_type person --es tvo_test_id 1 --es tvo_test_ui grid'); time.sleep(16); shot('acteur-0'); print(every())
    for i in range(1,5): key(DOWN); time.sleep(.8); shot(f'acteur-{i}'); print('focus',foc())
    adb('am force-stop app.tvo.tv'); adb('am start -n app.tvo.tv/.MainActivity --es tvo_test_type movie --es tvo_test_id tmdb:movie:9001 --es tvo_test_ui grid'); time.sleep(16); shot('fiche-0')
    for i in range(1,7): key(DOWN); time.sleep(.8); shot(f'fiche-{i}')
    print(every())
else:
    seed(True); start('grid',30); shot('kids'); t=' | '.join(every()); print(t); clean('Kids accueil',t)
    check('Kids onglet',tab('Kids')); t=page('kids-page',22); clean('Kids',t); check('reprise enfant','Film commence' in t and 'Serie en cours' not in t); check('rangees Kids','Dessins animés' in t and 'Films musicaux' not in t and 'pour enfants sur Netflix' not in t)
crash=adb('logcat -d -b crash'); check('aucun plantage','app.tvo.tv' not in crash,crash[-2500:])
print('RESULTAT', bad or 'TOUT OK',flush=True); raise SystemExit(1 if bad else 0)

