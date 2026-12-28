#!/bin/bash
# Capturas reales en modo demostración, en todos los idiomas (lo ejecuta el emulador de GitHub Actions)
set -x
APK=app/build/outputs/apk/release/app-release.apk
PKG=es.almudevar.ntrip
P=$PKG/.MainActivity
adb install -r -g "$APK"
adb shell svc power stayon true
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put global hide_error_dialogs 1
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0930
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false
sleep 30

shot() {
  adb shell am force-stop com.google.android.apps.nexuslauncher
  adb shell am start -W -n $P --ez demo true --es tab "$2"
  sleep "$3"
  adb exec-out screencap -p > "$OUT/$1.png"
  python3 -c "import sys;b=open(sys.argv[1],'rb').read();open(sys.argv[1],'wb').write(b[b.find(b'\\x89PNG'):])" "$OUT/$1.png"
}

rm -f store/capturas/*.png
# Primer arranque "en vacío": si no, Android pierde el idioma de la app fijado antes de abrirla por primera vez
adb shell am start -W -n $P --ez demo true --es tab status
sleep 8
adb shell am force-stop $PKG
for L in es en fr pt it de hi zh ar ru ja; do
  OUT=store/capturas/$L
  mkdir -p $OUT
  adb shell am force-stop $PKG
  adb shell cmd locale set-app-locales $PKG --locales $L
  sleep 2
  adb shell cmd locale get-app-locales $PKG
  shot 1_estado status 10
  shot 2_servidor server 4
  shot 3_mis_servidores servers 5
  shot 4_receptor receiver 4
  shot 5_registro log 4
done
ls -R store/capturas
