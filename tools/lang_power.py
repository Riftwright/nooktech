"""Power's texts - poles, wires, batteries, generators, the zipline - and the sounds that came after gen_lang.py's and
lang_steel.py's, kept beside gen_lang.py's own and merged into its table (its merge_extra_lang): each key with its eight,
en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br; each sound with its subtitle, as gen_lang.py's SOUNDS."""

T = {
    # ---- the sounds' subtitles (SOUNDS), worded as gen_lang.py's are
    "subtitles.nooktech.block.loading_arm.pick": ("Loading Arm grabs", "ローディングアームがつかむ", "装料机械臂：抓取", "裝料機械臂抓取",
                                                  "로딩 암이 집음", "Brazo cargador agarra", "Загрузочная рука хватает", "Braço Carregador agarra"),
    "subtitles.nooktech.block.loading_arm.drop": ("Loading Arm drops it in", "ローディングアームが投入する", "装料机械臂：投入", "裝料機械臂投入",
                                                  "로딩 암이 투입함", "Brazo cargador deposita la carga", "Загрузочная рука опускает груз",
                                                  "Braço Carregador deposita a carga"),
    "subtitles.nooktech.block.machine.wrench_set": ("Wrench clicks a setting over", "レンチで設定が切り替わる", "扳手：切换设置", "扳手切換設定",
                                                    "렌치로 설정이 바뀜", "Llave inglesa cambia un ajuste", "Гаечный ключ переключает настройку",
                                                    "Chave Inglesa troca um ajuste"),
    "subtitles.nooktech.block.shaft.shift": ("Gears shift", "ギアが切り替わる", "齿轮：切换", "齒輪切換", "기어가 바뀜", "Engranajes se desplazan",
                                             "Шестерни переключаются", "Engrenagens se deslocam"),
    "subtitles.nooktech.block.brick_furnace.formed": ("Brick furnace door shuts", "レンガ炉の扉が閉まる", "砖炉炉门：关上", "磚爐爐門關上", "벽돌 노의 문이 닫힘",
                                                      "Puerta del horno de ladrillo se cierra", "Дверца кирпичной печи захлопывается", "Porta do forno de tijolos se fecha"),
    "subtitles.nooktech.block.brick_furnace.unformed": ("Brick furnace door opens", "レンガ炉の扉が開く", "砖炉炉门：打开", "磚爐爐門打開", "벽돌 노의 문이 열림",
                                                        "Puerta del horno de ladrillo se abre", "Дверца кирпичной печи открывается", "Porta do forno de tijolos se abre"),
    # (the add-on's name in full: "Blast Furnace" alone is vanilla's, 溶鉱炉, and gen_lang.py's check_names holds every
    # language to vanilla's name for it)
    "subtitles.nooktech.block.blast_furnace.tap": ("Industrial Blast Furnace is tapped", "高炉から出銑する", "炼铁高炉：出铁", "煉鐵高爐出鐵",
                                                   "제철 고로에서 출선함", "Alto horno siderúrgico hace la colada", "Доменная печь выпускает чугун",
                                                   "Alto-Forno Siderúrgico faz o vazamento"),
    "subtitles.nooktech.block.converter.done": ("Converter finishes a blow", "転炉の吹錬が終わる", "转炉：吹炼结束", "轉爐吹煉結束",
                                                "전로의 취련이 끝남", "Convertidor termina un soplado", "Конвертер заканчивает продувку",
                                                "Conversor termina um sopro"),
    "subtitles.nooktech.block.arc_furnace.done": ("Arc Furnace finishes a melt", "電気アーク炉の溶解が終わる", "电弧炉：熔炼结束",
                                                  "電弧爐熔煉結束", "전기 아크로의 용해가 끝남", "Horno de arco termina una fusión",
                                                  "Дуговая печь заканчивает плавку", "Forno a Arco termina uma fusão"),
    "subtitles.nooktech.block.coke_oven.run": ("Coke Oven smoulders", "コークス炉がくすぶる", "炼焦炉：闷烧", "煉焦爐悶燒", "코크스로가 연기를 내며 탐",
                                               "Horno de coque arde sin llama", "Коксовая печь тлеет", "Forno de Coque arde sem chama"),
    "subtitles.nooktech.entity.zipline_trolley.unhook": ("Zipline Handle unhooks", "ジップラインハンドルが外れる", "滑索把手：脱钩", "滑索握把脫鉤",
                                                         "집라인 손잡이가 빠짐", "Asa de tirolina se desengancha", "Ручка зиплайна отцепляется",
                                                         "Alça de Tirolesa desengancha"),
    # (not "catches", 引っかかる nor 걸리다: those are its hooking on, gen_lang.py's)
    "subtitles.nooktech.entity.zipline_trolley.blocked": ("Zipline Handle jams", "ジップラインハンドルがつかえる", "滑索把手：卡住", "滑索握把卡住",
                                                          "집라인 손잡이가 덜컥 멈춤", "Asa de tirolina se atasca", "Ручка зиплайна застревает",
                                                          "Alça de Tirolesa emperra"),

    # ---- a Utility Pole in Jade: its line counted in poles as they stand (a column one), with what the line gives out
    # (gui.nooktech.utility_pole.line, gen_lang.py's, when it gives nothing)
    "gui.nooktech.utility_pole.line_carrying": ("On a line of %s poles, carrying %s FE/t", "電柱%s本の送電線・%s FE/t 送電中",
                                                "所在线路共 %s 根电线杆，输送 %s FE/t", "所在線路共 %s 根電線桿，輸送 %s FE/t",
                                                "전신주 %s개가 이어진 선로 · %s FE/t 송전 중", "En una línea de %s postes, que lleva %s FE/t",
                                                "В линии опор: %s, по ней идёт %s FE/t", "Numa linha de %s postes, levando %s FE/t"),

    # ---- a speed gear's and an electrode's tooltip (client.UpgradeTooltips) and the JEI upgrades page (UpgradeCategory)
    # put after a line that gives a pace and a power: what one job (a crushing, an electrolysis) costs, power over pace
    # under an add-on item's name while Shift is not held: its hint, or a speed gear's other uses, come with Shift
    # (client.TecHintTooltips#shiftLine; the user, 2026-11-26: 「Shiftで表示 みたいな一行は流石に要るでしょ」)
    "tooltip.nooktech.shift_hint": ("Shift: show details", "Shiftで説明を表示", "按住 Shift 显示说明", "按住 Shift 顯示說明",
                                    "Shift: 설명 보기", "Shift: ver detalles", "Shift: подробнее", "Shift: ver detalhes"),
    "tooltip.nooktech.per_job": (" (x%s a job)", "（1回あたり ×%s）", "（每次 ×%s）", "（每次 ×%s）", " (1회당 ×%s)", " (x%s por trabajo)",
                                 " (×%s за операцию)", " (x%s por trabalho)"),
    # the Graphite Electrode's other use: the Arc Furnace wears it a point a melt (ArcFurnaceBlockEntity#consume)
    "tooltip.nooktech.electrode.arc": ("In an Arc Furnace: a point of life per Steel Ingot",
                                       "電気アーク炉に入れると：鋼鉄インゴット1個ごとに寿命が1減る", "装入电弧炉后：每炼一块钢锭寿命减 1",
                                       "裝入電弧爐後：每煉一塊鋼錠壽命減 1", "전기 아크로에서: 강철 주괴 1개마다 수명 1 감소",
                                       "En un Horno de arco: un punto de vida por Lingote de acero",
                                       "В дуговой печи: единица ресурса на каждый стальной слиток",
                                       "Num Forno a Arco: um ponto de vida por Lingote de Aço"),

    # ---- JEI's information pages (compat.recipes.TecInfoPages)
    # on both generators, while machine upgrades are on: the gear slot the add-on gives them
    "jei.nooktech.info.gear_generator": (
        "With Nook Technology installed its screen has a gear slot: a speed gear makes it put out 2x to 16x the power, burning its fuel 2.1x to 20x as fast.",
        "Nook Technologyを入れると画面にギア枠が付きます。加速ギアを入れると発電量が2〜16倍になり、燃料は2.1〜20倍の速さで減ります。",
        "安装 Nook Technology 后，它的界面上有齿轮槽：装入加速齿轮后发电量为 2～16 倍，燃料消耗快 2.1～20 倍。",
        "安裝 Nook Technology 後，它的介面上有齒輪槽：裝入加速齒輪後發電量為 2～16 倍，燃料消耗快 2.1～20 倍。",
        "Nook Technology를 설치하면 화면에 기어 칸이 생깁니다. 가속 기어를 넣으면 발전량이 2~16배가 되고, 연료는 2.1~20배 빨리 줄어듭니다.",
        "Con Nook Technology instalado su pantalla tiene una casilla de engranaje: un engranaje acelerador le hace producir de 2 a 16 veces la energía, quemando su combustible de 2,1 a 20 veces más rápido.",
        "С Nook Technology на его экране есть ячейка шестерни: ускоряющая шестерня даёт в 2-16 раз больше энергии, а топливо сгорает в 2,1-20 раз быстрее.",
        "Com Nook Technology instalado sua tela tem um espaço de engrenagem: uma engrenagem aceleradora o faz produzir de 2 a 16 vezes a energia, queimando seu combustível de 2,1 a 20 vezes mais rápido.",
    ),
    # the Motor's gear, a page of its own shown only while machine upgrades are on (its other page, jei.nooktech.info.motor,
    # says the rest)
    "jei.nooktech.info.motor_gear": (
        "A speed gear in its fitting turns the Motor 1.5x, 2x, 3x or 4x as fast (gold, diamond, netherite, velarium) - and every machine and Conveyor Belt it drives with it - drawing 1.7x, 2.4x, 3.9x or 5.6x the power, idling too: 30 rpm bare, up to 120.",
        "加速ギアを入れるとモーターは1.5・2・3・4倍（金・ダイヤモンド・ネザライト・ヴェラリウム）の速さで回り、つないだ機械やベルトコンベアも同じだけ速くなります。電力は待機中も1.7・2.4・3.9・5.6倍かかります。回転数は素のモーターで30 rpm、最大120 rpmです。",
        "装入加速齿轮（金、钻石、下界合金、维拉里姆）后，电动机以 1.5、2、3 或 4 倍的速度转动，所带动的机器和传送带也同样加快，耗电为 1.7、2.4、3.9 或 5.6 倍，待机时也一样。转速：无齿轮 30 rpm，最高 120 rpm。",
        "裝入加速齒輪（金、鑽石、獄髓、維拉里姆）後，馬達以 1.5、2、3 或 4 倍的速度轉動，所帶動的機器和輸送帶也同樣加快，耗電為 1.7、2.4、3.9 或 5.6 倍，待機時也一樣。轉速：無齒輪 30 rpm，最高 120 rpm。",
        "가속 기어(금·다이아몬드·네더라이트·벨라리움)를 넣으면 모터가 1.5·2·3·4배 빠르게 돌고, 연결된 기계와 컨베이어 벨트도 그만큼 빨라집니다. 전력은 대기 중에도 1.7·2.4·3.9·5.6배 듭니다. 회전수는 기본 30 rpm, 최대 120 rpm입니다.",
        "Un engranaje acelerador en su hueco hace girar el Motor 1,5, 2, 3 o 4 veces más rápido (oro, diamante, netherita, velario) - y con él cada máquina y Cinta transportadora que mueve - gastando 1,7, 2,4, 3,9 o 5,6 veces la energía, también en reposo: 30 rpm sin engranaje, hasta 120.",
        "Ускоряющая шестерня в гнезде (золотая, алмазная, незеритовая, велариевая) разгоняет мотор в 1,5, 2, 3 или 4 раза — а с ним и все машины и конвейерные ленты, которые он двигает, — при расходе энергии в 1,7, 2,4, 3,9 или 5,6 раза больше, и в простое тоже: 30 rpm без шестерни, до 120.",
        "Uma engrenagem aceleradora no encaixe faz o Motor girar 1,5, 2, 3 ou 4 vezes mais rápido (ouro, diamante, netherita, velário) - e com ele cada máquina e Esteira Transportadora que move - gastando 1,7, 2,4, 3,9 ou 5,6 vezes a energia, também em repouso: 30 rpm sem engrenagem, até 120.",
    ),
}

