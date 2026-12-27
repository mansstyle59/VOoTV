mkdir -p shots; P=app.tvo.mobile
adb root; sleep 4; adb wait-for-device
adb install -r /tmp/mobile.apk || exit 1
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell am start -W -n $P/.MainActivity; sleep 20; adb exec-out screencap -p > shots/1-appli.png
D=/data/local/tmp/demo.mp4; adb push /tmp/demo.mp4 $D; adb shell "mkdir -p /data/data/$P/files; cp $D /data/data/$P/files/demo.mp4; chmod 644 /data/data/$P/files/demo.mp4; chown \$(stat -c %u:%g /data/data/$P) /data/data/$P/files/demo.mp4; restorecon -R /data/data/$P/files"
adb logcat -c
adb shell "am start -W -n $P/.TvoExoActivity --es url file:///data/data/$P/files/demo.mp4 --es headers '{}' --es subs '[]' --es title 'Stranger Things · S1E2 · Une très longue nuit dans la forêt' --el start 90000"
sleep 8; adb exec-out screencap -p > shots/2-lecture.png
adb shell wm size; adb shell input tap 1200 700; sleep 1; adb exec-out screencap -p > shots/3-commandes.png
adb shell uiautomator dump /sdcard/u.xml; adb pull /sdcard/u.xml shots/u.xml
sleep 6; adb exec-out screencap -p > shots/4-apres.png
adb shell input tap 1200 700; sleep 1; adb shell input keyevent KEYCODE_BACK; sleep 2; adb exec-out screencap -p > shots/5-retour.png
adb logcat -d -s AndroidRuntime:E | tail -40 | tee shots/crash.txt
! grep -q "FATAL" shots/crash.txt
