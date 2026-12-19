# NTRIP Tractor — Cliente NTRIP para Android

Equivalente para Android del NTRIP Client de Lefebure (Windows): descarga correcciones RTK de un caster NTRIP por internet (datos móviles) y las envía al receptor GPS del tractor.

## Qué hace
- **Caster**: NTRIP 1.0 y 2.0 (incluido *chunked*), usuario/contraseña, botón **Lista** que descarga la tabla de puntos de montaje y los ordena por distancia.
- **GGA al caster** (necesario para redes VRS/NEAR): desde el NMEA del receptor, desde el GPS del móvil o con una posición fija; intervalo configurable.
- **Salida al receptor**: USB serie con cable OTG (FTDI, CP210x, CH340, PL2303, u‑blox/CDC), Bluetooth SPP (HC‑05, receptores BT), o servidor TCP local.
- **Lee el NMEA del receptor** y muestra en grande: RTK FIJO / FLOTANTE / DGPS / autónomo, satélites, HDOP y edad de corrección.
- **Monitor RTCM 3**: tipos de mensaje recibidos (MSM, 1005/1006…), con comprobación de CRC; decodifica la estación base y muestra la **distancia a la base**.
- **Compartir NMEA por TCP** (127.0.0.1:9999) para que una app de guiado del mismo móvil/tablet lea la posición.
- Reconexión automática con espera progresiva, servicio en primer plano (sigue con la pantalla apagada), notificación con botón Detener.

## Compilar (GitHub Actions)
1. Sube esta carpeta a un repositorio de GitHub.
2. En la pestaña **Actions** se ejecuta «Compilar APK» automáticamente.
3. Al terminar, descarga el artefacto **NTRIP Tractor-apk** → `NTRIP Tractor.apk`.

El APK va firmado siempre con la misma clave (`app/almuntrip.jks`), así las nuevas versiones se instalan encima sin desinstalar.

También se puede abrir en Android Studio y pulsar *Run*.

## Uso rápido
1. Rellena servidor, puerto (normalmente 2101), usuario y contraseña.
2. Pulsa **Lista** y elige el punto de montaje.
3. Elige cómo está conectado el receptor (USB / Bluetooth) y los baudios.
4. Pulsa **CONECTAR**. Si es USB, acepta el permiso la primera vez.
