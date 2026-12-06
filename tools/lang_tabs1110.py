"""The texts of the machine screens' tabs (2026-11-10), merged into tools/gen_lang.py's table as the other lang_*.py are:
Nookworks' Settings, Liquid and Add-on tabs on the add-on's screens and on Nookworks' (NEEDS_FROM_NOOKWORKS.md section
22). The tabs' own names and the Liquid tab's lines are Nookworks'; these are the add-on's: a heat machine's power
slider's row in the Settings tab, and what the gauge of a tank shown flowing out says of a bucket or bottle - filled
from it at the Liquid tab, nothing poured into it (machine.TecTanks: a tank shown flowing in takes and gives both, and
says so in Nookworks' own words, gui.nookworks.machine.pour). The tab is named as Nookworks names it in each language.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    # the power slider's row in the Settings tab: its step after it ("x4", gui.nooktech.power.value)
    "gui.nooktech.power.label": ("Power %s", "出力 %s", "功率 %s", "功率 %s", "출력 %s", "Potencia %s", "Мощность %s", "Potência %s"),
    "gui.nooktech.tank.draw_out": (
        "Fill a bucket or bottle with it in the Liquids tab",
        "液体タブでバケツや瓶にくみ出せます",
        "可在液体标签页中装进桶或瓶",
        "可在液體分頁中裝進桶或瓶",
        "액체 탭에서 양동이나 병에 퍼낼 수 있습니다",
        "Se saca con un cubo o un frasco en la pestaña Líquidos",
        "Набирается в ведро или бутылочку на вкладке «Жидкости»",
        "Encha um balde ou frasco com ele na aba Líquidos",
    ),
}
