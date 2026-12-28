#!/bin/bash
set -x
APK=app/build/outputs/apk/release/app-release.apk
P=es.almudevar.ntrip/.MainActivity
OUT=store/capturas-teclado
mkdir -p $OUT
adb install -r -g "$APK"
adb shell svc power stayon true
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put global hide_error_dialogs 1
sleep 30
shot() {
  adb shell am force-stop com.google.android.apps.nexuslauncher
  adb exec-out screencap -p > "$OUT/$1.png"
  python3 -c "import sys;b=open(sys.argv[1],'rb').read();open(sys.argv[1],'wb').write(b[b.find(b'\\x89PNG'):])" "$OUT/$1.png"
}
adb shell am start -W -n $P --ez demo true --es tab keyboard
sleep 8
shot 1_teclado_direccion
adb shell input text "caster.ejemplo.com"
sleep 2
shot 2_escribiendo
adb shell input keyevent KEYCODE_TAB
sleep 2
shot 3_siguiente_campo
adb shell input keyevent KEYCODE_BACK
sleep 3
shot 4_teclado_cerrado

adb shell cmd locale set-app-locales es.almudevar.ntrip --locales es
adb shell am force-stop es.almudevar.ntrip
adb shell am start -W -n $P --ez demo true --es tab status
sleep 8
shot 5_estado_es
adb shell am start -W -n $P --ez demo true --es tab about
sleep 5
shot 6_acerca_de
