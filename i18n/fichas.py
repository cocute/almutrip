# -*- coding: utf-8 -*-
# Fichas de Google Play en cada idioma. Ejecuta: python3 i18n/fichas.py
import os
F = {}

F["es-ES"] = ("NTRIP Tractor - Corrección RTK",
"Correcciones RTK por internet (NTRIP) para tu receptor GPS por USB o Bluetooth",
"""NTRIP Tractor convierte tu móvil o tablet en un cliente NTRIP profesional: recibe las correcciones RTK de un caster por internet y las envía a tu receptor GNSS para trabajar con precisión centimétrica.

Pensada para agricultura de precisión, autoguiado de tractores y topografía, donde la radio no llega bien.

★ SERVIDOR
• NTRIP 1.0, NTRIP 2.0 y servidores TCP directos
• Lista de puntos de montaje ordenada por distancia
• RTCM 2.x, 3.0, 3.1 y 3.2/3.3 (MSM) con detección automática
• Envío de posición GGA para redes VRS

★ RECEPTOR
• USB con cable OTG (u-blox, FTDI, CP210x, CH340, PL2303…)
• Bluetooth (SPP) y servidor TCP local
• Comparte el NMEA por TCP con tu app de guiado

★ PANEL DE ESTADO
• RTK FIJO / FLOTANTE / DGPS en grande y en color
• Satélites, HDOP, edad de corrección y distancia a la base
• Velocidad de datos con gráfica y mensajes RTCM recibidos

★ PARA TRABAJAR EN EL CAMPO
• Sigue conectada con la pantalla apagada
• Reconexión automática
• Gestor de servidores y copia de seguridad
• Diseño a dos columnas en tablets y móviles plegables
• 11 idiomas · Sin anuncios · Sin recoger datos

Necesitas acceso a un caster NTRIP y un receptor GNSS con RTK.""")

F["en-US"] = ("NTRIP Tractor - RTK Client",
"RTK corrections via internet (NTRIP) for your GPS receiver over USB or Bluetooth",
"""NTRIP Tractor turns your phone or tablet into a professional NTRIP client: it receives RTK corrections from a caster over the internet and sends them to your GNSS receiver for centimetre-level accuracy.

Built for precision farming, tractor autosteer and surveying, wherever radio coverage falls short.

★ SERVER
• NTRIP 1.0, NTRIP 2.0 and direct TCP servers
• Mountpoint list sorted by distance
• RTCM 2.x, 3.0, 3.1 and 3.2/3.3 (MSM) with automatic detection
• GGA position sending for VRS networks

★ RECEIVER
• USB with OTG cable (u-blox, FTDI, CP210x, CH340, PL2303…)
• Bluetooth (SPP) and local TCP server
• Shares NMEA over TCP with your guidance app

★ STATUS DASHBOARD
• RTK FIXED / FLOAT / DGPS, large and colour-coded
• Satellites, HDOP, correction age and distance to base
• Data rate chart and received RTCM messages

★ BUILT FOR THE FIELD
• Keeps running with the screen off
• Automatic reconnection
• Server manager and backup
• Two-column layout on tablets and foldables
• 11 languages · No ads · No data collection

You need access to an NTRIP caster and an RTK-capable GNSS receiver.""")

