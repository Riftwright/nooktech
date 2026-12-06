"""The texts of Nookworks' Baler as the add-on's machine (dev.nooktech.packing.BalerBlockEntity; the user, 2026-11-14,
DECISIONS "The Baler a machine of the add-on's"), merged into tools/gen_lang.py's table as the other lang_*.py are: its
screen's lines and statuses, its Jade lines, its sounds, and the texts of packing that change with it (the bales' wire is
the Baler's now, and it works on power) - moved here from lang_packing1110.py, each key in one table only.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    # ---- hints
    "tooltip.nooktech.hint.ropeway_station_baling": (
        "With a powered Baler beside it, cargo goes in bales",
        "隣に電気の通ったベーラーを置くと、積み荷をベールにまとめます",
        "旁边放有通电的打包机时，货物会打成捆",
        "旁邊放有通電的打包機時，貨物會打成捆",
        "옆에 전기가 들어오는 베일러를 두면 짐을 뭉치로 묶습니다",
        "Con una empacadora con energía al lado, la carga va en balas",
        "С запитанным прессом рядом груз идёт тюками",
        "Com uma Enfardadeira energizada ao lado, a carga vai em fardos",
    ),
    "tooltip.nooktech.hint.baler": (
        "Beside a Ropeway Station, it bales the cargo with Iron Wire, on power",
        "ロープウェイ駅の隣で、電気と鉄線で積み荷をベールにまとめます",
        "放在索道站旁边，用电和铁丝把货物打成捆",
        "放在索道站旁邊，用電和鐵絲把貨物打成捆",
        "로프웨이 역 옆에서 전기와 철사로 짐을 뭉치로 묶습니다",
        "Junto a una estación de teleférico, empaca la carga en balas con alambre de hierro y energía",
        "Рядом со станцией канатной дороги увязывает груз в тюки железной проволокой, на энергии",
        "Ao lado de uma Estação de Teleférico, enfarda a carga com Arame de Ferro, usando energia",
    ),

    # ---- the station's Jade lines with a Baler beside it
    "gui.nooktech.ropeway_station.baling": (
        "Baler: %s Iron Wire",
        "ベーラー：鉄線 %s本",
        "打包机：铁丝 %s 根",
        "打包機：鐵絲 %s 根",
        "베일러: 철사 %s개",
        "Empacadora: %s alambres de hierro",
        "Пресс: проволоки %s",
        "Enfardadeira: %s Arames de Ferro",
    ),
    "gui.nooktech.ropeway_station.no_ties": (
        "Baler: no Iron Wire",
        "ベーラー：鉄線なし",
        "打包机：没有铁丝",
        "打包機：沒有鐵絲",
        "베일러: 철사 없음",
        "Empacadora: sin alambre de hierro",
        "Пресс: нет проволоки",
        "Enfardadeira: sem Arame de Ferro",
    ),
    "gui.nooktech.ropeway_station.baler_no_power": (
        "Baler: not enough power",
        "ベーラー：電力不足",
        "打包机：电力不足",
        "打包機：電力不足",
        "베일러: 전력 부족",
        "Empacadora: sin energía suficiente",
        "Пресс: не хватает энергии",
        "Enfardadeira: energia insuficiente",
    ),

    # ---- its screen: what is beside it and what powers it, beside its wire
    "gui.nooktech.baler.station": (
        "Ropeway Station beside it", "隣の駅：あり", "旁边的索道站：有", "旁邊的索道站：有", "옆의 역: 있음", "Estación al lado: sí",
        "Станция рядом: есть", "Estação ao lado: sim"),
    "gui.nooktech.baler.no_station": (
        "No Ropeway Station beside it", "隣の駅：なし", "旁边的索道站：无", "旁邊的索道站：無", "옆의 역: 없음", "Estación al lado: no",
        "Станция рядом: нет", "Estação ao lado: não"),
    "gui.nooktech.baler.power.cable": (
        "Power: by cable", "受電：ケーブル", "供电：线缆", "供電：纜線", "전원: 케이블", "Energía: por cable", "Питание: по кабелю",
        "Energia: por cabo"),
    "gui.nooktech.baler.power.station": (
        "Power: from the station", "受電：駅から", "供电：来自索道站", "供電：來自索道站", "전원: 역에서", "Energía: de la estación",
        "Питание: от станции", "Energia: da estação"),
    "gui.nooktech.baler.power.both": (
        "Power: by cable and from the station", "受電：ケーブルと駅", "供电：线缆和索道站", "供電：纜線和索道站", "전원: 케이블과 역",
        "Energía: por cable y de la estación", "Питание: по кабелю и от станции", "Energia: por cabo e da estação"),
    "gui.nooktech.baler.power.none": (
        "Power: none", "受電：なし", "供电：无", "供電：無", "전원: 없음", "Energía: ninguna", "Питание: нет", "Energia: nenhuma"),
    # Jade: the wire in it
    "gui.nooktech.baler.wire": (
        "Iron Wire: %s", "鉄線：%s本", "铁丝：%s 根", "鐵絲：%s 根", "철사: %s개", "Alambre de hierro: %s", "Железная проволока: %s",
        "Arame de Ferro: %s"),

    # ---- its statuses
    "gui.nooktech.status.baling": (
        "Baling", "ベールにまとめています", "正在打包", "正在打包", "뭉치로 묶는 중", "Empacando", "Увязывает", "Enfardando"),
    "gui.nooktech.status.opening": (
        "Opening bales", "ベールをほどいています", "正在拆捆", "正在拆捆", "뭉치를 푸는 중", "Abriendo balas", "Развязывает тюки",
        "Abrindo fardos"),
    "gui.nooktech.status.no_wire": (
        "No Iron Wire", "鉄線がありません", "没有铁丝", "沒有鐵絲", "철사 없음", "Sin alambre de hierro", "Нет железной проволоки",
        "Sem Arame de Ferro"),
    "gui.nooktech.status.no_wire.detail": (
        "Cargo goes loose until Iron Wire is put in: one ties each bale", "鉄線を入れるまで、積み荷はばらで送られます。ベール1個に1本使います",
        "放入铁丝前，货物都散装发送。每捆用一根", "放入鐵絲前，貨物都散裝發送。每捆用一根", "철사를 넣기 전까지 짐은 낱개로 보냅니다. 뭉치 하나에 하나씩 씁니다",
        "La carga va suelta hasta que pongas alambre de hierro: uno ata cada bala",
        "Пока нет проволоки, груз идёт россыпью; на каждый тюк уходит одна",
        "A carga vai solta até você pôr Arame de Ferro: um amarra cada fardo"),
    "gui.nooktech.status.no_station": (
        "No Ropeway Station beside it", "隣にロープウェイ駅がありません", "旁边没有索道站", "旁邊沒有索道站", "옆에 로프웨이 역이 없음",
        "Sin estación de teleférico al lado", "Рядом нет станции канатной дороги", "Sem Estação de Teleférico ao lado"),
    "gui.nooktech.status.no_station.detail": (
        "Set it beside a Ropeway Station, at any of its four sides - or beside a Ropeway Station Pier the station stands on",
        "ロープウェイ駅の横（東西南北のどれか）に置いてください。駅を載せたロープウェイ駅の台座の横でもかまいません",
        "把它放在索道站的任意一侧，或放在索道站所立的索道站基座旁边",
        "把它放在索道站的任意一側，或放在索道站所立的索道站基座旁邊",
        "로프웨이 역 옆(동서남북 어느 쪽이든)에 두세요. 역을 올린 로프웨이 역 받침대 옆이어도 됩니다",
        "Colócala junto a una estación de teleférico, en cualquiera de sus cuatro lados, o junto a un pilar de estación de "
        "teleférico sobre el que esté la estación",
        "Поставьте его рядом со станцией канатной дороги, с любой из четырёх сторон, или рядом с постаментом станции "
        "канатной дороги, на котором она стоит",
        "Coloque-a ao lado de uma Estação de Teleférico, em qualquer um dos quatro lados, ou ao lado de um Pilar da Estação "
        "de Teleférico sobre o qual a estação está"),
    "gui.nooktech.status.baler.idle": (
        "Ready - waiting for cargo", "待機中（積み荷を待っています）", "待命：等待货物", "待命：等待貨物", "대기 중 (짐을 기다림)",
        "Lista: esperando carga", "Готов: ждёт груз", "Pronta: esperando carga"),
    "gui.nooktech.status.baler.idle.detail": (
        "It bales what its station sends, and opens the bales its station receives, as they come",
        "駅が荷物を送るときにベールにまとめ、駅にベールが届いたときにほどきます",
        "索道站发送货物时把它们打成捆，收到货物捆时把它们拆开",
        "索道站發送貨物時把它們打成捆，收到貨物捆時把它們拆開",
        "역이 짐을 보낼 때 뭉치로 묶고, 역에 뭉치가 오면 풉니다",
        "Empaca lo que su estación envía y abre las balas que su estación recibe, según llegan",
        "Увязывает то, что отправляет станция, и развязывает тюки, которые она получает, по мере поступления",
        "Enfarda o que a estação envia e abre os fardos que a estação recebe, conforme chegam"),
    "gui.nooktech.status.baler.no_power.detail": (
        "Each stack it bales takes 100 FE. Give it power by an Energy Cable at any side, or from the Ropeway Station beside it",
        "1スタックまとめるごとに 100 FE を使います。どの面からでもエネルギーケーブルで、または隣のロープウェイ駅から電気を送ってください",
        "每打包一组耗电 100 FE。请从任意一面接能量线缆，或从旁边的索道站供电",
        "每打包一組耗電 100 FE。請從任意一面接能量纜線，或從旁邊的索道站供電",
        "한 묶음을 묶을 때마다 100 FE를 씁니다. 어느 면에서든 에너지 케이블로, 또는 옆의 로프웨이 역에서 전기를 보내 주세요",
        "Cada pila que empaca gasta 100 FE. Dale energía con un cable de energía por cualquier lado, o desde la estación de teleférico de al lado",
        "Каждая увязанная стопка стоит 100 FE. Подведите энергию кабелем с любой стороны или от станции канатной дороги рядом",
        "Cada pilha enfardada gasta 100 FE. Dê energia por um Cabo de Energia em qualquer lado, ou pela Estação de Teleférico ao lado"),

    # ---- its sounds
    "subtitles.nooktech.block.baler.press": (
        "Baler presses", "ベーラーが押し固める", "打包机压实", "打包機壓實", "베일러가 압축함", "Empacadora prensa", "Пресс давит",
        "Enfardadeira prensa"),
    "subtitles.nooktech.block.baler.thump": (
        "Baler ram thumps", "ベーラーの押し板が当たる", "打包机压板撞击", "打包機壓板撞擊", "베일러 누름판이 부딪힘", "Golpe de la empacadora",
        "Удар плиты пресса", "Pancada da Enfardadeira"),
    "subtitles.nooktech.block.baler.hiss": (
        "Baler hisses", "ベーラーが圧を抜く", "打包机泄压", "打包機洩壓", "베일러가 압력을 뺌", "La empacadora silba", "Пресс шипит",
        "Enfardadeira chia"),
    "subtitles.nooktech.block.baler.lift": (
        "Baler ram lifts", "ベーラーの押し板が上がる", "打包机压板抬起", "打包機壓板抬起", "베일러 누름판이 올라감", "Se alza la empacadora",
        "Плита пресса поднимается", "Enfardadeira ergue a placa"),
    "subtitles.nooktech.block.baler.snap": (
        "Bale strap snaps", "ベールの帯が切れる", "货物捆的捆带被剪断", "貨物捆的捆帶被剪斷", "뭉치 끈이 끊김", "Se corta el fleje de la bala",
        "Лопается обвязка тюка", "A fita do fardo se rompe"),

    # ---- JEI
    "jei.nooktech.info.bale": (
        "Cargo baled by a Ropeway Station with a Nookworks Baler beside it: one kind of item, up to eight stacks, wrapped and "
        "tied with Iron Wire. A gondola carries nine - up to 72 stacks a trip. The Baler, a machine with nookTechnology, ties "
        "each new bale with an Iron Wire from its own slot and uses power for what it bales; with no wire or too little power, "
        "cargo goes loose. A station with a powered Baler beside it opens the bales it receives into its received slots, the "
        "gondola waiting until they have room; one without puts the bales out as they are. Use a bale in hand to open it: its "
        "contents go into your inventory, what does not fit at your feet.",
        "Nookworks のベーラーを隣に置いたロープウェイ駅がまとめた積み荷です。1種類のアイテムを8スタックまで包み、鉄線で縛ってあります。"
        "ゴンドラは9個まで運べるので、1回で最大72スタックです。ベーラーは nookTechnology があると機械になり、新しいベールを自分の枠の鉄線で"
        "1本ずつ縛り、まとめる量に応じて電気を使います。鉄線がないか電気が足りないと、積み荷はばらで送られます。電気の通ったベーラーを隣に"
        "置いた駅は、届いたベールを「届いた荷物」の枠にほどきます（空きができるまでゴンドラは待ちます）。ベーラーのない駅はベールのまま出し"
        "ます。ベールは手に持って使うとほどけ、中身がインベントリに入ります。入りきらない分は足元に落ちます。",
        "由旁边放有 Nookworks 打包机的索道站打成的货物：一种物品，最多八组，包好并用铁丝捆扎。缆车一次能装九捆，最多 72 组。装有 "
        "nookTechnology 时打包机是一台机器：每个新捆用它自己槽里的一根铁丝捆扎，并按打包的量耗电；没有铁丝或电力不足时，货物散装发送。"
        "旁边放有通电打包机的站会把收到的捆拆进接收槽（缆车会等到有空位）；没有打包机的站则原样交出。手持货物捆使用即可拆开：东西进入物品"
        "栏，放不下的掉在脚边。",
        "由旁邊放有 Nookworks 打包機的索道站打成的貨物：一種物品，最多八組，包好並用鐵絲捆紮。纜車一次能裝九捆，最多 72 組。裝有 "
        "nookTechnology 時打包機是一台機器：每個新捆用它自己槽裡的一根鐵絲捆紮，並按打包的量耗電；沒有鐵絲或電力不足時，貨物散裝發送。"
        "旁邊放有通電打包機的站會把收到的捆拆進接收槽（纜車會等到有空位）；沒有打包機的站則原樣交出。手持貨物捆使用即可拆開：東西進入物品"
        "欄，放不下的掉在腳邊。",
        "옆에 Nookworks 베일러를 둔 로프웨이 역이 묶은 짐입니다. 한 종류의 아이템을 여덟 묶음까지 싸서 철사로 묶었습니다. 곤돌라는 아홉 "
        "개를 실을 수 있어 한 번에 최대 72묶음입니다. nookTechnology가 있으면 베일러는 기계가 되어, 새 뭉치를 자기 칸의 철사로 하나씩 묶고 "
        "묶는 양만큼 전기를 씁니다. 철사가 없거나 전기가 부족하면 짐은 낱개로 보냅니다. 전기가 들어오는 베일러를 옆에 둔 역은 받은 뭉치를 "
        "'받은 짐' 칸에 풉니다(빈칸이 생길 때까지 곤돌라가 기다립니다). 베일러가 없는 역은 뭉치째 내놓습니다. 뭉치를 손에 들고 사용하면 "
        "풀려서 내용물이 보관함에 들어가고, 들어가지 않는 것은 발밑에 떨어집니다.",
        "Carga empacada por una estación de teleférico con una empacadora de Nookworks al lado: un solo tipo de objeto, hasta "
        "ocho pilas, envuelto y atado con alambre de hierro. Una góndola lleva nueve: hasta 72 pilas por viaje. La empacadora, "
        "una máquina con nookTechnology, ata cada bala nueva con un alambre de hierro de su propia casilla y usa energía según "
        "lo que empaca; sin alambre o con poca energía, la carga va suelta. Una estación con una empacadora con energía al lado "
        "abre las balas que recibe en sus casillas de recepción, y la góndola espera hasta que haya sitio; una sin ella las "
        "entrega tal cual. Usa una bala en la mano para abrirla: su contenido va a tu inventario, y lo que no quepa, a tus pies.",
        "Груз, увязанный станцией канатной дороги с пакетировочным прессом Nookworks рядом: один вид предметов, до восьми "
        "стопок, обёрнутый и обвязанный железной проволокой. Гондола везёт девять - до 72 стопок за рейс. С nookTechnology "
        "пресс - это машина: каждый новый тюк он обвязывает проволокой из своей ячейки и тратит энергию по объёму увязанного; "
        "без проволоки или при нехватке энергии груз идёт россыпью. Станция с запитанным прессом рядом развязывает полученные "
        "тюки в ячейки получения, а гондола ждёт, пока там есть место; станция без пресса выдаёт тюки как есть. Используйте тюк "
        "в руке, чтобы развязать его: содержимое попадёт в инвентарь, а что не поместится - к вашим ногам.",
        "Carga enfardada por uma Estação de Teleférico com uma Enfardadeira do Nookworks ao lado: um só tipo de item, até oito "
        "pilhas, embrulhado e amarrado com Arame de Ferro. Uma gôndola leva nove: até 72 pilhas por viagem. A Enfardadeira, uma "
        "máquina com nookTechnology, amarra cada fardo novo com um Arame de Ferro do seu próprio espaço e usa energia conforme o "
        "que enfarda; sem arame ou com pouca energia, a carga vai solta. Uma estação com uma Enfardadeira energizada ao lado abre "
        "os fardos que recebe nos seus espaços de recebimento, e a gôndola espera até haver espaço; uma sem ela os entrega como "
        "estão. Use um fardo na mão para abri-lo: o conteúdo vai para o seu inventário, e o que não couber, aos seus pés."),
    "jei.nooktech.info.baler": (
        "With nookTechnology it is a machine. Set beside a Ropeway Station, it bales the station's outgoing cargo into Cargo "
        "Bales - up to eight stacks a bale, each new bale tied with an Iron Wire from its slot - and opens the bales the station "
        "receives. It uses power: 100 FE a stack baled, 20 a stack opened, by an Energy Cable at any side or from the station "
        "beside it (a cable first; it leaves the station enough for its gondola). Beside a pier the station stands on will do "
        "as well. With no wire or too little power, cargo goes loose and bales are handed on as they are. Iron Wire goes in by "
        "hand, a hopper or a belt.",
        "nookTechnology があると機械になります。ロープウェイ駅の隣に置くと、駅が送る積み荷を貨物ベール（1個に8スタックまで。新しいベールは"
        "自分の枠の鉄線で1本ずつ縛ります）にまとめ、駅が受け取ったベールをほどきます。電気を使います（まとめるとき1スタック100 FE、ほどく"
        "とき20 FE）。電気はどの面からでもエネルギーケーブルで、または隣の駅からもらいます（ケーブルが先。駅にはゴンドラの分を残します）。"
        "駅を載せた台座の横に置いてもかまいません。鉄線がないか電気が足りないと、積み荷はばらで送られ、ベールはそのまま渡されます。鉄線は"
        "手、ホッパー、ベルトで入れられます。",
        "装有 nookTechnology 时是一台机器。放在索道站旁边，会把站里要发送的货物打成货物捆（每捆最多八组，每个新捆用它槽里的一根铁丝"
        "捆扎），并拆开站收到的货物捆。它耗电：打包每组 100 FE，拆开每组 20 FE，可从任意一面接能量线缆，或从旁边的站取电（先用线缆；"
        "会给站留下缆车用的电）。放在索道站所立的基座旁边也可以。没有铁丝或电力不足时，货物散装发送，货物捆原样交出。铁丝可以用手、漏斗或"
        "传送带放入。",
        "裝有 nookTechnology 時是一台機器。放在索道站旁邊，會把站裡要發送的貨物打成貨物捆（每捆最多八組，每個新捆用它槽裡的一根鐵絲"
        "捆紮），並拆開站收到的貨物捆。它耗電：打包每組 100 FE，拆開每組 20 FE，可從任意一面接能量纜線，或從旁邊的站取電（先用纜線；"
        "會給站留下纜車用的電）。放在索道站所立的基座旁邊也可以。沒有鐵絲或電力不足時，貨物散裝發送，貨物捆原樣交出。鐵絲可以用手、漏斗或"
        "輸送帶放入。",
        "nookTechnology가 있으면 기계가 됩니다. 로프웨이 역 옆에 두면 역이 보내는 짐을 화물 뭉치(뭉치 하나에 여덟 묶음까지, 새 뭉치는 "
        "자기 칸의 철사로 하나씩 묶습니다)로 묶고, 역이 받은 뭉치를 풉니다. 전기를 씁니다(묶을 때 한 묶음에 100 FE, 풀 때 20 FE). 전기는 "
        "어느 면에서든 에너지 케이블로, 또는 옆의 역에서 받습니다(케이블이 먼저이며, 역에는 곤돌라 몫을 남깁니다). 역을 올린 받침대 옆에 "
        "두어도 됩니다. 철사가 없거나 전기가 부족하면 짐은 낱개로 보내고 뭉치는 그대로 넘깁니다. 철사는 손, 호퍼, 벨트로 넣을 수 있습니다.",
        "Con nookTechnology es una máquina. Junto a una estación de teleférico, empaca la carga que sale en balas de carga "
        "(hasta ocho pilas por bala; cada bala nueva atada con un alambre de hierro de su casilla) y abre las balas que la "
        "estación recibe. Usa energía: 100 FE por pila empacada y 20 por pila abierta, por un cable de energía en cualquier lado "
        "o de la estación de al lado (primero el cable; a la estación le deja lo de su góndola). También sirve junto a un pilar "
        "sobre el que esté la estación. Sin alambre o con poca energía, la carga va suelta y las balas se entregan tal cual. El "
        "alambre de hierro entra a mano, con tolva o con cinta.",
        "С nookTechnology это машина. Рядом со станцией канатной дороги увязывает отправляемый груз в грузовые тюки (до восьми "
        "стопок в тюке; каждый новый тюк обвязывается проволокой из её ячейки) и развязывает тюки, которые станция получает. "
        "Тратит энергию: 100 FE на увязанную стопку и 20 на развязанную - по энергокабелю с любой стороны или от станции рядом "
        "(сначала кабель; станции оставляет запас для гондолы). Можно ставить и рядом с постаментом, на котором стоит станция. "
        "Без проволоки или при нехватке энергии груз идёт россыпью, а тюки передаются как есть. Железную проволоку можно "
        "положить рукой, воронкой или конвейером.",
        "Com nookTechnology é uma máquina. Ao lado de uma Estação de Teleférico, enfarda a carga que sai em Fardos de Carga (até "
        "oito pilhas por fardo; cada fardo novo amarrado com um Arame de Ferro do seu espaço) e abre os fardos que a estação "
        "recebe. Usa energia: 100 FE por pilha enfardada e 20 por pilha aberta, por um Cabo de Energia em qualquer lado ou da "
        "estação ao lado (o cabo primeiro; à estação deixa o da gôndola). Também serve ao lado de um pilar sobre o qual a "
        "estação está. Sem arame ou com pouca energia, a carga vai solta e os fardos são entregues como estão. O Arame de Ferro "
        "entra à mão, por funil ou por esteira."),
}

# Vanilla's sounds for the Baler (no files of its own): its ram pushed down, thumping onto the bale, its hydraulics letting
# go, its ram lifted off a bale it opens, the strap snapping.
SOUNDS = {
    "block.baler.press": [("minecraft:block.piston.extend", 0.35, 0.6)],
    "block.baler.thump": [("minecraft:block.metal.place", 0.6, 0.6)],
    "block.baler.hiss": [("minecraft:block.fire.extinguish", 0.12, 1.7)],
    "block.baler.lift": [("minecraft:block.piston.contract", 0.3, 0.8)],
    "block.baler.snap": [("minecraft:entity.sheep.shear", 0.5, 1.3)],
}
