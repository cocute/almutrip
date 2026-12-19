# Cómo publicar NTRIP Tractor en Google Play (paso a paso)

## 0. Una sola vez: la clave de subida
Google Play exige que el .aab vaya firmado con TU clave de subida (te la he dado aparte: `almuntrip-upload.jks` + `CLAVE-SUBIDA-GOOGLE-PLAY.txt`). **Guárdala bien**.

En GitHub: **cocute/almutrip → Settings → Secrets and variables → Actions → New repository secret** y crea:

| Nombre | Valor |
|---|---|
| `UPLOAD_KEYSTORE_B64` | todo el texto de `almuntrip-upload.jks.base64.txt` |
| `UPLOAD_STORE_PASSWORD` | la contraseña del .txt |
| `UPLOAD_KEY_ALIAS` | `upload` |

Después, en la pestaña **Actions → Compilar APK y AAB → Run workflow**. El archivo **NTRIP-Tractor-play.aab** de la descarga «ultima» ya saldrá firmado con tu clave.
(El APK para instalar a mano sigue usando la clave de siempre, para que se actualice encima.)

## 1. Página de privacidad (obligatoria)
**Settings → Pages → Source: Deploy from a branch → Branch: main, carpeta /docs → Save**.
En un par de minutos estará en https://cocute.github.io/almutrip/privacidad.html

## 2. Cuenta de desarrollador
https://play.google.com/console — pago único de 25 $ y verificación de identidad.
⚠ Las cuentas **personales** nuevas deben hacer una **prueba cerrada con al menos 12 testers durante 14 días seguidos** antes de poder publicar en producción. Ve buscando 12-15 personas con cuenta de Google (familia, cooperativa, compañeros…).

## 3. Crear la app
- Nombre: **NTRIP Tractor - Correcciones RTK** · Idioma: español (España) · App · Gratis.
- Activa **Firma de apps de Google Play** (viene por defecto) y sube el `NTRIP-Tractor-play.aab`.

## 4. Ficha de Play Store
Textos en `store/ficha-play.md`. Imágenes en `store/`: icono 512, gráfico destacado 1024×500 y capturas en `store/capturas/`.

## 5. Contenido de la app (formularios obligatorios)
- **Política de privacidad**: https://cocute.github.io/almutrip/privacidad.html
- **Anuncios**: No contiene anuncios.
- **Acceso a la app**: Toda la funcionalidad está disponible sin acceso especial (no hay login propio; el usuario introduce los datos de su propio caster).
- **Clasificación de contenido**: categoría «Utilidad, productividad, comunicación u otra»; responde **No** a todo → PEGI 3.
- **Público objetivo**: **18 años o más** (evita requisitos de apps para niños).
- **Aplicación de noticias / Salud / Financiera / Gobierno**: No.
- **Seguridad de los datos**:
  - ¿Recoge o comparte datos? **Sí** (la ubicación sale del teléfono hacia el caster).
  - ¿Cifrados en tránsito? **No** (NTRIP no cifra).
  - ¿Pueden pedir la eliminación? No hay datos en servidores del desarrollador.
  - Tipo: **Ubicación → Ubicación precisa** → Recogida: **Sí** · Compartida: **No** (la envía el usuario al servicio que él elige) · Procesada de forma efímera: **Sí** · **Opcional** (puede elegir «No enviar») · Finalidad: **Funciones de la app**.
  - Ningún otro tipo de dato.
- **Servicios en primer plano** (Android 14+), declara los dos tipos:
  - **Dispositivo conectado** (`connectedDevice`): «Mantiene la comunicación continua con un receptor GNSS externo por USB o Bluetooth para enviarle correcciones RTK mientras el usuario trabaja con la pantalla apagada. Iniciado por el usuario con el botón Conectar y detenible desde la notificación.»
  - **Ubicación** (`location`): «Cuando el usuario elige “GPS del móvil” como origen, la posición se envía periódicamente al caster NTRIP (mensaje GGA) para recibir correcciones de red VRS mientras la sesión está activa.»
  - Te pedirán un **vídeo** (enlace de YouTube oculto o Drive): graba la pantalla del móvil pulsando Conectar, mostrando la notificación y apagando la pantalla, ~30 s.
- **Permiso de ubicación**: solo en primer plano, no pide ubicación en segundo plano → no requiere declaración extra.

## 6. Prueba cerrada → producción
1. **Pruebas → Prueba cerrada → Crear versión**, sube el .aab, añade la lista de correos de los testers.
2. Comparte el enlace de participación; cada tester debe **aceptar e instalar desde Play** y mantenerla instalada 14 días.
3. Pasados 14 días: **Panel → Solicitar acceso a producción** y responde el cuestionario.

## 7. Versiones nuevas
Cada `git push` genera un nuevo .aab con número de versión mayor (se usa el número de compilación de GitHub). Solo hay que subirlo a Play Console.
