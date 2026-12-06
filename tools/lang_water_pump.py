"""The texts of the screen the add-on gives Nookworks' Water Pump (the user, 2026-12-06: 「揚水ポンプもGUI作って、ヴェラリウムの
ギアが入るようにしてほしいな」; pump.WaterPumpMenu), merged into tools/gen_lang.py's table as the other lang_*.py are: its
window onto the source under it, its tank's hint, the details of its two stops, and the page JEI shows of the pump.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. Nookworks' names in each, as its lang
has them (Copper Pipe: 銅管 / 铜管 / 구리 파이프; the Liquids tab: 液体 / 液體 / 액체 / Líquidos / «Жидкости»), and its
"no water source below" (물 원천) for the window with none.
"""

T = {
    "gui.nooktech.water_pump.source": (
        "Water source",
        "水源",
        "水源",
        "水源",
        "물 원천",
        "Fuente de agua",
        "Источник воды",
        "Fonte de água",
    ),
    "gui.nooktech.water_pump.source.hint": (
        "It pumps a bucket from here each time. With two more sources beside it, it never runs dry",
        "ここから1回にバケツ1杯分くみ上げます。隣にほかの水源が2つあれば、なくなりません",
        "每次从这里抽取一桶水。旁边还有两个水源时，永远不会抽干",
        "每次從這裡抽取一桶水。旁邊還有兩個水源時，永遠不會抽乾",
        "여기서 한 번에 양동이 하나만큼 퍼 올립니다. 옆에 다른 물 원천이 2개 있으면 마르지 않습니다",
        "Bombea un cubo de aquí cada vez. Con otras dos fuentes a su lado, nunca se agota",
        "Каждый раз выкачивает отсюда ведро. Если рядом есть ещё два источника, он не иссякнет",
        "Bombeia um balde daqui por vez. Com outras duas fontes ao lado, nunca seca",
    ),
    "gui.nooktech.status.water_pump.no_source.detail": (
        "Set it on a water source block",
        "水源ブロックの上に置いてください",
        "把它放在水源方块上",
        "把它放在水源方塊上",
        "물 원천 블록 위에 두세요",
        "Colócala sobre un bloque de fuente de agua",
        "Поставьте его на блок источника воды",
        "Coloque-a sobre um bloco de fonte de água",
    ),
    "gui.nooktech.status.water_pump.tank_full.detail": (
        "Nothing takes the water: set a Copper Pipe or tank beside it or on top, or draw it off in the Liquids tab",
        "水の行き先がありません。横か上に銅管かタンクを置くか、液体タブでくみ出してください",
        "水无处可去：在旁边或上方放一根铜管或一个储罐，或在液体标签页中取出",
        "水無處可去：在旁邊或上方放一根銅管或一個儲罐，或在液體分頁中取出",
        "물이 갈 곳이 없습니다. 옆이나 위에 구리 파이프나 탱크를 두거나, 액체 탭에서 빼내세요",
        "El agua no tiene adónde ir: pon una tubería de cobre o un tanque a su lado o encima, o sácala en la pestaña Líquidos",
        "Воде некуда уходить: поставьте рядом или сверху медную трубу или бак или наберите её на вкладке «Жидкости»",
        "A água não tem para onde ir: ponha um Cano de Cobre ou um tanque ao lado ou em cima, ou retire-a na aba Líquidos",
    ),
    "gui.nooktech.hint.water_pump.0": (
        "The water it has pumped, out of its sides and top",
        "くみ上げた水。側面と上面から出ます",
        "抽上来的水，从侧面和顶部流出",
        "抽上來的水，從側面和頂部流出",
        "퍼 올린 물. 옆면과 윗면으로 나갑니다",
        "El agua que ha bombeado; sale por sus lados y por arriba",
        "Выкачанная вода; выходит сбоку и сверху",
        "A água que bombeou; sai pelos lados e por cima",
    ),
    "jei.nooktech.info.water_pump": (
        "With Nook Technology installed a click opens its screen (crouch to use what you hold on it; a Copper Pipe or tank is set against it as before): its water, its power, its redstone mode and a gear slot. A speed gear in it pumps faster at more power - a Velarium one sixteen buckets a second.",
        "Nook Technologyを入れていると、クリックで画面が開きます（持っている物を使うときはしゃがんでクリック。銅管とタンクはこれまでどおり置けます）。水・電気・レッドストーンの設定と、ギア枠があります。加速ギアを入れると、電力を多く使って速くくみ上げます。ヴェラリウムなら1秒にバケツ16杯です。",
        "安装 Nook Technology 后，点击它会打开界面（要对它使用手中的物品请潜行点击；铜管和储罐照旧可以直接放置）：水、电力、红石设定和一个齿轮槽。装入加速齿轮会抽得更快，耗电也更多——维拉里姆的每秒十六桶。",
        "安裝 Nook Technology 後，點擊它會打開介面（要對它使用手中的物品請潛行點擊；銅管和儲罐照舊可以直接放置）：水、電力、紅石設定和一個齒輪槽。裝入加速齒輪會抽得更快，耗電也更多——維拉里姆的每秒十六桶。",
        "Nook Technology를 설치하면 클릭으로 화면이 열립니다(들고 있는 것을 쓰려면 웅크리고 클릭하세요. 구리 파이프와 탱크는 전처럼 놓을 수 있습니다). 물·전력·레드스톤 설정과 기어 칸이 있습니다. 가속 기어를 넣으면 전력을 더 써서 빨리 퍼 올립니다. 벨라리움이면 1초에 양동이 16개입니다.",
        "Con Nook Technology instalado, un clic abre su pantalla (agáchate para usar en ella lo que tengas en la mano; una tubería de cobre o un tanque se colocan contra ella como antes): su agua, su energía, su modo de redstone y una casilla de engranaje. Un engranaje acelerador en ella bombea más rápido a más energía: uno de velario, dieciséis cubos por segundo.",
        "С Nook Technology щелчок открывает его экран (чтобы применить к нему то, что в руке, щёлкайте присев; медную трубу или бак можно ставить к нему, как прежде): его вода, энергия, режим редстоуна и ячейка шестерни. Ускоряющая шестерня в ней качает быстрее при большем расходе — велариевая шестнадцать вёдер в секунду.",
        "Com Nook Technology instalado, um clique abre sua tela (agache para usar nela o que tem na mão; um Cano de Cobre ou um tanque é colocado junto dela como antes): sua água, sua energia, seu modo de redstone e um espaço de engrenagem. Uma engrenagem aceleradora nele bombeia mais rápido com mais energia - uma de velário, dezesseis baldes por segundo.",
    ),
}
