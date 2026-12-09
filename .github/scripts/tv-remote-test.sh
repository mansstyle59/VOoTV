#!/usr/bin/env bash
# Parcours « client » sur une télé Android virtuelle : vidéo de l'écran + capture après chaque touche.
set -u
mkdir -p shots
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
n=0
shot() { n=$((n+1)); f=$(printf "shots/%s-%02d-%s.png" "$1" "$n" "$2"); adb exec-out screencap -p > "$f"; echo "capture $f"; }
SCENE="début"; NAMES=(); NAMES[19]=HAUT; NAMES[20]=BAS; NAMES[21]=GAUCHE; NAMES[22]=DROITE; NAMES[23]=OK; NAMES[4]=RETOUR
mkdir -p shots; : > shots/focus.log; : > shots/problemes.txt
# Relève l'élément qui a la sélection (uiautomator) : un seul attendu après chaque touche
focus() {
  for t in 1 2 3; do
    adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1 && adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1 && break
    sleep 0.7
  done
  python3 - "$SCENE" "$1" <<'PY'
import sys, re, xml.etree.ElementTree as ET
scene, k = sys.argv[1], sys.argv[2]
try: root = ET.parse('/tmp/u.xml').getroot()
except Exception: print(f"{scene} | {k} | (relevé impossible)"); sys.exit(0)
f = [n for n in root.iter('node') if n.get('focused') == 'true']
def label(n):
    t = (n.get('text') or n.get('content-desc') or '').strip()
    if not t:
        t = ' / '.join(x for x in ((c.get('text') or c.get('content-desc') or '').strip() for c in n.iter('node')) if x)[:40]
    return f"{n.get('class','').split('.')[-1]}[{t}]{n.get('bounds')}"
if f: print(f"{scene} | {k} | " + " ; ".join(label(n) for n in f[:2]))
else: print(f"{scene} | {k} | AUCUN FOCUS")
PY
}
key() {
  adb shell input keyevent "$1"; sleep "${2:-1.6}"
  focus "${NAMES[$1]:-$1}" | tee -a shots/focus.log
}
rec_start() { adb shell "screenrecord --bit-rate 6000000 --time-limit 175 /sdcard/$1.mp4" & REC=$!; sleep 1; }
rec_stop() { adb shell pkill -INT screenrecord || true; wait $REC 2>/dev/null || true; sleep 2; adb pull "/sdcard/$1.mp4" "shots/$1.mp4" || true; }
open() {
  SCENE="$1 $2"
  adb shell am force-stop app.tvo.tv
  # la clé TMDB n'est passée que si elle existe (un paramètre vide fait échouer le lancement)
  # compte de test (add-ons partagés) : identifiant fourni par un secret, jamais écrit dans le dépôt
  # un paramètre vide décale les suivants : chaque extra n'est passé que s'il a une valeur
  X=""; [ -n "${TMDB:-}" ] && X="$X --es tvo_test_tmdb ${TMDB}"; [ -n "${TVOSYNC:-}" ] && X="$X --es tvo_test_sync ${TVOSYNC}"; [ -n "${UI:-}" ] && X="$X --es tvo_test_ui ${UI}"
  adb shell am start -n app.tvo.tv/.MainActivity --es tvo_test_type "$1" --es tvo_test_id "$2" $X
  sleep 18
}
UP=19; DOWN=20; LEFT=21; RIGHT=22; OK=23; BACK=4

# Reproduction du blocage « tout en bas de l'accueil » (REPRO=deep) : on descend rangée par rangée jusqu'en bas,
# puis on essaie droite / gauche / bas / haut, avec le relevé de focus après chaque touche.
if [ "${REPRO:-}" = deep ]; then
  open home x; n=0; rec_start repro-bas
  shot bas "ouverture"
  for i in 1 2 3 4 5 6 7 8 9 10; do key $DOWN 2.2; shot bas "bas-$i"; done
  key $RIGHT 1.5; shot bas "droite-1"
  key $RIGHT 1.5; shot bas "droite-2"
  key $LEFT 1.5; shot bas "gauche-1"
  key $LEFT 1.5; shot bas "gauche-2"
  key $LEFT 1.5; shot bas "gauche-3"
  key $DOWN 1.5; shot bas "bas-apres"
  key $UP 1.5; shot bas "haut-apres"
  rec_stop repro-bas
  exit 0
fi

