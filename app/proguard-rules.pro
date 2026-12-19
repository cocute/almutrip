# NTRIP Tractor
# Ofuscación activada: el mapping va dentro del .aab y Play Console lo usa solo para leer los fallos
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Controladores USB serie (se cargan por tipo de chip)
-keep class com.hoho.android.usbserial.** { *; }

# Vista personalizada usada desde el XML
-keep class es.almudevar.ntrip.SparklineView { <init>(...); }
