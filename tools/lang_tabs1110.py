"""The texts of the machine screens' tabs (2026-11-10), merged into tools/gen_lang.py's table as the other lang_*.py are:
Nookworks' Settings, Liquid and Add-on tabs on the add-on's screens and on Nookworks' (NEEDS_FROM_NOOKWORKS.md section
22). The tabs' own names and the Liquid tab's lines are Nookworks'; this is the add-on's: a heat machine's power
slider's row in the Settings tab. The tab is named as Nookworks names it in each language.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    # the power slider's row in the Settings tab: its step after it ("x4", gui.nooktech.power.value)
    "gui.nooktech.power.label": ("Power %s", "出力 %s", "功率 %s", "功率 %s", "출력 %s", "Potencia %s", "Мощность %s", "Potência %s"),
}
