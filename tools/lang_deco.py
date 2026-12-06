"""The catwalk's Wrench, its Steel Stairs' and its Steel Ladder's texts, merged into gen_lang.py's table (its
merge_extra_lang): each key with its eight, en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. The sides are
Nookworks' words for them (direction.nookworks.*), as its Wrench names a pipe's."""

T = {
    "block.nooktech.steel_stairs": ("Steel Stairs", "鋼鉄の階段", "钢楼梯", "鋼樓梯", "강철 계단", "Escaleras de acero", "Стальные ступеньки",
                                    "Escadas de Aço"),
    "block.nooktech.steel_ladder": ("Steel Ladder", "鋼鉄のはしご", "钢梯子", "鋼梯子", "강철 사다리", "Escalera de mano de acero",
                                    "Стальная лестница", "Escada de Mão de Aço"),
    "message.nooktech.conveyor_belt.slope.flat": ("Belt laid flat", "ベルトを平らにしました", "传送带已放平", "傳送帶已放平",
                                                  "벨트를 평평하게 했습니다", "Cinta en llano", "Лента ровно", "Esteira na horizontal"),
    "message.nooktech.conveyor_belt.slope.up": ("Belt climbing", "ベルトを上り坂にしました", "传送带改为上坡", "傳送帶改為上坡",
                                                "벨트를 오르막으로 했습니다", "Cinta en subida", "Лента вверх", "Esteira em subida"),
    "message.nooktech.conveyor_belt.slope.down": ("Belt descending", "ベルトを下り坂にしました", "传送带改为下坡", "傳送帶改為下坡",
                                                  "벨트를 내리막으로 했습니다", "Cinta en bajada", "Лента вниз", "Esteira em descida"),
    "message.nooktech.h_beam.splice_on": (
        "Spliced to the next beam", "隣のH形鋼と継ぎ板でつなぎました", "已用拼接板连接相邻的H型钢", "已用拼接板連接相鄰的H型鋼",
        "옆 H형강과 이음판으로 이었습니다", "Empalmada con la viga contigua", "Соединена накладками с соседней балкой",
        "Emendada à viga vizinha"),
    "message.nooktech.h_beam.splice_off": (
        "Splice taken off", "継ぎ板を外しました", "已拆下拼接板", "已拆下拼接板", "이음판을 뗐습니다", "Empalme quitado",
        "Накладки сняты", "Emenda retirada"),
    "message.nooktech.h_beam.splice_none": (
        "No beam in line at that end to splice to", "その端にはまっすぐ続くH形鋼がありません", "那一端没有可拼接的同向H型钢",
        "那一端沒有可拼接的同向H型鋼", "그쪽 끝에 일직선으로 이어지는 H형강이 없습니다",
        "No hay ninguna viga en línea en ese extremo", "С этого конца нет балки на одной линии",
        "Não há viga alinhada nessa ponta"),
    "message.nooktech.catwalk.rail_up": (
        "Handrail put up: %s (set by hand)", "手すりを付けました：%s（手動）", "已装上扶手：%s（手动）", "已裝上扶手：%s（手動）",
        "난간을 달았습니다: %s (수동)", "Barandilla puesta: %s (a mano)", "Перила поставлены: %s (вручную)", "Corrimão colocado: %s (à mão)"),
    "message.nooktech.catwalk.rail_down": (
        "Handrail taken down: %s (set by hand)", "手すりを外しました：%s（手動）", "已拆下扶手：%s（手动）", "已拆下扶手：%s（手動）",
        "난간을 뗐습니다: %s (수동)", "Barandilla quitada: %s (a mano)", "Перила сняты: %s (вручную)", "Corrimão retirado: %s (à mão)"),
    "message.nooktech.catwalk.rail_auto": (
        "Handrail back to automatic: %s", "手すりを自動に戻しました：%s", "扶手已恢复自动：%s", "扶手已恢復自動：%s",
        "난간을 자동으로 되돌렸습니다: %s", "Barandilla de nuevo automática: %s", "Перила снова сами по себе: %s",
        "Corrimão de volta ao automático: %s"),
    "jei.nooktech.info.catwalk_wrench": (
        "Right-click a catwalk with Nookworks' Wrench to put up or take down the handrail on the side you right-click (on its deck, the side nearest the point). A rail set by hand stays as it is whatever is built beside it; right-click that side again to leave it to the catwalk once more.",
        "Nookworksのレンチでキャットウォークを右クリックすると、右クリックした側の手すりを付けたり外したりできます（床を右クリックしたときは、いちばん近い側）。手で決めた手すりは、隣に何を置いても変わりません。同じ側をもう一度右クリックすると、自動に戻ります。",
        "用 Nookworks 的扳手右键点击检修步道，可以装上或拆下所点那一侧的扶手（点在步道板面上时，是离所点之处最近的一侧）。手动设定的扶手不管旁边放了什么都保持不变；再右键点击同一侧一次，就恢复为自动。",
        "用 Nookworks 的扳手對檢修步道按右鍵，可以裝上或拆下所點那一側的扶手（點在步道板面上時，是離所點之處最近的一側）。手動設定的扶手不管旁邊放了什麼都保持不變；再對同一側按一次右鍵，就恢復為自動。",
        "Nookworks의 렌치로 캣워크를 우클릭하면, 우클릭한 쪽의 난간을 달거나 뗄 수 있습니다(바닥을 우클릭하면 가장 가까운 쪽). 손으로 정한 난간은 옆에 무엇을 놓아도 그대로입니다. 같은 쪽을 한 번 더 우클릭하면 자동으로 돌아갑니다.",
        "Haz clic derecho en una Pasarela con la Llave inglesa de Nookworks para poner o quitar la barandilla del lado en que haces clic (en su suelo, el lado más cercano). Una barandilla puesta a mano se queda como está, se construya lo que se construya al lado; vuelve a hacer clic derecho en ese lado para dejarla otra vez a la Pasarela.",
        "Нажмите ПКМ по мосткам гаечным ключом Nookworks, чтобы поставить или снять перила со стороны, по которой нажали (по настилу — с ближайшей стороны). Перила, заданные вручную, остаются как есть, что бы ни построили рядом; нажмите ПКМ по той же стороне ещё раз, чтобы вернуть их мосткам.",
        "Clique direito numa passarela com a Chave Inglesa do Nookworks para pôr ou tirar o corrimão do lado clicado (clicando no piso, o lado mais próximo). Um corrimão definido à mão fica como está, seja o que for construído ao lado; clique direito de novo nesse lado para deixá-lo outra vez com a passarela.",
    ),
    "jei.nooktech.info.steel_stairs": (
        "Stairs in the catwalk's make: grating treads between steel stringers, set facing the way they climb. Handrails go up along both sides, except against a wall or another flight beside them. A catwalk at the foot and one a block up at the head open their rails to it, and a flight set a block up and on from another carries it on as one stair.",
        "キャットウォークと同じ作りの階段です。鋼の桁の間に格子の踏み板が並び、上る向きに置きます。手すりは両側に付きます（壁や隣の階段に接する側を除く）。下の端と、1段上の上の端にキャットウォークを置くと、どちらも階段の側の手すりが開きます。1ブロック上・1ブロック先に同じ向きで続けて置くと、1本の長い階段になります。",
        "与检修步道同一做法的楼梯：钢梁之间排着格栅踏板，朝攀登的方向放置。两侧都会立起扶手（靠墙或旁边另有楼梯的一侧除外）。在下端放一块检修步道、在高一格的上端再放一块，两者都会朝楼梯打开扶手。在高一格、前一格处朝同一方向接着放，就连成一段长楼梯。",
        "與檢修步道同一做法的樓梯：鋼樑之間排著格柵踏板，朝攀登的方向放置。兩側都會立起扶手（靠牆或旁邊另有樓梯的一側除外）。在下端放一塊檢修步道、在高一格的上端再放一塊，兩者都會朝樓梯打開扶手。在高一格、前一格處朝同一方向接著放，就連成一段長樓梯。",
        "캣워크와 같은 방식으로 만든 계단입니다. 강철 보 사이에 격자 디딤판이 놓이며, 올라가는 방향으로 놓습니다. 난간은 양쪽에 세워집니다(벽이나 옆 계단에 닿는 쪽은 빼고). 아래 끝과 한 칸 위의 위 끝에 캣워크를 놓으면 둘 다 계단 쪽 난간이 열립니다. 한 칸 위, 한 칸 앞에 같은 방향으로 이어 놓으면 하나의 긴 계단이 됩니다.",
        "Escaleras hechas como la Pasarela: peldaños de rejilla entre zancas de acero, colocadas mirando hacia donde suben. Llevan barandilla en ambos lados, salvo contra una pared u otro tramo al lado. Una Pasarela al pie y otra un bloque más arriba en la cabeza abren sus barandillas hacia ellas, y un tramo puesto un bloque arriba y adelante de otro lo continúa como una sola escalera.",
        "Ступеньки той же работы, что и мостки: решётчатые проступи между стальными косоурами; ставятся лицом туда, куда ведут вверх. Перила встают с обеих сторон, кроме стороны у стены или у соседнего пролёта. Мостки у нижнего конца и мостки на блок выше у верхнего открывают к ним свои перила, а пролёт, поставленный на блок выше и дальше другого, продолжает его одним маршем ступенек.",
        "Escadas feitas como a passarela: degraus de grade entre longarinas de aço, colocadas viradas para onde sobem. Têm corrimão dos dois lados, menos contra uma parede ou outro lance ao lado. Uma passarela no pé e outra um bloco acima no topo abrem os corrimãos para elas, e um lance posto um bloco acima e à frente de outro o continua como uma só escada.",
    ),
    "jei.nooktech.info.steel_ladder": (
        "A steel ladder, climbed as vanilla's ladder is. A catwalk leaves its rail open where a ladder stands beside it or comes up to it from below.",
        "鋼鉄製のはしごです。バニラのはしごと同じように登れます。キャットウォークは、横にはしごがある側や、下からはしごが上がってくる側の手すりを開けます。",
        "钢制的梯子，和原版梯子一样攀爬。检修步道在旁边有梯子、或梯子从下方爬上来的一侧会打开扶手。",
        "鋼製的梯子，和原版梯子一樣攀爬。檢修步道在旁邊有梯子、或梯子從下方爬上來的一側會打開扶手。",
        "강철 사다리입니다. 바닐라 사다리와 똑같이 오릅니다. 캣워크는 옆에 사다리가 있거나 아래에서 사다리가 올라오는 쪽의 난간을 엽니다.",
        "Una Escalera de mano de acero; se sube como la de vanilla. Una Pasarela deja abierta su barandilla donde hay una escalera de mano al lado o una que sube hasta ella desde abajo.",
        "Стальная лестница; по ней лазят, как по обычной. Мостки оставляют перила открытыми там, где рядом стоит лестница или она поднимается к ним снизу.",
        "Uma escada de mão de aço, que se sobe como a do jogo base. Uma passarela deixa o corrimão aberto onde há uma escada de mão ao lado ou uma que sobe até ela por baixo.",
    ),
    # the H-Beam's and the Primed H-Beam's hint (client/TecHintTooltips): the Wrench's splice, which nothing on the beam shows
    "tooltip.nooktech.hint.h_beam": (
        "Right-click near its end with Nookworks' Wrench to splice it to the beam in line",
        "レンチで端の近くを右クリックすると、隣のH形鋼と継ぎ板でつなぎます",
        "用扳手右键点击靠近一端处，就用拼接板和同向的H型钢连起来",
        "用扳手對靠近一端處按右鍵，就用拼接板和同向的H型鋼連起來",
        "렌치로 끝 가까이를 우클릭하면 옆 H형강과 이음판으로 잇습니다",
        "Un clic derecho con la Llave inglesa de Nookworks cerca del extremo la empalma con la viga en línea",
        "ПКМ гаечным ключом Nookworks у конца скрепляет её накладками с балкой на одной линии",
        "Um clique direito com a Chave Inglesa do Nookworks perto da ponta a emenda à viga alinhada",
    ),
}
