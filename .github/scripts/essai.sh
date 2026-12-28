set -u; mkdir -p shots
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
go(){ adb shell am force-stop app.tvo.tv; adb shell am start -n app.tvo.tv/.MainActivity --es tvo_test_ui grid "$@" >/dev/null; sleep 22; }
s(){ adb exec-out screencap -p > shots/$1.png; }
k(){ for c in "$@"; do adb shell input keyevent $c; sleep 1.2; done; }
adb logcat -c
go --es tvo_test_type home --es tvo_test_id x; s grille-1; k 22 22; s grille-2
go --es tvo_test_type home --es tvo_test_id x --es tvo_test_kids 1; s kids-1; k 22 22 20; s kids-2
k 19 19 19 19 22 23; sleep 5; s kids-3; k 20; sleep 2; s kids-4
adb logcat -d | grep -A25 "FATAL EXCEPTION" > shots/plantages.txt || true
wc -l shots/plantages.txt