# Interface « Grille » (REPRO=grid) : accueil, tuiles, liste plein écran, onglets, réglages ; une sélection doit rester après chaque touche.
if [ "${REPRO:-}" = grid ]; then
  UI=grid; open home x; n=0; SCENE="grille accueil"
  shot grille "accueil"
  key $RIGHT; key $RIGHT; shot grille "tuile-1"
  key $RIGHT; key $RIGHT; shot grille "tuile-3"
  key $DOWN; key $DOWN; shot grille "tuile-bas"
  key $LEFT; key $LEFT; key $LEFT; shot grille "retour-gauche"
  key $UP; key $UP; key $UP; shot grille "barre-haut"
  key $RIGHT; key $OK 4; shot grille "films"
  key $DOWN; key $DOWN; key $UP; key $UP; key $UP; shot grille "films-haut"
  key $LEFT; key $OK 3; shot grille "accueil-retour"
  key $RIGHT; key $RIGHT; key $OK 3; shot grille "liste-populaires"
  key $DOWN; key $RIGHT; key $BACK 2; shot grille "liste-fermee"
  key $UP; key $UP; key $RIGHT; key $RIGHT; key $RIGHT; key $RIGHT; key $RIGHT; key $OK 4; shot grille "reglages"
  key $DOWN; key $DOWN; key $RIGHT; shot grille "reglages-2"
  lost=$(grep -c "AUCUN FOCUS" shots/focus.log || true)
  echo "touches sans sélection : $lost" | tee shots/problemes.txt
  exit 0
fi

# Fluidité (REPRO=perf) : touches rapides (comme une touche maintenue) sur l'accueil et une rubrique ; on relève les images lentes (gfxinfo) et la mémoire.
if [ "${REPRO:-}" = perf ]; then
  for sec in 0 2; do
    open home x; n=0
    for k in $(seq 1 $sec); do adb shell input keyevent 21; sleep 1; adb shell input keyevent 20; sleep 1; done
    [ "$sec" -gt 0 ] && { adb shell input keyevent 23; sleep 4; adb shell input keyevent 22; sleep 1; }
    adb shell dumpsys gfxinfo app.tvo.tv reset >/dev/null
    for r in 1 2 3; do
      for i in $(seq 1 14); do adb shell input keyevent 20; sleep 0.18; done
      for i in 1 2 3 4 5 6; do adb shell input keyevent 22; sleep 0.18; done
      for i in 1 2 3 4 5 6; do adb shell input keyevent 21; sleep 0.18; done
      for i in $(seq 1 14); do adb shell input keyevent 19; sleep 0.18; done
    done
    sleep 1
    { echo "=== rubrique $sec ==="; adb shell dumpsys gfxinfo app.tvo.tv | grep -E "Total frames|Janky|50th|90th|95th|99th|Number (Missed|High input|Slow)"; adb shell dumpsys meminfo app.tvo.tv | grep -E "TOTAL PSS|Java Heap|Native Heap|Graphics"; } | tee -a shots/fluidite.txt
  done
  exit 0
fi

# Parcours de navigation sans blocage (REPRO=nav) : accueil, menu, rubriques ; chaque touche doit laisser un élément sélectionné.
if [ "${REPRO:-}" = nav ]; then
  rec_start nav-sans-blocage
  for sec in 0 1 2 3; do
    open home x; n=0; SCENE="nav rubrique-$sec"
    for k in $(seq 1 $sec); do key $LEFT 1.2; key $DOWN 1.0; done
    [ "$sec" -gt 0 ] && { key $OK 4; key $RIGHT 1.2; }
    for i in $(seq 1 14); do key $DOWN 1.4; done
    shot nav "bas-$sec"
    for i in 1 2 3; do key $RIGHT 1.2; done
    for i in 1 2 3; do key $LEFT 1.2; done
    for i in $(seq 1 14); do key $UP 1.4; done
    shot nav "haut-$sec"
    key $DOWN 1.2; key $DOWN 1.2; key $RIGHT 1.2; key $LEFT 1.2; key $LEFT 1.2; key $DOWN 1.2; key $RIGHT 1.2
  done
  rec_stop nav-sans-blocage
  lost=$(grep -c "AUCUN FOCUS" shots/focus.log || true)
  echo "touches sans sélection : $lost" | tee shots/problemes.txt
  [ "$lost" -eq 0 ] || exit 1
  exit 0
fi

# Mode rapide (QUICK=1) : on saute le parcours des écrans et on ne teste que sources + lecteur
open profiles x; n=0; shot profils-rapide "ouverture"
if [ "${QUICK:-}" != 1 ]; then
# 0) Écran « Qui regarde ? » : profils visibles, on monte et on se déplace entre eux
open profiles x; n=0
shot profils "ouverture"
key $UP; shot profils "haut"
key $RIGHT; shot profils "droite"
key $DOWN; shot profils "bas-gerer"
key $UP; shot profils "remonte"

