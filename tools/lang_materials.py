"""0.3.0's materials' texts (DECISIONS, "0.3.0's content"): what Nookworks' Crusher and Compressor make of the steelworks'
things, and steel quenched in brine. Merged into gen_lang.py's table (its merge_extra_lang): each key with its eight,
en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br."""

T = {
    # ---- items and the block
    "item.nooktech.slag_powder": ("Slag Powder", "スラグの粉", "炉渣粉", "爐渣粉", "슬래그 가루", "Polvo de escoria", "Шлаковый порошок",
                                  "Pó de Escória"),
    "item.nooktech.coke_breeze": ("Coke Breeze", "粉コークス", "焦粉", "焦粉", "분코크스", "Cisco de coque", "Коксовая мелочь", "Moinha de Coque"),
    "item.nooktech.coal_dust": ("Coal Dust", "石炭の粉", "煤粉", "煤粉", "석탄 가루", "Polvo de carbón", "Угольная пыль", "Pó de Carvão"),
    "item.nooktech.iron_pellets": ("Iron Pellets", "鉄ペレット", "铁球团", "鐵球團", "철 펠릿", "Pellets de hierro", "Железорудные окатыши",
                                   "Pelotas de Ferro"),
    "item.nooktech.briquette": ("Briquette", "練炭", "煤球", "煤球", "연탄", "Briqueta", "Угольный брикет", "Briquete"),
    "item.nooktech.red_hot_steel_ingot": ("Red-Hot Steel Ingot", "赤熱した鋼鉄インゴット", "炽热的钢锭", "熾熱的鋼錠", "달군 강철 주괴",
                                          "Lingote de acero al rojo vivo", "Раскалённый стальной слиток", "Lingote de Aço Incandescente"),
    "item.nooktech.hardened_steel": ("Hardened Steel", "焼き入れ鋼", "淬火钢", "淬火鋼", "담금질 강철", "Acero templado", "Закалённая сталь",
                                     "Aço Temperado"),
    "block.nooktech.brine_cauldron": ("Brine Cauldron", "塩水入りの大釜", "装有盐水的炼药锅", "裝鹽水的鍋釜", "소금물 가마솥", "Caldero con salmuera",
                                      "Котёл с рассолом", "Caldeirão de Salmoura"),
    # ---- JEI's notes (compat.jei.ProcessCategory)
    "jei.nooktech.note.velarium_gear": ("Only with a Velarium Speed Gear fitted", "ヴェラリウムの加速ギアが必要", "需装维拉里姆加速齿轮",
                                        "需裝維拉里姆加速齒輪", "벨라리움 가속 기어를 끼웠을 때만", "Solo con un Engranaje acelerador de velario",
                                        "Только с велариевой ускоряющей шестернёй", "Só com uma Engrenagem Aceleradora de Velário"),
    "jei.nooktech.note.breeze": ("%s FE/t; a Coke Breeze each batch", "%s FE/t・1回ごとに粉コークス1個", "%s FE/t；每批一份焦粉", "%s FE/t；每批一份焦粉",
                                 "%s FE/t, 1회마다 분코크스 1개", "%s FE/t; un Cisco de coque por tanda", "%s FE/t; одна коксовая мелочь на партию",
                                 "%s FE/t; uma Moinha de Coque por fornada"),
    # ---- JEI's information pages (compat.recipes.TecInfoPages)
    "jei.nooktech.info.red_hot_steel_ingot": (
        "A Steel Ingot heated in a furnace, blast furnace or Electric Furnace comes out red-hot, one at a time. Too hot to hold: taken by hand it burns and is dropped, and it cannot be picked up while it glows. Within half a minute, feed it into a Brine Cauldron - by a hopper, a dropper or a dispenser, or let it fall in - and it is quenched into Hardened Steel, a level of the brine spent. Brine is a cauldron of water given Salt - by hand, or by a hopper, Long Hopper or dispenser - a Salt for each level of water in it. It stays in the cauldron, and no other goes in, until a hopper or a Long Hopper underneath draws it out or you take it by hand. Too late, and it has cooled into a plain ingot, which comes out the same way: heat it again.",
        "かまど・溶鉱炉・電気炉で鋼鉄インゴットを熱すると、1個ずつ赤熱した状態で出てきます。熱すぎて手では持てません。手に取るとやけどして落とし、赤く光っているあいだは拾えません。30秒以内に塩水入りの大釜へ入れると（ホッパー・ドロッパー・ディスペンサー、または落として入れる）、焼き入れされて焼き入れ鋼になり、塩水が1段減ります。塩水は、水入りの大釜に精製塩を入れて作ります（手で、またはホッパー・ロングホッパー・ディスペンサーで）。水1段につき精製塩1個です。できたものは大釜の中に残り、取り出すまで次は入りません。下のホッパーやロングホッパーで吸い出すか、手で取り出します。間に合わないと冷めてただのインゴットに戻ります。同じように取り出して、もう一度熱してください。",
        "在熔炉、高炉或电炉中加热的钢锭会一次一个地变成炽热状态出炉。它烫得无法手持：用手拿会被烫伤并掉落，发光时也无法捡起。在半分钟内把它送进装有盐水的炼药锅——用漏斗、投掷器或发射器，或者让它掉进去——它就会淬火成淬火钢，盐水减少一层。盐水是往装水的炼药锅里加入精盐做成的（用手，或用漏斗、长漏斗、发射器）：每层水一个精盐。产物会留在炼药锅里，取出之前放不进下一个：用下方的漏斗或长漏斗吸出，或者用手取出。来不及的话，它会冷却成普通的锭，取出方法相同：再加热一次即可。",
        "在熔爐、高爐或電爐中加熱的鋼錠會一次一個地變成熾熱狀態出爐。它燙得無法手持：用手拿會被燙傷並掉落，發光時也無法撿起。在半分鐘內把它送進裝鹽水的鍋釜——用漏斗、投擲器或發射器，或者讓它掉進去——它就會淬火成淬火鋼，鹽水減少一層。鹽水是往裝水的鍋釜裡加入精鹽做成的（用手，或用漏斗、長漏斗、發射器）：每層水一個精鹽。產物會留在鍋釜裡，取出之前放不進下一個：用下方的漏斗或長漏斗吸出，或者用手取出。來不及的話，它會冷卻成普通的錠，取出方法相同：再加熱一次即可。",
        "화로, 용광로, 전기 화로에서 강철 주괴를 데우면 한 번에 하나씩 달군 상태로 나옵니다. 너무 뜨거워 손으로 들 수 없습니다. 손으로 집으면 데어서 떨어뜨리고, 빛나는 동안에는 주울 수 없습니다. 30초 안에 소금물 가마솥에 넣으면(호퍼, 공급기, 발사기, 또는 떨어뜨려서) 담금질되어 담금질 강철이 되고, 소금물이 한 단 줄어듭니다. 소금물은 물이 든 가마솥에 소금을 넣어 만듭니다(손으로, 또는 호퍼·롱 호퍼·발사기로). 물 한 단마다 소금 1개입니다. 나온 것은 가마솥 안에 남고, 꺼낼 때까지 다음 것은 들어가지 않습니다. 아래의 호퍼나 롱 호퍼로 빨아내거나 손으로 꺼냅니다. 늦으면 식어서 그냥 주괴로 돌아갑니다. 같은 방법으로 꺼내 다시 데우세요.",
        "Un Lingote de acero calentado en un horno, un alto horno o un Horno eléctrico sale al rojo vivo, de uno en uno. Quema demasiado para sostenerlo: cogido a mano quema y se cae, y no se puede recoger mientras brilla. Antes de medio minuto, mételo en un Caldero con salmuera (con una tolva, un soltador o un dispensador, o dejándolo caer) y se templa en Acero templado, gastando un nivel de salmuera. La salmuera es un caldero de agua al que se le da Sal (a mano, o con una tolva, una Tolva larga o un dispensador), una Sal por cada nivel de agua. El resultado se queda en el caldero, y no entra otro, hasta que una tolva o una Tolva larga debajo lo extrae o lo coges a mano. Si llegas tarde, se habrá enfriado en un lingote normal, que sale igual: vuelve a calentarlo.",
        "Стальной слиток, нагретый в печи, плавильной печи или электропечи, выходит раскалённым, по одному. Его не удержать в руках: взятый рукой, он обжигает и падает, и его нельзя подобрать, пока он светится. За полминуты подайте его в котёл с рассолом — воронкой, выбрасывателем или раздатчиком, или просто уроните — и он закалится в закалённую сталь, израсходовав уровень рассола. Рассол — это котёл с водой, в который добавили соль (рукой либо воронкой, длинной воронкой или раздатчиком): по соли на каждый уровень воды. Готовое остаётся в котле, и следующий слиток не войдёт, пока его не вытянет воронка или длинная воронка снизу или вы не заберёте его рукой. Опоздали — слиток остыл в обычный; он достаётся так же: нагрейте его снова.",
        "Um Lingote de Aço aquecido numa fornalha, num alto-forno ou numa Fornalha Elétrica sai incandescente, um de cada vez. Quente demais para segurar: pego à mão, queima e cai, e não pode ser apanhado enquanto brilha. Em meio minuto, leve-o a um Caldeirão de Salmoura (com um funil, um liberador ou um ejetor, ou deixando-o cair) e ele é temperado em Aço Temperado, gastando um nível da salmoura. A salmoura é um caldeirão de água ao qual se dá Sal (à mão, ou com um funil, um Funil Longo ou um ejetor), um Sal por nível de água. O resultado fica no caldeirão, e nenhum outro entra, até que um funil ou um Funil Longo embaixo o puxe ou você o pegue com a mão. Tarde demais, e ele esfriou num lingote comum, que sai do mesmo jeito: aqueça-o de novo.",
    ),
    "jei.nooktech.info.hardened_steel": (
        "A Steel Ingot quenched in brine while red-hot (see the Red-Hot Steel Ingot): hard and tough, for the hardest parts of machines: Bearing Races, the Forged Rotor, the Armature's core, the Gondola and the Quarry.",
        "赤熱した鋼鉄インゴットを塩水で焼き入れしたもの（赤熱した鋼鉄インゴットを参照）。硬くて粘り強く、機械のいちばん硬い部品になります。ベアリングの軌道輪・鍛造ローター・電機子の芯、そしてゴンドラとクァーリーに使います。",
        "在炽热时于盐水中淬火的钢锭（见炽热的钢锭）：又硬又韧，用于机器中最硬的零件：轴承套圈、锻造转子、电枢的铁芯，以及吊斗和采石机。",
        "在熾熱時於鹽水中淬火的鋼錠（見熾熱的鋼錠）：又硬又韌，用於機器中最硬的零件：軸承套圈、鍛造轉子、電樞的鐵芯，以及吊斗和採石機。",
        "달군 강철 주괴를 소금물에 담금질한 것(달군 강철 주괴 참고). 단단하고 질겨서, 기계의 가장 단단한 부품에 씁니다. 베어링 궤도륜, 단조 회전자, 전기자의 심, 그리고 곤돌라와 채석기에 들어갑니다.",
        "Un Lingote de acero templado en salmuera al rojo vivo (mira el Lingote de acero al rojo vivo): duro y tenaz, para las piezas más duras de las máquinas: las Pistas de rodamiento, el Rotor forjado, el núcleo del Inducido, la Góndola y la Cantera.",
        "Стальной слиток, закалённый в рассоле раскалённым (см. раскалённый стальной слиток): твёрдый и вязкий, для самых твёрдых деталей машин: колец подшипника, кованого ротора, сердечника якоря электродвигателя, гондолы и карьера.",
        "Um Lingote de Aço temperado na salmoura enquanto incandescente (veja o Lingote de Aço Incandescente): duro e tenaz, para as peças mais duras das máquinas: as Pistas de Rolamento, o Rotor Forjado, o núcleo do Induzido, a Gôndola e a Pedreira.",
    ),
    # hint lines (client/TecHintTooltips): what red-hot steel is quenched in, said before its countdown runs out, without JEI too
    "tooltip.nooktech.hint.red_hot_steel_ingot": (
        "Quench it before it cools in brine: a water cauldron with one Salt per level",
        "冷める前に塩水（水1段に精製塩1個の大釜）へ入れて焼き入れします",
        "趁冷却前放进盐水（每层水加一个精盐的炼药锅）淬火",
        "趁冷卻前放進鹽水（每層水加一個精鹽的鍋釜）淬火",
        "식기 전에 소금물(물 한 단마다 소금 1개를 넣은 가마솥)에 넣어 담금질합니다",
        "Témplalo antes de que se enfríe en salmuera: un caldero de agua con una Sal por nivel",
        "Закалите, пока не остыл, в рассоле: котле с водой по соли на уровень",
        "Tempere-o antes que esfrie em salmoura: um caldeirão de água com um Sal por nível",
    ),
    # and on what it is made of, for the player who meets it first in a recipe
    "tooltip.nooktech.hint.hardened_steel": (
        "Made by quenching a Red-Hot Steel Ingot in brine before it cools",
        "赤熱した鋼鉄インゴットを、冷める前に塩水で焼き入れして作ります",
        "把炽热的钢锭趁冷却前在盐水中淬火而成",
        "把熾熱的鋼錠趁冷卻前在鹽水中淬火而成",
        "달군 강철 주괴를 식기 전에 소금물에 담금질해 만듭니다",
        "Se hace templando un Lingote de acero al rojo vivo en salmuera antes de que se enfríe",
        "Получается закалкой раскалённого стального слитка в рассоле, пока он не остыл",
        "Feito temperando um Lingote de Aço Incandescente em salmoura antes que esfrie",
    ),
}
