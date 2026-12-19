#!/bin/bash
# Saca capturas reales de la app en modo demostración (lo ejecuta el emulador de GitHub Actions)
set -x
APK=app/build/outputs/apk/release/app-release.apk
P=es.almudevar.ntrip/.MainActivity
OUT=store/capturas
mkdir -p $OUT

adb install -r -g "$APK"
adb shell svc power stayon true
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard

# Barra de estado limpia (modo demo de Android)
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0930
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command network -e mobile show -e level 4 -e datatype 4g -e wifi false
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false

shot() {
  adb shell am start -W -n $P --ez demo true --es tab "$2"
  sleep "$3"
  adb exec-out screencap -p > "$OUT/$1.png"
}

shot 1_estado status 12
shot 2_servidor server 4
shot 3_mis_servidores servers 5
shot 4_receptor receiver 4
shot 5_registro log 4
shot 1_estado status 6
ls -la $OUT
