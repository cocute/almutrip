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
tab() { echo "RES $1 -> $(adb shell dumpsys activity top | grep -o '{[^}]*app:id/page[A-Z][a-z]*' | grep ' V\.' | grep -o 'page[A-Z][a-z]*' | sort -u | tr '\n' ' ')"; }
adb shell wm size 1080x2340; adb shell wm density 480
adb shell am start -W -n $P --ez demo true --es tab status
sleep 15
izq() { adb shell input swipe 900 $1 200 $1 150; sleep 2; }
der() { adb shell input swipe 200 $1 900 $1 150; sleep 2; }
tab "00 inicio Status"
izq 920; tab "01 izq sobre boton Desconectar: Server"
der 1200; tab "02 der: Status"
izq 600; tab "03 izq sobre tarjeta verde: Server"
der 1200; tab "04 der: Status"
der 1200; tab "05 der en la primera: Status"
adb shell input swipe 540 1700 560 900 200; sleep 2; tab "06 vertical: Status"
adb shell input swipe 560 900 540 1900 200; sleep 2
adb shell input swipe 540 600 540 600 1200; sleep 1; shot 1_copiar; tab "07 copiado: Status"
izq 1200; tab "08 izq con aviso de copiado delante"
izq 1200; tab "09 izq otra vez"
sleep 8
adb shell am start -W -n $P --ez demo true --es tab status; sleep 2
izq 1200; izq 1200; izq 1200; tab "10 tres izq: Log"
izq 1200; tab "11 izq en la ultima: Log"
for l in es fr de ru; do for f in 1.0 1.3; do
  adb shell settings put system font_scale $f
  adb shell cmd locale set-app-locales $PKG --locales $l; sleep 4
  adb shell am start -W -n $P --ez demo true --es tab server; sleep 6
  shot 4_botones_${l}_$f
done; done
echo "RES fallos: $(adb logcat -d | grep -c 'FATAL EXCEPTION')"
