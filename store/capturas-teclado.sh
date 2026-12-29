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
tab() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | python3 -c "
import re,sys
x=sys.stdin.read()
print('RES $1 ->',[re.search(r'content-desc=\"([^\"]*)',n).group(1) for n in re.findall('<node[^>]*>',x) if 'id/nav_' in n and 'selected=\"true\"' in n])"; }
adb shell wm size 1080x2340; adb shell wm density 480
adb shell am start -W -n $P --ez demo true --es tab status
sleep 15
tab "inicio (Estado)"
adb shell input swipe 540 700 540 700 1200; sleep 1; shot 1_copiar
izq() { adb shell input swipe 900 $1 200 $1 150; sleep 3; }
der() { adb shell input swipe 200 $1 900 $1 150; sleep 3; }
izq 1010; tab "izquierda sobre Conectar (Servidor)"; shot 2_servidor
adb shell input swipe 540 1700 560 700 200; sleep 2; tab "vertical (sigue Servidor)"
izq 1200; tab "izquierda (Receptor)"
izq 1200; tab "izquierda (Registro)"; shot 3_registro
izq 1200; tab "izquierda en la ultima (Registro)"
der 1200; tab "derecha (Receptor)"
for l in es fr de ru; do for f in 1.0 1.3; do
  adb shell settings put system font_scale $f
  adb shell cmd locale set-app-locales $PKG --locales $l; sleep 4
  adb shell am start -W -n $P --ez demo true --es tab server; sleep 6
  shot 4_botones_${l}_$f
done; done
echo "RES fallos: $(adb logcat -d | grep -c 'FATAL EXCEPTION')"