F["fr-FR"] = ("NTRIP Tractor - Client RTK",
"Corrections RTK par Internet (NTRIP) pour votre récepteur GPS, USB ou Bluetooth",
"""NTRIP Tractor transforme votre téléphone ou tablette en client NTRIP professionnel : il reçoit les corrections RTK d'un caster par Internet et les envoie à votre récepteur GNSS pour une précision centimétrique.

Conçu pour l'agriculture de précision, le guidage des tracteurs et la topographie, là où la radio passe mal.

★ SERVEUR
• NTRIP 1.0, NTRIP 2.0 et serveurs TCP directs
• Liste des points de montage triée par distance
• RTCM 2.x, 3.0, 3.1 et 3.2/3.3 (MSM) avec détection automatique
• Envoi de la position GGA pour les réseaux VRS

★ RÉCEPTEUR
• USB avec câble OTG (u-blox, FTDI, CP210x, CH340, PL2303…)
• Bluetooth (SPP) et serveur TCP local
• Partage du NMEA en TCP avec votre app de guidage

★ TABLEAU DE BORD
• RTK FIXE / FLOTTANT / DGPS en grand et en couleur
• Satellites, HDOP, âge de correction et distance à la base
• Graphique du débit et messages RTCM reçus

★ PENSÉ POUR LE TERRAIN
• Reste connecté écran éteint
• Reconnexion automatique
• Gestionnaire de serveurs et sauvegarde
• Affichage sur deux colonnes sur tablettes et pliables
• 11 langues · Sans publicité · Aucune collecte de données

Nécessite un accès à un caster NTRIP et un récepteur GNSS compatible RTK.""")

F["pt-PT"] = ("NTRIP Tractor - Cliente RTK",
"Correções RTK pela internet (NTRIP) para o seu recetor GPS por USB ou Bluetooth",
"""O NTRIP Tractor transforma o seu telemóvel ou tablet num cliente NTRIP profissional: recebe as correções RTK de um caster pela internet e envia-as ao seu recetor GNSS para trabalhar com precisão centimétrica.

Pensado para agricultura de precisão, guiamento automático de tratores e topografia, onde o rádio não chega bem.

★ SERVIDOR
• NTRIP 1.0, NTRIP 2.0 e servidores TCP diretos
• Lista de pontos de montagem ordenada por distância
• RTCM 2.x, 3.0, 3.1 e 3.2/3.3 (MSM) com deteção automática
• Envio da posição GGA para redes VRS

★ RECETOR
• USB com cabo OTG (u-blox, FTDI, CP210x, CH340, PL2303…)
• Bluetooth (SPP) e servidor TCP local
• Partilha o NMEA por TCP com a sua app de guiamento

★ PAINEL DE ESTADO
• RTK FIXO / FLUTUANTE / DGPS em grande e a cores
• Satélites, HDOP, idade da correção e distância à base
• Gráfico de velocidade e mensagens RTCM recebidas

★ FEITO PARA O CAMPO
• Continua ligado com o ecrã desligado
• Religação automática
• Gestor de servidores e cópia de segurança
• Disposição em duas colunas em tablets e dobráveis
• 11 idiomas · Sem anúncios · Sem recolha de dados

Precisa de acesso a um caster NTRIP e de um recetor GNSS com RTK.""")

F["it-IT"] = ("NTRIP Tractor - Client RTK",
"Correzioni RTK via Internet (NTRIP) per il ricevitore GPS, via USB o Bluetooth",
"""NTRIP Tractor trasforma il tuo telefono o tablet in un client NTRIP professionale: riceve le correzioni RTK da un caster via Internet e le invia al tuo ricevitore GNSS per una precisione centimetrica.

Pensato per l'agricoltura di precisione, la guida automatica dei trattori e la topografia, dove la radio non arriva bene.

★ SERVER
• NTRIP 1.0, NTRIP 2.0 e server TCP diretti
• Elenco dei mountpoint ordinato per distanza
• RTCM 2.x, 3.0, 3.1 e 3.2/3.3 (MSM) con rilevamento automatico
• Invio della posizione GGA per le reti VRS

★ RICEVITORE
• USB con cavo OTG (u-blox, FTDI, CP210x, CH340, PL2303…)
• Bluetooth (SPP) e server TCP locale
• Condivide l'NMEA via TCP con la tua app di guida

★ PANNELLO DI STATO
• RTK FIXED / FLOAT / DGPS grande e a colori
• Satelliti, HDOP, età della correzione e distanza dalla base
• Grafico della velocità e messaggi RTCM ricevuti

★ FATTO PER IL CAMPO
• Resta connesso a schermo spento
• Riconnessione automatica
• Gestione dei server e backup
• Layout a due colonne su tablet e pieghevoli
• 11 lingue · Senza pubblicità · Nessuna raccolta di dati

Serve l'accesso a un caster NTRIP e un ricevitore GNSS con RTK.""")

