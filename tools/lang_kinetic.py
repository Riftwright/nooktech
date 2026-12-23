"""The turning parts' texts - Motors, Conveyor Belts, Shafts, the Loading Arm, the Long Hopper - kept beside gen_lang.py's own
and merged into its table (its merge_extra_lang): each key with its eight, en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru,
pt_br."""

T = {
    # a Motor's way while it stands (kinetic.KineticHooks#turnLine, its screen's first line): its setting, and no rpm - it
    # turns nothing; the word as Nookworks' own status says it
    "gui.nooktech.motor.turn_stopped": ("%s · stopped", "%s ・ 停止中", "%s · 已停止", "%s · 已停止", "%s · 정지됨", "%s · detenido",
                                        "%s · остановлен", "%s · parado"),
    # ---- a Conveyor Belt's Jade lines (conveyor.ConveyorBeltBlockEntity#readout)
    # running with its idling Motor, nothing on its run to carry (it said "Idle", which read as standing); its speed line follows
    "gui.nooktech.conveyor_belt.running_empty": ("Running, nothing on it", "運転中（何も載っていません）", "运转中——上面没有东西",
                                                 "運轉中——上面沒有東西", "작동 중 - 위에 아무것도 없음", "En marcha, sin nada encima",
                                                 "Работает, на ней ничего нет", "Funcionando, nada sobre ela"),
    # its run's Motor there but not trying to turn: out of power, or its redstone mode holding it
    "gui.nooktech.conveyor_belt.motor_stopped": (
        "Still: its Motor stands",
        "停止中：モーターが止まっています",
        "静止：电动机停着",
        "靜止：馬達停著",
        "정지: 모터가 멈춤",
        "Parada: su Motor está parado",
        "Стоит: её мотор стоит",
        "Parada: o Motor dela está parado",
    ),
    # a slope standing still: a Motor at its side turns nothing (ConveyorBeltBlockEntity#drivenFrom), as its JEI page says
    "gui.nooktech.conveyor_belt.still_slope": (
        "Still: a slope takes no Motor",
        "停止中：坂はモーターで回せません",
        "静止：坡道不能接电动机",
        "靜止：坡道不能接馬達",
        "정지: 경사는 모터로 돌릴 수 없음",
        "Parada: una pendiente no admite Motor",
        "Стоит: к наклонной ленте мотор не подключить",
        "Parada: uma esteira inclinada não aceita Motor",
    ),
    # ---- a line of Shafts' Jade lines (shaft.ShaftBlockEntity#readout): what it turns, and whether its drive turns now
    "gui.nooktech.shaft.drives_rpm": ("Turns the %s · %s rpm", "%sを回しています・%s rpm", "正在带动%s・%s rpm", "正在帶動%s・%s rpm",
                                      "%s을(를) 돌리는 중 · %s rpm", "Mueve: %s · %s rpm", "Вращает: %s · %s об/мин", "Gira: %s · %s rpm"),
    "gui.nooktech.shaft.drives_still": (
        "Joined to the %s - its drive stands",
        "%sにつながっています・駆動元が停止中",
        "连着%s——驱动停着",
        "連著%s——驅動停著",
        "%s에 연결됨 - 구동원이 멈춤",
        "Unido a: %s; lo que lo mueve está parado",
        "Соединён с: %s — привод стоит",
        "Ligado a: %s; o que o move está parado",
    ),
    "gui.nooktech.shaft.two_drives_stalled": (
        "Stalled: its two drives turn it against each other",
        "停止中：両端の駆動元が競合",
        "停转：两端的驱动互相顶住",
        "停轉：兩端的驅動互相頂住",
        "정지: 양 끝의 구동원이 충돌",
        "Atascado: sus dos extremos lo giran el uno contra el otro",
        "Заклинило: приводы на концах вращают его друг против друга",
        "Travado: as duas pontas o giram uma contra a outra",
    ),
    "gui.nooktech.shaft.two_drives_turning": ("Turned from both ends · %s rpm", "両端から回しています・%s rpm", "两端一起带动・%s rpm",
                                              "兩端一起帶動・%s rpm", "양 끝에서 돌리는 중 · %s rpm", "Movido desde ambos extremos · %s rpm",
                                              "Вращается с обоих концов · %s об/мин", "Girado pelas duas pontas · %s rpm"),
    # both its drives there, one turning it alone: the other a Motor out of power or held by redstone, freewheeling
    "gui.nooktech.shaft.two_drives_one_turning": (
        "Turned from one end · %s rpm",
        "片側から回しています・%s rpm",
        "一端带动・%s rpm",
        "一端帶動・%s rpm",
        "한쪽 끝에서 돌리는 중 · %s rpm",
        "Movido desde un extremo · %s rpm",
        "Вращается с одного конца · %s об/мин",
        "Girado por uma ponta · %s rpm",
    ),
    # both its drives there, neither turning (a Motor out of power or held by redstone, a belt's run standing)
    "gui.nooktech.shaft.two_drives_still": (
        "Still: neither of its two drives turns",
        "停止中：両端の駆動元が停止",
        "静止：两端的驱动都停着",
        "靜止：兩端的驅動都停著",
        "정지: 양 끝의 구동원이 모두 멈춤",
        "Parado: ninguno de sus dos extremos lo mueve",
        "Стоит: ни один из двух приводов не вращается",
        "Parado: nenhuma das duas pontas o move",
    ),
    # ---- a Bevel Gearbox or Hobson's Joint turned by the Wrench (shaft.BevelGearboxBlock#said), its faces named as Nookworks
    # names a pipe's side: the face clicked made its output, or its input where only its output is joined to something
    "message.nooktech.gearbox.output": ("Output facing %s", "出力を%s向きにしました", "输出朝向：%s", "輸出朝向：%s", "출력 방향: %s",
                                        "Salida hacia: %s", "Выход направлен: %s", "Saída: %s"),
    "message.nooktech.gearbox.input": ("Input facing %s", "入力を%s向きにしました", "输入朝向：%s", "輸入朝向：%s", "입력 방향: %s",
                                       "Entrada hacia: %s", "Вход направлен: %s", "Entrada: %s"),
    # ---- an empty hand's click on a belt, a Loading Arm, a Shaft, a gearbox or a joint (kinetic.StatusClick): what Jade
    # shows of it said over the hotbar on one line, its lines joined as the Motor's way and rpm are (a running belt's speed)
    "message.nooktech.status_lines": ("%s · %s", "%s ・ %s", "%s · %s", "%s · %s", "%s · %s", "%s · %s", "%s · %s", "%s · %s"),
    # ---- the Loading Arm (conveyor.LoadingArmBlockEntity): on a run driven back, what its machine drops would come back to it
    "gui.nooktech.loading_arm.run_backward": (
        "The belt runs the wrong way",
        "ベルトが逆向きです",
        "传送带方向相反",
        "輸送帶方向相反",
        "벨트가 반대 방향입니다",
        "La cinta va al revés",
        "Лента идёт не в ту сторону",
        "A esteira corre ao contrário",
    ),
    # ---- the Conveyor Belt's JEI pages (compat.recipes.TecInfoPages), three since 2026-12-22 (the user: one unbroken page read
    # as a wall), its sentences as they were: what drives it; what it hands over, below it and at its end; then what a
    # comparator reads from it (conveyor.ConveyorBeltBlockEntity#signal), several Motors, its slopes and lines side by side
    "jei.nooktech.info.conveyor_belt": (
        "Carries what stands or lies on it - items, animals, players. It runs while a Nookworks Motor turns it from the side (its shaft, a line of Shafts, a Drive Wheel's axle, or a Bevel Gearbox or Hobson's Joint under it): one Motor runs the whole run, round its corners and with every belt carrying into it, up to 1,024 belts (a server setting can make it shorter). It carries the way it was laid, at the Motor's speed - a block in eight ticks (2.5 blocks a second) for a bare Motor, up to four times that, 10 blocks a second, with a speed gear in it - or back the other way where the Motor turns it so (a Motor set to Auto turns it the way it was laid; a Reversing Gear in its line sends it back).",
        "上に乗った物（アイテム・動物・プレイヤー）を運びます。Nookworksのモーターで横から回すと動きます（軸を直接当てる、伝動軸でつなぐ、歯車の軸を当てる、下に直角ギアボックスかホブソン継手を置く、のどれでも）。モーター1台で、角を曲がった先や横から流れ込むベルトも含めたひと続きを最大1,024個まで動かします（サーバーの設定で短くできます）。モーターの速さで、置いた向きに運びます。速さは素のモーターで8ティックに1ブロック（毎秒2.5ブロック）、モーターに加速ギアを入れると最大4倍（毎秒10ブロック）です。モーターが逆向きに回すと、逆向きに運びます（自動のモーターは置いた向きに回し、途中に逆転ギアを入れると逆向きになります）。",
        "运送站在或放在上面的东西——物品、动物、玩家。由 Nookworks 电动机从侧面带动（电动机的轴、传动轴、传动轮的轴，或下方的直角齿轮箱、霍布森联轴器均可）；一台电动机带动连成一条的传送带，包括转角之后的部分和从侧面汇入的传送带，最多 1,024 格（服务器设置可以改短）。以电动机的速度按放置方向运送——普通电动机 8 刻走 1 格（每秒 2.5 格），电动机装入加速齿轮最多快 4 倍（每秒 10 格）；电动机反向带动时则反向运送（设为自动的电动机按放置方向转动，线路中加装换向齿轮箱则反向）。",
        "運送站在或放在上面的東西——物品、動物、玩家。由 Nookworks 馬達從側面帶動（馬達的軸、傳動軸、傳動輪的軸，或下方的直角齒輪箱、霍布森聯軸器均可）；一台馬達帶動連成一條的輸送帶，包括轉角之後的部分和從側面匯入的輸送帶，最多 1,024 格（伺服器設定可以改短）。以馬達的速度按放置方向運送——普通馬達 8 刻走 1 格（每秒 2.5 格），馬達裝入加速齒輪最多快 4 倍（每秒 10 格）；馬達反向帶動時則反向運送（設為自動的馬達按放置方向轉動，線路中加裝換向齒輪箱則反向）。",
        "위에 있는 것(아이템·동물·플레이어)을 나릅니다. Nookworks 모터로 옆에서 돌리면 움직입니다(축을 직접 대기, 전동축으로 잇기, 구동 바퀴의 축 대기, 아래에 직각 기어박스나 홉슨 조인트 두기 모두 가능). 모터 한 대로 모퉁이 너머와 옆에서 흘러드는 벨트까지 이어진 벨트를 최대 1,024개까지 움직입니다(서버 설정으로 줄일 수 있습니다). 모터의 속도로 놓은 방향으로 나릅니다. 속도는 기본 모터가 8틱에 1블록(초당 2.5블록), 모터에 가속 기어를 넣으면 최대 4배(초당 10블록)입니다. 모터가 반대로 돌리면 반대 방향으로 나릅니다(자동 모터는 놓은 방향으로 돌리고, 중간에 역전 기어를 넣으면 반대가 됩니다).",
        "Lleva lo que está encima - objetos, animales, jugadores. Funciona mientras un Motor de Nookworks la gira desde un lado (su eje, una línea de ejes, el eje de una Rueda motriz o una Caja de engranajes cónicos o una Junta de Hobson debajo); un Motor mueve toda la línea, con sus esquinas y las cintas que desembocan en ella, hasta 1024 cintas (un ajuste del servidor puede acortarlo). Lleva las cosas en el sentido en que se colocó, a la velocidad del Motor - un bloque cada ocho tics (2,5 bloques por segundo) con un Motor sin más, hasta cuatro veces eso, 10 bloques por segundo, con un engranaje acelerador en el Motor - o al revés donde el Motor la gira en sentido contrario (un Motor en Automático la gira en el sentido en que se colocó; un Engranaje inversor en su línea la hace volver).",
        "Везёт то, что на ней, — предметы, животных, игроков. Работает, пока её сбоку крутит мотор Nookworks (его вал, линия валов, ось приводного колеса или угловой редуктор либо шарнир Хобсона под ней); один мотор двигает всю линию — за поворотами и с лентами, что в неё впадают, — до 1024 лент (настройка сервера может уменьшить это число). Везёт в ту сторону, как её поставили, со скоростью мотора — блок за восемь тиков (2,5 блока в секунду) у простого мотора, до четырёх раз быстрее, 10 блоков в секунду, с ускоряющей шестернёй в моторе — или обратно, если мотор вращает её в другую сторону (мотор в режиме «Авто» крутит её так, как её поставили; реверсивный редуктор в линии гонит её назад).",
        "Leva o que está em cima - itens, animais, jogadores. Funciona enquanto um Motor de Nookworks a gira pelo lado (o eixo dele, uma linha de eixos, o eixo de uma Roda Motriz ou uma Caixa de Engrenagens Cônicas ou Junta de Hobson por baixo); um Motor move a linha inteira, com suas curvas e as esteiras que desembocam nela, até 1024 esteiras (uma configuração do servidor pode reduzir isso). Leva as coisas no sentido em que foi colocada, na velocidade do Motor - um bloco a cada oito ticks (2,5 blocos por segundo) com um Motor simples, até quatro vezes isso, 10 blocos por segundo, com uma engrenagem aceleradora no Motor - ou ao contrário onde o Motor a gira no outro sentido (um Motor em Automático a gira no sentido em que foi colocada; uma Engrenagem Inversora na linha a faz voltar).",
    ),
    "jei.nooktech.info.conveyor_belt_sorting": (
        "Items go along its middle, round its corners, from belt to belt; over a hopper, a Long Hopper Intake or a Nookworks sorter, an item passing a belt's middle is handed down into it - a sorter takes off only what it is set to sort and lets the rest ride on, where under a chest it takes everything. At the end of its run it hands what it carries into the chest, machine or intake there; what that will not take waits on the belt, and what comes after backs up behind it.",
        "アイテムはベルトの真ん中を通り、角を曲がって次のベルトへ進みます。下にホッパー・ロングホッパーの吸入口・Nookworksのソーターがあると、ベルトの中央を通るアイテムをそこへ落とします。ソーターは仕分けの設定に入っている物だけを抜き取り、残りはそのまま流します（チェストの下では全部を取り込みます）。ひと続きの終わりでは、そこにあるチェスト・機械・吸入口に運んだ物を入れます。入らない物はベルトの上で待ち、後ろの物もそこで詰まります。",
        "物品沿传送带中间前进，转过转角进入下一段。下方有漏斗、长漏斗吸入口或 Nookworks 分拣器时，经过传送带中央的物品会落入其中——分拣器只取下设定要分拣的东西，其余继续前进（放在箱子下方时则全部取走）。在这一条的尽头，会把运来的东西送进那里的箱子、机器或吸入口；放不下的留在传送带上，后面的也会在那里堵住。",
        "物品沿輸送帶中間前進，轉過轉角進入下一段。下方有漏斗、長漏斗吸入口或 Nookworks 分揀器時，經過輸送帶中央的物品會落入其中——分揀器只取下設定要分揀的東西，其餘繼續前進（放在儲物箱下方時則全部取走）。在這一條的盡頭，會把運來的東西送進那裡的儲物箱、機器或吸入口；放不下的留在輸送帶上，後面的也會在那裡堵住。",
        "아이템은 벨트 한가운데를 지나 모퉁이를 돌아 다음 벨트로 갑니다. 아래에 호퍼·롱 호퍼 흡입구·Nookworks 분류기가 있으면 벨트 중앙을 지나는 아이템을 그리로 떨어뜨립니다. 분류기는 분류 설정에 있는 것만 빼내고 나머지는 그대로 흘려보냅니다(상자 아래에서는 전부 가져갑니다). 이어진 벨트의 끝에서는 그곳의 상자·기계·흡입구에 나른 것을 넣습니다. 들어가지 않는 것은 벨트 위에서 기다리고, 뒤의 것도 거기서 막힙니다.",
        "Los objetos van por su centro, doblan sus esquinas y pasan de cinta en cinta; sobre una tolva, una Toma de la tolva larga o un clasificador de Nookworks, el objeto que pasa por el centro de una cinta cae dentro - un clasificador solo saca lo que tiene configurado y deja seguir el resto, mientras que bajo un cofre lo toma todo. Al final de la línea mete lo que lleva en el cofre, la máquina o la toma que haya allí; lo que no cabe espera en la cinta, y lo que viene detrás se acumula.",
        "Предметы идут по её середине, огибают повороты и переходят с ленты на ленту; над воронкой, приёмником длинной воронки или сортировщиком Nookworks предмет, проходящий середину ленты, падает в него — сортировщик забирает только то, что ему задано сортировать, а остальное едет дальше (под сундуком он забирает всё). В конце линии кладёт привезённое в сундук, машину или приёмник, что там стоит; что не влезает, ждёт на ленте, а следующее копится за ним.",
        "Os itens vão pelo meio dela, fazem as curvas e passam de esteira em esteira; sobre um funil, uma Entrada do Funil Longo ou um classificador do Nookworks, o item que passa pelo meio de uma esteira cai dentro - um classificador tira só o que está configurado para classificar e deixa o resto seguir, enquanto sob um baú pega tudo. No fim da linha, põe o que leva no baú, na máquina ou na entrada que houver ali; o que não cabe espera na esteira, e o que vem atrás se acumula.",
    ),
    "jei.nooktech.info.conveyor_belt_slopes": (
        "A comparator reads how full a belt is, so one beside a run's last belt tells when the run backs up. Several Motors on one run share its load, turning it the same way at the same speed. Set facing a step or a belt a block higher, it climbs a block; set below and ahead of a belt that carries onto it, it comes down one; set it down sneaking to keep it flat. A slope takes no Motor: drive the run from a flat belt. Sneak to stand still on it. Belts laid side by side turn together, as one: leave a block between lines that are to run apart or at another speed.",
        "コンパレーターでベルトに載っている量を読めるので、ひと続きの最後のベルトの横に置けば詰まり具合がわかります。ひと続きに複数のモーターをつなぐと、同じ向き・同じ速さで回して負荷を分担します。段差かひとつ高いベルトに向けて置くと1段のぼる坂に、運んでくるベルトのひとつ下の先に置くと1段くだる坂になります。スニークして置くと平らのままです。坂にはモーターをつなげないので、平らなベルトから動かしてください。スニークすると止まっていられます。横に並べたベルトは一緒に回ります。別々に動かしたいラインや速さを変えたいラインの間は1マス空けてください。",
        "比较器可读出传送带上东西的多少，放在这一条最后一格的旁边，就能知道是否堵住。一条传送带接上多台电动机时，以相同转向和速度分担负载。朝着台阶或高一格的传送带放置时会变成上坡；放在把东西送过来的传送带的前下方时会变成下坡；潜行放置则保持平的。坡道不能接电动机，请从平的传送带带动。潜行可停在上面。并排铺设的传送带会一起转动：要分开运行或以不同速度运行的线路之间请空出一格。",
        "比較器可讀出輸送帶上東西的多少，放在這一條最後一格的旁邊，就能知道是否堵住。一條輸送帶接上多台馬達時，以相同轉向和速度分擔負載。朝著台階或高一格的輸送帶放置時會變成上坡；放在把東西送過來的輸送帶的前下方時會變成下坡；潛行放置則保持平的。坡道不能接馬達，請從平的輸送帶帶動。潛行可停在上面。並排鋪設的輸送帶會一起轉動：要分開運作或以不同速度運作的線路之間請空出一格。",
        "비교기로 벨트 위에 있는 양을 읽을 수 있어서, 이어진 벨트의 마지막 벨트 옆에 두면 막혔는지 알 수 있습니다. 한 줄에 모터를 여러 대 이으면 같은 방향·같은 속도로 돌려 부하를 나눕니다. 턱이나 한 칸 높은 벨트를 향해 놓으면 한 칸 오르는 경사가 되고, 나르는 벨트의 한 칸 아래 앞에 놓으면 한 칸 내려가는 경사가 됩니다. 웅크린 채 놓으면 평평하게 놓입니다. 경사에는 모터를 연결할 수 없으니 평평한 벨트에서 움직이세요. 웅크리면 멈춰 서 있을 수 있습니다. 나란히 놓은 벨트는 함께 돌아갑니다. 따로 움직이거나 속도를 달리할 라인 사이는 한 칸 띄우세요.",
        "Un comparador lee lo llena que está una cinta, así que uno junto a la última cinta de una línea avisa cuando lo que lleva se acumula. Varios Motores en una línea comparten la carga girándola igual y a la misma velocidad. Colocada frente a un escalón o a una cinta un bloque más alta, sube un bloque; colocada debajo y delante de una cinta que le lleva cosas, baja uno; colócala agachado para dejarla plana. Una cinta en pendiente no admite Motor: mueve la línea desde una cinta plana. Agáchate para quedarte quieto. Las cintas puestas una al lado de otra giran juntas: deja un bloque entre las líneas que deban ir por separado o a otra velocidad.",
        "Компаратор считывает, насколько загружена лента, — поставленный у последней ленты линии, он подскажет, когда на ней копятся предметы. Несколько моторов на одной линии делят нагрузку, вращая её в одну сторону с одной скоростью. Поставленная перед ступенькой или перед лентой на блок выше, она поднимается на блок; поставленная ниже и впереди ленты, что везёт на неё, спускается на блок; поставьте её крадучись, чтобы она осталась ровной. К наклонной ленте мотор не подключить: двигайте линию с ровной. Присядьте, чтобы стоять на месте. Ленты, уложенные бок о бок, вращаются вместе: между линиями, которые должны работать отдельно или с другой скоростью, оставьте блок.",
        "Um comparador lê o quanto uma esteira está cheia, então um ao lado da última esteira de uma linha avisa quando o que ela leva se acumula. Vários Motores numa linha dividem a carga girando-a igual e na mesma velocidade. Colocada de frente para um degrau ou para uma esteira um bloco mais alta, ela sobe um bloco; colocada abaixo e à frente de uma esteira que leva coisas até ela, desce um; coloque-a agachado para deixá-la plana. Uma esteira inclinada não aceita Motor: mova a linha a partir de uma esteira plana. Agache para ficar parado. Esteiras lado a lado giram juntas: deixe um bloco entre as linhas que devem andar separadas ou em outra velocidade.",
    ),
    # ---- the Conveyor Trestle (conveyor.ConveyorTrestleBlock): its JEI page, and what the Wrench clicked on one under a
    # belt says - it turns with that belt, so the Wrench leaves it
    "jei.nooktech.info.conveyor_trestle": (
        "A frame of the Conveyor Belt's own steel, for under a belt. Stacked under a belt, the belt's legs come down onto the top trestle, so a belt running high is held up all the way to the ground. It stands without a belt too. Its crossbars turn with the belt above it; standing alone, it lies across the way it was set, and the Wrench turns it. Where it stands on the ground, its posts sit on base plates.",
        "ベルトコンベアの下に置く、ベルトと同じ鋼の骨組みです。ベルトの下に積むと、ベルトの脚がいちばん上の支柱まで降りてくるので、高い所を通るベルトも地面まで支えられます。ベルトがなくても単独で立てられます。横材の向きは上のベルトに合わせて変わります。単独のときは置いた向きになり、レンチで回せます。地面に立つ支柱は、柱の下に台座が付きます。",
        "放在传送带下方的骨架，用的是和传送带一样的钢材。叠放在传送带下方时，传送带的支腿会落到最上面的支架上，高处的传送带也能一直支撑到地面。没有传送带也能单独立着。横梁的方向随上方的传送带而变；单独放置时按放置的方向摆放，可以用扳手转动。立在地面上的支架，柱脚带有底座。",
        "放在輸送帶下方的骨架，用的是和輸送帶一樣的鋼材。疊放在輸送帶下方時，輸送帶的支腳會落到最上面的支架上，高處的輸送帶也能一直支撐到地面。沒有輸送帶也能單獨立著。橫樑的方向隨上方的輸送帶而變；單獨放置時按放置的方向擺放，可以用扳手轉動。立在地面上的支架，柱腳帶有底座。",
        "컨베이어 벨트 아래에 두는, 벨트와 같은 강철로 된 골조입니다. 벨트 아래에 쌓으면 벨트의 다리가 맨 위 지지대까지 내려오므로, 높은 곳을 지나는 벨트도 땅까지 받칠 수 있습니다. 벨트가 없어도 혼자 세울 수 있습니다. 가로대의 방향은 위의 벨트에 맞춰 바뀌고, 혼자 있을 때는 놓은 방향을 따르며 렌치로 돌릴 수 있습니다. 땅에 선 지지대는 기둥 아래에 받침판이 붙습니다.",
        "Un armazón del mismo acero que la Cinta transportadora, para ponerlo debajo de una cinta. Apilado bajo una cinta, las patas de la cinta bajan hasta el caballete de arriba, así que una cinta que va en alto queda sostenida hasta el suelo. También se sostiene sin cinta. Sus travesaños giran con la cinta de encima; solo, queda atravesado según se puso, y la Llave inglesa lo gira. Donde se apoya en el suelo, sus postes llevan placas de base.",
        "Каркас из той же стали, что и конвейерная лента, — ставится под ленту. Если сложить опоры под лентой, её ножки опускаются на верхнюю опору, так что лента, идущая высоко, держится до самой земли. Стоит и без ленты. Поперечины поворачиваются вслед за лентой над ней; одна опора стоит так, как её поставили, и её поворачивает гаечный ключ. Там, где опора стоит на земле, её стойки опираются на опорные плиты.",
        "Uma armação do mesmo aço da Esteira Transportadora, para pôr debaixo de uma esteira. Empilhados sob uma esteira, as pernas da esteira descem até o cavalete de cima, então uma esteira que passa no alto fica apoiada até o chão. Também fica de pé sem esteira. As travessas giram com a esteira de cima; sozinho, fica atravessado como foi posto, e a Chave Inglesa o gira. Onde fica no chão, os postes ficam sobre placas de base.",
    ),
    "message.nooktech.conveyor_trestle.led": ("It turns with the belt above it", "上のベルトに合わせて向きが決まります", "它随上方的传送带转向",
                                              "它隨上方的輸送帶轉向", "위의 벨트에 맞춰 방향이 정해집니다", "Gira con la cinta que tiene encima",
                                              "Поворачивается вслед за лентой над ней", "Gira com a esteira de cima"),
    # the Conveyor Trestle's hint (client/TecHintTooltips)
    "tooltip.nooktech.hint.conveyor_trestle": (
        "Stack it under a Conveyor Belt: the belt's legs stand on it",
        "ベルトコンベアの下に積むと、ベルトの脚がその上に立ちます",
        "叠放在传送带下方时，传送带的支腿会立在它上面",
        "疊放在輸送帶下方時，輸送帶的支腳會立在它上面",
        "컨베이어 벨트 아래에 쌓으면 벨트의 다리가 그 위에 섭니다",
        "Apilado bajo una Cinta transportadora, las patas de la cinta se apoyan en él",
        "Под конвейерной лентой её ножки встают на эту опору",
        "Empilhado sob uma Esteira Transportadora, as pernas da esteira se apoiam nele",
    ),
}
