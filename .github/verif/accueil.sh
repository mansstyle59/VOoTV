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
    if t in('Réglages','Recherche','QUOI REGARDER ?'): print('    ',t,n.get('bounds'))
PY
}
k() { adb shell input keyevent "$1"; sleep 1.5; dump "$2"; }
adb install -r -g /tmp/apres.apk
adb logcat -c
open x grid; shot grille; dump ouverture
k 22 droite; k 22 droite; k 19 "haut depuis la tuile de droite"; k 23 "ok sur la roue"; sleep 3
python3 - <<'PY'
import xml.etree.ElementTree as ET
print('ecran apres OK :',[n.get('text') for n in ET.parse('/tmp/u.xml').getroot().iter('node') if n.get('text')][:30])
PY
shot reglages; k 4 retour; k 4 retour; shot retour
open x grid; k 19 "haut depuis la 1re tuile"; for i in 1 2 3 4 5 6 7 8; do k 22 "droite $i"; done
open long grid; shot titre-long-grille; dump long-grille
open x classic; shot classique
open long classic; shot titre-long-classique
open kids grid; shot kids-grille; dump kids; k 19 "kids haut"
open kids classic; shot kids-classique
echo "=== VERIF"; adb logcat -d -s VERIF:I | cut -c1-600
echo "=== PLANTAGES"; adb logcat -d -s AndroidRuntime:E | head -40