# 1) Accueil : on parcourt les rangées comme un client, puis on ouvre un titre
open home x; n=0; rec_start 1-accueil
shot accueil "ouverture"
key $DOWN; shot accueil "bas-1"
key $RIGHT; key $RIGHT; shot accueil "droite-2"
key $DOWN; shot accueil "bas-2"
key $DOWN; shot accueil "bas-3"
key $UP; shot accueil "haut-1"
key $UP; key $UP; key $UP; shot accueil "haut-affiche"
key $LEFT; shot accueil "menu-ouvert"
key $DOWN; shot accueil "menu-bas"
key $BACK; shot accueil "menu-ferme"
key $DOWN; shot accueil "retour-rangee"
key $OK 6; shot accueil "fiche-ouverte"
key $DOWN; shot accueil "fiche-bas"
key $BACK 3; shot accueil "retour"
key $BACK 1; shot accueil "quitter-message"
rec_stop 1-accueil

# 1a) Menu de gauche : chaque rubrique est ouverte, on passe au contenu (droite) puis on revient (gauche) et on referme (retour)
for i in 1 2 3 4 5 6; do
  open home x; n=0; SCENE="menu rubrique-$i"
  key $LEFT 1.2
  for j in $(seq 1 $i); do key $DOWN 1.2; done
  sleep 1.2; shot menu "rubrique-$i"
  key $RIGHT 1.5; shot menu "contenu-$i"
  key $DOWN 1.2; key $UP 1.2
  key $LEFT 1.2; shot menu "retour-menu-$i"
  key $BACK 1.2
done

# 1b) Descente puis remontée rangée par rangée (aucune rangée ne doit être sautée)
open home x; n=0; rec_start 1b-rangees
for i in 1 2 3 4 5 6; do key $DOWN 1.2; shot rangees "bas-$i"; done
for i in 1 2 3 4 5 6; do key $UP 1.2; shot rangees "haut-$i"; done
rec_stop 1b-rangees

# 2) Fiche film puis fiche série : boutons, onglets, rangées, remontée
fiche() { # $1 = nom, $2 = type, $3 = id
  open "$2" "$3"; n=0; rec_start "$1"
  shot "$1" "ouverture"
  key $RIGHT; shot "$1" "droite-bouton"
  key $LEFT;  shot "$1" "gauche-bouton"
  if [ "$1" = "3-serie" ]; then key $RIGHT; key $RIGHT; shot "$1" "saisons"; key $DOWN; shot "$1" "saison-2"; key $DOWN; shot "$1" "saisons-bas"; key $LEFT; shot "$1" "saisons-gauche"; key $LEFT; key $LEFT; fi
  key $DOWN;  shot "$1" "bas-1"
  key $RIGHT; shot "$1" "onglet-2"
  key $RIGHT; shot "$1" "onglet-3"
  key $LEFT;  key $LEFT; shot "$1" "onglet-1"
  key $DOWN;  shot "$1" "bas-2"
  key $RIGHT; key $RIGHT; shot "$1" "droite-2"
  key $DOWN;  shot "$1" "bas-3"
  key $DOWN;  shot "$1" "bas-4"
  key $UP;    shot "$1" "haut-1"
  key $UP;    shot "$1" "haut-2"
  key $UP;    shot "$1" "haut-3"
  key $UP;    shot "$1" "haut-4"
  key $UP;    shot "$1" "haut-5"
  rec_stop "$1"
}
# Réglages : ouverts depuis le menu de gauche, rubriques parcourues, un réglage changé avec OK
open home x; n=0
key $LEFT; shot reglages "menu"
for i in 1 2 3 4 5 6; do key $DOWN 1.0; done; shot reglages "menu-reglages"
key $OK 3; shot reglages "ouverture"
key $DOWN; key $DOWN; shot reglages "lecture"
key $RIGHT; shot reglages "lecture-ligne"
key $OK; shot reglages "lecture-change"
key $LEFT; key $DOWN; shot reglages "apparence"
key $DOWN; key $DOWN; key $DOWN; shot reglages "application"
# Réglages > Modules complémentaires : descendre jusqu'aux modules, parcourir les boutons de chaque ligne, puis sortir par la gauche
open home x; n=0; SCENE="reglages addons"
key $LEFT; for i in 1 2 3 4 5 6; do key $DOWN 1.0; done; key $OK 3
for i in $(seq 1 12); do key $DOWN 0.9; done; shot addons "bas"
key $RIGHT 0.9; key $RIGHT 0.9; shot addons "droite"
key $LEFT 0.9; key $LEFT 0.9; key $LEFT 1.2; shot addons "sortie-gauche"
for i in $(seq 1 12); do key $UP 0.7; done; shot addons "haut"
key $BACK 1.5; shot addons "retour"

