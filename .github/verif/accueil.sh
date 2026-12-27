#!/usr/bin/env bash
# Accueil télé : avant / après, touche par touche, avec l'élément sélectionné.
set -u
mkdir -p shots; n=0
shot() { n=$((n+1)); adb exec-out screencap -p > "$(printf 'shots/%02d-%s.png' $n "$1")"; }
open() { # id interface
  X=""; [ -n "${TMDB:-}" ] && X="--es tvo_test_tmdb ${TMDB}"
  adb shell am force-stop app.tvo.tv
  adb shell am start -n app.tvo.tv/.MainActivity --es tvo_test_type home --es tvo_test_id "$1" --es tvo_test_ui "$2" $X >/dev/null
  sleep 22
}
dump() {
  for t in 1 2 3; do adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1 && adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1 && break; sleep 1; done
  python3 - "$1" <<'PY' | tee -a shots/focus.txt
import sys, xml.etree.ElementTree as ET
try: r=ET.parse('/tmp/u.xml').getroot()
except Exception: print(sys.argv[1],'| releve impossible'); sys.exit()
lab=lambda n:' / '.join(x for x in ((c.get('text') or c.get('content-desc') or '').strip() for c in n.iter('node')) if x)[:50]
f=[n for n in r.iter('node') if n.get('focused')=='true']
print(sys.argv[1],'| focus:',' ; '.join(lab(n)+n.get('bounds') for n in f) or 'AUCUN')
for n in r.iter('node'):
    t=(n.get('text') or n.get('content-desc') or '')
    if t in('Réglages','Recherche','QUOI REGARDER ?','Regarder',"Plus d'infos",'Les plus populaires','Nouveautés') or t.startswith(('Les Nouvelles','Animation,')): print('    ',t,n.get('bounds'))
PY
}
k() { adb shell input keyevent "$1"; sleep 1.5; dump "$2"; }
adb install -r -g /tmp/apres.apk
adb logcat -c
foc() { grep '| focus:' shots/focus.txt | tail -1; }
soiree() { # profil interface nombre d'envies
  open "$1" "$2"; dump "$1-$2 accueil"; shot "$1-$2-accueil"
  k 19 "haut"; k 19 "haut"; k 19 "haut"; for i in 1 2 3 4 5 6 7 8; do adb shell input keyevent 21; sleep 0.5; done; dump "bout gauche"
  for i in 1 2 3 4 5 6 7; do foc | grep -qi 'QUOI REGARDER' && break; k 22 "droite $i"; done
  k 23 "ok onglet"; sleep 3; dump "ecran envies"; shot "$1-envies"
  for i in $(seq 1 "$3"); do foc; adb shell input keyevent 23; sleep 5; dump "apres envie $i"; adb shell input keyevent 22; sleep 1; dump "envie suivante"; done
}
soiree kids grid 3
soiree adulte grid 1
echo "=== VERIF"; adb logcat -d -s VERIF:I | cut -c1-600
echo "=== PLANTAGES"; adb logcat -d -s AndroidRuntime:E | head -40
