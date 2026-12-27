#!/usr/bin/env bash
set -u
mkdir -p shots
echo "cle TMDB: $([ -n "${TMDB:-}" ] && echo oui || echo non) ; compte de test: $([ -n "${TVOSYNC:-}" ] && echo oui || echo non)" | tee shots/veille.txt
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
X=""; [ -n "${TMDB:-}" ] && X="$X --es tvo_test_tmdb ${TMDB}"; [ -n "${TVOSYNC:-}" ] && X="$X --es tvo_test_sync ${TVOSYNC}"
adb logcat -c
adb shell am start -n app.tvo.tv/.MainActivity --es tvo_test_type home --es tvo_test_id x $X >/dev/null
n=0; shot() { n=$((n+1)); adb exec-out screencap -p > "$(printf 'shots/%02d-%s.png' $n "$1")"; }
log() { adb logcat -d -s VEILLE:I AndroidRuntime:E > shots/log.txt; }
sleep 30; shot accueil
for i in $(seq 1 60); do sleep 10; log; grep -q PASSE shots/log.txt && break; done
sleep 3; shot veille-debut
k() { adb shell input keyevent "$1"; sleep 1.5; }
k 23; shot menu; k 21; shot menu-gauche; k 21; k 22; shot menu-droite
sleep 11
for t in 1 2 3 4 5 6 7 8; do k 22; sleep 5; k 23; shot "titre-$t-menu"; sleep 11; done
k 4; sleep 2; shot retour; log
cut -c1-220 shots/log.txt