# Page acteur fictive (sans clé TMDB) : ouverture, déplacement dans « Connu pour », descente vers les filtres puis la filmographie
open person demo; n=0
shot acteur "ouverture"
key $RIGHT; shot acteur "connu-droite"
key $RIGHT; shot acteur "connu-droite-2"
key $DOWN; shot acteur "filtres"
key $RIGHT; shot acteur "filtres-droite"
key $DOWN; shot acteur "filmo-1"
key $DOWN; shot acteur "filmo-2"
key $UP; key $UP; shot acteur "retour-filtres"
key $UP; shot acteur "retour-connu"
# Sagas et collections : liste des sagas, puis page d'une saga (Harry Potter = 1241)
open genre "movie@sagas"; n=0
shot sagas "liste"
key $RIGHT; shot sagas "liste-droite"
key $DOWN; shot sagas "liste-bas"
open genre "movie@col:1241"; n=0
shot saga "page"
key $DOWN; shot saga "page-bas"
fi
# Sources et lecteur (seulement avec le compte de test, qui apporte de vraies sources)
if [ -n "${TVOSYNC:-}" ]; then
  open movie "${MOVIE:-tt1951265}"; n=0; SCENE="sources"; rec_start 4-sources
  sleep 8; shot sources "fiche"
  key $OK 14; shot sources "liste-sources"
  key $DOWN; shot sources "bas-1"
  key $DOWN; shot sources "bas-2"
  key $RIGHT; shot sources "droite"
  key $LEFT; shot sources "gauche"
  key $UP; key $UP; shot sources "haut"
  key $OK 20; shot lecteur "ouverture"; sleep 20; shot lecteur "apres-20s"; adb shell dumpsys window | grep -E "mCurrentFocus|mFocusedApp" > shots/fenetres.txt; adb shell dumpsys activity activities | grep -E "Hist #|ActivityRecord" >> shots/fenetres.txt
  key $OK 2; shot lecteur "pause-ou-barre"
  key $LEFT 1.5; shot lecteur "gauche"
  key $RIGHT 1.5; shot lecteur "droite"
  key $DOWN 1.5; shot lecteur "bas"
  key $UP 1.5; shot lecteur "haut"
  key $BACK 2; shot lecteur "retour-1"
  key $BACK 2; shot lecteur "retour-2"
  rec_stop 4-sources
fi
if [ "${QUICK:-}" != 1 ]; then
fiche 2-film movie "${MOVIE:-tt1951265}"
fiche 3-serie series "${SERIES:-tt0903747}"
fi
adb logcat -d -t 1500 '*:E' > shots/erreurs.txt || true
# Synthèse : sélection perdue, sélection bloquée (même élément après 3 touches), plantage
grep "AUCUN FOCUS" shots/focus.log > shots/problemes.txt || true
python3 - <<'PY' >> shots/problemes.txt
import re
prev=None; same=0
for l in open('shots/focus.log'):
    p=l.rstrip('\n').split(' | ')
    if len(p)<3 or p[1] not in ('HAUT','BAS','GAUCHE','DROITE'): prev=None; same=0; continue
    key=(p[0],p[2])
    same = same+1 if prev==key else 0
    prev=key
    if same==3: print(f"BLOQUÉ ({p[0]}) : 4 touches de suite sur {p[2]}")
PY
grep -E "FATAL EXCEPTION|ANR in app.tvo" shots/erreurs.txt >> shots/problemes.txt || true
echo "=== PROBLÈMES DE NAVIGATION ==="; cat shots/problemes.txt
{ echo "### Navigation télécommande"; echo "Relevés : $(wc -l < shots/focus.log) touches. Problèmes : $(wc -l < shots/problemes.txt)"; echo '```'; head -40 shots/problemes.txt; echo '```'; } >> "${GITHUB_STEP_SUMMARY:-/dev/null}"
if grep -qE "FATAL EXCEPTION|ANR in app.tvo" shots/problemes.txt; then echo "PLANTAGE détecté"; exit 1; fi
ls -la shots
# relance
