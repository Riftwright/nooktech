"""The Quarry's units' texts (DECISIONS, "No enchanted books in the Quarry", 2026-12-20), merged into tools/gen_lang.py's
table: the two units, the Diamond Wire one is made of, and their hints - where they go, which nothing else says.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. Nookworks' and vanilla's things by their
own names in each language (gen_lang's check_names).
"""

T = {
    "item.nooktech.unplated_diamond_wire": ("Unplated Diamond Wire", "めっき前のダイヤモンドワイヤー", "未电镀的钻石线", "未電鍍的鑽石線",
                                            "도금 전 다이아몬드 와이어", "Alambre de diamante sin chapar", "Алмазная проволока без покрытия",
                                            "Fio de Diamante sem Revestimento"),
    "item.nooktech.diamond_wire": ("Diamond Wire", "ダイヤモンドワイヤー", "钻石线", "鑽石線", "다이아몬드 와이어", "Alambre de diamante",
                                   "Алмазная проволока", "Fio de Diamante"),
    "item.nooktech.cutting_unit": ("Cutting Unit", "切り出しユニット", "切割单元", "切割單元", "절단 유닛", "Unidad de corte", "Модуль резки",
                                   "Unidade de Corte"),
    "item.nooktech.ore_dressing_unit": ("Ore Dressing Unit", "選鉱ユニット", "选矿单元", "選礦單元", "선광 유닛", "Unidad concentradora",
                                        "Модуль обогащения", "Unidade de Beneficiamento"),
    "tooltip.nooktech.hint.unplated_diamond_wire": (
        "Run it through an Electrolytic Cell to make Diamond Wire",
        "電解槽に入れると、ダイヤモンドワイヤーになります",
        "放进电解槽，就会变成钻石线",
        "放進電解槽，就會變成鑽石線",
        "전해조에 넣으면 다이아몬드 와이어가 됩니다",
        "Pásalo por una Celda electrolítica para obtener Alambre de diamante",
        "В электролизёре становится алмазной проволокой",
        "Passe-o por uma Célula Eletrolítica para obter Fio de Diamante",
    ),
    "tooltip.nooktech.hint.cutting_unit": (
        "Fitted in a Quarry's Extra Slots, it digs blocks out whole, as Silk Touch does",
        "クァーリーの追加スロットに付けると、シルクタッチと同じように、ブロックをそのまま掘り出します",
        "装在采石机的额外槽位里，就会像精准采集那样把方块原样挖出来",
        "裝在採石機的額外欄位裡，就會像絲綢之觸那樣把方塊原樣挖出來",
        "채석기의 추가 슬롯에 끼우면 섬세한 손길처럼 블록을 그대로 파냅니다",
        "En las Ranuras extra de una Cantera, saca los bloques enteros, como Toque de seda",
        "В доп. слотах карьера добывает блоки целиком, как Шёлковое касание",
        "Nos Espaços extras de uma Pedreira, tira os blocos inteiros, como Toque Suave",
    ),
    "tooltip.nooktech.hint.ore_dressing_unit": (
        "Fitted in a Quarry's Extra Slots, it gets more out of ores, as Fortune V does",
        "クァーリーの追加スロットに付けると、幸運 V と同じように、鉱石から多く採れます",
        "装在采石机的额外槽位里，就会像时运 V 那样从矿石中得到更多",
        "裝在採石機的額外欄位裡，就會像幸運 V 那樣從礦石中得到更多",
        "채석기의 추가 슬롯에 끼우면 행운 V처럼 광석에서 더 많이 얻습니다",
        "En las Ranuras extra de una Cantera, saca más de las menas, como Fortuna V",
        "В доп. слотах карьера даёт больше из руды, как Удача V",
        "Nos Espaços extras de uma Pedreira, tira mais dos minérios, como Fortuna V",
    ),
}
