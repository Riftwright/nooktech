"""The sounds of the add-on's own made after the sound check of 2026-11-14 (the sound-effects session's recipes in
tools/sounds/gen_sounds.py, taken by the user by ear 2026-11-15): a spawn egg registered in the Mob Data Bank, a power
wire tied and cut, the Hand Truck rolling. Their subtitles, and what each played before its files (SOUNDS: vanilla's
events, used only while a sound is held back), merged into tools/gen_lang.py's table as the other lang_*.py are.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    "subtitles.nooktech.block.mob_data_bank.register": (
        "Data Bank registers an item", "データバンクが登録する", "数据库：登记物品", "資料庫登記物品",
        "데이터 뱅크가 아이템을 등록함", "Banco de datos registra un objeto", "Банк данных записывает предмет",
        "Banco de Dados registra um item"),
    "subtitles.nooktech.item.wire_coil.tie": (
        "Wire tied", "電線が結ばれる", "电线：系上", "繫上電線", "전선이 묶임", "Cable atado", "Провод привязан", "Fio amarrado"),
    "subtitles.nooktech.item.wire_coil.snip": (
        "Wire comes off", "電線が外れる", "电线：脱落", "電線脫落", "전선이 풀림", "Cable suelto", "Провод снят", "Fio solto"),
    "subtitles.nooktech.entity.hand_truck.roll": (
        "Hand Truck rolls", "台車が転がる", "手推车：滚动", "手推車滾動", "핸드 트럭이 굴러감", "Carretilla de carga rueda",
        "Ручная тележка катится", "Carrinho de Carga rola"),
}

SOUNDS = {
    # the egg's drawer pushed home and the head stepping twice (its own; before it, nothing was heard)
    "block.mob_data_bank.register": [("minecraft:block.comparator.click", 0.6, 1.4)],
    # a copper wire drawn tight about its insulator and nipped (its own; before it, a lead's knot)
    "item.wire_coil.tie": [("minecraft:entity.leash_knot.place", 1.0, 1.0)],
    # cutters' jaws biting and meeting (its own; before it, a lead's untying)
    "item.wire_coil.snip": [("minecraft:entity.leash_knot.break", 0.8, 1.3)],
    # small wheels and a light, dry frame, round and round while it is pushed (its own; client.HandTruckSounds; before it, silence)
    "entity.hand_truck.roll": [("minecraft:entity.minecart.riding", 0.3, 1.6)],
}
