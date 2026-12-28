#!/bin/bash
# Prueba real del auto-apagado (5 min sin receptor)
set -x
APK=app/build/outputs/apk/release/app-release.apk
PKG=es.almudevar.ntrip
P=$PKG/.MainActivity
OUT=store/capturas-teclado
rm -rf $OUT; mkdir -p $OUT
adb install -r -g "$APK"
adb shell svc power stayon true
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put global hide_error_dialogs 1
adb shell cmd locale set-app-locales $PKG --locales es
sleep 20
shot() {
  adb shell am force-stop com.google.android.apps.nexuslauncher
  adb exec-out screencap -p > "$OUT/$1.png"
  python3 -c "import sys;b=open(sys.argv[1],'rb').read();open(sys.argv[1],'wb').write(b[b.find(b'\\x89PNG'):])" "$OUT/$1.png"
}
svc() { adb shell dumpsys activity services $PKG | grep -c "ServiceRecord{" ; }
act() { adb shell dumpsys activity activities | grep -c "Hist .*ntrip/.MainActivity" ; }
pid() { adb shell pidof $PKG ; }
estado() { echo "RES $1: servicio=$(svc) pantalla=$(act) pid=$(pid)"; }
adb shell am start -W -n $P --ez selftest_autostop true --ei min 1
sleep 30; estado "1 conectada 30s (1,1)"
sleep 50; estado "2 auto-apagada (0,0)"
adb shell am start -W -n $P
sleep 20; estado "3 reabierta 20s (0,1)"
shot 3_reabierta
adb shell am start -W -n $P --activity-clear-task --ez selftest_autostop true --ei min 1
sleep 40; estado "4 reconectada 40s (1,1)"
shot 4_reconectada
sleep 40; estado "5 segundo auto-apagado (0,0)"
adb shell am start -W -n $P
sleep 15; estado "6 reabierta otra vez (0,1)"
echo "RES fallos: $(adb logcat -d | grep -c 'FATAL EXCEPTION')"
