"""The powered machines' texts - the Fishing Machine, the Quarry, the Chunk Loader and the rest - kept beside gen_lang.py's own
and merged into its table (its merge_extra_lang): each key with its eight, en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru,
pt_br."""

T = {
    # the Fishing Machine: whether the water behind it is open, as a bobber judges it, so treasure is in its catch (its
    # arrow's hover and Jade lines: fishing.FishingMachineBlockEntity#inOpenWater) - the five by five runs from its line's
    # row outward, 2 to 6 blocks behind it, its line's layer and the one under it water, the two over it air
    "gui.nooktech.fishing.open_water": (
        "Open water: treasure can be caught",
        "開けた水域：お宝も釣れます",
        "开阔水域：可以钓到宝藏",
        "開闊水域：可以釣到寶藏",
        "트인 물: 보물도 낚임",
        "Aguas abiertas: se pueden pescar tesoros",
        "Открытая вода: ловятся и сокровища",
        "Águas abertas: dá para pescar tesouros",
    ),
    "gui.nooktech.fishing.not_open_water": (
        "Not open water: no treasure - it needs water 5×5 and two deep, 2 to 6 blocks behind it, with air over it",
        "開けた水域ではありません：お宝は釣れません（背後2〜6ブロックに、深さ2の5×5の水とその上の空間が必要）",
        "非开阔水域：钓不到宝藏（背后 2～6 格处需要两格深的 5×5 水域，上方留空）",
        "非開闊水域：釣不到寶藏（背後 2～6 格處需要兩格深的 5×5 水域，上方留空）",
        "트인 물이 아님: 보물이 낚이지 않음(뒤쪽 2~6칸에 깊이 2칸의 5×5 물과 그 위의 빈 공간이 필요)",
        "No son aguas abiertas: sin tesoros; necesita agua de 5×5 y dos bloques de hondo, entre 2 y 6 bloques detrás, con aire encima",
        "Не открытая вода: сокровищ не будет — нужна вода 5×5 глубиной в два блока, в 2–6 блоках позади, с воздухом над ней",
        "Não são águas abertas: sem tesouros; precisa de água 5×5 com dois blocos de fundo, de 2 a 6 blocos atrás, com ar por cima",
    ),
    # the same in Jade, as two short lines: Jade does not wrap a line, and the whole sentence (the arrow's hover above,
    # which wraps) stretched its box across the screen - in Spanish, Russian and Portuguese at GUI scale 3, the width of it
    "gui.nooktech.fishing.not_open_water.jade": (
        "Not open water: no treasure",
        "開けた水域ではありません：お宝は釣れません",
        "非开阔水域：钓不到宝藏",
        "非開闊水域：釣不到寶藏",
        "트인 물이 아님: 보물이 낚이지 않음",
        "No son aguas abiertas: sin tesoros",
        "Не открытая вода: сокровищ не будет",
        "Não são águas abertas: sem tesouros",
    ),
    # its rod's wear: what is left of it, of its whole
    "gui.nooktech.fishing.rod": ("Rod: %s / %s", "釣竿の耐久：%s / %s", "鱼竿耐久：%s / %s", "釣竿耐久：%s / %s", "낚싯대 내구도: %s / %s",
                                 "Caña: %s / %s", "Удочка: %s / %s", "Vara: %s / %s"),
    # the Quarry with its chunks let go, kept waiting ten seconds on power or room (quarry.QuarryBlockEntity#letGoLine):
    # under its status in Jade and on its screen's status hover, what takes them again - the power for a second's digging
    # (with "No power" over a gauge that has power in it, this says why), or room for what it digs
    "gui.nooktech.quarry.let_go.power": (
        "Chunks let go until it has %s FE",
        "チャンク解放中：%s FEたまると再開",
        "区块已释放：存够 %s FE 后继续",
        "區塊已釋放：存夠 %s FE 後繼續",
        "청크 해제 중: %s FE가 모이면 재개",
        "Chunks soltados hasta tener %s FE",
        "Чанки отпущены, пока не накопит %s FE",
        "Chunks soltos até ter %s FE",
    ),
    "gui.nooktech.quarry.let_go.room": (
        "Chunks let go until there is room for what it digs",
        "チャンク解放中：置き場に空きができると再開",
        "区块已释放：有地方放挖到的东西后继续",
        "區塊已釋放：有地方放挖到的東西後繼續",
        "청크 해제 중: 판 것을 둘 곳이 생기면 재개",
        "Chunks soltados hasta que haya sitio para lo que excava",
        "Чанки отпущены, пока не найдётся место для выкопанного",
        "Chunks soltos até haver espaço para o que escava",
    ),
    # the Quarry in Jade: the blocks of this job it has left standing because its owner may not break them - a claim's
    # corner, spawn protection, a Storage Barrel too full to break (quarry.QuarryBlockEntity#clear); counted, not
    # pluralised, so one reads as well as many
    "gui.nooktech.quarry.protected_left": (
        "Protected blocks left standing: %s",
        "掘らずに残した保護ブロック：%s個",
        "未挖的受保护方块：%s 个",
        "未挖的受保護方塊：%s 個",
        "파지 않고 남긴 보호된 블록: %s개",
        "Bloques protegidos dejados en pie: %s",
        "Оставлено защищённых блоков: %s",
        "Blocos protegidos deixados de pé: %s",
    ),
    # ---- under "Done", on a quarry's screen and in Jade (quarry.QuarryBlockEntity#stillHolds; the user, 2026-12-22: it said Done over
    # 584 dirt it never gave up): what it dug and still holds
    "gui.nooktech.quarry.still_holds": (
        "It still holds %s items it could not hand on: give it somewhere with room, below or beside it",
        "出せなかった物をまだ%s個持っています。下か横に、空きのある出力先を置いてください",
        "还留有 %s 个送不出去的物品：请在下方或旁边放上有空位的输出目标",
        "還留有 %s 個送不出去的物品：請在下方或旁邊放上有空位的輸出目標",
        "내보내지 못한 것을 아직 %s개 가지고 있습니다. 아래나 옆에 빈자리가 있는 출력처를 놓으세요",
        "Aún guarda %s objetos que no pudo entregar: ponle debajo o al lado un destino con sitio",
        "Всё ещё держит предметов, которые некуда отдать: %s. Поставьте под ним или рядом то, где есть место",
        "Ainda guarda %s itens que não pôde entregar: ponha embaixo ou ao lado um destino com espaço",
    ),
}
