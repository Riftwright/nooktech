"""The Ropeway's texts, merged into tools/gen_lang.py's table: its station, towers, cable and gondola, the messages of
stringing a line and riding it, the station's statuses, Jade's lines, the hints, JEI's page, the setting, the
advancements and the sounds' subtitles.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. Vanilla's things by their own names in
each language (gen_lang's check_names).
"""

T = {
    "block.nooktech.ropeway_station": ("Ropeway Station", "ロープウェイ駅", "索道站", "索道站", "로프웨이 역", "Estación de teleférico",
                                       "Станция канатной дороги", "Estação de Teleférico"),
    "block.nooktech.ropeway_tower": ("Ropeway Tower", "ロープウェイ鉄塔", "索道塔架", "索道塔架", "로프웨이 철탑", "Torre de teleférico",
                                     "Опора канатной дороги", "Torre de Teleférico"),
    "block.nooktech.ropeway_pier": ("Ropeway Station Pier", "ロープウェイ駅の台座", "索道站基座", "索道站基座", "로프웨이 역 받침대",
                                    "Pilar de estación de teleférico", "Постамент станции канатной дороги", "Pilar da Estação de Teleférico"),
    "item.nooktech.gondola": ("Gondola", "ゴンドラ", "吊斗", "吊斗", "곤돌라", "Góndola", "Гондола", "Gôndola"),
    "entity.nooktech.gondola": ("Gondola", "ゴンドラ", "吊斗", "吊斗", "곤돌라", "Góndola", "Гондола", "Gôndola"),
    # ---- stringing a line
    "message.nooktech.ropeway.started": (
        "Wire rope started: use it on the next tower or a station", "ワイヤーロープを張り始めました。次の鉄塔か駅に使ってください",
        "开始拉钢丝绳：对下一座塔架或索道站使用", "開始拉鋼索：對下一座塔架或索道站使用", "와이어 로프를 걸었습니다: 다음 철탑이나 역에 사용하세요",
        "Cable empezado: úsalo en la siguiente torre o en una estación", "Трос начат: используйте на следующей опоре или станции",
        "Cabo iniciado: use na próxima torre ou numa estação"),
    "message.nooktech.ropeway.tied": ("Wire rope made fast", "ワイヤーロープを張りました", "钢丝绳已固定", "鋼索已固定", "와이어 로프를 고정했습니다",
                                      "Cable sujeto", "Трос закреплён", "Cabo preso"),
    "message.nooktech.ropeway.finished": (
        "Line finished: %s blocks from station to station", "路線ができました。駅から駅まで%sブロック", "线路完成：两站之间 %s 格",
        "線路完成：兩站之間 %s 格", "노선 완성: 역에서 역까지 %s블록", "Línea terminada: %s bloques de estación a estación",
        "Линия готова от станции до станции, блоков: %s", "Linha pronta: %s blocos de estação a estação"),
    "message.nooktech.ropeway.dropped": ("Wire rope let go", "ワイヤーロープを外しました", "已放下钢丝绳", "已放下鋼索", "와이어 로프를 놓았습니다",
                                         "Cable soltado", "Трос отпущен", "Cabo solto"),
    "message.nooktech.ropeway.too_far": ("Too far: a wire rope reaches 64 blocks", "遠すぎます（ワイヤーロープは64ブロックまで）", "太远了：钢丝绳最长 64 格",
                                         "太遠了：鋼索最長 64 格", "너무 멉니다: 와이어 로프는 64블록까지", "Demasiado lejos: el cable llega a 64 bloques",
                                         "Слишком далеко: трос до 64 блоков", "Longe demais: o cabo alcança 64 blocos"),
    "message.nooktech.ropeway.full": (
        "No room for another wire rope there: a station takes one, a tower two", "そこにはもうワイヤーロープを張れません（駅は1本、鉄塔は2本まで）",
        "那里无法再拉钢丝绳：索道站一根，塔架两根", "那裡無法再拉鋼索：索道站一根，塔架兩根", "거기에는 더 걸 수 없습니다: 역은 1개, 철탑은 2개까지",
        "Ahí no cabe otro cable: una estación lleva uno, una torre dos", "Там нет места для троса: у станции один, у опоры два",
        "Ali não cabe outro cabo: uma estação leva um, uma torre dois"),
    "message.nooktech.ropeway.start_full": (
        "No room for another wire rope where it started", "張り始めた場所にはもうワイヤーロープを張れません", "起点处已无法再拉钢丝绳", "起點處已無法再拉鋼索",
        "처음 건 곳에는 더 걸 수 없습니다", "Donde empezó ya no cabe otro cable", "Там, где трос начат, нет места", "Onde começou já não cabe outro cabo"),
    "message.nooktech.ropeway.already": (
        "These already have a wire rope between them", "この2つはもうワイヤーロープでつながっています", "这两者之间已经拉了钢丝绳", "這兩者之間已經拉了鋼索",
        "이 둘 사이에는 이미 와이어 로프가 있습니다", "Ya hay un cable entre ellos", "Между ними уже натянут трос", "Já há um cabo entre eles"),
    "message.nooktech.ropeway.blocked": (
        "Something is in the way of the wire rope or a gondola on it: the glowing blocks", "ワイヤーロープかゴンドラの通り道に何かがあります（光っているブロック）",
        "钢丝绳或吊斗经过的地方有东西挡着：就是发光的方块", "鋼索或吊斗經過的地方有東西擋著：就是發光的方塊",
        "와이어 로프나 곤돌라가 지나갈 자리에 무언가가 있습니다: 빛나는 블록", "Hay algo en el camino del cable o de una Góndola: los bloques que brillan",
        "На пути троса или гондолы что-то есть: светящиеся блоки", "Há algo no caminho do cabo ou de uma gôndola: os blocos que brilham"),
    "message.nooktech.ropeway.too_short": (
        "Too close: a span needs 3 blocks across the ground", "近すぎます（地面に沿って3ブロック以上）", "太近了：跨距至少要水平 3 格",
        "太近了：跨距至少要水平 3 格", "너무 가깝습니다: 수평으로 3블록 이상 필요합니다", "Demasiado cerca: un tramo necesita 3 bloques en horizontal",
        "Слишком близко: пролёту нужно 3 блока по горизонтали", "Perto demais: um vão precisa de 3 blocos na horizontal"),
    "message.nooktech.ropeway.too_steep": (
        "Too steep: a wire rope climbs at most as much as it runs", "急すぎます（高低差は水平距離まで）", "太陡了：高差不能超过水平距离",
        "太陡了：高差不能超過水平距離", "너무 가파릅니다: 높이 차는 수평 거리까지", "Demasiado empinado: el cable sube como mucho lo que avanza",
        "Слишком круто: трос поднимается не больше, чем проходит", "Íngreme demais: o cabo sobe no máximo o que avança"),
    "message.nooktech.ropeway.too_sharp": (
        "Too sharp a turn at the tower: 45 degrees at most", "鉄塔での曲がりが急すぎます（45度まで）", "塔架处转弯太急：最多 45 度",
        "塔架處轉彎太急：最多 45 度", "철탑에서 너무 급하게 꺾입니다: 45도까지", "Giro demasiado cerrado en la torre: 45 grados como mucho",
        "Слишком крутой поворот у опоры: не больше 45 градусов", "Curva fechada demais na torre: no máximo 45 graus"),
    "message.nooktech.ropeway.loop": (
        "That would bring the line back round on itself", "路線が輪になってしまいます", "这会让线路绕回自身", "這會讓線路繞回自身",
        "노선이 고리가 되어 버립니다", "Así la línea volvería sobre sí misma", "Линия замкнулась бы сама на себя", "Assim a linha voltaria sobre si mesma"),
    "message.nooktech.ropeway.protected": (
        "You may not build there", "そこには張れません（保護されています）", "你不能在那里施工", "你不能在那裡施工", "거기에는 지을 수 없습니다",
        "No puedes construir ahí", "Здесь нельзя строить", "Você não pode construir ali"),
    # ---- the gondola
    "message.nooktech.gondola.no_line": (
        "This station's line is not finished: its wire rope must reach another station", "この駅の路線はまだできていません。ワイヤーロープを別の駅までつないでください",
        "这座索道站的线路还没完成：把钢丝绳接到另一座索道站", "這座索道站的線路還沒完成：把鋼索接到另一座索道站",
        "이 역의 노선이 아직 완성되지 않았습니다: 와이어 로프를 다른 역까지 이으세요", "La línea de esta estación no está terminada: lleva su cable a otra estación",
        "Линия этой станции не готова: дотяните трос до другой станции", "A linha desta estação não está pronta: leve o cabo até outra estação"),
    "message.nooktech.gondola.taken": (
        "A gondola already waits at this station", "この駅にはもうゴンドラが待っています", "这座索道站已有吊斗在等候", "這座索道站已有吊斗在等候",
        "이 역에는 이미 곤돌라가 기다리고 있습니다", "Ya espera una Góndola en esta estación", "На этой станции уже ждёт гондола",
        "Já há uma gôndola esperando nesta estação"),
    "message.nooktech.gondola.protected": (
        "You may not hang a gondola here", "ここにはゴンドラを掛けられません（保護されています）", "你不能在这里挂上吊斗", "你不能在這裡掛上吊斗",
        "여기에는 곤돌라를 걸 수 없습니다", "No puedes colgar una Góndola aquí", "Здесь нельзя повесить гондолу", "Você não pode pendurar uma gôndola aqui"),
    "message.nooktech.gondola.held": (
        "The line is broken: the gondola has stopped. Sneak to step out", "路線が切れたため停止しました。スニークで降りられます",
        "线路断了，吊斗已停下。潜行即可下来", "線路斷了，吊斗已停下。潛行即可下來", "노선이 끊겨 멈췄습니다. 웅크리면 내릴 수 있습니다",
        "La línea se ha roto: la Góndola se ha detenido. Agáchate para bajar", "Линия оборвана: гондола остановилась. Присядьте, чтобы выйти",
        "A linha se rompeu: a gôndola parou. Agache para descer"),
    "message.nooktech.gondola.wait": (
        "Wait for the station to step out", "降りるのは駅に着いてから", "到站后才能下来", "到站後才能下來", "역에 도착한 뒤에 내리세요",
        "Espera a la estación para bajar", "Выйти можно только на станции", "Espere a estação para descer"),
    # ---- the station's statuses and Jade's lines
    "gui.nooktech.status.no_line": ("No wire rope", "ワイヤーロープなし", "没有钢丝绳", "沒有鋼索", "와이어 로프 없음", "Sin cable", "Нет троса", "Sem cabo"),
    "gui.nooktech.status.line_unfinished": ("Line not finished", "路線が未完成", "线路未完成", "線路未完成", "노선 미완성", "Línea sin terminar",
                                            "Линия не готова", "Linha incompleta"),
    "gui.nooktech.status.no_gondola": ("No gondola here", "ゴンドラなし", "没有吊斗", "沒有吊斗", "곤돌라 없음", "Sin Góndola", "Нет гондолы", "Sem gôndola"),
    "gui.nooktech.status.loading": ("Loading", "積み込み中", "装载中", "裝載中", "싣는 중", "Cargando", "Погрузка", "Carregando"),
    "gui.nooktech.status.no_line.detail": (
        "Use a Wire Rope on it, then on a tower or another station", "ワイヤーロープをこの駅に使い、続けて鉄塔か別の駅に使ってください",
        "对它使用钢丝绳，再对塔架或另一座索道站使用", "對它使用鋼索，再對塔架或另一座索道站使用",
        "와이어 로프를 이 역에 쓰고, 이어서 철탑이나 다른 역에 쓰세요", "Usa un Cable de acero en ella y luego en una torre o en otra estación",
        "Используйте на ней стальной трос, затем на опоре или другой станции",
        "Use um Cabo de Aço nela e depois numa torre ou noutra estação"),
    "gui.nooktech.status.line_unfinished.detail": (
        "Its wire rope does not reach another station yet, or a tower or wire rope on the way is gone",
        "ワイヤーロープがまだ別の駅まで届いていないか、途中の鉄塔やワイヤーロープがなくなっています",
        "钢丝绳还没接到另一座索道站，或途中的塔架、钢丝绳没了", "鋼索還沒接到另一座索道站，或途中的塔架、鋼索沒了",
        "와이어 로프가 아직 다른 역에 닿지 않았거나, 중간의 철탑이나 와이어 로프가 없어졌습니다",
        "Su cable aún no llega a otra estación, o falta una torre o un cable en el camino",
        "Трос ещё не дотянут до другой станции, или на пути пропала опора или трос",
        "O cabo ainda não chega a outra estação, ou falta uma torre ou um cabo no caminho"),
    "gui.nooktech.status.no_gondola.detail": (
        "Use a Gondola on it to hang one at its wheel", "ゴンドラをこの駅に使うと、滑車に掛けられます", "对它使用吊斗，即可挂到它的轮上",
        "對它使用吊斗，即可掛到它的輪上", "곤돌라를 이 역에 쓰면 바퀴에 걸 수 있습니다", "Usa una Góndola en ella para colgarla de su rueda",
        "Используйте на ней гондолу, чтобы повесить её на колесо", "Use uma Gôndola nela para pendurá-la na roda"),
    "gui.nooktech.status.loading.detail": (
        "The gondola leaves when full, 30 seconds after its first load, or on a redstone pulse",
        "ゴンドラは満杯になるか、最初の荷から30秒たつか、レッドストーン信号で出発します",
        "吊斗装满、第一件货物装上后过 30 秒，或收到红石脉冲时出发", "吊斗裝滿、第一件貨物裝上後過 30 秒，或收到紅石脈衝時出發",
        "곤돌라는 가득 차거나, 첫 짐을 싣고 30초가 지나거나, 레드스톤 신호를 받으면 출발합니다",
        "La Góndola sale llena, 30 segundos después de su primera carga o con un pulso de redstone",
        "Гондола отправляется полной, через 30 секунд после первого груза или по импульсу редстоуна",
        "A gôndola parte cheia, 30 segundos após a primeira carga ou com um pulso de redstone"),
    "gui.nooktech.ropeway_station.line": (
        "Line: %s blocks, %s towers", "路線：%sブロック、鉄塔%s基", "线路：%s 格，塔架 %s 座", "線路：%s 格，塔架 %s 座", "노선: %s블록, 철탑 %s개",
        "Línea: %s bloques, %s torres", "Линия: %s бл., опор: %s", "Linha: %s blocos, %s torres"),
    "gui.nooktech.ropeway_tower.cables": ("Wire ropes: %s / %s", "ワイヤーロープ：%s / %s", "钢丝绳：%s / %s", "鋼索：%s / %s", "와이어 로프: %s / %s",
                                          "Cables: %s / %s", "Тросы: %s / %s", "Cabos: %s / %s"),
    # ---- hints
    "tooltip.nooktech.hint.ropeway_station": (
        "Sends what is put in, receives what comes; it sends by itself from the end its gondola hangs at",
        "入れた物を送り、届いた物を受け取ります。ゴンドラを掛けた側から自動で送ります",
        "送出放进去的东西，接收运来的东西；从挂上吊斗的那一端自动发送",
        "送出放進去的東西，接收運來的東西；從掛上吊斗的那一端自動發送",
        "넣은 것을 보내고 온 것을 받습니다. 곤돌라를 건 쪽에서 자동으로 보냅니다",
        "Envía lo que se le pone y recibe lo que llega; envía sola desde el extremo donde cuelga su Góndola",
        "Отправляет положенное, принимает прибывшее; сама отправляет с того конца, где висит гондола",
        "Envia o que se põe nela e recebe o que chega; envia sozinha da ponta onde a gôndola está pendurada",
    ),
    "tooltip.nooktech.hint.ropeway_tower": (
        "Stations join directly up to 64 blocks; towers relay longer lines, turn them up to 45° and lift them over the land. The Wire Rope rests on the top of a stack",
        "駅どうしは64ブロックまで直結。鉄塔は長い路線を中継し、45度まで曲げ、地形を越えます。積んだ最上段にワイヤーロープが乗ります",
        "索道站相距64格内可直接相连；塔架接力更长的线路、最多转弯45度、越过地形。钢丝绳架在堆起的最顶端",
        "索道站相距64格內可直接相連；塔架接力更長的線路、最多轉彎45度、越過地形。鋼索架在堆起的最頂端",
        "역끼리는 64블록까지 바로 잇습니다. 철탑은 긴 노선을 중계하고, 45도까지 꺾고, 지형을 넘깁니다. 와이어 로프는 쌓은 맨 위에 얹힙니다",
        "Las estaciones se unen directamente a hasta 64 bloques; las torres prolongan líneas más largas, las giran hasta 45° y las elevan sobre el terreno. El Cable de acero descansa en lo alto de la pila",
        "Станции соединяются напрямую до 64 блоков; опоры продлевают длинные линии, поворачивают их до 45° и поднимают над местностью. Стальной трос лежит на верхней опоре",
        "As estações se ligam direto a até 64 blocos; as torres prolongam linhas mais longas, as viram até 45° e as erguem sobre o terreno. O Cabo de Aço descansa no topo da pilha",
    ),
    "tooltip.nooktech.hint.ropeway_pier": (
        "Stack under a Ropeway Station to raise it; climbed by the ladder inside, it passes cargo and power up to the station",
        "ロープウェイ駅の下に積んで駅を高くします。中のはしごで登れ、荷物と電力を駅まで通します",
        "堆在索道站下方把它垫高；可沿里面的梯子爬上去，货物和电力都能经它送到索道站",
        "堆在索道站下方把它墊高；可沿裡面的梯子爬上去，貨物和電力都能經它送到索道站",
        "로프웨이 역 밑에 쌓아 역을 높입니다. 안의 사다리로 오를 수 있고, 짐과 전력을 역까지 전달합니다",
        "Apílalo bajo una Estación de teleférico para elevarla; se sube por la escalera de mano de dentro y pasa carga y energía a la estación",
        "Ставьте под станцию канатной дороги, чтобы поднять её; внутри лестница, а груз и энергия проходят сквозь него к станции",
        "Empilhe sob uma Estação de Teleférico para erguê-la; sobe-se pela escada de mão de dentro, e ele passa carga e energia à estação",
    ),
    "tooltip.nooktech.hint.gondola": (
        "Use on a finished line's station; step in to ride, sneak-use for cargo, hit it at a station or stopped to take it down",
        "完成した路線の駅に使います。乗り込むと移動、スニーク＋使うで荷物、駅か停止中に叩くと外せます",
        "对线路已完成的索道站使用；走进去乘坐，潜行+使用打开货物，在站内或停下时攻击即可拆下",
        "對線路已完成的索道站使用；走進去乘坐，潛行+使用打開貨物，在站內或停下時攻擊即可拆下",
        "완성된 노선의 역에 사용합니다. 올라타면 이동, 웅크리고 사용하면 짐, 역이나 멈췄을 때 때리면 뗍니다",
        "Úsala en la estación de una línea terminada; súbete para viajar, agáchate y úsala para la carga, golpéala en una estación o parada para quitarla",
        "Используйте на станции готовой линии; войдите, чтобы ехать, крадучись — груз, удар на станции или на стоянке снимает её",
        "Use na estação de uma linha pronta; entre para viajar, agache e use para a carga, bata nela numa estação ou parada para tirá-la",
    ),
    "gui.nooktech.gondola.use": (
        "Step in to ride · sneak-use: cargo · hit: take it down", "乗り込む：移動・スニーク＋使う：荷物・叩く：外す",
        "走进去：乘坐·潜行+使用：货物·攻击：拆下", "走進去：乘坐·潛行+使用：貨物·攻擊：拆下", "올라타기: 이동 · 웅크리고 사용: 짐 · 때리기: 떼기",
        "Súbete: viajar · agáchate y usa: carga · golpea: quitar", "Войти: ехать · использовать крадучись: груз · ударить: снять",
        "Entre: viajar · agache e use: carga · bata: tirar"),
    "gui.nooktech.gondola.moving": (
        "Running: it can be taken down at a station or when it stops", "走行中：駅に着くか止まると外せます", "运行中：到站或停下后可拆下",
        "運轉中：到站或停下後可拆下", "운행 중: 역에 닿거나 멈추면 뗄 수 있습니다", "En marcha: se puede quitar en una estación o cuando se pare",
        "В пути: снять можно на станции или когда остановится", "Em movimento: pode ser tirada numa estação ou quando parar"),
    "config.jade.plugin_nooktech.gondola": ("Gondola", "ゴンドラ", "吊斗", "吊斗", "곤돌라", "Góndola", "Гондола", "Gôndola"),
    # ---- JEI
    "jei.nooktech.info.ropeway": (
        "A cargo cable car that carries people too. Set up two Ropeway Stations: up to 64 blocks apart they can be joined directly. For a longer line, set Ropeway Towers between them, up to 64 blocks apart: towers relay the line, turn it up to 45 degrees and lift it over ground in the way, stacked as high as you like with the wire rope on the top. Use a Wire Rope on a station, then each tower in turn, then the other station, a coil a span: the line is finished, however long. A gondola needs about 3 blocks of clear room under the wire rope. A station can stand on Ropeway Station Piers, stacked as high as needed, so a line runs downhill from it without a cliff: climb them by the ladder inside, from their open front, and build a deck beside the raised station (Catwalks, say) to board. A hopper or belt at any pier's side loads the station, a hopper under the lowest pier takes what it received, and an Energy Cable at any pier powers it; a rider arriving at a raised station with nowhere to stand beside it is set down at the foot of the piers. Use a Gondola on a station to hang it at its wheel. What goes into the station (by hand, a hopper, a Long Hopper or a belt) is loaded into its gondola, which leaves when full, 30 seconds after its first load, or on a redstone pulse, runs slowly over the towers to the other station, hands its cargo in there (taken out below) and comes back. Step into a waiting gondola to ride; it leaves three seconds later and sets you down at the other station. One station needs power (20 FE/t for each gondola running). While a gondola runs, the chunks along its line stay loaded. A broken line stops it safely, its cargo kept.",
        "人も乗れる荷物用のロープウェイです。ロープウェイ駅を2つ置きます。64ブロック以内なら駅どうしを直接つなげます。それより長い路線には、間にロープウェイ鉄塔を立てます（間隔は64ブロックまで）。鉄塔は路線を中継し、45度まで曲げ、じゃまな地形を越えさせます。好きな高さまで積め、ワイヤーロープはいちばん上に乗ります。ワイヤーロープを駅、鉄塔を順番に、最後にもう一方の駅へと使えば（1区間に1本）、どんなに長くても路線のできあがりです。ゴンドラが通るには、ワイヤーロープの下に3ブロックほどの空きが必要です。駅はロープウェイ駅の台座の上に置けます。必要なだけ積んで駅を高くすれば、崖がなくても駅から下っていく路線を作れます。台座は開いた正面から中のはしごで登れます。高くした駅のそばには、キャットウォークなどで乗り場を作ってください。どの台座の横からでもホッパーやベルトで駅に荷物を入れられ、いちばん下の台座の下のホッパーが届いた荷物を受け取り、どの台座にエネルギーケーブルをつないでも駅に電力が届きます。高い駅に着いたとき、そばに立てる場所がなければ、台座のふもとに降ろしてくれます。ゴンドラを駅に使うと滑車に掛かります。駅に入れたもの（手で、ホッパー、ロングホッパー、ベルトから）はゴンドラに積まれ、満杯になるか、最初の荷から30秒たつか、レッドストーン信号で出発し、鉄塔の上をゆっくり越えてもう一方の駅に荷物を渡し（下から取り出せます）、戻ってきます。待っているゴンドラに乗り込むと3秒後に出発し、向こうの駅で降ろしてくれます。電力はどちらかの駅に必要です（走っているゴンドラ1台につき 20 FE/t）。ゴンドラが走っている間、路線沿いのチャンクは読み込まれたままになります。路線が切れると安全に止まり、荷物はなくなりません。",
        "一种也能载人的货运索道。放置两座索道站：相距 64 格以内可以直接相连。更长的线路就在它们之间立起索道塔架（间距最多 64 格）：塔架负责接力线路、转弯最多 45 度、越过挡路的地形，想堆多高都行，钢丝绳架在顶端。拿钢丝绳依次对一座索道站、每座塔架、另一座索道站使用（每段一卷），无论多长，线路就完成了。吊斗经过时，钢丝绳下方需要约 3 格的空间。索道站可以放在索道站基座上：按需要堆高，没有悬崖也能让线路从站里往下走；从基座敞开的正面沿里面的梯子爬上去，并在垫高的索道站旁用检修步道等搭一个上车平台。任一基座侧面的漏斗或传送带都能给索道站装货，最下面那块基座下方的漏斗接收运到的货物，任一基座接上能量线缆就能给索道站供电；乘客到达垫高的索道站时若旁边没有落脚处，会被放到基座脚下。对索道站使用吊斗，就能把它挂到轮上。放进索道站的东西（手放、漏斗、长漏斗或传送带）会装进吊斗；吊斗装满、第一件货物装上后过 30 秒，或收到红石脉冲时出发，缓缓越过塔架到达另一座索道站，把货物交进去（从下方取出），然后返回。走进等候中的吊斗即可乘坐：三秒后出发，把你送到另一座索道站。任一端的索道站需要电力（每台运行中的吊斗 20 FE/t）。吊斗运行时，沿线的区块会保持加载。线路断了它会安全停下，货物不会丢失。",
        "一種也能載人的貨運索道。放置兩座索道站：相距 64 格以內可以直接相連。更長的線路就在它們之間立起索道塔架（間距最多 64 格）：塔架負責接力線路、轉彎最多 45 度、越過擋路的地形，想堆多高都行，鋼索架在頂端。拿鋼索依次對一座索道站、每座塔架、另一座索道站使用（每段一捲），無論多長，線路就完成了。吊斗經過時，鋼索下方需要約 3 格的空間。索道站可以放在索道站基座上：按需要堆高，沒有懸崖也能讓線路從站裡往下走；從基座敞開的正面沿裡面的梯子爬上去，並在墊高的索道站旁用檢修步道等搭一個上車平台。任一基座側面的漏斗或輸送帶都能給索道站裝貨，最下面那塊基座下方的漏斗接收運到的貨物，任一基座接上能量纜線就能給索道站供電；乘客到達墊高的索道站時若旁邊沒有落腳處，會被放到基座腳下。對索道站使用吊斗，就能把它掛到輪上。放進索道站的東西（手放、漏斗、長漏斗或輸送帶）會裝進吊斗；吊斗裝滿、第一件貨物裝上後過 30 秒，或收到紅石脈衝時出發，緩緩越過塔架到達另一座索道站，把貨物交進去（從下方取出），然後返回。走進等候中的吊斗即可乘坐：三秒後出發，把你送到另一座索道站。任一端的索道站需要電力（每台運轉中的吊斗 20 FE/t）。吊斗運轉時，沿線的區塊會保持載入。線路斷了它會安全停下，貨物不會遺失。",
        "사람도 탈 수 있는 화물용 로프웨이입니다. 로프웨이 역을 두 개 놓습니다. 64블록 안이라면 역끼리 바로 이을 수 있습니다. 더 긴 노선은 그 사이에 로프웨이 철탑을 세웁니다(간격은 64블록까지). 철탑은 노선을 중계하고, 45도까지 꺾고, 가로막는 지형을 넘게 하며, 원하는 높이까지 쌓을 수 있고 와이어 로프는 맨 위에 얹힙니다. 와이어 로프를 역, 철탑들, 다른 역 순서로 사용하면(한 구간에 하나) 아무리 길어도 노선이 완성됩니다. 곤돌라가 지나가려면 와이어 로프 아래에 3블록쯤 빈 공간이 필요합니다. 역은 로프웨이 역 받침대 위에 놓을 수 있습니다. 필요한 만큼 쌓아 역을 높이면 절벽이 없어도 역에서 내려가는 노선을 만들 수 있습니다. 받침대는 열린 앞쪽에서 안의 사다리로 오르고, 높인 역 옆에는 캣워크 등으로 타는 곳을 만드세요. 어느 받침대 옆에서든 호퍼나 벨트로 역에 짐을 넣을 수 있고, 맨 아래 받침대 밑의 호퍼가 받은 짐을 꺼내며, 어느 받침대에 에너지 케이블을 이어도 역에 전력이 갑니다. 높은 역에 도착했을 때 옆에 설 곳이 없으면 받침대 아래에 내려 줍니다. 곤돌라를 역에 쓰면 바퀴에 걸립니다. 역에 넣은 것(손으로, 호퍼, 롱 호퍼, 벨트로)은 곤돌라에 실리고, 곤돌라는 가득 차거나 첫 짐을 싣고 30초가 지나거나 레드스톤 신호를 받으면 출발해 철탑 위를 천천히 넘어 다른 역에 짐을 건네고(아래로 꺼낼 수 있습니다) 돌아옵니다. 기다리는 곤돌라에 올라타면 3초 뒤에 출발해 다른 역에 내려 줍니다. 전력은 어느 한쪽 역에 필요합니다(달리는 곤돌라 1대당 20 FE/t). 곤돌라가 달리는 동안 노선을 따라 청크가 계속 불러와집니다. 노선이 끊기면 안전하게 멈추고, 짐은 사라지지 않습니다.",
        "Un teleférico de carga que también lleva personas. Coloca dos Estaciones de teleférico: a hasta 64 bloques se unen directamente. Para una línea más larga, pon Torres de teleférico entre ellas, a hasta 64 bloques: las torres prolongan la línea, la giran hasta 45 grados y la elevan sobre el terreno que estorbe, apiladas tan altas como quieras, con el cable en la cima. Usa un Cable de acero en una estación, luego en cada torre por orden y luego en la otra estación, un rollo por tramo: la línea queda terminada, sea lo larga que sea. Una Góndola necesita unos 3 bloques libres bajo el cable. Una estación puede alzarse sobre Pilares de estación de teleférico, apilados tan altos como haga falta, para que una línea baje desde ella sin un acantilado: se suben por la escalera de mano de dentro, desde su frente abierto, y junto a la estación elevada se construye una plataforma (de Pasarelas, por ejemplo) para subir a la Góndola. Una tolva o una cinta al costado de cualquier pilar carga la estación, una tolva bajo el pilar más bajo recoge lo que recibió y un Cable de energía en cualquier pilar la alimenta; quien llega a una estación elevada sin sitio donde pisar a su lado baja al pie de los pilares. Usa una Góndola en una estación para colgarla de su rueda. Lo que entra en la estación (a mano, con una tolva, una Tolva larga o una cinta) se carga en su Góndola, que sale llena, 30 segundos después de su primera carga o con un pulso de redstone, pasa despacio sobre las torres hasta la otra estación, entrega allí su carga (se saca por debajo) y vuelve. Súbete a una Góndola que espera para viajar: sale tres segundos después y te deja en la otra estación. Una estación necesita energía (20 FE/t por cada Góndola en marcha). Mientras una Góndola va por la línea, los chunks a lo largo de ella siguen cargados. Una línea rota la detiene sin peligro, con su carga intacta.",
        "Грузовая канатная дорога, которая возит и людей. Поставьте две станции канатной дороги: до 64 блоков друг от друга их можно соединить напрямую. Для более длинной линии ставьте между ними опоры канатной дороги не дальше 64 блоков друг от друга: опоры продлевают линию, поворачивают её до 45 градусов и поднимают над мешающей местностью; ставьте их друг на друга сколько угодно, трос ляжет на верхнюю. Используйте стальной трос на станции, затем по очереди на каждой опоре и на другой станции, по мотку на пролёт: линия готова, какой бы длинной она ни была. Гондоле нужно около 3 свободных блоков под тросом. Станцию можно поставить на постаменты станции канатной дороги, друг на друга сколько нужно, чтобы пустить линию от неё вниз без обрыва: на них поднимаются по лестнице внутри, с открытой передней стороны, а рядом с поднятой станцией стройте площадку (например, из мостков), чтобы садиться в гондолу. Воронка или конвейер сбоку любого постамента загружают станцию, воронка под нижним постаментом забирает полученное, а энергокабель у любого постамента питает её; пассажир, прибывший на поднятую станцию, рядом с которой негде встать, высаживается у подножия постаментов. Используйте гондолу на станции, чтобы повесить её на колесо. Положенное в станцию (руками, воронкой, длинной воронкой или конвейером) грузится в гондолу; она отправляется полной, через 30 секунд после первого груза или по импульсу редстоуна, медленно проходит над опорами к другой станции, сдаёт там груз (его забирают снизу) и возвращается. Войдите в ждущую гондолу, чтобы ехать: через три секунды она тронется и высадит вас на другой станции. Питание нужно одной из станций (20 FE/t на каждую едущую гондолу). Пока гондола едет, чанки вдоль линии остаются загруженными. Оборванная линия безопасно останавливает её, груз не теряется.",
        "Um teleférico de carga que também leva pessoas. Coloque duas Estações de Teleférico: a até 64 blocos, elas se ligam direto. Para uma linha mais longa, ponha Torres de Teleférico entre elas, a até 64 blocos: as torres prolongam a linha, a viram até 45 graus e a erguem sobre o terreno no caminho, empilhadas tão altas quanto quiser, com o cabo no topo. Use um Cabo de Aço numa estação, depois em cada torre por ordem e depois na outra estação, um rolo por vão: a linha fica pronta, por mais longa que seja. Uma gôndola precisa de uns 3 blocos livres sob o cabo. Uma estação pode ficar sobre Pilares da Estação de Teleférico, empilhados tão altos quanto preciso, para que a linha desça dela sem um penhasco: sobe-se pela escada de mão de dentro, pela frente aberta, e ao lado da estação erguida constrói-se uma plataforma (de Passarelas, por exemplo) para embarcar. Um funil ou esteira ao lado de qualquer pilar carrega a estação, um funil sob o pilar mais baixo recolhe o que ela recebeu, e um Cabo de Energia em qualquer pilar a alimenta; quem chega a uma estação erguida sem onde pisar ao lado desce ao pé dos pilares. Use uma Gôndola numa estação para pendurá-la na roda. O que entra na estação (à mão, por um funil, um Funil Longo ou uma esteira) é carregado na gôndola, que parte cheia, 30 segundos após a primeira carga ou com um pulso de redstone, passa devagar sobre as torres até a outra estação, entrega lá a carga (retirada por baixo) e volta. Entre numa gôndola que espera para viajar: ela parte três segundos depois e deixa você na outra estação. Uma estação precisa de energia (20 FE/t por gôndola em movimento). Enquanto uma gôndola anda, os chunks ao longo da linha ficam carregados. Uma linha rompida a para com segurança, sem perder a carga.",
    ),
    # ---- the setting
    "nooktech.configuration.ropeway": ("Ropeway", "ロープウェイ", "索道", "索道", "로프웨이", "Teleférico", "Канатная дорога", "Teleférico"),
    "nooktech.configuration.ropeway.tooltip": (
        "The Ropeway: two Ropeway Stations, raised on Ropeway Station Piers if need be, Ropeway Towers between them and the Wire Rope strung station to tower to station, and the Gondolas that carry cargo and players along it, the chunks on the way kept loaded while one runs.",
        "ロープウェイ。2つのロープウェイ駅（ロープウェイ駅の台座で高くもできます）、その間のロープウェイ鉄塔、駅から鉄塔を経て駅まで張るワイヤーロープ、そして荷物とプレイヤーを運ぶゴンドラ。走っている間は路線沿いのチャンクが読み込まれたままになります。",
        "索道：两座索道站（可用索道站基座垫高）、它们之间的索道塔架、从站经塔架拉到站的钢丝绳，以及沿线运送货物和玩家的吊斗；吊斗运行时沿线区块保持加载。",
        "索道：兩座索道站（可用索道站基座墊高）、它們之間的索道塔架、從站經塔架拉到站的鋼索，以及沿線運送貨物和玩家的吊斗；吊斗運轉時沿線區塊保持載入。",
        "로프웨이. 로프웨이 역 두 개(로프웨이 역 받침대로 높일 수도 있습니다), 그 사이의 로프웨이 철탑, 역에서 철탑을 거쳐 역까지 거는 와이어 로프, 그리고 짐과 플레이어를 나르는 곤돌라. 달리는 동안 노선의 청크가 계속 불러와집니다.",
        "El teleférico: dos Estaciones de teleférico, alzadas sobre Pilares de estación de teleférico si hace falta, Torres de teleférico entre ellas y el Cable de acero tendido de estación a torre y a estación, y las Góndolas que llevan carga y jugadores por él; los chunks del camino siguen cargados mientras una va.",
        "Канатная дорога: две станции канатной дороги, при нужде поднятые на постаменты, опоры канатной дороги между ними, стальной трос от станции через опоры к станции и гондолы, везущие по нему грузы и игроков; пока гондола едет, чанки на пути остаются загруженными.",
        "O Teleférico: duas Estações de Teleférico, erguidas sobre Pilares da Estação de Teleférico se preciso, Torres de Teleférico entre elas e o Cabo de Aço esticado de estação a torre e a estação, e as Gôndolas que levam carga e jogadores por ele; os chunks do caminho ficam carregados enquanto uma anda.",
    ),
    # ---- the sounds' subtitles
    "subtitles.nooktech.block.ropeway_station.run": ("Ropeway Station's bull wheel turns", "ロープウェイ駅の滑車が回る", "索道站轮：转动", "索道站輪轉動", "로프웨이 역의 바퀴가 돎",
                                                     "Gira la rueda de la Estación de teleférico", "Вращается колесо станции канатной дороги", "Roda da Estação de Teleférico gira"),
    "subtitles.nooktech.block.ropeway_tower.clatter": ("Ropeway Tower sheaves clatter", "ロープウェイ鉄塔の滑車が鳴る", "索道塔架滑轮：咔嗒作响", "索道塔架滑輪喀噠作響",
                                                       "로프웨이 철탑 도르래가 덜컹거림", "Traquetean las poleas de la Torre de teleférico", "Стучат ролики опоры канатной дороги", "Polias da Torre de Teleférico chacoalham"),
    "subtitles.nooktech.entity.gondola.creak": ("Gondola creaks", "ゴンドラがきしむ", "吊斗：嘎吱作响", "吊斗嘎吱作響", "곤돌라가 삐걱거림",
                                                "Cruje la Góndola", "Скрипит гондола", "Gôndola range"),
    "subtitles.nooktech.item.zipline_cable.fasten": ("Wire Rope made fast", "ワイヤーロープが固定される", "钢丝绳：固定", "固定鋼索",
                                                  "와이어 로프가 고정됨", "Cable de acero sujeto", "Стальной трос закреплён", "Cabo de Aço preso"),
    "subtitles.nooktech.item.zipline_cable.unfasten": ("Wire Rope let go", "ワイヤーロープが外れる", "钢丝绳：放下", "放下鋼索",
                                                    "와이어 로프가 풀림", "Cable de acero soltado", "Стальной трос отпущен", "Cabo de Aço solto"),
    "message.nooktech.ropeway.tied_on": (
        "Wire rope made fast: on to the next",
        "ワイヤーロープを張りました。続けて次へ",
        "钢丝绳已固定：继续拉向下一处",
        "鋼索已固定：繼續拉向下一處",
        "와이어 로프를 고정했습니다: 이어서 다음으로",
        'Cable sujeto: sigue hasta el siguiente',
        'Трос закреплён: тяните дальше',
        'Cabo preso: siga até o próximo',
    ),
    "gui.nooktech.ropeway_station.send": (
        'Send',
        '送る荷物',
        '发送',
        '發送',
        '보낼 짐',
        'Enviar',
        'Отправка',
        'Enviar',
    ),
    "gui.nooktech.ropeway_station.received": (
        'Received',
        '届いた荷物',
        '已收到',
        '已收到',
        '받은 짐',
        'Recibido',
        'Получено',
        'Recebido',
    ),
    "gui.nooktech.status.ropeway_station.idle": (
        'Gondola waiting',
        'ゴンドラ待機中',
        '吊斗等候中',
        '吊斗等候中',
        '곤돌라 대기 중',
        'Góndola esperando',
        'Гондола ждёт',
        'Gôndola aguardando',
    ),
    "gui.nooktech.status.ropeway_station.idle.detail": (
        'Put cargo in to send it, step in to ride, or send it with a redstone pulse',
        '荷物を入れると送ります。乗り込むか、レッドストーン信号でも出発します',
        '放入货物即可发送；走进去乘坐，或用红石脉冲发车',
        '放入貨物即可發送；走進去乘坐，或用紅石脈衝發車',
        '짐을 넣으면 보냅니다. 올라타거나 레드스톤 신호로도 출발합니다',
        'Mete carga para enviarla, súbete para viajar o envíala con un pulso de redstone',
        'Положите груз, чтобы отправить, войдите, чтобы ехать, или подайте импульс редстоуна',
        'Coloque carga para enviá-la, entre para viajar ou envie com um pulso de redstone',
    ),
}

# a station's wheel and rope turning, now and then while its line runs: a cart's rumble taken low; a tower's sheaves as
# a grip passes over, a chain's clank; a gondola's hanger, an iron door's creak taken low; the cable as the zipline's
SOUNDS = {
    # higher than Nookworks' Diesel Generator, the same minecart at 0.55 (r21 review, D13-8)
    "block.ropeway_station.run": [("minecraft:entity.minecart.riding", 0.3, 0.75)],
    "block.ropeway_tower.clatter": [("minecraft:block.chain.place", 0.7, 0.6)],
    "entity.gondola.creak": [("minecraft:block.iron_door.open", 0.25, 0.55)],
    "item.zipline_cable.fasten": [("minecraft:block.chain.place", 0.9, 0.8)],
    "item.zipline_cable.unfasten": [("minecraft:block.chain.break", 0.8, 0.85)],
}
