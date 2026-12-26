"""The texts of the Splitter Tunnels (dev.nooktech.conveyor.SplitterTunnelBlock, 2026-11-25), merged into
tools/gen_lang.py's table as the other lang_*.py are: their names, their screen (three sliders and their locks, the
Precision's Settings rows), their status and Jade line, their hint and JEI page. What they share with the Sorting
Tunnels (waiting at a side, stopped, run backward) is said in the Sorting Tunnels' words.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    "block.nooktech.splitter_tunnel": ("Splitter Tunnel", "分割トンネル", "分流隧道", "分流隧道", "분배 터널", "Túnel divisor",
                                       "Туннель-делитель", "Túnel Divisor"),
    "block.nooktech.precision_splitter_tunnel": ("Precision Splitter Tunnel", "精密分割トンネル", "精密分流隧道", "精密分流隧道",
                                                 "정밀 분배 터널", "Túnel divisor de precisión", "Точный туннель-делитель",
                                                 "Túnel Divisor Preciso"),

    # its screen: a lock under each slider, said on hover; the Precision's Settings rows
    "gui.nooktech.splitter_tunnel.lock": ("Lock this share", "この割合を固定", "固定此比例", "固定此比例", "이 비율 고정",
                                          "Fijar esta proporción", "Закрепить эту долю", "Fixar esta proporção"),
    "gui.nooktech.splitter_tunnel.unlock": ("Unlock", "固定を外す", "取消固定", "取消固定", "고정 해제", "Soltar", "Открепить", "Soltar"),
    # the even split's button at the locks' row's end (the user, 2026-11-29: 「均等割り付けボタン」), its two lines on hover
    "gui.nooktech.splitter_tunnel.even": ("Split evenly", "均等に分ける", "平均分配", "平均分配", "균등하게 나누기", "Repartir por igual",
                                          "Разделить поровну", "Dividir por igual"),
    "gui.nooktech.splitter_tunnel.even.all": ("33%% each, 34%% straight on", "33%%ずつ（直進は34%%）", "各 33%%（直行 34%%）",
                                              "各 33%%（直行 34%%）", "33%%씩 (직진은 34%%)", "33%% cada una, 34%% recto",
                                              "По 33%%, прямо 34%%", "33%% cada, 34%% reto"),
    "gui.nooktech.splitter_tunnel.even.locked": ("The locked share kept, the other two alike", "固定した割合はそのまま、残りの2つを同じに",
                                                 "固定的比例不变，其余两个相同", "固定的比例不變，其餘兩個相同", "고정한 비율은 그대로, 나머지 둘을 같게",
                                                 "La fijada se queda, las otras dos iguales", "Закреплённая доля остаётся, две другие поровну",
                                                 "A fixada fica, as outras duas iguais"),
    "gui.nooktech.splitter_tunnel.dealing": ("Dealing", "割り付け", "分配方式", "分配方式", "배분 방식", "Reparto", "Распределение",
                                             "Distribuição"),
    "gui.nooktech.splitter_tunnel.random": ("Random", "ランダム", "随机", "隨機", "무작위", "Al azar", "Случайно", "Aleatório"),
    "gui.nooktech.splitter_tunnel.in_turn": ("In turn", "順繰り", "轮流", "輪流", "차례로", "Por turnos", "По очереди", "Em turnos"),
    "gui.nooktech.splitter_tunnel.batch": ("%s at a time", "まとめて %s個", "每次 %s 个", "每次 %s 個", "한 번에 %s개", "%s a la vez",
                                           "По %s шт.", "%s de cada vez"),
    "gui.nooktech.splitter_tunnel.batch.name": ("At a time", "まとめて", "每次", "每次", "한 번에", "A la vez", "За раз", "De cada vez"),
    "gui.nooktech.splitter_tunnel.status.splitting": ("Splitting", "分割中", "分流中", "分流中", "분배 중", "Dividiendo", "Разделяет",
                                                      "Dividindo"),
    # Jade, after its belt's lines
    "gui.nooktech.splitter_tunnel.shares": ("Left %s%% · Straight %s%% · Right %s%%", "左 %s%%・直進 %s%%・右 %s%%",
                                            "左 %s%%・直行 %s%%・右 %s%%", "左 %s%%・直行 %s%%・右 %s%%", "왼쪽 %s%% · 직진 %s%% · 오른쪽 %s%%",
                                            "Izq. %s%% · Recto %s%% · Der. %s%%", "Влево %s%% · Прямо %s%% · Вправо %s%%",
                                            "Esq. %s%% · Reto %s%% · Dir. %s%%"),

    # its hints, one line each
    "tooltip.nooktech.hint.splitter_tunnel": (
        "Splits a belt's line left, straight and right by shares",
        "流れてくる物を、割合で左・直進・右に分けます",
        "按比例把传送线上的物品分到左、直行、右",
        "按比例把輸送線上的物品分到左、直行、右",
        "흘러오는 것을 비율대로 왼쪽·직진·오른쪽으로 나눕니다",
        "Reparte lo que llega a izquierda, recto y derecha por proporciones",
        "Делит поток по долям: влево, прямо и вправо",
        "Divide o que chega para esquerda, reto e direita por proporções"),
    "tooltip.nooktech.hint.precision_splitter_tunnel": (
        "Can deal in turn, and several at a time",
        "順繰りにも、まとめて何個ずつにも分けられます",
        "也可轮流分配，或每次分出多个",
        "也可輪流分配，或每次分出多個",
        "차례로, 또는 여러 개씩 나눌 수도 있습니다",
        "También reparte por turnos, o varios a la vez",
        "Может делить по очереди и по нескольку штук",
        "Também distribui em turnos, ou vários de cada vez"),

    "jei.nooktech.info.splitter_tunnel": (
        "A Sorting Tunnel that splits instead of sorting: whatever comes in goes left, straight on or right by the shares set on its three sliders, which always make 100%%. A lock under a slider holds its share while the other two are set. The Splitter Tunnel deals each item at random; the Precision Splitter Tunnel, in its Settings tab, deals at random or in turn, and sends 1 to 64 one way at a time. A side that cannot take what was dealt to it holds the line until it can. No power; redstone can stop it.",
        "仕分けではなく分割するトンネルです。流れてきた物は種類にかかわらず、3本のスライダーで決めた割合（合計100%%）で左・直進・右に分かれます。スライダーの下のロックで、その割合を固定したまま残りの2つを調整できます。分割トンネルは1個ずつランダムに、精密分割トンネルは調整タブでランダムか順繰りかと、何個ずつ（1〜64）同じ向きに送るかを選べます。行き先がいっぱいのときは、空くまでラインを止めて待ちます。電力は不要で、レッドストーンで止められます。",
        "一种按比例分流而非分拣的隧道：流入的物品不论种类，都按三根滑块设定的比例（合计100%%）分到左、直行、右。滑块下方的锁可固定该比例，再调整其余两项。分流隧道逐个随机分配；精密分流隧道可在设置标签页中选择随机或轮流，以及每次向同一方向送出的数量（1～64）。去向装不下时，会停住传送线直到空出。无需电力，可用红石停止。",
        "一種按比例分流而非分類的隧道：流入的物品不論種類，都按三根滑桿設定的比例（合計100%%）分到左、直行、右。滑桿下方的鎖可固定該比例，再調整其餘兩項。分流隧道逐個隨機分配；精密分流隧道可在設定分頁中選擇隨機或輪流，以及每次往同一方向送出的數量（1～64）。去向裝不下時，會停住輸送線直到空出。無需電力，可用紅石停止。",
        "분류 대신 나누는 터널입니다. 흘러온 것은 종류에 상관없이 세 슬라이더로 정한 비율(합계 100%%)대로 왼쪽·직진·오른쪽으로 나뉩니다. 슬라이더 아래 잠금으로 그 비율을 고정한 채 나머지 둘을 조절할 수 있습니다. 분배 터널은 하나씩 무작위로, 정밀 분배 터널은 설정 탭에서 무작위인지 차례로인지와 한 번에 몇 개씩(1~64) 같은 방향으로 보낼지 고릅니다. 보낼 곳이 가득 차면 빌 때까지 라인을 멈추고 기다립니다. 전력은 필요 없고, 레드스톤으로 멈출 수 있습니다.",
        "Un Túnel clasificador que reparte en lugar de clasificar: lo que llega, sea lo que sea, va a la izquierda, recto o a la derecha según las proporciones de sus tres deslizadores, que siempre suman 100 %%. El candado bajo un deslizador fija su proporción mientras se ajustan los otros dos. El Túnel divisor reparte cada objeto al azar; el de precisión, en su pestaña de Ajustes, reparte al azar o por turnos y envía de 1 a 64 a la vez hacia un mismo lado. Si un lado no puede recibir lo que le tocó, la línea espera hasta que pueda. Sin energía; la redstone puede detenerlo.",
        "Сортировочный туннель, который делит, а не сортирует: всё входящее, что бы это ни было, идёт влево, прямо или вправо в долях, заданных тремя ползунками (в сумме всегда 100 %%). Замок под ползунком закрепляет его долю, пока настраиваются две другие. Туннель-делитель раздаёт каждый предмет случайно; точный — на вкладке настроек — случайно или по очереди и отправляет от 1 до 64 штук подряд в одну сторону. Если сторона не может принять положенное, линия ждёт. Без энергии; редстоун может его остановить.",
        "Um Túnel Classificador que divide em vez de classificar: o que chega, seja o que for, vai para a esquerda, reto ou para a direita nas proporções dos seus três controles deslizantes, que sempre somam 100%%. O cadeado sob um controle fixa a sua proporção enquanto os outros dois são ajustados. O Túnel Divisor distribui cada item ao acaso; o de precisão, na aba de Ajustes, distribui ao acaso ou em turnos e envia de 1 a 64 de cada vez para o mesmo lado. Se um lado não puder receber o que lhe coube, a linha espera. Sem energia; a redstone pode pará-lo."),
}
