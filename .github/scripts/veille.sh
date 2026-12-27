#!/usr/bin/env bash
set -u
mkdir -p shots
echo "cle TMDB: $([ -n "${TMDB:-}" ] && echo oui || echo non) ; compte de test: $([ -n "${TVOSYNC:-}" ] && echo oui || echo non)" | tee shots/veille.txt
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
X=""; [ -n "${TMDB:-}" ] && X="$X --es tvo_test_tmdb ${TMDB}"; [ -n "${TVOSYNC:-}" ] && X="$X --es tvo_test_sync ${TVOSYNC}"
adb logcat -c
n=0; shot() { n=$((n+1)); adb exec-out screencap -p > "$(printf 'shots/%02d-%s.png' $n "$1")"; }
log() { adb logcat -d -s VEILLE:I AndroidRuntime:E > shots/log.txt; }
passes() { grep -c PASSE shots/log.txt; }
k() { adb shell input keyevent "$1"; sleep 1.2; }
go() { # attend le démarrage de la veille ($1 = nombre de passages déjà vus)
  adb shell am start -n app.tvo.tv/.MainActivity --es tvo_test_type home --es tvo_test_id x >/dev/null
  for i in $(seq 1 60); do sleep 5; log; [ "$(passes)" -gt "$1" ] && break; done; }
go 0; sleep 1; shot cinema
k 23; shot cinema-menu; k 21; k 21; shot cinema-menu-tout-a-gauche; k 22; k 22; shot cinema-menu-droite
k 4; sleep 2; shot sortie; log
P=$(passes); adb shell am force-stop app.tvo.tv; go $P; sleep 1; shot relance
for t in 1 2 3 4 5; do k 23; shot "relance-$t-menu"; k 20; sleep 2; done
k 4; sleep 2
# Film au cinema : OK sur le premier choix possible ne doit jamais etre Regarder
P=$(passes); log; go $P; k 23; k 21; k 23; sleep 4; shot apres-ok; log
cut -c1-220 shots/log.txt
