"""The catwalk's Wrench, its Steel Stairs' and its Steel Ladder's texts, merged into gen_lang.py's table (its
merge_extra_lang): each key with its eight, en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. The sides are
Nookworks' words for them (direction.nookworks.*), as its Wrench names a pipe's."""

T = {
    "block.nooktech.steel_stairs": ("Steel Stairs", "鋼鉄の階段", "钢楼梯", "鋼樓梯", "강철 계단", "Escaleras de acero", "Стальные ступеньки",
                                    "Escadas de Aço"),
    "block.nooktech.steel_ladder": ("Steel Ladder", "鋼鉄のはしご", "钢梯子", "鋼梯子", "강철 사다리", "Escalera de mano de acero",
                                    "Стальная лестница", "Escada de Mão de Aço"),
    "block.nooktech.steel_brace": ("Steel Brace", "鋼鉄の筋交い", "钢斜撑", "鋼斜撐", "강철 가새", "Riostra de acero", "Стальной раскос",
                                   "Contraventamento de Aço"),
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
        "Stairs in the catwalk's make: grating treads between steel stringers, set facing the way they climb. Handrails go up along both sides, except against a wall or another flight beside them. A catwalk at the foot and one a block up at the head open their rails to it, and a flight set a block up and on from another carries it on as one stair. Right-click a stair with more Steel Stairs to carry its flight on: on its upper half the next goes a block up and on, past the top of the flight; on its lower half, a block down and back, past its foot; on its outer side, beside it, for a wider stair. A stair placed beside a catwalk, a block below it, climbs up to it. Sneak to place them as any other block. Where a stair will go is shown before you place it.",
        "キャットウォークと同じ作りの階段です。鋼の桁の間に格子の踏み板が並び、上る向きに置きます。手すりは両側に付きます（壁や隣の階段に接する側を除く）。下の端と、1段上の上の端にキャットウォークを置くと、どちらも階段の側の手すりが開きます。1ブロック上・1ブロック先に同じ向きで続けて置くと、1本の長い階段になります。鋼鉄の階段を持って階段を右クリックすると、続きの段を置けます。上半分なら1ブロック上・1ブロック先へ、下半分なら1ブロック下・1ブロック手前へ、つながった階段の端を越えて置かれます。外側の横の面なら隣に置かれ、幅の広い階段になります。キャットウォークの1ブロック下の隣に置いた階段は、そのキャットウォークへ上る向きになります。スニークしながら置くと、ふつうのブロックと同じ置き方になります。置く前に、置かれる場所が表示されます。",
        "与检修步道同一做法的楼梯：钢梁之间排着格栅踏板，朝攀登的方向放置。两侧都会立起扶手（靠墙或旁边另有楼梯的一侧除外）。在下端放一块检修步道、在高一格的上端再放一块，两者都会朝楼梯打开扶手。在高一格、前一格处朝同一方向接着放，就连成一段长楼梯。手持钢楼梯右键点击楼梯，可以接着放下一段：点在上半部，就放在高一格、前一格处，越过这段楼梯的顶端；点在下半部，就放在低一格、后一格处，越过它的底端；点在外侧面，就放在旁边，成为更宽的楼梯。放在检修步道旁边、比它低一格处的楼梯，会朝那块检修步道向上。潜行时则和普通方块一样放置。放置之前会显示楼梯将放在哪里。",
        "與檢修步道同一做法的樓梯：鋼樑之間排著格柵踏板，朝攀登的方向放置。兩側都會立起扶手（靠牆或旁邊另有樓梯的一側除外）。在下端放一塊檢修步道、在高一格的上端再放一塊，兩者都會朝樓梯打開扶手。在高一格、前一格處朝同一方向接著放，就連成一段長樓梯。手持鋼樓梯對樓梯按右鍵，可以接著放下一段：點在上半部，就放在高一格、前一格處，越過這段樓梯的頂端；點在下半部，就放在低一格、後一格處，越過它的底端；點在外側面，就放在旁邊，成為更寬的樓梯。放在檢修步道旁邊、比它低一格處的樓梯，會朝那塊檢修步道向上。潛行時則和普通方塊一樣放置。放置之前會顯示樓梯將放在哪裡。",
        "캣워크와 같은 방식으로 만든 계단입니다. 강철 보 사이에 격자 디딤판이 놓이며, 올라가는 방향으로 놓습니다. 난간은 양쪽에 세워집니다(벽이나 옆 계단에 닿는 쪽은 빼고). 아래 끝과 한 칸 위의 위 끝에 캣워크를 놓으면 둘 다 계단 쪽 난간이 열립니다. 한 칸 위, 한 칸 앞에 같은 방향으로 이어 놓으면 하나의 긴 계단이 됩니다. 강철 계단을 들고 계단을 우클릭하면 다음 단을 이어 놓습니다. 위쪽 절반이면 한 칸 위·한 칸 앞, 아래쪽 절반이면 한 칸 아래·한 칸 뒤에, 이어진 계단의 끝을 지나 놓이고, 바깥 옆면이면 옆에 놓여 더 넓은 계단이 됩니다. 캣워크 옆, 캣워크보다 한 칸 아래에 놓은 계단은 그 캣워크로 올라가는 방향이 됩니다. 웅크린 채 놓으면 일반 블록처럼 놓입니다. 놓기 전에 계단이 놓일 자리가 표시됩니다.",
        "Escaleras hechas como la Pasarela: peldaños de rejilla entre zancas de acero, colocadas mirando hacia donde suben. Llevan barandilla en ambos lados, salvo contra una pared u otro tramo al lado. Una Pasarela al pie y otra un bloque más arriba en la cabeza abren sus barandillas hacia ellas, y un tramo puesto un bloque arriba y adelante de otro lo continúa como una sola escalera. Haz clic derecho en un tramo con más Escaleras de acero para continuarlo: en su mitad superior, el siguiente va un bloque arriba y adelante, pasado el final de la escalera; en su mitad inferior, un bloque abajo y atrás, pasado su pie; en su lado exterior, al lado, para una escalera más ancha. Un tramo puesto junto a una Pasarela, un bloque por debajo, sube hacia ella. Agáchate para colocarlas como cualquier otro bloque. Antes de colocarlo, se muestra dónde irá.",
        "Ступеньки той же работы, что и мостки: решётчатые проступи между стальными косоурами; ставятся лицом туда, куда ведут вверх. Перила встают с обеих сторон, кроме стороны у стены или у соседнего пролёта. Мостки у нижнего конца и мостки на блок выше у верхнего открывают к ним свои перила, а пролёт, поставленный на блок выше и дальше другого, продолжает его одним маршем ступенек. ПКМ стальными ступеньками по пролёту продолжает марш: по верхней половине следующий встаёт на блок выше и дальше, за концом марша; по нижней — на блок ниже и ближе, за его основанием; по внешней стороне — рядом, и лестница становится шире. Пролёт, поставленный рядом с мостками на блок ниже их, ведёт вверх к ним. Крадитесь, чтобы ставить их как обычный блок. Где встанет пролёт, видно до установки.",
        "Escadas feitas como a passarela: degraus de grade entre longarinas de aço, colocadas viradas para onde sobem. Têm corrimão dos dois lados, menos contra uma parede ou outro lance ao lado. Uma passarela no pé e outra um bloco acima no topo abrem os corrimãos para elas, e um lance posto um bloco acima e à frente de outro o continua como uma só escada. Clique direito num lance com mais Escadas de Aço para continuá-lo: na metade de cima, o próximo vai um bloco acima e à frente, depois do topo da escada; na metade de baixo, um bloco abaixo e atrás, depois do pé; no lado de fora, ao lado, para uma escada mais larga. Um lance posto ao lado de uma passarela, um bloco abaixo dela, sobe até ela. Agache para colocá-las como qualquer outro bloco. Antes de colocar, aparece onde ele vai ficar.",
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
    "tooltip.nooktech.hint.steel_brace": (
        "Right-click a brace with another to carry it on diagonally; met at both ends, it is crossed into an X",
        "筋交いを筋交いで右クリックすると斜めに伸び、両端が届くと交差する側も伸びて×形になります",
        "用斜撑右键点击斜撑可沿对角线延伸；两端都抵住后，再点击会交叉成X形",
        "用斜撐對斜撐按右鍵可沿對角線延伸；兩端都抵住後，再按會交叉成X形",
        "가새로 가새를 우클릭하면 대각선으로 이어지고, 양 끝이 닿으면 교차하는 쪽도 이어져 X자가 됩니다",
        "Clic derecho en una riostra con otra para prolongarla en diagonal; con los dos extremos apoyados, se cruza en X",
        "ПКМ раскосом по раскосу продолжает его по диагонали; упёршись обоими концами, он скрещивается в X",
        "Clique direito num contraventamento com outro para continuá-lo na diagonal; com as duas pontas apoiadas, ele se cruza em X",
    ),
    "jei.nooktech.info.steel_brace": (
        "A diagonal of angle steel for the bays between H-beams. It starts from the corner you click: set against a column's side it rises from the lower half and falls from the upper half; on a floor or under a beam it runs away from the side you click. Sneak while setting it to lay it flat, for a floor or a roof. Right-click a brace with another to carry its line on, up to 12 blocks at a time from the one you click. Once both ends have met something, the next ones cross it into an X. Sneak and right-click a brace to cross it in that block. Where an end meets an H-beam, a solid block or a Catwalk's deck, it is bolted to a plate.",
        "H形鋼の間に斜めに渡す、山形鋼の部材です。クリックした角から伸びます。柱の側面の下半分に置くと上り、上半分に置くと下りになります。床や梁の下では、クリックした側の端から斜めに伸びます。スニークしながら置くと、床や屋根用に水平に寝かせられます。筋交いを別の筋交いで右クリックすると、その線の先に続けて伸ばせます（クリックした所から12ブロック先まで）。両端が何かに届くと、その次からは交差する側が伸びて×形になります。スニークしながら筋交いを右クリックすると、そのブロックの中で交差させます。端がH形鋼・固いブロック・キャットウォークの床に届くと、継ぎ板とボルトで留まります。",
        "架在H型钢之间的对角角钢。它从你点击的那个角伸出：贴在立柱侧面的下半部放置时向上，上半部放置时向下；放在地面上或横梁下方时，从你点击的一侧斜向伸出。潜行放置则水平放平，用于楼板或屋顶。用斜撑右键点击斜撑，可接着这条线延伸，最远到点击处的12格之外。两端都抵住后，再点击就会交叉成X形。潜行右键点击斜撑，会在该方块内交叉。端部碰到H型钢、完整方块或检修步道的底面时，会用连接板和螺栓固定。",
        "架在H型鋼之間的對角角鋼。它從你點擊的那個角伸出：貼在立柱側面的下半部放置時向上，上半部放置時向下；放在地面上或橫樑下方時，從你點擊的一側斜向伸出。潛行放置則水平放平，用於樓板或屋頂。用斜撐對斜撐按右鍵，可接著這條線延伸，最遠到點擊處的12格之外。兩端都抵住後，再按就會交叉成X形。潛行對斜撐按右鍵，會在該方塊內交叉。端部碰到H型鋼、完整方塊或檢修步道的底面時，會用連接板和螺栓固定。",
        "H형강 사이에 비스듬히 걸치는 앵글 강재입니다. 클릭한 모서리에서 뻗어 나갑니다. 기둥 옆면의 아래쪽 절반에 놓으면 올라가고 위쪽 절반에 놓으면 내려갑니다. 바닥이나 보 아래에서는 클릭한 쪽 끝에서 비스듬히 뻗습니다. 웅크린 채 놓으면 바닥이나 지붕용으로 수평으로 눕습니다. 가새로 다른 가새를 우클릭하면 그 선을 이어 갑니다(클릭한 곳에서 12블록까지). 양 끝이 무언가에 닿으면 그다음부터는 교차하는 쪽이 이어져 X자가 됩니다. 웅크린 채 가새를 우클릭하면 그 블록 안에서 교차시킵니다. 끝이 H형강, 단단한 블록, 캣워크 바닥에 닿으면 이음판과 볼트로 고정됩니다.",
        "Una diagonal de angular de acero para los vanos entre vigas en H. Sale de la esquina en la que haces clic: contra el lado de un pilar, sube desde la mitad inferior y baja desde la superior; en un suelo o bajo una viga, parte del lado en el que haces clic. Agáchate al colocarla para tumbarla, para un suelo o un tejado. Haz clic derecho en una riostra con otra para prolongar su línea, hasta 12 bloques desde la que tocas. Cuando los dos extremos han topado con algo, las siguientes la cruzan en X. Agáchate y haz clic derecho en una riostra para cruzarla en ese bloque. Donde un extremo toca una viga en H, un bloque sólido o el piso de una Pasarela, queda atornillado a una placa.",
        "Диагональ из стального уголка для пролётов между двутавровыми балками. Она идёт от того угла, по которому вы нажали: у боковой стороны колонны поднимается от нижней половины и спускается от верхней; на полу или под балкой уходит от той стороны, где вы нажали. Крадитесь при установке, чтобы положить её плашмя — для перекрытия или крыши. ПКМ раскосом по раскосу продолжает его линию, до 12 блоков от нажатого. Когда оба конца во что-то упёрлись, следующие скрещивают его в X. Крадитесь и нажмите ПКМ по раскосу, чтобы скрестить его в этом блоке. Где конец встречает двутавровую балку, твёрдый блок или настил мостков, он крепится болтами к пластине.",
        "Uma diagonal de cantoneira de aço para os vãos entre vigas H. Ela parte do canto em que você clica: no lado de uma coluna, sobe a partir da metade de baixo e desce a partir da de cima; num piso ou sob uma viga, parte do lado em que você clica. Agache ao colocá-la para deitá-la, para um piso ou telhado. Clique direito num contraventamento com outro para continuar a linha, até 12 blocos a partir daquele em que clicou. Quando as duas pontas encontram algo, os próximos o cruzam em X. Agache e clique direito num contraventamento para cruzá-lo naquele bloco. Onde uma ponta encontra uma viga H, um bloco sólido ou o piso de uma Passarela, ela é aparafusada a uma chapa.",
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
