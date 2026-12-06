"""The Centrifuge's texts and its Velarium Dust's, merged into tools/gen_lang.py's table.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. Nookworks' things by its own names in each
language (gen_lang's check_names).
"""

T = {
    "block.nooktech.centrifuge": ("Centrifuge", "遠心分離機", "离心机", "離心機", "원심 분리기", "Centrifugadora", "Центрифуга", "Centrífuga"),
    "item.nooktech.velarium_dust": ("Velarium Dust", "ヴェラリウムの粉", "维拉里姆粉", "維拉里姆粉", "벨라리움 가루", "Polvo de velario",
                                    "Велариевый порошок", "Pó de Velário"),
    "subtitles.nooktech.block.centrifuge.run": ("Centrifuge whirs", "遠心分離機がうなる", "离心机：嗡嗡旋转", "離心機嗡嗡旋轉", "원심 분리기가 윙윙 돎",
                                                "Centrifugadora zumba", "Центрифуга гудит", "Centrífuga zune"),
    "nooktech.configuration.centrifuge": ("Centrifuge", "遠心分離機", "离心机", "離心機", "원심 분리기", "Centrifugadora", "Центрифуга", "Centrífuga"),
    "nooktech.configuration.centrifuge.tooltip": (
        "The Centrifuge: spins Slag and crushed gravel into Velarium Dust, nine to a Velarium Nugget, Scrap into Iron Dust and copper, Crude Salt into Salt and Oil Cake into vegetable oil.",
        "遠心分離機。スラグと砕いた砂利からヴェラリウムの粉（9個でヴェラリウム塊）を、スクラップから鉄の粉と銅を、粗塩から精製塩を、油かすから植物油を取り出します。",
        "离心机：从炉渣和碎砂砾中分离出维拉里姆粉（9个合成维拉里姆粒），从废金属中分离出铁粉和铜，从粗盐中得到精盐，从油饼中得到植物油。",
        "離心機：從爐渣和碎礫石中分離出維拉里姆粉（9個合成維拉里姆粒），從廢金屬中分離出鐵粉和銅，從粗鹽中得到精鹽，從油餅中得到植物油。",
        "원심 분리기. 슬래그와 부순 자갈에서 벨라리움 가루(9개로 벨라리움 조각)를, 고철에서 철 가루와 구리를, 굵은 소금에서 소금을, 깻묵에서 식물성 기름을 뽑아냅니다.",
        "La Centrifugadora: saca Polvo de velario de la Escoria y la grava triturada (nueve hacen una Pepita de velario), Polvo de hierro y cobre de la Chatarra, Sal de la Sal gruesa y aceite vegetal de la Torta oleaginosa.",
        "Центрифуга: отделяет велариевый порошок от шлака и дроблёного гравия (девять — кусочек велария), железный порошок и медь от металлолома, соль от неочищенной соли и растительное масло от жмыха.",
        "A Centrífuga: tira Pó de Velário da Escória e do cascalho triturado (nove fazem uma Pepita de Velário), Pó de Ferro e cobre da Sucata, Sal do Sal Grosso e Óleo Vegetal da Torta Oleaginosa.",
    ),
    "tooltip.nooktech.hint.centrifuge": (
        "Spins Velarium Dust out of Slag and crushed gravel",
        "スラグや砕いた砂利からヴェラリウムの粉を取り出します",
        "从炉渣和碎砂砾中分离出维拉里姆粉",
        "從爐渣和碎礫石中分離出維拉里姆粉",
        "슬래그와 부순 자갈에서 벨라리움 가루를 뽑습니다",
        "Saca Polvo de velario de la Escoria y la grava triturada",
        "Выделяет велариевый порошок из шлака и дроблёного гравия",
        "Tira Pó de Velário da Escória e do cascalho triturado",
    ),
    "tooltip.nooktech.hint.velarium_dust": (
        "Built up in a Centrifuge; nine make a Velarium Nugget",
        "遠心分離機で少しずつたまります。9個でヴェラリウム塊になります",
        "在离心机中逐渐积累；9个合成一个维拉里姆粒",
        "在離心機中逐漸累積；9個合成一個維拉里姆粒",
        "원심 분리기에서 조금씩 모입니다. 9개로 벨라리움 조각이 됩니다",
        "Se acumula en una Centrifugadora; nueve hacen una Pepita de velario",
        "Понемногу копится в центрифуге; девять дают кусочек велария",
        "Acumula-se numa Centrífuga; nove fazem uma Pepita de Velário",
    ),
    "gui.nooktech.centrifuge.velarium": (
        "Velarium Dust: %s / %s toward the next",
        "ヴェラリウムの粉：次の1個まで %s / %s",
        "维拉里姆粉：距下一个 %s / %s",
        "維拉里姆粉：距下一個 %s / %s",
        "벨라리움 가루: 다음 1개까지 %s / %s",
        "Polvo de velario: %s / %s hacia el siguiente",
        "Велариевый порошок: %s / %s до следующего",
        "Pó de Velário: %s / %s para o próximo",
    ),
    "gui.nooktech.hint.centrifuge.0": (
        "Vegetable oil from Oil Cake, out of its sides",
        "油かすからの植物油。側面から出ます",
        "来自油饼的植物油，从侧面流出",
        "來自油餅的植物油，從側面流出",
        "깻묵에서 나온 식물성 기름. 옆면으로 나갑니다",
        "Aceite vegetal de la Torta oleaginosa; sale por sus lados",
        "Растительное масло из жмыха; выходит сбоку",
        "Óleo Vegetal da Torta Oleaginosa; sai pelos lados",
    ),
    "gui.nooktech.status.centrifuge.tank_full.detail": (
        "Its vegetable oil tank is full: set a pipe or tank at its sides that takes it, or draw it off into a bucket or bottle in the Liquids tab",
        "植物油のタンクが満杯です。側面に受け取れる管かタンクをつなぐか、液体タブでバケツや瓶にくみ出してください",
        "植物油储罐已满：在侧面接上能接收它的管道或储罐，或在液体标签页中用桶、瓶取出",
        "植物油儲罐已滿：在側面接上能接收它的管道或儲罐，或在液體分頁中用桶、瓶取出",
        "식물성 기름 탱크가 가득 찼습니다. 옆면에 받아 갈 파이프나 탱크를 연결하거나, 액체 탭에서 양동이나 병으로 퍼내세요",
        "Su tanque de aceite vegetal está lleno: pon a sus lados una tubería o un tanque que lo tome, o sácalo con un cubo o un frasco en la pestaña Líquidos",
        "Бак растительного масла полон: поставьте сбоку трубу или бак, который его примет, или наберите его ведром или бутылочкой на вкладке «Жидкости»",
        "O tanque de Óleo Vegetal está cheio: ponha nos lados um cano ou tanque que o receba, ou retire-o com um balde ou frasco na aba Líquidos",
    ),
    "jei.nooktech.note.built_up": (
        "Built up: one every %s runs",
        "少しずつたまり、%s回で1個",
        "逐渐积累：每 %s 次得一个",
        "逐漸累積：每 %s 次得一個",
        "조금씩 모여 %s회마다 1개",
        "Se acumula: uno cada %s pasadas",
        "Копится — прогонов на один: %s",
        "Acumula: um a cada %s ciclos",
    ),
    "jei.nooktech.info.centrifuge": (
        "Spins one item at a time at 80 FE/t. Slag and Nookworks' crushed gravels - Deepslate Gravel, Nether Grit and End Gravel - build up Velarium Dust inside it, thirty seconds a run (48,000 FE): a Slag a sixth of one, a gravel a third, and each whole one comes out; nine Velarium Dust make a Velarium Nugget. A speed gear speeds these runs fully, at more power. Scrap, Crude Salt and Oil Cake take four seconds each, and a speed gear speeds them fully, at more power: two Scrap give an Iron Dust and two copper nuggets, Crude Salt two Salt (and a Limestone Powder every four), an Oil Cake 50 mB of vegetable oil into its tank. What it makes goes into the container below; the oil out of its sides, or into a bucket or bottle in its screen's Liquids tab.",
        "1個ずつ回して分離します。80 FE/t。スラグと Nookworks の砕いた砂利（深層岩の砂利・ネザーの砂礫・エンドの砂利）を回すと、中にヴェラリウムの粉がたまっていきます。1回30秒（48,000 FE）で、スラグ1個で6分の1個、砂利1個で3分の1個。1個分たまるごとに出てきて、ヴェラリウムの粉9個でヴェラリウム塊になります。この分離も加速ギアの効果をそのまま受けます（電力も多く使います）。スクラップ・粗塩・油かすは1個4秒で、加速ギアの効果をそのまま受けます（電力も多く使います）。スクラップ2個からは鉄の粉1個と銅塊2個、粗塩からは精製塩2個（4個ごとに石灰石の粉1個も）、油かすからは植物油 50 mB がタンクにとれます。できたものは下の容器へ、植物油は側面から出るほか、画面の液体タブでバケツや瓶にくめます。",
        "一次旋转一个物品，耗电 80 FE/t。旋转炉渣和 Nookworks 的碎砂砾（深板岩沙砾、下界沙砾、末地沙砾）时，维拉里姆粉会在机器内逐渐积累：每次30秒（48,000 FE），一个炉渣积累六分之一个，一个沙砾三分之一个，每攒够一个就出来一个；9个维拉里姆粉合成一个维拉里姆粒。这种分离同样完全享受加速齿轮的效果（耗电也更多）。废金属、粗盐和油饼每个4秒，加速齿轮的效果完全生效（耗电也更多）：两个废金属得到一个铁粉和两个铜粒，粗盐得到两个精盐（每四个还有一个石灰石粉），油饼得到 50 mB 植物油进入储罐。产物进入下方的容器；植物油从侧面流出，或在界面的液体标签页中用桶、瓶取出。",
        "一次旋轉一個物品，耗電 80 FE/t。旋轉爐渣和 Nookworks 的碎礫石（深板岩礫石、地獄礫石、終界礫石）時，維拉里姆粉會在機器內逐漸累積：每次30秒（48,000 FE），一個爐渣累積六分之一個，一個礫石三分之一個，每攢夠一個就出來一個；9個維拉里姆粉合成一個維拉里姆粒。這種分離同樣完全享有加速齒輪的效果（耗電也更多）。廢金屬、粗鹽和油餅每個4秒，加速齒輪的效果完全生效（耗電也更多）：兩個廢金屬得到一個鐵粉和兩個銅粒，粗鹽得到兩個精鹽（每四個還有一個石灰石粉），油餅得到 50 mB 植物油進入儲罐。產物進入下方的容器；植物油從側面流出，或在介面的液體分頁中用桶、瓶取出。",
        "한 번에 하나씩 돌려 분리합니다. 80 FE/t. 슬래그와 Nookworks의 부순 자갈(심층암 자갈, 네더 모래자갈, 엔드 자갈)을 돌리면 안에 벨라리움 가루가 쌓입니다. 한 번에 30초(48,000 FE)이고, 슬래그 1개에 6분의 1개, 자갈 1개에 3분의 1개입니다. 1개만큼 모일 때마다 나오며, 벨라리움 가루 9개로 벨라리움 조각이 됩니다. 이 분리도 가속 기어의 효과를 그대로 받습니다(전력도 더 씁니다). 고철, 굵은 소금, 깻묵은 하나에 4초이고 가속 기어의 효과를 그대로 받습니다(전력도 더 씁니다). 고철 2개에서는 철 가루 1개와 구리 조각 2개, 굵은 소금에서는 소금 2개(4개마다 석회석 가루 1개도), 깻묵에서는 식물성 기름 50 mB가 탱크로 나옵니다. 만든 것은 아래 컨테이너로, 식물성 기름은 옆면으로 나가며 화면의 액체 탭에서 양동이나 병으로 퍼낼 수도 있습니다.",
        "Centrifuga un objeto cada vez a 80 FE/t. La Escoria y las gravas trituradas de Nookworks (Grava de pizarra profunda, Gravilla del Nether y Grava del End) acumulan Polvo de velario dentro, treinta segundos cada pasada (48.000 FE): una Escoria, un sexto; una grava, un tercio; y cada uno entero sale; nueve Polvos de velario hacen una Pepita de velario. Un engranaje acelerador acelera del todo estas pasadas, con más energía. La Chatarra, la Sal gruesa y la Torta oleaginosa tardan cuatro segundos cada una, y un engranaje acelerador las acelera del todo, con más energía: dos Chatarras dan un Polvo de hierro y dos pepitas de cobre; la Sal gruesa, dos de Sal (y un Polvo de caliza cada cuatro); la Torta oleaginosa, 50 mB de aceite vegetal a su tanque. Lo que hace va al contenedor de abajo; el aceite sale por sus lados, o se saca con un cubo o un frasco en la pestaña Líquidos de su pantalla.",
        "Раскручивает по одному предмету при 80 FE/t. Шлак и дроблёный гравий Nookworks (гравий глубинного сланца, незерская крошка и гравий Энда) копят в ней велариевый порошок, по тридцать секунд за прогон (48 000 FE): шлак — шестую часть, гравий — третью, и каждый целый выходит наружу; девять велариевых порошков дают кусочек велария. Ускоряющая шестерня ускоряет и эти прогоны полностью, при большем расходе. Металлолом, неочищенная соль и жмых занимают по четыре секунды, и шестерня ускоряет их полностью, при большем расходе: два металлолома дают железный порошок и два кусочка меди, неочищенная соль — две соли (и известняковый порошок через каждые четыре), жмых — 50 mB растительного масла в бак. Готовое уходит в контейнер снизу; масло — сбоку, или его набирают ведром или бутылочкой на вкладке «Жидкости» её экрана.",
        "Centrifuga um item por vez a 80 FE/t. A Escória e os cascalhos triturados do Nookworks (Cascalho de Ardosiabissal, Saibro do Nether e Cascalho do End) acumulam Pó de Velário dentro dela, trinta segundos por ciclo (48.000 FE): uma Escória, um sexto; um cascalho, um terço; e cada um inteiro sai; nove Pós de Velário fazem uma Pepita de Velário. Uma engrenagem aceleradora acelera esses ciclos por inteiro, com mais energia. A Sucata, o Sal Grosso e a Torta Oleaginosa levam quatro segundos cada, e a engrenagem os acelera por inteiro, com mais energia: duas Sucatas dão um Pó de Ferro e duas pepitas de cobre; o Sal Grosso, dois Sal (e um Pó de Calcário a cada quatro); a Torta Oleaginosa, 50 mB de Óleo Vegetal no tanque. O que faz vai para o recipiente abaixo; o óleo sai pelos lados, ou é tirado com um balde ou frasco na aba Líquidos da sua tela.",
    ),
    # a page of the add-on's on Nookworks' Velarium Nugget (compat.jei.TecInfoPages): Nookworks' own says its Vacuum Distiller
    # is the only way, written for it alone (r21 review, D04-2)
    "jei.nooktech.info.velarium_nugget": (
        "With Nook Technology, a Centrifuge also builds Velarium Dust out of Slag and crushed gravel (Deepslate Gravel, Nether Grit, End Gravel); nine dust make a nugget.",
        "Nook Technology を入れていると、遠心分離機でもスラグや砕いた砂利（深層岩の砂利・ネザーの砂礫・エンドの砂利）からヴェラリウムの粉が集まります。粉9個でヴェラリウム塊になります。",
        "装有 Nook Technology 时，离心机也能从炉渣和碎砾（深板岩沙砾、下界沙砾、末地沙砾）中积攒维拉里姆粉；九份粉可以合成一个维拉里姆粒。",
        "裝有 Nook Technology 時，離心機也能從爐渣和碎礫（深板岩礫石、地獄礫石、終界礫石）中積攢維拉里姆粉；九份粉可以合成一個維拉里姆粒。",
        "Nook Technology가 있으면 원심 분리기도 슬래그와 부순 자갈(심층암 자갈, 네더 모래자갈, 엔드 자갈)에서 벨라리움 가루를 모읍니다. 가루 9개로 벨라리움 조각 하나를 만듭니다.",
        "Con Nook Technology, una Centrifugadora también reúne Polvo de velario a partir de Escoria y grava triturada (Grava de pizarra profunda, Gravilla del Nether, Grava del End); nueve de polvo hacen una pepita.",
        "С Nook Technology центрифуга тоже собирает велариевый порошок из шлака и дроблёного гравия (гравия глубинного сланца, незерской крошки, гравия Энда); из девяти порошков получается кусочек.",
        "Com o Nook Technology, uma Centrífuga também junta Pó de Velário a partir de Escória e cascalho triturado (Cascalho de Ardosiabissal, Saibro do Nether, Cascalho do End); nove de pó fazem uma pepita.",
    ),
}

# its rotor at speed, now and then while it spins: a cart's rumble taken high into a whirr, and a beacon's hum over it
SOUNDS = {
    "block.centrifuge.run": [("minecraft:entity.minecart.riding", 0.12, 1.9), ("minecraft:block.beacon.ambient", 0.12, 1.7)],
}
