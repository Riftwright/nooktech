"""The Solar Trough's texts (the user, 2026-12-01: 「ソーラー発電機ほしいな」; settled 2026-12-02), merged into
tools/gen_lang.py's table as the other lang_*.py are: its name, its hint, why it makes what it makes (an empty hand's
readout and Jade's), its JEI page, its part switch, and its engine's sound (a vanilla one played low and quiet, as
Nookworks' Diesel Generator's is: the beacon's hum, deep - a dynamo turning).

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    "block.nooktech.solar_trough": ("Solar Trough", "太陽熱発電機", "太阳能槽式发电机", "太陽能槽式發電機", "태양열 발전기",
                                    "Colector solar cilindroparabólico", "Солнечный желоб", "Coletor Solar Parabólico"),
    "tooltip.nooktech.hint.solar_trough": (
        "Follows the sun and makes power by day under open sky",
        "太陽を追って向きを変え、空の下で昼間に発電します",
        "追随太阳转动，在露天下于白天发电",
        "追隨太陽轉動，在露天下於白天發電",
        "해를 따라 돌며, 하늘 아래에서 낮에 발전합니다",
        "Sigue al sol y genera energía de día a cielo abierto",
        "Следит за солнцем и вырабатывает энергию днём под открытым небом",
        "Segue o sol e gera energia de dia a céu aberto",
    ),

    # why it makes what it makes, read by an empty hand and Jade
    "gui.nooktech.solar_trough.sun": ("Making %s FE/t in the sun", "日射で発電中：%s FE/t", "日照发电中：%s FE/t", "日照發電中：%s FE/t",
                                      "햇빛으로 발전 중: %s FE/t", "Generando %s FE/t al sol", "Вырабатывает %s FE/t на солнце",
                                      "Gerando %s FE/t ao sol"),
    "gui.nooktech.solar_trough.low_sun": ("Making %s FE/t: the sun is low", "発電中：%s FE/t（日が低い）", "发电中：%s FE/t（太阳低）",
                                          "發電中：%s FE/t（太陽低）", "발전 중: %s FE/t (해가 낮음)", "Generando %s FE/t: el sol está bajo",
                                          "Вырабатывает %s FE/t: солнце низко", "Gerando %s FE/t: o sol está baixo"),
    "gui.nooktech.solar_trough.rain": ("Making %s FE/t: rain or snow hides the sun", "発電中：%s FE/t（雨や雪で弱い）", "发电中：%s FE/t（雨雪，较弱）",
                                       "發電中：%s FE/t（雨雪，較弱）", "발전 중: %s FE/t (비나 눈 때문에 약함)", "Generando %s FE/t: la lluvia o la nieve tapan el sol",
                                       "Вырабатывает %s FE/t: дождь или снег закрывают солнце", "Gerando %s FE/t: a chuva ou a neve cobrem o sol"),
    "gui.nooktech.solar_trough.storm": ("Making nothing: a thunderstorm", "発電していません（雷雨）", "未发电（雷雨）", "未發電（雷雨）",
                                        "발전하지 않음 (뇌우)", "No genera: hay tormenta", "Не вырабатывает: гроза", "Não gera: tempestade"),
    "gui.nooktech.solar_trough.night": ("Making nothing: night", "発電していません（夜）", "未发电（夜晚）", "未發電（夜晚）",
                                        "발전하지 않음 (밤)", "No genera: es de noche", "Не вырабатывает: ночь", "Não gera: é noite"),
    "gui.nooktech.solar_trough.roofed": ("Making nothing: it needs open sky above", "発電していません（真上に空が必要です）",
                                         "未发电（上方需要露天）", "未發電（上方需要露天）", "발전하지 않음 (바로 위가 하늘이어야 합니다)",
                                         "No genera: necesita cielo abierto encima", "Не вырабатывает: нужно открытое небо сверху",
                                         "Não gera: precisa de céu aberto acima"),
    "gui.nooktech.solar_trough.blocked": ("Making nothing: something is in its mirror's way", "発電していません（鏡の動く範囲にブロックがあります）",
                                          "未发电（镜面转动的范围内有方块）", "未發電（鏡面轉動的範圍內有方塊）",
                                          "발전하지 않음 (거울이 움직이는 범위에 블록이 있습니다)", "No genera: hay algo en el recorrido del espejo",
                                          "Не вырабатывает: на пути зеркала что-то есть", "Não gera: há algo no caminho do espelho"),
    "gui.nooktech.solar_trough.no_sun": ("Making nothing: there is no sun here", "発電していません（ここには太陽がありません）",
                                         "未发电（这里没有太阳）", "未發電（這裡沒有太陽）", "발전하지 않음 (여기에는 태양이 없습니다)",
                                         "No genera: aquí no hay sol", "Не вырабатывает: здесь нет солнца", "Não gera: aqui não há sol"),

    "jei.nooktech.info.solar_trough": (
        "A trough of mirrors that turns through the day to follow the sun; the heat on its receiver tube drives the engine and dynamo in its pedestal. 120 FE a tick at noon under a clear sky, less as the sun is lower - about a third of that over a whole day - a tenth in rain or snow, and nothing at night, in a thunderstorm, under a roof or where there is no sun (the Nether, the End). It keeps 24,000 FE and sends up to 240 FE a tick into what it touches and the cables there. Its mirror is wider than its block: keep the blocks east and west of it and over it clear - anything there stops it - and leave two blocks clear between rows. End to end, north to south, they make one long trough and pass their power along it: a cable or a machine at any one trough of the row takes the whole row's. An empty hand reads what it makes and why.",
        "太陽を追って一日じゅう向きを変える、とい形の鏡です。受熱管に集めた熱で、台座の中の機関と発電機を回します。晴れた正午に毎ティック120 FE、太陽が低いほど少なく、一日を通すとその約3分の1です。雨や雪のときは10分の1、夜・雷雨・屋根の下・太陽のない所（ネザー、ジ・エンド）では発電しません。24,000 FEをため、触れている機械とそこのケーブルへ毎ティック最大240 FEを送ります。鏡はブロックより幅が広いので、東西の隣と上は空けておいてください（何かあると止まります）。列と列の間は2ブロック空けます。南北につなげて置くと1本の長い鏡になり、列の中で電気を受け渡します。列のどれか1台にケーブルか機械が触れていれば、列全体の電気が届きます。素手で触ると、発電量とその理由がわかります。",
        "一整天随太阳转动的槽形镜面；集热管上的热量驱动底座里的发动机和发电机。晴天正午每刻 120 FE，太阳越低越少——一整天平均约为其三分之一；雨雪天为十分之一，夜晚、雷雨、屋顶下或没有太阳的地方（下界、末地）不发电。储存 24,000 FE，每刻最多向接触的机器和那里的线缆输出 240 FE。镜面比方块宽：请让它东西两侧和上方保持空旷——有东西就会停止——各排之间空出两格。南北方向首尾相接放置，会连成一条长长的镜槽，并在排内传递电力：只要排中任意一台接触线缆或机器，整排的电力都会送达。空手使用可查看发电量及原因。",
        "一整天隨太陽轉動的槽形鏡面；集熱管上的熱量驅動底座裡的引擎和發電機。晴天正午每刻 120 FE，太陽越低越少——一整天平均約為其三分之一；雨雪天為十分之一，夜晚、雷雨、屋頂下或沒有太陽的地方（地獄、終界）不發電。儲存 24,000 FE，每刻最多向接觸的機器和那裡的纜線輸出 240 FE。鏡面比方塊寬：請讓它東西兩側和上方保持空曠——有東西就會停止——各排之間空出兩格。南北方向首尾相接放置，會連成一條長長的鏡槽，並在排內傳遞電力：只要排中任一台接觸纜線或機器，整排的電力都會送達。空手使用可查看發電量及原因。",
        "하루 종일 해를 따라 도는 홈통 모양의 거울로, 집열관에 모인 열로 받침대 안의 기관과 발전기를 돌립니다. 맑은 날 정오에 틱당 120 FE, 해가 낮을수록 줄어 하루 평균은 그 약 3분의 1입니다. 비나 눈이 오면 10분의 1, 밤·뇌우·지붕 아래·해가 없는 곳(네더, 엔드)에서는 발전하지 않습니다. 24,000 FE를 저장하고, 닿아 있는 기계와 그쪽 케이블로 틱당 최대 240 FE를 보냅니다. 거울이 블록보다 넓으므로 동서 양옆과 위는 비워 두세요(무언가 있으면 멈춥니다). 줄과 줄 사이는 2블록을 비웁니다. 남북으로 이어 놓으면 하나의 긴 거울이 되어 줄 안에서 전기를 주고받습니다. 줄의 어느 한 대에 케이블이나 기계가 닿아 있으면 줄 전체의 전기가 전달됩니다. 빈손으로 사용하면 발전량과 그 이유를 볼 수 있습니다.",
        "Un canal de espejos que gira durante el día siguiendo al sol; el calor de su tubo receptor mueve el motor y la dinamo de su pedestal. 120 FE por tic a mediodía con cielo despejado, menos cuanto más bajo está el sol (a lo largo del día, cerca de un tercio de eso); una décima parte con lluvia o nieve, y nada de noche, con tormenta, bajo techo o donde no hay sol (el Nether, el End). Guarda 24.000 FE y envía hasta 240 FE por tic a lo que toca y a los cables de ahí. Su espejo es más ancho que su bloque: deja libres los bloques al este y al oeste y los de encima (cualquier cosa ahí lo detiene) y deja dos bloques libres entre filas. Puestos uno tras otro de norte a sur forman un solo canal largo y se pasan la energía a lo largo de la fila: un cable o una máquina en cualquiera de ellos recibe la de toda la fila. Con la mano vacía se ve lo que genera y por qué.",
        "Зеркальный желоб, который весь день поворачивается вслед за солнцем; тепло на трубке-приёмнике вращает двигатель и динамо в его основании. 120 FE за тик в ясный полдень, меньше, когда солнце ниже (за весь день в среднем около трети этого); в дождь или снег — десятая часть, а ночью, в грозу, под крышей и там, где нет солнца (Незер, Энд), — ничего. Хранит 24 000 FE и отдаёт до 240 FE за тик тому, чего касается, и кабелям там. Зеркало шире своего блока: оставьте свободными блоки к востоку и западу от него и сверху (что угодно там его останавливает), а между рядами оставляйте два свободных блока. Поставленные друг за другом с севера на юг, они образуют один длинный желоб и передают энергию вдоль ряда: кабель или машина у любого из них получает энергию всего ряда. Пустая рука покажет, сколько он вырабатывает и почему.",
        "Uma calha de espelhos que gira durante o dia seguindo o sol; o calor no tubo receptor move o motor e o dínamo do pedestal. 120 FE por tique ao meio-dia com céu limpo, menos quanto mais baixo o sol (ao longo do dia, cerca de um terço disso); um décimo na chuva ou na neve, e nada à noite, em tempestade, sob um teto ou onde não há sol (o Nether, o End). Guarda 24.000 FE e envia até 240 FE por tique ao que toca e aos cabos ali. O espelho é mais largo que o bloco: deixe livres os blocos a leste, a oeste e acima (qualquer coisa ali o para) e deixe dois blocos livres entre as fileiras. Colocados em sequência de norte a sul, formam uma só calha longa e passam a energia ao longo da fileira: um cabo ou uma máquina em qualquer um deles recebe a da fileira inteira. Com a mão vazia, você vê quanto ele gera e por quê.",
    ),

    "nooktech.configuration.solarTrough": ("Solar Trough", "太陽熱発電機", "太阳能槽式发电机", "太陽能槽式發電機", "태양열 발전기",
                                           "Colector solar cilindroparabólico", "Солнечный желоб", "Coletor Solar Parabólico"),
    "nooktech.configuration.solarTrough.tooltip": (
        "The Solar Trough: a mirror trough that follows the sun, making power by day under open sky with no fuel.",
        "太陽熱発電機。太陽を追う鏡で、燃料なしに空の下で昼間に発電します。",
        "太阳能槽式发电机：追随太阳的镜槽，无需燃料，在露天下于白天发电。",
        "太陽能槽式發電機：追隨太陽的鏡槽，無需燃料，在露天下於白天發電。",
        "태양열 발전기: 해를 따라 도는 거울로, 연료 없이 하늘 아래에서 낮에 발전합니다.",
        "El colector solar cilindroparabólico: un canal de espejos que sigue al sol y genera energía de día a cielo abierto, sin combustible.",
        "Солнечный желоб: зеркальный желоб, следящий за солнцем, днём под открытым небом вырабатывает энергию без топлива.",
        "O coletor solar parabólico: uma calha de espelhos que segue o sol e gera energia de dia a céu aberto, sem combustível.",
    ),

    "subtitles.nooktech.block.solar_trough.run": ("Solar Trough hums", "太陽熱発電機がうなる", "太阳能槽式发电机：嗡嗡作响",
                                                  "太陽能槽式發電機嗡嗡作響", "태양열 발전기가 웅웅거림", "Colector solar zumba",
                                                  "Солнечный желоб гудит", "Coletor Solar zumbe"),
}

SOUNDS = {
    "block.solar_trough.run": [("minecraft:block.beacon.ambient", 0.12, 0.55)],
}