F["de-DE"] = ("NTRIP Tractor - RTK-Client",
"RTK-Korrekturen per Internet (NTRIP) für deinen GPS-Empfänger, USB/Bluetooth",
"""NTRIP Tractor macht dein Handy oder Tablet zum professionellen NTRIP-Client: Es empfängt RTK-Korrekturdaten von einem Caster über das Internet und sendet sie an deinen GNSS-Empfänger – für zentimetergenaues Arbeiten.

Entwickelt für Precision Farming, Traktor-Lenksysteme und Vermessung, überall dort, wo Funk nicht ausreicht.

★ SERVER
• NTRIP 1.0, NTRIP 2.0 und direkte TCP-Server
• Mountpoint-Liste nach Entfernung sortiert
• RTCM 2.x, 3.0, 3.1 und 3.2/3.3 (MSM) mit automatischer Erkennung
• Senden der GGA-Position für VRS-Netze

★ EMPFÄNGER
• USB mit OTG-Kabel (u-blox, FTDI, CP210x, CH340, PL2303…)
• Bluetooth (SPP) und lokaler TCP-Server
• Teilt NMEA per TCP mit deiner Lenk-App

★ STATUSANZEIGE
• RTK FIXED / FLOAT / DGPS groß und farbig
• Satelliten, HDOP, Korrekturalter und Abstand zur Basis
• Datenraten-Diagramm und empfangene RTCM-Nachrichten

★ FÜR DEN EINSATZ AUF DEM FELD
• Läuft bei ausgeschaltetem Bildschirm weiter
• Automatische Neuverbindung
• Serververwaltung und Sicherung
• Zweispaltiges Layout auf Tablets und Foldables
• 11 Sprachen · Keine Werbung · Keine Datenerfassung

Erforderlich: Zugang zu einem NTRIP-Caster und ein RTK-fähiger GNSS-Empfänger.""")

F["hi-IN"] = ("NTRIP Tractor - RTK क्लाइंट",
"USB या Bluetooth से आपके GPS रिसीवर के लिए इंटरनेट (NTRIP) पर RTK करेक्शन",
"""NTRIP Tractor आपके फ़ोन या टैबलेट को एक पेशेवर NTRIP क्लाइंट बना देता है: यह इंटरनेट से कास्टर के RTK करेक्शन लेकर आपके GNSS रिसीवर को भेजता है, जिससे सेंटीमीटर स्तर की सटीकता मिलती है।

प्रिसिज़न फ़ार्मिंग, ट्रैक्टर ऑटो-स्टीयरिंग और सर्वेक्षण के लिए बनाया गया, जहाँ रेडियो ठीक से नहीं पहुँचता।

★ सर्वर
• NTRIP 1.0, NTRIP 2.0 और डायरेक्ट TCP सर्वर
• दूरी के अनुसार माउंटपॉइंट सूची
• RTCM 2.x, 3.0, 3.1 और 3.2/3.3 (MSM), स्वचालित पहचान के साथ
• VRS नेटवर्क के लिए GGA स्थिति भेजना

★ रिसीवर
• OTG केबल से USB (u-blox, FTDI, CP210x, CH340, PL2303…)
• Bluetooth (SPP) और लोकल TCP सर्वर
• आपके गाइडेंस ऐप के साथ TCP पर NMEA साझा करता है

★ स्टेटस डैशबोर्ड
• RTK फ़िक्स्ड / फ़्लोट / DGPS बड़े और रंगीन अक्षरों में
• उपग्रह, HDOP, करेक्शन आयु और बेस से दूरी
• डेटा गति का ग्राफ़ और प्राप्त RTCM संदेश

★ खेत के काम के लिए
• स्क्रीन बंद होने पर भी चालू रहता है
• अपने आप फिर से कनेक्ट
• सर्वर प्रबंधक और बैकअप
• टैबलेट और फ़ोल्डेबल फ़ोन पर दो कॉलम लेआउट
• 11 भाषाएँ · कोई विज्ञापन नहीं · कोई डेटा संग्रह नहीं

NTRIP कास्टर की पहुँच और RTK वाला GNSS रिसीवर आवश्यक है।""")

