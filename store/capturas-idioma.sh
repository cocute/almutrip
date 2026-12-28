#!/bin/bash
set -x
APK=app/build/outputs/apk/release/app-release.apk
PKG=es.almudevar.ntrip
P=$PKG/.MainActivity
OUT=store/capturas-idioma
mkdir -p $OUT
adb root; sleep 3
adb install -r -g "$APK"
adb shell svc power stayon true
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put global hide_error_dialogs 1
sleep 20
shot() {
  adb shell am force-stop com.google.android.apps.nexuslauncher
  adb exec-out screencap -p > "$OUT/$1.png"
  python3 -c "import sys;b=open(sys.argv[1],'rb').read();open(sys.argv[1],'wb').write(b[b.find(b'\\x89PNG'):])" "$OUT/$1.png"
}
echo "== A: idioma de la app es (sistema en inglés), primer arranque"
adb shell cmd locale set-app-locales $PKG --locales es
adb shell am start -W -n $P --ez demo true --es tab status; sleep 10; shot A1_app_es_primero
adb shell cmd locale get-app-locales $PKG
adb shell am force-stop $PKG
adb shell am start -W -n $P --ez demo true --es tab status; sleep 8; shot A2_app_es_segundo
adb shell cmd locale get-app-locales $PKG
echo "== B: sin idioma de app, sistema en español"
adb shell am force-stop $PKG
adb shell cmd locale set-app-locales $PKG --locales ""
adb shell cmd locale get-app-locales $PKG
adb shell "setprop persist.sys.locale es-ES; setprop ctl.restart zygote"
sleep 40
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard
adb shell getprop persist.sys.locale
adb shell am start -W -n $P --ez demo true --es tab status; sleep 12; shot B1_sistema_es
adb shell am start -W -n $P --ez demo true --es tab receiver; sleep 4; shot B2_sistema_es_receptor
adb shell cmd locale get-app-locales $PKG
adb logcat -d | grep -iE "locale|LocaleManager|AppCompatDelegate" | tail -30
