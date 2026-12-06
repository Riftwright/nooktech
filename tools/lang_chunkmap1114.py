"""The texts of a chunk map's All on and All off, the Chunk Loader's and the Quarry's (the user, 2026-11-14: 「チャンク
ローダーのGUIに「全部オン」「全部オフ」のボタンが欲しいな」, the Quarry's alike), merged into tools/gen_lang.py's table as the
other lang_*.py are: the buttons' short words, beside them in the Settings tab, and on hover only what the machines'
buttons count as a machine, in a sentence (the user, 2026-11-25: words a button's own name says are said once).

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    # their names, beside them in the Settings tab (since 2026-11-14: 「調整タブに入れちゃえばよかったな」)
    "gui.nooktech.chunk_map.all_on": ("Choose all", "全部選ぶ", "全选", "全選", "전부 고르기", "Elegir todos", "Выбрать все", "Escolher todos"),
    "gui.nooktech.chunk_map.all_off": ("Let all go", "全部外す", "全部取消", "全部取消", "전부 해제", "Soltar todos", "Сбросить все", "Soltar todos"),
    "gui.nooktech.chunk_loader.machines": ("Only chunks with machines", "機械のあるチャンクだけ", "只选有机器的区块", "只選有機器的區塊",
                                           "기계가 있는 청크만", "Solo chunks con máquinas", "Только чанки с машинами", "Só chunks com máquinas"),
    # what counts, in a sentence: the fine print (a chest still to be rolled, a structure's own blocks) is the player
    # guide's (chunk.NaturalBlocks)
    "gui.nooktech.chunk_loader.machines.hint": (
        "Chooses only the chunks with a chest or machine a player set down",
        "プレイヤーが置いたチェストや機械のあるチャンクだけを選びます",
        "只选中有玩家放置的箱子或机器的区块",
        "只選中有玩家放置的儲物箱或機器的區塊",
        "플레이어가 놓은 상자나 기계가 있는 청크만 고릅니다",
        "Elige solo los chunks con un cofre o una máquina que haya puesto un jugador",
        "Выбирает только чанки, где игрок поставил сундук или машину",
        "Escolhe só os chunks com um baú ou máquina colocado por um jogador",
    ),
    # two lines at most in the Settings tab (Nookworks' ScreenTabs: 76 px; "All chunks without machines" took three in
    # English, Spanish and Portuguese - the self-review of 2026-11-15)
    "gui.nooktech.quarry.clear_of_machines": ("Chunks without machines", "機械のないチャンクを全部", "所有无机器的区块", "所有無機器的區塊",
                                              "기계가 없는 청크 전부", "Chunks sin máquinas", "Все чанки без машин", "Chunks sem máquinas"),
    "gui.nooktech.quarry.clear_of_machines.hint": (
        "Chooses every chunk without a chest or machine a player set down; the rest are let go",
        "プレイヤーが置いたチェストや機械のないチャンクを全部選び、残りは外します",
        "选中所有没有玩家放置的箱子或机器的区块，其余取消选择",
        "選中所有沒有玩家放置的儲物箱或機器的區塊，其餘取消選擇",
        "플레이어가 놓은 상자나 기계가 없는 청크를 모두 고르고, 나머지는 해제합니다",
        "Elige todos los chunks sin un cofre ni una máquina que haya puesto un jugador, y suelta los demás",
        "Выбирает все чанки без поставленных игроком сундуков и машин, а остальные сбрасывает",
        "Escolhe todos os chunks sem baú nem máquina colocados por um jogador, e solta os demais",
    ),
    # a speed gear's tooltip: the field it gives Nookworks' Planter, across by ahead (upgrade.PlanterGears; its pace and
    # power a plant are the machines' line's)
    "tooltip.nooktech.speed_gear.planter": (
        "In a Planter: a field of %s × %s", "植え付け機に入れると：植える範囲 %s×%s", "装入播种机：种植范围 %s×%s",
        "裝入播種機：種植範圍 %s×%s", "파종기에 넣으면: 심는 범위 %s×%s", "En una plantadora: un campo de %s × %s",
        "В сажалке: поле %s × %s", "Numa plantadeira: um campo de %s × %s"),
    "gui.nooktech.quarry.map_held": (
        "Its map is held while it digs: press Stop to change it", "掘っている間は選び直せません。変えるときは「停止」を押してください",
        "挖掘期间地图不能更改：要更改请按“停止”", "挖掘期間地圖不能更改：要更改請按「停止」", "파는 동안에는 다시 고를 수 없습니다. 바꾸려면 「정지」를 누르세요",
        "Mientras excava, su mapa no cambia: pulsa Detener para cambiarlo", "Пока он копает, карту не изменить: нажмите «Стоп», чтобы изменить",
        "Enquanto escava, o mapa não muda: aperte Parar para mudá-lo"),
}