F["zh-CN"] = ("NTRIP Tractor - RTK 差分客户端",
"通过互联网 (NTRIP) 获取 RTK 差分改正，经 USB 或蓝牙发送给 GPS 接收机",
"""NTRIP Tractor 让您的手机或平板变成专业的 NTRIP 客户端：通过互联网从 caster 接收 RTK 差分改正数据，并发送给 GNSS 接收机，实现厘米级精度。

专为精准农业、拖拉机自动驾驶和测绘设计，适用于电台信号覆盖不佳的场景。

★ 服务器
• 支持 NTRIP 1.0、NTRIP 2.0 和直连 TCP 服务器
• 挂载点列表按距离排序
• 支持 RTCM 2.x、3.0、3.1 和 3.2/3.3 (MSM)，自动识别
• 为 VRS 网络发送 GGA 位置

★ 接收机
• 通过 OTG 线连接 USB（u-blox、FTDI、CP210x、CH340、PL2303…）
• 蓝牙 (SPP) 和本地 TCP 服务器
• 通过 TCP 向导航应用共享 NMEA

★ 状态面板
• 醒目彩色显示 RTK 固定解 / 浮点解 / DGPS
• 卫星数、HDOP、差分龄期和距基站距离
• 数据速率曲线和已接收的 RTCM 消息

★ 为田间作业而生
• 熄屏后仍保持连接
• 自动重连
• 服务器管理与备份
• 平板和折叠屏双栏布局
• 11 种语言 · 无广告 · 不收集数据

需要 NTRIP caster 账号以及支持 RTK 的 GNSS 接收机。""")

F["ar"] = ("NTRIP Tractor - عميل RTK",
"تصحيحات RTK عبر الإنترنت (NTRIP) لمستقبِل GPS عبر USB أو Bluetooth",
"""يحوّل NTRIP Tractor هاتفك أو جهازك اللوحي إلى عميل NTRIP احترافي: يستقبل تصحيحات RTK من خادم (caster) عبر الإنترنت ويرسلها إلى مستقبِل GNSS لديك لتحقيق دقة بالسنتيمتر.

مصمَّم للزراعة الدقيقة والتوجيه الآلي للجرارات والمساحة، حيث لا تصل إشارة الراديو جيدًا.

★ الخادم
• NTRIP 1.0 وNTRIP 2.0 وخوادم TCP المباشرة
• قائمة نقاط التحميل مرتبة حسب المسافة
• RTCM 2.x و3.0 و3.1 و3.2/3.3 (MSM) مع اكتشاف تلقائي
• إرسال موقع GGA لشبكات VRS

★ المستقبِل
• USB عبر كابل OTG (u-blox وFTDI وCP210x وCH340 وPL2303…)
• Bluetooth (SPP) وخادم TCP محلي
• مشاركة NMEA عبر TCP مع تطبيق التوجيه

★ لوحة الحالة
• RTK ثابت / عائم / DGPS بخط كبير وألوان واضحة
• الأقمار وHDOP وعمر التصحيح والمسافة إلى القاعدة
• رسم بياني لسرعة البيانات ورسائل RTCM المستلمة

★ مصمَّم للعمل في الحقل
• يبقى متصلًا والشاشة مطفأة
• إعادة اتصال تلقائية
• إدارة الخوادم والنسخ الاحتياطي
• تخطيط بعمودين على الأجهزة اللوحية والقابلة للطي
• 11 لغة · بلا إعلانات · بلا جمع بيانات

تحتاج إلى حساب على خادم NTRIP ومستقبِل GNSS يدعم RTK.""")

