# -*- coding: utf-8 -*-
"""Genera app/src/main/res/values*/strings.xml a partir de i18n/textos.py.
Idioma por defecto (values/): inglés. Español en values-es/."""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
from textos import LANGS, T

ROOT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
FOLDER = {"en": "values", "es": "values-es", "fr": "values-fr", "pt": "values-pt", "it": "values-it",
          "de": "values-de", "hi": "values-hi", "zh": "values-zh", "ar": "values-ar", "ru": "values-ru",
          "ja": "values-ja"}

def esc(s):
    s = s.replace("\\", "\\\\").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    s = s.replace("'", "\\'").replace('"', '\\"').replace("\n", "\\n")
    if s[:1] in "@?":
        s = "\\" + s
    return s

for i, lang in enumerate(LANGS):
    d = os.path.join(ROOT, FOLDER[lang])
    os.makedirs(d, exist_ok=True)
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           '<!-- Generado por i18n/generar.py: no editar a mano -->',
           '<resources>']
    if lang == "en":
        out.append('    <string name="app_name" translatable="false">NTRIP Tractor</string>')
    for k, vals in T.items():
        out.append(f'    <string name="{k}">{esc(vals[i])}</string>')
    out.append('</resources>')
    with open(os.path.join(d, "strings.xml"), "w", encoding="utf-8") as f:
        f.write("\n".join(out) + "\n")
print(f"{len(T)} textos × {len(LANGS)} idiomas")
