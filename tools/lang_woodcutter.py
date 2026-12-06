"""The Woodcutter's texts, merged into tools/gen_lang.py's table.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. Its shapes are named as the game names
those blocks in each language, less the wood (read off the game's own names for oak's).
"""

T = {
    "block.nooktech.woodcutter": ("Woodcutter", "ウッドカッター", "切木机", "切木機", "목재 절단기", "Cortamaderas", "Древорез",
                                  "Cortador de Madeira"),
    # ---- what it cuts to
    "gui.nooktech.woodcutter.shape.strip": ("Stripped Log", "樹皮を剥いだ原木", "去皮原木", "剝皮原木", "껍질 벗긴 원목", "Tronco sin corteza",
                                            "Обтёсанное бревно", "Tronco Descascado"),
    "gui.nooktech.woodcutter.shape.planks": ("Planks", "板材", "木板", "木材", "판자", "Tablones", "Доски", "Tábuas"),
    "gui.nooktech.woodcutter.shape.stairs": ("Stairs", "階段", "楼梯", "階梯", "계단", "Escaleras", "Ступеньки", "Escadas"),
    "gui.nooktech.woodcutter.shape.slab": ("Slab", "ハーフブロック", "台阶", "半磚", "반 블록", "Losa", "Плита", "Laje"),
    "gui.nooktech.woodcutter.shape.fence": ("Fence", "フェンス", "栅栏", "柵欄", "울타리", "Valla", "Забор", "Cerca"),
    "gui.nooktech.woodcutter.shape.fence_gate": ("Fence Gate", "フェンスゲート", "栅栏门", "柵欄門", "울타리 문", "Puerta de valla", "Ворота",
                                                 "Portão"),
    "gui.nooktech.woodcutter.shape.door": ("Door", "ドア", "门", "門", "문", "Puerta", "Дверь", "Porta"),
    "gui.nooktech.woodcutter.shape.trapdoor": ("Trapdoor", "トラップドア", "活板门", "地板門", "다락문", "Trampilla", "Люк", "Alçapão"),
    "gui.nooktech.woodcutter.shape.pressure_plate": ("Pressure Plate", "感圧板", "压力板", "壓力板", "압력판", "Placa de presión",
                                                     "Нажимная пластина", "Placa de Pressão"),
    "gui.nooktech.woodcutter.shape.button": ("Button", "ボタン", "按钮", "按鈕", "버튼", "Botón", "Кнопка", "Botão"),
    "gui.nooktech.woodcutter.shape.sign": ("Sign", "看板", "告示牌", "告示牌", "표지판", "Cartel", "Табличка", "Placa"),
    "gui.nooktech.woodcutter.shape.shelf": ("Shelf", "棚", "展示架", "展示架", "선반", "Estante", "Полка", "Prateleira"),
    # ---- its two lists
    "gui.nooktech.woodcutter.from": ("From %s", "%sから", "由%s制成", "由%s製成", "%s에서", "De %s", "Из: %s", "De %s"),
    # the shapes added on 2026-11-23: a log's wood, stripped wood, sticks and Nookworks' furniture (named as the game and
    # Nookworks name oak's, less the wood)
    "gui.nooktech.woodcutter.shape.wood": ("Wood", "木", "木", "木塊", "나무", "Leño", "Древесина", "Madeira"),
    "gui.nooktech.woodcutter.shape.stripped_wood": ("Stripped Wood", "樹皮を剥いだ木", "去皮木", "剝皮木塊", "껍질 벗긴 나무", "Leño sin corteza",
                                                    "Обтёсанная древесина", "Madeira Descascada"),
    "gui.nooktech.woodcutter.shape.stick": ("Sticks", "棒", "木棍", "木棒", "막대기", "Palos", "Палки", "Gravetos"),
    "gui.nooktech.woodcutter.shape.chair": ("Chair", "椅子", "椅子", "椅子", "의자", "Silla", "Стул", "Cadeira"),
    "gui.nooktech.woodcutter.shape.stool": ("Stool", "スツール", "凳子", "凳子", "스툴", "Taburete", "Табурет", "Banquinho"),
    "gui.nooktech.woodcutter.shape.bench": ("Bench", "ベンチ", "长椅", "長椅", "벤치", "Banco", "Скамья", "Banco"),
    "gui.nooktech.woodcutter.shape.desk": ("Desk", "机", "书桌", "書桌", "책상", "Escritorio", "Письменный стол", "Escrivaninha"),
    "gui.nooktech.woodcutter.shape.support": ("Support", "支柱", "支柱", "支柱", "지지대", "Soporte", "Опора", "Suporte"),
    # ---- its two settings, what a log is cut to and what planks are (WoodcutterScreen)
    "gui.nooktech.woodcutter.side.log": ("Logs: cut to %s", "原木が来たら：%s", "原木进来时：切成%s", "原木進來時：切成%s", "원목이 오면: %s",
                                         "Troncos: se cortan en %s", "Брёвна: в %s", "Troncos: viram %s"),
    "gui.nooktech.woodcutter.side.planks": ("Planks: cut to %s", "板材が来たら：%s", "木板进来时：切成%s", "木材進來時：切成%s", "판자가 오면: %s",
                                            "Tablones: se cortan en %s", "Доски: в %s", "Tábuas: viram %s"),
    # ---- its wood: any, or one chosen
    "gui.nooktech.woodcutter.wood": ("Kind of wood", "木の種類", "木头种类", "木頭種類", "나무 종류", "Tipo de madera", "Порода дерева",
                                     "Tipo de madeira"),
    "gui.nooktech.woodcutter.wood.any": ("Any wood", "指定しない", "不指定", "不指定", "지정 안 함", "Cualquiera", "Любая", "Qualquer"),
    "gui.nooktech.woodcutter.wood.one": ("One wood", "指定する", "指定", "指定", "지정함", "Una", "Одна", "Uma"),
    "gui.nooktech.woodcutter.wood.any.hint": ("All woods", "どの木でも", "任何木头", "任何木頭", "모든 나무", "Todas", "Все породы", "Todas"),
    "gui.nooktech.woodcutter.wood.any.tooltip": (
        "Not set: whatever wood comes in is cut to the shape, in its own kind",
        "指定しない：入ってきた木を、その木のまま形に切ります",
        "不指定：进来什么木头，就按那种木头切成这个形状",
        "不指定：進來什麼木頭，就按那種木頭切成這個形狀",
        "지정 안 함: 들어온 나무를 그 나무 그대로 모양에 맞춰 자릅니다",
        "Sin elegir: la madera que entra se corta en la forma, cada una en su tipo",
        "Не задано: любое пришедшее дерево режется в форму, каждое своей породы",
        "Sem escolher: a madeira que entra é cortada na forma, cada uma no seu tipo",
    ),
    "gui.nooktech.woodcutter.wood.one.tooltip": (
        "One wood: pick it beside this. Other wood is not taken in",
        "指定する：右の一覧で木を選びます。ほかの木は受け取りません",
        "指定：在右边的列表里选木头。其他木头不收",
        "指定：在右邊的列表裡選木頭。其他木頭不收",
        "지정함: 오른쪽 목록에서 나무를 고릅니다. 다른 나무는 받지 않습니다",
        "Una: elígela a la derecha. No entra otra madera",
        "Одна: выберите её справа. Другое дерево не принимается",
        "Uma: escolha-a à direita. Outra madeira não entra",
    ),
    # ---- what a cut takes and gives, on hover
    "gui.nooktech.woodcutter.rate.log": ("Log ×%s → ×%s", "原木 ×%s → ×%s", "原木 ×%s → ×%s", "原木 ×%s → ×%s", "원목 ×%s → ×%s",
                                         "Tronco ×%s → ×%s", "Бревно ×%s → ×%s", "Tronco ×%s → ×%s"),
    "gui.nooktech.woodcutter.rate.planks": ("Planks ×%s → ×%s", "板材 ×%s → ×%s", "木板 ×%s → ×%s", "木材 ×%s → ×%s", "판자 ×%s → ×%s",
                                            "Tablones ×%s → ×%s", "Доски ×%s → ×%s", "Tábuas ×%s → ×%s"),
    # ---- its Jade lines: what each kind is cut to
    "gui.nooktech.jade.woodcutter.log": ("Logs into: %s", "原木 → %s", "原木 → %s", "原木 → %s", "원목 → %s", "Troncos → %s", "Брёвна → %s",
                                         "Troncos → %s"),
    "gui.nooktech.jade.woodcutter.planks": ("Planks into: %s", "板材 → %s", "木板 → %s", "木材 → %s", "판자 → %s", "Tablones → %s",
                                            "Доски → %s", "Tábuas → %s"),
    # ---- its statuses and its Jade lines
    # (the status of a Woodcutter set to nothing: none is now, but the status stays, kept by its number)
    "gui.nooktech.status.no_product": ("Nothing chosen to make", "何を作るか決まっていません", "未选择要做什么", "未選擇要做什麼",
                                       "무엇을 만들지 정해지지 않음", "Nada elegido para hacer", "Не выбрано, что делать",
                                       "Nada escolhido para fazer"),
    "gui.nooktech.status.no_product.detail": (
        "Click a shape in the list at the top",
        "上の一覧で形をクリックしてください",
        "请点击上方列表里的一种形状",
        "請點擊上方列表裡的一種形狀",
        "위 목록에서 모양을 클릭하세요",
        "Haz clic en una forma de la lista de arriba",
        "Щёлкните форму в списке вверху",
        "Clique numa forma da lista de cima"),
    "gui.nooktech.status.woodcutter.idle.detail": (
        "It takes in only wood that can become what it is set to",
        "設定した物になる木だけを受け取ります",
        "只收能做成所选物品的木头",
        "只收能做成所選物品的木頭",
        "설정한 것이 될 수 있는 나무만 받습니다",
        "Solo admite la madera que puede convertirse en lo elegido",
        "Принимает только дерево, из которого выходит выбранное",
        "Só aceita a madeira que pode virar o que foi escolhido"),
    "subtitles.nooktech.block.woodcutter.run": ("Woodcutter saws", "ウッドカッターが木を切る", "切木机：锯木", "切木機鋸木聲", "목재 절단기가 나무를 자름",
                                                "Cortamaderas sierra", "Древорез пилит", "Cortador de Madeira serra"),
    "nooktech.configuration.woodcutter": ("Woodcutter", "ウッドカッター", "切木机", "切木機", "목재 절단기", "Cortamaderas", "Древорез",
                                          "Cortador de Madeira"),
    "nooktech.configuration.woodcutter.tooltip": (
        "The Woodcutter: cuts wood on power to what its screen is set to - stripped logs, planks, stairs, slabs and the rest.",
        "ウッドカッター：電力で、画面で決めた物に木を切ります。樹皮を剥いだ原木、板材、階段、ハーフブロックなどです。",
        "切木机：用电力把木头切成屏幕上选定的东西——去皮原木、木板、楼梯、台阶等。",
        "切木機：用電力把木頭切成畫面上選定的東西——剝皮原木、木材、階梯、半磚等。",
        "목재 절단기: 전력으로 나무를 화면에서 정한 것으로 자릅니다. 껍질 벗긴 원목, 판자, 계단, 반 블록 등입니다.",
        "El Cortamaderas: corta madera con energía en lo que se elige en su pantalla - troncos sin corteza, tablones, escaleras, losas y lo demás.",
        "Древорез: на энергии режет дерево в то, что выбрано на его экране, — обтёсанные брёвна, доски, ступеньки, плиты и прочее.",
        "O Cortador de Madeira: corta madeira com energia no que for escolhido na sua tela - troncos descascados, tábuas, escadas, lajes e o resto."),
    # ---- its JEI page
    "jei.nooktech.info.woodcutter": (
        "Cuts wood, on power, to what its screen is set to. Logs and planks are set apart, each on a tab of its own; as it comes, a log is stripped and planks are cut into slabs. Click a shape on a tab: a log becomes a stripped log, wood, stripped wood, planks, a shelf or a Nookworks support, or anything planks become, cut straight from the log; planks become stairs, slabs, a fence, a fence gate, a door, a trapdoor, a pressure plate, a button, a sign, sticks, or Nookworks' chairs, stools, benches and desks. Under the shapes, Kind of wood: Any wood cuts each wood to the shape in its own kind - oak planks into oak stairs, birch planks into birch stairs; One wood makes only the wood clicked beside it, and takes no other in. What a cut takes and gives is worth its wood, and shown at the foot of the screen: stairs one for one and a slab two, as at a stonecutter, a log counted as its four planks (a block of bamboo two). Wood goes in from above or the sides, and only what can become what it is set to is taken in, so hoppers or a belt feeding it keep the rest. What it cuts goes out of its bottom - into the container below, or dropped out under it. Twenty ticks a cut at 10 FE/t; a speed gear makes it faster, at the gears' power. Other mods' woods are cut as well, where they are crafted as the game's own are.",
        "電力で、画面で決めた物に木を切ります。原木と板材は、それぞれのタブで別々に設定します。最初は、原木は樹皮を剥いだ原木に、板材はハーフブロックになります。タブで形をクリックします。原木からは、樹皮を剥いだ原木、木、樹皮を剥いだ木、板材、棚、Nookworksの支柱のほか、板材から作れる物も原木から直接切れます。板材からは、階段、ハーフブロック、フェンス、フェンスゲート、ドア、トラップドア、感圧板、ボタン、看板、棒、Nookworksの椅子・スツール・ベンチ・机を作れます。形の下の「木の種類」が「指定しない」なら、入ってきた木をその木のままその形に切ります（オークの板材ならオークの階段、シラカバの板材ならシラカバの階段）。「指定する」にして横の一覧で木をクリックすると、その木だけを作り、ほかの木は受け取りません。できる数は材料に見合った量で、画面の下に出ます。階段は1個から1個、ハーフブロックは2個（石切台と同じ）で、原木は板材4個分（竹ブロックは2個分）として数えます。木は上か横から入れます。設定した物になる木だけを受け取るので、ホッパーやベルトで送ると、ほかの物は手前に残ります。切った物は下から出ます。下にチェストなどがあればそこへ入れ、なければ下に落とします。1回20ティック・10 FE/tで、加速ギアを入れると速くなります（電力は加速ギアの倍率どおり）。ほかのMODの木も、ゲーム本来の木と同じ作り方のものは切れます。",
        "用电力把木头切成屏幕上设定的东西。原木和木板分开设定，各有自己的标签页；默认原木切成去皮原木，木板切成台阶。在标签页上点击一种形状：原木可以做成去皮原木、木、去皮木、木板、展示架或 Nookworks 的支柱，木板能做的东西也可以直接从原木切出来；木板可以做成楼梯、台阶、栅栏、栅栏门、门、活板门、压力板、按钮、告示牌、木棍，或 Nookworks 的椅子、凳子、长椅和书桌。形状下方的“木头种类”为“不指定”时，进来什么木头，就切成那种木头的这个形状（橡木木板切成橡木楼梯，白桦木板切成白桦木楼梯）；设为“指定”并在旁边点击一种木头，就只做那一种，别的木头不收。每次用多少、出多少都与材料相称，显示在屏幕下方：楼梯一换一，台阶一出二，和切石机一样；原木按它能做出的4块木板计算（竹块按2块）。木头从上方或侧面放入；只收能做成所设物品的木头，所以用漏斗或传送带送料时，其余的会留在外面。切好的东西从底部出来——下方有容器就送进去，没有就掉在下面。每次 20 刻，10 FE/t；装入加速齿轮会更快，耗电按加速齿轮的倍率。其他模组的木头，只要合成方式和游戏本身的木头一样，也能切。",
        "用電力把木頭切成畫面上設定的東西。原木和木材分開設定，各有自己的分頁；預設原木切成剝皮原木，木材切成半磚。在分頁上點擊一種形狀：原木可以做成剝皮原木、木塊、剝皮木塊、木材、展示架或 Nookworks 的支柱，木材能做的東西也可以直接從原木切出來；木材可以做成階梯、半磚、柵欄、柵欄門、門、地板門、壓力板、按鈕、告示牌、木棒，或 Nookworks 的椅子、凳子、長椅和書桌。形狀下方的「木頭種類」為「不指定」時，進來什麼木頭，就切成那種木頭的這個形狀（橡木材切成橡木階梯，樺木材切成樺木階梯）；設為「指定」並在旁邊點擊一種木頭，就只做那一種，別的木頭不收。每次用多少、出多少都與材料相稱，顯示在畫面下方：階梯一換一，半磚一出二，和切石機一樣；原木按它能做出的4塊木材計算（竹方塊按2塊）。木頭從上方或側面放入；只收能做成所設物品的木頭，所以用漏斗或輸送帶送料時，其餘的會留在外面。切好的東西從底部出來——下方有容器就送進去，沒有就掉在下面。每次 20 刻，10 FE/t；裝入加速齒輪會更快，耗電按加速齒輪的倍率。其他模組的木頭，只要合成方式和遊戲本身的木頭一樣，也能切。",
        "전력으로 나무를 화면에서 정한 것으로 자릅니다. 원목과 판자는 각자의 탭에서 따로 설정합니다. 처음에는 원목은 껍질 벗긴 원목으로, 판자는 반 블록으로 자릅니다. 탭에서 모양을 클릭합니다. 원목은 껍질 벗긴 원목, 나무, 껍질 벗긴 나무, 판자, 선반, Nookworks의 지지대가 되며, 판자로 만드는 것도 원목에서 바로 자를 수 있습니다. 판자는 계단, 반 블록, 울타리, 울타리 문, 문, 다락문, 압력판, 버튼, 표지판, 막대기, Nookworks의 의자·스툴·벤치·책상이 됩니다. 모양 아래의 '나무 종류'가 '지정 안 함'이면 들어온 나무를 그 나무 그대로 그 모양으로 자릅니다(참나무 판자는 참나무 계단, 자작나무 판자는 자작나무 계단). '지정함'으로 하고 옆 목록에서 나무를 클릭하면 그 나무만 만들고, 다른 나무는 받지 않습니다. 들어가고 나오는 양은 재료에 걸맞으며 화면 아래에 나옵니다. 계단은 1개에서 1개, 반 블록은 2개(석재 절단기와 같음)이고, 원목은 판자 4개(대나무 블록은 2개)로 셉니다. 나무는 위나 옆에서 넣습니다. 설정한 것이 될 수 있는 나무만 받으므로, 호퍼나 벨트로 보내면 나머지는 앞에 남습니다. 자른 것은 아래로 나옵니다. 아래에 상자 등이 있으면 그리로 넣고, 없으면 아래에 떨어뜨립니다. 한 번에 20틱, 10 FE/t이며, 가속 기어를 넣으면 빨라집니다(전력은 가속 기어의 배율대로). 다른 모드의 나무도 게임 본래의 나무와 같은 방식으로 만드는 것이면 자를 수 있습니다.",
        "Corta madera, con energía, en lo que se elige en su pantalla. Los troncos y los tablones se ajustan aparte, cada uno en su pestaña; de fábrica, un tronco se descorteza y los tablones se cortan en losas. Haz clic en una forma de una pestaña: un tronco da un tronco sin corteza, un leño, un leño sin corteza, tablones, un estante o un soporte de Nookworks, o cualquier cosa que den los tablones, cortada directamente del tronco; los tablones dan escaleras, losas, una valla, una puerta de valla, una puerta, una trampilla, una placa de presión, un botón, un cartel, palos, o sillas, taburetes, bancos y escritorios de Nookworks. Bajo las formas, Tipo de madera: con Cualquiera, cada madera se corta en la forma en su propio tipo - tablones de roble en escaleras de roble, de abedul en escaleras de abedul; con Una, solo se hace la madera en la que hagas clic al lado, y no se admite ninguna otra. Lo que toma y da cada corte va acorde a su madera y se ve al pie de la pantalla: escaleras una por una y una losa dos, como en un cortapiedras, y un tronco cuenta como sus cuatro tablones (un bloque de bambú, dos). La madera entra por arriba o por los lados, y solo se admite la que puede convertirse en lo elegido, así que las tolvas o una cinta que lo alimenten se quedan con el resto. Lo que corta sale por abajo - al contenedor de debajo, o soltado debajo. Veinte tics por corte a 10 FE/t; un engranaje acelerador lo hace más rápido, con la energía de los engranajes. También corta las maderas de otros mods, si se fabrican como las del propio juego.",
        "На энергии режет дерево в то, что выбрано на его экране. Брёвна и доски настраиваются отдельно, каждое на своей вкладке; поначалу бревно обтёсывается, а доски режутся на плиты. Щёлкните форму на вкладке: из бревна выходят обтёсанное бревно, древесина, обтёсанная древесина, доски, полка или опора Nookworks — или всё, что выходит из досок, прямо из бревна; из досок — ступеньки, плиты, забор, ворота, дверь, люк, нажимная пластина, кнопка, табличка, палки или стулья, табуреты, скамьи и письменные столы Nookworks. Под формами — порода дерева: «Любая» режет каждое дерево в форму своей породы — дубовые доски в дубовые ступеньки, берёзовые в берёзовые; «Одна» делает только то дерево, что щёлкнуто рядом, и другого не принимает. Сколько резка берёт и даёт — по стоимости дерева, и это видно внизу экрана: ступеньки одна за одну, плита — две, как у камнереза, а бревно считается за свои четыре доски (блок бамбука — за две). Дерево подаётся сверху или сбоку, и принимается только то, из чего выходит выбранное, так что остальное остаётся в воронках или на ленте, которые его загружают. Нарезанное выходит снизу — в контейнер под ним или просто вниз. Двадцать тиков на резку при 10 FE/t; ускоряющая шестерня делает его быстрее, с расходом энергии шестерён. Дерево из других модов тоже режется, если оно создаётся так же, как дерево самой игры.",
        "Corta madeira, com energia, no que for escolhido na sua tela. Troncos e tábuas são ajustados à parte, cada um na sua aba; de fábrica, um tronco é descascado e as tábuas viram lajes. Clique numa forma de uma aba: um tronco vira tronco descascado, madeira, madeira descascada, tábuas, uma prateleira ou um suporte do Nookworks, ou qualquer coisa que as tábuas viram, cortada direto do tronco; as tábuas viram escadas, lajes, uma cerca, um portão, uma porta, um alçapão, uma placa de pressão, um botão, uma placa, gravetos, ou cadeiras, banquinhos, bancos e escrivaninhas do Nookworks. Sob as formas, Tipo de madeira: com Qualquer, cada madeira é cortada na forma no seu próprio tipo - tábuas de carvalho em escadas de carvalho, de bétula em escadas de bétula; com Uma, só é feita a madeira clicada ao lado, e nenhuma outra é aceita. O que cada corte pega e dá condiz com a madeira e aparece no pé da tela: escadas uma por uma e uma laje duas, como num cortador de pedras, e um tronco conta como as suas quatro tábuas (um bloco de bambu, duas). A madeira entra por cima ou pelos lados, e só é aceita a que pode virar o que foi escolhido, então um funil ou uma esteira que o alimenta fica com o resto. O que ele corta sai por baixo - no recipiente de baixo, ou solto embaixo. Vinte ticks por corte a 10 FE/t; uma engrenagem aceleradora o deixa mais rápido, com a energia das engrenagens. Madeiras de outros mods também são cortadas, se forem fabricadas como as do próprio jogo."),
}