F["ru-RU"] = ("NTRIP Tractor - RTK-клиент",
"RTK-поправки через интернет (NTRIP) для GPS-приёмника по USB или Bluetooth",
"""NTRIP Tractor превращает телефон или планшет в профессиональный NTRIP-клиент: получает RTK-поправки от кастера через интернет и передаёт их на ваш GNSS-приёмник для сантиметровой точности.

Создан для точного земледелия, автопилотов тракторов и геодезии — там, где не хватает радиосвязи.

★ СЕРВЕР
• NTRIP 1.0, NTRIP 2.0 и прямые TCP-серверы
• Список точек монтирования по расстоянию
• RTCM 2.x, 3.0, 3.1 и 3.2/3.3 (MSM) с автоопределением
• Отправка позиции GGA для сетей VRS

★ ПРИЁМНИК
• USB через кабель OTG (u-blox, FTDI, CP210x, CH340, PL2303…)
• Bluetooth (SPP) и локальный TCP-сервер
• Передаёт NMEA по TCP в приложение навигации

★ ПАНЕЛЬ СОСТОЯНИЯ
• RTK FIXED / FLOAT / DGPS крупно и в цвете
• Спутники, HDOP, возраст поправок и расстояние до базы
• График скорости данных и принятые сообщения RTCM

★ ДЛЯ РАБОТЫ В ПОЛЕ
• Работает при выключенном экране
• Автоматическое переподключение
• Менеджер серверов и резервная копия
• Две колонки на планшетах и складных телефонах
• 11 языков · Без рекламы · Без сбора данных

Нужен доступ к NTRIP-кастеру и GNSS-приёмник с поддержкой RTK.""")

F["ja-JP"] = ("NTRIP Tractor - RTK補正クライアント",
"インターネット経由(NTRIP)のRTK補正をUSB/BluetoothでGPS受信機へ送信",
"""NTRIP Tractorは、スマートフォンやタブレットを本格的なNTRIPクライアントにします。インターネット経由でキャスターからRTK補正を受信し、GNSS受信機へ送ってセンチメートル級の精度を実現します。

精密農業、トラクターの自動操舵、測量向けに設計。無線が届きにくい場所でも使えます。

★ サーバー
• NTRIP 1.0、NTRIP 2.0、直接TCPサーバーに対応
• マウントポイント一覧を距離順に表示
• RTCM 2.x、3.0、3.1、3.2/3.3 (MSM) を自動判別
• VRSネットワーク向けにGGA位置を送信

★ 受信機
• OTGケーブルでUSB接続（u-blox、FTDI、CP210x、CH340、PL2303など）
• Bluetooth (SPP) とローカルTCPサーバー
• ガイダンスアプリへTCPでNMEAを共有

★ ステータス画面
• RTK FIX / FLOAT / DGPSを大きくカラー表示
• 衛星数、HDOP、補正の経過時間、基地局までの距離
• データ速度グラフと受信したRTCMメッセージ

★ 現場向けの設計
• 画面オフでも接続を維持
• 自動再接続
• サーバー管理とバックアップ
• タブレットや折りたたみ端末で2列表示
• 11言語 · 広告なし · データ収集なし

NTRIPキャスターへのアクセスとRTK対応GNSS受信機が必要です。""")

if __name__ == "__main__":
    out = os.path.join(os.path.dirname(__file__), "..", "store", "fichas")
    os.makedirs(out, exist_ok=True)
    for lang, (title, short, full) in F.items():
        assert len(title) <= 30, (lang, len(title), title)
        assert len(short) <= 80, (lang, len(short), short)
        assert len(full) <= 4000, (lang, len(full))
        with open(os.path.join(out, f"{lang}.md"), "w", encoding="utf-8") as f:
            f.write(f"# Ficha Google Play — {lang}\n\n## Nombre (máx. 30)\n{title}\n\n## Descripción breve (máx. 80)\n{short}\n\n## Descripción completa\n{full}\n")
        print(f"{lang:6} título {len(title):2}  breve {len(short):2}  completa {len(full)}")
