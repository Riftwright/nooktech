"""The lava line's texts (the Lava Pipe, the Lava Tank, the Arc Furnace's melting), merged into tools/gen_lang.py's table.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. Nookworks' things by its own names in each
language (gen_lang's check_names): its Copper Pipe 銅管, 铜管, 銅管, 구리 파이프, Tubería de cobre, Медная труба, Cano de
Cobre; its Wrench レンチ, 扳手, 扳手, 렌치, Llave inglesa, Гаечный ключ, Chave Inglesa; its Generator 発電機, 发电机, 發電機,
발전기, Generador, Генератор, Gerador. The game's lava by the game's own word: 溶岩, 熔岩, 熔岩, 용암, lava, лава, lava.
The pipe and the tank are named as Nookworks names its Mercury Pipe and Mercury Tank, for what they carry: 水銀パイプ,
水银管道, 水銀管道, 수은 파이프, Tubería de mercurio, Ртутная труба, Cano de Mercúrio.
"""

T = {
    "block.nooktech.lava_pipe": ("Lava Pipe", "溶岩パイプ", "熔岩管道", "熔岩管道", "용암 파이프", "Tubería de lava", "Лавовая труба", "Cano de Lava"),
    "block.nooktech.lava_tank": ("Lava Tank", "溶岩タンク", "熔岩储罐", "熔岩儲罐", "용암 탱크", "Tanque de lava", "Лавовый бак", "Tanque de Lava"),
    # a machine's tank of lava in its screen (machine.TankKind.LAVA): the game's own word, kept here so every language the
    # add-on is written in has it wherever the game's own file is not at hand
    "gui.nooktech.tank.lava": ("Lava", "溶岩", "熔岩", "熔岩", "용암", "Lava", "Лава", "Lava"),
    # Jade: one tank, or a column of them, as one (args: tanks, amount, capacity)
    "gui.nooktech.lava_tank": ("Holds %2$s / %3$s mB", "%2$s / %3$s mB", "%2$s / %3$s mB", "%2$s / %3$s mB", "%2$s / %3$s mB",
                               "Contiene %2$s / %3$s mB", "Внутри %2$s / %3$s mB", "Contém %2$s / %3$s mB"),
    "gui.nooktech.lava_tank.empty": ("Empty (holds %2$s mB)", "空（容量 %2$s mB）", "空（容量 %2$s mB）", "空（容量 %2$s mB）",
                                     "비어 있음 (용량 %2$s mB)", "Vacío (caben %2$s mB)", "Пуст (вмещает %2$s mB)", "Vazio (cabem %2$s mB)"),
    "gui.nooktech.lava_tank.column": ("%s tanks stacked: %s / %s mB", "%s段：%s / %s mB", "%s 段：%s / %s mB", "%s 段：%s / %s mB",
                                      "%s단: %s / %s mB", "%s tanques apilados: %s / %s mB", "Баков в столбе: %s; %s / %s mB",
                                      "%s tanques empilhados: %s / %s mB"),
    "gui.nooktech.lava_tank.column.empty": ("%s tanks stacked: empty (holds %s mB)", "%s段：空（容量 %s mB）", "%s 段：空（容量 %s mB）",
                                            "%s 段：空（容量 %s mB）", "%s단: 비어 있음 (용량 %s mB)",
                                            "%s tanques apilados: vacíos (caben %s mB)", "Баков в столбе: %s; пусто (вмещает %s mB)",
                                            "%s tanques empilhados: vazios (cabem %s mB)"),
    # a bucket refused: the Large Experience Tank's own words, the column's figures
    "message.nooktech.lava_tank.too_little": ("Not enough in the tank for that (%s / %s mB)", "タンクの中身が足りません（%s / %s mB）",
                                              "储罐里的量不够（%s / %s mB）", "儲罐裡的量不夠（%s / %s mB）",
                                              "탱크에 든 양이 부족합니다 (%s / %s mB)", "No hay suficiente en el tanque para eso (%s / %s mB)",
                                              "В баке для этого мало лавы (%s / %s mB)", "Não há o bastante no tanque para isso (%s / %s mB)"),
    "message.nooktech.lava_tank.no_room": ("No room in the tank for that (%s / %s mB)", "タンクに入りきりません（%s / %s mB）",
                                           "储罐里放不下（%s / %s mB）", "儲罐裡放不下（%s / %s mB）",
                                           "탱크에 들어갈 공간이 없습니다 (%s / %s mB)", "No cabe eso en el tanque (%s / %s mB)",
                                           "В баке нет для этого места (%s / %s mB)", "Não há espaço no tanque para isso (%s / %s mB)"),
    # the item's lines
    "tooltip.nooktech.lava_tank.empty": ("Empty (holds %s mB)", "空（容量 %s mB）", "空（容量 %s mB）", "空（容量 %s mB）",
                                         "비어 있음 (용량 %s mB)", "Vacío (caben %s mB)", "Пуст (вмещает %s mB)", "Vazio (cabem %s mB)"),
    "tooltip.nooktech.lava_tank.holds": ("Holds %s / %s mB of lava", "溶岩 %s / %s mB", "熔岩 %s / %s mB", "熔岩 %s / %s mB",
                                         "용암 %s / %s mB", "Contiene %s / %s mB de lava", "Лавы %s / %s mB", "Contém %s / %s mB de lava"),
    "tooltip.nooktech.lava_tank.keeps": ("Keeps what it holds when broken", "壊しても中身はそのまま", "破坏后内容物会保留", "破壞後內容物會保留",
                                         "부숴도 내용물이 남습니다", "Conserva su contenido al romperlo", "Сохраняет содержимое, если его сломать",
                                         "Mantém o conteúdo ao ser quebrado"),
    # the Arc Furnace's tank of lava: where it goes, and what to do when it is full
    "gui.nooktech.hint.arc_furnace.0": ("Drawn off by a Lava Pipe set to pull", "「吸い出し」にした溶岩パイプで抜き取れます", "可用设为抽取的熔岩管道抽出",
                                        "可用設為抽取的熔岩管道抽出", "끌어오기로 바꾼 용암 파이프로 빼낼 수 있음",
                                        "Se saca con una Tubería de lava puesta a extraer", "Откачивается лавовой трубой на вытягивание",
                                        "Retirada por um Cano de Lava ajustado para puxar"),
    # the lava tank the add-on gives Nookworks' Generator: when it is burnt, as the Generator's own tank says of its fuel
    "gui.nooktech.generator.lava.hint": ("Burned when the fuel slot is empty and no liquid fuel is left",
                                         "燃料スロットが空で、液体燃料もないときに燃やします", "燃料槽为空且没有液体燃料时燃烧",
                                         "燃料槽為空且沒有液體燃料時燃燒", "연료 슬롯이 비고 액체 연료도 없으면 태웁니다",
                                         "Se quema cuando la ranura de combustible está vacía y no queda combustible líquido",
                                         "Сжигается, когда слот топлива пуст и жидкого топлива не осталось",
                                         "Queimada quando o espaço de combustível está vazio e não resta combustível líquido"),
    # on Nookworks' Generator, while the lava line is to be had: the tank the add-on gives it (compat.recipes.TecInfoPages)
    "jei.nooktech.info.generator_lava": (
        "With Nook Technology installed it has a tank for lava beside its liquid fuel: four buckets, filled by a Lava Pipe or with a Lava Bucket in the Liquids tab. It burns the lava when its fuel slot is empty and no liquid fuel is left, a bucket for as long as a Lava Bucket in the slot.",
        "Nook Technologyを入れていると、液体燃料のとなりに溶岩のタンク（バケツ4杯分）が付きます。溶岩パイプか、液体タブの溶岩入りバケツで入れます。燃料スロットが空で液体燃料もないときに燃やし、バケツ1杯で、燃料スロットに溶岩入りバケツを入れたときと同じ時間だけ燃えます。",
        "安装 Nook Technology 后，它在液体燃料旁多出一个装熔岩的储罐（4 桶）：用熔岩管道或在“液体”标签页中用熔岩桶加入。燃料槽为空且没有液体燃料时燃烧熔岩，一桶的燃烧时间与燃料槽中的一个熔岩桶相同。",
        "安裝 Nook Technology 後，它在液體燃料旁多出一個裝熔岩的儲罐（4 桶）：用熔岩管道或在「液體」分頁中用熔岩桶加入。燃料槽為空且沒有液體燃料時燃燒熔岩，一桶的燃燒時間與燃料槽中的一個熔岩桶相同。",
        "Nook Technology를 설치하면 액체 연료 옆에 용암을 담는 탱크(양동이 4개 분량)가 생깁니다. 용암 파이프나 '액체' 탭의 용암 양동이로 넣습니다. 연료 슬롯이 비고 액체 연료도 없으면 용암을 태우며, 양동이 하나로 연료 슬롯에 넣은 용암 양동이와 같은 시간 동안 탑니다.",
        "Con Nook Technology instalado tiene un tanque de lava junto a su combustible líquido: cuatro cubos, que entran por una Tubería de lava o con un cubo de lava en la pestaña Líquidos. Quema la lava cuando la ranura de combustible está vacía y no queda combustible líquido; un cubo dura lo mismo que un cubo de lava en la ranura.",
        "С Nook Technology у него рядом с жидким топливом есть бак для лавы: четыре ведра, которые подаются по лавовой трубе или ведром лавы на вкладке «Жидкости». Лава сжигается, когда слот топлива пуст и жидкого топлива не осталось; ведро горит столько же, сколько ведро лавы в слоте.",
        "Com Nook Technology instalado ele tem um tanque de lava ao lado do combustível líquido: quatro baldes, que entram por um Cano de Lava ou com um Balde de Lava na aba Líquidos. Ele queima a lava quando o espaço de combustível está vazio e não resta combustível líquido; um balde dura o mesmo que um Balde de Lava no espaço."),
    "gui.nooktech.status.arc_furnace.tank_full.detail": (
        "Its tank is full of lava: draw it off with a Lava Pipe set to pull (sneak and use the Wrench on its side), or into a bucket in the Liquids tab",
        "タンクが溶岩で満杯です。溶岩パイプの面を、スニークしながらレンチで「吸い出し」にして抜くか、液体タブのバケツで抜き取ってください",
        "储罐已装满熔岩：潜行并用扳手把熔岩管道的那一面设为抽取来抽走，或在液体标签页中用桶取出",
        "儲罐已裝滿熔岩：潛行並用扳手把熔岩管道的那一面設為抽取來抽走，或在液體分頁中用桶取出",
        "탱크가 용암으로 가득 찼습니다. 용암 파이프의 면을 웅크린 채 렌치로 끌어오기로 바꿔 빼내거나, 액체 탭의 양동이로 빼내세요",
        "Su tanque está lleno de lava: sácala con una Tubería de lava puesta a extraer (agáchate y usa la Llave inglesa en su lado), o con un cubo en la pestaña Líquidos",
        "Бак полон лавы: откачайте её лавовой трубой на вытягивание (крадучись, нажмите ключом на её сторону) или наберите ведром на вкладке «Жидкости»",
        "O tanque está cheio de lava: retire-a com um Cano de Lava ajustado para puxar (agache-se e use a Chave Inglesa no lado dele), ou com um balde na aba Líquidos"),
    # the recipe pages' note under a melt (arg: FE a tick)
    "jei.nooktech.note.melting": ("%s FE/t; the electrode is not worn", "%s FE/t・電極は減りません", "%s FE/t；电极不损耗", "%s FE/t；電極不損耗",
                                  "%s FE/t, 전극은 닳지 않음", "%s FE/t; el electrodo no se gasta", "%s FE/t; электрод не тратится",
                                  "%s FE/t; o eletrodo não se gasta"),
    "jei.nooktech.info.lava_pipe": (
        "A steel pipe lined with firebrick, for lava and nothing else. It is laid and set as Nookworks' Copper Pipe is - sneak and use the Wrench on a side to have it pull - and joins Lava Tanks, the Arc Furnace, a Generator and anything else that gives or takes lava; a Copper Pipe it does not join. Its sight ports glow while there is lava in it.",
        "耐火レンガを内張りした鋼鉄の管で、溶岩だけを運びます。置き方も設定もNookworksの銅管と同じで、スニークしながら面にレンチを使うと「吸い出し」になります。溶岩タンク・電気アーク炉・発電機など、溶岩を出し入れできるものにつながります。銅管とはつながりません。溶岩が入っている間は、のぞき窓が光ります。",
        "内衬耐火砖的钢管，只输送熔岩。铺设和设置都与 Nookworks 的铜管相同：潜行并用扳手点击某一面即可设为抽取。它能连接熔岩储罐、电弧炉、发电机以及其他能出入熔岩的方块；不与铜管相连。管内有熔岩时，观察窗会发光。",
        "內襯耐火磚的鋼管，只輸送熔岩。鋪設和設定都與 Nookworks 的銅管相同：潛行並用扳手點擊某一面即可設為抽取。它能連接熔岩儲罐、電弧爐、發電機以及其他能出入熔岩的方塊；不與銅管相連。管內有熔岩時，觀察窗會發光。",
        "내화 벽돌을 안에 댄 강철 파이프로, 용암만 나릅니다. 놓는 법과 설정은 Nookworks의 구리 파이프와 같아서, 웅크린 채 면에 렌치를 쓰면 끌어오기가 됩니다. 용암 탱크, 전기 아크로, 발전기 등 용암을 주고받는 것에 이어집니다. 구리 파이프와는 이어지지 않습니다. 안에 용암이 있는 동안에는 투시창이 빛납니다.",
        "Una tubería de acero revestida de ladrillo refractario, para lava y nada más. Se coloca y se ajusta como la Tubería de cobre de Nookworks - agáchate y usa la Llave inglesa en un lado para que extraiga - y se une a Tanques de lava, al Horno de arco, a un Generador y a todo lo que dé o tome lava; a una Tubería de cobre no se une. Sus mirillas brillan mientras tiene lava dentro.",
        "Стальная труба с огнеупорной футеровкой — для лавы и ни для чего другого. Кладётся и настраивается как медная труба Nookworks: крадучись, нажмите гаечным ключом на сторону, чтобы она вытягивала. Соединяется с лавовыми баками, дуговой печью, генератором и всем, что отдаёт или принимает лаву; с медной трубой не соединяется. Пока в ней есть лава, её смотровые окошки светятся.",
        "Um cano de aço revestido de tijolo refratário, para lava e nada mais. É colocado e ajustado como o Cano de Cobre do Nookworks - agache-se e use a Chave Inglesa em um lado para que ele puxe - e se liga a Tanques de Lava, ao Forno a Arco, a um Gerador e a tudo o que dá ou recebe lava; a um Cano de Cobre ele não se liga. Suas vigias brilham enquanto há lava nele."),
    "jei.nooktech.info.lava_tank": (
        "A steel tank lined with firebrick: 16,000 mB of lava, and nothing else. Lava Pipes and Lava Buckets fill and draw it. Lava Tanks set one on another, up to sixteen, are one tank: filled from the bottom up, drawn from the top down, read whole by a comparator. Broken, each keeps what it holds. It pours nothing out by itself: a Lava Pipe set to pull draws it.",
        "耐火レンガを内張りした鋼鉄のタンクです。溶岩だけを 16,000 mB ためられます。溶岩パイプと溶岩入りバケツで出し入れできます。縦に積んだ溶岩タンク（16段まで）はひとつのタンクになり、下から順に満たして上から順に抜き出し、コンパレーターは全体の量を読みます。壊してもそれぞれ中身はそのまま。自分からは流し出さないので、「吸い出し」にした溶岩パイプで抜き取ります。",
        "内衬耐火砖的钢制储罐：只装熔岩，容量 16,000 mB。可用熔岩管道和熔岩桶装入和取出。熔岩储罐上下叠放（最多 16 段）就成为一个储罐：从下往上装满，从上往下取出，比较器读取总量。破坏后各自保留内容物。它不会自己流出：要用设为抽取的熔岩管道抽出。",
        "內襯耐火磚的鋼製儲罐：只裝熔岩，容量 16,000 mB。可用熔岩管道和熔岩桶裝入和取出。熔岩儲罐上下疊放（最多 16 段）就成為一個儲罐：從下往上裝滿，從上往下取出，比較器讀取總量。破壞後各自保留內容物。它不會自己流出：要用設為抽取的熔岩管道抽出。",
        "내화 벽돌을 안에 댄 강철 탱크로, 용암만 16,000 mB 담습니다. 용암 파이프와 용암 양동이로 넣고 뺄 수 있습니다. 용암 탱크를 위아래로 쌓으면(16단까지) 하나의 탱크가 되어, 아래부터 채우고 위부터 빼내며 비교기는 전체 양을 읽습니다. 부숴도 각자 내용물이 남습니다. 스스로 흘려보내지는 않으니, 끌어오기로 바꾼 용암 파이프로 빼냅니다.",
        "Un tanque de acero revestido de ladrillo refractario: 16.000 mB de lava, y nada más. Las Tuberías de lava y los cubos de lava lo llenan y lo vacían. Los Tanques de lava puestos uno sobre otro, hasta dieciséis, son un solo tanque: se llenan de abajo arriba, se vacían de arriba abajo y un comparador lee el total. Al romperlo, cada uno conserva su contenido. No vierte nada por sí solo: lo vacía una Tubería de lava puesta a extraer.",
        "Стальной бак с огнеупорной футеровкой: 16 000 mB лавы и ничего другого. Его наполняют и опорожняют лавовые трубы и вёдра лавы. Лавовые баки, поставленные друг на друга (до шестнадцати), — один бак: наполняется снизу вверх, опорожняется сверху вниз, компаратор читает весь объём. Сломанный, каждый сохраняет своё содержимое. Сам он ничего не выливает: его откачивает лавовая труба на вытягивание.",
        "Um tanque de aço revestido de tijolo refratário: 16.000 mB de lava, e nada mais. Canos de Lava e Baldes de Lava o enchem e esvaziam. Tanques de Lava empilhados, até dezesseis, são um só tanque: enchem de baixo para cima, esvaziam de cima para baixo e um comparador lê o total. Quebrado, cada um mantém seu conteúdo. Não despeja nada sozinho: um Cano de Lava ajustado para puxar o esvazia."),
}
