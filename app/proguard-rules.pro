# NTRIP Tractor
# Sin ofuscar: los fallos que lleguen a Play Console se leen directamente (no hace falta archivo de desofuscación)
-dontobfuscate

# Controladores USB serie (se cargan por tipo de chip)
-keep class com.hoho.android.usbserial.** { *; }

# Vista personalizada usada desde el XML
-keep class es.almudevar.ntrip.SparklineView { <init>(...); }
