#!/bin/bash
set -x
APK=app/build/outputs/apk/release/app-release.apk
P=es.almudevar.ntrip/.MainActivity
OUT=store/capturas-plegable
mkdir -p $OUT
adb install -r -g "$APK"
adb shell settings put global hide_error_dialogs 1
sleep 40
adb shell svc power stayon true
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
shot() {
  adb shell am force-stop com.google.android.apps.nexuslauncher
  adb shell am start -W -n $P --ez demo true --es tab "$2"
  sleep "$3"
  adb exec-out screencap -p > "$OUT/$1.png"
  python3 -c "import sys;b=open(sys.argv[1],'rb').read();open(sys.argv[1],'wb').write(b[b.find(b'\\x89PNG'):])" "$OUT/$1.png"
}
# Pantalla grande (abierto)
adb emu fold 2>/dev/null; sleep 2
adb emu unfold; sleep 5
adb shell wm size
shot abierto_1_estado status 12
shot abierto_2_servidor server 4
shot abierto_3_receptor receiver 4
# Pantalla exterior (cerrado)
adb emu fold; sleep 6
adb shell wm size
shot cerrado_1_estado status 6
adb emu unfold; sleep 6
shot abierto_4_servidores servers 6
ls -la $OUT
