"""The machine screens' texts - status lines, gauges' and slots' hovers - kept beside gen_lang.py's own and merged into its
table (its merge_extra_lang): each key with its eight, en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br."""

T = {
    # a battery's charge on hover (its gauge, its Jade line): how long until it is full, or empty, at the rate it takes in
    # or gives out now; the time as machine.TecText#duration writes it, in the time keys below
    "gui.nooktech.battery.full_in": ("Full in %s", "満充電まで %s", "%s 后充满", "%s 後充滿", "완충까지 %s", "Llena en %s",
                                     "Зарядится через %s", "Cheia em %s"),
    "gui.nooktech.battery.empty_in": ("Empty in %s", "空になるまで %s", "%s 后耗尽", "%s 後耗盡", "방전까지 %s", "Vacía en %s",
                                      "Разрядится через %s", "Vazia em %s"),
    # a wait in its two largest units (machine.TecText#duration): seconds alone under a minute, then minutes and seconds,
    # then hours and minutes - the second figure always two digits (05), so a line counting down holds its width; the
    # larger figure first in every language
    # a figure with a fraction in it, as each language writes one (machine.TecText#decimal): its whole part, then its
    # fraction - 0.5, 0,5 in Spanish, Russian and Portuguese (the r25 check of 2026-11-28, from Nookworks' r25, whose
    # nookworks.decimal is the same; the add-on's own key until its Nookworks floor has that one)
    # the mark between a figure's thousands (machine.TecText#number): 4,000; 4.000 in Spanish and Portuguese, 4 000 in
    # Russian, as this table's own figures are written in each (the user, 2026-11-28, to marking them so in both mods)
    "nooktech.thousands": (",", ",", ",", ",", ",", ".", " ", "."),
    "nooktech.decimal": ("%s.%s", "%s.%s", "%s.%s", "%s.%s", "%s.%s", "%s,%s", "%s,%s", "%s,%s"),
    "gui.nooktech.time.s": ("%ss", "%s秒", "%s秒", "%s秒", "%s초", "%s s", "%s с", "%s s"),
    "gui.nooktech.time.ms": ("%sm %ss", "%s分%s秒", "%s分%s秒", "%s分%s秒", "%s분 %s초", "%s min %s s", "%s мин %s с",
                             "%s min %s s"),
    "gui.nooktech.time.hm": ("%sh %sm", "%s時間%s分", "%s小时%s分", "%s小時%s分", "%s시간 %s분", "%s h %s min", "%s ч %s мин",
                             "%s h %s min"),
    # the Motor screen's draw line (gui.nooktech.motor.draw, short to fit its bay) said in full on hover: the FE a tick for
    # each machine it turns that has work, and turning on its own
    "gui.nooktech.motor.draw.tip": (
        "Draws %s FE/t for each machine it turns that has work, %s FE/t turning idle",
        "仕事のある機械1台につき %s FE/t、空回りで %s FE/t を使います",
        "每带动一台有工作的机器耗电 %s FE/t，空转时耗电 %s FE/t",
        "每帶動一台有工作的機器耗電 %s FE/t，空轉時耗電 %s FE/t",
        "작업 중인 기계 1대마다 %s FE/t, 공회전할 때 %s FE/t를 씁니다",
        "Gasta %s FE/t por cada máquina con trabajo que mueve y %s FE/t girando en vacío",
        "Тратит %s FE/t на каждую машину с работой, которую вращает, и %s FE/t на холостом ходу",
        "Gasta %s FE/t por máquina com trabalho que move e %s FE/t girando ocioso",
    ),
    # the Desulfurizer running (machine.TecLayout#runningKey): its Generator burning coal under it - a status line, so it
    # fits the screen's room in ja, zh and ko; and on its arrow, in place of a job's percent it has not, its chance a coal
    # (DesulfurizerBlockEntity.COAL_PER_DUST), worded as its idle line's detail
    "gui.nooktech.status.desulfurizer.running": (
        "Scrubbing the Generator's coal smoke",
        "発電機の石炭の煙を脱硫しています",
        "正在为发电机的煤烟脱硫",
        "正在為發電機的煤煙脫硫",
        "발전기의 석탄 연기를 탈황하는 중",
        "Depurando el humo de carbón del Generador",
        "Очищает угольный дым генератора",
        "Depurando a fumaça de carvão do Gerador",
    ),
    "gui.nooktech.desulfurizer.chance": (
        "Each coal the Generator burns has a 1 in %s chance of giving Sulfur Dust",
        "発電機が石炭を1個燃やすごとに、%s分の1の確率で硫黄の粉が出ます",
        "发电机每烧 1 块煤，有 1/%s 的几率产出硫黄粉",
        "發電機每燒 1 塊煤，有 1/%s 的機率產出硫磺粉",
        "발전기가 석탄 1개를 태울 때마다 %s분의 1 확률로 유황 가루가 나옵니다",
        "Cada carbón que quema el Generador tiene una probabilidad entre %s de dar Polvo de azufre",
        "Каждый уголь, сожжённый генератором, с вероятностью один к %s даёт серную пыль",
        "Cada carvão que o Gerador queima tem uma chance em %s de dar Pó de Enxofre",
    ),
    # where a multiblock is not built whole, under its "Structure incomplete" on hover (machine.TecStatus#unbuilt, shown
    # by client.TecMachineScreen#statusDetail): a brick furnace's first missing brick - x, y, z, then how many of its
    # bricks are laid of how many - or the first thing in its hollow; a Tar Still's tower, the columns it takes and those
    # standing (TarStillBlockEntity.COLUMNS)
    "gui.nooktech.status.not_formed.detail.brick": (
        "Missing a Nether Brick at %s, %s, %s (%s of %s laid)",
        "%s, %s, %s にネザーレンガが足りません（%s/%s個）",
        "%s, %s, %s 处缺少下界砖块（已砌 %s/%s 块）",
        "%s, %s, %s 處缺少地獄磚（已砌 %s/%s 塊）",
        "%s, %s, %s에 네더 벽돌이 없습니다(%s/%s개 쌓음)",
        "Falta un ladrillo del Nether en %s, %s, %s (%s de %s puestos)",
        "Не хватает незерского кирпича в %s, %s, %s (уложено %s из %s)",
        "Falta um tijolo do Nether em %s, %s, %s (%s de %s assentados)",
    ),
    "gui.nooktech.status.not_formed.detail.open": (
        "Something is in the way at %s, %s, %s: the inside must be empty",
        "%s, %s, %s に物があります（内側は空けておきます）",
        "%s, %s, %s 处有东西挡着：内部必须留空",
        "%s, %s, %s 處有東西擋著：內部必須留空",
        "%s, %s, %s에 무언가가 있습니다: 안쪽은 비워 두어야 합니다",
        "Algo estorba en %s, %s, %s: el interior debe quedar vacío",
        "В %s, %s, %s что-то мешает: внутри должно быть пусто",
        "Algo está no caminho em %s, %s, %s: o interior deve ficar vazio",
    ),
    "gui.nooktech.status.not_formed.detail.tower": (
        "Needs %s Distillation Columns and a Condenser stacked on it (columns in place: %s)",
        "上に蒸留塔%s段と冷却器が必要です（いま%s段）",
        "上方需要叠放 %s 节蒸馏塔和一台冷凝器（现有 %s 节）",
        "上方需要疊放 %s 節蒸餾塔和一台冷凝器（現有 %s 節）",
        "위에 증류탑 %s단과 응축기를 쌓아야 합니다(지금 %s단)",
        "Necesita %s Columnas de destilación y un Condensador apilados encima (columnas puestas: %s)",
        "Нужно поставить на него дистилляционные колонны (%s шт.) и конденсатор (колонн сейчас: %s)",
        "Precisa de %s Colunas de Destilação e um Condensador empilhados em cima (colunas no lugar: %s)",
    ),
    # the Block Placer's window onto the space in front of it, on hover while the glass is bare (client.TecMachineScreen#seen:
    # with a block in the way, that block's name and its status line's words); and on its arrow, in place of a job's
    # percent it has not, how many blocks a second it sets at most (20 / its INTERVAL) and what a block takes, worded as
    # its JEI page's "20 FE a block"
    "gui.nooktech.block_placer.window": (
        "Where it sets its blocks",
        "ブロックを設置する場所",
        "放置方块的位置",
        "放置方塊的位置",
        "블록을 설치할 자리",
        "Donde coloca los bloques",
        "Куда ставит блоки",
        "Onde coloca os blocos",
    ),
    "gui.nooktech.block_placer.pace": (
        "Up to %s blocks a second, %s FE a block",
        "毎秒最大%s個、1ブロックにつき%s FE",
        "每秒最多放置 %s 个，每个方块 %s FE",
        "每秒最多放置 %s 個，每個方塊 %s FE",
        "초당 최대 %s개, 블록 하나에 %s FE",
        "Hasta %s bloques por segundo, %s FE por bloque",
        "До %s блоков в секунду, %s FE за блок",
        "Até %s blocos por segundo, %s FE por bloco",
    ),
}