# Each sound of these (dev.nooktech.registry.TecSounds) and what it plays, as gen_lang.py's SOUNDS: vanilla's sounds by their
# events, at a volume and pitch of their own. A pitch given where it is played multiplies the one here.
SOUNDS = {
    # the Loading Arm's gripper closing on what it takes off the belt: a piston drawing back, small and high
    "block.loading_arm.pick": [("minecraft:block.piston.contract", 0.12, 1.8)],
    # and letting it go into the machine: a bundle taking an item, low
    "block.loading_arm.drop": [("minecraft:item.bundle.insert", 0.3, 0.9)],
    # a Wrench turning a setting over (a Long Hopper's part, a gearbox's output, a battery's face): an iron latch's snap,
    # louder and lower than a part clicked into its fitting
    "block.machine.wrench_set": [("minecraft:block.iron_trapdoor.close", 0.6, 1.6)],
    # a Clutch or a Reversing Gear thrown: its gears sliding into mesh, or out
    "block.shaft.shift": [("minecraft:block.iron_trapdoor.close", 0.5, 1.5)],
    # a brick furnace standing whole, and broken while it is loaded: a heavy iron door shut, and swung open
    "block.brick_furnace.formed": [("minecraft:block.iron_door.close", 1.0, 0.55)],
    "block.brick_furnace.unformed": [("minecraft:block.iron_door.open", 0.8, 0.6)],
    # a heat done: pig iron run out of the Industrial Blast Furnace's tap hole, hissing; the Converter's blow dying away;
    # the Arc Furnace's arc let go
    "block.blast_furnace.tap": [("minecraft:block.lava.extinguish", 0.35, 0.8)],
    "block.converter.done": [("minecraft:item.firecharge.use", 0.4, 0.7)],
    "block.arc_furnace.done": [("minecraft:block.respawn_anchor.deplete", 0.35, 1.4)],
    # the Coke Oven at work: coal smouldering shut in, a smoker's, low (the roar is the Blast Furnace's)
    "block.coke_oven.run": [("minecraft:block.smoker.smoke", 0.7, 0.7)],
    # a Zipline Handle let go of its cable: its hook slipping off, higher than the cable untied
    "entity.zipline_trolley.unhook": [("minecraft:block.chain.break", 0.6, 1.5)],
    # and brought up short by a block in its rider's way: its pulley's dull knock, an anvil landing, small and high
    "entity.zipline_trolley.blocked": [("minecraft:block.anvil.land", 0.15, 1.8)],
}
