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
adb shell am start -W -n $P --ez selftest_autostop true --ei min 5
sleep 60
shot 1_cuenta_atras
adb shell input keyevent KEYCODE_HOME
echo "== servicio a los 60 s:"; adb shell dumpsys activity services $PKG | grep -c ServiceRecord
sleep 270
echo "== servicio a los 5,5 min:"; adb shell dumpsys activity services $PKG | grep -c ServiceRecord
adb shell dumpsys activity activities | grep -i "ntrip" | head -5
shot 2_tras_auto_apagado
echo "== vuelvo a abrir la app (como haría el usuario)"
adb shell am start -W -n $P
sleep 20
echo "== ¿sigue abierta a los 20 s?"; adb shell dumpsys activity activities | grep -c "es.almudevar.ntrip/.MainActivity"
shot 3_reabierta
echo "== pulso Conectar de nuevo y vuelvo a esperar 1 min"
adb shell am start -W -n $P --ez selftest_autostop true --ei min 5
sleep 60
echo "== ¿sigue abierta y conectada?"; adb shell dumpsys activity activities | grep -c "es.almudevar.ntrip/.MainActivity"; adb shell dumpsys activity services $PKG | grep -c ServiceRecord
shot 4_reconectada
adb logcat -d | grep -i "AndroidRuntime" | head -20
