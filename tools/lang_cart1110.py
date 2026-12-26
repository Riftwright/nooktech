"""The texts of the Hand Truck (台車; dev.nooktech.cart) and of the add-on's blocks under Nookworks' carried blocks
(dev.nooktech.carry.TecCarry), merged into tools/gen_lang.py's table as the other lang_*.py are: the truck's name, its
hints, JEI page and Jade lines, what it says choosing and loading (why a block may not go is Nookworks' own words, for
any carrier, since its tools-trial e11ea6f0), and why a built furnace and a still under its tower stay put.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    "item.nooktech.hand_truck": ("Hand Truck", "台車", "手推车", "手推車", "핸드 트럭", "Carretilla de carga", "Ручная тележка", "Carrinho de Carga"),
    "entity.nooktech.hand_truck": ("Hand Truck", "台車", "手推车", "手推車", "핸드 트럭", "Carretilla de carga", "Ручная тележка", "Carrinho de Carga"),
    "entity.nooktech.hand_truck.with": ("%s on a Hand Truck", "台車に載った%s", "手推车上的%s", "手推車上的%s", "핸드 트럭에 실린 %s",
                                        "%s en una carretilla de carga", "%s на ручной тележке", "%s em um carrinho de carga"),
    "config.jade.plugin_nooktech.hand_truck": ("Hand Truck", "台車", "手推车", "手推車", "핸드 트럭", "Carretilla de carga", "Ручная тележка",
                                               "Carrinho de Carga"),

    # its hints: setting it down and pushing it, then loading
    "tooltip.nooktech.hint.hand_truck": (
        "Use it to push; to load, sneak-use a block beside it empty-handed, then use the truck",
        "使うと押します。素手でスニークして横のブロックを使い、台車を使うと載せます",
        "使用即推动；空手潜行使用旁边的方块，再使用手推车即可装载",
        "使用即推動；空手潛行使用旁邊的方塊，再使用手推車即可裝載",
        "사용하면 밉니다. 빈손으로 웅크려 옆 블록을 사용한 뒤 트럭을 사용하면 싣습니다",
        "Úsala para empujar; para cargar, usa agachado un bloque al lado con la mano vacía y luego la carretilla",
        "Используйте, чтобы толкать; для погрузки, присев, используйте блок рядом пустой рукой, затем тележку",
        "Use-o para empurrar; para carregar, use agachado um bloco ao lado de mão vazia e depois o carrinho",
    ),

    # Jade
    "gui.nooktech.hand_truck.use": (
        "Use: push · sneak-use a block beside it, empty-handed: choose it to load",
        "右クリック：押す・素手で横のブロックをスニーク＋右クリック：載せる物を選ぶ",
        "使用：推动 · 空手潜行使用旁边的方块：选择要装载的",
        "使用：推動 · 空手潛行使用旁邊的方塊：選擇要裝載的",
        "사용: 밀기 · 옆 블록을 빈손으로 웅크려 사용: 실을 것 선택",
        "Usar: empujar · usar agachado un bloque al lado, mano vacía: elegir qué cargar",
        "Использовать: толкать · присев, использовать блок рядом пустой рукой: выбрать груз",
        "Usar: empurrar · usar agachado um bloco ao lado, de mão vazia: escolher o que carregar"),
    "gui.nooktech.hand_truck.carrying": ("Carrying: %s", "積荷：%s", "装载：%s", "裝載：%s", "적재물: %s", "Lleva: %s", "Груз: %s", "Leva: %s"),

    # choosing and loading
    "message.nooktech.hand_truck.chosen": ("Chosen: use the hand truck to load it", "選びました：台車を使うと載せます",
                                           "已选择：使用手推车即可装上", "已選擇：使用手推車即可裝上", "선택했습니다: 핸드 트럭을 사용하면 싣습니다",
                                           "Elegido: usa la carretilla para cargarlo", "Выбрано: используйте тележку, чтобы погрузить",
                                           "Escolhido: use o carrinho para carregá-lo"),
    "message.nooktech.hand_truck.spot_chosen": ("Spot chosen: use the hand truck to set its load down", "降ろす場所を選びました：台車を使うと降ろします",
                                                "已选择位置：使用手推车即可卸下", "已選擇位置：使用手推車即可卸下",
                                                "내릴 자리를 골랐습니다: 핸드 트럭을 사용하면 내립니다",
                                                "Sitio elegido: usa la carretilla para descargar", "Место выбрано: используйте тележку, чтобы выгрузить",
                                                "Lugar escolhido: use o carrinho para descarregar"),
    "message.nooktech.hand_truck.vehicle_chosen": ("Chosen: use the hand truck to put its chest in", "選びました：台車を使うとチェストを積み込みます", "已选择：使用手推车即可把箱子装进去", "已選擇：使用手推車即可把儲物箱裝進去", "선택했습니다: 핸드 트럭을 사용하면 상자를 실어 넣습니다", "Elegido: usa la carretilla para meter el cofre", "Выбрано: используйте тележку, чтобы поставить сундук", "Escolhido: use o carrinho para colocar o baú"),
    "message.nooktech.hand_truck.stuck": ("The hand truck caught on something: you let go", "台車が引っかかったので手を放しました",
                                          "手推车被卡住了，你松开了手", "手推車被卡住了，你放開了手", "핸드 트럭이 걸려서 손을 놓았습니다",
                                          "La carretilla se enganchó: la has soltado", "Тележка за что-то зацепилась: вы её отпустили",
                                          "O carrinho enroscou em algo: você o soltou"),
    "message.nooktech.hand_truck.pushed": ("%s is pushing it", "%sが押しています", "%s正在推它", "%s正在推它", "%s 님이 밀고 있습니다",
                                           "%s la está empujando", "Её толкает %s", "%s está empurrando"),
    "message.nooktech.hand_truck.under": ("The hand truck stands on that", "台車がその上に乗っています", "手推车正停在它上面", "手推車正停在它上面",
                                          "핸드 트럭이 그 위에 있습니다", "La carretilla está encima de eso", "Тележка стоит на нём",
                                          "O carrinho está em cima disso"),
    # an empty truck parked a little too far from the block sneak-used (HandTrucks#justOutOfReach; the user, 2026-12-22)
    "message.nooktech.hand_truck.closer": (
        "Bring the hand truck closer",
        "台車をもっと近づけてください",
        "请把手推车再靠近一些",
        "請把手推車再靠近一些",
        "핸드 트럭을 더 가까이 대세요",
        "Acerca más la carretilla",
        "Подкатите тележку ближе",
        "Traga o carrinho mais para perto",
    ),
    # the add-on's blocks that stay put (dev.nooktech.carry.TecCarry): said to the rope's and the truck's users alike
    "message.nooktech.carry.furnace_built": ("Its furnace is built round it: it stays where it stands", "炉が組み上がっているので、ここから動かせません",
                                             "炉已围绕它建成，无法移动", "爐已圍繞它建成，無法移動", "용광로가 둘러 지어져 있어 옮길 수 없습니다",
                                             "Su horno está construido a su alrededor: se queda donde está", "Вокруг неё построена печь: её не сдвинуть",
                                             "Sua fornalha está construída ao redor: fica onde está"),
    "message.nooktech.carry.still_tower": ("Its tower stands on it: take the tower down first", "上に塔が立っています。先に塔を外してください",
                                           "它上面立着塔：请先拆下塔", "它上面立著塔：請先拆下塔", "위에 탑이 서 있습니다. 먼저 탑을 내리세요",
                                           "Su torre se apoya en él: desmonta primero la torre", "На нём стоит колонна: сначала разберите её",
                                           "Sua torre está sobre ele: desmonte a torre primeiro"),

    # its JEI page
    "jei.nooktech.info.hand_truck": (
        "A hand truck for moving a block with everything in it: a chest or a barrel full, a machine with its power, liquids "
        "and work. Use it on the ground to set it down. Use it to take hold of it: it rolls ahead of you, tilted back on its "
        "wheels, up a step as high as you walk up (a slab or a stair's step, not a whole block) and down; you cannot jump while pushing it. Use it again, or sneak, to let go. To load it, park it beside the block, sneak and use "
        "the block with an empty hand - a frame shows it chosen - then use the hand truck: the block goes onto its toe "
        "plate. To set the load down, choose the spot beside it the same way and use the truck; the load turns as the "
        "truck has turned. It takes what can be tied up with rope - whole blocks, chests, barrels, machines - but not "
        "slabs, stairs or fences, a built furnace or a ropeway's parts. A Large Battery goes whole, a Chunk Loader keeps the chunks chosen (letting them go on the way), a Data Bank its book. Hit it a few times to take it apart: its load is "
        "set down where it stood."
        " From a chest boat or chest minecart it takes just the chest: park it beside, sneak and use the boat or cart with an empty hand, then use the truck - the boat or cart is left a plain one. Choose a plain boat or minecart the same way to put the chest back in.",
        "ブロックを中身ごと運ぶ台車です。中身の入ったチェストや樽、電力・液体・作業途中の状態ごと機械も運べます。地面に使うと"
        "置けます。使うと手で押して運べ、車輪で後ろに傾いて前を転がり、ハーフブロックや階段の1段くらいの段差（歩いて上れる高さ）まで上り下りします。1ブロックの段差は上れず、押している間はジャンプできません。もう一度使うかスニークすると手を"
        "放します。載せるには、ブロックの横に台車を止め、素手でスニークしながらそのブロックを使い（選ぶと枠が出ます）、台車を"
        "使います。ブロックが荷台に載ります。降ろすときは、台車の横の場所を同じように選んで台車を使います。積荷は台車を回した"
        "分だけ向きが回ります。載せられるのはロープで縛れるもの（丸ごとのブロック、チェスト、樽、機械）で、ハーフブロック・"
        "階段・フェンス、組み上がった炉、ロープウェイの部品は載せられません。大型蓄電池は2ブロックごと、チャンクローダーは選んだチャンクを覚えたまま（運ぶ間は手放します）、データバンクは本ごと運べます。何度か叩くと台車を外せ、積荷はその場に降ろされます。"
        "チェスト付きのボートやトロッコからは、チェストだけを載せられます。横に止めて、素手でスニークしながらボートやトロッコを使い、台車を使うと、普通のボートやトロッコが残ります。普通のボートやトロッコを同じように選ぶと、チェストを積み込めます。",
        "连同里面的一切搬运方块的手推车：装满的箱子或木桶、带着电力、液体和工作进度的机器都行。对地面使用可放下。使用它即可握住："
        "它在你前方向后倾斜、靠轮子滚动，能上下台阶或楼梯一级那样走着就能上去的高度，一整格高的坎上不去，推着时也不能跳；再次使用或潜行即松手。装载时，把它停在方块旁，空手潜行使用该方块（出现框表示"
        "已选择），再使用手推车，方块就会装上托板。卸下时，用同样方法选择旁边的位置并使用手推车；货物会随手推车转向而转动。能装的是"
        "能用绳子捆住的东西——完整方块、箱子、木桶、机器——但不包括台阶、楼梯、栅栏、建成的炉子或索道部件。大型蓄电池整个装上，区块加载器记得所选的区块（搬运途中放开），数据库连同书一起搬运。击打几下即可拆下它，"
        "货物会放在原地。"
        "也能从带箱子的船或矿车上只装走箱子：把它停在旁边，空手潜行使用船或矿车，再使用手推车，船或矿车就变回普通的。用同样方法选中普通的船或矿车，就能把箱子装回去。",
        "連同裡面的一切搬運方塊的手推車：裝滿的儲物箱或木桶、帶著電力、液體和工作進度的機器都行。對地面使用可放下。使用它即可握住："
        "它在你前方向後傾斜、靠輪子滾動，能上下半磚或階梯一階那樣走著就能上去的高度，一整格高的坎上不去，推著時也不能跳；再次使用或潛行即放手。裝載時，把它停在方塊旁，空手潛行使用該方塊（出現框表示"
        "已選擇），再使用手推車，方塊就會裝上托板。卸下時，用同樣方法選擇旁邊的位置並使用手推車；貨物會隨手推車轉向而轉動。能裝的是"
        "能用繩子綁住的東西——完整方塊、儲物箱、木桶、機器——但不包括半磚、階梯、柵欄、建成的爐子或索道零件。大型蓄電池整個裝上，區塊載入器記得所選的區塊（搬運途中放開），資料庫連同書一起搬運。擊打幾下即可拆下它，"
        "貨物會放在原地。"
        "也能從帶儲物箱的船或礦車上只裝走儲物箱：把它停在旁邊，空手潛行使用船或礦車，再使用手推車，船或礦車就變回普通的。用同樣方法選中普通的船或礦車，就能把儲物箱裝回去。",
        "블록을 안에 든 것째로 옮기는 핸드 트럭입니다. 가득 찬 상자나 통, 전력·액체·작업 상태째로 기계도 옮길 수 있습니다. 땅에 "
        "사용하면 내려놓습니다. 사용하면 손잡이를 잡습니다: 바퀴로 뒤로 기울어진 채 앞에서 굴러가며, 반 블록이나 계단 한 단처럼 걸어서 오를 수 있는 높이의 단차까지 오르내립니다. 한 블록 높이의 단차는 오르지 못하고, 미는 동안에는 점프할 수 없습니다. 다시 "
        "사용하거나 웅크리면 손을 놓습니다. 실으려면 블록 옆에 세우고 빈손으로 웅크린 채 그 블록을 사용한 뒤(선택하면 테두리가 "
        "나타납니다) 트럭을 사용합니다. 블록이 받침판에 실립니다. 내릴 때는 옆의 자리를 같은 방법으로 골라 트럭을 사용합니다. "
        "짐은 트럭을 돌린 만큼 방향이 돌아갑니다. 밧줄로 묶을 수 있는 것(온전한 블록, 상자, 통, 기계)을 실을 수 있으며, 반 블록·"
        "계단·울타리, 완성된 용광로, 로프웨이 부품은 실을 수 없습니다. 대형 축전지는 통째로, 청크 로더는 고른 청크를 기억한 채로(옮기는 동안은 놓습니다), 데이터 뱅크는 책째 옮길 수 있습니다. 몇 번 때리면 해체되고, 짐은 그 자리에 내려집니다."
        " 상자가 실린 보트나 광산 수레에서는 상자만 실을 수 있습니다. 옆에 세우고 빈손으로 웅크린 채 보트나 광산 수레를 사용한 뒤 트럭을 사용하면 보통 보트나 광산 수레가 남습니다. 보통 보트나 광산 수레를 같은 방법으로 고르면 상자를 다시 실어 넣습니다.",
        "Una carretilla para mover un bloque con todo lo que tiene dentro: un cofre o un barril lleno, una máquina con su "
        "energía, sus líquidos y su trabajo. Úsala en el suelo para dejarla. Úsala para agarrarla: rueda delante de ti, "
        "inclinada hacia atrás sobre sus ruedas, sube y baja un escalón tan alto como los que subes andando (una losa o un peldaño, no un bloque entero), y mientras la empujas no puedes saltar; úsala otra vez o agáchate para soltarla. Para "
        "cargarla, déjala junto al bloque, agáchate y usa el bloque con la mano vacía (un marco muestra que está elegido) y "
        "luego usa la carretilla: el bloque sube a su pala. Para descargar, elige igual el sitio a su lado y usa la "
        "carretilla; la carga gira lo que haya girado la carretilla. Lleva lo que se puede atar con cuerda (bloques enteros, "
        "cofres, barriles, máquinas), pero no losas, escaleras ni vallas, un horno construido ni las piezas de un teleférico. "
        "Una Batería grande va entera, un Cargador de chunks recuerda los chunks elegidos (los suelta durante el viaje) y un Banco de datos va con su libro. Golpéala unas veces para desmontarla: su carga se deja donde estaba."
        " De una barca o una vagoneta con cofre se lleva solo el cofre: déjala al lado, usa agachado la barca o la vagoneta con la mano vacía y luego la carretilla; queda una barca o una vagoneta normal. Elige igual una barca o una vagoneta normal para volver a meter el cofre.",
        "Тележка, чтобы перевозить блок со всем содержимым: полный сундук или бочку, механизм с его энергией, жидкостями и "
        "работой. Используйте на земле, чтобы поставить. Используйте, чтобы взяться: она катится перед вами, откинувшись "
        "назад на колёсах, поднимаясь и спускаясь на ступеньку не выше той, на которую вы заходите шагом (плита или ступень лестницы, не целый блок), а пока вы её толкаете, прыгать нельзя; используйте ещё раз или присядьте, чтобы отпустить. Чтобы "
        "погрузить, поставьте её рядом с блоком, присев, используйте блок пустой рукой (рамка покажет выбор), затем "
        "используйте тележку: блок встанет на её лопату. Чтобы выгрузить, так же выберите место рядом и используйте тележку; "
        "груз поворачивается вместе с тележкой. Она берёт то, что можно обвязать верёвкой: целые блоки, сундуки, бочки, "
        "механизмы, но не плиты, ступеньки, заборы, построенную печь или части канатной дороги. Большой аккумулятор едет целиком, Загрузчик чанков помнит выбранные чанки (в пути отпускает их), а Банк данных — вместе с книгой. Ударьте её несколько раз, "
        "чтобы разобрать: груз останется на месте."
        " С грузовой лодки или вагонетки она снимает только сундук: поставьте её рядом, присев, используйте лодку или вагонетку пустой рукой, затем тележку — останется обычная лодка или вагонетка. Так же выберите обычную лодку или вагонетку, чтобы поставить сундук обратно.",
        "Um carrinho para mover um bloco com tudo o que tem dentro: um baú ou barril cheio, uma máquina com sua energia, "
        "seus líquidos e seu trabalho. Use no chão para colocá-lo. Use-o para segurá-lo: ele rola à sua frente, inclinado "
        "para trás sobre as rodas, subindo e descendo um degrau da altura que você sobe andando (uma laje ou um degrau de escada, não um bloco inteiro), e enquanto o empurra você não pode pular; use de novo ou agache para soltar. Para carregar, pare-o ao "
        "lado do bloco, agache e use o bloco de mão vazia (uma moldura mostra que foi escolhido) e depois use o carrinho: o "
        "bloco vai para a sua base. Para descarregar, escolha do mesmo jeito o lugar ao lado e use o carrinho; a carga gira "
        "o quanto o carrinho girou. Leva o que pode ser amarrado com corda (blocos inteiros, baús, barris, máquinas), mas "
        "não lajes, escadas, cercas, uma fornalha construída ou peças de teleférico. Uma Bateria Grande vai inteira, um Carregador de Chunks lembra os chunks escolhidos (soltando-os no caminho) e um Banco de Dados vai com seu livro. Bata nele algumas vezes para desmontá-lo: "
        "a carga fica onde estava."
        " De um bote ou carrinho de mina com baú ele leva só o baú: pare-o ao lado, use agachado o bote ou carrinho de mina de mão vazia e depois o Carrinho de Carga; fica um bote ou carrinho de mina comum. Escolha do mesmo jeito um bote ou carrinho de mina comum para pôr o baú de volta."),
}
