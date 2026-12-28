set -u; mkdir -p shots
# signature : clé d'essai jetable, installée PAR-DESSUS l'APK signé avec l'ancienne clé
R=app/build/outputs/apk/debug/app-debug.apk; adb install -g $R | tee shots/signature.txt
T=$(ls -d $ANDROID_HOME/build-tools/3[4-9]*|sort -V|tail -1); export TVO_CLE_MDP=essai-jetable
keytool -genkeypair -keystore /tmp/e.p12 -storetype PKCS12 -alias tvo2026 -keyalg RSA -keysize 3072 -validity 9999 -dname CN=essai -storepass $TVO_CLE_MDP 2>/dev/null
SP=$(sed -nE 's/.*storePassword *= *"([^"]+)".*/\1/p' app/build.gradle.kts); KP=$(sed -nE 's/.*keyPassword *= *"([^"]+)".*/\1/p' app/build.gradle.kts); echo "::add-mask::$SP"; echo "::add-mask::$KP"; export SP KP
$T/apksigner rotate --out /tmp/l.bin --old-signer --ks app/tvo-release.jks --ks-key-alias tvo --ks-pass env:SP --key-pass env:KP --new-signer --ks /tmp/e.p12 --ks-key-alias tvo2026 --ks-pass env:TVO_CLE_MDP
cp $R /tmp/n.apk; TVO_LIGNEE=/tmp/l.bin TVO_CLE_B64=$(base64 -w0 /tmp/e.p12) bash .github/scripts/signer.sh /tmp/n.apk 2>&1 | grep -v "WARNING\|add-mask" | tee -a shots/signature.txt
adb install -r /tmp/n.apk 2>&1 | tee -a shots/signature.txt; echo "retour ancienne cle:" >> shots/signature.txt; adb install -r $R 2>&1 | tail -1 | cut -c1-200 >> shots/signature.txt
adb shell am start -W -n app.tvo.tv/.MainActivity | tee -a shots/signature.txt; sleep 6; adb exec-out screencap -p > shots/demarrage.png; adb uninstall app.tvo.tv
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
go(){ adb shell am force-stop app.tvo.tv; adb shell am start -n app.tvo.tv/.MainActivity --es tvo_test_ui grid "$@" >/dev/null; sleep 18; }
s(){ adb exec-out screencap -p > shots/$1.png; }
k(){ for c in "$@"; do adb shell input keyevent $c; sleep 1.2; done; }
adb logcat -c
go --es tvo_test_type home --es tvo_test_id x; s grille-1; k 22 22; s grille-2
go --es tvo_test_type home --es tvo_test_id kids; s kids-1; k 22 22 20; s kids-2
k 20; s kids-3; k 23; sleep 8; s kids-4; k 4; sleep 2; go --es tvo_test_type profiles --es tvo_test_id x; s profils
adb logcat -d | grep -A25 "FATAL EXCEPTION" > shots/plantages.txt || true
wc -l shots/plantages.txt
