"""Nook Technology's eight languages, as Nookworks has them: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.

Every string in one table, each key with its eight; the Japanese written in Japanese with Nookworks' in-game names.
Also assets/nooktech/sounds.json (SOUNDS), each sound beside the subtitle it shows, so neither is written without the
other (dev.nooktech.registry.TecSounds registers them). Then it checks that the texts call Nookworks' things and
vanilla's by their own names in each language (check_names), and that the Japanese, Chinese and Korean screen titles and
status lines fit their screens (check_fit), and fails if one does not.
Run from the mod folder:  python tools/gen_lang.py
"""
import ast
import io
import json
import re
import unicodedata
import zipfile
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
LANG = MOD / "src/main/resources/assets/nooktech/lang"
CODES = ("en_us", "ja_jp", "zh_cn", "zh_tw", "ko_kr", "es_es", "ru_ru", "pt_br")
# Minecraft falls back from a regional language only to English, never to its sibling: these are written as copies, as
# Nookworks' are - Hong Kong reads Taiwan's Traditional Chinese, Latin America the neutral Spanish, Portugal Brazil's.
COPIES = {"zh_hk": "zh_tw", **{code: "es_es" for code in ("es_mx", "es_ar", "es_cl", "es_ec", "es_uy", "es_ve")}, "pt_pt": "pt_br"}

T = {
    "itemGroup.nooktech": ("Nook Technology",) * 8,
    # ---- blocks and items
    "block.nooktech.long_hopper_intake": ("Long Hopper Intake", "ロングホッパー吸入口", "长漏斗吸入口", "長漏斗吸入口", "롱 호퍼 흡입구",
                                          "Toma de la tolva larga", "Приёмник длинной воронки", "Entrada do Funil Longo"),
    "block.nooktech.long_hopper_pipe": ("Long Hopper Pipe", "ロングホッパー管", "长漏斗管道", "長漏斗管道", "롱 호퍼 관",
                                        "Tubo de la tolva larga", "Труба длинной воронки", "Tubo do Funil Longo"),
    "block.nooktech.long_hopper_outlet": ("Long Hopper Outlet", "ロングホッパー排出口", "长漏斗排出口", "長漏斗排出口", "롱 호퍼 배출구",
                                          "Salida de la tolva larga", "Выход длинной воронки", "Saída do Funil Longo"),
    "item.nooktech.long_hopper": (
        "Long Hopper",
        "ロングホッパー",
        "长漏斗",
        "長漏斗",
        "롱 호퍼",
        "Tolva larga",
        "Длинная воронка",
        "Funil Longo",
    ),
    "block.nooktech.short_range_magnet_chest": (
        "Short-Range Magnet Chest",
        "近距離マグネットチェスト",
        "近距磁力箱子",
        "近距磁力箱",
        "근거리 자석 상자",
        "Cofre imantado de corto alcance",
        "Магнитный сундук ближнего действия",
        "Baú Magnético de Curto Alcance",
    ),
    "container.nooktech.short_range_magnet_chest": (
        "Pull range: 1 block",
        "吸い込む範囲 1ブロック",
        "吸取半径1格",
        "吸取半徑1格",
        "흡수 범위 1블록",
        "Alcance: 1 bloque",
        "Радиус: 1 блок",
        "Alcance: 1 bloco",
    ),
    "block.nooktech.electric_sifter": ("Electric Sifter", "電動ふるい機", "电动筛分机", "電動篩分機", "전동 체질기",
                                       "Tamiz eléctrico", "Электрическое сито", "Peneira Elétrica"),
    "block.nooktech.fishing_machine": ("Fishing Machine", "釣り機", "钓鱼机", "釣魚機", "낚시 기계", "Máquina de pesca",
                                       "Рыболовная машина", "Máquina de Pesca"),
    "block.nooktech.battery": ("Battery", "蓄電池", "蓄电池", "蓄電池", "축전지", "Batería", "Аккумулятор", "Bateria"),
    "block.nooktech.large_battery": ("Large Battery", "大型蓄電池", "大型蓄电池", "大型蓄電池", "대형 축전지",
                                     "Batería grande", "Большой аккумулятор", "Bateria Grande"),
    "item.nooktech.graphite": ("Graphite", "黒鉛", "石墨", "石墨", "흑연", "Grafito", "Графит", "Grafite"),
    "item.nooktech.iron_electrode": ("Iron Electrode", "鉄の電極", "铁电极", "鐵電極", "철 전극", "Electrodo de hierro", "Железный электрод",
                                     "Eletrodo de Ferro"),
    "item.nooktech.graphite_electrode": ("Graphite Electrode", "黒鉛の電極", "石墨电极", "石墨電極", "흑연 전극", "Electrodo de grafito",
                                         "Графитовый электрод", "Eletrodo de Grafite"),
    "item.nooktech.diamond_electrode": ("Diamond Electrode", "ダイヤモンドの電極", "钻石电极", "鑽石電極", "다이아몬드 전극",
                                        "Electrodo de diamante", "Алмазный электрод", "Eletrodo de Diamante"),
    "item.nooktech.velarium_electrode": ("Velarium Electrode", "ヴェラリウムの電極", "维拉里姆电极", "維拉里姆電極", "벨라리움 전극",
                                         "Electrodo de velario", "Велариевый электрод", "Eletrodo de Velário"),
    # Nookworks' Sorter Gears, named so while the add-on is installed
    "item.nooktech.gold_speed_gear": ("Golden Speed Gear", "金の加速ギア", "金加速齿轮", "金加速齒輪", "금 가속 기어",
                                      "Engranaje acelerador de oro", "Золотая ускоряющая шестерня", "Engrenagem Aceleradora de Ouro"),
    "item.nooktech.diamond_speed_gear": ("Diamond Speed Gear", "ダイヤモンドの加速ギア", "钻石加速齿轮", "鑽石加速齒輪", "다이아몬드 가속 기어",
                                         "Engranaje acelerador de diamante", "Алмазная ускоряющая шестерня", "Engrenagem Aceleradora de Diamante"),
    "item.nooktech.netherite_speed_gear": ("Netherite Speed Gear", "ネザライトの加速ギア", "下界合金加速齿轮", "獄髓加速齒輪",
                                           "네더라이트 가속 기어", "Engranaje acelerador de netherita", "Незеритовая ускоряющая шестерня",
                                           "Engrenagem Aceleradora de Netherita"),
    "item.nooktech.velarium_speed_gear": ("Velarium Speed Gear", "ヴェラリウムの加速ギア", "维拉里姆加速齿轮", "維拉里姆加速齒輪",
                                          "벨라리움 가속 기어", "Engranaje acelerador de velario", "Велариевая ускоряющая шестерня",
                                          "Engrenagem Aceleradora de Velário"),
    "pack.nooktech.speed_gear_names": (
        "Nook Technology: Speed Gear names",
        "Nook Technology：加速ギアの名前",
        "Nook Technology：加速齿轮名称",
        "Nook Technology：加速齒輪名稱",
        "Nook Technology: 가속 기어 이름",
        "Nook Technology: nombres de los engranajes aceleradores",
        "Nook Technology: названия ускоряющих шестерён",
        "Nook Technology: nomes das Engrenagens Aceleradoras",
    ),
    "pack.nooktech.speed_gear_names.description": (
        "Nookworks' texts call its Sorter Gears speed gears, as the add-on does",
        "Nookworks の文章でもソーターギアを加速ギアと呼びます",
        "Nookworks 的文字中也把分拣齿轮称为加速齿轮",
        "Nookworks 的文字中也把分類齒輪稱為加速齒輪",
        "Nookworks의 글에서도 분류기 기어를 가속 기어라고 부릅니다",
        "Los textos de Nookworks llaman engranajes aceleradores a sus engranajes de clasificador",
        "Тексты Nookworks называют его шестерни сортировщика ускоряющими шестернями",
        "Os textos de Nookworks chamam as engrenagens de classificador de engrenagens aceleradoras",
    ),
    # ---- tooltips
    "tooltip.nooktech.speed_gear.machine": ("In a machine: pace x%s, power x%s", "機械に入れると：速さ ×%s・電力 ×%s",
                                            "装入机器后：速度 ×%s，耗电 ×%s", "裝入機器後：速度 ×%s，耗電 ×%s", "기계에서: 속도 ×%s, 전력 ×%s",
                                            "En una máquina: ritmo x%s, energía x%s", "В машине: скорость ×%s, энергия ×%s",
                                            "Numa máquina: ritmo x%s, energia x%s"),
    # its pace there in Nookworks' own words for a sorter's (tooltip.nookworks.sorter_gear.*): the intake sends at a
    # sorter's pace, so the two lines read alike, one under the other
    "tooltip.nooktech.speed_gear.hopper": ("In a Long Hopper: %s", "ロングホッパーに入れると：%s", "装入长漏斗后：%s", "裝入長漏斗後：%s",
                                           "롱 호퍼에서: %s", "En una Tolva larga: %s", "В длинной воронке: %s", "Num Funil Longo: %s"),
    "tooltip.nooktech.speed_gear.chunk_loader": ("In a Chunk Loader: reaches %1$s × %1$s chunks", "チャンクローダーに入れると：%1$s×%1$sチャンクまで",
                                                 "装入区块加载器后：可达 %1$s×%1$s 区块", "裝入區塊載入器後：可達 %1$s×%1$s 區塊",
                                                 "청크 로더에서: %1$s×%1$s 청크까지", "En un Cargador de chunks: alcanza %1$s × %1$s chunks",
                                                 "В загрузчике чанков: достаёт до %1$s × %1$s чанков",
                                                 "Num Carregador de Chunks: alcança %1$s × %1$s chunks"),
    "tooltip.nooktech.electrode": ("In an Electrolytic Cell: pace x%s, power x%s", "電解槽に入れると：速さ ×%s・電力 ×%s",
                                   "装入电解槽后：速度 ×%s，耗电 ×%s", "裝入電解槽後：速度 ×%s，耗電 ×%s", "전해조에서: 속도 ×%s, 전력 ×%s",
                                   "En una Celda electrolítica: ritmo x%s, energía x%s", "В электролизёре: скорость ×%s, энергия ×%s",
                                   "Numa Célula Eletrolítica: ritmo x%s, energia x%s"),
    "tooltip.nooktech.electrode.life": (
        "Life: %s of %s uses left",
        "寿命：あと %s / %s 回",
        "寿命：剩余 %s / %s 次",
        "壽命：剩餘 %s / %s 次",
        "수명: %s / %s회 남음",
        "Vida: quedan %s de %s usos",
        "Ресурс: осталось %s из %s",
        "Vida: restam %s de %s usos",
    ),
    "tooltip.nooktech.electrode.lasting": ("Never wears out", "消耗しない", "永不损耗", "永不損耗", "닳지 않음", "No se gasta nunca",
                                           "Не изнашивается", "Nunca se desgasta"),
    "tooltip.nooktech.battery.charge": ("Charge: %s / %s FE", "充電量：%s / %s FE", "电量：%s / %s FE", "電量：%s / %s FE",
                                        "충전량: %s / %s FE", "Carga: %s / %s FE", "Заряд: %s / %s FE", "Carga: %s / %s FE"),
    # how to use the things whose use is not plain from their look (client/TecHintTooltips), as Nookworks' hints
    "tooltip.nooktech.hint.long_hopper": (
        "Set down as a pipe; Nookworks' Wrench makes it an intake, then an outlet, then a pipe again",
        "置くと管になり、レンチを使うたびに吸入口→排出口→管と切り替わります",
        "放下后是管道；用扳手依次切换为吸入口、排出口，再变回管道",
        "放下後是管道；用扳手依序切換為吸入口、排出口，再變回管道",
        "놓으면 관이 되고, 렌치를 쓸 때마다 흡입구→배출구→관으로 바뀝니다",
        "Se coloca como tubo; la Llave inglesa de Nookworks la convierte en toma, luego en salida y otra vez en tubo",
        "Ставится как труба; гаечный ключ Nookworks делает её приёмником, затем выходом и снова трубой",
        "É colocado como tubo; a Chave Inglesa do Nookworks o torna entrada, depois saída e de novo tubo",
    ),
    "message.nooktech.long_hopper.pipe": (
        "Now a pipe",
        "管にしました",
        "已改为管道",
        "已改為管道",
        "관으로 바꿨습니다",
        "Ahora es un tubo",
        "Теперь это труба",
        "Agora é um tubo",
    ),
    "message.nooktech.long_hopper.intake": (
        "Now an intake",
        "吸入口にしました",
        "已改为吸入口",
        "已改為吸入口",
        "흡입구로 바꿨습니다",
        "Ahora es una toma",
        "Теперь это приёмник",
        "Agora é uma entrada",
    ),
    "message.nooktech.long_hopper.outlet": (
        "Now an outlet, facing %s",
        "排出口にしました（%s向き）",
        "已改为排出口（朝%s）",
        "已改為排出口（朝%s）",
        "배출구로 바꿨습니다 (%s 방향)",
        "Ahora es una salida: %s",
        "Теперь это выход, направление: %s",
        "Agora é uma saída: %s",
    ),
    "message.nooktech.long_hopper.outlet_turned": (
        "Outlet facing %s",
        "排出口を%s向きにしました",
        "排出口朝向：%s",
        "排出口朝向：%s",
        "배출구 방향: %s",
        "Salida: %s",
        "Выход направлен: %s",
        "Saída: %s",
    ),
    "tooltip.nooktech.hint.fishing_machine": (
        "Set it at the water's edge, its back to the water, and put a fishing rod in it: it fishes in still water three by three behind it",
        "水を背にして水辺に置き、釣竿を入れると、後ろの3×3の静かな水で釣りをします",
        "背对水面放在水边并装上钓鱼竿，就会在后方3×3的静水钓鱼",
        "背對水面放在水邊並裝上釣竿，就會在後方3×3的靜水釣魚",
        "물을 등지게 물가에 두고 낚싯대를 넣으면 뒤쪽 3×3 고인 물에서 낚시합니다",
        "Ponla a la orilla, de espaldas al agua, con una caña de pescar dentro: pesca en el agua quieta de tres por tres que tiene detrás",
        "Поставьте у воды задней стороной к воде и вставьте удочку: она ловит в стоячей воде три на три позади себя",
        "Coloque-a na beira da água, de costas para ela, com uma vara de pesca: ela pesca na água parada três por três atrás dela",
    ),
    "tooltip.nooktech.hint.enchanter": (
        "Puts on an Enchanting Table's third choice at its top level",
        "最高レベルのエンチャントテーブルの3番目の選択肢を付けます",
        "附上附魔台最高等级的第三个选项",
        "附上附魔台最高等級的第三個選項",
        "최고 레벨 마법 부여대의 세 번째 선택지를 붙입니다",
        "Pone la tercera opción de una mesa de encantamientos en su nivel máximo",
        "Наносит третий вариант чародейского стола на высшем уровне",
        "Põe a terceira opção de uma mesa de encantamentos no nível máximo",
    ),
    "tooltip.nooktech.hint.feeder": (
        "Feeds the grown animals within four blocks so they breed; fill it with their food",
        "周囲4ブロックの大人の動物に餌をあげて繁殖させます。餌を入れて使います",
        "给周围4格内的成年动物喂食让它们繁殖；放入它们的食物",
        "給周圍4格內的成年動物餵食讓牠們繁殖；放入牠們的食物",
        "주변 4블록의 다 자란 동물에게 먹이를 주어 번식시킵니다. 먹이를 넣어 쓰세요",
        "Alimenta a los animales adultos a cuatro bloques para que críen; llénalo con su comida",
        "Кормит взрослых животных в четырёх блоках, чтобы они размножались; положите их корм",
        "Alimenta os animais adultos a até quatro blocos para procriarem; encha-o com a comida deles",
    ),
    "tooltip.nooktech.hint.conveyor_belt": (
        "Turned from its side by a Motor; set facing a step it slopes, and belts side by side turn as one",
        "横からモーターで回します。段差に向けて置くと坂、並べると一緒に回ります",
        "从侧面用电动机带动；朝台阶放置变成坡道，并排的会一起转动",
        "從側面用馬達帶動；朝台階放置變成坡道，並排的會一起轉動",
        "옆에서 모터로 돌립니다. 턱을 향해 놓으면 경사, 나란히 놓으면 함께 돕니다",
        "Un Motor la mueve por un lado; frente a un escalón sube, y las cintas lado a lado giran juntas",
        "Её вращает мотор сбоку; перед ступенькой поднимается, а ленты бок о бок вращаются вместе",
        "Um Motor a gira pelo lado; de frente para um degrau sobe, e esteiras lado a lado giram juntas",
    ),
    "tooltip.nooktech.hint.short_range_magnet_chest": (
        "Pulls in only what lies within a block of it",
        "まわり1ブロック以内に落ちている物だけを吸い込みます",
        "只吸取周围一格内掉落的东西",
        "只吸取周圍一格內掉落的東西",
        "주변 1블록 안에 떨어진 것만 빨아들입니다",
        "Solo atrae lo que hay a un bloque de él",
        "Притягивает только то, что лежит в пределах блока",
        "Só puxa o que está a até um bloco dele",
    ),
    "tooltip.nooktech.hint.loading_arm": (
        "Set on a machine on a belt, it feeds the machine from the belt before it",
        "ベルト上の機械に載せると、手前のベルトから機械へ入れます",
        "放在传送带上的机器顶上，从前一段传送带往机器里放",
        "放在輸送帶上的機器頂上，從前一段輸送帶往機器裡放",
        "벨트 위 기계에 올리면 앞쪽 벨트에서 기계로 넣습니다",
        "Sobre una máquina en una cinta, la carga desde la cinta anterior",
        "Поставленный на машину на ленте, подаёт в неё с ленты перед ней",
        "Sobre uma máquina numa esteira, a abastece pela esteira anterior",
    ),
    "tooltip.nooktech.hint.utility_pole": (
        "Poles wired together share power with the machines under and beside their feet",
        "電線でつないだ電柱どうしで、下と根元の横の機械に電力を配ります",
        "用电线连起的电线杆共享电力，送到杆下和杆脚旁边的机器",
        "用電線連起的電線桿共享電力，送到桿下和桿腳旁邊的機器",
        "전선으로 이은 전신주끼리 아래와 밑동 옆의 기계에 전력을 나눕니다",
        "Los postes unidos por cables reparten energía a las máquinas bajo y junto a su pie",
        "Опоры, соединённые проводами, раздают энергию машинам под ними и у основания",
        "Postes ligados por fios repartem energia às máquinas sob e junto ao pé deles",
    ),
    "tooltip.nooktech.hint.wire_coil": (
        "Use on a Utility Pole, then on another within 24 blocks",
        "電柱に使い、次に24ブロック以内の別の電柱に使います",
        "先对一根电线杆使用，再对24格内的另一根使用",
        "先對一根電線桿使用，再對24格內的另一根使用",
        "전신주에 사용한 뒤, 24블록 안의 다른 전신주에 사용합니다",
        "Úsalo en un Poste eléctrico y luego en otro a menos de 24 bloques",
        "Используйте на опоре ЛЭП, затем на другой в пределах 24 блоков",
        "Use-o num Poste Elétrico e depois em outro a até 24 blocos",
    ),
    "tooltip.nooktech.hint.zipline_anchor": (
        "Set two up to 64 blocks apart and pull a Wire Rope between them",
        "64ブロック以内に2本立て、ワイヤーロープを張ります",
        "在64格内立两根，在它们之间拉上钢丝绳",
        "在64格內立兩根，在它們之間拉上鋼索",
        "64블록 안에 두 개를 세우고 와이어 로프를 겁니다",
        "Pon dos a menos de 64 bloques y tiende un Cable de acero entre ellos",
        "Поставьте два не дальше 64 блоков и натяните между ними стальной трос",
        "Coloque duas a até 64 blocos e estique um Cabo de Aço entre elas",
    ),
    "tooltip.nooktech.hint.zipline_cable": (
        "Use on an anchor or station, then on the next anchor, tower or station within 64 blocks",
        "アンカーか駅に使い、次に64ブロック以内のアンカー・鉄塔・駅に使います",
        "先对锚柱或索道站使用，再对64格内的锚柱、塔架或索道站使用",
        "先對錨柱或索道站使用，再對64格內的錨柱、塔架或索道站使用",
        "앵커나 역에 사용한 뒤, 64블록 안의 다음 앵커·철탑·역에 사용합니다",
        "Úsalo en un anclaje o una estación y luego en el siguiente anclaje, torre o estación a menos de 64 bloques",
        "Используйте на анкере или станции, затем на следующем анкере, опоре или станции в пределах 64 блоков",
        "Use numa âncora ou estação e depois na próxima âncora, torre ou estação a até 64 blocos",
    ),
    "tooltip.nooktech.hint.zipline_handle": (
        "Use it standing under a Wire Rope to hook on and ride it down; sneak to let go",
        "ワイヤーロープの真下で使うと引っかけて滑り降ります。スニークで手を離します",
        "站在钢丝绳正下方使用即可挂上滑下；潜行即可松手",
        "站在鋼索正下方使用即可掛上滑下；潛行即可鬆手",
        "와이어 로프 바로 아래에서 사용하면 걸고 타고 내려갑니다. 웅크리면 손을 놓습니다",
        "Úsala debajo de un Cable de acero para engancharte y bajar; agáchate para soltarte",
        "Используйте под стальным тросом, чтобы зацепиться и скатиться; крадитесь, чтобы отпустить",
        "Use-a embaixo de um Cabo de Aço para se prender e descer; agache para soltar",
    ),
    "tooltip.nooktech.hint.battery": (
        "Sneak-use Nookworks' Wrench on a face to set it to in, out or off",
        "スニークしてレンチを面に使うと、入力・出力・オフを切り替えます",
        "潜行时用扳手对某一面使用，切换输入、输出或关闭",
        "潛行時用扳手對某一面使用，切換輸入、輸出或關閉",
        "웅크린 채 렌치를 면에 사용하면 입력·출력·끔을 바꿉니다",
        "Agachado, usa la Llave inglesa de Nookworks en una cara para ponerla en entrada, salida o nada",
        "ПКМ гаечным ключом Nookworks крадучись по стороне: вход, выход или выкл.",
        "Agachado, use a Chave Inglesa do Nookworks numa face para pô-la em entrada, saída ou nada",
    ),
    "tooltip.nooktech.started_at": (
        "Started at %s, %s, %s (sneak-use to let go)",
        "%s, %s, %s から張り始めています（スニークで使うと外します）",
        "已从 %s, %s, %s 开始（潜行使用可放下）",
        "已從 %s, %s, %s 開始（潛行使用可放下）",
        "%s, %s, %s에서 걸기 시작함 (웅크려 사용하면 놓습니다)",
        "Empezado en %s, %s, %s (agachado, úsalo para soltar)",
        "Начато в %s, %s, %s (крадучись — отпустить)",
        "Começado em %s, %s, %s (agachado, use para soltar)",
    ),
    # ---- the upgrades in Nookworks' screens
    "gui.nooktech.power": ("Power", "出力", "功率", "功率", "출력", "Potencia", "Мощность", "Potência"),
    "gui.nooktech.power.tooltip": ("Pace x%s, power x%s", "速さ ×%s・電力 ×%s", "速度 ×%s，耗电 ×%s", "速度 ×%s，耗電 ×%s",
                                   "속도 ×%s, 전력 ×%s", "Ritmo x%s, energía x%s", "Скорость ×%s, энергия ×%s", "Ritmo x%s, energia x%s"),
    "gui.nooktech.power.value": ("x%s", "×%s", "×%s", "×%s", "×%s", "x%s", "×%s", "x%s"),
    "gui.nooktech.slot.speed_gear": ("a speed gear", "加速ギア", "加速齿轮", "加速齒輪", "가속 기어", "un engranaje acelerador",
                                     "ускоряющая шестерня", "uma engrenagem aceleradora"),
    "gui.nooktech.slot.electrode": ("an electrode", "電極", "电极", "電極", "전극", "un electrodo", "электрод", "um eletrodo"),
    # Jade, under a machine's status: what it is fitted with, or its power setting above x1
    "gui.nooktech.jade.fitted": ("Fitted: %s", "装着：%s", "已装：%s", "已裝：%s", "장착: %s", "Montado: %s", "Установлено: %s", "Instalado: %s"),
    "gui.nooktech.jade.power": ("Power setting: x%s", "出力設定：×%s", "功率设定：×%s", "功率設定：×%s", "출력 설정: ×%s",
                                "Ajuste de potencia: x%s", "Мощность: ×%s", "Ajuste de potência: x%s"),
    # ---- the Long Hopper
    "gui.nooktech.long_hopper.status.running": ("Sending: %s outlets, %s on the way", "送り中：出口 %s か所・移動中 %s",
                                                "发送中：出口 %s 个，途中 %s", "傳送中：出口 %s 個，途中 %s", "보내는 중: 출구 %s곳, 이동 중 %s",
                                                "Enviando: %s salidas, %s en camino", "Отправка: выходов %s, в пути %s",
                                                "Enviando: %s saídas, %s a caminho"),
    "gui.nooktech.long_hopper.status.idle": ("Nothing to send (%s outlets)", "送る物なし（出口 %s か所）", "无物可送（出口 %s 个）",
                                             "無物可送（出口 %s 個）", "보낼 것 없음 (출구 %s곳)", "Nada que enviar (%s salidas)",
                                             "Нечего отправлять (выходов %s)", "Nada a enviar (%s saídas)"),
    "gui.nooktech.long_hopper.status.no_outlet": (
        "No outlet on its line",
        "排出口につながっていません",
        "管道上没有排出口",
        "管道上沒有排出口",
        "관 끝에 배출구가 없음",
        "No hay salida en su línea",
        "На линии нет выхода",
        "Nenhuma saída na linha",
    ),
    "gui.nooktech.long_hopper.status.no_outlet.detail": (
        "An outlet joins the line with its back against a pipe of it (or the intake), its nozzle toward what it fills; a pipe's end made an outlet with Nookworks' Wrench turns so by itself",
        "排出口は、背面を管（または吸入口）に付け、口を入れたい先に向けるとつながります。管の端をレンチで排出口にすれば自動でその向きになります",
        "排出口的背面贴着管道（或吸入口）、出口朝向要装入的方块时，就会连上线路；用扳手把管道末端改为排出口时会自动朝向这边",
        "排出口的背面貼著管道（或吸入口）、出口朝向要裝入的方塊時，就會連上線路；用扳手把管道末端改為排出口時會自動朝向這邊",
        "배출구는 뒷면을 관(또는 흡입구)에 붙이고 주둥이를 채울 곳으로 향하면 연결됩니다. 관 끝을 렌치로 배출구로 바꾸면 저절로 그렇게 놓입니다",
        "Una salida se une a la línea con su parte trasera contra un tubo (o la toma) y la boquilla hacia lo que llena; el extremo de un tubo convertido en salida con la Llave inglesa se orienta así solo",
        "Выход подключается к линии, когда его тыльная сторона касается трубы (или приёмника), а сопло смотрит туда, что он наполняет; конец трубы, превращённый гаечным ключом в выход, сам так разворачивается",
        "Uma saída se liga à linha com a parte de trás contra um tubo (ou a entrada) e o bico virado para o que ela enche; a ponta de um tubo tornada saída com a Chave Inglesa se vira assim sozinha",
    ),
    "gui.nooktech.long_hopper.status.outlet_faces_back": (
        "An outlet faces back into its line",
        "排出口の向きが逆です",
        "排出口方向反了",
        "排出口方向反了",
        "배출구가 거꾸로 놓였습니다",
        "Una salida mira hacia su línea",
        "Выход повёрнут к линии",
        "Uma saída está virada para a linha",
    ),
    "gui.nooktech.long_hopper.status.outlet_faces_back.detail": (
        "Its nozzle points into a pipe: sneak-use Nookworks' Wrench on it to turn it, its back on the pipe and its nozzle toward what it fills",
        "口が管の方を向いています。スニークしてレンチを使うと回せます。背面を管に付け、口を入れたい先に向けてください",
        "它的出口朝着管道：潜行时用扳手转动它，让背面贴着管道、出口朝向要装入的方块",
        "它的出口朝著管道：潛行時用扳手轉動它，讓背面貼著管道、出口朝向要裝入的方塊",
        "주둥이가 관을 향하고 있습니다. 웅크려 렌치를 쓰면 돌릴 수 있으니, 뒷면을 관에 붙이고 주둥이를 채울 곳으로 향하세요",
        "Su boquilla apunta a un tubo: gírala con la Llave inglesa, agachado, con la parte trasera contra el tubo y la boquilla hacia lo que llena",
        "Его сопло смотрит в трубу: поверните его гаечным ключом (крадучись) тыльной стороной к трубе, соплом к тому, что он наполняет",
        "O bico aponta para um tubo: gire-a com a Chave Inglesa, agachado, com a parte de trás contra o tubo e o bico para o que ela enche",
    ),
    "gui.nooktech.long_hopper.status.full": (
        "Every outlet full or stopped",
        "出口がすべて満杯か停止中です",
        "所有出口已满或停止",
        "所有出口已滿或停止",
        "모든 출구가 가득 차거나 정지됨",
        "Todas las salidas llenas o paradas",
        "Все выходы заполнены или остановлены",
        "Todas as saídas cheias ou paradas",
    ),
    "gui.nooktech.long_hopper.status.full.detail": (
        "Each outlet's screen, or Jade, says what keeps items from it",
        "入らない理由は、それぞれの排出口の画面かJadeに出ます",
        "每个排出口的界面或 Jade 会显示它为何收不了物品",
        "每個排出口的介面或 Jade 會顯示它為何收不了物品",
        "각 배출구의 화면이나 Jade에서 왜 받지 못하는지 알 수 있습니다",
        "La pantalla de cada salida, o Jade, dice qué le impide recibir objetos",
        "Экран каждого выхода или Jade покажет, что мешает ему принимать предметы",
        "A tela de cada saída, ou o Jade, diz o que a impede de receber itens",
    ),
    "gui.nooktech.long_hopper.status.redstone": ("Stopped by redstone", "レッドストーンで停止中", "被红石停止", "被紅石停止",
                                                 "레드스톤으로 정지", "Detenida por redstone", "Остановлено редстоуном", "Parado por redstone"),
    "gui.nooktech.long_hopper.status.jammed": ("Line full: %2$s on the way", "管がいっぱい：移動中 %2$s", "管道已满：途中 %2$s",
                                               "管道已滿：途中 %2$s", "관이 가득 참: 이동 중 %2$s", "Línea llena: %2$s en camino",
                                               "Линия заполнена: в пути %2$s", "Linha cheia: %2$s a caminho"),
    "gui.nooktech.long_hopper.gear": ("Fit a speed gear to send faster", "加速ギアを入れると速く送ります", "装入加速齿轮可加快发送",
                                      "裝入加速齒輪可加快傳送", "가속 기어를 넣으면 빨리 보냅니다", "Pon un engranaje acelerador para enviar más rápido",
                                      "Вставьте ускоряющую шестерню для ускорения", "Coloque uma engrenagem aceleradora para enviar mais rápido"),
    "gui.nooktech.long_hopper.pace": ("Without one: %s", "ギアなし：%s", "无齿轮：%s", "無齒輪：%s", "기어 없이: %s", "Sin él: %s",
                                      "Без неё: %s", "Sem ela: %s"),
    "gui.nooktech.outlet.priority": ("Priority", "優先度", "优先级", "優先級", "우선순위", "Prioridad", "Приоритет", "Prioridade"),
    "gui.nooktech.outlet.priority.tooltip": (
        "Outlets of higher priority are filled first; a full one is passed over, and those of one priority take turns (-%1$s to +%1$s)",
        "数字の大きい出口から先に入れます。満杯の出口は飛ばし、同じ優先度どうしは順番に配ります（-%1$s〜+%1$s）",
        "优先级高的出口先装入；已满的跳过，同优先级轮流分配（-%1$s 至 +%1$s）",
        "優先級高的出口先裝入；已滿的跳過，同優先級輪流分配（-%1$s 至 +%1$s）",
        "우선순위가 높은 출구부터 넣습니다. 가득 찬 출구는 건너뛰고, 같은 우선순위는 차례로 나눕니다 (-%1$s~+%1$s)",
        "Las salidas de mayor prioridad se llenan antes; una llena se salta, y las de igual prioridad se turnan (-%1$s a +%1$s)",
        "Сначала заполняются выходы с большим приоритетом; полные пропускаются, равные чередуются (от -%1$s до +%1$s)",
        "Saídas de maior prioridade são enchidas primeiro; uma cheia é pulada, e as de mesma prioridade se revezam (-%1$s a +%1$s)"),
    # an outlet's status line (OutletStatus), on its screen and in Jade, and what to do about it on hover; a stopped
    # one says Nookworks' own "Stopped by redstone"
    "gui.nooktech.outlet.status.fills": (
        "Fills: %s",
        "入れ先：%s",
        "装入：%s",
        "裝入：%s",
        "넣는 곳: %s",
        "Llena: %s",
        "Наполняет: %s",
        "Enche: %s",
    ),
    "gui.nooktech.outlet.status.sets_down": (
        "Sets items down before it",
        "前にアイテムを置きます",
        "把物品放在前方",
        "把物品放在前方",
        "앞에 아이템을 내려놓습니다",
        "Deja los objetos delante",
        "Выкладывает предметы перед собой",
        "Deixa os itens à frente",
    ),
    "gui.nooktech.outlet.status.full": (
        "What it fills is full",
        "入れ先がいっぱいです",
        "装入的方块已满",
        "裝入的方塊已滿",
        "넣는 곳이 가득 찼습니다",
        "Lo que llena está lleno",
        "То, что он наполняет, заполнено",
        "O que ela enche está cheio",
    ),
    "gui.nooktech.outlet.status.full.detail": (
        "Meanwhile the intake sends to its line's other outlets, or waits",
        "その間、吸入口は同じ管のほかの排出口へ送るか、空くまで待ちます",
        "在此期间，吸入口会送往线路上的其他排出口，或者等待",
        "在此期間，吸入口會送往線路上的其他排出口，或者等待",
        "그동안 흡입구는 같은 관의 다른 배출구로 보내거나 기다립니다",
        "Mientras tanto, la toma envía a las demás salidas de su línea, o espera",
        "Тем временем приёмник отправляет к другим выходам линии или ждёт",
        "Enquanto isso, a entrada envia às outras saídas da linha, ou espera",
    ),
    "gui.nooktech.outlet.status.crowded": (
        "Items lie piled before it",
        "前にアイテムがたまっています",
        "前方堆满了物品",
        "前方堆滿了物品",
        "앞에 아이템이 쌓여 있습니다",
        "Hay objetos amontonados delante",
        "Перед ним скопились предметы",
        "Há itens amontoados à frente",
    ),
    "gui.nooktech.outlet.status.crowded.detail": (
        "It sets no more down until what lies there is taken away; a running Conveyor Belt carries it off",
        "置いたアイテムが片付くまで、それ以上は置きません。動いているベルトコンベアなら運び去ります",
        "在前方的物品被拿走之前不再放置；运转中的传送带会把它们运走",
        "在前方的物品被拿走之前不再放置；運轉中的輸送帶會把它們運走",
        "놓인 아이템이 치워질 때까지 더 놓지 않습니다. 움직이는 컨베이어 벨트라면 실어 갑니다",
        "No deja más hasta que se retire lo que hay; una Cinta transportadora en marcha se lo lleva",
        "Больше не выкладывает, пока лежащее не уберут; работающая конвейерная лента уносит его",
        "Não deixa mais até que o que está ali seja retirado; uma Esteira Transportadora em funcionamento o leva",
    ),
    # set down onto a belt: what it set down waits at the end of the belt's run (its own line says "backed up" there)
    "gui.nooktech.outlet.status.belt_backed_up": (
        "The belt before it is backed up",
        "ベルトコンベアが詰まっています",
        "前方的传送带堵塞了",
        "前方的輸送帶堵塞了",
        "컨베이어 벨트가 막혔습니다",
        "La Cinta transportadora de delante está atascada",
        "Конвейерная лента впереди забита",
        "A Esteira Transportadora à frente está travada",
    ),
    "gui.nooktech.outlet.status.belt_backed_up.detail": (
        "It sets no more down until what waits at the end of the belt's run goes in or is taken away",
        "ベルトの終点で待っているアイテムが受け取られるか片付くまで、それ以上は置きません",
        "在传送带尽头等待的物品被送入或拿走之前不再放置",
        "在輸送帶盡頭等待的物品被送入或拿走之前不再放置",
        "벨트 끝에서 기다리는 아이템이 들어가거나 치워질 때까지 더 놓지 않습니다",
        "No deja más hasta que lo que espera al final de la cinta entre o se retire",
        "Больше не выкладывает, пока ждущее в конце ленты не примут или не уберут",
        "Não deixa mais até que o que espera no fim da esteira seja aceito ou retirado",
    ),
    # a rail before it, no cart to fill: what reaches it waits in its line (nothing is let onto a rail)
    "gui.nooktech.outlet.status.waits_for_cart": (
        "Waits for a cart on the rail",
        "トロッコを待っています",
        "正在等待矿车",
        "正在等待礦車",
        "광산 수레를 기다립니다",
        "Espera una vagoneta",
        "Ждёт вагонетку",
        "Espera um carrinho",
    ),
    "gui.nooktech.outlet.status.waits_for_cart.detail": (
        "It lets nothing onto the rail: what reaches it waits in its line, and the next cart there is filled",
        "レールにはアイテムを出さず、管の中で待たせます。トロッコが来たら、それに入れます",
        "不会把物品放到铁轨上，而是留在管道中等待；矿车一到就装入其中",
        "不會把物品放到鐵軌上，而是留在管道中等待；礦車一到就裝入其中",
        "레일 위에는 아이템을 내려놓지 않고 관 안에서 기다리게 합니다. 광산 수레가 오면 거기에 넣습니다",
        "No deja nada sobre los raíles: lo que llega espera en su línea, y llena la próxima vagoneta",
        "На рельсы ничего не выкладывает: предметы ждут в линии, а следующая вагонетка наполняется",
        "Não deixa nada nos trilhos: o que chega espera na linha, e ela enche o próximo carrinho",
    ),
    "gui.nooktech.outlet.status.no_target": (
        "Nothing before it takes items",
        "前に受け取るものがありません",
        "前方没有接收物品的方块",
        "前方沒有接收物品的方塊",
        "앞에 아이템을 받는 것이 없습니다",
        "Nada delante recibe objetos",
        "Спереди ничто не принимает предметы",
        "Nada à frente recebe itens",
    ),
    "gui.nooktech.outlet.status.no_target.detail": (
        "Set a chest, a machine or a hopper before its nozzle; on open floor or a Conveyor Belt there, it sets the items down",
        "口の前にチェストや機械、ホッパーを置いてください。空いた床やベルトコンベアがあれば、そこにアイテムを置きます",
        "在出口前放置箱子、机器或漏斗；前方是空地面或传送带时，会把物品放在那里",
        "在出口前放置儲物箱、機器或漏斗；前方是空地面或輸送帶時，會把物品放在那裡",
        "주둥이 앞에 상자, 기계, 호퍼를 두세요. 빈 바닥이나 컨베이어 벨트가 있으면 그곳에 아이템을 내려놓습니다",
        "Pon un cofre, una máquina o una tolva ante su boquilla; si hay suelo libre o una Cinta transportadora, deja ahí los objetos",
        "Поставьте перед соплом сундук, машину или воронку; на свободный пол или конвейерную ленту он выкладывает предметы",
        "Coloque um baú, uma máquina ou um funil diante do bico; em chão livre ou numa Esteira Transportadora, ela deixa os itens ali",
    ),
    "gui.nooktech.outlet.status.not_joined": (
        "Not on a line",
        "管につながっていません",
        "未连接到管道",
        "未連接到管道",
        "관에 연결되지 않았습니다",
        "Sin conectar a una línea",
        "Не подключён к линии",
        "Desconectada da linha",
    ),
    "gui.nooktech.outlet.status.not_joined.detail": (
        "Its back must touch a Long Hopper pipe (on an open side) or an intake's side; sneak-use Nookworks' Wrench to turn it",
        "背面をロングホッパーの管（閉じていない面）か吸入口の横に付けてください。スニークしてレンチを使うと向きを変えられます",
        "背面要贴着长漏斗的管道（未关闭的一侧）或吸入口的侧面；潜行时用扳手可转向",
        "背面要貼著長漏斗的管道（未關閉的一側）或吸入口的側面；潛行時用扳手可轉向",
        "뒷면이 롱 호퍼 관(닫히지 않은 면)이나 흡입구 옆면에 닿아야 합니다. 웅크려 렌치를 쓰면 돌릴 수 있습니다",
        "Su parte trasera debe tocar un Tubo de la tolva larga (por un lado abierto) o el costado de una toma; la Llave inglesa, agachado, la gira",
        "Тыльной стороной он должен касаться трубы длинной воронки (открытой стороной) или бока приёмника; гаечный ключ (крадучись) его поворачивает",
        "A parte de trás deve tocar um tubo do Funil Longo (num lado aberto) ou o lado de uma entrada; a Chave Inglesa, agachado, a gira",
    ),
    "gui.nooktech.outlet.status.faces_back": (
        "Faces back into its line",
        "向きが逆です",
        "方向反了",
        "方向反了",
        "방향이 거꾸로입니다",
        "Mira hacia su línea",
        "Повёрнут к линии",
        "Virada para a linha",
    ),
    "gui.nooktech.outlet.status.faces_back.detail": (
        "Its nozzle points into a pipe or an intake: sneak-use Nookworks' Wrench to turn it, its back on the pipe",
        "口が管か吸入口の方を向いています。スニークしてレンチを使い、背面を管に付けてください",
        "出口朝着管道或吸入口：潜行时用扳手转动它，让背面贴着管道",
        "出口朝著管道或吸入口：潛行時用扳手轉動它，讓背面貼著管道",
        "주둥이가 관이나 흡입구를 향하고 있습니다. 웅크려 렌치를 써서 뒷면을 관에 붙이세요",
        "Su boquilla apunta a un tubo o a una toma: gírala con la Llave inglesa, agachado, con la parte trasera contra el tubo",
        "Его сопло смотрит в трубу или приёмник: поверните его гаечным ключом (крадучись) тыльной стороной к трубе",
        "O bico aponta para um tubo ou uma entrada: gire-a com a Chave Inglesa, agachado, com a parte de trás contra o tubo",
    ),
    # what Jade shows of the blocks without a screen (their Readout), and the add-on's Jade plugin's switches
    "gui.nooktech.outlet.priority_line": (
        "Priority %s",
        "優先度 %s",
        "优先级 %s",
        "優先級 %s",
        "우선순위 %s",
        "Prioridad %s",
        "Приоритет %s",
        "Prioridade %s",
    ),
    "gui.nooktech.utility_pole.wires": (
        "Wires: %s / %s",
        "電線 %s / %s 本",
        "电线：%s / %s 根",
        "電線：%s / %s 根",
        "전선: %s / %s개",
        "Cables: %s / %s",
        "Провода: %s / %s",
        "Fios: %s / %s",
    ),
    "gui.nooktech.utility_pole.line": (
        "On a line of %s poles",
        "電柱%s本の送電線",
        "所在线路共 %s 根电线杆",
        "所在線路共 %s 根電線桿",
        "전신주 %s개가 이어진 선로",
        "En una línea de %s postes",
        "В линии опор: %s",
        "Numa linha de %s postes",
    ),
    "gui.nooktech.utility_pole.taking": (
        "Taking in %s FE/t",
        "%s FE/t 受電中",
        "接收 %s FE/t",
        "接收 %s FE/t",
        "%s FE/t 수전 중",
        "Recibe %s FE/t",
        "Принимает %s FE/t",
        "Recebe %s FE/t",
    ),
    "gui.nooktech.utility_pole.giving": (
        "Giving out %s FE/t",
        "%s FE/t 送電中",
        "输出 %s FE/t",
        "輸出 %s FE/t",
        "%s FE/t 송전 중",
        "Entrega %s FE/t",
        "Отдаёт %s FE/t",
        "Entrega %s FE/t",
    ),
    "gui.nooktech.zipline_anchor.cables": (
        "Wire ropes: %s / %s",
        "ワイヤーロープ %s / %s 本",
        "钢丝绳：%s / %s 根",
        "鋼索：%s / %s 根",
        "와이어 로프: %s / %s개",
        "Cables: %s / %s",
        "Тросы: %s / %s",
        "Cabos: %s / %s",
    ),
    "gui.nooktech.conveyor_belt.jammed": (
        "Still: its Motors are set against each other",
        "停止中：モーター同士が競合",
        "静止：电动机之间互相顶住",
        "靜止：馬達之間互相頂住",
        "정지: 모터끼리 충돌",
        "Parada: sus Motores se enfrentan",
        "Стоит: её моторы мешают друг другу",
        "Parada: os Motores travam um ao outro",
    ),
    "gui.nooktech.conveyor_belt.too_long": (
        "Still: a run is at most %s belts",
        "停止中：ひと続きは最大%s個",
        "静止：一条最多 %s 格",
        "靜止：一條最多 %s 格",
        "정지: 한 줄은 최대 %s개",
        "Parada: una línea tiene como mucho %s cintas",
        "Стоит: в линии не больше %s лент",
        "Parada: uma linha tem no máximo %s esteiras",
    ),
    "gui.nooktech.conveyor_belt.speed": (
        "%s blocks a second, the way it was laid",
        "毎秒%sブロック・置いた向き",
        "每秒 %s 格・按放置方向",
        "每秒 %s 格・按放置方向",
        "초당 %s블록 · 놓은 방향",
        "%s bloques por segundo, en el sentido en que se colocó",
        "Скорость: %s бл./с, как её поставили",
        "%s blocos por segundo, no sentido em que foi colocada",
    ),
    "gui.nooktech.conveyor_belt.speed_back": (
        "%s blocks a second, back against the way it was laid",
        "毎秒%sブロック・置いた向きと逆",
        "每秒 %s 格・与放置方向相反",
        "每秒 %s 格・與放置方向相反",
        "초당 %s블록 · 놓은 방향의 반대",
        "%s bloques por segundo, al revés de como se colocó",
        "Скорость: %s бл./с, обратно тому, как её поставили",
        "%s blocos por segundo, ao contrário de como foi colocada",
    ),
    "gui.nooktech.conveyor_belt.still": (
        "Still: nothing turns it",
        "停止中：回すものがありません",
        "静止：没有东西带动它",
        "靜止：沒有東西帶動它",
        "정지: 돌리는 것이 없습니다",
        "Parada: nada la mueve",
        "Стоит: её ничто не вращает",
        "Parada: nada a gira",
    ),
    # a belt a Motor waits on while it stands: nothing on its run; what reached its end not taken; loaded, the Motor not
    # turning it (the Motor's own line says why)
    "gui.nooktech.conveyor_belt.idle": (
        "Idle - nothing on it",
        "待機中（何も載っていません）",
        "待机——上面没有东西",
        "待機——上面沒有東西",
        "대기 중 - 위에 아무것도 없음",
        "Inactiva: no lleva nada",
        "Простой: на ней ничего нет",
        "Ociosa: nada sobre ela",
    ),
    "gui.nooktech.conveyor_belt.blocked": (
        "Backed up - what reaches its end is not taken",
        "詰まっています（先で受け取られません）",
        "堵塞——尽头的东西送不进去",
        "堵塞——盡頭的東西送不進去",
        "막힘 - 끝에 닿은 것을 받아 주지 않음",
        "Atascada: lo que llega al final no entra",
        "Затор: в конце ленты ничего не принимают",
        "Travada: o que chega ao fim não é aceito",
    ),
    "gui.nooktech.conveyor_belt.waiting": (
        "Waiting for its Motor to turn it",
        "モーターが回すのを待っています",
        "等待电动机带动",
        "等待馬達帶動",
        "모터가 돌려 주기를 기다리는 중",
        "Esperando a que su Motor la mueva",
        "Ждёт, пока её повернёт мотор",
        "Esperando o Motor girá-la",
    ),
    "gui.nooktech.loading_arm.working": ("Loading", "投入中", "装料中", "裝料中", "투입 중", "Cargando", "Загружает", "Carregando"),
    "gui.nooktech.loading_arm.waiting": ("Waiting for something the machine takes", "機械が受け取れる物を待っています", "等待机器能接收的东西",
                                         "等待機器能接收的東西", "기계가 받을 수 있는 것을 기다리는 중", "Esperando algo que la máquina acepte",
                                         "Ждёт то, что примет машина", "Esperando algo que a máquina aceite"),
    "gui.nooktech.loading_arm.no_power": ("The machine under it has too little power", "下の機械の電力が足りません", "下方机器电力不足",
                                          "下方機器電力不足", "아래 기계의 전력이 부족합니다", "La máquina de abajo tiene poca energía",
                                          "Машине под ней не хватает энергии", "A máquina abaixo tem pouca energia"),
    "gui.nooktech.loading_arm.full": ("The machine is full", "機械がいっぱいです", "机器已满", "機器已滿", "기계가 가득 찼습니다", "La máquina está llena",
                                      "Машина заполнена", "A máquina está cheia"),
    "gui.nooktech.loading_arm.no_machine": ("Set it on a machine standing on a Conveyor Belt", "ベルトコンベアの上の機械に載せてください",
                                            "请放在传送带上的机器顶上", "請放在輸送帶上的機器頂上", "컨베이어 벨트 위의 기계에 올려 주세요",
                                            "Colócalo sobre una máquina en una Cinta transportadora", "Поставьте на машину на конвейерной ленте",
                                            "Coloque-o sobre uma máquina numa esteira"),
    "gui.nooktech.loading_arm.no_belt": (
        "No belt carrying into the machine",
        "機械へ流れるベルトがありません",
        "没有朝机器运送的传送带",
        "沒有朝機器運送的輸送帶",
        "기계로 나르는 벨트가 없습니다",
        "No hay una cinta que lleve a la máquina",
        "Нет ленты, везущей к машине",
        "Não há uma esteira levando à máquina",
    ),
    "config.jade.plugin_nooktech.battery_face": (
        "Battery face",
        "蓄電池の面",
        "蓄电池的面",
        "蓄電池的面",
        "축전지의 면",
        "Cara de Batería",
        "Сторона аккумулятора",
        "Face da bateria",
    ),
    # ---- machine screens
    "gui.nooktech.status.no_water": (
        "No water to fish in",
        "釣りができる水がありません",
        "没有可以钓鱼的水",
        "沒有可以釣魚的水",
        "낚시할 물 없음",
        "No hay agua donde pescar",
        "Нет воды для рыбалки",
        "Sem água para pescar",
    ),
    "gui.nooktech.status.not_formed": (
        "Structure incomplete",
        "構造が未完成です",
        "结构不完整",
        "結構不完整",
        "구조가 미완성",
        "Estructura incompleta",
        "Конструкция не достроена",
        "Estrutura incompleta",
    ),
    "gui.nooktech.status.full": (
        "Full: nothing takes from it",
        "満充電（使われていません）",
        "已满：无人取用",
        "已滿：無人取用",
        "가득 참: 쓰이지 않음",
        "Lleno: nada lo consume",
        "Заполнено: никто не забирает",
        "Cheio: nada o consome",
    ),
    "gui.nooktech.status.charging": ("Charging: +%s FE/t", "充電中：+%s FE/t", "充电中：+%s FE/t", "充電中：+%s FE/t", "충전 중: +%s FE/t",
                                     "Cargando: +%s FE/t", "Зарядка: +%s FE/t", "Carregando: +%s FE/t"),
    "gui.nooktech.status.discharging": ("Discharging: -%s FE/t", "放電中：-%s FE/t", "放电中：-%s FE/t", "放電中：-%s FE/t",
                                        "방전 중: -%s FE/t", "Descargando: -%s FE/t", "Разрядка: -%s FE/t", "Descarregando: -%s FE/t"),
    "gui.nooktech.status.passing": ("Passing power through", "電力を中継中", "正在转送电力", "正在轉送電力", "전력 중계 중",
                                    "Pasando la energía", "Передаёт энергию дальше", "Repassando energia"),
    "gui.nooktech.status.holding": ("Holding its charge", "充電を保持中", "保持电量", "保持電量", "충전 유지 중", "Conservando la carga",
                                    "Хранит заряд", "Mantendo a carga"),
    # the add-on's own statuses: what is missing, worded and toned as Nookworks' (the shared ones are Nookworks' own keys)
    "gui.nooktech.status.empty": (
        "Empty",
        "空です",
        "电量为空",
        "電量為空",
        "비어 있음",
        "Vacía",
        "Пуст",
        "Vazia",
    ),
    "gui.nooktech.status.empty.detail": (
        "Power comes in at its faces set to take it in; sneak-use Nookworks' Wrench on a face to set it",
        "入力に設定した面から電力が入ります。面はNookworksのレンチでスニーク右クリックして切り替えます",
        "电力从设为输入的面进入；潜行时用 Nookworks 的扳手右键点击某一面即可切换",
        "電力從設為輸入的面進入；潛行時用 Nookworks 的扳手對某一面按右鍵即可切換",
        "입력으로 설정한 면으로 전력이 들어옵니다. 웅크린 채 Nookworks의 렌치로 면을 우클릭해 바꿉니다",
        "La energía entra por las caras puestas para recibirla; agáchate y usa la Llave inglesa de Nookworks en una cara para cambiarla",
        "Энергия входит через стороны, настроенные на вход; сторону переключает ПКМ крадучись гаечным ключом Nookworks",
        "A energia entra pelas faces ajustadas para recebê-la; agachado, use a Chave Inglesa de Nookworks numa face para mudá-la",
    ),
    "gui.nooktech.status.no_water.detail": (
        "It needs still water three by three right behind it - from the block at its back, three out - at its level or one below, with air over the middle",
        "背面のすぐ後ろから3×3の静かな水（同じ高さか1つ下）と、真ん中の水面の上の空間が必要です",
        "背面紧后方需要 3×3 的静水（从背后第一格起向外三格，同一高度或低一格），中间的水面上方要是空气",
        "背面緊後方需要 3×3 的靜水（從背後第一格起向外三格，同一高度或低一格），中間的水面上方要是空氣",
        "뒷면 바로 뒤부터 3×3의 고인 물(같은 높이나 한 칸 아래)과, 가운데 수면 위의 빈 공간이 필요합니다",
        "Necesita agua quieta de tres por tres justo detrás - desde el bloque a su espalda, tres hacia fuera -, a su altura o una más abajo, con aire sobre el centro",
        "Нужна стоячая вода три на три прямо позади — от блока у её задней стороны на три вглубь — на её уровне или на один ниже, с воздухом над серединой",
        "Precisa de água parada três por três logo atrás dela - do bloco às suas costas, três para fora -, na mesma altura ou um abaixo, com ar sobre o meio",
    ),
    "gui.nooktech.status.no_experience.detail": (
        "This job takes %s mB of liquid experience: by Experience Pipe, or pour in a bucket or bottle of it",
        "今回の作業には液体経験値が%s mB必要です。経験値パイプで送るか、バケツや瓶で注いでください",
        "这次需要%s mB液态经验：用经验管道送入，或用桶、瓶倒入",
        "這次需要%s mB液態經驗：用經驗管道送入，或用桶、瓶倒入",
        "이번 작업에는 액체 경험치 %s mB가 필요합니다. 경험치 파이프로 넣거나 양동이나 병으로 부으세요",
        "Este trabajo necesita %s mB de experiencia líquida: llévala con Tubería de experiencia o viértela con un cubo o un frasco",
        "Этой работе нужно %s mB жидкого опыта: подайте его трубой опыта или влейте из ведра или бутылочки",
        "Este trabalho precisa de %s mB de Experiência Líquida: leve-a com Cano de Experiência ou despeje-a com um balde ou frasco",
    ),
    "gui.nooktech.status.no_animals.detail": (
        "It feeds grown animals within %s blocks of it that can breed, two of a kind at a time",
        "周囲%sブロック以内の、繁殖できる大人の動物に、同じ種類を2匹ずつ餌をあげます",
        "它给周围%s格内可以繁殖的成年动物喂食，每次喂同种的两只",
        "它給周圍%s格內可以繁殖的成年動物餵食，每次餵同種的兩隻",
        "주변 %s블록 안의 번식할 수 있는 다 자란 동물에게 같은 종류를 두 마리씩 먹이를 줍니다",
        "Alimenta a los animales adultos a %s bloques que pueden criar, de dos en dos de cada especie",
        "Кормит взрослых животных в пределах %s блоков, готовых к размножению, по паре каждого вида",
        "Alimenta os animais adultos a até %s blocos que podem procriar, em pares de cada espécie",
    ),
    "gui.nooktech.status.no_rod": (
        "No fishing rod",
        "釣竿がありません",
        "没有钓鱼竿",
        "沒有釣竿",
        "낚싯대 없음",
        "Sin caña de pescar",
        "Нет удочки",
        "Sem vara de pesca",
    ),
    "gui.nooktech.status.no_rod.detail": (
        "Put a fishing rod in its rod slot; it wears a point a catch, as in a player's hand",
        "竿のスロットに釣竿を入れてください。手で釣るときと同じく、1回釣るごとに1消耗します",
        "请在鱼竿槽放入钓鱼竿；它和玩家手持时一样，每钓一次损耗 1 点",
        "請在釣竿槽放入釣竿；它和玩家手持時一樣，每釣一次損耗 1 點",
        "낚싯대 칸에 낚싯대를 넣으세요. 손으로 낚을 때처럼 한 번 낚을 때마다 1 닳습니다",
        "Mete una caña de pescar en su casilla de caña; se gasta un punto por captura, como en la mano de un jugador",
        "Вставьте удочку в её ячейку; она изнашивается на единицу за улов, как в руке игрока",
        "Ponha uma vara de pesca no espaço da vara; ela se desgasta um ponto por captura, como na mão de um jogador",
    ),
    "gui.nooktech.status.water_protected": (
        "Not allowed to fish here: the water is protected",
        "保護された水域では釣れません",
        "此处为受保护的水域，无法钓鱼",
        "此處為受保護的水域，無法釣魚",
        "보호된 물이라 낚시할 수 없음",
        "No se permite pescar aquí: el agua está protegida",
        "Здесь нельзя рыбачить: вода защищена",
        "Proibido pescar aqui: a água é protegida",
    ),
    "gui.nooktech.status.water_protected.detail": (
        "The water its line goes into is on land whoever set it down may not change: a claim (or spawn protection) keeps it",
        "糸を垂らす水面が、置いた人の手を加えられない土地（保護された土地やスポーン保護）にあります",
        "鱼线落入的水面位于放置者无权改动的土地上：受领地保护（或出生点保护）",
        "釣線落入的水面位於放置者無權改動的土地上：受領地保護（或出生點保護）",
        "낚싯줄이 들어가는 물이 놓은 사람이 손댈 수 없는 땅에 있습니다. 영역 보호(또는 스폰 보호)에 막혀 있습니다",
        "El agua donde cae su sedal está en un terreno que quien la colocó no puede cambiar: una protección (o la del punto de aparición) lo impide",
        "Вода, куда уходит леска, на земле, которую поставивший её не может менять: она защищена приватом (или защитой спавна)",
        "A água onde a linha cai está num terreno que quem a colocou não pode mudar: uma proteção (ou a do ponto de surgimento) impede",
    ),
    "gui.nooktech.status.animals_protected": (
        "Not allowed to feed these animals: they are protected",
        "保護中の動物には餌をやれません",
        "这些动物受保护，无法喂食",
        "這些動物受保護，無法餵食",
        "보호된 동물이라 먹일 수 없음",
        "No se permite alimentar a estos animales: están protegidos",
        "Нельзя кормить этих животных: они защищены",
        "Proibido alimentar estes animais: estão protegidos",
    ),
    "gui.nooktech.status.animals_protected.detail": (
        "The animals round it are in a claim that keeps them from whoever set it down, as from that player's own hand",
        "周りの動物は、置いた人が手で触れられない保護された土地にいます",
        "周围的动物位于放置者无权接触的领地内，就像不能亲手喂它们一样",
        "周圍的動物位於放置者無權接觸的領地內，就像不能親手餵牠們一樣",
        "주변 동물이 놓은 사람이 손댈 수 없는 보호 영역 안에 있습니다",
        "Los animales de alrededor están en una zona protegida donde quien lo colocó no puede tocarlos, ni con su propia mano",
        "Животные вокруг находятся в привате, где поставивший её не может их трогать, как и своей рукой",
        "Os animais ao redor estão numa área protegida onde quem o colocou não pode tocá-los, nem com a própria mão",
    ),
    "gui.nooktech.status.no_enchantment": (
        "No enchantment for it at this level",
        "付くエンチャントがありません",
        "此等级下没有可附的魔咒",
        "此等級下沒有可附的魔咒",
        "이 레벨에서는 붙을 마법이 없음",
        "Ningún encantamiento para esto a este nivel",
        "Нет чар для этого на этом уровне",
        "Nenhum encantamento para isto neste nível",
    ),
    "gui.nooktech.status.no_enchantment.detail": (
        "An Enchanting Table's third choice at level %s has nothing for it",
        "レベル%sのエンチャントテーブルの3番目の選択肢では、これに付くエンチャントがありません",
        "附魔台在%s级的第三个选项对它没有可附的魔咒",
        "附魔台在%s級的第三個選項對它沒有可附的魔咒",
        "마법 부여대의 %s레벨 세 번째 선택지로는 이것에 붙일 마법이 없습니다",
        "La tercera opción de una mesa de encantamientos a nivel %s no tiene nada para esto",
        "Третий вариант чародейского стола на уровне %s ничего не даёт этому",
        "A terceira opção de uma mesa de encantamentos no nível %s não tem nada para isto",
    ),
    "block.nooktech.fine_glass": ("Fine Glass", "上質ガラス", "优质玻璃", "優質玻璃", "고급 유리", "Vidrio fino", "Чистое стекло", "Vidro Fino"),
    "block.nooktech.fine_glass_pane": ("Fine Glass Pane", "上質ガラス板", "优质玻璃板", "優質玻璃片", "고급 유리판", "Panel de vidrio fino",
                                       "Панель из чистого стекла", "Painel de Vidro Fino"),
    "item.nooktech.reinforced_mob_bottle": ("Reinforced Mob Bottle", "強化モブ捕獲瓶", "强化生物捕捉瓶", "強化生物捕捉瓶", "강화 몹 포획병",
                                            "Frasco de criatura reforzado", "Укреплённая бутылочка для мобов", "Frasco de Criatura Reforçado"),
    "item.nooktech.weighted_core": ("Weighted Core", "重錘コア", "配重核心", "配重核心", "중추 코어", "Núcleo lastrado", "Утяжелённое ядро",
                                    "Núcleo Lastrado"),
    "item.nooktech.heavy_hammer": ("Heavy Hammer", "ヘビーハンマー", "重型锤", "重型錘", "헤비 해머", "Martillo pesado", "Тяжёлый молот",
                                   "Martelo Pesado"),
    "block.nooktech.tempered_velarium_block": ("Block of Tempered Velarium", "焼き入れしたヴェラリウムブロック", "淬火维拉里姆块",
                                               "淬火維拉里姆方塊", "담금질한 벨라리움 블록", "Bloque de velario templado",
                                               "Блок закалённого велария", "Bloco de Velário Temperado"),
    "tooltip.nooktech.heavy_hammer": (
        "Digs 7 by 7 and 3 deep at a blow", "一撃で7×7、奥行き3を掘ります", "一击挖掘 7×7、深 3 格", "一擊挖掘 7×7、深 3 格",
        "한 번에 7×7, 깊이 3을 팝니다", "Cava 7 por 7 y 3 de fondo de un golpe", "Копает 7 на 7 и на 3 вглубь за удар",
        "Cava 7 por 7 e 3 de fundo num golpe"),
    # its JEI page (compat.jei.TecInfoPages), after Nookworks' hammer page, scaled to its 7 by 7 by 3 (r21 review, D03-5: the
    # one tool whose rules a player most needs had a line of tooltip)
    # its JEI page, on its own entry (Nookworks' mob bottle subtype tells it apart by its look since 1.4): what sets it apart
    # from the plain bottle, and that the plain bottle's other refusals stand (r21 review, D14-1, D07-4)
    "jei.nooktech.info.reinforced_mob_bottle": (
        "Nookworks' Mob Bottle cased in Fine Glass: right-click a mob to catch it at any health, with no need to wear it down first. Every other rule of the plain bottle stands - no bosses, no Warden, Elder Guardian or Vex, no players, no one else's pet. Let out, its empty bottle stays reinforced, and every Nookworks machine that takes a Mob Bottle takes it.",
        "上質ガラスで覆ったNookworksのモブ捕獲瓶です。モブを右クリックすると、体力を減らさなくても捕まえられます。そのほかの決まりは普通の瓶と同じで、ボス、ウォーデン、エルダーガーディアン、ヴェックス、プレイヤー、他人のペットは捕まえられません。放したあとの空き瓶も強化されたままで、モブ捕獲瓶を使うNookworksの機械にはどれでも使えます。",
        "用优质玻璃包裹的 Nookworks 生物捕捉瓶：右键点击生物即可捕捉，无论生命值多少，不必先打残它。普通瓶子的其他规则照旧——不能捕捉首领、监守者、远古守卫者、恼鬼、玩家或别人的宠物。放出生物后，空瓶仍是强化的，任何使用生物捕捉瓶的 Nookworks 机器都能用它。",
        "用優質玻璃包覆的 Nookworks 生物捕捉瓶：按右鍵點擊生物即可捕捉，無論生命值多少，不必先打殘牠。普通瓶子的其他規則照舊——不能捕捉首領、伏守者、遠古深海守衛、惱鬼、玩家或別人的寵物。放出生物後，空瓶仍是強化的，任何使用生物捕捉瓶的 Nookworks 機器都能用它。",
        "고급 유리로 감싼 Nookworks의 몹 포획병입니다. 몹을 우클릭하면 체력을 깎지 않아도 잡을 수 있습니다. 그 밖의 규칙은 보통 병과 같아서 보스, 워든, 엘더 가디언, 벡스, 플레이어, 남의 애완동물은 잡을 수 없습니다. 풀어 준 뒤의 빈 병도 강화된 채로 남고, 몹 포획병을 쓰는 Nookworks 기계라면 어디에나 쓸 수 있습니다.",
        "Un Frasco de criatura de Nookworks recubierto de Vidrio fino: con clic derecho sobre una criatura la atrapa con cualquier salud, sin tener que debilitarla antes. Las demás reglas del frasco normal se mantienen: ni jefes, ni Warden, ni guardianes ancianos, ni vex, ni jugadores, ni mascotas ajenas. Al soltarla, el frasco vacío sigue reforzado, y cualquier máquina de Nookworks que use un Frasco de criatura lo acepta.",
        "Бутылочка для мобов из Nookworks в оболочке из чистого стекла: ПКМ по мобу ловит его при любом здоровье, ослаблять его не нужно. Остальные правила обычной бутылочки в силе — ни боссов, ни хранителя, ни древнего стража, ни вредин, ни игроков, ни чужих питомцев. Когда моба выпускают, пустая бутылочка остаётся укреплённой, и любая машина Nookworks, которая берёт бутылочку для мобов, принимает её.",
        "Um Frasco de Criatura do Nookworks revestido de Vidro Fino: com clique direito numa criatura ele a captura com qualquer vida, sem precisar enfraquecê-la antes. As outras regras do frasco comum valem - nada de chefes, Warden, Guardião Ancião, Vex, jogadores ou animais de estimação alheios. Solta a criatura, o frasco vazio continua reforçado, e toda máquina do Nookworks que usa um Frasco de Criatura o aceita.",
    ),
    "jei.nooktech.info.heavy_hammer": (
        "Mines 7 by 7 and 3 deep at a blow, the face you strike in front, at a quarter of a Velarium Pickaxe's speed, with three times a Velarium Hammer's durability. Sneak to mine one block (Nookworks' hammer setting says when the whole area is mined). Round the block you hit it takes only what it mines properly and nothing much harder - no chests or furnaces, no Budding Amethyst - and nothing in a place you may not build. Earthmover adds dirt, sand, gravel and wood. With Silk Touch it picks up a spawner.",
        "叩いた面から奥へ、7×7・深さ3をまとめて掘ります。速さはヴェラリウムのツルハシの4分の1、耐久値はヴェラリウムのハンマーの3倍です。スニーク中は1ブロックだけ掘ります（いつ範囲全体を掘るかはNookworksのハンマーの設定で変えられます）。周りで掘るのは、正しく掘れて、真ん中より極端に硬くない物だけで、チェストやかまど、芽生えたアメジストは巻き込みません。建築できない場所のブロックも掘りません。「開拓」で土・砂・砂利・木も掘れます。シルクタッチならスポナーを回収できます。",
        "从敲击的面向里一次挖掘 7×7、深 3 格的范围，速度为维拉里姆镐的四分之一，耐久是维拉里姆锤的三倍。潜行时只挖一格（何时挖掘整个范围可在 Nookworks 的锤子设置中调整）。被敲方块的周围只会挖掉它能正常采集、且不会硬太多的方块——不会挖箱子、熔炉或紫水晶母岩，也不会挖不能建造之处的方块。附上“开拓”后还能挖泥土、沙子、沙砾和木头。附上精准采集时可以回收刷怪笼。",
        "從敲擊的面向裡一次挖掘 7×7、深 3 格的範圍，速度為維拉里姆鎬的四分之一，耐久度是維拉里姆錘的三倍。潛行時只挖一格（何時挖掘整個範圍可在 Nookworks 的錘子設定中調整）。被敲擊方塊的周圍只會挖掉它能正常採集、且不會硬太多的方塊——不會挖儲物箱、熔爐或紫水晶芽床，也不會挖不能建造之處的方塊。附上「開拓」後還能挖泥土、沙、礫石和木材。附上絲綢之觸時可以回收生怪磚。",
        "때린 면에서 안쪽으로 7x7, 깊이 3을 한 번에 캡니다. 속도는 벨라리움 곡괭이의 4분의 1이고, 내구도는 벨라리움 망치의 세 배입니다. 웅크리면 블록 하나만 캡니다(범위 전체를 언제 캐는지는 Nookworks의 망치 설정에서 정합니다). 때린 블록 둘레에서는 제대로 캘 수 있고 훨씬 단단하지 않은 블록만 캡니다 - 상자, 화로, 싹 틔우는 자수정은 캐지 않고, 건축할 수 없는 곳의 블록도 캐지 않습니다. 개척 마법은 흙, 모래, 자갈, 나무를 더합니다. 섬세한 손길이 있으면 생성기를 회수합니다.",
        "Mina de un golpe 7 por 7 y 3 de fondo, desde la cara que golpeas, a un cuarto de la velocidad del Pico de velario y con tres veces la durabilidad del Martillo de velario. Agáchate para minar un solo bloque (la configuración de martillos de Nookworks indica cuándo se mina toda el área). Alrededor del bloque que golpeas solo rompe lo que mina bien y nada mucho más duro: ni cofres ni hornos, ni Brotador de amatista, ni nada donde no puedes construir. Movimiento de tierras añade tierra, arena, grava y madera. Con Toque de seda recoge un generador de criaturas.",
        "Добывает за удар 7 на 7 и на 3 вглубь от грани, по которой бьёте, со скоростью в четверть велариевой кирки и с втрое большей прочностью, чем у велариевого молота. Крадитесь, чтобы добыть один блок (когда добывается вся область, задаётся в настройках молотов Nookworks). Вокруг блока, по которому вы бьёте, он берёт только то, что добывает как положено, и ничего намного твёрже — ни сундуков, ни печей, ни цветущего аметиста, ни блоков там, где строить нельзя. Землекоп добавляет землю, песок, гравий и дерево. С чарами «Шёлковое касание» он подбирает рассадник.",
        "Minera de um golpe 7 por 7 e 3 de fundo, a partir da face atingida, a um quarto da velocidade da Picareta de Velário e com três vezes a durabilidade do Martelo de Velário. Agache-se para minerar um só bloco (a configuração de martelos do Nookworks define quando a área inteira é minerada). Em volta do bloco atingido, ele só pega o que minera direito e nada muito mais duro - nada de baús ou fornalhas, nem Drusa de Ametista, nem nada onde você não pode construir. Terraplenagem acrescenta terra, areia, cascalho e madeira. Com Toque Suave, ele recolhe um Gerador de Criaturas.",
    ),
    "nooktech.configuration.fineGlass": ("Fine Glass", "上質ガラス", "优质玻璃", "優質玻璃", "고급 유리", "Vidrio fino", "Чистое стекло", "Vidro Fino"),
    "nooktech.configuration.fineGlass.tooltip": (
        "Fine Glass, melted clean from quartz in the Sealed Retort, and the Reinforced Mob Bottle made of it, which takes a mob at any health.",
        "密閉式レトルト炉でクォーツから溶かして作る上質ガラスと、それで作る、体力に関係なくモブを捕まえられる強化モブ捕獲瓶。",
        "在密封干馏炉中用石英熔炼的优质玻璃，以及用它制作、无论生命值都能捕捉生物的强化生物捕捉瓶。",
        "在密封乾餾爐中用石英熔煉的優質玻璃，以及用它製作、無論生命值都能捕捉生物的強化生物捕捉瓶。",
        "밀폐 레토르트에서 석영을 녹여 만드는 고급 유리와, 그것으로 만드는, 체력과 상관없이 몹을 잡는 강화 몹 포획병.",
        "El Vidrio fino, fundido limpio a partir de cuarzo en la Retorta, y el Frasco de criatura reforzado hecho con él, que atrapa una criatura con cualquier salud.",
        "Чистое стекло, выплавленное из кварца в реторте, и укреплённая бутылочка для мобов из него, ловящая моба при любом здоровье.",
        "O vidro fino, fundido limpo do quartzo na retorta, e o frasco de criatura reforçado feito dele, que captura uma criatura com qualquer vida."),
    "nooktech.configuration.heavyHammer": ("Heavy Hammer", "ヘビーハンマー", "重型锤", "重型錘", "헤비 해머", "Martillo pesado", "Тяжёлый молот",
                                           "Martelo Pesado"),
    "nooktech.configuration.heavyHammer.tooltip": (
        "The Heavy Hammer, which digs 7 by 7 and 3 deep at a blow, with the Weighted Core and the Block of Tempered Velarium it is made of.",
        "一撃で7×7、奥行き3を掘るヘビーハンマーと、その材料の重錘コア、焼き入れしたヴェラリウムブロック。",
        "一击挖掘 7×7、深 3 格的重型锤，以及制作它的配重核心和淬火维拉里姆块。",
        "一擊挖掘 7×7、深 3 格的重型錘，以及製作它的配重核心和淬火維拉里姆方塊。",
        "한 번에 7×7, 깊이 3을 파는 헤비 해머와, 그 재료인 중추 코어, 담금질한 벨라리움 블록.",
        "El Martillo pesado, que cava 7 por 7 y 3 de fondo de un golpe, con el Núcleo lastrado y el Bloque de velario templado de los que se hace.",
        "Тяжёлый молот, копающий 7 на 7 и на 3 вглубь за удар, с утяжелённым ядром и блоком закалённого велария, из которых он сделан.",
        "O martelo pesado, que cava 7 por 7 e 3 de fundo num golpe, com o núcleo lastrado e o bloco de velário temperado de que é feito."),
    "gui.nooktech.enchanter.bank.tab": ("Data Bank", "データバンク", "数据库", "資料庫", "데이터 뱅크", "Banco de datos", "Банк данных",
                                        "Banco de dados"),
    "gui.nooktech.enchanter.bank.count": ("%s enchantments learned", "覚えたエンチャント %s 種", "已记住 %s 种魔咒", "已記住 %s 種附魔",
                                          "기억한 마법 부여 %s종", "%s encantamientos aprendidos", "Изучено чар: %s", "%s encantamentos aprendidos"),
    "gui.nooktech.enchanter.bank.no_power": ("The bank has no power", "データバンクに電気が来ていません", "数据库没有电力", "資料庫沒有電力",
                                             "데이터 뱅크에 전기가 없습니다", "El banco no tiene energía", "У банка нет питания",
                                             "O banco está sem energia"),
    "gui.nooktech.enchanter.bank.table": ("Table's choice (random)", "テーブルの抽選に任せる", "交给附魔台随机", "交給附魔台隨機",
                                          "마법 부여대의 추첨에 맡기기", "Elección de la mesa (al azar)", "Выбор стола (случайно)",
                                          "Escolha da mesa (aleatória)"),
    "gui.nooktech.enchanter.bank.table.tip": (
        "The Enchanting Table's third choice",
        "エンチャントテーブルの3番目の選択肢",
        "附魔台的第三个选项",
        "附魔台的第三個選項",
        "마법 부여대의 세 번째 선택지",
        "La tercera opción de la mesa de encantamientos",
        "Третий вариант чародейского стола",
        "A terceira opção da mesa de encantamentos",
    ),
    "gui.nooktech.enchanter.bank.learnt": ("Learned up to %s", "覚えている最高レベル：%s", "已记住的最高等级：%s", "已記住的最高等級：%s",
                                           "기억한 최고 레벨: %s", "Aprendido hasta %s", "Изучено до %s", "Aprendido até %s"),
    "gui.nooktech.enchanter.bank.cost": ("Costs %s levels (%s mB)", "%s レベル分（%s mB）かかります", "消耗 %s 级（%s mB）",
                                         "消耗 %s 級（%s mB）", "%s레벨분(%s mB)이 듭니다", "Cuesta %s niveles (%s mB)",
                                         "Стоит %s ур. (%s mB)", "Custa %s níveis (%s mB)"),
    "gui.nooktech.enchanter.bank.empty": (
        "Nothing learned yet. Put an enchanted book in the slot on the right to teach it.",
        "まだ何も覚えていません。右の枠にエンチャントの本を入れると覚えます。",
        "还没有记住任何魔咒。把附魔书放进右边的格子即可让它记住。",
        "還沒有記住任何附魔。把附魔書放進右邊的格子即可讓它記住。",
        "아직 아무것도 기억하지 않았습니다. 오른쪽 칸에 마법이 부여된 책을 넣으면 기억합니다.",
        "Aún no ha aprendido nada. Pon un libro encantado en la casilla de la derecha para enseñárselo.",
        "Пока ничего не изучено. Положите чародейскую книгу в ячейку справа, чтобы обучить его.",
        "Nada aprendido ainda. Ponha um livro encantado no espaço à direita para ensiná-lo."),
    "message.nooktech.tank_full": ("The tank is full", "タンクがいっぱいです", "储罐已满", "儲槽已滿", "탱크가 가득 찼습니다",
                                   "El depósito está lleno", "Бак полон", "O tanque está cheio"),
    "message.nooktech.tank_cannot": (
        "That liquid does not go in here, or there is no room for it", "その液体はここには入らないか、入る余地がありません",
        "这种液体不能放进这里，或者已经没有空间", "這種液體不能放進這裡，或者已經沒有空間", "그 액체는 여기에 넣을 수 없거나 들어갈 자리가 없습니다",
        "Ese líquido no va aquí, o no cabe", "Эта жидкость сюда не идёт или для неё нет места", "Esse líquido não vai aqui, ou não cabe"),
    "gui.nooktech.enchanter.bank.level": ("Level %s", "レベル %s", "等级 %s", "等級 %s", "레벨 %s", "Nivel %s", "Уровень %s", "Nível %s"),
    "gui.nooktech.enchanter.bank.job": ("From the Data Bank: %s", "データバンクから：%s", "来自数据库：%s", "來自資料庫：%s",
                                        "데이터 뱅크에서: %s", "Del Banco de datos: %s", "Из банка данных: %s", "Do banco de dados: %s"),
    "gui.nooktech.status.no_bank": ("Data Bank not ready", "データバンクが使えません", "数据库不可用", "資料庫不可用",
                                    "데이터 뱅크를 쓸 수 없음", "Banco de datos no disponible", "Банк данных недоступен",
                                    "Banco de dados indisponível"),
    "gui.nooktech.status.cannot_take": ("Cannot take this enchantment", "このエンチャントは付けられません", "无法附上此魔咒",
                                        "無法附上此附魔", "이 마법 부여는 붙일 수 없음", "No admite este encantamiento",
                                        "Эти чары не наносятся", "Não aceita este encantamento"),
    "gui.nooktech.enchanter.level": (
        "Level %s",
        "レベル%s",
        "等级 %s",
        "等級 %s",
        "레벨 %s",
        "Nivel %s",
        "Уровень %s",
        "Nível %s",
    ),
    "gui.nooktech.enchanter.cost": (
        "Takes %s lapis lazuli and %s mB of liquid experience",
        "ラピスラズリ%s個と液体経験値%s mBを使います",
        "消耗%s个青金石和%s mB液态经验",
        "消耗%s個青金石和%s mB液態經驗",
        "청금석 %s개와 액체 경험치 %s mB를 씁니다",
        "Gasta %s de lapislázuli y %s mB de experiencia líquida",
        "Тратит %s лазурита и %s mB жидкого опыта",
        "Gasta %s lápis-lazúli e %s mB de Experiência Líquida",
    ),
    "message.nooktech.enchanter.experience_only": (
        "An Enchanter takes Liquid Experience alone",
        "エンチャント機に入れられるのは液体経験値だけです",
        "附魔机只接受液态经验",
        "附魔機只接受液態經驗",
        "마법 부여기에는 액체 경험치만 넣을 수 있습니다",
        "Una Encantadora solo acepta Experiencia líquida",
        "Зачаровыватель принимает только жидкий опыт",
        "Uma Encantadora só aceita Experiência Líquida",
    ),
    "message.nooktech.enchanter.no_room": (
        "No room in the Enchanter for that (%s / %s mB)",
        "エンチャント機に入りきりません（%s / %s mB）",
        "附魔机里放不下（%s / %s mB）",
        "附魔機裡放不下（%s / %s mB）",
        "마법 부여기에 들어갈 공간이 없습니다 (%s / %s mB)",
        "No cabe eso en la Encantadora (%s / %s mB)",
        "В зачаровывателе нет для этого места (%s / %s mB)",
        "Não há espaço na Encantadora para isso (%s / %s mB)",
    ),
    "gui.nooktech.status.no_lapis": (
        "Not enough lapis lazuli",
        "ラピスラズリが足りません",
        "青金石不足",
        "青金石不足",
        "청금석 부족",
        "Falta lapislázuli",
        "Не хватает лазурита",
        "Lápis-lazúli insuficiente",
    ),
    "gui.nooktech.status.no_lapis.detail": (
        "A job takes %s lapis lazuli",
        "1回にラピスラズリを%s個使います",
        "每次消耗%s个青金石",
        "每次消耗%s個青金石",
        "한 번에 청금석 %s개를 씁니다",
        "Cada trabajo gasta %s de lapislázuli",
        "Одна работа тратит %s лазурита",
        "Cada trabalho gasta %s lápis-lazúli",
    ),
    "gui.nooktech.status.no_ingredient": (
        "Waiting for an ingredient",
        "材料待ち",
        "等待材料",
        "等待材料",
        "재료 대기 중",
        "Esperando un ingrediente",
        "Ждёт ингредиента",
        "Esperando um ingrediente",
    ),
    "gui.nooktech.status.no_bottles": (
        "Waiting for bottles",
        "瓶待ち",
        "等待药水瓶",
        "等待藥水瓶",
        "병 대기 중",
        "Esperando frascos",
        "Ждёт бутылочек",
        "Esperando frascos",
    ),
    "gui.nooktech.status.nothing_to_brew": (
        "No ingredient set brews these",
        "セットした材料では醸造できません",
        "设置的材料无法酿造这些瓶子",
        "放入的材料無法釀造這些瓶子",
        "넣은 재료로 양조할 수 없음",
        "Ningún ingrediente puesto los prepara",
        "Ни один ингредиент их не варит",
        "Nenhum ingrediente posto os prepara",
    ),
    "gui.nooktech.status.nothing_to_brew.detail": (
        "Take the potions out, or set ingredients that brew them, from the bottom up",
        "ポーションを取り出すか、醸造できる材料を下から順に入れてください",
        "取出药水，或从下往上放入能酿造它们的材料",
        "取出藥水，或從下往上放入能釀造它們的材料",
        "물약을 꺼내거나, 양조할 수 있는 재료를 아래에서부터 차례로 넣으세요",
        "Saca las pociones o pon, de abajo arriba, ingredientes que las preparen",
        "Заберите зелья или положите снизу вверх ингредиенты, которые их варят",
        "Retire as poções ou coloque, de baixo para cima, ingredientes que as preparem",
    ),
    "gui.nooktech.status.auto_brewer.running.detail": (
        "Brewing with %s (place %s)",
        "%s で醸造中（%s番）",
        "正在用%s酿造（第%s格）",
        "正在用%s釀造（第%s格）",
        "%s(으)로 양조 중 (%s번)",
        "Preparando con %s (hueco %s)",
        "Варит с: %s (ячейка %s)",
        "Preparando com %s (espaço %s)",
    ),
    "gui.nooktech.status.auto_brewer.no_ingredient.waiting": (
        "The chain waits for %s in place %s; close the place if the potion is done",
        "%2$s番の%1$sを待っています。ポーションがここで完成なら、その欄にふたをしてください",
        "正在等待第%2$s格的%1$s；若药水已完成，请盖上该格",
        "正在等待第%2$s格的%1$s；若藥水已完成，請蓋上該格",
        "%2$s번 칸의 %1$s을(를) 기다리는 중. 물약이 완성이면 그 칸을 닫으세요",
        "La cadena espera %s en el hueco %s; tapa el hueco si la poción ya está lista",
        "Цепочка ждёт: %s в ячейке %s; если зелье готово, закройте ячейку",
        "A cadeia espera %s no espaço %s; tampe o espaço se a poção já estiver pronta",
    ),
    "gui.nooktech.status.auto_brewer.no_ingredient.open": (
        "Place %s is open and empty: put its ingredient in, or click it to close it if the potion is done",
        "%s番が空いています。材料を入れるか、ポーションがここで完成ならクリックしてふたをしてください",
        "第%s格开着且是空的：放入材料，或在药水已完成时点击将其盖上",
        "第%s格開著且是空的：放入材料，或在藥水已完成時點擊將其蓋上",
        "%s번 칸이 열린 채 비어 있습니다. 재료를 넣거나, 물약이 완성이면 클릭해 닫으세요",
        "El hueco %s está abierto y vacío: pon su ingrediente o, si la poción ya está lista, haz clic para taparlo",
        "Ячейка %s открыта и пуста: положите ингредиент или, если зелье готово, нажмите, чтобы закрыть её",
        "O espaço %s está aberto e vazio: coloque o ingrediente ou, se a poção já estiver pronta, clique para tampá-lo",
    ),
    "gui.nooktech.status.auto_brewer.low_water.detail": (
        "Empty glass bottles are filled from its water tank: pour in a water bucket, or pipe water in",
        "空のガラス瓶は水タンクの水で満たします。水入りバケツを使うか、パイプで水を送ってください",
        "空玻璃瓶由水箱装满：倒入一桶水，或用管道送水",
        "空玻璃瓶由水箱裝滿：倒入一桶水，或用管道送水",
        "빈 유리병은 물탱크의 물로 채웁니다. 물 양동이를 붓거나 파이프로 물을 넣으세요",
        "Los frascos de cristal vacíos se llenan de su depósito de agua: vierte un cubo de agua o mete agua por tubería",
        "Пустые бутылочки наполняются из бака: вылейте ведро воды или подведите воду трубой",
        "Os frascos de vidro vazios são enchidos pelo tanque de água: despeje um balde de água ou traga água por cano",
    ),
    "gui.nooktech.hint.auto_brewer.0": (
        "Fills the empty glass bottles",
        "空のガラス瓶をこの水で満たします",
        "用这些水装满空玻璃瓶",
        "用這些水裝滿空玻璃瓶",
        "빈 유리병을 이 물로 채웁니다",
        "Llena los frascos de cristal vacíos",
        "Наполняет пустые бутылочки",
        "Enche os frascos de vidro vazios",
    ),
    "gui.nooktech.auto_brewer.place": (
        "Ingredient %s",
        "材料 %s番",
        "材料 第%s格",
        "材料 第%s格",
        "재료 %s번",
        "Ingrediente %s",
        "Ингредиент %s",
        "Ingrediente %s",
    ),
    "gui.nooktech.auto_brewer.closed": (
        "Lidded: potions are done below it",
        "ふた：ポーションはこの下で完成",
        "已盖上：药水在其下方完成",
        "已蓋上：藥水在其下方完成",
        "닫힘: 물약은 그 아래에서 완성",
        "Tapado: las pociones se terminan debajo",
        "Закрыта: зелья готовы ниже",
        "Tampado: as poções ficam prontas abaixo",
    ),
    "gui.nooktech.auto_brewer.closed.hint": (
        "Click to open it",
        "クリックでふたを外します",
        "点击打开",
        "點擊打開",
        "클릭하면 엽니다",
        "Haz clic para destaparlo",
        "Нажмите, чтобы открыть",
        "Clique para destampá-lo",
    ),
    "gui.nooktech.auto_brewer.open.hint": (
        "Click to put a lid on it",
        "クリックでふたをします",
        "点击盖上",
        "點擊蓋上",
        "클릭하면 닫습니다",
        "Clic para taparlo",
        "Нажмите, чтобы закрыть",
        "Clique para tampá-lo",
    ),
    "gui.nooktech.auto_brewer.remembers": (
        "Refilled with %s from hoppers",
        "ホッパーからは%sを補充します",
        "漏斗会补充%s",
        "漏斗會補充%s",
        "호퍼에서 %s을(를) 채웁니다",
        "Las tolvas lo rellenan con %s",
        "Воронки пополняют: %s",
        "O funil o reabastece com %s",
    ),
    "gui.nooktech.status.crowded": (
        "Too many animals",
        "動物が多すぎます",
        "动物太多了",
        "動物太多了",
        "동물이 너무 많음",
        "Demasiados animales",
        "Слишком много животных",
        "Animais demais",
    ),
    "gui.nooktech.status.crowded.detail": (
        "It feeds no kind of which there are %s or more within its reach",
        "周りに同じ種類が%s匹以上いると、その種類には餌をあげません",
        "周围同种动物达到%s只时，就不再喂这一种",
        "周圍同種動物達到%s隻時，就不再餵這一種",
        "주변에 같은 종류가 %s마리 이상이면 그 종류에는 먹이를 주지 않습니다",
        "No alimenta a una especie si hay %s o más a su alcance",
        "Не кормит вид, которого в пределах досягаемости %s или больше",
        "Não alimenta uma espécie se houver %s ou mais ao alcance",
    ),
    "gui.nooktech.status.no_food": (
        "No food for the animals here",
        "ここの動物が食べる餌がありません",
        "没有这里的动物吃的食物",
        "沒有這裡的動物吃的食物",
        "이곳 동물이 먹을 먹이 없음",
        "No hay comida para estos animales",
        "Нет корма для этих животных",
        "Sem comida para estes animais",
    ),
    "gui.nooktech.status.no_food.detail": (
        "Put in what they eat: wheat for cows and sheep, carrots for pigs, seeds for chickens",
        "動物が食べる物を入れてください：牛と羊には小麦、豚にはニンジン、ニワトリには種",
        "放入它们吃的东西：牛和羊吃小麦，猪吃胡萝卜，鸡吃种子",
        "放入牠們吃的東西：牛和羊吃小麥，豬吃胡蘿蔔，雞吃種子",
        "동물이 먹는 것을 넣으세요: 소와 양은 밀, 돼지는 당근, 닭은 씨앗",
        "Pon lo que comen: trigo para vacas y ovejas, zanahorias para cerdos, semillas para gallinas",
        "Положите то, что они едят: пшеницу коровам и овцам, морковь свиньям, семена курам",
        "Coloque o que eles comem: trigo para vacas e ovelhas, cenouras para porcos, sementes para galinhas",
    ),
    "gui.nooktech.status.no_pattern": (
        "No pattern set",
        "パターンが決まっていません",
        "未设定图样",
        "未設定圖樣",
        "패턴이 정해지지 않음",
        "Sin patrón",
        "Узор не задан",
        "Sem padrão",
    ),
    "gui.nooktech.status.no_pattern.detail": (
        "Click items from your inventory onto the grid, or press + on a crafting recipe in JEI",
        "インベントリのアイテムを格子のマスにクリックするか、JEIのクラフトレシピで＋を押してください",
        "把物品栏里的物品点到格子上，或在 JEI 的合成配方上按＋",
        "把物品欄裡的物品點到格子上，或在 JEI 的合成配方上按＋",
        "보관함의 아이템을 격자에 클릭하거나 JEI의 제작 레시피에서 +를 누르세요",
        "Haz clic con objetos de tu inventario en la cuadrícula, o pulsa + en una receta de fabricación de JEI",
        "Щёлкните предметами из инвентаря по сетке или нажмите «+» на рецепте крафта в JEI",
        "Clique com itens do inventário na grade, ou aperte + numa receita de fabricação no JEI",
    ),
    "gui.nooktech.status.no_recipe": (
        "The pattern makes nothing",
        "このパターンでは何も作れません",
        "这个图样合成不出东西",
        "這個圖樣合成不出東西",
        "이 패턴으로는 만들 수 없음",
        "El patrón no fabrica nada",
        "По узору ничего не делается",
        "O padrão não faz nada",
    ),
    "gui.nooktech.status.no_recipe.detail": (
        "No crafting recipe takes these items laid out so: check each cell",
        "この並べ方のクラフトレシピはありません。マスを確かめてください",
        "没有按此排列的合成配方：请检查每一格",
        "沒有按此排列的合成配方：請檢查每一格",
        "이렇게 놓인 제작 레시피가 없습니다. 각 칸을 확인하세요",
        "Ninguna receta de fabricación usa estos objetos así colocados: revisa cada casilla",
        "Нет рецепта крафта с такой раскладкой: проверьте каждую клетку",
        "Nenhuma receita de fabricação usa estes itens assim dispostos: confira cada casa",
    ),
    # a set short of something says Nookworks' no_reagent and its detail (TecStatus.MISSING_INGREDIENTS; the user,
    # 2026-11-26: 「表示は揃えていいよ。足りません、でいいんじゃない？」)
    "gui.nooktech.status.wrong_stock": (
        "Holding what the pattern does not use",
        "パターンにない物が入っています",
        "存有图样用不到的东西",
        "存有圖樣用不到的東西",
        "패턴에 없는 것이 들어 있음",
        "Guarda lo que el patrón no usa",
        "В запасе то, что узор не берёт",
        "Guarda o que o padrão não usa",
    ),
    "gui.nooktech.status.wrong_stock.detail": (
        "Take it out, or set a container below for it to go into",
        "取り出すか、下に容器を置いてください（そこへ出します）",
        "请取出，或在下方放一个容器来接收",
        "請取出，或在下方放一個容器來接收",
        "꺼내거나 아래에 컨테이너를 두세요(그리로 내보냅니다)",
        "Sácalo, o pon debajo un contenedor que lo reciba",
        "Заберите это или поставьте снизу контейнер, куда оно уйдёт",
        "Retire-o, ou ponha embaixo um recipiente que o receba",
    ),
    "gui.nooktech.status.auto_crafter.idle.detail": (
        "Feed it what the pattern uses, from above or the sides",
        "パターンの材料を上か横から入れてください",
        "从上方或侧面送入图样用的材料",
        "從上方或側面送入圖樣用的材料",
        "패턴의 재료를 위나 옆에서 넣으세요",
        "Dale lo que usa el patrón, por arriba o por los lados",
        "Подавайте то, что берёт узор, сверху или сбоку",
        "Dê a ela o que o padrão usa, por cima ou pelos lados",
    ),
    "gui.nooktech.auto_crafter.makes": ("Makes %s", "%sを作ります", "合成：%s", "合成：%s", "만드는 것: %s", "Fabrica: %s", "Делает: %s", "Faz: %s"),
    "gui.nooktech.auto_crafter.makes_many": ("Makes %s x%s", "%sを%s個作ります", "合成：%s ×%s", "合成：%s ×%s", "만드는 것: %s ×%s",
                                             "Fabrica: %s x%s", "Делает: %s ×%s", "Faz: %s x%s"),
    "gui.nooktech.auto_crafter.cell": ("Pattern", "パターン", "图样", "圖樣", "패턴", "Patrón", "Узор", "Padrão"),
    "gui.nooktech.auto_crafter.cell.hint": (
        "Click an item in to set it; an empty hand clears it",
        "アイテムでクリックして設定・素手で消去",
        "手持物品点击设定·空手点击清除",
        "手持物品點擊設定·空手點擊清除",
        "아이템으로 클릭해 설정 · 빈손으로 지움",
        "Clic con un objeto para ponerlo; con la mano vacía, para borrarlo",
        "Щёлкните предметом, чтобы задать; пустой рукой — очистить",
        "Clique com um item para pô-lo; com a mão vazia, para limpar",
    ),
    "gui.nooktech.auto_crafter.unused": (
        "This cell of the pattern is empty: nothing goes here",
        "パターンのこのマスは空なので、何も入りません",
        "图样的这一格是空的：这里不放东西",
        "圖樣的這一格是空的：這裡不放東西",
        "패턴의 이 칸이 비어 있어 아무것도 들어가지 않습니다",
        "Esta casilla del patrón está vacía: aquí no va nada",
        "Эта клетка узора пуста: сюда ничего не кладётся",
        "Esta casa do padrão está vazia: nada vai aqui",
    ),
    "gui.nooktech.below": (
        "The result goes into the container below (or waits here)",
        "できた物は下の容器へ（なければここにたまります）",
        "产物送入下方的容器（没有则留在这里）",
        "產物送入下方的容器（沒有則留在這裡）",
        "결과물은 아래의 컨테이너로 갑니다(없으면 여기에 남습니다)",
        "El resultado va al contenedor de abajo (o espera aquí)",
        "Результат идёт в контейнер снизу (или ждёт здесь)",
        "O resultado vai para o recipiente abaixo (ou espera aqui)",
    ),
    "gui.nooktech.hint.fishing_machine.0": (
        "From its catches; what will not fit comes out as orbs",
        "釣りの経験値。あふれた分はオーブで出ます",
        "钓鱼得到的经验；放不下的会以经验球冒出",
        "釣魚得到的經驗；放不下的會以經驗球冒出",
        "낚시로 얻은 경험치. 넘치면 구슬로 나옵니다",
        "De sus capturas; lo que no cabe sale en orbes",
        "От улова; что не помещается, выходит сферами",
        "Das capturas; o que não couber sai em esferas",
    ),
    "gui.nooktech.battery.charge": ("%s / %s FE",) * 8,
    "gui.nooktech.battery.in": (
        "In: %s FE/t",
        "入力：%s FE/t",
        "输入：%s FE/t",
        "輸入：%s FE/t",
        "입력: %s FE/t",
        "Entra: %s FE/t",
        "Вход: %s FE/t",
        "Entra: %s FE/t",
    ),
    "gui.nooktech.battery.out": (
        "Out: %s FE/t",
        "出力：%s FE/t",
        "输出：%s FE/t",
        "輸出：%s FE/t",
        "출력: %s FE/t",
        "Sale: %s FE/t",
        "Вых.: %s FE/t",
        "Sai: %s FE/t",
    ),
    # a face on the battery's screen, hovered: which way it looks in the world (direction.nookworks.*), and how to set it
    "gui.nooktech.battery.toward": ("Faces %s", "%s向き", "朝%s", "朝%s", "%s 방향", "Dirección: %s", "Направление: %s", "Direção: %s"),
    "gui.nooktech.battery.face_hint": (
        "Sneak-use Nookworks' Wrench on this face to change it",
        "スニークしながらNookworksのレンチをこの面に使うと切り替わります",
        "潜行时用 Nookworks 的扳手右键点击这一面即可切换",
        "潛行時用 Nookworks 的扳手對這一面按右鍵即可切換",
        "웅크린 채 Nookworks의 렌치를 이 면에 사용하면 바뀝니다",
        "Agáchate y usa la Llave inglesa de Nookworks en esta cara para cambiarla",
        "ПКМ крадучись гаечным ключом Nookworks по этой стороне переключает её",
        "Agachado, use a Chave Inglesa de Nookworks nesta face para mudá-la",
    ),
    # ---- messages
    "message.nooktech.battery.gauge": ("This face is the gauge", "この面はメーターです", "这一面是电量表", "這一面是電量表", "이 면은 계기판입니다",
                                       "Esta cara es el indicador", "Эта сторона — шкала", "Esta face é o medidor"),
    # a face set by the Wrench, and the face Jade looks at: "Back: gives power out" (gui.nooktech.battery.side.*)
    "message.nooktech.battery.face.input": ("%s: takes power in", "%s：入力", "%s：输入", "%s：輸入", "%s: 입력", "%s: recibe energía",
                                            "%s: вход", "%s: recebe energia"),
    "message.nooktech.battery.face.output": ("%s: gives power out", "%s：出力", "%s：输出", "%s：輸出", "%s: 출력", "%s: entrega energía",
                                             "%s: выход", "%s: entrega energia"),
    "message.nooktech.battery.face.off": ("%s: off", "%s：オフ", "%s：关闭", "%s：關閉", "%s: 끔", "%s: apagada", "%s: выключена",
                                          "%s: desligada"),
    # a battery's faces, as one standing before its gauge names them (dev.nooktech.power.BatteryBlock.Side)
    "gui.nooktech.battery.side.back": ("Back", "背面", "背面", "背面", "뒷면", "Cara trasera", "Задняя сторона", "Face traseira"),
    "gui.nooktech.battery.side.left": ("Left side", "左側面", "左侧面", "左側面", "왼쪽 면", "Cara izquierda", "Левая сторона", "Face esquerda"),
    "gui.nooktech.battery.side.right": ("Right side", "右側面", "右侧面", "右側面", "오른쪽 면", "Cara derecha", "Правая сторона", "Face direita"),
    "gui.nooktech.battery.side.top": ("Top", "上面", "顶面", "頂面", "윗면", "Cara superior", "Верхняя сторона", "Face superior"),
    "gui.nooktech.battery.side.bottom": ("Bottom", "底面", "底面", "底面", "밑면", "Cara inferior", "Нижняя сторона", "Face inferior"),
    # a Large Battery's side, with the half it is on: "Back (upper)" - each half has its own terminal there
    "gui.nooktech.battery.side_half": ("%s (%s)", "%s・%s", "%s（%s）", "%s（%s）", "%s (%s)", "%s (%s)", "%s (%s)", "%s (%s)"),
    "gui.nooktech.battery.half.upper": ("upper", "上", "上", "上", "위", "arriba", "верх", "em cima"),
    "gui.nooktech.battery.half.lower": ("lower", "下", "下", "下", "아래", "abajo", "низ", "embaixo"),
    # ---- the start-up settings (nooktech-startup.toml, TecStartupConfig): Mods > Nook Technology > Config shows them
    # (NeoForge's ConfigurationScreen), each with its tooltip; the title and the file's section worded as Nookworks' own
    "nooktech.configuration.title": ("Nook Technology Settings", "Nook Technology 設定", "Nook Technology 设置", "Nook Technology 設定",
                                     "Nook Technology 설정", "Ajustes de Nook Technology", "Настройки Nook Technology",
                                     "Configurações do Nook Technology"),
    "nooktech.configuration.section.nooktech.startup.toml": ("Startup", "起動時の設定", "启动设置", "啟動設定", "시작", "Inicio", "Запуск",
                                                             "Inicialização"),
    "nooktech.configuration.section.nooktech.startup.toml.title": (
        "Startup (read once, at launch)", "起動時の設定（起動時に1度だけ読み込み）", "启动设置（仅在启动时读取一次）",
        "啟動設定（只在啟動時讀取一次）", "시작 (실행할 때 한 번 읽음)", "Inicio (se lee una vez, al arrancar)",
        "Запуск (читается один раз, при старте)", "Inicialização (lida uma vez, ao abrir o jogo)"),
    "nooktech.configuration.parts": ("Parts", "パーツ", "部件", "部件", "구성 요소", "Partes", "Части", "Partes"),
    "nooktech.configuration.parts.tooltip": (
        "Which parts of Nook Technology are on. A part switched off is made by no recipe, earns no advancement and is hidden; what is already in a world stays and works.",
        "Nook Technologyのどのパーツを使うか。オフにしたパーツはレシピ・進捗・一覧から消えます。ワールドにすでにある物はそのまま動きます。",
        "启用 Nook Technology 的哪些部件。关闭的部件没有配方和进度，也会被隐藏；世界中已有的仍照常工作。",
        "啟用 Nook Technology 的哪些部件。關閉的部件沒有配方和進度，也會被隱藏；世界中已有的仍照常運作。",
        "Nook Technology의 어떤 구성 요소를 켤지 정합니다. 끈 구성 요소는 레시피와 발전 과제가 없고 숨겨집니다. 월드에 이미 있는 것은 그대로 작동합니다.",
        "Qué partes de Nook Technology están activas. Una parte apagada no tiene receta ni progreso y se oculta; lo que ya hay en un mundo sigue funcionando.",
        "Какие части Nook Technology включены. У выключенной части нет рецептов и достижений, она скрыта; то, что уже есть в мире, продолжает работать.",
        "Quais partes de Nook Technology estão ativas. Uma parte desligada não tem receita nem progresso e fica oculta; o que já existe num mundo continua funcionando."),
    # each part's switch, in the file's order: its name, and what it holds (never its name again: a tooltip shows under it)
    "nooktech.configuration.longHopper": ("Long Hopper", "ロングホッパー", "长漏斗", "長漏斗", "롱 호퍼", "Tolva larga", "Длинная воронка", "Funil Longo"),
    "nooktech.configuration.longHopper.tooltip": (
        "One item that carries items far: a pipe, made an intake or an outlet by the Wrench.",
        "アイテムを遠くへ運ぶ1つのアイテム。管として置き、レンチで吸入口・排出口にします。",
        "把物品运到远处的单一物品：放下是管道，用扳手改为吸入口或排出口。",
        "把物品運到遠處的單一物品：放下是管道，用扳手改為吸入口或排出口。",
        "아이템을 멀리 나르는 하나의 아이템. 관으로 놓고 렌치로 흡입구·배출구로 바꿉니다.",
        "Un solo objeto que lleva objetos lejos: un tubo que la Llave inglesa convierte en toma o salida.",
        "Один предмет, переносящий предметы далеко: труба, которую гаечный ключ делает приёмником или выходом.",
        "Um só item que leva itens longe: um tubo que a Chave Inglesa torna entrada ou saída.",
    ),
    "nooktech.configuration.shortRangeMagnetChest": (
        "Short-Range Magnet Chest",
        "近距離マグネットチェスト",
        "近距磁力箱子",
        "近距磁力箱",
        "근거리 자석 상자",
        "Cofre imantado de corto alcance",
        "Магнитный сундук ближнего действия",
        "Baú Magnético de Curto Alcance",
    ),
    "nooktech.configuration.shortRangeMagnetChest.tooltip": (
        "Nookworks' Magnet Chest pulling in only what lies within a block of it.",
        "まわり1ブロック以内に落ちているものだけを吸い込む、Nookworksのマグネットチェスト。",
        "只吸取周围一格内掉落物品的 Nookworks 磁力箱子。",
        "只吸取周圍一格內掉落物品的 Nookworks 磁力箱。",
        "주변 1블록 안에 떨어진 것만 빨아들이는 Nookworks의 자석 상자.",
        "El Cofre imantado de Nookworks que solo atrae lo que hay a un bloque de él.",
        "Магнитный сундук Nookworks, притягивающий только то, что лежит в пределах блока.",
        "O Baú Magnético de Nookworks que só puxa o que está a até um bloco dele.",
    ),
    "nooktech.configuration.electricSifter": ("Electric Sifter", "電動ふるい機", "电动筛分机", "電動篩分機", "전동 체질기", "Tamiz eléctrico",
                                              "Электрическое сито", "Peneira Elétrica"),
    "nooktech.configuration.electricSifter.tooltip": (
        "A sifter on power, four times as fast as Nookworks' Sifter, that takes a speed gear.",
        "電力で動き、Nookworksのふるい機の4倍の速さでふるう、加速ギアを付けられるふるい機。",
        "靠电力运转、速度是 Nookworks 筛分机四倍、可装加速齿轮的筛分机。",
        "靠電力運轉、速度是 Nookworks 篩分機四倍、可裝加速齒輪的篩分機。",
        "전력으로 Nookworks 체질기의 네 배 속도로 움직이고 가속 기어를 달 수 있는 체질기.",
        "Un Tamiz con energía, cuatro veces más rápido que el de Nookworks, que admite un engranaje acelerador.",
        "Сито на энергии, вчетверо быстрее сита Nookworks, с ячейкой для ускоряющей шестерни.",
        "Uma peneira movida a energia, quatro vezes mais rápida que a de Nookworks, que aceita engrenagem aceleradora."),
    "nooktech.configuration.fishingMachine": ("Fishing Machine", "釣り機", "钓鱼机", "釣魚機", "낚시 기계", "Máquina de pesca",
                                              "Рыболовная машина", "Máquina de Pesca"),
    "nooktech.configuration.fishingMachine.tooltip": (
        "A machine that fishes with a rod on power, in the water behind it.",
        "釣竿を入れると、背後の水で電力を使って釣りをする機械。",
        "装上鱼竿后，靠电力在身后的水里钓鱼的机器。",
        "裝上釣竿後，靠電力在身後的水裡釣魚的機器。",
        "낚싯대를 달면 전력으로 뒤쪽 물에서 낚시하는 기계.",
        "Una máquina que pesca con caña, con energía, en el agua que tiene detrás.",
        "Машина, которая на энергии ловит рыбу удочкой в воде позади себя.",
        "Uma máquina que pesca com vara, com energia, na água atrás dela."),
    "nooktech.configuration.autoBrewer": ("Auto Brewer", "ポーション自動醸造機", "自动酿造机", "自動釀造機", "자동 양조기", "Soporte mecánico",
                                          "Автозельеварка", "Suporte Mecânico"),
    "nooktech.configuration.autoBrewer.tooltip": (
        "A brewing stand on power instead of blaze powder, with the heat machines' power setting.",
        "ブレイズパウダーの代わりに電力で動く醸造台。加熱する機械と同じ出力設定付き。",
        "用电力代替烈焰粉的酿造台，带有加热类机器的功率设定。",
        "用電力代替烈焰粉的釀造台，帶有加熱類機器的功率設定。",
        "블레이즈 가루 대신 전력으로 움직이는 양조기. 가열 기계와 같은 출력 설정이 있습니다.",
        "Un soporte para pociones con energía en vez de polvo de blaze, con el ajuste de potencia de las máquinas de calor.",
        "Зельеварка на энергии вместо огненного порошка, с настройкой мощности, как у тепловых машин.",
        "Um suporte de poções com energia em vez de pó de blaze, com o ajuste de potência das máquinas de calor."),
    "nooktech.configuration.enchanter": ("Enchanter", "エンチャント機", "附魔机", "附魔機", "마법 부여기", "Encantadora", "Зачаровыватель", "Encantadora"),
    "nooktech.configuration.enchanter.tooltip": (
        "An Enchanting Table's third choice on power, paid in lapis lazuli and Liquid Experience, always at the table's top level (no bookshelves needed).",
        "エンチャントテーブルの3番目の選択肢を、いつも最高レベルで、ラピスラズリと液体経験値で行う電動の機械（本棚は要りません）。",
        "靠电力运转，总以最高等级、用青金石和液态经验完成附魔台第三个选项的机器（无需书架）。",
        "靠電力運轉，總以最高等級、用青金石和液態經驗完成附魔台第三個選項的機器（不需要書櫃）。",
        "마법 부여대의 세 번째 선택지를 언제나 최고 레벨에서 청금석과 액체 경험치로 행하는 전동 기계(책장은 필요 없음).",
        "La tercera opción de una mesa de encantamientos con energía, pagada con lapislázuli y Experiencia líquida, siempre al nivel máximo de la mesa (sin librerías).",
        "Третий вариант чародейского стола на энергии, за лазурит и жидкий опыт, всегда на высшем уровне стола (книжные полки не нужны).",
        "A terceira opção de uma mesa de encantamentos com energia, paga com lápis-lazúli e Experiência Líquida, sempre no nível máximo da mesa (sem estantes).",
    ),
    "nooktech.configuration.feeder": ("Animal Feeder", "給餌機", "喂食器", "餵食器", "가축 급이기", "Comedero", "Кормушка", "Comedouro"),
    "nooktech.configuration.feeder.tooltip": (
        "A trough that feeds the grown animals round it in pairs so they breed, as a player would. It needs no power.",
        "周りの大人の動物に、プレイヤーと同じように2匹ずつ餌をあげて繁殖させる餌桶。電力は使いません。",
        "像玩家一样给周围的成年动物成对喂食、让它们繁殖的饲料槽。不需要电力。",
        "像玩家一樣給周圍的成年動物成對餵食、讓牠們繁殖的飼料槽。不需要電力。",
        "플레이어처럼 주변의 다 자란 동물에게 두 마리씩 먹이를 주어 번식시키는 여물통. 전력은 필요 없습니다.",
        "Un Comedero que da de comer de dos en dos a los animales adultos de alrededor para que críen, como un jugador. No usa energía.",
        "Кормушка, которая кормит взрослых животных вокруг парами, как игрок, чтобы они размножались. Энергия не нужна.",
        "Um cocho que alimenta em pares os animais adultos ao redor para procriarem, como um jogador. Não usa energia."),
    "nooktech.configuration.wireDrawer": ("Wire Drawer", "伸線機", "拉丝机", "拉絲機", "신선기", "Trefiladora", "Волочильный станок", "Trefiladora"),
    "nooktech.configuration.wireDrawer.tooltip": (
        "The Wire Drawer, and the Copper Wire and Iron Wire it draws. Off, Wire Coils and Wire Ropes are made from ingots by hand.",
        "伸線機と、それで作る銅線・鉄線。オフにすると、電線とワイヤーロープはインゴットから手で作れます。",
        "拉丝机及其拉制的铜线和铁丝。关闭后，电线卷和钢丝绳改为用锭手工合成。",
        "拉絲機及其拉製的銅線和鐵絲。關閉後，電線捲和鋼索改為用錠手工合成。",
        "신선기와 그것으로 뽑는 구리선·철사. 끄면 전선 묶음과 와이어 로프를 주괴로 직접 만듭니다.",
        "La Trefiladora y el Alambre de cobre y de hierro que estira. Apagada, los Rollos de cable y los Cables de acero se hacen a mano con lingotes.",
        "Волочильный станок и медная и железная проволока, которую он тянет. Если выключено, мотки провода и стальные тросы делаются вручную из слитков.",
        "A Trefiladora e o Fio de Cobre e o Arame de Ferro que ela estira. Desligada, os Rolos de Fio e os Cabos de Aço são feitos à mão com lingotes."),
    "nooktech.configuration.pumpkinCarver": (
        "Pumpkin Carver",
        "カボチャくり抜き機",
        "南瓜雕刻机",
        "南瓜雕刻機",
        "호박 조각기",
        "Talladora de calabazas",
        "Резчик тыкв",
        "Escultor de Abóboras",
    ),
    "nooktech.configuration.pumpkinCarver.tooltip": (
        "The Pumpkin Carver: carves pumpkins on a little power, a Carved Pumpkin and five seeds out of the bottom of each.",
        "カボチャくり抜き機：少しの電力でカボチャをくり抜き、くり抜かれたカボチャと種5個を下から出します。",
        "南瓜雕刻机：用少量电力雕刻南瓜，每个南瓜从底部出一个雕刻过的南瓜和五颗种子。",
        "南瓜雕刻機：用少量電力雕刻南瓜，每個南瓜從底部出一個雕刻過的南瓜和五顆種子。",
        "호박 조각기: 적은 전력으로 호박을 조각해, 호박마다 조각된 호박과 씨앗 5개를 아래로 내보냅니다.",
        "La Talladora de calabazas: talla calabazas con poca energía y saca por abajo, de cada una, una calabaza tallada y cinco semillas.",
        "Резчик тыкв: вырезает тыквы на малой мощности и выдаёт снизу из каждой вырезанную тыкву и пять семян.",
        "O Escultor de Abóboras: esculpe abóboras com pouca energia e solta por baixo, de cada uma, uma abóbora esculpida e cinco sementes.",
    ),
    "nooktech.configuration.autoCrafter": ("Auto Crafter", "電動作業台", "自动工作台", "自動工作台", "자동 제작대", "Mesa de trabajo automática",
                                           "Автоматический верстак", "Bancada Elétrica"),
    "nooktech.configuration.autoCrafter.tooltip": (
        "A crafting table on power: it crafts the pattern set in its screen from its stock, by the game's own crafting recipes.",
        "電力で動く作業台。画面で決めたパターンを、在庫からバニラのクラフトレシピで作ります。",
        "靠电力运转的工作台：按原版合成配方，用库存合成界面里设定的图样。",
        "靠電力運轉的工作台：按原版合成配方，用庫存合成介面裡設定的圖樣。",
        "전력으로 움직이는 제작대. 화면에서 정한 패턴을 재고로 바닐라 제작 레시피대로 만듭니다.",
        "Una mesa de trabajo con energía: fabrica con su almacén el patrón fijado en su pantalla, por las recetas de fabricación del juego.",
        "Верстак на энергии: по обычным рецептам крафта делает из своего запаса узор, заданный на его экране.",
        "Uma bancada de trabalho com energia: faz com seu estoque o padrão definido na tela, pelas receitas de fabricação do jogo."),
    "nooktech.configuration.conveyor": ("Conveyor Belt", "ベルトコンベア", "传送带", "輸送帶", "컨베이어 벨트", "Cinta transportadora", "Конвейерная лента",
                                        "Esteira Transportadora"),
    "nooktech.configuration.conveyor.tooltip": (
        "The Conveyor Belt and the Loading Arm: belts a Nookworks Motor runs, carrying items, animals and players, and the arm that feeds a machine standing on one.",
        "ベルトコンベアとローディングアーム：Nookworksのモーターで動き、アイテムや動物、プレイヤーを運ぶベルトと、その上の機械に物を入れるアーム。",
        "传送带和装料机械臂：由 Nookworks 电动机带动、运送物品、动物和玩家的传送带，以及给立在上面的机器装料的机械臂。",
        "輸送帶和裝料機械臂：由 Nookworks 馬達帶動、運送物品、動物和玩家的輸送帶，以及給立在上面的機器裝料的機械臂。",
        "컨베이어 벨트와 로딩 암: Nookworks 모터로 움직이며 아이템, 동물, 플레이어를 나르는 벨트와, 그 위에 선 기계에 물건을 넣는 암.",
        "La Cinta transportadora y el Brazo cargador: cintas que mueve un Motor de Nookworks y que llevan objetos, animales y jugadores, y el brazo que alimenta a una máquina puesta sobre una.",
        "Конвейерная лента и загрузочная рука: ленты, которые крутит мотор Nookworks, перевозящие предметы, животных и игроков, и рука, загружающая машину, что стоит на ленте.",
        "A Esteira Transportadora e o Braço Carregador: esteiras que um Motor de Nookworks move, levando itens, animais e jogadores, e o braço que abastece uma máquina posta sobre uma delas.",
    ),
    "nooktech.configuration.wiring": ("Utility Poles and Wires", "電柱と電線", "电线杆与电线", "電線桿與電線", "전신주와 전선", "Postes y cables",
                                      "Опоры и провода", "Postes e fios"),
    "nooktech.configuration.wiring.tooltip": (
        "Utility Poles and Wire Coils: power carried along wires from pole to pole.",
        "電線で電柱から電柱へ電力を送る仕組み。",
        "电线杆和电线卷：沿电线在电线杆之间输电。",
        "電線桿和電線捲：沿電線在電線桿之間輸電。",
        "전신주와 전선 묶음. 전선으로 전신주에서 전신주로 전력을 보냅니다.",
        "Postes eléctricos y Rollos de cable: energía llevada por cables de poste en poste.",
        "Опоры ЛЭП и мотки провода: энергия по проводам от опоры к опоре.",
        "Postes Elétricos e Rolos de Fio: energia levada por fios de poste em poste."),
    "nooktech.configuration.zipline": ("Zipline", "ジップライン", "滑索", "滑索", "집라인", "Tirolina", "Зиплайн", "Tirolesa"),
    "nooktech.configuration.zipline.tooltip": (
        "Zipline Anchors, the wire rope strung between them and the handle to ride it down.",
        "ジップラインアンカーと、その間に張るワイヤーロープ、滑り降りるためのハンドル。",
        "滑索锚柱、架在其间的钢丝绳，以及滑下用的把手。",
        "滑索錨柱、架在其間的鋼索，以及滑下用的握把。",
        "집라인 앵커와 그 사이에 거는 와이어 로프, 타고 내려갈 손잡이.",
        "Anclajes de tirolina, el cable tendido entre ellos y el asa para bajar por él.",
        "Анкеры зиплайна, натянутый между ними трос и ручка, чтобы по нему скатиться.",
        "Âncoras de Tirolesa, o cabo esticado entre elas e a alça para descer por ele."),
    "nooktech.configuration.batteries": ("Batteries", "蓄電池", "蓄电池", "蓄電池", "축전지", "Baterías", "Аккумуляторы", "Baterias"),
    "nooktech.configuration.batteries.tooltip": (
        "The Battery and the Large Battery: a billion and two billion FE, kept when broken.",
        "蓄電池と大型蓄電池。10億FEと20億FEをためられ、壊しても電力は残ります。",
        "蓄电池和大型蓄电池：可储存 10 亿与 20 亿 FE，拆下后电量保留。",
        "蓄電池和大型蓄電池：可儲存 10 億與 20 億 FE，拆下後電量保留。",
        "축전지와 대형 축전지. 10억과 20억 FE를 저장하며, 부숴도 충전량이 남습니다.",
        "La Batería y la Batería grande: mil millones y dos mil millones de FE, que conservan al romperlas.",
        "Аккумулятор и большой аккумулятор: миллиард и два миллиарда FE, заряд сохраняется при снятии.",
        "A Bateria e a Bateria Grande: um bilhão e dois bilhões de FE, mantidos ao quebrá-las."),
    # ---- JEI's pages
    "jei.nooktech.upgrades": ("Machine Upgrades", "機械の強化", "机器强化", "機器強化", "기계 강화", "Mejoras de máquinas", "Улучшения машин",
                              "Melhorias de máquinas"),
    "jei.nooktech.upgrade.life": ("Lasts %s electrolyses", "寿命 %s 回", "寿命 %s 次", "壽命 %s 次", "수명 %s회", "Dura %s electrólisis",
                                  "Ресурс, электролизов: %s", "Dura %s eletrólises"),
    "jei.nooktech.upgrade.power": ("A power setting on its screen, in %s steps", "画面に%s段階の出力設定", "界面上有 %s 档功率设定",
                                   "介面上有 %s 檔功率設定", "화면에 %s단계 출력 설정", "Un ajuste de potencia en su pantalla, de %s pasos",
                                   "Настройка мощности на экране, %s ступеней", "Um ajuste de potência na tela, em %s passos"),
    "jei.nooktech.upgrade.power.range": ("Up to pace x%s at power x%s", "最大で速さ ×%s・電力 ×%s", "最高速度 ×%s，耗电 ×%s", "最高速度 ×%s，耗電 ×%s",
                                         "최대 속도 ×%s, 전력 ×%s", "Hasta ritmo x%s con energía x%s", "До скорости ×%s при энергии ×%s",
                                         "Até ritmo x%s com energia x%s"),
    # ---- JEI's information pages
    "jei.nooktech.info.short_range_magnet_chest": (
        "A Magnet Chest that pulls in only what lies within a block of it - the 3×3×3 round it - so it takes what a machine beside it puts out, a Desulfurizer's Sulfur Dust out of its flue, without emptying the ground round it. Twenty-seven slots, emptied by hoppers and Long Hoppers as any chest. What has just been dropped it leaves a moment, as Nookworks' Magnet Chest does.",
        "まわり1ブロック以内（自分を囲む3×3×3の範囲）に落ちているものだけを吸い込むマグネットチェストです。となりの機械が出したもの（脱硫装置が煙突から出す硫黄の粉など）は拾い、周りの地面に落ちているものまで吸い込むことはありません。27スロットで、普通のチェストと同じようにホッパーやロングホッパーで取り出せます。落ちたばかりのものは、Nookworksのマグネットチェストと同じく少し待ってから吸います。",
        "只吸取周围一格内（以它为中心的 3×3×3 范围）掉落物品的磁力箱子。它能收下旁边机器吐出的东西——比如脱硫装置从烟囱吐出的硫黄粉——而不会把周围地上的东西都吸走。27 个槽位，和普通箱子一样可以用漏斗或长漏斗取出。刚掉落的东西会稍等片刻再吸，和 Nookworks 的磁力箱子一样。",
        "只吸取周圍一格內（以它為中心的 3×3×3 範圍）掉落物品的磁力箱。它能收下旁邊機器吐出的東西——例如脫硫裝置從煙囪吐出的硫磺粉——而不會把周圍地上的東西都吸走。27 個欄位，和普通儲物箱一樣可以用漏斗或長漏斗取出。剛掉落的東西會稍等片刻再吸，和 Nookworks 的磁力箱一樣。",
        "주변 1블록 안(자신을 중심으로 한 3×3×3 범위)에 떨어진 것만 빨아들이는 자석 상자입니다. 옆 기계가 내놓은 것(탈황 장치가 굴뚝으로 내보내는 유황 가루 등)은 받아들이지만, 주변 땅에 떨어진 것까지 빨아들이지는 않습니다. 27칸이며, 보통 상자처럼 호퍼나 롱 호퍼로 꺼낼 수 있습니다. 막 떨어진 것은 Nookworks의 자석 상자처럼 잠시 기다렸다가 빨아들입니다.",
        "Un Cofre imantado que solo atrae lo que hay en el suelo a un bloque de él (el cubo de 3×3×3 a su alrededor): recoge lo que suelta la máquina de al lado - el Polvo de azufre que un Desulfurador echa por su chimenea - sin vaciar el suelo de alrededor. Veintisiete casillas; lo vacían tolvas y Tolvas largas como a cualquier cofre. Lo recién soltado lo deja un momento, como el Cofre imantado de Nookworks.",
        "Магнитный сундук, который притягивает только то, что лежит в пределах блока от него (куб 3×3×3 вокруг): он забирает то, что выдаёт соседняя машина, — серная пыль из трубы десульфуратора, например, — не опустошая землю вокруг. Двадцать семь ячеек; его опустошают воронки и длинные воронки, как любой сундук. Только что выпавшее он оставляет на миг, как магнитный сундук Nookworks.",
        "Um baú magnético que só puxa o que está a até um bloco dele (o cubo de 3×3×3 ao redor): recolhe o que a máquina ao lado solta - o pó de enxofre que um dessulfurizador solta pela chaminé - sem esvaziar o chão em volta. Vinte e sete espaços; esvaziado por um funil ou um Funil Longo como qualquer baú. O que acabou de cair ele deixa por um instante, como o Baú Magnético de Nookworks.",
    ),
    "jei.nooktech.info.long_hopper": (
        "A Long Hopper carries items far, unseen, through its pipes: an intake takes them in, pipes lead them on, and outlets hand them into the blocks they face. It is one item: set down, it is a pipe; use Nookworks' Wrench on it to make it an intake, again for an outlet, again for a pipe (what an intake held is given back). Sneak-use the Wrench on a pipe to close the side you point at, on an outlet to turn it. Lay pipes from an intake to as many outlets as you like; pipes branch and join. It carries, it does not choose: set Nookworks' sorters into the line to share things out.",
        "ロングホッパーはアイテムを管の中で見えないまま遠くへ運びます。吸入口が取り込み、管が運び、排出口が向いている先のブロックに渡します。アイテムは1種類だけで、置くと管になり、レンチを使うと吸入口に、もう一度で排出口に、さらにもう一度で管に戻ります（吸入口の中身は手元に戻ります）。スニークしてレンチを使うと、管なら指した面を閉じ、排出口なら向きを変えます。1つの吸入口から好きなだけ排出口へ管をつなげられ、管は分岐も合流もできます。運ぶだけで選びはしないので、仕分けにはNookworksのソーターを途中に挟んでください。",
        "长漏斗通过管道把物品看不见地运到远处：吸入口收进物品，管道一路输送，排出口把物品交给它所朝向的方块。它只有一种物品：放下是管道，用 Nookworks 的扳手使用一次变为吸入口，再一次变为排出口，再一次变回管道（吸入口里的东西会还给你）。潜行时使用扳手：对管道会关闭所指的一侧，对排出口会转向。一个吸入口可以连到任意多个排出口，管道可以分叉也可以汇合。它只负责运输、不做挑选：要分配物品，请在线路中接入 Nookworks 的分拣器。",
        "長漏斗透過管道把物品看不見地運到遠處：吸入口收進物品，管道一路輸送，排出口把物品交給它所朝向的方塊。它只有一種物品：放下是管道，用 Nookworks 的扳手使用一次變為吸入口，再一次變為排出口，再一次變回管道（吸入口裡的東西會還給你）。潛行時使用扳手：對管道會關閉所指的一側，對排出口會轉向。一個吸入口可以連到任意多個排出口，管道可以分岔也可以匯合。它只負責運輸、不做挑選：要分配物品，請在線路中接入 Nookworks 的分類器。",
        "롱 호퍼는 관 속으로 아이템을 보이지 않게 멀리 나릅니다. 흡입구가 받아들이고, 관이 옮기고, 배출구가 향한 블록에 넘겨줍니다. 아이템은 하나뿐이라, 놓으면 관이 되고 렌치를 쓰면 흡입구로, 한 번 더 쓰면 배출구로, 또 한 번 쓰면 관으로 돌아갑니다(흡입구 안의 것은 돌려받습니다). 웅크려 렌치를 쓰면 관은 가리킨 면을 닫고, 배출구는 방향을 바꿉니다. 흡입구 하나에서 원하는 만큼 배출구로 관을 이을 수 있고, 관은 갈라지고 합쳐질 수 있습니다. 나르기만 할 뿐 고르지는 않으니, 나누려면 Nookworks의 분류기를 중간에 끼우세요.",
        "La Tolva larga lleva objetos lejos, sin que se vean, por sus tubos: una toma los recoge, los tubos los conducen y las salidas los entregan al bloque al que miran. Es un solo objeto: colocada es un tubo; úsale la Llave inglesa de Nookworks para hacerla toma, otra vez para salida y otra para tubo (lo que tenía la toma se te devuelve). Agachado, la llave cierra el lado de un tubo al que apuntas o gira una salida. Tiende tubos de una toma a tantas salidas como quieras; se ramifican y se unen. Transporta, no elige: para repartir, intercala los clasificadores de Nookworks en la línea.",
        "Длинная воронка незаметно переносит предметы далеко по своим трубам: приёмник забирает, трубы ведут, выходы отдают предметы в блок, на который смотрят. Это один предмет: поставленный, он становится трубой; гаечный ключ Nookworks делает его приёмником, ещё раз — выходом, ещё раз — снова трубой (содержимое приёмника возвращается вам). Крадучись, ключ закрывает сторону трубы, на которую вы указываете, или поворачивает выход. От одного приёмника можно вести трубы к любому числу выходов; трубы ветвятся и сходятся. Она только переносит, не выбирает: чтобы распределять, вставьте в линию сортировщики Nookworks.",
        "O Funil Longo leva itens para longe, sem que se vejam, pelos seus tubos: uma entrada os recolhe, os tubos os conduzem e as saídas os entregam ao bloco para o qual estão viradas. É um só item: colocado, é um tubo; use a Chave Inglesa do Nookworks nele para torná-lo entrada, de novo para saída e de novo para tubo (o que a entrada tinha volta para você). Agachado, a chave fecha o lado do tubo para o qual você aponta ou gira uma saída. Ligue tubos de uma entrada a quantas saídas quiser; eles se ramificam e se juntam. Ele transporta, não escolhe: para dividir, coloque os classificadores do Nookworks na linha.",
    ),
    "jei.nooktech.info.long_hopper_intake": (
        "Takes items from the container or machine above it and from any side as a hopper does, and picks up items lying on it. Without a gear it sends at a hopper's pace; a speed gear in its fitting sends faster, then several at once. Redstone can stop it.",
        "上のチェストや機械から、またホッパーと同じくどの面からもアイテムを受け取り、上に落ちているアイテムも拾います。ギアなしではホッパーと同じ速さで送り、加速ギアを入れると速く、さらにまとめて送ります。レッドストーンで止められます。",
        "像漏斗一样从上方的容器或机器、以及任何一面接收物品，也会拾起落在上面的物品。没有齿轮时按漏斗的速度发送；装上加速齿轮会更快，再往上会一次发送多个。可用红石停止。",
        "像漏斗一樣從上方的容器或機器、以及任何一面接收物品，也會拾起落在上面的物品。沒有齒輪時按漏斗的速度傳送；裝上加速齒輪會更快，再往上會一次傳送多個。可用紅石停止。",
        "호퍼처럼 위의 상자나 기계, 그리고 어느 면에서든 아이템을 받고, 위에 떨어진 아이템도 줍습니다. 기어가 없으면 호퍼 속도로 보내고, 가속 기어를 넣으면 더 빠르게, 나아가 여러 개씩 보냅니다. 레드스톤으로 멈출 수 있습니다.",
        "Toma objetos del contenedor o máquina de encima y de cualquier lado, como una tolva, y recoge los objetos que caen sobre ella. Sin engranaje envía al ritmo de una tolva; con un engranaje acelerador envía más rápido, luego varios a la vez. La redstone puede detenerla.",
        "Берёт предметы из контейнера или машины сверху и с любой стороны, как воронка, и подбирает лежащие на нём предметы. Без шестерни отправляет с темпом воронки; с ускоряющей шестернёй — быстрее, затем по несколько штук. Редстоун может его остановить.",
        "Recebe itens do recipiente ou máquina acima e de qualquer lado, como um funil, e apanha itens caídos sobre ela. Sem engrenagem envia no ritmo de um funil; com uma engrenagem aceleradora envia mais rápido, depois vários de uma vez. A redstone pode pará-la.",
    ),
    "jei.nooktech.info.long_hopper_outlet": (
        "An outlet hands what reaches it into the block its spout faces. A pipe's end or a pipe beside an intake made an outlet with the Wrench points away from the line, into a chest or a machine beside it if there is one; sneak-use the Wrench to turn it. With nothing before it that takes items, it sets them down on open floor or a Conveyor Belt there, until a few stacks lie piled. Its priority (-5 to +5) sets the order: outlets of a higher priority are filled first, a full one is passed over, and those of one priority take turns. Stopped by redstone it is passed over, so a signal can switch where things go. Its screen and Jade say what keeps items from it.",
        "排出口は、届いたアイテムを口の向いた先のブロックに渡します。管の端や吸入口の横の管をレンチで排出口にすると、管の外向き（隣にチェストや機械があればそちら向き）になり、スニークしてレンチを使うと向きを変えられます。前にアイテムを受け取るものがなくても、空いた床やベルトコンベアがあればそこにアイテムを置きます（数スタックたまると止まります）。優先度（-5〜+5）で順番が決まり、大きい出口から先に入れ、満杯の出口は飛ばし、同じ優先度どうしは順番に配ります。レッドストーンで止めた出口は飛ばされるので、信号で行き先を切り替えられます。入らないときは、その理由が画面とJadeに出ます。",
        "排出口把送达的物品交给出口朝向的方块。用扳手把管道末端或吸入口旁的管道改为排出口时，会背向线路朝外（旁边有箱子或机器则朝向它）；潜行时用扳手可转向。前方没有接收物品的方块时，如有空地面或传送带，就把物品放在那里，堆积几组后停止。优先级（-5 至 +5）决定顺序：优先级高的出口先装入，已满的跳过，同优先级轮流分配。被红石停止的出口会被跳过，所以可以用信号切换去向。收不了物品时，界面和 Jade 会显示原因。",
        "排出口把送達的物品交給出口朝向的方塊。用扳手把管道末端或吸入口旁的管道改為排出口時，會背向線路朝外（旁邊有儲物箱或機器則朝向它）；潛行時用扳手可轉向。前方沒有接收物品的方塊時，如有空地面或輸送帶，就把物品放在那裡，堆積幾組後停止。優先級（-5 至 +5）決定順序：優先級高的出口先裝入，已滿的跳過，同優先級輪流分配。被紅石停止的出口會被跳過，所以可以用訊號切換去向。收不了物品時，介面和 Jade 會顯示原因。",
        "배출구는 도착한 아이템을 주둥이가 향한 블록에 넘겨줍니다. 관 끝이나 흡입구 옆의 관을 렌치로 배출구로 바꾸면 관 바깥(옆에 상자나 기계가 있으면 그쪽)을 향하고, 웅크려 렌치를 쓰면 방향을 바꿀 수 있습니다. 앞에 아이템을 받는 것이 없어도 빈 바닥이나 컨베이어 벨트가 있으면 그곳에 내려놓습니다(몇 묶음 쌓이면 멈춥니다). 우선순위(-5~+5)로 순서가 정해져, 높은 출구부터 넣고, 가득 찬 출구는 건너뛰며, 같은 우선순위끼리는 차례로 나눕니다. 레드스톤으로 멈춘 출구는 건너뛰므로 신호로 행선지를 바꿀 수 있습니다. 받지 못할 때는 그 이유가 화면과 Jade에 나옵니다.",
        "Una salida entrega lo que le llega al bloque al que apunta su boca. El extremo de un tubo, o un tubo junto a una toma, convertido en salida con la Llave inglesa apunta lejos de la línea, hacia un cofre o una máquina contigua si la hay; agachado, la llave la gira. Si delante nada recibe objetos, los deja en el suelo libre o en una Cinta transportadora, hasta que se amontonan unas pilas. Su prioridad (-5 a +5) fija el orden: las salidas de mayor prioridad se llenan antes, una llena se salta y las de igual prioridad se turnan. Detenida por redstone se salta, así que una señal puede cambiar a dónde va todo. Su pantalla y Jade dicen qué le impide recibir objetos.",
        "Выход отдаёт пришедшее в блок, куда смотрит его раструб. Конец трубы или труба у приёмника, превращённые гаечным ключом в выход, смотрят от линии — в соседний сундук или машину, если они есть; крадучись, ключ его поворачивает. Если спереди ничто не принимает предметы, он выкладывает их на свободный пол или конвейерную ленту, пока не скопится несколько стаков. Приоритет (от -5 до +5) задаёт порядок: выходы с большим приоритетом заполняются первыми, полные пропускаются, равные чередуются. Остановленный редстоуном выход пропускается, так что сигналом можно переключать направление. Его экран и Jade показывают, что мешает ему принимать предметы.",
        "Uma saída entrega o que chega ao bloco para onde aponta sua boca. A ponta de um tubo, ou um tubo junto a uma entrada, tornada saída com a Chave Inglesa aponta para longe da linha, para um baú ou uma máquina ao lado se houver; agachado, a chave a gira. Se nada à frente recebe itens, ela os deixa no chão livre ou numa Esteira Transportadora, até se amontoarem algumas pilhas. A prioridade (-5 a +5) define a ordem: saídas de maior prioridade são enchidas primeiro, uma cheia é pulada e as de mesma prioridade se revezam. Parada por redstone ela é pulada, então um sinal pode mudar para onde as coisas vão. Sua tela e o Jade dizem o que a impede de receber itens.",
    ),
    "jei.nooktech.info.electric_sifter": (
        "Sifts as Nookworks' Sifter does, with the same tables and Brass Mesh, but on power and four times as fast, through the mesh too. A speed gear makes it faster again at more power. What it sifts goes into the container below; with none there it drops it below (on top, if a block is under it).",
        "Nookworksのふるい機と同じ表・真鍮の細目メッシュでふるいますが、電力で4倍の速さで動き、メッシュを付けても遅くなりません。加速ギアを入れると電力を多く使ってさらに速くなります。ふるった物は下の容器に入り、なければ下に落とします（下がふさがっていれば上に）。",
        "和 Nookworks 的筛分机一样按相同的掉落表和黄铜细筛网筛分，但靠电力运转，速度是它的四倍，装上筛网也不会变慢。装上加速齿轮会更快，耗电也更多。筛出的东西进入下方的容器；没有容器时掉在下方（下方被方块挡住时掉在上面）。",
        "和 Nookworks 的篩分機一樣按相同的掉落表和黃銅細篩網篩分，但靠電力運轉，速度是它的四倍，裝上篩網也不會變慢。裝上加速齒輪會更快，耗電也更多。篩出的東西進入下方的容器；沒有容器時掉在下方（下方被方塊擋住時掉在上面）。",
        "Nookworks의 체질기와 같은 표와 황동 체망으로 체질하지만, 전력으로 네 배 빠르게 움직이고 체망을 달아도 느려지지 않습니다. 가속 기어를 넣으면 전력을 더 써서 더 빨라집니다. 체질한 것은 아래 상자로 들어가고, 없으면 아래로 떨어뜨립니다(아래가 막혀 있으면 위로).",
        "Tamiza como el Tamiz de Nookworks, con las mismas tablas y la Malla de latón, pero con energía y cuatro veces más rápido, también con la malla. Un engranaje acelerador lo hace aún más rápido a más energía. Lo tamizado va al contenedor de abajo; si no hay ninguno, lo suelta por debajo (o encima, si hay un bloque debajo).",
        "Просеивает как сито Nookworks — по тем же таблицам и с латунной сеткой, — но от энергии и вчетверо быстрее, с сеткой тоже. Ускоряющая шестерня делает его ещё быстрее при большем расходе. Просеянное уходит в контейнер снизу; если его нет, выпадает вниз (или сверху, если снизу блок).",
        "Peneira como a Peneira de Nookworks, com as mesmas tabelas e a Malha de Latão, mas com energia e quatro vezes mais rápida, também com a malha. Uma engrenagem aceleradora a deixa ainda mais rápida com mais energia. O que ela peneira vai para o recipiente abaixo; sem nenhum ali, ela o solta abaixo de si (ou em cima, se houver um bloco embaixo).",
    ),
    "jei.nooktech.info.fishing_machine": (
        "Set it down at the water's edge from the shore: it faces you, as every machine does, its back to the water. Put a fishing rod in it and the rod stands at its back, leaning out over the water: it fishes on power as a player does, by vanilla's own tables and at a player's pace. It needs still water three by three right behind it - from the block at its back, three out - at its level or one below, with air over the middle, where its line goes in. Treasure comes only from open water, as with a rod. The rod's Luck of the Sea and Lure count, and it wears a point a catch. The catch goes into the container below; with none there it drops it below (on top, if a block is under it). The experience a catch gives is kept as Liquid Experience, up to a bucket (50 points): an Experience Pipe draws it off, and what no longer fits comes out on top as experience orbs.",
        "岸から水辺に置くと、ほかの機械と同じく正面がこちらを向き、背面が水に向きます。釣竿を入れると竿が背面に立って水の上へ張り出し、電力でプレイヤーと同じように釣りをします（釣れる物も速さもバニラの釣りと同じ）。背面のすぐ後ろから3×3の静かな水（同じ高さか1つ下）と、真ん中の水面の上の空間が必要で、糸はその真ん中に入ります。お宝は竿と同じく開けた水域でだけ釣れます。竿の宝釣り・入れ食いが効き、1回釣るごとに竿が1消耗します。釣れた物は下の容器に入り、なければ下に落とします（下がふさがっていれば上に）。釣りで得られる経験値は液体経験値としてバケツ1杯分（50ポイント）までたまり、経験値パイプで取り出せます。入りきらない分は、上に経験値オーブとなって出てきます。",
        "从岸边把它放在水边：它像其他机器一样正面朝向你，背面朝向水面。装上钓鱼竿后，鱼竿立在背面、伸到水面上方，它就会靠电力像玩家一样钓鱼（钓获和速度都与原版相同）。背面紧后方需要 3×3 的静水（从背后第一格起向外三格，同一高度或低一格），中间的水面上方要是空气，鱼线就落在中间。宝藏和鱼竿一样只在开阔水域才能钓到。鱼竿的海之眷顾和饵钓有效，每钓一次鱼竿损耗 1 点。钓获进入下方的容器；没有容器时掉在下方（下方被方块挡住时掉在上面）。钓鱼得到的经验以液态经验的形式储存，最多一桶（50点）：可以用经验管道抽走；放不下的部分会以经验球的形式从顶部冒出来。",
        "從岸邊把它放在水邊：它像其他機器一樣正面朝向你，背面朝向水面。裝上釣竿後，釣竿立在背面、伸到水面上方，它就會靠電力像玩家一樣釣魚（釣獲和速度都與原版相同）。背面緊後方需要 3×3 的靜水（從背後第一格起向外三格，同一高度或低一格），中間的水面上方要是空氣，釣線就落在中間。寶藏和釣竿一樣只在開闊水域才能釣到。釣竿的海洋的祝福和魚餌有效，每釣一次釣竿損耗 1 點。釣獲進入下方的容器；沒有容器時掉在下方（下方被方塊擋住時掉在上面）。釣魚得到的經驗以液態經驗的形式儲存，最多一桶（50 點）：可以用經驗管道抽走；放不下的部分會以經驗球的形式從頂部冒出來。",
        "물가에서 놓으면 다른 기계처럼 정면이 나를 향하고 뒷면이 물을 향합니다. 낚싯대를 넣으면 낚싯대가 뒷면에 서서 물 위로 뻗고, 전력으로 플레이어처럼 낚시합니다(낚이는 것도 속도도 바닐라 낚시와 같음). 뒷면 바로 뒤부터 3×3의 고인 물(같은 높이나 한 칸 아래)과 가운데 수면 위의 빈 공간이 필요하며, 낚싯줄은 그 가운데에 들어갑니다. 보물은 낚싯대처럼 트인 물에서만 낚입니다. 낚싯대의 바다의 행운과 미끼가 적용되고, 한 번 낚을 때마다 낚싯대가 1 닳습니다. 낚은 것은 아래 상자에 들어가고, 없으면 아래로 떨어뜨립니다(아래가 막혀 있으면 위로). 낚시로 얻는 경험치는 액체 경험치로 양동이 하나(50점)까지 저장되고 경험치 파이프로 빼낼 수 있습니다. 더 들어가지 않는 만큼은 위로 경험 구슬이 되어 나옵니다.",
        "Colócala en la orilla desde tierra: como toda máquina, queda de frente a ti y de espaldas al agua. Mete una caña de pescar y la caña se alza en su parte trasera, sobre el agua: pesca con energía como un jugador, con las tablas de pesca normales y a su mismo ritmo. Necesita agua quieta de tres por tres justo detrás - desde el bloque a su espalda, tres hacia fuera -, a su altura o una más abajo, con aire sobre el centro, donde cae su sedal. Los tesoros solo salen en aguas abiertas, como con la caña. Cuentan Suerte marina y Atracción de la caña, que se gasta un punto por captura. Lo pescado va al contenedor de abajo; si no hay ninguno, lo suelta por debajo (o encima, si hay un bloque debajo). La experiencia de cada captura se guarda como Experiencia líquida, hasta un cubo (50 puntos): una Tubería de experiencia la extrae, y lo que ya no cabe sale por arriba en forma de orbes de experiencia.",
        "Поставьте её у кромки воды, стоя на берегу: как любая машина, она встанет лицом к вам и задней стороной к воде. Вставьте удочку, и она встанет сзади, протянувшись над водой: машина рыбачит на энергии, как игрок, по обычным таблицам рыбалки и с той же скоростью. Нужна стоячая вода три на три прямо позади — от блока у её задней стороны на три вглубь — на её высоте или на блок ниже, с воздухом над серединой: туда уходит леска. Сокровища ловятся только в открытой воде, как удочкой. Везучий рыбак и Приманка удочки учитываются, удочка изнашивается на единицу за улов. Улов уходит в контейнер снизу; если его нет, выпадает вниз (или сверху, если снизу блок). Опыт за улов сохраняется в виде жидкого опыта, до ведра (50 единиц): его отводит труба опыта, а то, что больше не помещается, выходит сверху сферами опыта.",
        "Coloque-a na beira da água a partir da margem: como toda máquina, ela fica de frente para você e de costas para a água. Ponha uma vara de pesca e a vara fica de pé atrás dela, sobre a água: ela pesca com energia como um jogador, pelas tabelas normais de pesca e no mesmo ritmo. Precisa de água parada três por três logo atrás dela - do bloco às suas costas, três para fora -, na mesma altura ou um abaixo, com ar sobre o meio, onde a linha cai. Tesouros só saem em águas abertas, como com a vara. Sorte do Mar e Isca da vara contam, e ela se desgasta um ponto por captura. O pescado vai para o recipiente abaixo; sem nenhum ali, ela o solta abaixo de si (ou em cima, se houver um bloco embaixo). A experiência de cada captura é guardada como Experiência Líquida, até um balde (50 pontos): um Cano de Experiência a retira, e o que não couber mais sai por cima como esferas de experiência.",
    ),
    "jei.nooktech.info.battery": (
        "Stores power: a billion FE in the Battery, two billion in the two-high Large Battery. Each face but the front (its gauge) takes power in, gives it out, or neither, and its terminal shows which: sneak-use Nookworks' Wrench on a face to go through the three; use it plainly to turn the battery, its faces' settings with it. Set down, its back gives out and the rest take in. On a Large Battery the back and sides of its upper and lower blocks are set apart. What it gives goes to the machines a cable on an output face reaches, shared as a Generator shares; batteries on one line even out their charge rather than pass it back and forth. A redstone signal can hold what it gives out (its redstone mode); it gives to a machine or Utility Pole set against an output face as well as along a cable. A comparator reads its charge. Two Batteries made into a Large Battery bring their charge with them. Broken by any hand, it keeps its charge, and no explosion breaks it.",
        "電力をためます。蓄電池は10億FE、2ブロックの大型蓄電池は20億FE。正面（メーター）以外の各面は入力・出力・オフのどれかで、端子で分かります。面をNookworksのレンチでスニーク右クリックすると3つが切り替わり、スニークせずに使うと蓄電池が回ります（面の設定も一緒に回ります）。置いたときは背面が出力、ほかが入力です。大型蓄電池の背面と左右は、上下のブロックで別々に設定できます。出力面のケーブルの先の機械へ、発電機と同じように均等に送ります。同じケーブルにつないだ蓄電池どうしは電力を行き来させず、充電量をならします。レッドストーン信号で出力を止められます（レッドストーン設定）。出力面に接した機械や電柱へも直接送ります。コンパレーターで充電量を読めます。蓄電池2つから大型蓄電池を作ると、2つの電力を引き継ぎます。素手でも回収でき、壊しても充電量は残り、爆発でも壊れません。",
        "储存电力：蓄电池 10 亿 FE，两格高的大型蓄电池 20 亿 FE。除正面（电量表）外，每一面可以输入、输出或关闭，端子会显示状态：潜行时用 Nookworks 的扳手右键点击某一面可在三者间切换；不潜行使用则旋转蓄电池，各面的设置随之一起旋转。放置时背面为输出，其余为输入。大型蓄电池的背面和左右两侧，上下两格可以分别设置。输出面上的线缆所连到的机器，会像发电机那样平均分到电力；接在同一条线路上的蓄电池不会互相来回送电，而是使电量趋于均衡。红石信号可以让它停止输出（红石模式）；除了沿线缆送电，它也直接送给贴着输出面的机器或电线杆。红石比较器可以读取电量。用两个蓄电池合成大型蓄电池时，会保留两者的电量。徒手也能拆下，拆下后电量保留，也不会被爆炸摧毁。",
        "儲存電力：蓄電池 10 億 FE，兩格高的大型蓄電池 20 億 FE。除正面（電量表）外，每一面可以輸入、輸出或關閉，端子會顯示狀態：潛行時用 Nookworks 的扳手對某一面按右鍵可在三者間切換；不潛行使用則旋轉蓄電池，各面的設定隨之一起旋轉。放置時背面為輸出，其餘為輸入。大型蓄電池的背面和左右兩側，上下兩格可以分別設定。輸出面上的纜線所連到的機器，會像發電機那樣平均分到電力；接在同一條線路上的蓄電池不會互相來回送電，而是使電量趨於均衡。紅石訊號可以讓它停止輸出（紅石模式）；除了沿纜線送電，它也直接送給貼著輸出面的機器或電線桿。紅石比較器可以讀取電量。用兩個蓄電池合成大型蓄電池時，會保留兩者的電量。徒手也能拆下，拆下後電量保留，也不會被爆炸摧毀。",
        "전력을 저장합니다. 축전지는 10억 FE, 두 칸 높이의 대형 축전지는 20억 FE입니다. 정면(계기판)을 뺀 각 면은 입력·출력·끔 중 하나이며 단자로 알 수 있습니다. 웅크린 채 Nookworks의 렌치로 면을 우클릭하면 세 가지가 바뀌고, 그냥 사용하면 축전지가 돌아갑니다(면 설정도 함께 돕니다). 놓으면 뒷면이 출력, 나머지가 입력입니다. 대형 축전지의 뒷면과 양옆은 위아래 블록을 따로 설정할 수 있습니다. 출력 면의 케이블이 닿는 기계들에 발전기처럼 고르게 나눠 보냅니다. 같은 선에 이어진 축전지끼리는 전력을 주고받으며 오가지 않고 충전량을 고르게 맞춥니다. 레드스톤 신호로 출력을 멈출 수 있습니다(레드스톤 설정). 케이블을 따라서뿐 아니라 출력 면에 맞닿은 기계나 전신주에도 바로 보냅니다. 레드스톤 비교기로 충전량을 읽을 수 있습니다. 축전지 두 개로 대형 축전지를 만들면 둘의 전력이 그대로 옮겨집니다. 맨손으로도 회수되고, 부숴도 충전량이 남으며, 폭발로 부서지지 않습니다.",
        "Guarda energía: mil millones de FE en la Batería, dos mil millones en la Batería grande de dos bloques. Cada cara salvo el frente (su indicador) recibe energía, la entrega o nada, y su terminal muestra cuál: agáchate y usa la Llave inglesa de Nookworks en una cara para pasar por las tres; úsala sin agacharte para girar la Batería, con los ajustes de sus caras. Al colocarla, la trasera entrega y el resto recibe. En la Batería grande, la trasera y los lados del bloque de arriba y del de abajo se ajustan por separado. Lo que entrega va a las máquinas que alcanza un cable en una cara de salida, repartido como reparte un Generador; las Baterías de una misma línea igualan su carga en vez de pasársela de una a otra. Una señal de redstone puede retener lo que entrega (su modo de redstone); entrega a una máquina o un Poste eléctrico pegado a una cara de salida, además de por un cable. Un comparador lee su carga. Dos Baterías hechas una Batería grande le pasan su carga. Se recoge con cualquier mano, conserva la carga y ninguna explosión la rompe.",
        "Хранит энергию: миллиард FE в аккумуляторе, два миллиарда в двухблочном большом. Каждая сторона, кроме передней (шкалы), принимает энергию, отдаёт её или ничего — это видно по клемме: ПКМ крадучись гаечным ключом Nookworks по стороне переключает режим по кругу, а не крадясь ключ поворачивает аккумулятор вместе с настройками сторон. Поставленный, он отдаёт энергию задней стороной и принимает остальными. У большого аккумулятора задняя и боковые стороны верхнего и нижнего блоков настраиваются отдельно. Отданное идёт машинам, до которых доходит кабель у выходной стороны, поровну, как у генератора; аккумуляторы на одной линии выравнивают заряд, а не гоняют его туда-обратно. Сигнал редстоуна может удерживать отдачу (режим редстоуна); энергию он отдаёт не только по кабелю, но и машине или опоре ЛЭП, стоящей вплотную к выходной стороне. Компаратор считывает заряд. Большой аккумулятор, собранный из двух, получает их заряд. Снимается любой рукой, сохраняет заряд, и никакой взрыв его не разрушает.",
        "Armazena energia: um bilhão de FE na Bateria, dois bilhões na Bateria Grande de dois blocos. Cada face, exceto a frente (o medidor), recebe energia, entrega ou nada, e o terminal mostra qual: agachado, use a Chave Inglesa de Nookworks numa face para alternar entre os três; sem agachar, ela gira a bateria, com os ajustes das faces junto. Colocada, a traseira entrega e o resto recebe. Na Bateria Grande, a traseira e os lados do bloco de cima e do de baixo são ajustados à parte. O que ela entrega vai às máquinas que um cabo numa face de saída alcança, dividido como um Gerador divide; baterias na mesma linha igualam a carga em vez de passá-la de uma para a outra. Um sinal de redstone pode segurar o que ela entrega (o modo de redstone); ela entrega a uma máquina ou Poste Elétrico encostado numa face de saída, além de por um cabo. Um comparador lê a carga. Duas Baterias feitas numa Bateria Grande passam a carga para ela. Sai com qualquer mão, mantém a carga e nenhuma explosão a quebra.",
    ),
    "jei.nooktech.info.graphite": (
        "Bake a block of coal in Nookworks' Sealed Retort, sealed from the air: it gives two graphite - or a Pitch, from the Tar Still, gives one, the better way (coked, then graphitized at a white heat, as electrode carbon is made). Graphite is the carbon of the Battery's zinc-air cells, and makes the Graphite Electrode, the Arc Furnace's and the Electrolytic Cell's.",
        "石炭ブロックをNookworksの密閉式レトルト炉で、空気を断って焼くと、黒鉛が2個できます。タール蒸留器のピッチを焼いても1個でき、こちらのほうが効率のよい作り方です（コークスにしてから、白熱するほどの高温で黒鉛に変えます）。蓄電池の亜鉛空気電池の炭素になり、電気アーク炉と電解槽に入れる黒鉛の電極の材料にもなります。",
        "把煤炭块放进 Nookworks 的密封干馏炉隔绝空气烧制，可得到两个石墨；焦油蒸馏器的沥青烧制也可得到一个，这条路更划算（先焦化，再在白热高温下石墨化）。石墨是蓄电池锌空气电池里的碳，也用来制作电弧炉和电解槽用的石墨电极。",
        "把煤炭方塊放進 Nookworks 的密封乾餾爐隔絕空氣燒製，可得到兩個石墨；焦油蒸餾器的瀝青燒製也可得到一個，這條路更划算（先焦化，再在白熱高溫下石墨化）。石墨是蓄電池鋅空氣電池裡的碳，也用來製作電弧爐和電解槽用的石墨電極。",
        "석탄 블록을 Nookworks의 밀폐 레토르트에서 공기를 막고 구우면 흑연 2개가 됩니다. 타르 증류기의 피치를 구워도 1개가 나오며, 이쪽이 더 효율적입니다(코크스로 만든 뒤 백열하는 고온에서 흑연으로 바꿉니다). 축전지의 아연-공기 전지에 들어가는 탄소이며, 전기 아크로와 전해조에 넣는 흑연 전극의 재료이기도 합니다.",
        "Cuece un bloque de carbón en la Retorta de Nookworks, sin aire: da dos de Grafito; una Brea del Alambique da uno, el mejor camino (coquizada y luego grafitizada al rojo blanco). El Grafito es el carbono de las pilas de zinc-aire de la Batería, y sirve para el Electrodo de grafito, el del Horno de arco y de la Celda electrolítica.",
        "Прокалите угольный блок без воздуха в реторте Nookworks: выйдет два графита; пек из перегонного куба даёт один — это выгоднее (его коксуют, а затем графитируют при белом калении). Графит — углерод цинк-воздушных элементов аккумулятора; из него же делают графитовый электрод для дуговой печи и электролизёра.",
        "Asse um bloco de carvão na Retorta de Nookworks, sem ar: ele dá dois grafites; um Piche do Alambique dá um, o caminho melhor (coqueificado e depois grafitizado ao rubro-branco). O grafite é o carbono das células de zinco-ar da Bateria, e faz o eletrodo de grafite, o do Forno a Arco e da Célula Eletrolítica.",
    ),
    "jei.nooktech.info.electrode": (
        "Fits the electrode slot of Nookworks' Electrolytic Cell: the cell works faster at more power. Each electrolysis wears it a little; velarium never wears. The Graphite Electrode also fits the Arc Furnace, losing a point of life with every Steel Ingot; the others do not fit it.",
        "Nookworksの電解槽の電極スロットに入れると、電力を多く使って速く動くようになります。電気分解のたびに少しずつ消耗しますが、ヴェラリウムは消耗しません。黒鉛の電極は電気アーク炉にも入り、鋼鉄インゴット1個ごとに寿命が1減ります（ほかの電極は入りません）。",
        "装进 Nookworks 电解槽的电极槽：电解槽会更快，耗电也更多。每次电解会损耗一点；维拉里姆不会损耗。石墨电极也能装进电弧炉，每炼一块钢锭寿命减 1；其他电极装不进去。",
        "裝進 Nookworks 電解槽的電極槽：電解槽會更快，耗電也更多。每次電解會損耗一點；維拉里姆不會損耗。石墨電極也能裝進電弧爐，每煉一塊鋼錠壽命減 1；其他電極裝不進去。",
        "Nookworks 전해조의 전극 칸에 넣으면 전력을 더 써서 빨라집니다. 전기 분해할 때마다 조금씩 닳지만 벨라리움은 닳지 않습니다. 흑연 전극은 전기 아크로에도 들어가며, 강철 주괴 하나마다 수명이 1 줄어듭니다(다른 전극은 들어가지 않습니다).",
        "Va en la casilla de electrodo de la Celda electrolítica de Nookworks: la celda trabaja más rápido a más energía. Cada electrólisis lo gasta un poco; el de velario no se gasta nunca. El Electrodo de grafito también va en el Horno de arco, que le quita un punto de vida con cada Lingote de acero; los demás no caben en él.",
        "Вставляется в ячейку электрода электролизёра Nookworks: он работает быстрее при большем расходе. Каждый электролиз немного изнашивает электрод; велариевый не изнашивается. Графитовый электрод подходит и к дуговой печи, теряя единицу ресурса на каждый стальной слиток; другие электроды в неё не встают.",
        "Vai no espaço de eletrodo da Célula Eletrolítica de Nookworks: a célula trabalha mais rápido com mais energia. Cada eletrólise o desgasta um pouco; o de velário nunca se desgasta. O Eletrodo de Grafite também vai no Forno a Arco, perdendo um ponto de vida a cada Lingote de Aço; os outros não cabem nele.",
    ),
    "jei.nooktech.info.speed_gear": (
        "With Nook Technology installed this gear is a speed gear. Besides a sorter, it fits the gear slot of the machines that turn or stroke - Nookworks' Crusher, Compressor, Recycler, Stirring Tank, Stone Maker, Printing Press, Planter, Generator, Diesel Generator, Motor and Water Pump, and the add-on's Electric Sifter, Wire Drawer, Pumpkin Carver, Woodcutter, Powered Smithing Table, Powered Loom, Auto Crafter, Converter, Centrifuge, Chunk Loader and Long Hopper Intake. Most work faster at more power (a Generator makes more, a Chunk Loader reaches further).",
        "Nook Technologyを入れていると、このギアは加速ギアになります。ソーターのほか、回ったり往復したりする機械のギア枠に入れられます。Nookworksの粉砕機・圧縮機・リサイクラー・撹拌槽・石製造機・印刷機・植え付け機・発電機・ディーゼル発電機・モーター・揚水ポンプ、アドオンの電動ふるい機・伸線機・カボチャくり抜き機・ウッドカッター・電動鍛冶台・電動機織り機・電動作業台・転炉・遠心分離機・チャンクローダー・ロングホッパー吸入口です。たいていは電力を多く使って速く動きます（発電機は発電量が増え、チャンクローダーは届く範囲が広がります）。",
        "安装 Nook Technology 后，这个齿轮就是加速齿轮。除了分拣器，它还能装进会转动或往复的机器的齿轮槽：Nookworks 的粉碎机、压缩机、回收机、搅拌槽、造石机、印刷机、播种机、发电机、柴油发电机、电动机和抽水泵，以及本模组的电动筛分机、拉丝机、南瓜雕刻机、切木机、电动锻造台、电动织布机、自动工作台、转炉、离心机、区块加载器和长漏斗吸入口。大多会更快，耗电也更多（发电机发电更多，区块加载器范围更大）。",
        "安裝 Nook Technology 後，這個齒輪就是加速齒輪。除了分類器，它還能裝進會轉動或往復的機器的齒輪槽：Nookworks 的粉碎機、壓縮機、回收機、攪拌槽、造石機、印刷機、播種機、發電機、柴油發電機、馬達和抽水機，以及本模組的電動篩分機、拉絲機、南瓜雕刻機、切木機、電動鍛造台、電動紡織機、自動工作台、轉爐、離心機、區塊載入器和長漏斗吸入口。大多會更快，耗電也更多（發電機發電更多，區塊載入器範圍更大）。",
        "Nook Technology를 설치하면 이 기어는 가속 기어가 됩니다. 분류기 외에도 돌거나 왕복하는 기계의 기어 칸에 넣을 수 있습니다. Nookworks의 분쇄기·압축기·재활용기·교반 탱크·돌 제조기·인쇄기·파종기·발전기·디젤 발전기·모터·물 펌프, 그리고 애드온의 전동 체질기·신선기·호박 조각기·목재 절단기·전동 대장장이 작업대·전동 베틀·자동 제작대·전로·원심 분리기·청크 로더·롱 호퍼 흡입구입니다. 대부분 전력을 더 써서 빨라집니다(발전기는 더 많이 발전하고, 청크 로더는 범위가 넓어집니다).",
        "Con Nook Technology instalado este engranaje es un engranaje acelerador. Además de en un clasificador, va en la casilla de engranaje de las máquinas que giran o van y vienen: la Trituradora, la Compactadora, la Recicladora, el Tanque agitador, la Fábrica de piedra, la Imprenta, la Plantadora, el Generador, el Generador diésel, el Motor y la Bomba de agua de Nookworks, y el Tamiz eléctrico, la Trefiladora, la Talladora de calabazas, el Cortamaderas, la Mesa de herrería eléctrica, el Telar eléctrico, la Mesa de trabajo automática, el Convertidor, la Centrifugadora, el Cargador de chunks y la Toma de la tolva larga del complemento. La mayoría trabaja más rápido a más energía (un Generador produce más, un Cargador de chunks llega más lejos).",
        "С Nook Technology эта шестерня — ускоряющая. Кроме сортировщика, она ставится в ячейку шестерни машин, которые вращаются или ходят взад-вперёд: дробилки, компактора, утилизатора, бака-мешалки, изготовителя камня, печатного станка, сажалки, генератора, дизельного генератора, мотора и водяного насоса Nookworks, а также электрического сита, волочильного станка, резчика тыкв, древореза, электрического стола кузнеца, электрического ткацкого станка, автоматического верстака, конвертера, центрифуги, загрузчика чанков и приёмника длинной воронки из дополнения. Большинство работает быстрее при большем расходе (генератор даёт больше, загрузчик чанков достаёт дальше).",
        "Com Nook Technology instalado esta engrenagem é uma engrenagem aceleradora. Além do classificador, ela vai no espaço de engrenagem das máquinas que giram ou vão e voltam: o Triturador, o Compactador, a Recicladora, o Tanque Agitador, a Fábrica de Pedra, a Prensa Tipográfica, a Plantadeira, o Gerador, o Gerador a Diesel, o Motor e a Bomba d'Água de Nookworks, e a Peneira Elétrica, a Trefiladora, o Escultor de Abóboras, o Cortador de Madeira, a Bancada de Ferraria Elétrica, o Tear Elétrico, a Bancada Elétrica, o Conversor, a Centrífuga, o Carregador de Chunks e a entrada do Funil Longo do complemento. A maioria trabalha mais rápido com mais energia (um Gerador produz mais, um Carregador de Chunks alcança mais longe).",
    ),
    "jei.nooktech.info.gear_machine": (
        'With Nook Technology installed its screen has a gear slot: a speed gear in it makes it work faster at more power.',
        'Nook Technologyを入れていると、画面にギア枠があります。加速ギアを入れると、電力を多く使って速く動きます。',
        '安装 Nook Technology 后，它的界面上有齿轮槽：装入加速齿轮会更快，耗电也更多。',
        '安裝 Nook Technology 後，它的介面上有齒輪槽：裝入加速齒輪會更快，耗電也更多。',
        'Nook Technology를 설치하면 화면에 기어 칸이 생깁니다. 가속 기어를 넣으면 전력을 더 써서 빨라집니다.',
        'Con Nook Technology instalado su pantalla tiene una casilla de engranaje: un engranaje acelerador en ella la hace trabajar más rápido a más energía.',
        'С Nook Technology на её экране есть ячейка шестерни: ускоряющая шестерня в ней ускоряет работу при большем расходе.',
        'Com Nook Technology instalado sua tela tem um espaço de engrenagem: uma engrenagem aceleradora nele a faz trabalhar mais rápido com mais energia.',
    ),
    "jei.nooktech.info.power_setting": (
        'With Nook Technology installed its screen has a power setting: five steps, from its own pace to sixteen times as fast, each at more power.',
        'Nook Technologyを入れていると、画面に出力設定があります。5段階で、もとの速さから16倍まで上げられ、上げるほど電力を多く使います。',
        '安装 Nook Technology 后，它的界面上有功率设定：五档，从原本的速度到十六倍，档位越高耗电越多。',
        '安裝 Nook Technology 後，它的介面上有功率設定：五檔，從原本的速度到十六倍，檔位越高耗電越多。',
        'Nook Technology를 설치하면 화면에 출력 설정이 생깁니다. 5단계로 원래 속도부터 16배까지 올릴 수 있으며, 올릴수록 전력을 더 씁니다.',
        'Con Nook Technology instalado su pantalla tiene un ajuste de potencia: cinco pasos, de su ritmo propio a dieciséis veces más rápido, cada uno a más energía.',
        'С Nook Technology на её экране есть настройка мощности: пять ступеней, от обычного темпа до шестнадцатикратного, каждая с большим расходом.',
        'Com Nook Technology instalado sua tela tem um ajuste de potência: cinco passos, do ritmo próprio até dezesseis vezes mais rápido, cada um com mais energia.',
    ),
    "jei.nooktech.info.electrolytic_cell": (
        'With Nook Technology installed it takes an electrode in the slot under its input: iron, graphite, diamond or velarium, each faster than the last at more power.',
        'Nook Technologyを入れていると、入力スロットの下に電極を入れられます。鉄・黒鉛・ダイヤモンド・ヴェラリウムの順に速くなり、そのぶん電力を多く使います。',
        '安装 Nook Technology 后，可在输入槽下方装入电极：铁、石墨、钻石、维拉里姆，一个比一个快，耗电也更多。',
        '安裝 Nook Technology 後，可在輸入槽下方裝入電極：鐵、石墨、鑽石、維拉里姆，一個比一個快，耗電也更多。',
        'Nook Technology를 설치하면 입력 칸 아래에 전극을 넣을 수 있습니다. 철·흑연·다이아몬드·벨라리움 순으로 빨라지고, 그만큼 전력을 더 씁니다.',
        'Con Nook Technology instalado admite un electrodo en la casilla bajo su entrada: hierro, grafito, diamante o velario, cada uno más rápido que el anterior a más energía.',
        'С Nook Technology в ячейку под входом ставится электрод: железный, графитовый, алмазный или велариевый, каждый быстрее предыдущего при большем расходе.',
        'Com Nook Technology instalado aceita um eletrodo no espaço abaixo da entrada: ferro, grafite, diamante ou velário, cada um mais rápido que o anterior com mais energia.',
    ),
    # ---- the machines tried out after the prototype (2026-10-24)
    'block.nooktech.auto_brewer': ('Auto Brewer', 'ポーション自動醸造機', '自动酿造机', '自動釀造機', '자동 양조기', 'Soporte mecánico', 'Автозельеварка', 'Suporte Mecânico'),
    'block.nooktech.enchanter': ('Enchanter', 'エンチャント機', '附魔机', '附魔機', '마법 부여기', 'Encantadora', 'Зачаровыватель', 'Encantadora'),
    'block.nooktech.feeder': ('Animal Feeder', '給餌機', '喂食器', '餵食器', '가축 급이기', 'Comedero', 'Кормушка', 'Comedouro'),
    'block.nooktech.wire_drawer': ('Wire Drawer', '伸線機', '拉丝机', '拉絲機', '신선기', 'Trefiladora', 'Волочильный станок', 'Trefiladora'),
    "block.nooktech.pumpkin_carver": (
        "Pumpkin Carver",
        "カボチャくり抜き機",
        "南瓜雕刻机",
        "南瓜雕刻機",
        "호박 조각기",
        "Talladora de calabazas",
        "Резчик тыкв",
        "Escultor de Abóboras",
    ),
    'block.nooktech.auto_crafter': ('Auto Crafter', '電動作業台', '自动工作台', '自動工作台', '자동 제작대', 'Mesa de trabajo automática',
                                    'Автоматический верстак', 'Bancada Elétrica'),
    'item.nooktech.copper_wire': ('Copper Wire', '銅線', '铜线', '銅線', '구리선', 'Alambre de cobre', 'Медная проволока', 'Fio de Cobre'),
    'item.nooktech.iron_wire': ('Iron Wire', '鉄線', '铁丝', '鐵絲', '철사', 'Alambre de hierro', 'Железная проволока', 'Arame de Ferro'),
    'block.nooktech.conveyor_belt': ('Conveyor Belt', 'ベルトコンベア', '传送带', '輸送帶', '컨베이어 벨트', 'Cinta transportadora', 'Конвейерная лента', 'Esteira Transportadora'),
    'block.nooktech.loading_arm': ('Loading Arm', 'ローディングアーム', '装料机械臂', '裝料機械臂', '로딩 암', 'Brazo cargador', 'Загрузочная рука', 'Braço Carregador'),
    'block.nooktech.conveyor_trestle': ('Conveyor Trestle', 'コンベア支柱', '传送带支架', '輸送帶支架', '컨베이어 지지대', 'Caballete de cinta transportadora', 'Опора конвейера', 'Cavalete de Esteira'),
    'block.nooktech.shaft': ('Shaft', '伝動軸', '传动轴', '傳動軸', '전동축', 'Eje de transmisión', 'Вал', 'Eixo de Transmissão'),
    'block.nooktech.bevel_gearbox': ('Bevel Gearbox', '直角ギアボックス', '直角齿轮箱', '直角齒輪箱', '직각 기어박스', 'Caja de engranajes cónicos',
                                     'Угловой редуктор', 'Caixa de Engrenagens Cônicas'),
    'block.nooktech.clutch': ('Clutch', 'クラッチ', '离合器', '離合器', '클러치', 'Embrague', 'Муфта сцепления', 'Embreagem'),
    "tooltip.nooktech.hint.shaft": (
        "Carries a turning in a line from one end to the other",
        "片方の端の回転を、一直線にもう片方の端へ伝えます",
        "把一端的转动沿直线传到另一端",
        "把一端的轉動沿直線傳到另一端",
        "한쪽 끝의 회전을 한 줄로 다른 쪽 끝에 전합니다",
        "Lleva un giro en línea de un extremo al otro",
        "Передаёт вращение по прямой от одного конца к другому",
        "Leva um giro em linha de uma ponta à outra",
    ),
    "tooltip.nooktech.hint.bevel_gearbox": (
        "Turns a line of shafts round a corner; the Wrench on a face moves its free end there",
        "伝動軸を直角に曲げます。レンチで面を右クリックすると空いた端が移ります",
        "把传动轴转成直角；用扳手右键点击一个面，空着的一端就移过去",
        "把傳動軸轉成直角；用扳手對一個面按右鍵，空著的一端就移過去",
        "전동축을 직각으로 꺾습니다. 렌치로 면을 우클릭하면 빈 끝이 옮겨 갑니다",
        "Gira una línea de ejes en ángulo recto; la Llave inglesa en una cara lleva allí su extremo libre",
        "Поворачивает линию валов под прямым углом; гаечный ключ по грани переносит туда свободный конец",
        "Vira uma linha de eixos em ângulo reto; a Chave Inglesa numa face leva a ponta livre para ali",
    ),
    "tooltip.nooktech.hint.clutch": (
        "A shaft its lever disengages: right-click it or give it a redstone signal",
        "レバーで切れる伝動軸。右クリックかレッドストーン信号で切り替えます",
        "靠拨杆断开的传动轴：右键点击或给红石信号切换",
        "靠撥桿斷開的傳動軸：按右鍵或給紅石訊號切換",
        "레버로 끊어지는 전동축. 우클릭이나 레드스톤 신호로 바뀝니다",
        "Un eje que su palanca desacopla: clic derecho o una señal de redstone",
        "Вал, который размыкает рычаг: ПКМ или сигнал редстоуна",
        "Um eixo que a alavanca desacopla: clique direito ou um sinal de redstone",
    ),
    "gui.nooktech.shaft.too_long": (
        "Too long: a line is at most %s blocks",
        "長すぎます（ひと続きは最大%sブロック）",
        "太长：一条最多 %s 格",
        "太長：一條最多 %s 格",
        "너무 김: 한 줄은 최대 %s블록",
        "Demasiado larga: una línea tiene como mucho %s bloques",
        "Слишком длинная: в линии не больше %s блоков",
        "Comprida demais: uma linha tem no máximo %s blocos",
    ),
    "gui.nooktech.shaft.no_drive": (
        "Still: nothing drives it",
        "停止中：駆動元がありません",
        "静止：没有驱动",
        "靜止：沒有驅動",
        "정지: 구동원이 없음",
        "Parado: nada lo mueve",
        "Стоит: привода нет",
        "Parado: nada o move",
    ),
    "gui.nooktech.shaft.no_machine": (
        "Nothing at its far end to turn",
        "先端に回す機械がありません",
        "尽头没有可带动的机器",
        "盡頭沒有可帶動的機器",
        "끝에 돌릴 기계가 없음",
        "No hay nada que mover al otro extremo",
        "На дальнем конце нечего вращать",
        "Nada a girar na outra ponta",
    ),
    "gui.nooktech.shaft.taken": (
        "Its machine is driven from another side",
        "先端の機械は別の面から動かされています",
        "尽头的机器已从另一侧带动",
        "盡頭的機器已從另一側帶動",
        "끝의 기계는 다른 면에서 돌리고 있음",
        "Su máquina ya se mueve desde otro lado",
        "Его машину уже вращают с другой стороны",
        "A máquina já é girada por outro lado",
    ),
    "gui.nooktech.clutch.engaged": ("Engaged", "接続中", "已接合", "已接合", "연결됨", "Acoplado", "Сцеплена", "Acoplada"),
    "gui.nooktech.clutch.disengaged": (
        "Disengaged",
        "切れています",
        "已断开",
        "已斷開",
        "끊어짐",
        "Desacoplado",
        "Разомкнута",
        "Desacoplada",
    ),
    'block.nooktech.reversing_gear': ('Reversing Gear', '逆転ギア', '换向齿轮箱', '換向齒輪箱', '역전 기어', 'Engranaje inversor',
                                      'Реверсивный редуктор', 'Engrenagem Inversora'),
    "block.nooktech.hobson_joint": (
        "Hobson's Joint",
        "ホブソン継手",
        "霍布森联轴器",
        "霍布森聯軸器",
        "홉슨 조인트",
        "Junta de Hobson",
        "Шарнир Хобсона",
        "Junta de Hobson",
    ),
    "tooltip.nooktech.hint.reversing_gear": (
        "Turns what is beyond it the other way; right-click it or give it a redstone signal to pass straight",
        "その先の回転を逆にします。右クリックかレッドストーン信号で直結に",
        "让后方反向转动；右键点击或给红石信号改为直通",
        "讓後方反向轉動；按右鍵或給紅石訊號改為直通",
        "그 너머를 반대로 돌립니다. 우클릭이나 레드스톤 신호로 직결로 바뀝니다",
        "Hace girar al revés lo que hay detrás; un clic derecho o una señal de redstone lo pone en directo",
        "Вращает всё за ним в обратную сторону; ПКМ или сигнал редстоуна — прямая передача",
        "Faz girar ao contrário o que está além dele; um clique direito ou um sinal de redstone o põe em passagem direta",
    ),
    "tooltip.nooktech.hint.hobson_joint": (
        "Turns a line of shafts round a corner; the Wrench on a face moves its free end there",
        "伝動軸を直角に曲げます。レンチで面を右クリックすると空いた端が移ります",
        "把传动轴转成直角；用扳手右键点击一个面，空着的一端就移过去",
        "把傳動軸轉成直角；用扳手對一個面按右鍵，空著的一端就移過去",
        "전동축을 직각으로 꺾습니다. 렌치로 면을 우클릭하면 빈 끝이 옮겨 갑니다",
        "Gira una línea de ejes en ángulo recto; la Llave inglesa en una cara lleva allí su extremo libre",
        "Поворачивает линию валов под прямым углом; гаечный ключ по грани переносит туда свободный конец",
        "Vira uma linha de eixos em ângulo reto; a Chave Inglesa numa face leva a ponta livre para ali",
    ),
    "gui.nooktech.reversing_gear.reversing": ("Reversing", "逆転中", "反向中", "反向中", "역전 중", "Invirtiendo", "Реверс", "Invertendo"),
    "gui.nooktech.reversing_gear.straight": (
        "Straight through",
        "直結中",
        "直通中",
        "直通中",
        "직결 중",
        "Directo",
        "Прямо",
        "Direto",
    ),
    "gui.nooktech.motor.jammed": (
        "Stalled by another Motor",
        "停止：ほかのモーターと競合",
        "停转：与另一台电动机冲突",
        "停轉：與另一台馬達衝突",
        "정지: 다른 모터와 충돌",
        "Atascado por otro Motor",
        "Заклинило: мешает другой мотор",
        "Travado por outro Motor",
    ),
    "gui.nooktech.motor.jammed.detail": (
        "Another Motor turns the same shafts or belts the other way, or at another speed. Set them alike in their screens, or put a Reversing Gear between.",
        "同じ伝動軸やベルトを、逆向きか別の速さで回すモーターがつながっています。画面で向きと加速ギアをそろえるか、間に逆転ギアを入れてください。",
        "另一台电动机以相反方向或不同速度带动同一组传动轴或传送带。在界面中把转向和加速齿轮调成一致，或在中间装上换向齿轮箱。",
        "另一台馬達以相反方向或不同速度帶動同一組傳動軸或輸送帶。在介面中把轉向和加速齒輪調成一致，或在中間裝上換向齒輪箱。",
        "다른 모터가 같은 전동축이나 벨트를 반대 방향 또는 다른 속도로 돌리고 있습니다. 화면에서 방향과 가속 기어를 맞추거나 사이에 역전 기어를 넣으세요.",
        "Otro Motor gira los mismos ejes o cintas al revés o a otra velocidad. Iguálalos en sus pantallas o pon un Engranaje inversor entre ellos.",
        "Другой мотор вращает те же валы или ленты в обратную сторону или с другой скоростью. Настройте их одинаково в их окнах или поставьте между ними реверсивный редуктор.",
        "Outro Motor gira os mesmos eixos ou esteiras ao contrário ou em outra velocidade. Iguale-os nas telas deles ou ponha uma Engrenagem Inversora entre eles.",
    ),
    "gui.nooktech.motor.sharing": ("Running, sharing the load (%s Motors)", "運転中（%s台で負荷を分担）", "运转中（%s台分担负载）",
                                   "運轉中（%s台分擔負載）", "작동 중(%s대가 부하 분담)", "En marcha, compartiendo la carga (%s Motores)",
                                   "Работает, нагрузка поделена (моторов: %s)", "Funcionando, dividindo a carga (%s Motores)"),
    "gui.nooktech.motor.turn": ("%s · %s rpm", "%s ・ %s rpm", "%s · %s rpm", "%s · %s rpm", "%s · %s rpm", "%s · %s rpm", "%s · %s об/мин", "%s · %s rpm"),
    "gui.nooktech.motor.turning": ("%s · %s rpm", "%s ・ %s rpm", "%s · %s rpm", "%s · %s rpm", "%s · %s rpm", "%s · %s rpm", "%s · %s об/мин", "%s · %s rpm"),
    "gui.nooktech.motor.auto": (
        "Auto (%s)",
        "自動（%s）",
        "自动（%s）",
        "自動（%s）",
        "자동(%s)",
        "Auto (%s)",
        "Авто (%s)",
        "Auto (%s)",
    ),
    "gui.nooktech.motor.forward": ("Forward, clockwise from its shaft", "正転（軸側から見て時計回り）", "正转（从轴端看顺时针）",
                                   "正轉（從軸端看順時針）", "정회전(축 쪽에서 보아 시계 방향)", "Directo, horario visto desde el eje",
                                   "Прямое, по часовой со стороны вала", "Direto, horário visto do eixo"),
    "gui.nooktech.motor.reverse": ("Reverse, anticlockwise from its shaft", "逆転（軸側から見て反時計回り）", "反转（从轴端看逆时针）",
                                   "反轉（從軸端看逆時針）", "역회전(축 쪽에서 보아 반시계 방향)", "Inverso, antihorario visto desde el eje",
                                   "Обратное, против часовой со стороны вала", "Inverso, anti-horário visto do eixo"),
    "gui.nooktech.motor.forward_short": ("Forward", "正転", "正转", "正轉", "정회전", "Directo", "Прямое", "Direto"),
    "gui.nooktech.motor.reverse_short": ("Reverse", "逆転", "反转", "反轉", "역회전", "Inverso", "Обратное", "Inverso"),
    "gui.nooktech.motor.button": (
        "Turn: %s",
        "回転：%s",
        "转向：%s",
        "轉向：%s",
        "회전: %s",
        "Giro: %s",
        "Ход: %s",
        "Giro: %s",
    ),
    "gui.nooktech.motor.button.tip.auto": (
        "Auto: turns whichever way its work needs - a belt the way it was laid, or as the other Motors on it already turn",
        "自動：仕事に合わせた向きに回ります。ベルトは置いた向きに、ほかのモーターとつながっていればその向きに合わせます",
        "自动：按工作需要的方向转动——传送带按放置方向，或与已连接的其他电动机一致",
        "自動：按工作需要的方向轉動——輸送帶按放置方向，或與已連接的其他馬達一致",
        "자동: 일에 맞는 방향으로 돕니다. 벨트는 놓은 방향으로, 다른 모터와 이어져 있으면 그 방향에 맞춥니다",
        "Automático: gira hacia donde lo pide su trabajo - una cinta en el sentido en que se colocó, o como ya giran los otros Motores conectados",
        "Авто: вращается так, как нужно для работы, — ленту в ту сторону, как её поставили, или так же, как уже вращают другие моторы",
        "Automático: gira para onde o trabalho pede - uma esteira no sentido em que foi colocada, ou como os outros Motores ligados já giram",
    ),
    "gui.nooktech.motor.button.tip.forward": ("Forward: always clockwise seen from its shaft's end", "正転：いつも軸側から見て時計回り",
                                              "正转：始终从轴端看顺时针", "正轉：始終從軸端看順時針", "정회전: 항상 축 쪽에서 보아 시계 방향",
                                              "Directo: siempre horario visto desde el extremo del eje",
                                              "Прямое: всегда по часовой стрелке со стороны вала", "Direto: sempre horário visto da ponta do eixo"),
    "gui.nooktech.motor.button.tip.reverse": ("Reverse: always anticlockwise seen from its shaft's end", "逆転：いつも軸側から見て反時計回り",
                                              "反转：始终从轴端看逆时针", "反轉：始終從軸端看逆時針", "역회전: 항상 축 쪽에서 보아 반시계 방향",
                                              "Inverso: siempre antihorario visto desde el extremo del eje",
                                              "Обратное: всегда против часовой стрелки со стороны вала", "Inverso: sempre anti-horário visto da ponta do eixo"),
    # the unit once, at the end, for both figures: after the first only, the idle figure read as a bare number
    "gui.nooktech.motor.draw": (
        "Machine %s · idle %s FE/t",
        "機械 %s・空回り %s FE/t",
        "机器 %s・空转 %s FE/t",
        "機器 %s・空轉 %s FE/t",
        "기계 %s·공회전 %s FE/t",
        "Máquina %s · vacío %s FE/t",
        "Машина %s · хол. %s FE/t",
        "Máq. %s · ocioso %s FE/t",
    ),
    "tooltip.nooktech.speed_gear.motor": ("In a Motor: turns x%s, power x%s", "モーターに入れると：回転 ×%s・電力 ×%s", "装入电动机后：转速 ×%s，耗电 ×%s",
                                          "裝入馬達後：轉速 ×%s，耗電 ×%s", "모터에서: 회전 ×%s, 전력 ×%s", "En un Motor: giro x%s, energía x%s",
                                          "В моторе: вращение ×%s, энергия ×%s", "Num Motor: giro x%s, energia x%s"),
    "nooktech.configuration.shafts": ("Shafts", "伝動軸", "传动轴", "傳動軸", "전동축", "Ejes de transmisión", "Валы", "Eixos de Transmissão"),
    "nooktech.configuration.shafts.tooltip": (
        "Shafts, the Bevel Gearbox, Hobson's Joint, the Clutch and the Reversing Gear: the turning of a Nookworks Motor or a running belt carried in a line to a machine, a belt or a Drive Wheel.",
        "伝動軸・直角ギアボックス・ホブソン継手・クラッチ・逆転ギア：モーターや動いているベルトコンベアの回転を一直線に運び、機械・ベルトコンベア・歯車を回します。",
        "传动轴、直角齿轮箱、霍布森联轴器、离合器和换向齿轮箱：把 Nookworks 电动机或运转中的传送带的转动沿一条线传到机器、传送带或传动轮。",
        "傳動軸、直角齒輪箱、霍布森聯軸器、離合器和換向齒輪箱：把 Nookworks 馬達或運轉中的輸送帶的轉動沿一條線傳到機器、輸送帶或傳動輪。",
        "전동축·직각 기어박스·홉슨 조인트·클러치·역전 기어: Nookworks 모터나 움직이는 컨베이어 벨트의 회전을 한 줄로 전해 기계·컨베이어 벨트·구동 바퀴를 돌립니다.",
        "Ejes, la Caja de engranajes cónicos, la Junta de Hobson, el Embrague y el Engranaje inversor: el giro de un Motor de Nookworks o de una cinta en marcha llevado en línea hasta una máquina, una cinta o una Rueda motriz.",
        "Валы, угловой редуктор, шарнир Хобсона, муфта сцепления и реверсивный редуктор: вращение мотора Nookworks или движущейся ленты, переданное по линии машине, ленте или приводному колесу.",
        "Eixos, a Caixa de Engrenagens Cônicas, a Junta de Hobson, a Embreagem e a Engrenagem Inversora: o giro de um Motor de Nookworks ou de uma esteira em movimento levado em linha até uma máquina, uma esteira ou uma Roda Motriz.",
    ),
    'jei.nooktech.info.shaft': (
        "Carries a Nookworks Motor's turning to a machine out of its reach. Set Shafts end to end from the Motor's shaft (each lies along the face it is set against), up to 16 blocks, and the machine with a handle at the far end - an Oil Press, a Hand Quern, a Conveyor Belt's side - is turned as if the Motor stood against it, as fast as the Motor turns; the Motor pays for it as for that one machine. A running Conveyor Belt drives a line at its gearbox too - its side, or a Bevel Gearbox under it - at the run's speed and way, so one belt's Motor turns an Oil Press, another belt or a Drive Wheel at the line's far end; a belt nothing turns turns nothing. A line does not branch: a drive at one end, one machine at the other - or a Motor at each end, which turn it together if they turn the same way at the same speed, and stall each other if not. Every piece turns the way the gears make it: a Bevel Gearbox turns the line round a corner, an output on one side turning the other way to one on the opposite side; set down, it joins the two things beside it that meet a face - a shaft end, a Motor's or Drive Wheel's drive, a cranked machine, a belt above - or else the one beside it and the way you look; a right-click with Nookworks' Wrench, crouching or not, makes the face right-clicked one of its two ends, its free end going there, input or output, so two right-clicks set both. A Reversing Gear turns what is beyond it the other way. A Hobson's Joint turns the line round a corner as a Bevel Gearbox does, its six bent rods sliding in and out of its hubs - the same turning, set and worked the same way, but only ever round a right angle. Brought under a Conveyor Belt, a Bevel Gearbox or a Hobson's Joint pointing up drives it from below. A Clutch is a piece of shaft its lever disengages - thrown by a right-click with anything in hand, or by a redstone signal: what is beyond it stands still while the Motor runs on. A machine already driven from another side is left to that drive. A line meeting a Drive Wheel on its axis is that wheel's axle: the Motor turns the wheel, and all its belts and axle turn, as if the wheel stood on its own shaft.",
        "Nookworksのモーターの回転を、届かない場所の機械まで運びます。モーターの軸から伝動軸を端と端でつないでいくと（置いた面の向きに沿って伸びます）、最大16ブロック先の、ハンドルのある機械（搾油機・手挽き臼・ベルトコンベアの横など）を、モーターを直接当てたのと同じ速さで回します。モーターの電力は機械1台分です。動いているベルトコンベアも、横（または下の直角ギアボックス）につないだ伝動軸を、ベルトと同じ速さ・向きで回します。ベルトを動かすモーター1台で、先の搾油機や別のベルトコンベア、歯車まで回せます。止まっているベルトは何も回しません。枝分かれはできません。片方の端に駆動元、もう片方に機械をひとつ置きます。両端にモーターを置くこともでき、同じ向き・同じ速さなら一緒に回し、そうでなければ噛み合って止まります。回転の向きは歯車どおりに伝わります。直角ギアボックスは伝動軸の向きを直角に変え、入力の片側に出した出力と反対側に出した出力は逆向きに回ります。置くと、面で接する隣の2つ（伝動軸の端、モーターや歯車の軸、ハンドルで回す機械、上のベルト）をつなぎます。なければ隣のひとつと、見ている向きをつなぎます。Nookworksのレンチで右クリックすると（スニークしてもしなくても）、その面が2つの端のひとつになり、空いているほうの端が入力でも出力でもそこへ移ります。2回右クリックすれば両端を決められます。逆転ギアは、その先の回転を逆向きにします。ホブソン継手は、直角ギアボックスと同じように伝動軸を直角に曲げます。6本の曲がった棒がハブの穴を出入りして回転を伝えます。回り方も置き方も直角ギアボックスと同じですが、まっすぐ通すことはできません。ベルトコンベアの下で上向きの直角ギアボックスやホブソン継手は、ベルトを下から動かします。クラッチはレバーで切れる伝動軸で（何を持っていても右クリックするか、レッドストーン信号でレバーが倒れます）、切れている間はその先が止まり、モーターは回り続けます。すでに別の面から動かされている機械には手を出しません。線の先が軸の向きの合った歯車につながっていれば、その歯車の軸になります。モーターに直接付けたときと同じように、歯車と、そのベルトや軸の先で回るものすべてを回します。",
        "把 Nookworks 电动机的转动传到够不着的机器。从电动机的轴开始把传动轴首尾相接（沿放置时所对的面的方向延伸），最远 16 格，尽头带手柄的机器——榨油机、手推磨、传送带的侧面——就像电动机直接贴着它一样、以同样的速度被带动；电动机只按一台机器耗电。运转中的传送带也能在它的齿轮位置——侧面，或下方的直角齿轮箱——以传送带的速度和方向带动一条传动轴，于是一条传送带的电动机就能带动线路尽头的榨油机、另一条传送带或传动轮；没有东西带动的传送带什么也带不动。传动轴不能分叉：一端是驱动，另一端是一台机器；两端也可以都放电动机，转向与速度相同时一起带动，不同则互相顶住而停转。转向按齿轮传递：直角齿轮箱把传动轴转成直角，输入一侧与相对一侧的输出转向相反；放置时，它会连接以面相接的两个相邻对象（传动轴的端头、电动机或传动轮的驱动轴、手摇机器、上方的传送带）；没有的话，就连接相邻的一个和玩家所看的方向。用 Nookworks 的扳手右键点击一个面（潜行与否均可），那一面就成为它的两端之一，空着的那一端——不论输入还是输出——移到那里，点两下即可定好两端。换向齿轮箱让后方反向转动。霍布森联轴器和直角齿轮箱一样把传动轴转成直角，靠六根弯杆在轮毂的孔中进出传递转动——转向和放置方法都与直角齿轮箱相同，只是不能直通。放在传送带下方、输出朝上的直角齿轮箱或霍布森联轴器可从下方带动传送带。离合器是靠拨杆断开的一段传动轴（不论手持何物，右键点击或红石信号都能扳动拨杆）：断开时其后方停止，电动机照常运转。已经从另一侧被带动的机器不会再被带动。传动线连到轴向一致的传动轮时，就成了那个传动轮的轴：电动机会像直接装在传动轮上一样，带动它以及它的皮带和轴所带动的一切。",
        "把 Nookworks 馬達的轉動傳到搆不著的機器。從馬達的軸開始把傳動軸首尾相接（沿放置時所對的面的方向延伸），最遠 16 格，盡頭帶手柄的機器——榨油機、手推磨、輸送帶的側面——就像馬達直接貼著它一樣、以同樣的速度被帶動；馬達只按一台機器耗電。運轉中的輸送帶也能在它的齒輪位置——側面，或下方的直角齒輪箱——以輸送帶的速度和方向帶動一條傳動軸，於是一條輸送帶的馬達就能帶動線路盡頭的榨油機、另一條輸送帶或傳動輪；沒有東西帶動的輸送帶什麼也帶不動。傳動軸不能分岔：一端是驅動，另一端是一台機器；兩端也可以都放馬達，轉向與速度相同時一起帶動，不同則互相頂住而停轉。轉向按齒輪傳遞：直角齒輪箱把傳動軸轉成直角，輸入一側與相對一側的輸出轉向相反；放置時，它會連接以面相接的兩個相鄰對象（傳動軸的端頭、馬達或傳動輪的驅動軸、手搖機器、上方的輸送帶）；沒有的話，就連接相鄰的一個和玩家所看的方向。用 Nookworks 的扳手對一個面按右鍵（潛行與否均可），那一面就成為它的兩端之一，空著的那一端——不論輸入還是輸出——移到那裡，點兩下即可定好兩端。換向齒輪箱讓後方反向轉動。霍布森聯軸器和直角齒輪箱一樣把傳動軸轉成直角，靠六根彎桿在輪轂的孔中進出傳遞轉動——轉向和放置方法都與直角齒輪箱相同，只是不能直通。放在輸送帶下方、輸出朝上的直角齒輪箱或霍布森聯軸器可從下方帶動輸送帶。離合器是靠撥桿斷開的一段傳動軸（不論手持何物，按右鍵或紅石訊號都能扳動撥桿）：斷開時其後方停止，馬達照常運轉。已經從另一側被帶動的機器不會再被帶動。傳動線連到軸向一致的傳動輪時，就成了那個傳動輪的軸：馬達會像直接裝在傳動輪上一樣，帶動它以及它的皮帶和軸所帶動的一切。",
        "Nookworks 모터의 회전을 닿지 않는 곳의 기계까지 전합니다. 모터의 축에서 전동축을 끝과 끝으로 이어 가면(대고 놓은 면의 방향으로 뻗습니다) 최대 16블록 끝의 손잡이 달린 기계(착유기·맷돌·컨베이어 벨트의 옆 등)를 모터를 직접 댄 것과 같은 속도로 돌립니다. 모터의 전력은 기계 한 대분입니다. 움직이는 컨베이어 벨트도 옆(또는 아래의 직각 기어박스)에 이은 전동축을 벨트와 같은 속도·방향으로 돌립니다. 벨트를 움직이는 모터 한 대로 끝의 착유기나 다른 컨베이어 벨트, 구동 바퀴까지 돌릴 수 있습니다. 멈춘 벨트는 아무것도 돌리지 않습니다. 갈라지지 않습니다. 한쪽 끝에 구동원, 다른 쪽에 기계 하나를 둡니다. 양 끝에 모터를 둘 수도 있으며, 같은 방향·같은 속도면 함께 돌리고 아니면 맞물려 멈춥니다. 회전 방향은 기어대로 전해집니다. 직각 기어박스는 전동축의 방향을 직각으로 바꾸며, 입력의 한쪽에 낸 출력과 반대쪽에 낸 출력은 반대로 돕니다. 놓으면 면으로 맞닿은 옆의 두 가지(전동축의 끝, 모터나 구동 바퀴의 축, 손잡이로 돌리는 기계, 위의 벨트)를 잇고, 없으면 옆의 하나와 바라보는 방향을 잇습니다. Nookworks의 렌치로 면을 우클릭하면(웅크리든 아니든) 그 면이 두 끝 중 하나가 되어, 입력이든 출력이든 비어 있는 끝이 그리로 옮겨 가므로 두 번 우클릭하면 양 끝을 정할 수 있습니다. 역전 기어는 그 너머의 회전을 반대로 만듭니다. 홉슨 조인트는 직각 기어박스처럼 전동축을 직각으로 꺾습니다. 구부러진 막대 6개가 허브의 구멍을 드나들며 회전을 전합니다. 도는 방향도 놓는 법도 직각 기어박스와 같지만, 곧게 통과시킬 수는 없습니다. 컨베이어 벨트 아래에서 위를 향한 직각 기어박스나 홉슨 조인트는 벨트를 아래에서 움직입니다. 클러치는 레버로 끊어지는 전동축으로(무엇을 들고 있든 우클릭하거나 레드스톤 신호로 레버가 넘어갑니다), 끊어진 동안 그 너머는 멈추고 모터는 계속 돕니다. 이미 다른 면에서 돌리고 있는 기계는 건드리지 않습니다. 축 방향이 맞는 구동 바퀴에 이어지면 그 바퀴의 축이 됩니다. 모터를 바퀴에 바로 붙인 것처럼 바퀴와, 그 벨트와 축이 돌리는 모든 것을 돌립니다.",
        "Lleva el giro de un Motor de Nookworks hasta una máquina fuera de su alcance. Pon ejes extremo con extremo desde el eje del Motor (cada uno se coloca a lo largo de la cara contra la que lo pones), hasta 16 bloques, y la máquina con manivela del otro extremo - una Prensa de aceite, un Molino de mano, el lado de una Cinta transportadora - gira como si el Motor estuviera pegado a ella, a su misma velocidad; el Motor la paga como esa sola máquina. Una Cinta transportadora en marcha también mueve una línea en su engranaje - su lado, o una Caja de engranajes cónicos debajo - a la velocidad y en el sentido de la cinta, así que el Motor de una cinta hace girar una Prensa de aceite, otra cinta o una Rueda motriz al otro extremo de la línea; una cinta que nada mueve no mueve nada. Una línea no se ramifica: un Motor en un extremo y una máquina en el otro - o un Motor en cada extremo, que la giran juntos si giran igual y a la misma velocidad, y se atascan si no. Cada pieza gira como mandan los engranajes: una Caja de engranajes cónicos gira la línea en ángulo recto, y una salida a un lado gira al revés que una al lado opuesto; al colocarla une las dos cosas que tiene al lado y que dan a una de sus caras - el extremo de un eje, el eje de un Motor o de una Rueda motriz, una máquina de manivela, una cinta encima -, o si no, la de al lado y hacia donde miras; con la Llave inglesa de Nookworks, agachado o no, la cara en que haces clic derecho pasa a ser uno de sus dos extremos y el extremo libre, sea entrada o salida, va allí, así que dos clics derechos fijan ambos. Un Engranaje inversor hace girar al revés lo que hay detrás. Una Junta de Hobson gira la línea en ángulo recto como una Caja de engranajes cónicos, con seis varillas dobladas que entran y salen de sus cubos: el mismo giro, y se coloca y se ajusta igual, pero siempre en ángulo recto. Bajo una Cinta transportadora, una caja o una junta con la salida hacia arriba la mueve desde abajo. Un Embrague es un tramo de eje que su palanca desacopla - con un clic derecho, lleves lo que lleves, o por una señal de redstone: lo que hay detrás se para mientras el Motor sigue girando. Una máquina que ya se mueve desde otro lado se deja a ese Motor. Una línea que llega a una Rueda motriz en su eje es el eje de esa rueda: el Motor la hace girar, con todo lo que mueven sus correas y su eje, como si estuviera junto a ella.",
        "Передаёт вращение мотора Nookworks машине, до которой он не достаёт. Поставьте валы торец к торцу от вала мотора (каждый ложится вдоль грани, к которой его ставят), до 16 блоков, и машина с рукояткой на дальнем конце — маслопресс, ручная мельница, бок конвейерной ленты — вращается так же быстро, будто мотор стоит прямо у неё; мотор платит за неё как за одну машину. Движущаяся конвейерная лента тоже вращает линию у своего привода — сбоку или через угловой редуктор под ней — с той же скоростью и в ту же сторону, так что мотор одной ленты вращает маслопресс, другую ленту или приводное колесо на дальнем конце линии; лента, которую ничто не вращает, не вращает ничего. Линия не ветвится: привод на одном конце, одна машина на другом — или мотор на каждом конце: они вращают её вместе, если в одну сторону и с одной скоростью, а иначе заклинивают друг друга. Каждое звено вращается так, как велят шестерни: угловой редуктор поворачивает линию под прямым углом, и выход с одной стороны вращается обратно выходу с противоположной; поставленный, он соединяет две вещи рядом, что примыкают к его граням, — конец вала, привод мотора или приводного колеса, машину с рукояткой, ленту сверху, — а если их нет, то соседнюю и сторону, куда вы смотрите; ПКМ гаечным ключом Nookworks по грани, крадучись или нет, делает её одним из двух концов: туда переходит свободный конец, вход или выход, так что двумя нажатиями ПКМ задаются оба. Реверсивный редуктор вращает всё за ним в обратную сторону. Шарнир Хобсона поворачивает линию под прямым углом, как угловой редуктор: шесть изогнутых стержней ходят взад и вперёд в отверстиях его ступиц — вращение то же, ставится и настраивается так же, но только под прямым углом. Под конвейерной лентой редуктор или шарнир с выходом вверх двигает её снизу. Муфта сцепления — отрезок вала, который размыкает её рычаг (ПКМ с чем угодно в руке или сигнал редстоуна): всё за ней стоит, а мотор крутится дальше. Машину, которую уже вращают с другой стороны, линия не трогает. Линия, упирающаяся в приводное колесо на своей оси, становится его осью: мотор вращает колесо и всё, что вращают его ремни и ось, как если бы стоял прямо у колеса.",
        "Leva o giro de um Motor de Nookworks até uma máquina fora do alcance dele. Ponha eixos ponta com ponta a partir do eixo do Motor (cada um fica ao longo da face em que você o coloca), até 16 blocos, e a máquina com manivela na outra ponta - uma Prensa de Óleo, um Moinho Manual, o lado de uma Esteira Transportadora - gira como se o Motor estivesse encostado nela, na mesma velocidade; o Motor paga por ela como por essa única máquina. Uma Esteira Transportadora em movimento também gira uma linha na engrenagem dela - o lado, ou uma Caixa de Engrenagens Cônicas embaixo - na velocidade e no sentido da esteira, então o Motor de uma esteira gira uma Prensa de Óleo, outra esteira ou uma Roda Motriz na outra ponta da linha; uma esteira que nada gira não gira nada. Uma linha não se ramifica: um motor numa ponta e uma máquina na outra - ou um Motor em cada ponta, que a giram juntos se girarem igual e na mesma velocidade, e travam um ao outro se não. Cada peça gira como mandam as engrenagens: uma Caixa de Engrenagens Cônicas vira a linha em ângulo reto, e uma saída de um lado gira ao contrário de uma saída do lado oposto; ao ser colocada, ela liga as duas coisas ao lado que dão para uma de suas faces - a ponta de um eixo, o eixo de um Motor ou de uma Roda Motriz, uma máquina de manivela, uma esteira em cima -, ou senão a que estiver ao lado e a direção para onde você olha; com a Chave Inglesa do Nookworks, agachado ou não, a face clicada com o botão direito vira uma das duas pontas e a ponta livre, entrada ou saída, vai para lá, então dois cliques direitos definem as duas. Uma Engrenagem Inversora faz girar ao contrário o que está além dela. Uma Junta de Hobson vira a linha em ângulo reto como uma Caixa de Engrenagens Cônicas, com seis varetas dobradas que entram e saem dos cubos: o mesmo giro, colocada e ajustada do mesmo jeito, mas sempre em ângulo reto. Sob uma Esteira Transportadora, uma caixa ou uma junta com a saída para cima a move por baixo. Uma Embreagem é um trecho de eixo que a alavanca desacopla - com um clique direito, segure o que for, ou por um sinal de redstone: o que está além dela para enquanto o Motor continua girando. Uma máquina que já é girada por outro lado fica com esse motor. Uma linha que chega a uma Roda Motriz no seu eixo é o eixo dessa roda: o Motor a gira, com tudo o que suas correias e seu eixo movem, como se estivesse encostado nela.",
    ),
    'jei.nooktech.info.reversing_gear': (
        "Set in a line of Shafts, it turns everything beyond it the other way at the same speed - three bevel gears in its case, the middle one an idler. Its lever thrown - by a right-click with anything in hand, or by a redstone signal - it passes the turning straight through, so a right-click or a circuit sends a Conveyor Belt one way or the other.",
        "伝動軸の途中に入れると、その先のすべてを同じ速さで逆向きに回します（箱の中には傘歯車が3つあり、真ん中が向きを変える遊び歯車です）。何を持っていても右クリックするか、レッドストーン信号を入れるとレバーが倒れ、回転をそのまま通します。右クリックや回路で、ベルトコンベアを行き来させられます。",
        "装在传动轴中间，让后方的一切以相同速度反向转动——箱内有三个锥齿轮，中间的是换向用的惰轮。不论手持何物，右键点击或红石信号都会扳动它的拨杆，改为直通，因此可以靠右键点击或电路让传送带来回运转。",
        "裝在傳動軸中間，讓後方的一切以相同速度反向轉動——箱內有三個錐齒輪，中間的是換向用的惰輪。不論手持何物，按右鍵或紅石訊號都會扳動它的撥桿，改為直通，因此可以靠按右鍵或電路讓輸送帶來回運轉。",
        "전동축 중간에 넣으면 그 너머의 모든 것을 같은 속도로 반대로 돌립니다(상자 안에 베벨 기어 3개가 있고 가운데가 방향을 바꾸는 아이들 기어입니다). 무엇을 들고 있든 우클릭하거나 레드스톤 신호를 받으면 레버가 넘어가 회전을 그대로 통과시키므로, 우클릭이나 회로로 컨베이어 벨트를 이쪽저쪽으로 움직일 수 있습니다.",
        "Puesto en una línea de ejes, hace girar al revés todo lo que hay detrás, a la misma velocidad: tres engranajes cónicos en su caja, el del medio un piñón loco. Con su palanca movida - con un clic derecho, lleves lo que lleves, o por una señal de redstone - deja pasar el giro en directo, así que un clic derecho o un circuito mandan una Cinta transportadora hacia un lado o hacia el otro.",
        "Поставленный в линию валов, вращает всё за ним в обратную сторону с той же скоростью: в корпусе три конические шестерни, средняя — паразитная. ПКМ (с чем угодно в руке) или сигнал редстоуна перекидывает его рычаг, и вращение идёт прямо, так что ПКМ или схема гонят конвейерную ленту то в одну, то в другую сторону.",
        "Posta numa linha de eixos, faz girar ao contrário tudo o que está além dela, na mesma velocidade: três engrenagens cônicas na caixa, a do meio uma engrenagem louca. Com a alavanca virada - com um clique direito, segure o que for, ou por um sinal de redstone - deixa o giro passar direto, então um clique direito ou um circuito manda uma Esteira Transportadora para um lado ou para o outro.",
    ),
    "jei.nooktech.info.hobson_joint": (
        "Turns a line of Shafts round a corner, as a Bevel Gearbox does, but in the open: two brass hubs, one on each shaft, and six bent steel rods between them, each sliding in and out of a hole in each hub as they go round - so the turning goes round the corner at the same speed, every turn even. It turns the line just as the gearbox does, and is set and worked the same way - set down, it joins the two things beside it that meet a face, else the one beside it and the way you look, and a right-click with Nookworks' Wrench, crouching or not, moves its free end, input or output, to the face right-clicked - but only ever round a right angle, never straight on. Pointing up under a Conveyor Belt, it drives the belt from below.",
        "直角ギアボックスと同じように伝動軸を直角に曲げますが、仕組みがむき出しです。それぞれの軸に真鍮のハブが付き、その間で6本の曲がった鋼の棒が、回りながら両方のハブの穴を出たり入ったりします。回転は同じ速さで、むらなく角の先へ伝わります。回る向きも置き方も直角ギアボックスと同じです（置くと面で接する隣の2つをつなぎ、なければ隣のひとつと見ている向きをつなぎます。Nookworksのレンチで右クリックすると、スニークしてもしなくても、空いているほうの端が入力でも出力でもその面に移ります）。ただし曲げられるのは直角だけで、まっすぐ通すことはできません。ベルトコンベアの下で上に向けると、ベルトを下から動かします。",
        "和直角齿轮箱一样把传动轴转成直角，但机构是外露的：两根轴上各有一个黄铜轮毂，之间有六根弯曲的钢杆，转动时在两个轮毂的孔中进出——转动以相同的速度、均匀地传到转角之后。转向和放置方法都与直角齿轮箱相同（放置时连接以面相接的两个相邻对象，没有的话就连接相邻的一个和玩家所看的方向；用 Nookworks 的扳手右键点击一个面，潜行与否均可，空着的那一端——不论输入还是输出——就移到那一面），但只能转成直角，不能直通。放在传送带下方、输出朝上时，可从下方带动传送带。",
        "和直角齒輪箱一樣把傳動軸轉成直角，但機構是外露的：兩根軸上各有一個黃銅輪轂，之間有六根彎曲的鋼桿，轉動時在兩個輪轂的孔中進出——轉動以相同的速度、均勻地傳到轉角之後。轉向和放置方法都與直角齒輪箱相同（放置時連接以面相接的兩個相鄰對象，沒有的話就連接相鄰的一個和玩家所看的方向；用 Nookworks 的扳手對一個面按右鍵，潛行與否均可，空著的那一端——不論輸入還是輸出——就移到那一面），但只能轉成直角，不能直通。放在輸送帶下方、輸出朝上時，可從下方帶動輸送帶。",
        "직각 기어박스처럼 전동축을 직각으로 꺾지만, 구조가 드러나 있습니다. 두 축에 황동 허브가 하나씩 있고, 그 사이에서 구부러진 강철 막대 6개가 돌면서 두 허브의 구멍을 드나듭니다. 회전은 같은 속도로 고르게 모퉁이 너머로 전해집니다. 도는 방향도 놓는 법도 직각 기어박스와 같습니다(놓으면 면으로 맞닿은 옆의 두 가지를 잇고, 없으면 옆의 하나와 바라보는 방향을 잇습니다. Nookworks의 렌치로 면을 우클릭하면 웅크리든 아니든 입력이든 출력이든 비어 있는 끝이 그 면으로 옮겨 갑니다). 다만 직각으로만 꺾을 수 있고, 곧게 통과시킬 수는 없습니다. 컨베이어 벨트 아래에서 위를 향하게 하면 벨트를 아래에서 움직입니다.",
        "Gira una línea de ejes en ángulo recto, como una Caja de engranajes cónicos, pero a la vista: dos cubos de latón, uno en cada eje, y entre ellos seis varillas de acero dobladas que entran y salen de un agujero de cada cubo al girar - así el giro dobla la esquina a la misma velocidad, cada vuelta pareja. Gira la línea igual que la caja, y se coloca y se ajusta igual - al colocarla une las dos cosas que tiene al lado y que dan a una cara, o si no, la de al lado y hacia donde miras, y un clic derecho con la Llave inglesa de Nookworks, agachado o no, lleva su extremo libre, sea entrada o salida, a esa cara -, pero solo en ángulo recto, nunca en directo. Con la salida hacia arriba bajo una Cinta transportadora, la mueve desde abajo.",
        "Поворачивает линию валов под прямым углом, как угловой редуктор, но всё на виду: на каждом валу латунная ступица, а между ними шесть изогнутых стальных стержней, которые на ходу входят и выходят из отверстий обеих ступиц — так вращение огибает угол с той же скоростью, каждый оборот ровно. Вращает линию так же, как редуктор, ставится и настраивается так же — поставленный, он соединяет две вещи рядом, что примыкают к его граням, а если их нет, то соседнюю и сторону, куда вы смотрите, а ПКМ гаечным ключом Nookworks, крадучись или нет, переносит его свободный конец, вход или выход, на ту грань, — но только под прямым углом, никогда напрямую. Выходом вверх под конвейерной лентой он двигает её снизу.",
        "Vira uma linha de eixos em ângulo reto, como uma Caixa de Engrenagens Cônicas, mas à vista: dois cubos de latão, um em cada eixo, e entre eles seis varetas de aço dobradas que entram e saem de um furo de cada cubo enquanto giram - assim o giro faz a curva na mesma velocidade, cada volta por igual. Gira a linha igual à caixa, e é colocada e ajustada do mesmo jeito - ao ser colocada, liga as duas coisas ao lado que dão para uma face, ou senão a que estiver ao lado e a direção para onde você olha, e um clique direito com a Chave Inglesa do Nookworks, agachado ou não, leva a ponta livre, entrada ou saída, para a face clicada -, mas só em ângulo reto, nunca direto. Com a saída para cima sob uma Esteira Transportadora, ela a move por baixo.",
    ),
    'jei.nooktech.info.motor': (
        "With Nook Technology, a Motor opens its screen when right-clicked with anything in hand. Its button sets the way it turns: Auto (whichever way its work needs - a belt the way it was laid, or as the other Motors on the same shafts and belts already turn), Forward (clockwise seen from its shaft's end) or Reverse. Motors that turn the same shafts or belts share the load if they turn the same way at the same speed; set against each other - opposite ways, or at two speeds - they stall, as geared motors jam.",
        "Nook Technologyを入れていると、モーターは何を持っていても右クリックで画面が開きます。ボタンで回転の向きを選べます。自動（つないだ物に合わせます。ベルトは置いた向きに、同じ伝動軸やベルトにつながったほかのモーターがあればその向きに）・正転（軸側から見て時計回り）・逆転の3つです。同じ伝動軸やベルトを回すモーター同士は、同じ向き・同じ速さなら負荷を分担します。逆向きや別の速さで回そうとすると、歯車が噛み合って止まります。",
        "装有 Nook Technology 时，不论手持何物，右键点击电动机都会打开它的界面。按钮可选择转向：自动（按所带动的东西——传送带按放置方向，或与同一组传动轴和传送带上的其他电动机一致）、正转（从轴端看顺时针）或反转。带动同一组传动轴或传送带的电动机，转向与速度相同时分担负载；方向相反或速度不同则互相顶住而停转，就像齿轮卡死一样。",
        "裝有 Nook Technology 時，不論手持何物，對馬達按右鍵都會打開它的介面。按鈕可選擇轉向：自動（按所帶動的東西——輸送帶按放置方向，或與同一組傳動軸和輸送帶上的其他馬達一致）、正轉（從軸端看順時針）或反轉。帶動同一組傳動軸或輸送帶的馬達，轉向與速度相同時分擔負載；方向相反或速度不同則互相頂住而停轉，就像齒輪卡死一樣。",
        "Nook Technology가 있으면 무엇을 들고 있든 모터를 우클릭하면 화면이 열립니다. 버튼으로 회전 방향을 고릅니다. 자동(연결된 것에 맞춥니다. 벨트는 놓은 방향으로, 같은 전동축이나 벨트에 이어진 다른 모터가 있으면 그 방향으로)·정회전(축 쪽에서 보아 시계 방향)·역회전의 세 가지입니다. 같은 전동축이나 벨트를 돌리는 모터끼리는 같은 방향·같은 속도면 부하를 나눕니다. 반대 방향이나 다른 속도로 돌리려 하면 기어가 맞물려 멈춥니다.",
        "Con Nook Technology, un Motor abre su pantalla al hacer clic derecho en él, lleves lo que lleves. Su botón fija hacia dónde gira: Automático (como quiere lo que mueve - una cinta en el sentido en que se colocó, o como ya giran los otros Motores de los mismos ejes y cintas), Directo (horario visto desde el extremo del eje) o Inverso. Los Motores que giran los mismos ejes o cintas comparten la carga si giran igual y a la misma velocidad; enfrentados - al revés o a dos velocidades - se atascan, como se traban unos Motores engranados.",
        "С Nook Technology мотор, если нажать на него ПКМ (с чем угодно в руке), открывает своё окно. Кнопка задаёт направление вращения: Авто (как нужно тому, что он двигает, — ленте в ту сторону, как её поставили или так же, как уже вращают другие моторы на тех же валах и лентах), Прямое (по часовой стрелке со стороны вала) или Обратное. Моторы, вращающие одни и те же валы или ленты, делят нагрузку, если вращают в одну сторону с одной скоростью; против друг друга — в разные стороны или с разной скоростью — они заклинивают, как сцепленные шестернями моторы.",
        "Com Nook Technology, um Motor abre sua tela com um clique direito, segure o que for. O botão define para onde ele gira: Automático (como quer o que ele move - uma esteira no sentido em que foi colocada, ou como já giram os outros Motores nos mesmos eixos e esteiras), Direto (horário visto da ponta do eixo) ou Inverso. Motores que giram os mesmos eixos ou esteiras dividem a carga se girarem igual e na mesma velocidade; um contra o outro - ao contrário ou em duas velocidades - eles travam, como motores engrenados.",
    ),
    'block.nooktech.utility_pole': ('Utility Pole', '電柱', '电线杆', '電線桿', '전신주', 'Poste eléctrico', 'Опора ЛЭП', 'Poste Elétrico'),
    'item.nooktech.wire_coil': ('Wire Coil', '電線', '电线卷', '電線捲', '전선 묶음', 'Rollo de cable', 'Моток провода', 'Rolo de Fio'),
    'block.nooktech.zipline_anchor': ('Zipline Anchor', 'ジップラインアンカー', '滑索锚柱', '滑索錨柱', '집라인 앵커', 'Anclaje de tirolina', 'Анкер зиплайна', 'Âncora de Tirolesa'),
    'item.nooktech.zipline_cable': ('Wire Rope', 'ワイヤーロープ', '钢丝绳', '鋼索', '와이어 로프', 'Cable de acero', 'Стальной трос', 'Cabo de Aço'),
    'message.nooktech.zipline.started': ("Wire rope started: use it on another anchor", "ワイヤーロープを張り始めました。別のアンカーに使ってください", "开始拉钢丝绳：对另一根锚柱使用", "開始拉鋼索：對另一根錨柱使用", "와이어 로프를 걸었습니다: 다른 앵커에 사용하세요", 'Cable empezado: úsalo en otro anclaje', 'Трос начат: используйте на другом анкере', 'Cabo iniciado: use em outra âncora'),
    'message.nooktech.zipline.tied': ("Wire rope pulled taut", "ワイヤーロープを張りました", "钢丝绳已拉紧", "鋼索已拉緊", "와이어 로프를 팽팽하게 걸었습니다", 'Cable tensado', 'Трос натянут', 'Cabo esticado'),
    'message.nooktech.zipline.dropped': ("Wire rope let go", "ワイヤーロープを外しました", "已放下钢丝绳", "已放下鋼索", "와이어 로프를 놓았습니다", 'Cable soltado', 'Трос отпущен', 'Cabo solto'),
    'message.nooktech.zipline.too_far': ("Too far: a wire rope reaches 64 blocks", "遠すぎます（ワイヤーロープは64ブロックまで）", "太远了：钢丝绳最长 64 格", "太遠了：鋼索最長 64 格", "너무 멉니다: 와이어 로프는 64블록까지", 'Demasiado lejos: el cable llega a 64 bloques', 'Слишком далеко: трос до 64 блоков', 'Longe demais: o cabo alcança 64 blocos'),
    'message.nooktech.zipline.full': ("No room for another wire rope on that anchor", "そのアンカーにはもうワイヤーロープを張れません", "那根锚柱已无法再拉钢丝绳", "那根錨柱已無法再拉鋼索", "그 앵커에는 더 이상 와이어 로프를 걸 수 없습니다", 'Ese anclaje no admite más cables', 'На этом анкере нет места для троса', 'Essa âncora não aceita mais cabos'),
    'message.nooktech.zipline.start_full': ("No room for another wire rope on the anchor it started from", "張り始めたアンカーにはもうワイヤーロープを張れません", "起点那根锚柱已无法再拉钢丝绳", "起點那根錨柱已無法再拉鋼索", "처음 건 앵커에는 더 이상 와이어 로프를 걸 수 없습니다", 'El anclaje donde empezó no admite más cables', 'На анкере, с которого начат трос, нет места', 'A âncora onde começou não aceita mais cabos'),
    'message.nooktech.zipline.already': ("These anchors already have a wire rope between them", "このアンカー同士はもうワイヤーロープでつながっています", "这两根锚柱之间已经拉了钢丝绳", "這兩根錨柱之間已經拉了鋼索", "이 앵커들 사이에는 이미 와이어 로프가 걸려 있습니다", 'Estos anclajes ya tienen un cable entre ellos', 'Между этими анкерами уже натянут трос', 'Estas âncoras já têm um cabo entre elas'),
    "message.nooktech.zipline.blocked": (
        "Something is in the wire rope's way: the glowing blocks",
        "ワイヤーロープの通り道に何かがあります（光っているブロック）",
        "钢丝绳经过的地方有东西挡着：就是发光的方块",
        "鋼索經過的地方有東西擋著：就是發光的方塊",
        "와이어 로프가 지나갈 자리에 무언가가 있습니다: 빛나는 블록",
        "Hay algo en el camino del cable: los bloques que brillan",
        "На пути троса что-то есть: светящиеся блоки",
        "Há algo no caminho do cabo: os blocos que brilham",
    ),
    'item.nooktech.zipline_handle': ('Zipline Handle', 'ジップラインハンドル', '滑索把手', '滑索握把', '집라인 손잡이', 'Asa de tirolina', 'Ручка зиплайна', 'Alça de Tirolesa'),
    'entity.nooktech.zipline_trolley': ('Zipline Trolley', 'ジップライン滑車', '滑索滑车', '滑索滑車', '집라인 도르래', 'Polea de tirolina', 'Каретка зиплайна', 'Polia de Tirolesa'),
    # why a Zipline Handle does not hook on (ZiplineSpans.reach), and why a ride stopped (ZiplineTrolley)
    'message.nooktech.zipline_handle.under': ("Stand under the wire rope to hook on", "ワイヤーロープの真下で使うと、引っかけられます", "站在钢丝绳正下方使用才能挂上",
                                               "站在鋼索正下方使用才能掛上", "와이어 로프 바로 아래에서 사용해야 걸 수 있습니다", 'Ponte debajo del cable para engancharte',
                                               'Встаньте под тросом, чтобы зацепиться', 'Fique embaixo do cabo para se prender'),
    'message.nooktech.zipline_handle.out_of_reach': ("The wire rope is out of reach: jump, and use it to catch hold", "ワイヤーロープに手が届きません。ジャンプしてから使ってください",
                                                      "够不着钢丝绳：跳起来再使用", "搆不著鋼索：跳起來再使用", "와이어 로프에 손이 닿지 않습니다. 점프한 뒤 사용하세요",
                                                      'No llegas al cable: salta y úsala para agarrarte', 'До троса не дотянуться: подпрыгните и используйте ручку',
                                                      'O cabo está fora de alcance: pule e use para se agarrar'),
    'message.nooktech.zipline_handle.no_room': ("No room to hang from the wire rope here", "ここではワイヤーロープにぶら下がる隙間がありません", "这里没有挂在钢丝绳上的空间",
                                                 "這裡沒有掛在鋼索上的空間", "여기서는 와이어 로프에 매달릴 공간이 없습니다", 'Aquí no hay sitio para colgarse del cable',
                                                 'Здесь не повиснуть на тросе: мешают блоки', 'Não há espaço para se pendurar no cabo aqui'),
    'message.nooktech.zipline_handle.at_end': ("Too near the end of the wire rope to ride it this way", "この向きに乗るには、ワイヤーロープの端に近すぎます",
                                                "离钢丝绳的尽头太近，无法朝这个方向滑行", "離鋼索的盡頭太近，無法朝這個方向滑行", "이 방향으로 타기에는 와이어 로프 끝에 너무 가깝습니다",
                                                'Demasiado cerca del final del cable para ir en esta dirección', 'Слишком близко к концу троса, чтобы ехать в эту сторону',
                                                'Perto demais do fim do cabo para descer neste sentido'),
    'message.nooktech.zipline_handle.blocked': ('Something is in the way: sneak to let go', '何かに引っかかっています。スニークで手を離します', '有东西挡住了：潜行即可松手',
                                                 '有東西擋住了：潛行即可鬆手', '무언가에 걸렸습니다. 웅크리면 손을 놓습니다', 'Algo te bloquea el paso: agáchate para soltarte',
                                                 "Что-то мешает: крадитесь, чтобы отпустить", 'Algo está no caminho: agache para soltar'),
    'message.nooktech.zipline_handle.nowhere': ('Nowhere to stand here: sneak to let go', 'ここには降りる足場がありません。スニークで手を離します', '这里没有落脚之处：潜行即可松手',
                                                 '這裡沒有落腳之處：潛行即可鬆手', '여기엔 내려설 곳이 없습니다. 웅크리면 손을 놓습니다', 'Aquí no hay dónde pisar: agáchate para soltarte',
                                                 "Здесь некуда встать: крадитесь, чтобы отпустить", 'Não há onde pisar aqui: agache para soltar'),
    'message.nooktech.wire.started': ('Wire started: use it on another pole', '電線を張り始めました。別の電柱に使ってください', '开始拉电线：对另一根电线杆使用', '開始拉電線：對另一根電線桿使用', '전선을 걸었습니다: 다른 전신주에 사용하세요', 'Cable empezado: úsalo en otro poste', 'Провод начат: используйте на другой опоре', 'Fio iniciado: use em outro poste'),
    'message.nooktech.wire.tied': ('Wire tied', '電線をつなぎました', '电线已连接', '電線已連接', '전선을 연결했습니다', 'Cable atado', 'Провод натянут', 'Fio amarrado'),
    'message.nooktech.wire.dropped': ('Wire let go', '電線を外しました', '已放下电线', '已放下電線', '전선을 놓았습니다', 'Cable soltado', 'Провод отпущен', 'Fio solto'),
    'message.nooktech.wire.too_far': ('Too far: a wire reaches 24 blocks', '遠すぎます（電線は24ブロックまで）', '太远了：电线最长 24 格', '太遠了：電線最長 24 格', '너무 멉니다: 전선은 24블록까지', 'Demasiado lejos: el cable llega a 24 bloques', 'Слишком далеко: провод до 24 блоков', 'Longe demais: o fio alcança 24 blocos'),
    'message.nooktech.wire.full': ('No room for another wire on that pole', 'その電柱にはもう電線をつなげません', '那根电线杆已无法再接电线', '那根電線桿已無法再接電線', '그 전신주에는 더 이상 전선을 걸 수 없습니다', 'Ese poste no admite más cables', 'На этой опоре нет места для провода', 'Esse poste não aceita mais fios'),
    'message.nooktech.wire.start_full': ('No room for another wire on the pole it started from', '張り始めた電柱にはもう電線をつなげません', '起点那根电线杆已无法再接电线', '起點那根電線桿已無法再接電線', '처음 건 전신주에는 더 이상 전선을 걸 수 없습니다', 'El poste donde empezó no admite más cables', 'На опоре, с которой начат провод, нет места', 'O poste onde começou não aceita mais fios'),
    'message.nooktech.wire.already': ('These poles are already wired', 'この電柱同士はもう電線でつながっています', '这两根电线杆已经用电线连着了', '這兩根電線桿已經用電線連著了', '이 전신주들은 이미 전선으로 이어져 있습니다', 'Estos postes ya están unidos por un cable', 'Эти опоры уже соединены проводом', 'Estes postes já estão ligados por um fio'),
    'message.nooktech.wire.blocked': ("Something is in the wire's way", '電線の通り道に何かがあります', '电线经过的地方有东西挡着', '電線經過的地方有東西擋著', '전선이 지나갈 자리에 무언가가 있습니다', 'Hay algo en el camino del cable', 'На пути провода что-то есть', 'Há algo no caminho do fio'),
    'message.nooktech.wire.needs': ('This span takes %s Wire Coils', 'この長さには電線が%s本必要です', '这段距离需要 %s 个电线卷', '這段距離需要 %s 個電線捲', '이 거리에는 전선 묶음이 %s개 필요합니다', 'Este tramo necesita %s Rollos de cable', 'Этому пролёту нужно мотков провода: %s', 'Este vão precisa de %s Rolos de Fio'),
    "gui.nooktech.status.no_experience": (
        "Not enough experience",
        "経験値が足りません",
        "经验不足",
        "經驗不足",
        "경험치 부족",
        "Falta experiencia",
        "Недостаточно опыта",
        "Falta experiência",
    ),
    "gui.nooktech.status.no_animals": (
        "No animals ready to feed",
        "餌をあげられる動物がいません",
        "没有可喂的动物",
        "沒有可餵的動物",
        "먹이를 줄 동물이 없음",
        "No hay animales listos",
        "Нет животных для кормления",
        "Nenhum animal pronto",
    ),
    "jei.nooktech.info.auto_brewer": (
        "A brewing stand on power instead of blaze powder that brews a whole recipe chain. Set ingredients in its column of four from the bottom up - nether wart in place 1 at the bottom, a golden carrot in 2, redstone in 3 - and three bottles become Night Vision 8:00 in one go, each brewing using one of the next ingredient up. Click an empty place you do not need to close it, as a Crafter's slot: the potions are done when the next place up is closed or the top is reached, and only then go into the container below, or with none there drop out below (on top, if a block is under it); the next bottles are taken after. An open place left empty is waited for. Each place remembers what it held, and hoppers refill it with that only. Its water tank, filled by a water bucket or by pipe, fills empty glass bottles; water bottles put in brew as they are. Ingredients go in from above, bottles from the sides; a brewing takes twenty seconds, faster at a higher power setting on its screen, which draws more power.",
        "ブレイズパウダーの代わりに電力で動き、レシピの連鎖をまとめて醸造する醸造台です。4つの材料欄に下から順に材料を入れると（一番下の1番にネザーウォート、2番に金のニンジン、3番にレッドストーンダスト）、瓶3本を一度に暗視（8:00）まで仕上げます。1回の醸造ごとに、上へ向かって次の材料を1つ使います。使わない欄は、クラフターのスロットのようにクリックしてふたをします。次の欄にふたがあるか一番上まで来たらポーションは完成し、そこで初めて下の容器に入ります。容器がなければ下に落とします（下がふさがっていれば上に）。そのあと次の瓶を受け入れます。開いたまま空の欄があると、材料が入るまで待ちます。各欄は入っていた材料を覚えていて、ホッパーはその材料だけを補充します。水タンク（水入りバケツかパイプで給水）は空のガラス瓶を水で満たします。水入り瓶を直接入れてもそのまま醸造できます。材料は上から、瓶は横から入れられます。1回の醸造は20秒で、画面の出力設定を上げると電力を多く使って速くなります。",
        "用电力代替烈焰粉、能一次酿完整条配方链的酿造台。在四格材料栏中从下往上放入材料（最下面的第1格放下界疣，第2格金胡萝卜，第3格红石），三个瓶子就能一次酿成夜视药水（8:00），每次酿造往上使用下一种材料。不需要的空格像合成器的槽位一样点击盖上：下一格盖上或到达最上格时药水才算完成，这时才送进下方的容器，没有容器时掉在下方（下方被方块挡住时掉在上面），然后接收下一批瓶子。开着的空格会等待放入材料。每格会记住放过的材料，漏斗只补充这种材料。水箱（用水桶或管道注水）会装满空玻璃瓶；直接放入的水瓶照常酿造。材料从上方放入，瓶子从侧面放入；每次酿造 20 秒，调高界面上的功率设定会更快，耗电也更多。",
        "用電力代替烈焰粉、能一次釀完整條配方鏈的釀造台。在四格材料欄中從下往上放入材料（最下面的第1格放地獄疙瘩，第2格金胡蘿蔔，第3格紅石），三個瓶子就能一次釀成夜視藥水（8:00），每次釀造往上使用下一種材料。不需要的空格像合成器的欄位一樣點擊蓋上：下一格蓋上或到達最上格時藥水才算完成，這時才送進下方的容器，沒有容器時掉在下方（下方被方塊擋住時掉在上面），然後接收下一批瓶子。開著的空格會等待放入材料。每格會記住放過的材料，漏斗只補充這種材料。水箱（用水桶或管道注水）會裝滿空玻璃瓶；直接放入的水瓶照常釀造。材料從上方放入，瓶子從側面放入；每次釀造 20 秒，調高介面上的功率設定會更快，耗電也更多。",
        "블레이즈 가루 대신 전력으로 움직이며 레시피 연쇄를 한 번에 양조하는 양조기입니다. 네 칸의 재료 칸에 아래에서부터 재료를 넣으면(맨 아래 1번에 네더 사마귀, 2번에 황금 당근, 3번에 레드스톤) 병 3개를 한 번에 야간 투시(8:00)로 만들며, 양조할 때마다 위로 올라가며 다음 재료를 하나 씁니다. 쓰지 않는 빈 칸은 제작기 슬롯처럼 클릭해 닫습니다. 다음 칸이 닫혀 있거나 맨 위에 이르면 비로소 물약이 완성되어 아래 컨테이너에 들어가고, 없으면 아래로 떨어뜨립니다(아래가 막혀 있으면 위로). 그 뒤 다음 병을 받습니다. 열린 빈 칸은 재료가 들어올 때까지 기다립니다. 각 칸은 넣었던 재료를 기억해, 호퍼는 그 재료만 채웁니다. 물탱크(물 양동이나 파이프로 급수)는 빈 유리병을 물로 채우며, 물병을 직접 넣어도 그대로 양조합니다. 재료는 위에서, 병은 옆에서 넣습니다. 한 번 양조에 20초이며, 화면의 출력 설정을 올리면 전력을 더 써서 빨라집니다.",
        "Un soporte para pociones con energía en vez de polvo de blaze que prepara una cadena de recetas entera. Pon ingredientes en su columna de cuatro de abajo arriba - verruga del Nether en el hueco 1 de abajo, zanahoria dorada en el 2, redstone en el 3 - y tres frascos se vuelven Visión nocturna 8:00 de una vez, usando cada preparación uno del siguiente ingrediente hacia arriba. Haz clic en un hueco vacío que no necesites para taparlo, como la ranura de un fabricador: las pociones están listas cuando el siguiente hueco está tapado o se llega arriba, y solo entonces van al contenedor de abajo o, si no hay ninguno, caen por debajo (o encima, si hay un bloque debajo); después se toman los siguientes frascos. Un hueco abierto y vacío se espera. Cada hueco recuerda lo que tenía, y las tolvas solo lo rellenan con eso. Su depósito de agua, llenado con un cubo o por tubería, llena los frascos de cristal vacíos; los frascos de agua se preparan tal cual. Los ingredientes entran por arriba y los frascos por los lados; una preparación dura veinte segundos, menos con más potencia en su pantalla, a más energía.",
        "Зельеварка на энергии вместо огненного порошка, которая варит целую цепочку рецептов. Положите ингредиенты в её столбец из четырёх ячеек снизу вверх — незерский нарост в нижнюю ячейку 1, золотую морковь во 2, редстоун в 3 — и три бутылочки сразу станут зельем ночного зрения 8:00, каждая варка тратит один следующий ингредиент выше. Ненужную пустую ячейку закройте щелчком, как ячейку сборщика: зелья готовы, когда следующая ячейка закрыта или достигнут верх, и лишь тогда уходят в контейнер снизу, а если его нет — выпадают вниз (или сверху, если снизу блок); затем берутся следующие бутылочки. Открытую пустую ячейку машина ждёт. Каждая ячейка помнит, что в ней было, и воронки пополняют только этим. Бак для воды, наполняемый ведром или трубой, наполняет пустые бутылочки; бутылочки с водой варятся как есть. Ингредиенты подаются сверху, бутылочки сбоку; варка длится двадцать секунд, быстрее при большей мощности на её экране, с большим расходом.",
        "Um suporte de poções com energia em vez de pó de blaze que prepara uma cadeia de receitas inteira. Coloque ingredientes na sua coluna de quatro de baixo para cima - fungo do Nether no espaço 1 de baixo, cenoura dourada no 2, redstone no 3 - e três frascos viram Visão noturna 8:00 de uma vez, cada preparo usando um do próximo ingrediente acima. Clique num espaço vazio que não precise para tampá-lo, como o espaço de uma Bancada Automática: as poções ficam prontas quando o próximo espaço está tampado ou chega ao topo, e só então vão para o recipiente abaixo ou, sem nenhum, caem por baixo (ou em cima, se houver um bloco embaixo); depois os próximos frascos são aceitos. Um espaço aberto e vazio é esperado. Cada espaço lembra o que tinha, e o funil só o reabastece com isso. O tanque de água, enchido com balde ou por cano, enche os frascos de vidro vazios; frascos de água são preparados como estão. Os ingredientes entram por cima e os frascos pelos lados; um preparo leva vinte segundos, menos com mais potência na tela, com mais energia.",
    ),
    "jei.nooktech.info.enchanter": (
        "Enchants an item or a book as an Enchanting Table's third choice does at the table's top level, 30, with no bookshelves round it: its bookshelves are built in. A job takes three lapis lazuli and the three levels a player of level 30 would pay, in Nookworks' Liquid Experience (6,120 mB), piped in by Experience Pipe or poured in from a bucket or bottle. It works on power; what it enchants goes into the container below, or with none there drops below (on top, if a block is under it). Broken, it keeps its liquid experience in its item.",
        "アイテムや本に、エンチャントテーブルの最高レベル（30）での3番目の選択肢と同じようにエンチャントします。本棚は機械に組み込まれているので、周りに置く必要はありません。1回にラピスラズリ3個と、レベル30のプレイヤーが払う3レベル分の経験値を、Nookworksの液体経験値で使います（6,120 mB）。液体経験値は経験値パイプで送るか、バケツや瓶で注ぎます。電力で動き、エンチャントした物は下の容器に入り、なければ下に落とします（下がふさがっていれば上に）。壊しても液体経験値はアイテムに残ります。",
        "以附魔台最高等级（30 级）第三个选项的方式为物品或书附魔，周围无需书架：书架已装在机器里。每次消耗三个青金石，以及 30 级的玩家需支付的三级经验，以 Nookworks 液态经验支付（6,120 mB），用经验管道送入，或用桶、瓶倒入。靠电力运转；附魔后的物品进入下方容器，没有容器时掉在下方（下方被方块挡住时掉在上面）。破坏后液态经验会保留在物品中。",
        "以附魔台最高等級（30 級）第三個選項的方式為物品或書附魔，周圍不需要書櫃：書櫃已裝在機器裡。每次消耗三個青金石，以及 30 級的玩家需支付的三級經驗，以 Nookworks 液態經驗支付（6,120 mB），用經驗管道送入，或用桶、瓶倒入。靠電力運轉；附魔後的物品進入下方容器，沒有容器時掉在下方（下方被方塊擋住時掉在上面）。破壞後液態經驗會保留在物品中。",
        "아이템이나 책에 마법 부여대 최고 레벨(30)의 세 번째 선택지처럼 마법을 부여합니다. 책장은 기계에 들어 있어 주변에 둘 필요가 없습니다. 한 번에 청금석 3개와, 30레벨 플레이어가 내는 3레벨분의 경험치를 Nookworks 액체 경험치로 씁니다(6,120mB). 액체 경험치는 경험치 파이프로 넣거나 양동이나 병으로 붓습니다. 전력으로 움직이며, 결과물은 아래 컨테이너에 들어가고, 없으면 아래로 떨어뜨립니다(아래가 막혀 있으면 위로). 부숴도 액체 경험치는 아이템에 남습니다.",
        "Encanta un objeto o un libro como la tercera opción de una mesa de encantamientos en su nivel máximo, 30, sin librerías alrededor: las lleva dentro. Cada trabajo gasta tres lapislázulis y los tres niveles que pagaría un jugador de nivel 30, en experiencia líquida de Nookworks (6.120 mB), llevada por Tubería de experiencia o vertida con un cubo o un frasco. Funciona con energía; lo encantado va al contenedor de abajo o, si no hay ninguno, cae por debajo (o encima, si hay un bloque debajo). Al romperla, guarda su experiencia líquida en el objeto.",
        "Зачаровывает предмет или книгу как третий вариант чародейского стола на его высшем уровне, 30, без книжных полок вокруг: они встроены в машину. Работа тратит три лазурита и три уровня, которые заплатил бы игрок 30-го уровня, жидким опытом Nookworks (6 120 mB): по трубе опыта или влитым из ведра или бутылочки. Работает на энергии; результат уходит в контейнер снизу, а без него выпадает вниз (или сверху, если снизу блок). Сломанный, он сохраняет жидкий опыт в предмете.",
        "Encanta um item ou livro como a terceira opção de uma mesa de encantamentos no nível máximo, 30, sem estantes ao redor: elas vêm embutidas. Cada trabalho gasta três lápis-lazúlis e os três níveis que um jogador de nível 30 pagaria, em Experiência Líquida de Nookworks (6.120 mB), levada por Cano de Experiência ou despejada com um balde ou frasco. Funciona com energia; o resultado vai para o recipiente abaixo ou, sem nenhum, cai por baixo (ou em cima, se houver um bloco embaixo). Quebrada, guarda a Experiência Líquida no item.",
    ),
    'jei.nooktech.info.feeder': ('A trough with a feed hopper over it. Every five seconds it feeds the grown animals within four blocks, a pair of a kind at a time, so they breed - while there are fewer than sixteen of that kind round it. It feeds as a player does: an animal that must be tamed is fed only once tame, and on what breeds it (golden carrots for a horse). It takes only animal food. No power needed.', '餌ホッパー付きの餌桶です。5秒ごとに、周囲4ブロック以内の大人の動物に同じ種類を2匹ずつ餌をあげて繁殖させます。その種類が周りに16匹以上いると与えません。プレイヤーが手であげるのと同じなので、飼いならす必要がある動物は飼いならしてから、繁殖する餌（馬には金のニンジン）であげます。入れられるのは動物の餌だけです。電力は不要です。', '带饲料斗的饲料槽。每 5 秒给周围 4 格内的成年动物喂食，每次喂同种的两只，让它们繁殖；周围同种动物达到 16 只时停止。它像玩家亲手喂食一样：需要驯服的动物驯服后才喂，并喂能让它繁殖的食物（马喂金胡萝卜）。只能放入动物的食物。不需要电力。', '帶飼料斗的飼料槽。每 5 秒餵食周圍 4 格內的成年動物，每次餵同種的兩隻，讓牠們繁殖；周圍同種動物達到 16 隻時停止。它像玩家親手餵食一樣：需要馴服的動物馴服後才餵，並餵能讓牠繁殖的食物（馬餵金胡蘿蔔）。只能放入動物的食物。不需要電力。', '사료 호퍼가 달린 여물통입니다. 5초마다 주변 4블록 안의 다 자란 동물에게 같은 종류를 두 마리씩 먹이를 주어 번식시킵니다. 그 종류가 주변에 16마리 이상이면 주지 않습니다. 플레이어가 손으로 주듯이 주므로, 길들여야 하는 동물은 길들인 뒤에, 번식하는 먹이(말에게는 황금 당근)로 줍니다. 동물 먹이만 넣을 수 있습니다. 전력은 필요 없습니다.', 'Un abrevadero con una tolva de pienso encima. Cada cinco segundos da de comer a los animales adultos a cuatro bloques, de dos en dos de cada especie, para que críen, mientras haya menos de dieciséis de esa especie. Los alimenta como un jugador: a un animal que hay que domesticar, solo ya domesticado, y con lo que lo hace criar (zanahorias doradas para un caballo). Solo admite comida de animales. Sin energía.', 'Кормушка с бункером для корма над ней. Каждые пять секунд она кормит взрослых животных в четырёх блоках, по паре каждого вида, чтобы они размножались, пока их меньше шестнадцати. Кормит как игрок: животное, которое нужно приручить, — только приручённым и тем, от чего оно размножается (лошадь — золотой морковью). Принимает только корм для животных. Без энергии.', 'Um cocho com um funil de ração em cima. A cada cinco segundos alimenta os animais adultos a quatro blocos, em pares de cada espécie, para procriarem, enquanto houver menos de dezesseis daquela espécie. Alimenta como um jogador: um animal que precisa ser domado, só depois de domado, e com o que o faz procriar (cenouras douradas para um cavalo). Só aceita comida de animais. Sem energia.'),
    'jei.nooktech.info.wire_drawer': (
        "Draws an ingot into wire through a diamond die, two capstans hauling it: a copper ingot into four Copper Wire, an iron ingot into four Iron Wire, two seconds an ingot at 20 FE/t. A speed gear in its fitting turns the capstans faster, at more power. The wire goes into the container below; with none there it drops it below (on top, if a block is under it). Three Copper Wire covered with dried kelp make a Wire Coil; Iron Wire twisted with string makes Wire Ropes.",
        "インゴットをダイヤモンドのダイスに通し、2つのキャプスタンで引いて線にします。銅インゴット1個から銅線を4本、鉄インゴット1個から鉄線を4本、1個2秒・20 FE/tで作ります。加速ギアを入れるとキャプスタンが速く回り、電力を多く使ってさらに速くなります。できた線は下の容器に入り、なければ下に落とします（下がふさがっていれば上に）。銅線3本を乾燥した昆布で覆うと電線に、鉄線を糸とより合わせるとワイヤーロープになります。",
        "让锭穿过钻石拉丝模，由两个绞盘牵引拉成线：一个铜锭拉成4根铜线，一个铁锭拉成4根铁丝，每个锭2秒，耗电 20 FE/t。装上加速齿轮后绞盘转得更快，耗电也更多。拉出的线进入下方的容器；没有容器时掉在下方（下方被方块挡住时掉在上面）。3根铜线用干海带包覆可做成电线卷；铁丝与线绞在一起可做成钢丝绳。",
        "讓錠穿過鑽石拉絲模，由兩個絞盤牽引拉成線：一個銅錠拉成4根銅線，一個鐵錠拉成4根鐵絲，每個錠2秒，耗電 20 FE/t。裝上加速齒輪後絞盤轉得更快，耗電也更多。拉出的線進入下方的容器；沒有容器時掉在下方（下方被方塊擋住時掉在上面）。3根銅線用海帶乾包覆可做成電線捲；鐵絲與線絞在一起可做成鋼索。",
        "주괴를 다이아몬드 다이스에 통과시키고 캡스턴 두 개로 끌어 선으로 뽑습니다. 구리 주괴 1개로 구리선 4개, 철 주괴 1개로 철사 4개를 주괴 하나에 2초, 20 FE/t로 만듭니다. 가속 기어를 넣으면 캡스턴이 빨리 돌아 전력을 더 써서 더 빨라집니다. 뽑은 선은 아래 상자로 들어가고, 없으면 아래로 떨어뜨립니다(아래가 막혀 있으면 위로). 구리선 3개를 말린 켈프로 감싸면 전선 묶음이 되고, 철사를 실과 꼬면 와이어 로프가 됩니다.",
        "Estira un lingote en alambre a través de una hilera de diamante, tirado por dos cabrestantes: un lingote de cobre da cuatro Alambres de cobre, y un lingote de hierro, cuatro Alambres de hierro, en dos segundos cada uno a 20 FE/t. Un engranaje acelerador hace girar más rápido los cabrestantes, con más energía. El alambre va al contenedor de abajo; si no hay ninguno, lo suelta por debajo (o encima, si hay un bloque debajo). Tres Alambres de cobre cubiertos de algas secas hacen un Rollo de cable; el Alambre de hierro trenzado con hilo hace Cables de acero.",
        "Протягивает слиток в проволоку через алмазную фильеру, тянут её два барабана: медный слиток даёт 4 шт. медной проволоки, железный — 4 шт. железной, по две секунды на слиток при 20 FE/t. Ускоряющая шестерня крутит барабаны быстрее при большем расходе. Проволока уходит в контейнер снизу; если его нет, выпадает вниз (или сверху, если снизу блок). 3 шт. медной проволоки, обёрнутые сушёной ламинарией, дают моток провода; железная проволока, свитая с нитью, — стальные тросы.",
        "Estira um lingote em fio através de uma fieira de diamante, puxado por dois cabrestantes: um lingote de cobre dá quatro Fios de Cobre, e um lingote de ferro, quatro Arames de Ferro, em dois segundos cada a 20 FE/t. Uma engrenagem aceleradora faz os cabrestantes girarem mais rápido, com mais energia. O fio vai para o recipiente abaixo; sem nenhum ali, ela o solta abaixo de si (ou em cima, se houver um bloco embaixo). Três Fios de Cobre cobertos com Algas Secas fazem um Rolo de Fio; Arame de Ferro trançado com linha faz Cabos de Aço.",
    ),
    "jei.nooktech.info.pumpkin_carver": (
        "Carves pumpkins on a little power: put a pumpkin in, and out of its bottom - into the container below, or dropped out under it - come a Carved Pumpkin and five Pumpkin Seeds, one more than shears give. Forty ticks a pumpkin at 8 FE/t; a speed gear makes it faster, at the gears' power. On its lid the pumpkin stands on a turntable: the knife at the back cuts its face, and the table turns it round to show it. Hoppers and Long Hoppers feed it from above or the sides, a Loading Arm from a Conveyor Belt.",
        "少しの電力でカボチャをくり抜きます。カボチャを入れると、下からくり抜かれたカボチャとカボチャの種5個（ハサミより1個多い）が出ます。下にチェストなどがあればそこへ入れ、なければ下に落とします。1個40ティック・8 FE/tで、加速ギアを入れると速くなります（電力は加速ギアの倍率どおり）。ふたの上の回転台にカボチャが乗り、奥のナイフが顔を彫ると、台が回って顔を見せます。上や横からはホッパーやロングホッパーで、ベルトコンベアからはローディングアームで入れられます。",
        "用少量电力雕刻南瓜：放入南瓜，底部就会出来一个雕刻过的南瓜和五颗南瓜种子（比剪刀多一颗）——下方有容器就送进去，没有就掉在下面。每个南瓜 40 刻，8 FE/t；装入加速齿轮会更快，耗电按加速齿轮的倍率。顶盖上的南瓜站在转台上：后面的刀刻出脸，转台再把它转过来展示。可以用漏斗或长漏斗从上方或侧面送入，也可以用装料机械臂从传送带送入。",
        "用少量電力雕刻南瓜：放入南瓜，底部就會出來一個雕刻過的南瓜和五顆南瓜種子（比剪刀多一顆）——下方有容器就送進去，沒有就掉在下面。每個南瓜 40 刻，8 FE/t；裝入加速齒輪會更快，耗電按加速齒輪的倍率。頂蓋上的南瓜站在轉台上：後面的刀刻出臉，轉台再把它轉過來展示。可以用漏斗或長漏斗從上方或側面送入，也可以用裝料機械臂從輸送帶送入。",
        "적은 전력으로 호박을 조각합니다. 호박을 넣으면 아래로 조각된 호박과 호박씨 5개(가위보다 1개 많음)가 나옵니다. 아래에 상자 등이 있으면 그리로 넣고, 없으면 아래에 떨어뜨립니다. 1개에 40틱, 8 FE/t이며, 가속 기어를 넣으면 빨라집니다(전력은 가속 기어의 배율대로). 뚜껑 위 회전대에 호박이 올라가고, 뒤쪽 칼이 얼굴을 새기면 회전대가 돌아 얼굴을 보여 줍니다. 위나 옆에서는 호퍼나 롱 호퍼로, 컨베이어 벨트에서는 로딩 암으로 넣을 수 있습니다.",
        "Talla calabazas con poca energía: mete una calabaza y por abajo - al contenedor de debajo, o soltadas debajo - salen una calabaza tallada y cinco semillas de calabaza, una más que con tijeras. Cuarenta tics por calabaza a 8 FE/t; un engranaje acelerador la hace más rápida, con la energía de los engranajes. Sobre su tapa la calabaza está en un plato giratorio: el cuchillo del fondo le talla la cara y el plato la gira para enseñarla. La alimentan tolvas y Tolvas largas desde arriba o los lados, y un Brazo cargador desde una Cinta transportadora.",
        "Вырезает тыквы на малой мощности: положите тыкву, и снизу — в контейнер под ним или просто вниз — выходят вырезанная тыква и пять семян тыквы, на одно больше, чем дают ножницы. Сорок тиков на тыкву при 8 FE/t; ускоряющая шестерня делает его быстрее, с расходом энергии шестерён. На его крышке тыква стоит на поворотном столе: нож сзади вырезает ей лицо, а стол поворачивает её, чтобы показать. Его кормят воронки и длинные воронки сверху или сбоку, а загрузочная рука — с конвейерной ленты.",
        "Esculpe abóboras com pouca energia: ponha uma abóbora e por baixo - no recipiente de baixo, ou soltas embaixo - saem uma abóbora esculpida e cinco sementes de abóbora, uma a mais que com tesoura. Quarenta ticks por abóbora a 8 FE/t; uma engrenagem aceleradora o deixa mais rápido, com a energia das engrenagens. Na tampa, a abóbora fica num prato giratório: a faca do fundo esculpe o rosto e o prato a gira para mostrá-lo. Um Funil ou um Funil Longo o alimenta de cima ou dos lados, e um Braço Carregador de uma Esteira Transportadora.",
    ),
    'jei.nooktech.info.auto_crafter': (
        "A crafting table that works by itself, on power. Set its pattern in its screen: click an item from your inventory onto a cell of the grid to set a copy of it there (nothing is taken), click with an empty hand to clear a cell, or press JEI's + on a crafting recipe to set the whole pattern. The game's own crafting recipes say what it makes, shown faded in its output. Feed it from above or the sides: each cell's stock takes only that cell's item, spread evenly over the cells that take the same. With a full set in stock it crafts one every second at 10 FE/t; a speed gear in its fitting strokes its arm faster, at more power. What it makes, and what a recipe leaves (a cake's buckets), goes into the container below, as does stock a changed pattern no longer uses; with none there it drops them below (on top, if a block is under it). A comparator reads how full its stock is.",
        "電力でひとりでに動く作業台です。画面でパターンを決めます：インベントリのアイテムを格子のマスにクリックするとその写しが置かれ（アイテムは減りません）、何も持たずにクリックするとマスが空きます。JEIのクラフトレシピで＋を押すと、パターン全体が決まります。何ができるかはバニラのクラフトレシピで決まり、出力スロットに薄く表示されます。材料は上か横から入れます。各マスの在庫スロットにはそのマスのアイテムだけが入り、同じアイテムのマスに均等に分かれます。在庫が1セットそろうと、10 FE/tで1秒に1個作ります。加速ギアを入れるとアームが速く動き、電力を多く使ってさらに速くなります。できた物と、レシピが残す物（ケーキのバケツなど）は下の容器に入り、なければ下に落とします（下がふさがっていれば上に）。パターンを変えて使わなくなった在庫も下へ出します。コンパレーターで在庫の量を読めます。",
        "靠电力自动运转的工作台。在界面里设定图样：把物品栏里的物品点到格子的某一格上，就会放上它的副本（物品不会减少），空手点击则清空该格；在 JEI 的合成配方上按＋可设定整个图样。合成什么由原版合成配方决定，并以淡色显示在输出槽中。材料从上方或侧面送入：每格的库存槽只收该格的物品，同种物品会平均分到各格。库存凑齐一套时，以 10 FE/t 每秒合成一个；装上加速齿轮后机械臂动得更快，耗电也更多。成品以及配方留下的东西（如蛋糕的桶）进入下方的容器，改了图样后用不到的库存也一样；没有容器时掉在下方（下方被方块挡住时掉在上面）。比较器可读出库存的多少。",
        "靠電力自動運轉的工作台。在介面裡設定圖樣：把物品欄裡的物品點到格子的某一格上，就會放上它的副本（物品不會減少），空手點擊則清空該格；在 JEI 的合成配方上按＋可設定整個圖樣。合成什麼由原版合成配方決定，並以淡色顯示在輸出槽中。材料從上方或側面送入：每格的庫存槽只收該格的物品，同種物品會平均分到各格。庫存湊齊一套時，以 10 FE/t 每秒合成一個；裝上加速齒輪後機械臂動得更快，耗電也更多。成品以及配方留下的東西（如蛋糕的桶）進入下方的容器，改了圖樣後用不到的庫存也一樣；沒有容器時掉在下方（下方被方塊擋住時掉在上面）。比較器可讀出庫存的多少。",
        "전력으로 저절로 움직이는 제작대입니다. 화면에서 패턴을 정합니다. 보관함의 아이템을 격자의 칸에 클릭하면 그 사본이 놓이고(아이템은 줄지 않습니다), 빈손으로 클릭하면 칸이 비워집니다. JEI의 제작 레시피에서 +를 누르면 패턴 전체가 정해집니다. 무엇을 만드는지는 바닐라 제작 레시피가 정하며, 출력 칸에 흐리게 보입니다. 재료는 위나 옆에서 넣습니다. 각 칸의 재고 칸에는 그 칸의 아이템만 들어가고, 같은 아이템의 칸에 고르게 나뉩니다. 재고가 한 벌 모이면 10 FE/t로 1초에 하나씩 만듭니다. 가속 기어를 넣으면 팔이 빨리 움직여 전력을 더 써서 더 빨라집니다. 만든 것과 레시피가 남기는 것(케이크의 양동이 등)은 아래 컨테이너로 들어가며, 패턴을 바꿔 쓰지 않게 된 재고도 아래로 내보냅니다. 컨테이너가 없으면 아래로 떨어뜨립니다(아래가 막혀 있으면 위로). 비교기로 재고의 양을 읽을 수 있습니다.",
        "Una mesa de trabajo que funciona sola, con energía. Fija su patrón en su pantalla: haz clic con un objeto de tu inventario en una casilla de la cuadrícula para poner allí una copia (no se gasta nada), haz clic con la mano vacía para vaciar una casilla, o pulsa el + de JEI en una receta de fabricación para fijar el patrón entero. Lo que fabrica lo dicen las recetas de fabricación del juego, y se ve tenue en su salida. Aliméntala por arriba o por los lados: el almacén de cada casilla solo admite el objeto de esa casilla, repartido por igual entre las casillas que admiten el mismo. Con un juego completo en el almacén fabrica uno cada segundo a 10 FE/t; un engranaje acelerador mueve su brazo más rápido, con más energía. Lo que fabrica, y lo que deja una receta (los cubos de una tarta), va al contenedor de abajo, igual que el almacén que un patrón cambiado ya no usa; si no hay ninguno, lo suelta por debajo (o encima, si hay un bloque debajo). Un comparador lee lo lleno que está su almacén.",
        "Верстак, который работает сам, на энергии. Узор задаётся на его экране: щёлкните предметом из инвентаря по клетке сетки, чтобы поставить туда его копию (предмет не тратится), щёлкните пустой рукой, чтобы очистить клетку, или нажмите «+» JEI на рецепте крафта, чтобы задать весь узор. Что получится, решают обычные рецепты крафта; результат виден бледным в выходной ячейке. Подавайте сверху или сбоку: запас каждой клетки принимает только её предмет, поровну по клеткам с тем же предметом. С полным набором в запасе он делает одну вещь в секунду при 10 FE/t; ускоряющая шестерня двигает его руку быстрее при большем расходе. Сделанное и то, что оставляет рецепт (вёдра от торта), уходит в контейнер снизу; туда же уходит запас, который изменённый узор больше не берёт. Если контейнера нет, всё выпадает вниз (или сверху, если снизу блок). Компаратор показывает, насколько полон запас.",
        "Uma bancada de trabalho que funciona sozinha, com energia. Defina o padrão na tela dela: clique com um item do inventário numa casa da grade para pôr ali uma cópia (nada é gasto), clique com a mão vazia para limpar uma casa, ou aperte o + do JEI numa receita de fabricação para definir o padrão inteiro. O que ela faz é decidido pelas receitas de fabricação do jogo e aparece esmaecido na saída. Abasteça por cima ou pelos lados: o estoque de cada casa só aceita o item daquela casa, dividido por igual entre as casas que aceitam o mesmo. Com um conjunto completo no estoque ela fabrica um por segundo a 10 FE/t; uma engrenagem aceleradora move o braço mais rápido, com mais energia. O que ela faz, e o que a receita deixa (os baldes de um bolo), vai para o recipiente abaixo, assim como o estoque que um padrão mudado não usa mais; sem nenhum ali, ela os solta abaixo de si (ou em cima, se houver um bloco embaixo). Um comparador lê o quanto o estoque está cheio.",
    ),
    'jei.nooktech.info.loading_arm': (
        "Set on a machine that stands on a Conveyor Belt - Nookworks' processing machines and generators, the Electric Sifter, Wire Drawer, Auto Crafter, Auto Brewer, Enchanter and the like; not sorters or batteries - it reaches back over the machine's edge to the belt before it, picks up what the machine takes - ores for an Electric Furnace - one at a time, or a handful as big as the machine is made faster (up to sixteen at x16), and drops it into the machine's top. It works on a machine at a belt's corner too. What the machine has no use for rides on under it, and what the machine makes drops out of its foot onto the belt and is carried on. While the arm is busy, the belt before it holds what it carries at its end, so nothing slips by. Each swing takes a little of the machine's own power. It takes the machine's top, so lay a works out along the floor. Taken from under it, the machine drops the arm. On a machine two blocks high, as Nookworks' Recycler, it drops in at the top and lets its claw down to the belt on a wire.",
        "ベルトコンベアの上に置いた機械（Nookworksの加工機や発電機、電動ふるい機、伸線機、電動作業台、ポーション自動醸造機、エンチャント機など。ソーターや蓄電池などは除く）に載せると、機械の縁から手前のベルトへ腕を伸ばし、その機械が受け取れる物（電気炉なら鉱石など）を、機械の速さに合わせて1個から最大16個ずつ拾って上から入れます。ベルトの角に置いた機械でも働きます。機械が使わない物はそのまま下を通り抜け、機械が作った物は機械の底からベルトに落ちて運ばれていきます。アームが作業している間、手前のベルトは運んできた物を端で止めて待たせるので、すり抜けることはありません。1回動くたびに、機械自身の電力を少し使います。機械の上をふさぐので、工場は床に沿って横に広げて組みます。下の機械を外すと、アームも外れて落ちます。Nookworksのリサイクラーのような2ブロックの高さの機械では、上から入れ、つかみ具をワイヤーでベルトまで下ろします。",
        "放在立于传送带上的机器（Nookworks 的加工机器和发电机、电动筛分机、拉丝机、自动工作台、自动酿造机、附魔机等；分拣器、蓄电池之类除外）顶上时，会从机器边缘把手臂伸到前一段传送带，拾起该机器能接收的东西（电炉就是矿石等）——一次一个，机器加速后一次拾起一把，最多 16 个（×16 时）——从机器顶部放进去。放在传送带转角处的机器也能用。机器用不上的东西从下面继续通过，机器做出的东西从机器底部落到传送带上被运走。机械臂工作期间，前一段传送带会把运来的东西停在末端等待，不会漏过。每动一次都会消耗机器自身的少量电力。它占用机器顶部，所以工厂要沿着地面横向铺开。拿走下面的机器，机械臂也会掉下来。在 Nookworks 的回收机这类两格高的机器上，它从顶部放入，并用钢丝把爪子放到传送带上。",
        "放在立於輸送帶上的機器（Nookworks 的加工機器和發電機、電動篩分機、拉絲機、自動工作台、自動釀造機、附魔機等；分類器、蓄電池之類除外）頂上時，會從機器邊緣把手臂伸到前一段輸送帶，拾起該機器能接收的東西（電爐就是礦石等）——一次一個，機器加速後一次拾起一把，最多 16 個（×16 時）——從機器頂部放進去。放在輸送帶轉角處的機器也能用。機器用不上的東西從下面繼續通過，機器做出的東西從機器底部落到輸送帶上被運走。機械臂工作期間，前一段輸送帶會把運來的東西停在末端等待，不會漏過。每動一次都會消耗機器自身的少量電力。它佔用機器頂部，所以工廠要沿著地面橫向鋪開。拿走下面的機器，機械臂也會掉下來。在 Nookworks 的回收機這類兩格高的機器上，它從頂部放入，並用鋼絲把爪子放到輸送帶上。",
        "컨베이어 벨트 위에 놓인 기계(Nookworks의 가공 기계와 발전기, 전동 체질기, 신선기, 자동 제작대, 자동 양조기, 마법 부여기 등. 분류기, 축전지 등은 제외) 위에 올리면, 기계 가장자리에서 앞쪽 벨트로 팔을 뻗어 그 기계가 받을 수 있는 것(전기 화로라면 광석 등)을 기계의 속도에 맞춰 1개에서 최대 16개씩 집어 기계 위에서 넣습니다. 벨트 모퉁이에 놓인 기계에서도 일합니다. 기계가 쓰지 않는 것은 그대로 아래를 지나가고, 기계가 만든 것은 기계 바닥에서 벨트로 떨어져 운반됩니다. 암이 일하는 동안 앞쪽 벨트는 나르던 것을 끝에서 멈춰 기다리게 하므로 빠져나가는 일이 없습니다. 한 번 움직일 때마다 기계 자체의 전력을 조금 씁니다. 기계 위를 차지하므로 공장은 바닥을 따라 옆으로 넓혀 짓습니다. 아래 기계를 치우면 팔도 떨어집니다. Nookworks의 재활용기처럼 두 블록 높이의 기계에서는 위에서 넣고, 집게를 와이어로 벨트까지 내립니다.",
        "Colocado sobre una máquina que esté en una Cinta transportadora - las máquinas de proceso y generadores de Nookworks, el Tamiz eléctrico, la Trefiladora, la Mesa de trabajo automática, el Soporte mecánico, la Encantadora y similares; no clasificadores ni baterías - estira el brazo por encima del borde de la máquina hasta la cinta anterior, toma lo que la máquina acepta - menas para un Horno eléctrico - de uno en uno, o un puñado tan grande como más rápida se haya hecho la máquina (hasta dieciséis a x16), y lo echa por arriba. También sirve con una máquina en la esquina de una cinta. Lo que la máquina no usa sigue por debajo, y lo que la máquina produce cae de su base a la cinta y sigue su camino. Mientras el brazo trabaja, la cinta anterior detiene lo que lleva en su extremo, así que nada se escapa. Cada movimiento gasta un poco de la energía de la propia máquina. Ocupa la parte de arriba de la máquina, así que la fábrica se extiende por el suelo. Si se quita la máquina de debajo, el brazo cae. En una máquina de dos bloques de alto, como la Recicladora de Nookworks, echa por arriba y baja su garra hasta la cinta con un cable.",
        "Поставленная на машину, стоящую на конвейерной ленте (машины обработки и генераторы Nookworks, электрическое сито, волочильный станок, автоматический верстак, автозельеварка, зачаровыватель и подобные; не сортировщики и аккумуляторы), она тянется через край машины к ленте перед ней, берёт то, что машина принимает (руду для электропечи), — по одному или горстью тем больше, чем быстрее сделана машина (до шестнадцати при x16), — и бросает в машину сверху. Работает и у машины на углу ленты. Ненужное машине едет дальше под ней, а сделанное машиной падает из её низа на ленту и уезжает. Пока рука занята, лента перед ней держит привезённое у своего конца, так что ничего не проскочит. Каждый взмах берёт немного энергии самой машины. Она занимает верх машины, так что цех строят вширь по полу. Если убрать машину из-под руки, рука падает. На машине высотой в два блока, как Утилизатор Nookworks, она бросает сверху и спускает захват к ленте на тросе.",
        "Colocado sobre uma máquina que esteja numa esteira - as máquinas de processamento e geradores de Nookworks, a peneira elétrica, a trefiladora, a bancada elétrica, o suporte mecânico, a encantadora e afins; não classificadores nem baterias - ele estica o braço por cima da borda da máquina até a esteira anterior, pega o que a máquina aceita - minérios para uma Fornalha Elétrica - um de cada vez, ou um punhado tão grande quanto mais rápida a máquina for feita (até dezesseis a x16), e põe por cima. Também funciona com uma máquina na curva de uma esteira. O que a máquina não usa segue por baixo, e o que a máquina produz cai da base dela na esteira e segue adiante. Enquanto o braço trabalha, a esteira anterior segura o que leva na ponta, então nada escapa. Cada movimento gasta um pouco da energia da própria máquina. Ele ocupa o topo da máquina, então a fábrica se espalha pelo chão. Tirada a máquina de baixo, o braço cai. Numa máquina de dois blocos de altura, como a Recicladora do Nookworks, ele solta por cima e desce a garra até a esteira num cabo.",
    ),
    'jei.nooktech.info.utility_pole': ("Power along wires, pole to pole. Set down on the ground, a pole stands three blocks high - one pole, which comes down whole and is given back once; set on a pole, it adds one block. Poles joined by wires, and poles stacked on one another, are one line: power put into any pole - from a generator or cable beside it, or from what it stands on - goes straight out to what the line's poles stand on and to the machines and batteries beside the foot of each, shared fairly, up to 2,000 FE/t at each pole, however long the line. A short cable drawn from the foot shows each one it feeds; Nookworks' Energy Cable beside a pole's foot is drawn into it, and the line works both ways there: power comes in from that cable's network and goes out to it, but never back out of the face it came in at. Power that came up a pole is not sent back down it. Use a Wire Coil on one pole, then on another within 24 blocks, to string a wire: it takes a coil for every 8 blocks it runs, needs a clear way, and a pole holds four. Strike the wire you look at, or use shears on it, and it comes down, all its coils given back; a pole broken lets its wires down.", "電線で電柱から電柱へ電力を送ります。地面に置くと3ブロックの高さの電柱が立ち（1本の電柱として扱い、どこを壊しても丸ごと外れて1本戻ります）、電柱の上に置くと1ブロックずつ伸びます。電線でつないだ電柱や積み重ねた電柱はひとつの送電線になり、どの電柱に入れた電力も（横の発電機やケーブルから、または電柱が立っている機械やケーブルから）、送電線の電柱の下にある機械やケーブルと、各電柱の根元の横にある機械や蓄電池へ、そのまま等しく分けて送られます。電柱1本につき最大2,000 FE/tで、送電線が長くても減りません。根元から短いケーブルが出ている所が、電力を送っている相手です。根元の横のNookworksのエネルギーケーブルは電柱まで引き込まれ、そのケーブルのネットワークと双方向にやり取りします。電力を受け取ることも送り出すこともできますが、入ってきた面へ送り返すことはありません。電柱の下から入った電力は、その電柱の下へは戻りません。電線を手に持って電柱に使い、続けて24ブロック以内の別の電柱に使うと、2本の電柱の間に電線が張られます。8ブロックごとに電線を1本使い、途中に物があると張れません。1本の電柱には4本まで張れます。見ている電線は、叩くかハサミを使うと外れ、電線はすべて戻ります。電柱を壊すと、張っていた電線が外れます。", '通过电线在电线杆之间输电。放在地上会立起一根三格高的电线杆（算作一根，拆掉任何一格都会整根落下并还回一根）；放在电线杆上则加高一格。用电线连起的电线杆和叠起的电线杆组成一条线路：送入任一根的电力（来自旁边的发电机或线缆，或来自它所立的机器或线缆）都会直接平均送到线路各杆下方的机器和线缆，以及各杆杆脚旁边的机器和蓄电池，每根最多 2,000 FE/t，线路再长也不衰减。杆脚伸出短线缆的地方，就是它供电的对象；杆脚旁边的 Nookworks 能量线缆会被引入电线杆，与那条线缆的网络双向往来：既从它接收电力，也向它送出电力，但不会从电力进来的那一面送回去。从杆下送入的电力不会再送回那根杆下。对一根电线杆使用电线卷，再对 24 格内的另一根使用即可拉线：每 8 格用 1 个电线卷，途中不能有东西挡着，每根最多 4 条。敲一下所看着的电线或对它用剪刀，即可取下，电线卷全部返还；拆掉电线杆时，上面的电线会脱落。', '透過電線在電線桿之間輸電。放在地上會立起一根三格高的電線桿（算作一根，拆掉任何一格都會整根落下並還回一根）；放在電線桿上則加高一格。用電線連起的電線桿和疊起的電線桿組成一條線路：送入任一根的電力（來自旁邊的發電機或纜線，或來自它所立的機器或纜線）都會直接平均送到線路各桿下方的機器和纜線，以及各桿桿腳旁邊的機器和蓄電池，每根最多 2,000 FE/t，線路再長也不衰減。桿腳伸出短纜線的地方，就是它供電的對象；桿腳旁邊的 Nookworks 能量纜線會被引入電線桿，與那條纜線的網路雙向往來：既從它接收電力，也向它送出電力，但不會從電力進來的那一面送回去。從桿下送入的電力不會再送回那根桿下。對一根電線桿使用電線捲，再對 24 格內的另一根使用即可拉線：每 8 格用 1 個電線捲，途中不能有東西擋著，每根最多 4 條。敲一下所看著的電線或對它用剪刀，即可取下，電線捲全部返還；拆掉電線桿時，上面的電線會脫落。', '전선으로 전신주에서 전신주로 전력을 보냅니다. 땅에 놓으면 3블록 높이의 전신주가 서고(하나의 전신주로 다루며, 어느 칸을 부수든 통째로 떨어져 하나가 돌아옵니다), 전신주 위에 놓으면 한 블록씩 높아집니다. 전선으로 이은 전신주와 쌓아 올린 전신주는 하나의 선로가 되어, 어느 전신주에 넣은 전력이든(옆의 발전기나 케이블, 또는 서 있는 기계나 케이블에서) 선로의 전신주 아래에 있는 기계와 케이블, 그리고 각 전신주 밑동 옆의 기계와 축전지로 고르게 나뉘어 곧바로 갑니다. 전신주 하나당 최대 2,000 FE/t이며 선로가 길어도 줄지 않습니다. 밑동에서 짧은 케이블이 나간 곳이 전력을 보내는 상대입니다. 밑동 옆의 Nookworks 에너지 케이블은 전신주로 끌어들여지며, 그 케이블의 네트워크와 양방향으로 주고받습니다. 전력을 받기도 하고 보내기도 하지만, 들어온 면으로 되돌려 보내지는 않습니다. 전신주 아래에서 들어온 전력은 그 전신주 아래로 되돌아가지 않습니다. 전선 묶음을 한 전신주에 쓰고 24블록 안의 다른 전신주에 쓰면 전선이 걸립니다. 8블록마다 전선 묶음을 1개 쓰고, 중간에 막는 것이 있으면 걸 수 없으며, 전신주당 4개까지입니다. 보고 있는 전선을 치거나 가위를 쓰면 떼어지고 전선은 모두 돌아오며, 전신주를 부수면 걸린 전선이 떨어집니다.', 'Energía por cables de poste en poste. Puesto en el suelo, un poste se alza tres bloques - un solo poste, que cae entero y se devuelve una vez; puesto sobre un poste, añade un bloque. Los postes unidos por cables, y los apilados, son una línea: la energía que entra en cualquier poste - de un generador o cable a su lado, o de aquello sobre lo que está - sale al momento a las máquinas y cables bajo los postes de la línea y a las máquinas y baterías junto al pie de cada uno, repartida por igual, hasta 2.000 FE/t por poste, por larga que sea la línea. Un cable corto que sale del pie muestra a quién alimenta; el Cable de energía de Nookworks junto al pie de un poste se mete en él, y la línea funciona en ambos sentidos: la energía entra desde la red de ese cable y sale hacia ella, pero nunca vuelve por la cara por la que entró. La energía que sube por un poste no vuelve a bajar por él. Usa un Rollo de cable en un poste y luego en otro a menos de 24 bloques para tender un cable: lleva un rollo por cada 8 bloques, necesita el paso libre y cada poste admite cuatro. Golpea el cable que miras, o usa tijeras en él, y se quita, con todos sus rollos devueltos; un poste roto suelta sus cables.', 'Энергия по проводам от опоры к опоре. Поставленная на землю, опора встаёт в три блока — это одна опора: сломанная в любом месте, она падает целиком и возвращается один раз; поставленная на опору, она добавляет блок. Опоры, соединённые проводами, и опоры, поставленные друг на друга, — одна линия: энергия, поданная в любую опору — от генератора или кабеля рядом либо от того, на чём она стоит, — сразу уходит в машины и кабели под опорами линии и в машины и аккумуляторы у основания каждой, поровну, до 2 000 FE/t на опору, какой бы длинной ни была линия. Короткий кабель от основания показывает, кого опора питает; энергокабель Nookworks у основания опоры заводится в неё, и линия работает в обе стороны: энергия приходит из сети этого кабеля и уходит в неё, но никогда не возвращается через ту грань, через которую пришла. Энергия, пришедшая в опору снизу, не уходит обратно вниз по ней. Используйте моток провода на одной опоре, затем на другой в пределах 24 блоков: на каждые 8 блоков уходит моток, путь должен быть свободен, на опору — до четырёх проводов. Провод, на который вы смотрите, снимается ударом или ножницами, и все мотки возвращаются; сломанная опора роняет свои провода.', 'Energia por fios de poste em poste. Posto no chão, um poste se ergue três blocos - um só poste, que cai inteiro e é devolvido uma vez; posto sobre um poste, acrescenta um bloco. Postes ligados por fios, e postes empilhados, são uma linha: a energia que entra em qualquer poste - de um gerador ou cabo ao lado, ou daquilo sobre o qual ele está - sai na hora para as máquinas e cabos sob os postes da linha e para as máquinas e baterias junto ao pé de cada um, dividida por igual, até 2.000 FE/t por poste, por mais longa que seja a linha. Um cabo curto saindo do pé mostra quem ele alimenta; o Cabo de Energia do Nookworks junto ao pé de um poste é puxado para dentro dele, e a linha funciona nos dois sentidos: a energia entra da rede desse cabo e sai para ela, mas nunca volta pela face por onde entrou. A energia que sobe por um poste não volta a descer por ele. Use um rolo de fio num poste e depois em outro a até 24 blocos para esticar um fio: gasta um rolo a cada 8 blocos, precisa de caminho livre e cada poste aceita quatro. Bata no fio para o qual você olha, ou use a tesoura nele, e ele sai, com todos os rolos devolvidos; um poste quebrado solta seus fios.'),
    'jei.nooktech.info.zipline_handle': (
        "A zipline of your own. Set up two Zipline Anchors - steel posts three blocks high - up to 64 blocks apart, use a Wire Rope on one and then the other to pull it taut between them, then stand under the wire rope with a Zipline Handle and use it: it hooks on over your head and you ride down the wire rope, both hands on the grip - faster the steeper it is, pulling yourself along hand over hand where it is level or rises (a level wire rope is ridden the way you face). Near the far end it brakes and lets you off beside the anchor. Sneak to let go on the way. No fall damage while you hang on, and nothing else in your hands. Up to four wire ropes an anchor; strike one, or use shears, to take it down (its rope given back) without the anchors.",
        "自分で張るジップラインです。ジップラインアンカー（3ブロックの高さの鉄柱）を64ブロック以内に2本立て、ワイヤーロープを片方に使ってからもう片方に使うと、ワイヤーロープがぴんと張られます。ワイヤーロープの真下でジップラインハンドルを使うと頭上のワイヤーロープに引っかかり、両手でグリップを握ってワイヤーロープを滑り降ります。傾きが急なほど速く、平らなところや上りでは手繰って進みます（平らなワイヤーロープは向いている方へ進みます）。向こう端の手前でブレーキがかかり、アンカーのそばで降ろしてくれます。途中で降りるときはスニークで手を離します。つかまっている間は落下ダメージを受けず、ほかの物は使えません。1本のアンカーにワイヤーロープは4本まで張れます。ワイヤーロープは叩くかハサミで外せ（ワイヤーロープは戻ります）、アンカーはそのまま残ります。",
        "自己架设的滑索。在 64 格内立起两根滑索锚柱（三格高的钢柱），对其中一根使用钢丝绳，再对另一根使用，即可在两者间拉紧一条钢丝绳。站在钢丝绳正下方使用滑索把手，它会挂上头顶的钢丝绳，你双手握住把手沿钢丝绳滑下：越陡越快，在平坦或上坡处则用手一把一把地拉着前进（平的钢丝绳朝你面向的方向滑）。接近另一端时会刹车，把你放在锚柱旁。途中潜行即可松手。抓住时不会受到摔落伤害，也无法使用其他物品。每根锚柱最多 4 条钢丝绳；敲一下或用剪刀可取下一条钢丝绳（钢丝绳会返还），锚柱不受影响。",
        "自己架設的滑索。在 64 格內立起兩根滑索錨柱（三格高的鋼柱），對其中一根使用鋼索，再對另一根使用，即可在兩者間拉緊一條鋼索。站在鋼索正下方使用滑索握把，它會掛上頭頂的鋼索，你雙手握住握把沿鋼索滑下：越陡越快，在平坦或上坡處則用手一把一把地拉著前進（平的鋼索朝你面向的方向滑）。接近另一端時會煞車，把你放在錨柱旁。途中潛行即可鬆手。抓住時不會受到摔落傷害，也無法使用其他物品。每根錨柱最多 4 條鋼索；敲一下或用剪刀可取下一條鋼索（鋼索會返還），錨柱不受影響。",
        "직접 거는 집라인입니다. 집라인 앵커(세 블록 높이의 강철 기둥)를 64블록 안에 두 개 세우고, 와이어 로프를 한쪽에 쓴 다음 다른 쪽에 쓰면 와이어 로프가 팽팽하게 걸립니다. 와이어 로프 바로 아래에서 집라인 손잡이를 사용하면 머리 위 와이어 로프에 걸리고, 두 손으로 손잡이를 잡고 와이어 로프를 따라 내려갑니다. 경사가 급할수록 빠르고, 평평하거나 오르막인 곳에서는 손으로 당기며 나아갑니다(평평한 와이어 로프는 바라보는 쪽으로 갑니다). 반대쪽 끝 앞에서 브레이크가 걸려 앵커 옆에 내려 줍니다. 도중에 내리려면 웅크려 손을 놓습니다. 매달려 있는 동안 낙하 피해를 받지 않으며 다른 물건은 쓸 수 없습니다. 앵커 하나에 와이어 로프 4개까지. 와이어 로프 하나를 치거나 가위로 떼어 낼 수 있으며(와이어 로프는 돌아옵니다) 앵커는 그대로 남습니다.",
        'Una tirolina propia. Coloca dos Anclajes de tirolina - postes de acero de tres bloques de alto - a menos de 64 bloques, usa un Cable de acero en uno y luego en el otro para tensar un cable entre ellos, y ponte debajo del cable con un Asa de tirolina y úsala: se engancha sobre tu cabeza y bajas por el cable con las dos manos en la empuñadura, más rápido cuanto más inclinado, avanzando a pulso donde está llano o sube (un cable llano se recorre hacia donde miras). Cerca del otro extremo frena y te deja junto al anclaje. Agáchate para soltarte por el camino. Sin daño por caída mientras te agarras, y sin poder usar nada más. Hasta cuatro cables por anclaje; golpea uno, o usa tijeras, para quitarlo (con su cable devuelto) sin derribar los anclajes.',
        "Свой зиплайн. Поставьте два анкера зиплайна — стальные столбы в три блока высотой — не дальше 64 блоков друг от друга, используйте стальной трос на одном, затем на другом, чтобы натянуть между ними трос, затем встаньте под тросом с ручкой зиплайна и используйте её: она зацепится над головой, и вы покатитесь вниз по тросу, держась обеими руками, — тем быстрее, чем круче, а где трос ровный или идёт вверх, подтягиваясь руками (по ровному тросу — туда, куда вы повёрнуты). У дальнего конца она тормозит и ставит вас рядом с анкером. Присядьте, чтобы отпустить по пути. Пока держитесь, урона от падения нет и ничем другим пользоваться нельзя. До четырёх тросов на анкер; трос снимается ударом или ножницами (он возвращается), анкеры остаются.",
        'Uma tirolesa sua. Coloque duas âncoras de tirolesa - postes de aço de três blocos de altura - a até 64 blocos, use um Cabo de Aço numa e depois na outra para esticar um cabo entre elas, depois fique embaixo do cabo com uma alça de tirolesa e use: ela engancha sobre a sua cabeça e você desce pelo cabo com as duas mãos na empunhadura, mais rápido quanto mais inclinado, puxando-se com as mãos onde ele é plano ou sobe (um cabo plano é percorrido para onde você está virado). Perto da outra ponta ela freia e deixa você ao lado da âncora. Agache para soltar no caminho. Sem dano de queda enquanto segura, e sem poder usar mais nada. Até quatro cabos por âncora; bata num, ou use a tesoura, para tirá-lo (com o cabo devolvido) sem derrubar as âncoras.'),
    # ---- settings
    "nooktech.configuration.machineUpgrades": ("Machine Upgrades", "機械の強化", "机器强化", "機器強化", "기계 강화", "Mejoras de máquinas",
                                               "Улучшения машин", "Melhorias de máquinas"),
    "nooktech.configuration.machineUpgrades.tooltip": (
        "Speed gears, the power setting and electrodes in Nookworks' machines, and its Planter's tilling. Off, they are as Nookworks has them.",
        "Nookworksの機械に加速ギア・出力設定・電極を付けられるようにし、植え付け機に「耕す」設定を足します。オフにするとNookworksのままになります。",
        "让 Nookworks 的机器可以装加速齿轮、调功率、装电极，并让播种机可以翻耕。关闭后保持 Nookworks 原样。",
        "讓 Nookworks 的機器可以裝加速齒輪、調功率、裝電極，並讓播種機可以翻耕。關閉後保持 Nookworks 原樣。",
        "Nookworks 기계에 가속 기어·출력 설정·전극을 달 수 있게 하고, 파종기에 땅 갈기 설정을 더합니다. 끄면 Nookworks 그대로입니다.",
        "Engranajes aceleradores, ajuste de potencia y electrodos en las máquinas de Nookworks, y el arado de su Plantadora. Apagado, quedan como en Nookworks.",
        "Ускоряющие шестерни, мощность и электроды в машинах Nookworks, а также вспашка у Сажалки. Если выключено — как в Nookworks.",
        "Engrenagens aceleradoras, ajuste de potência e eletrodos nas máquinas de Nookworks, e a aragem da Plantadeira. Desligado, ficam como em Nookworks."),
    # told on joining a server whose start-up settings the client cannot follow (TecStartupConfig.mismatch): the gears'
    # names are set as the game starts. Worded as Nookworks' own (nookworks.startup_mismatch)
    "nooktech.startup_mismatch": (
        "This server's Nook Technology start-up settings differ from yours: %s. Set yours the same in config/nooktech-startup.toml and restart the game, or the gears' names here will not match what they do.",
        "このサーバーの Nook Technology の起動時設定は、あなたのものと違います：%s。config/nooktech-startup.toml をサーバーと同じにしてゲームを再起動しないと、ここではギアの名前と働きが食い違います。",
        "这个服务器的 Nook Technology 启动设置与你的不同：%s。请在 config/nooktech-startup.toml 中设成相同的值并重新启动游戏，否则齿轮的名称会与它们在这里的作用不符。",
        "這個伺服器的 Nook Technology 啟動設定與你的不同：%s。請在 config/nooktech-startup.toml 中設成相同的值並重新啟動遊戲，否則齒輪的名稱會與它們在這裡的作用不符。",
        "이 서버의 Nook Technology 시작 설정이 내 설정과 다릅니다: %s. config/nooktech-startup.toml에서 같게 맞추고 게임을 다시 시작하세요. 그러지 않으면 여기서는 기어의 이름이 하는 일과 맞지 않습니다.",
        "Los ajustes de inicio de Nook Technology de este servidor son distintos de los tuyos: %s. Pon los tuyos igual en config/nooktech-startup.toml y reinicia el juego, o aquí los nombres de los engranajes no coincidirán con lo que hacen.",
        "Стартовые настройки Nook Technology на этом сервере отличаются от ваших: %s. Задайте у себя такие же в config/nooktech-startup.toml и перезапустите игру, иначе названия шестерён здесь не будут соответствовать тому, что они делают.",
        "As configurações de inicialização do Nook Technology deste servidor são diferentes das suas: %s. Ajuste as suas igual em config/nooktech-startup.toml e reinicie o jogo, ou aqui os nomes das engrenagens não vão corresponder ao que elas fazem.",
    ),
    "nooktech.startup_mismatch.setting": ("%s is %s there", "%sはサーバーでは%s", "%s在服务器上为%s", "%s 在伺服器上為 %s", "서버의 %s: %s",
                                          "allí %s es %s", "%s: там %s", "%s está como %s lá"),
    # ---- the sounds' subtitles (SOUNDS), worded as Nookworks' machines' are
    "subtitles.nooktech.block.electric_sifter.run": ("Electric Sifter rattles", "電動ふるい機がカタカタと揺れる", "电动筛分机：咔嗒作响",
                                                     "電動篩分機喀噠作響", "전동 체질기가 달그락거림", "Tamiz eléctrico traquetea",
                                                     "Электрическое сито дребезжит", "Peneira Elétrica chacoalha"),
    "subtitles.nooktech.block.fishing_machine.run": ("Fishing Machine's reel clicks", "釣り機のリールがカチカチ鳴る", "钓鱼机：卷线器咔哒作响",
                                                     "釣魚機捲線器喀噠作響", "낚시 기계의 릴이 딸깍거림", "Carrete de la Máquina de pesca chasquea",
                                                     "Катушка рыболовной машины щёлкает", "Molinete da Máquina de Pesca estala"),
    "subtitles.nooktech.block.auto_brewer.run": ("Auto Brewer bubbles", "ポーション自動醸造機がぐつぐつ泡立つ", "自动酿造机：冒泡", "自動釀造機冒泡聲",
                                                 "자동 양조기가 보글거림", "Soporte mecánico burbujea", "Автозельеварка бурлит",
                                                 "Suporte Mecânico borbulha"),
    "subtitles.nooktech.block.enchanter.run": ("Enchanter turns pages", "エンチャント機のページがめくれる", "附魔机：书页翻动", "附魔機書頁翻動",
                                               "마법 부여기의 책장이 넘어감", "Encantadora pasa páginas", "Зачаровыватель листает страницы",
                                               "Encantadora vira páginas"),
    "subtitles.nooktech.block.feeder.run": ("Animal Feeder rustles", "給餌機がガサガサと鳴る", "喂食器：沙沙作响", "餵食器沙沙作響", "가축 급이기가 바스락거림",
                                            "Comedero cruje", "Кормушка шуршит", "Comedouro farfalha"),
    "subtitles.nooktech.block.wire_drawer.run": ("Wire Drawer creaks", "伸線機がキリキリと鳴る", "拉丝机：吱嘎作响", "拉絲機吱嘎作響",
                                                 "신선기가 끼익거림", "Trefiladora chirría", "Волочильный станок скрипит", "Trefiladora range"),
    "subtitles.nooktech.block.pumpkin_carver.run": (
        "Pumpkin Carver scrapes",
        "カボチャくり抜き機がカボチャを削る",
        "南瓜雕刻机：刮削",
        "南瓜雕刻機刮削聲",
        "호박 조각기가 사각거림",
        "Talladora de calabazas raspa",
        "Резчик тыкв скребёт",
        "Escultor de Abóboras raspa",
    ),
    "subtitles.nooktech.block.auto_crafter.run": ("Auto Crafter clanks", "電動作業台がガシャンと鳴る", "自动工作台：哐当作响", "自動工作台哐噹作響",
                                                  "자동 제작대가 철컥거림", "Mesa de trabajo automática traquetea", "Автоматический верстак лязгает",
                                                  "Bancada Elétrica estala"),
    "subtitles.nooktech.block.conveyor_belt.run": ("Conveyor Belt rumbles", "ベルトコンベアがゴトゴトと回る", "传送带：隆隆作响", "輸送帶隆隆作響",
                                                   "컨베이어 벨트가 덜컹거림", "Cinta transportadora retumba", "Конвейерная лента грохочет",
                                                   "Esteira Transportadora retumba"),
    "subtitles.nooktech.entity.zipline_trolley.hook": ("Zipline Handle hooks on", "ジップラインハンドルが引っかかる", "滑索把手：挂上", "滑索握把掛上",
                                                       "집라인 손잡이가 걸림", "Asa de tirolina se engancha", "Ручка зиплайна цепляется", "Alça de Tirolesa engancha"),
    "subtitles.nooktech.entity.zipline_trolley.roll": ("Zipline whirs", "ジップラインの滑車がうなる", "滑索：呼呼作响", "滑索呼呼作響", "집라인이 윙윙거림",
                                                       "Tirolina zumba", "Зиплайн жужжит", "Tirolesa zune"),
    "subtitles.nooktech.item.zipline_cable.tie": ("Wire Rope tied", "ワイヤーロープが結ばれる", "钢丝绳：系上", "繫上鋼索",
                                                  "와이어 로프가 묶임", "Cable de acero atado", "Стальной трос привязан", "Cabo de Aço atado"),
    "subtitles.nooktech.item.zipline_cable.untie": ("Wire Rope untied", "ワイヤーロープがほどける", "钢丝绳：解开", "解開鋼索",
                                                    "와이어 로프가 풀림", "Cable de acero desatado", "Стальной трос отвязан", "Cabo de Aço desatado"),
    # ---- the Chunk Loader (dev.nooktech.chunk): its name, statuses, screen, Jade line, page, advancement, settings
    'block.nooktech.chunk_loader': ('Chunk Loader', 'チャンクローダー', '区块加载器', '區塊載入器', '청크 로더', 'Cargador de chunks',
                                    'Загрузчик чанков', 'Carregador de Chunks'),
    "gui.nooktech.status.keeping": ("Keeping chunks: %s FE/t", "チャンク保持中：%s FE/t", "保持区块：%s FE/t", "保持區塊：%s FE/t",
                                    "청크 유지 중: %s FE/t", "Manteniendo chunks: %s FE/t", "Держит чанки: %s FE/t", "Mantendo chunks: %s FE/t"),
    "gui.nooktech.status.no_owner": ("No owner", "所有者なし", "没有主人", "沒有主人", "주인 없음", "Sin dueño", "Нет владельца", "Sem dono"),
    "gui.nooktech.status.no_owner.detail": (
        "No player set it down: choose a chunk on its screen to make it yours",
        "プレイヤーが置いたものではありません。画面でチャンクを選ぶと、あなたのものになります",
        "不是玩家放置的：在界面上选择一个区块即可归你所有",
        "不是玩家放置的：在介面上選擇一個區塊即可歸你所有",
        "플레이어가 놓은 것이 아닙니다. 화면에서 청크를 고르면 당신의 것이 됩니다",
        "No lo puso ningún jugador: elige un chunk en su pantalla para que sea tuyo",
        "Его поставил не игрок: выберите чанк на его экране, и он станет вашим",
        "Nenhum jogador o colocou: escolha um chunk na tela dele para que seja seu",
    ),
    "gui.nooktech.status.owner_away": ("Owner away", "所有者がオフライン", "主人不在线", "主人不在線", "주인이 접속 중이 아님", "Dueño ausente",
                                       "Владелец не в сети", "Dono ausente"),
    "gui.nooktech.status.owner_away.detail": (
        "This server keeps chunks only while their owner is on; they load again when the owner comes back",
        "このサーバーでは所有者がいる間だけチャンクを保持します。所有者が戻ると再び読み込みます",
        "此服务器只在主人在线时保持区块；主人回来后会再次加载",
        "此伺服器只在主人在線時保持區塊；主人回來後會再次載入",
        "이 서버는 주인이 접속해 있을 때만 청크를 유지합니다. 주인이 돌아오면 다시 불러옵니다",
        "Este servidor mantiene los chunks solo mientras su dueño está conectado; se cargan de nuevo cuando vuelve",
        "Этот сервер держит чанки, только пока владелец в сети; они загрузятся снова, когда он вернётся",
        "Este servidor mantém os chunks só enquanto o dono está conectado; eles carregam de novo quando ele volta",
    ),
    "gui.nooktech.status.over_cap": ("Over the chunk limit", "チャンク上限を超えています", "超出区块上限", "超出區塊上限", "청크 한도 초과",
                                     "Por encima del límite de chunks", "Сверх лимита чанков", "Acima do limite de chunks"),
    "gui.nooktech.status.over_cap.detail": (
        "The server limits the chunks one player's loaders keep in all; this one keeps those nearest it that fit",
        "1人のプレイヤーのローダーが合計で保持できるチャンク数はサーバーで決まっています。このローダーは近いチャンクから入るだけ保持します",
        "服务器限制了一名玩家的加载器总共能保持的区块数；这台从离它最近的区块起，能保持多少就保持多少",
        "伺服器限制了一名玩家的載入器總共能保持的區塊數；這台從離它最近的區塊起，能保持多少就保持多少",
        "서버가 한 플레이어의 로더들이 모두 합쳐 유지할 수 있는 청크 수를 정해 둡니다. 이 로더는 가까운 청크부터 들어가는 만큼 유지합니다",
        "El servidor limita los chunks que mantienen en total los cargadores de un jugador; este mantiene los más cercanos que quepan",
        "Сервер ограничивает, сколько чанков держат все загрузчики одного игрока; этот держит ближайшие, сколько помещается",
        "O servidor limita os chunks que os carregadores de um jogador mantêm no total; este mantém os mais próximos que couberem",
    ),
    "gui.nooktech.chunk_loader.kept": ("Kept", "保持中", "已保持", "已保持", "유지 중", "Mantenidos", "Держит", "Mantidos"),
    "gui.nooktech.chunk_loader.of": ("%s / %s",) * 8,
    "gui.nooktech.chunk_loader.power": ("Power", "消費電力", "耗电", "耗電", "전력", "Energía", "Энергия", "Energia"),
    "gui.nooktech.chunk_loader.rate": ("%s FE/t",) * 8,
    "gui.nooktech.chunk_loader.allowance": (
        "Owner limit",
        "所有者の上限",
        "主人的上限",
        "主人的上限",
        "주인의 한도",
        "Límite",
        "Лимит",
        "Limite",
    ),
    "gui.nooktech.chunk_loader.owner": ("Owner", "所有者", "主人", "主人", "주인", "Dueño", "Владелец", "Dono"),
    "gui.nooktech.chunk_loader.nobody": ("Nobody", "なし", "无", "無", "없음", "Nadie", "Никто", "Ninguém"),
    "gui.nooktech.chunk_loader.kept.tooltip": (
        "Keeps %1$s of its %2$s chosen chunks loaded",
        "選んだ%2$sチャンクのうち、%1$sチャンクを読み込んだままにしています",
        "已选的 %2$s 个区块中，保持加载 %1$s 个",
        "已選的 %2$s 個區塊中，保持載入 %1$s 個",
        "고른 청크 %2$s개 중 %1$s개를 불러온 채로 유지합니다",
        "Mantiene cargados %1$s de sus %2$s chunks elegidos",
        "Держит загруженными %1$s из %2$s выбранных им чанков",
        "Mantém carregados %1$s dos seus %2$s chunks escolhidos",
    ),
    "gui.nooktech.chunk_loader.power.tooltip": (
        "Each kept chunk costs %s FE/t, its own included",
        "保持するチャンク1つにつき%s FE/t（自身のチャンクも含む）",
        "每保持一个区块耗电 %s FE/t（包括它自己所在的区块）",
        "每保持一個區塊耗電 %s FE/t（包括它自己所在的區塊）",
        "유지하는 청크 하나마다 %s FE/t (자신이 있는 청크 포함)",
        "Cada chunk mantenido cuesta %s FE/t, incluido el suyo",
        "Каждый удерживаемый чанк стоит %s FE/t, включая его собственный",
        "Cada chunk mantido custa %s FE/t, incluindo o dele",
    ),
    "gui.nooktech.chunk_loader.allowance.tooltip": (
        "The chunks all its owner's loaders keep, of the %s this server lets one player keep",
        "所有者のローダー全体で保持しているチャンク数と、このサーバーで1人が保持できる上限（%s）",
        "主人的所有加载器保持的区块数，以及此服务器允许一名玩家保持的上限（%s）",
        "主人的所有載入器保持的區塊數，以及此伺服器允許一名玩家保持的上限（%s）",
        "주인의 모든 로더가 유지하는 청크 수와, 이 서버에서 한 플레이어가 유지할 수 있는 한도(%s)",
        "Los chunks que mantienen todos los cargadores de su dueño, de los %s que este servidor permite a un jugador",
        "Сколько чанков держат все загрузчики владельца, из %s, разрешённых одному игроку на этом сервере",
        "Os chunks que todos os carregadores do dono mantêm, dos %s que este servidor permite a um jogador",
    ),
    "gui.nooktech.chunk_loader.owner.tooltip": (
        "Only its owner chooses its chunks, and they count against the owner's limit",
        "チャンクを選べるのは所有者だけで、所有者の上限に数えられます",
        "只有主人能选择它的区块，并计入主人的上限",
        "只有主人能選擇它的區塊，並計入主人的上限",
        "청크는 주인만 고를 수 있으며, 주인의 한도에 포함됩니다",
        "Solo su dueño elige sus chunks, y cuentan para el límite del dueño",
        "Выбирать его чанки может только владелец, и они идут в его лимит",
        "Só o dono escolhe os chunks dele, e eles contam no limite do dono",
    ),
    "gui.nooktech.chunk_loader.chunk": ("Chunk %s, %s", "チャンク %s, %s", "区块 %s, %s", "區塊 %s, %s", "청크 %s, %s", "Chunk %s, %s",
                                        "Чанк %s, %s", "Chunk %s, %s"),
    "gui.nooktech.chunk_loader.own": (
        "Its own chunk: always kept while it keeps any",
        "自身のチャンク：チャンクを保持している間は常に保持します",
        "它自己所在的区块：只要保持着区块，就一直保持",
        "它自己所在的區塊：只要保持著區塊，就一直保持",
        "자신이 있는 청크: 청크를 유지하는 동안 항상 유지합니다",
        "Su propio chunk: siempre se mantiene mientras mantenga alguno",
        "Его собственный чанк: держится всегда, пока он держит хоть какой-то",
        "O próprio chunk: sempre mantido enquanto mantiver algum",
    ),
    "gui.nooktech.chunk_loader.cell.kept": ("Kept loaded", "読み込み中", "保持加载中", "保持載入中", "불러온 채 유지 중", "Mantenido cargado",
                                            "Держится загруженным", "Mantido carregado"),
    "gui.nooktech.chunk_loader.cell.waiting": ("Chosen, not kept now", "選択済み（今は保持していません）", "已选择（目前未保持）", "已選擇（目前未保持）",
                                               "골랐음 (지금은 유지하지 않음)", "Elegido, sin mantener ahora", "Выбран, сейчас не держится",
                                               "Escolhido, não mantido agora"),
    "gui.nooktech.chunk_loader.cell.free": ("Not kept", "保持しない", "不保持", "不保持", "유지하지 않음", "Sin mantener", "Не держится", "Não mantido"),
    "gui.nooktech.chunk_loader.not_yours": ("Only %s can choose its chunks", "チャンクを選べるのは%sだけです", "只有 %s 能选择它的区块",
                                            "只有 %s 能選擇它的區塊", "청크는 %s만 고를 수 있습니다", "Solo %s puede elegir sus chunks",
                                            "Выбирать его чанки может только %s", "Só %s pode escolher os chunks dele"),
    "gui.nooktech.chunk_loader.jade": ("Keeps %1$s of %2$s chunks chosen", "選んだ%2$sチャンク中%1$sを保持", "保持 %1$s / %2$s 个所选区块",
                                       "保持 %1$s / %2$s 個所選區塊", "고른 청크 %2$s개 중 %1$s개 유지", "Mantiene %1$s de %2$s chunks elegidos",
                                       "Держит %1$s из %2$s выбранных чанков", "Mantém %1$s de %2$s chunks escolhidos"),
    "gui.nooktech.chunk_loader.jade.reach": ("Reaches %1$s × %1$s chunks", "範囲：%1$s×%1$sチャンク", "范围：%1$s×%1$s 区块", "範圍：%1$s×%1$s 區塊",
                                             "범위: %1$s×%1$s 청크", "Alcanza %1$s × %1$s chunks", "Достаёт до %1$s × %1$s чанков",
                                             "Alcança %1$s × %1$s chunks"),
    "gui.nooktech.chunk_loader.reach": ("Reach: %1$s × %1$s chunks", "範囲：%1$s×%1$sチャンク", "范围：%1$s×%1$s 区块", "範圍：%1$s×%1$s 區塊",
                                        "범위: %1$s×%1$s 청크", "Alcance: %1$s × %1$s chunks", "Охват: %1$s × %1$s чанков",
                                        "Alcance: %1$s × %1$s chunks"),
    "gui.nooktech.chunk_loader.cell.beyond": (
        "Out of reach: a %s or better reaches it",
        "範囲外：%s以上で届きます",
        "超出范围：需要%s或更好的齿轮",
        "超出範圍：需要%s或更好的齒輪",
        "범위 밖: %s 이상이면 닿습니다",
        "Fuera de alcance: lo alcanza un %s o mejor",
        "Вне охвата: достаёт %s или лучше",
        "Fora de alcance: uma %s ou melhor o alcança",
    ),
    "gui.nooktech.chunk_loader.cell.beyond.only": (
        "Out of reach: only a %s reaches it",
        "範囲外：%sでのみ届きます",
        "超出范围：只有%s能达到",
        "超出範圍：只有%s能達到",
        "범위 밖: %s만 닿습니다",
        "Fuera de alcance: solo lo alcanza un %s",
        "Вне охвата: достаёт только %s",
        "Fora de alcance: só uma %s o alcança",
    ),
    'jei.nooktech.info.chunk_loader': (
        "Keeps chunks loaded while it has power, so the machines, farms and Long Hopper lines in them work with nobody near. On its screen, a map of the chunks round it, click the chunks to keep (drag to choose several); its own, in the middle, is always kept while it keeps any. How far it reaches is set by the speed gear fitted in it: 3 × 3 chunks with none, 5 × 5 with gold, 7 × 7 with diamond, 9 × 9 with netherite, 11 × 11 with velarium; chunks chosen beyond its reach stay chosen but are not kept until a gear reaching them goes in. Each kept chunk costs 5 FE/t by default. Only the player who set it down chooses its chunks; a server may limit how many chunks one player's loaders keep in all (121 by default) and keep them only while their owner is on. Without power, or stopped by redstone, it lets them go.",
        "電力がある間、チャンクを読み込んだままにします。そこにある機械や畑、ロングホッパーの線は、誰も近くにいなくても動き続けます。画面には周りのチャンクの地図が出るので、保持するチャンクをクリックで選びます（ドラッグでまとめて選択）。真ん中の自身のチャンクは、何かを保持している間は常に保持します。届く範囲は入れた加速ギアで決まります（なしで3×3、金で5×5、ダイヤモンドで7×7、ネザライトで9×9、ヴェラリウムで11×11チャンク）。範囲外になったチャンクは選んだまま残りますが、届くギアを入れるまでは保持しません。保持するチャンク1つにつき、標準で5 FE/tを使います。チャンクを選べるのは置いたプレイヤーだけです。サーバーは、1人のローダーが合計で保持できるチャンク数（標準で121）と、所有者がいる間だけ保持するかどうかを決められます。電力がなくなるか、レッドストーンで止めると、チャンクを解放します。",
        "有电时保持区块加载，让其中的机器、农场和长漏斗线路在无人靠近时也能运转。界面上显示周围区块的地图，点击要保持的区块即可（拖动可一次选择多个）；中间它自己所在的区块，只要保持着区块就一直保持。范围由装入的加速齿轮决定：没有时 3×3，金 5×5，钻石 7×7，下界合金 9×9，维拉里姆 11×11 区块；超出范围的区块仍保持选中，但在装入够得着的齿轮前不会保持。每保持一个区块默认耗电 5 FE/t。只有放置它的玩家能选择区块；服务器可以限制一名玩家的加载器总共保持的区块数（默认 121），并可设为只在主人在线时保持。没有电或被红石停止时，它会释放区块。",
        "有電時保持區塊載入，讓其中的機器、農場和長漏斗線路在無人靠近時也能運轉。介面上顯示周圍區塊的地圖，點擊要保持的區塊即可（拖曳可一次選擇多個）；中間它自己所在的區塊，只要保持著區塊就一直保持。範圍由裝入的加速齒輪決定：沒有時 3×3，金 5×5，鑽石 7×7，獄髓 9×9，維拉里姆 11×11 區塊；超出範圍的區塊仍保持選取，但在裝入搆得到的齒輪前不會保持。每保持一個區塊預設耗電 5 FE/t。只有放置它的玩家能選擇區塊；伺服器可以限制一名玩家的載入器總共保持的區塊數（預設 121），並可設為只在主人在線時保持。沒有電或被紅石停止時，它會釋放區塊。",
        "전력이 있는 동안 청크를 불러온 채로 유지해, 그 안의 기계와 농장, 롱 호퍼 줄이 아무도 근처에 없어도 돌아가게 합니다. 화면에 주변 청크의 지도가 나오며, 유지할 청크를 클릭해 고릅니다(드래그하면 여러 개 선택). 가운데 자신이 있는 청크는 청크를 유지하는 동안 항상 유지합니다. 닿는 범위는 넣은 가속 기어로 정해집니다(없으면 3×3, 금 5×5, 다이아몬드 7×7, 네더라이트 9×9, 벨라리움 11×11 청크). 범위 밖이 된 청크는 고른 채로 남지만, 닿는 기어를 넣기 전까지는 유지하지 않습니다. 유지하는 청크 하나마다 기본 5 FE/t를 씁니다. 청크는 놓은 플레이어만 고를 수 있습니다. 서버는 한 플레이어의 로더가 모두 합쳐 유지할 수 있는 청크 수(기본 121)와 주인이 접속해 있을 때만 유지할지를 정할 수 있습니다. 전력이 없거나 레드스톤으로 멈추면 청크를 놓아 줍니다.",
        "Mantiene chunks cargados mientras tiene energía, para que las máquinas, granjas y líneas de Tolva larga que hay en ellos funcionen sin nadie cerca. En su pantalla, un mapa de los chunks de alrededor, haz clic en los chunks que quieras mantener (arrastra para elegir varios); el suyo, en el centro, se mantiene siempre que mantenga alguno. Su alcance lo fija el engranaje acelerador que lleva: 3 × 3 chunks sin ninguno, 5 × 5 con oro, 7 × 7 con diamante, 9 × 9 con netherita, 11 × 11 con velario; los chunks elegidos fuera de su alcance siguen elegidos, pero no se mantienen hasta que entre un engranaje que llegue a ellos. Cada chunk mantenido cuesta 5 FE/t por defecto. Solo el jugador que lo puso elige sus chunks; un servidor puede limitar cuántos chunks mantienen en total los cargadores de un jugador (121 por defecto) y mantenerlos solo mientras su dueño esté conectado. Sin energía, o detenido por redstone, los suelta.",
        "Держит чанки загруженными, пока есть энергия, чтобы машины, фермы и линии длинных воронок в них работали, когда рядом никого нет. На его экране карта чанков вокруг: щёлкните чанки, которые нужно держать (протяните, чтобы выбрать несколько); его собственный, в середине, держится всегда, пока он держит хоть какой-то. Охват задаёт вставленная ускоряющая шестерня: без неё 3 × 3 чанка, золотая 5 × 5, алмазная 7 × 7, незеритовая 9 × 9, велариевая 11 × 11; чанки, выбранные вне охвата, остаются выбранными, но не держатся, пока не вставлена шестерня, которая до них достаёт. Каждый удерживаемый чанк стоит 5 FE/t по умолчанию. Выбирать чанки может только поставивший его игрок; сервер может ограничить, сколько чанков держат все загрузчики одного игрока (121 по умолчанию), и держать их, только пока владелец в сети. Без энергии или остановленный редстоуном, он отпускает их.",
        "Mantém chunks carregados enquanto tem energia, para que as máquinas, fazendas e linhas de funil longo neles funcionem sem ninguém por perto. Na tela dele, um mapa dos chunks ao redor, clique nos chunks a manter (arraste para escolher vários); o dele, no meio, é sempre mantido enquanto mantiver algum. O alcance é definido pela engrenagem aceleradora instalada: 3 × 3 chunks sem nenhuma, 5 × 5 com ouro, 7 × 7 com diamante, 9 × 9 com netherita, 11 × 11 com velário; chunks escolhidos fora do alcance continuam escolhidos, mas não são mantidos até entrar uma engrenagem que os alcance. Cada chunk mantido custa 5 FE/t por padrão. Só o jogador que o colocou escolhe os chunks; um servidor pode limitar quantos chunks os carregadores de um jogador mantêm no total (121 por padrão) e mantê-los só enquanto o dono estiver conectado. Sem energia, ou parado por redstone, ele os solta.",
    ),
    "subtitles.nooktech.block.chunk_loader.run": ("Chunk Loader hums", "チャンクローダーが低くうなる", "区块加载器：嗡嗡作响", "區塊載入器嗡嗡作響",
                                                  "청크 로더가 웅웅거림", "Cargador de chunks zumba", "Загрузчик чанков гудит", "Carregador de Chunks zune"),
    "nooktech.configuration.chunkLoader": ('Chunk Loader', 'チャンクローダー', '区块加载器', '區塊載入器', '청크 로더', 'Cargador de chunks',
                                           'Загрузчик чанков', 'Carregador de Chunks'),
    "nooktech.configuration.chunkLoader.tooltip": (
        "Keeps the chunks chosen on its screen loaded while it has power. What one player may keep, and whether only while they are on, is the server's (nooktech-server.toml).",
        "電力がある間、画面で選んだチャンクを読み込んだままにします。1人が保持できる数と、本人がいる間だけにするかは、サーバーの設定（nooktech-server.toml）で決めます。",
        "有电时保持界面上所选区块的加载。一名玩家能保持多少、是否只在其在线时保持，由服务器设置（nooktech-server.toml）决定。",
        "有電時保持介面上所選區塊的載入。一名玩家能保持多少、是否只在其在線時保持，由伺服器設定（nooktech-server.toml）決定。",
        "전력이 있는 동안 화면에서 고른 청크를 불러온 채로 유지합니다. 한 플레이어가 유지할 수 있는 수와 접속해 있을 때만 유지할지는 서버 설정(nooktech-server.toml)으로 정합니다.",
        "Mantiene cargados los chunks elegidos en su pantalla mientras tiene energía. Cuántos puede mantener un jugador, y si solo mientras está conectado, lo decide el servidor (nooktech-server.toml).",
        "Держит загруженными чанки, выбранные на его экране, пока есть энергия. Сколько может держать один игрок и только ли пока он в сети — решает сервер (nooktech-server.toml).",
        "Mantém carregados os chunks escolhidos na tela enquanto tem energia. Quantos um jogador pode manter, e se só enquanto está conectado, é decidido pelo servidor (nooktech-server.toml).",
    ),
    # ---- the Quarry (dev.nooktech.quarry): its name, statuses, screen, Jade line, page, advancement, setting
    'block.nooktech.quarry': ('Quarry', 'クァーリー', '采石机', '採石機', '채석기', 'Cantera', 'Карьер', 'Pedreira'),
    # the Large Quarry, a prototype (creative only for now): its working name, and its screen's and Jade's count of chunks
    'block.nooktech.large_quarry': ('Large Quarry', '大型クァーリー', '大型采石机', '大型採石機', '대형 채석기', 'Cantera grande', 'Большой карьер',
                                    'Pedreira Grande'),
    "gui.nooktech.large_quarry.chunks": ("Chunks", "チャンク", "区块", "區塊", "청크", "Chunks", "Чанки", "Chunks"),
    "gui.nooktech.large_quarry.cleared": ("Chunks cleared: %s of %s", "掘り終えたチャンク：%s / %s", "已挖完的区块：%s / %s", "已挖完的區塊：%s / %s",
                                          "다 판 청크: %s / %s", "Chunks despejados: %s de %s", "Выкопано чанков: %s из %s", "Chunks limpos: %s de %s"),
    "gui.nooktech.large_quarry.drops": ("Drops", "ドロップ", "掉落", "掉落", "드롭", "Botín", "Добыча", "Drops"),
    "gui.nooktech.large_quarry.drops_now": ("Drops: %s", "ドロップ：%s", "掉落：%s", "掉落：%s", "드롭: %s", "Botín: %s", "Добыча: %s",
                                            "Drops: %s"),
    "gui.nooktech.large_quarry.drops.plain": ("Plain", "ふつう", "普通", "普通", "일반", "Normal", "Обычная", "Normal"),
    "gui.nooktech.large_quarry.drops.hint": (
        "Click: plain, Silk Touch, Fortune III in turn. It takes no enchanted books: each block costs the power it would with Unbreaking III",
        "クリックで切り替え：ふつう → シルクタッチ → 幸運 III。エンチャントの本は入れません。1 ブロックの電気代は、いつも耐久力 III のときと同じです",
        "点击切换：普通 → 精准采集 → 时运 III。不放附魔书：每个方块的耗电始终与带耐久 III 时相同",
        "點擊切換：普通 → 絲綢之觸 → 幸運 III。不放附魔書：每個方塊的耗電始終與帶耐久 III 時相同",
        "클릭해서 바꾸기: 일반 → 섬세한 손길 → 행운 III. 마법이 부여된 책은 넣지 않으며, 블록마다 드는 전력은 언제나 내구성 III을 넣었을 때와 같습니다",
        "Clic: normal, Toque de seda, Fortuna III por turno. No lleva libros encantados: cada bloque cuesta la energía que costaría con Irrompibilidad III",
        "Щелчок: обычная, шёлковое касание, удача III по очереди. Зачарованные книги не нужны: блок стоит столько энергии, сколько с Прочностью III",
        "Clique: normal, Toque Suave, Fortuna III em sequência. Não leva livros encantados: cada bloco custa a energia que custaria com Inquebrável III"),
    # what the Large Quarry stops cave mouths and the liquid outside with (2026-12-09): the stone it digs or, in creative mode, Fine Glass
    "gui.nooktech.large_quarry.seal": ("Seal with", "ふさぐブロック", "封堵方块", "封堵方塊", "막는 블록", "Tapar con", "Чем заделывать", "Tapar com"),
    "gui.nooktech.large_quarry.seal.hint": (
        "What it stops cave mouths and the liquid just outside its area with: cobblestone, or stone when its drops are Silk Touch; netherrack in the Nether, end stone in the End. In creative mode, Fine Glass can be chosen. Blocks already set stay as they are",
        "範囲のすぐ外で、洞窟の口と液体をふさぐブロックです。ふだんは丸石で、ドロップがシルクタッチなら石、ネザーではネザーラック、ジ・エンドではエンドストーンです。クリエイティブモードでは上質ガラスも選べます。もう置いたブロックはそのままです",
        "用来封住范围外侧紧邻的洞口和液体的方块：平时是圆石，掉落为精准采集时是石头，在下界是下界岩，在末地是末地石。创造模式下也可以选优质玻璃。已经放下的方块保持不变",
        "用來封住範圍外側緊鄰的洞口和液體的方塊：平時是鵝卵石，掉落為絲綢之觸時是石頭，在地獄是地獄石，在終界是終界石。創造模式下也可以選優質玻璃。已經放下的方塊保持不變",
        "범위 바로 바깥의 동굴 입구와 액체를 막는 블록입니다. 보통은 조약돌이고, 드롭이 섬세한 손길이면 돌, 네더에서는 네더랙, 엔드에서는 엔드 돌입니다. 크리에이티브 모드에서는 고급 유리도 고를 수 있습니다. 이미 놓은 블록은 그대로입니다",
        "Con qué tapa las bocas de cueva y el líquido justo fuera de la zona: roca, o piedra si lo que suelta es Toque de seda; netherrack en el Nether y piedra del End en el End. En modo creativo puede elegirse Vidrio fino. Los bloques ya puestos se quedan como están",
        "Чем заделываются устья пещер и жидкость сразу за краем области: булыжником, или камнем, если добыча — шёлковое касание; незераком в Незере и эндерняком в Энде. В творческом режиме можно выбрать чистое стекло. Уже поставленные блоки остаются как есть",
        "Com o que tapa as bocas de caverna e o líquido logo fora da área: pedregulho, ou pedra se o que cai é Toque Suave; netherrack no Nether e pedra do End no End. No modo criativo dá para escolher Vidro Fino. Os blocos já postos ficam como estão"),
    "gui.nooktech.large_quarry.seal.creative_only": ("Only a player in creative mode can change this", "クリエイティブモードでのみ変えられます",
                                                     "只有在创造模式下才能更改", "只有在創造模式下才能更改", "크리에이티브 모드에서만 바꿀 수 있습니다",
                                                     "Solo se puede cambiar en modo creativo", "Изменить можно только в творческом режиме",
                                                     "Só dá para mudar no modo criativo"),
    "gui.nooktech.large_quarry.sweeping": ("Going over again: round %s", "見直し中：%s周目", "复查中：第%s轮", "複查中：第%s輪",
                                           "다시 훑는 중: %s바퀴째", "Repasando: vuelta %s", "Повторный проход: круг %s", "Revisando: volta %s"),
    "gui.nooktech.status.quarrying": ("Digging: %s FE/t", "採掘中：%s FE/t", "挖掘中：%s FE/t", "挖掘中：%s FE/t", "채굴 중: %s FE/t",
                                      "Excavando: %s FE/t", "Копает: %s FE/t", "Escavando: %s FE/t"),
    "gui.nooktech.status.no_chunks": ("No chunks chosen", "チャンク未選択", "未选择区块", "未選擇區塊", "고른 청크 없음", "Sin chunks elegidos",
                                      "Чанки не выбраны", "Nenhum chunk escolhido"),
    "gui.nooktech.status.no_chunks.detail": (
        "Choose the chunks to clear on its map, then press Start",
        "掘るチャンクを地図で選んで、「開始」を押してください",
        "在地图上选择要挖空的区块，然后按“开始”",
        "在地圖上選擇要挖空的區塊，然後按「開始」",
        "지도에서 파낼 청크를 고른 뒤 「시작」을 누르세요",
        "Elige en su mapa los chunks que vaciar y pulsa Iniciar",
        "Выберите на его карте чанки, которые нужно выкопать, и нажмите «Пуск»",
        "Escolha no mapa os chunks a esvaziar e aperte Iniciar",
    ),
    "gui.nooktech.status.ready": (
        "Ready: press Start",
        "開始待ち",
        "等待开始",
        "等待開始",
        "시작 대기",
        "Listo: pulsa Iniciar",
        "Готов: нажмите «Пуск»",
        "Pronto: aperte Iniciar",
    ),
    "gui.nooktech.status.ready.detail": (
        "Press Start to dig the chosen chunks down to bedrock",
        "「開始」を押すと、選んだチャンクを岩盤まで掘ります",
        "按“开始”即把所选区块挖到基岩",
        "按「開始」即把所選區塊挖到基岩",
        "「시작」을 누르면 고른 청크를 기반암까지 팝니다",
        "Pulsa Iniciar para excavar los chunks elegidos hasta la roca madre",
        "Нажмите «Пуск», чтобы выкопать выбранные чанки до коренной породы",
        "Aperte Iniciar para escavar os chunks escolhidos até a rocha-matriz",
    ),
    "gui.nooktech.status.cleared": ("Done: chunks cleared", "完了：掘り終えました", "完成：区块已挖空", "完成：區塊已挖空", "완료: 다 팠습니다",
                                    "Hecho: chunks vaciados", "Готово: чанки выкопаны", "Pronto: chunks esvaziados"),
    "gui.nooktech.status.cleared.detail": (
        "Every chunk chosen is cleared down to bedrock. Choose more on its map and press Start, or let these go",
        "選んだチャンクはすべて岩盤まで掘り終えました。地図でさらに選んで「開始」を押すか、選択を外してください",
        "所选区块都已挖到基岩。可在地图上再选并按“开始”，或取消这些区块",
        "所選區塊都已挖到基岩。可在地圖上再選並按「開始」，或取消這些區塊",
        "고른 청크를 모두 기반암까지 팠습니다. 지도에서 더 골라 「시작」을 누르거나 선택을 푸세요",
        "Todos los chunks elegidos están vaciados hasta la roca madre. Elige más en su mapa y pulsa Iniciar, o suelta estos",
        "Все выбранные чанки выкопаны до коренной породы. Выберите ещё на карте и нажмите «Пуск» или снимите выбор с этих",
        "Todos os chunks escolhidos foram esvaziados até a rocha-matriz. Escolha mais no mapa e aperte Iniciar, ou solte estes",
    ),
    "gui.nooktech.status.no_output": ("No container", "出力先なし", "没有容器", "沒有容器", "컨테이너 없음", "Sin contenedor", "Нет контейнера",
                                      "Sem contêiner"),
    "gui.nooktech.status.no_output.detail": (
        "Set a chest - or a Long Hopper Intake - below or beside it: it keeps a little of what it digs, then waits for somewhere to put it",
        "下か横にチェスト（またはロングホッパー吸入口）を置いてください。掘ったものを少しだけ持ち、置き場ができるまで待ちます",
        "在它下方或旁边放一个箱子（或长漏斗吸入口）：它只会存一点挖到的东西，然后等待有地方放",
        "在它下方或旁邊放一個儲物箱（或長漏斗吸入口）：它只會存一點挖到的東西，然後等待有地方放",
        "아래나 옆에 상자(또는 롱 호퍼 흡입구)를 놓으세요. 판 것을 조금만 담아 두고 둘 곳이 생길 때까지 기다립니다",
        "Pon un cofre - o una Toma de la tolva larga - debajo o al lado: guarda un poco de lo que excava y luego espera un sitio donde dejarlo",
        "Поставьте сундук — или приёмник длинной воронки — под ним или рядом: он держит немного выкопанного, а потом ждёт, куда это деть",
        "Coloque um baú - ou uma Entrada do Funil Longo - embaixo ou ao lado: ele guarda um pouco do que escava e depois espera um lugar para pôr",
    ),
    "gui.nooktech.status.quarry.output_blocked.detail": (
        "The container below or beside it is full: it waits for room",
        "下か横の容器がいっぱいです。空きができるまで待ちます",
        "下方或旁边的容器已满：等待空位",
        "下方或旁邊的容器已滿：等待空位",
        "아래나 옆의 컨테이너가 가득 찼습니다. 빈자리가 생길 때까지 기다립니다",
        "El contenedor de debajo o del lado está lleno: espera a que haya sitio",
        "Контейнер под ним или рядом полон: он ждёт места",
        "O contêiner embaixo ou ao lado está cheio: ele espera ter espaço",
    ),
    "gui.nooktech.status.claimed": ("Chunks it may not dig", "掘れないチャンク", "无权挖掘的区块", "無權挖掘的區塊", "팔 수 없는 청크",
                                    "Chunks que no puede excavar", "Чанки, где нельзя копать", "Chunks que não pode escavar"),
    "gui.nooktech.status.claimed.detail": (
        "Its owner may not break blocks in the chunks left (another's claim, spawn protection): they are skipped",
        "残りのチャンクでは所有者がブロックを壊せません（他人の保護された土地やスポーン保護）。そのチャンクは飛ばします",
        "剩下的区块中主人不能破坏方块（他人的领地、出生点保护）：这些区块会被跳过",
        "剩下的區塊中主人不能破壞方塊（他人的領地、重生點保護）：這些區塊會被跳過",
        "남은 청크에서는 주인이 블록을 부술 수 없습니다(다른 사람의 보호 구역, 스폰 보호). 그 청크는 건너뜁니다",
        "Su dueño no puede romper bloques en los chunks que quedan (la protección de otro, la del punto de aparición): se saltan",
        "Владелец не может ломать блоки в оставшихся чанках (чужой приват, защита спавна): они пропускаются",
        "O dono não pode quebrar blocos nos chunks restantes (proteção de outro, do ponto de surgimento): eles são pulados",
    ),
    "gui.nooktech.quarry.start": (
        "Start",
        "開始",
        "开始",
        "開始",
        "시작",
        "Iniciar",
        "Пуск",
        "Iniciar",
    ),
    "gui.nooktech.quarry.stop": (
        "Stop",
        "停止",
        "停止",
        "停止",
        "정지",
        "Detener",
        "Стоп",
        "Parar",
    ),
    "gui.nooktech.quarry.start.no_chunks": (
        "Choose the chunks to clear on its map first",
        "先に地図で掘るチャンクを選んでください",
        "请先在地图上选择要挖空的区块",
        "請先在地圖上選擇要挖空的區塊",
        "먼저 지도에서 파낼 청크를 고르세요",
        "Elige primero en su mapa los chunks que vaciar",
        "Сначала выберите на карте чанки, которые нужно выкопать",
        "Escolha primeiro no mapa os chunks a esvaziar",
    ),
    "gui.nooktech.quarry.start.no_power": (
        "No power: it starts only with power in store",
        "電力がないので開始できません",
        "没有电力，无法开始",
        "沒有電力，無法開始",
        "전력이 없어 시작할 수 없습니다",
        "Sin energía: solo empieza con energía almacenada",
        "Нет энергии: запускается только с запасом энергии",
        "Sem energia: só começa com energia armazenada",
    ),
    "gui.nooktech.quarry.locked": (
        "Digging: stop it to change its chunks",
        "掘削中：チャンクを変えるには停止してください",
        "挖掘中：要更改区块请先停止",
        "挖掘中：要更改區塊請先停止",
        "채굴 중: 청크를 바꾸려면 정지하세요",
        "Excavando: detenla para cambiar sus chunks",
        "Копает: остановите его, чтобы изменить чанки",
        "Escavando: pare-a para mudar os chunks",
    ),
    "gui.nooktech.quarry.books": ("Books", "本", "附魔书", "附魔書", "마법 부여 책", "Libros", "Книги", "Livros"),
    "gui.nooktech.quarry.discard": ("Discard", "捨てるもの", "销毁", "銷毀", "버릴 것", "Desechar", "Уничтожать", "Descartar"),
    "gui.nooktech.quarry.book": (
        "Takes a book of Silk Touch, Fortune, Efficiency or Unbreaking",
        "シルクタッチ・幸運・効率強化・耐久力の本を入れます",
        "放入精准采集、时运、效率或耐久的附魔书",
        "放入絲綢之觸、幸運、效率或耐久的附魔書",
        "섬세한 손길·행운·효율·내구성 책을 넣습니다",
        "Admite un libro de Toque de seda, Fortuna, Eficiencia o Irrompibilidad",
        "Принимает книгу с Шёлковым касанием, Удачей, Эффективностью или Прочностью",
        "Aceita um livro de Toque Suave, Fortuna, Eficiência ou Inquebrável",
    ),
    "gui.nooktech.quarry.discard.slot": ("Discard filter", "捨てるもののフィルター", "销毁过滤", "銷毀過濾", "버릴 것 필터", "Filtro de desecho",
                                         "Фильтр уничтожения", "Filtro de descarte"),
    "gui.nooktech.quarry.discard.hint": (
        "Click an item in: what it digs of that is voided; an empty hand clears it",
        "アイテムでクリックすると、掘ったそれを消します。素手で外します",
        "手持物品点击：挖到的这种物品会被销毁；空手点击清除",
        "手持物品點擊：挖到的這種物品會被銷毀；空手點擊清除",
        "아이템으로 클릭하면 판 그것을 없앱니다. 빈손으로 지웁니다",
        "Clic con un objeto: lo que excave de él se destruye; con la mano vacía se quita",
        "Щёлкните предметом: выкопанное из него уничтожается; пустой рукой — убрать",
        "Clique com um item: o que escavar dele é destruído; com a mão vazia, limpa",
    ),
    "gui.nooktech.quarry.discarded": ("Voided as it is dug", "掘ったら消します", "挖到即销毁", "挖到即銷毀", "파는 즉시 없앱니다",
                                      "Se destruye al excavarlo", "Уничтожается при раскопке", "Destruído ao ser escavado"),
    "gui.nooktech.quarry.progress": ("Layer %s, %s blocks left", "Y=%s の層、残り%sブロック", "第 %s 层，剩余 %s 个方块", "第 %s 層，剩餘 %s 個方塊",
                                     "%s층, 블록 %s개 남음", "Capa %s, quedan %s bloques", "Слой %s, осталось блоков: %s",
                                     "Camada %s, restam %s blocos"),
    "gui.nooktech.quarry.jade": ("Layer %s, %s blocks left", "Y=%s の層、残り%sブロック", "第 %s 层，剩余 %s 个方块", "第 %s 層，剩餘 %s 個方塊",
                                 "%s층, 블록 %s개 남음", "Capa %s, quedan %s bloques", "Слой %s, осталось блоков: %s", "Camada %s, restam %s blocos"),
    "gui.nooktech.quarry.status": ("%s FE/t · %s blocks/s", "%s FE/t・毎秒%sブロック", "%s FE/t · 每秒 %s 个方块", "%s FE/t · 每秒 %s 個方塊",
                                   "%s FE/t · 초당 %s블록", "%s FE/t · %s bloques/s", "%s FE/t · %s блоков/с", "%s FE/t · %s blocos/s"),
    "gui.nooktech.quarry.pace": ("Digging %s blocks a second", "毎秒%sブロック掘っています", "每秒挖 %s 个方块", "每秒挖 %s 個方塊",
                                 "초당 블록 %s개를 파는 중", "Excava %s bloques por segundo", "Копает блоков в секунду: %s",
                                 "Escavando %s blocos por segundo"),
    "gui.nooktech.quarry.own": ("Its own chunk: never dug", "自身のチャンク（掘りません）", "它自己所在的区块：不会挖", "它自己所在的區塊：不會挖",
                                "자신이 있는 청크: 파지 않습니다", "Su propio chunk: nunca se excava", "Его собственный чанк: не копается",
                                "O próprio chunk: nunca é escavado"),
    "gui.nooktech.quarry.cell.free": ("Not chosen", "選択していません", "未选择", "未選擇", "고르지 않음", "Sin elegir", "Не выбран", "Não escolhido"),
    "gui.nooktech.quarry.cell.waiting": ("Chosen, to be dug", "選択済み（これから掘ります）", "已选择，待挖掘", "已選擇，待挖掘", "골랐음, 팔 예정",
                                         "Elegido, por excavar", "Выбран, будет выкопан", "Escolhido, a escavar"),
    "gui.nooktech.quarry.cell.digging": ("Layer %s, %s blocks left", "Y=%s の層、残り%sブロック", "第 %s 层，剩余 %s 个方块", "第 %s 層，剩餘 %s 個方塊",
                                         "%s층, 블록 %s개 남음", "Capa %s, quedan %s bloques", "Слой %s, осталось блоков: %s",
                                         "Camada %s, restam %s blocos"),
    "gui.nooktech.quarry.cell.cleared": ("Cleared", "掘り終えました", "已挖空", "已挖空", "다 팠음", "Vaciado", "Выкопан", "Esvaziado"),
    "gui.nooktech.quarry.cell.denied": (
        "Skipped: its owner may not break blocks here",
        "飛ばします：所有者はここでブロックを壊せません",
        "跳过：主人不能在这里破坏方块",
        "跳過：主人不能在這裡破壞方塊",
        "건너뜀: 주인은 여기서 블록을 부술 수 없습니다",
        "Se salta: su dueño no puede romper bloques aquí",
        "Пропущен: владелец не может ломать здесь блоки",
        "Pulado: o dono não pode quebrar blocos aqui",
    ),
    'jei.nooktech.info.quarry': (
        "Clears whole chunks, from the highest block in them down to bedrock, for power alone - no pickaxe. On its screen, a map of the seven by seven chunks round it: click the chunks to clear (drag to choose several); its own, in the middle, is never dug. Then press Start, which it takes only with power in store; while it digs its map is held, and Stop halts it where it is. It digs layer by layer, two blocks a tick, each block's power by its hardness (stone 100 FE). Liquids in the chunks are taken out, and liquid just outside them is turned to cobblestone (stone with a Silk Touch book; netherrack in the Nether, end stone in the End) so none runs in. Chest minecarts, chest boats, item frames, paintings and armor stands in the chunks are taken in with what they hold. Enchanted books in its three slots shape it and are never used up: Silk Touch or Fortune for the drops, Efficiency for a block more a tick per level at more power, Unbreaking for less power. What it digs goes into a chest or a Long Hopper Intake below or beside it; with none, it waits. Mark items in its discard filter to have them voided. It keeps the chunks it works loaded while it works, and skips chunks its owner may not break blocks in. Kept waiting ten seconds for power or room, it lets them go until it can go on; far from everyone, it goes on only once its own chunk is loaded again. Inside the chunks it digs, a block its owner may not break - a claim's corner, a Storage Barrel too full to break - is left standing, and Jade counts them.",
        "電力だけで、チャンクを丸ごと、いちばん上のブロックから岩盤まで掘ります（ツルハシは要りません）。画面には周りの7×7チャンクの地図が出るので、掘るチャンクをクリックで選びます（ドラッグでまとめて選択）。真ん中の自身のチャンクは掘りません。選んだら「開始」を押します（電力が入っていないと押せません）。掘っている間は地図を変えられず、「停止」でその場で止まります。1層ずつ、1ティックに2ブロック掘り、ブロックごとの電力は硬さで決まります（石で100 FE）。チャンクの中の液体は取り除き、すぐ外側の液体は丸石（シルクタッチの本があれば石、ネザーではネザーラック、ジ・エンドではエンドストーン）に変えて流れ込まないようにします。チャンクの中のチェスト付きトロッコ、チェスト付きのボート、額縁、絵画、防具立ては、中身ごと回収します。3つのスロットに入れたエンチャントの本で働きが変わり、本は減りません。シルクタッチか幸運でドロップが、効率強化で1レベルごとに1ティック1ブロック速く（電力は増えます）、耐久力で電力が少なくなります。掘ったものは下か横のチェストやロングホッパー吸入口へ送り、置き場がなければ待ちます。捨てるもののフィルターに入れたアイテムは消します。掘っている間はそのチャンクを読み込んだままにし、所有者がブロックを壊せないチャンクは飛ばします。電力か置き場を10秒待つとチャンクを解放し、再開できるまで読み込みません。誰もいない遠くでは、自身のチャンクがまた読み込まれてから再開します。掘るチャンクの中でも、所有者が壊せないブロック（保護された土地の角や、中身が多すぎて壊せない大容量樽など）は掘らずに残し、その数をJadeに表示します。",
        "只靠电力就能把整个区块从最高的方块一直挖到基岩，不需要镐。界面上显示周围 7×7 区块的地图，点击要挖空的区块（拖动可一次选择多个）；中间它自己所在的区块不会挖。选好后按“开始”（没有电力时按不了）；挖掘期间地图不能更改，按“停止”即就地停下。它一层一层地挖，每刻 2 个方块，每个方块的耗电由硬度决定（石头 100 FE）。区块里的液体会被清除，紧贴区块外侧的液体会变成圆石（放了精准采集的书时变成石头，在下界变成下界岩，在末地变成末地石），不让它流进来。区块里的运输矿车、运输船、物品展示框、画和盔甲架会连同里面的东西一起收走。放进三个槽位的附魔书决定它的工作方式，书不会消耗：精准采集或时运影响掉落，效率每级每刻多挖一个方块（耗电也增加），耐久减少耗电。挖到的东西送进下方或旁边的箱子或长漏斗吸入口；没有时它会等待。放进销毁过滤的物品会被销毁。挖掘期间它会保持这些区块加载，并跳过主人不能破坏方块的区块。等待电力或空位达 10 秒时，它会释放这些区块，直到能继续时才重新加载；在无人的远处，要等它自己所在的区块再次加载后才会继续。在挖掘的区块里，主人不能破坏的方块（他人领地的一角、装得太满而无法破坏的大容量桶等）也会留下不挖，Jade 会显示留下的数量。",
        "只靠電力就能把整個區塊從最高的方塊一直挖到基岩，不需要鎬。介面上顯示周圍 7×7 區塊的地圖，點擊要挖空的區塊（拖曳可一次選擇多個）；中間它自己所在的區塊不會挖。選好後按「開始」（沒有電力時按不了）；挖掘期間地圖不能更改，按「停止」即就地停下。它一層一層地挖，每刻 2 個方塊，每個方塊的耗電由硬度決定（石頭 100 FE）。區塊裡的液體會被清除，緊貼區塊外側的液體會變成鵝卵石（放了絲綢之觸的書時變成石頭，在地獄變成地獄石，在終界變成終界石），不讓它流進來。區塊裡的儲物礦車、儲物船、物品展示框、繪畫和盔甲座會連同裡面的東西一起收走。放進三個槽位的附魔書決定它的工作方式，書不會消耗：絲綢之觸或幸運影響掉落，效率每級每刻多挖一個方塊（耗電也增加），耐久減少耗電。挖到的東西送進下方或旁邊的儲物箱或長漏斗吸入口；沒有時它會等待。放進銷毀過濾的物品會被銷毀。挖掘期間它會保持這些區塊載入，並跳過主人不能破壞方塊的區塊。等待電力或空位達 10 秒時，它會釋放這些區塊，直到能繼續時才重新載入；在無人的遠處，要等它自己所在的區塊再次載入後才會繼續。在挖掘的區塊裡，主人不能破壞的方塊（他人領地的一角、裝得太滿而無法破壞的大容量桶等）也會留下不挖，Jade 會顯示留下的數量。",
        "전력만으로 청크를 통째로, 가장 높은 블록부터 기반암까지 팝니다(곡괭이는 필요 없습니다). 화면에 주변 7×7 청크의 지도가 나오며, 팔 청크를 클릭해 고릅니다(드래그하면 여러 개 선택). 가운데 자신이 있는 청크는 파지 않습니다. 고른 뒤 「시작」을 누릅니다(전기가 없으면 누를 수 없습니다). 파는 동안에는 지도를 바꿀 수 없고, 「정지」를 누르면 그 자리에서 멈춥니다. 한 층씩, 1틱에 블록 2개를 파며, 블록마다 드는 전력은 단단함으로 정해집니다(돌 100 FE). 청크 안의 액체는 없애고, 바로 바깥의 액체는 조약돌(섬세한 손길 책이 있으면 돌, 네더에서는 네더랙, 엔드에서는 엔드 돌)로 바꿔 흘러들지 않게 합니다. 청크 안의 상자가 실린 광산 수레, 상자가 실린 보트, 아이템 액자, 그림, 갑옷 거치대는 안의 것과 함께 거둬들입니다. 세 칸에 넣은 마법이 부여된 책이 작동을 바꾸며, 책은 닳지 않습니다. 섬세한 손길이나 행운은 드롭을, 효율은 레벨마다 1틱에 블록 하나씩 더 빠르게(전력도 늘어남), 내구성은 전력을 줄입니다. 판 것은 아래나 옆의 상자나 롱 호퍼 흡입구로 보내고, 둘 곳이 없으면 기다립니다. 버릴 것 필터에 넣은 아이템은 없앱니다. 파는 동안 그 청크를 불러온 채로 두고, 주인이 블록을 부술 수 없는 청크는 건너뜁니다. 전력이나 둘 곳을 10초 기다리면 청크를 놓아 주고, 다시 팔 수 있을 때까지 불러오지 않습니다. 아무도 없는 먼 곳에서는 자신이 있는 청크가 다시 불러와진 뒤에 이어서 팝니다. 파는 청크 안에서도 주인이 부술 수 없는 블록(보호 구역의 모서리, 너무 가득 차서 부술 수 없는 저장통 등)은 파지 않고 남기며, 그 수를 Jade에 표시합니다.",
        "Vacía chunks enteros, desde su bloque más alto hasta la roca madre, solo con energía: sin pico. En su pantalla, un mapa de los siete por siete chunks de alrededor: haz clic en los chunks que vaciar (arrastra para elegir varios); el suyo, en el centro, nunca se excava. Luego pulsa Iniciar, que solo funciona con energía almacenada; mientras excava, su mapa queda fijo, y Detener la para donde está. Excava capa a capa, dos bloques por tic, y la energía de cada bloque depende de su dureza (piedra, 100 FE). Los líquidos de los chunks se quitan, y el líquido justo fuera de ellos se convierte en roca (en piedra con un libro de Toque de seda; en netherrack en el Nether y en piedra del End en el End) para que no entre. Las vagonetas con cofre, los botes con cofre, los marcos, los cuadros y los soportes para armadura de los chunks se recogen con lo que tengan. Los libros encantados de sus tres ranuras lo modifican y nunca se gastan: Toque de seda o Fortuna para lo que suelta, Eficiencia para un bloque más por tic y nivel a más energía, Irrompibilidad para menos energía. Lo que excava va a un cofre o una Toma de la tolva larga debajo o al lado; sin ninguno, espera. Marca objetos en su filtro de desecho para destruirlos. Mantiene cargados los chunks en los que trabaja mientras trabaja, y se salta los chunks donde su dueño no puede romper bloques. Si espera diez segundos por energía o sitio, los suelta hasta poder seguir; lejos de todos, solo sigue cuando su propio chunk vuelve a cargarse. Dentro de los chunks que excava, un bloque que su dueño no puede romper - la esquina de una protección, un barril demasiado lleno para romperlo - se deja en pie, y Jade los cuenta.",
        "Выкапывает целые чанки, от самого высокого блока до коренной породы, одной энергией: без кирки. На его экране карта семи на семь чанков вокруг: щёлкните чанки, которые нужно выкопать (протяните, чтобы выбрать несколько); его собственный, в середине, не копается. Затем нажмите «Пуск» — он запускается только с запасом энергии; пока он копает, карту не изменить, а «Стоп» останавливает его на месте. Копает слой за слоем, два блока за тик, энергия на блок зависит от его твёрдости (камень — 100 FE). Жидкости в чанках убираются, а жидкость сразу за их краем превращается в булыжник (в камень, если есть книга шёлкового касания; в незерак в Незере и в эндерняк в Энде), чтобы не затекала. Вагонетки и лодки с сундуком, рамки, картины и стойки для брони в чанках забираются вместе с содержимым. Чародейские книги в трёх его ячейках меняют его работу и не тратятся: Шёлковое касание или Удача — для добычи, Эффективность — на блок за тик быстрее за уровень при большей энергии, Прочность — меньше энергии. Выкопанное уходит в сундук или приёмник длинной воронки под ним или рядом; если их нет, он ждёт. Отметьте предметы в его фильтре уничтожения, чтобы они уничтожались. Пока работает, держит свои чанки загруженными и пропускает чанки, где владелец не может ломать блоки. Прождав десять секунд энергии или места, он отпускает их, пока не сможет продолжить; вдали от всех он продолжит, только когда его собственный чанк снова загрузится. Внутри копаемых чанков блок, который владелец не может сломать, — угол привата, бочка, слишком полная, чтобы её сломать, — остаётся стоять, а Jade показывает, сколько их.",
        "Esvazia chunks inteiros, do bloco mais alto até a rocha-matriz, só com energia: sem picareta. Na tela dele, um mapa dos sete por sete chunks ao redor: clique nos chunks a esvaziar (arraste para escolher vários); o dele, no meio, nunca é escavado. Depois aperte Iniciar, que só funciona com energia armazenada; enquanto escava, o mapa fica travado, e Parar a detém onde está. Escava camada por camada, dois blocos por tick, e a energia de cada bloco depende da dureza (pedra, 100 FE). Os líquidos dos chunks são retirados, e o líquido logo fora deles vira pedregulho (pedra com um livro de Toque Suave; netherrack no Nether e pedra do End no End) para não entrar. Carrinhos com baú, botes com baú, molduras, pinturas e suportes de armadura nos chunks são recolhidos com o que tiverem. Os livros encantados nos três espaços o modificam e nunca se gastam: Toque Suave ou Fortuna para o que cai, Eficiência para um bloco a mais por tick e nível com mais energia, Inquebrável para menos energia. O que escava vai para um baú ou uma Entrada do Funil Longo embaixo ou ao lado; sem nenhum, ele espera. Marque itens no filtro de descarte para destruí-los. Mantém carregados os chunks em que trabalha enquanto trabalha, e pula chunks onde o dono não pode quebrar blocos. Se espera dez segundos por energia ou espaço, ele os solta até poder continuar; longe de todos, só continua quando o próprio chunk volta a carregar. Dentro dos chunks que escava, um bloco que o dono não pode quebrar - o canto de uma proteção, um barril cheio demais para ser quebrado - fica de pé, e o Jade mostra quantos são.",
    ),
    "subtitles.nooktech.block.quarry.run": ("Quarry grinds", "クァーリーがガリガリと掘る", "采石机：嘎吱作响", "採石機嘎吱作響", "채석기가 갈아 댐",
                                            "Cantera muele", "Карьер скрежещет", "Pedreira tritura"),
    "nooktech.configuration.quarry": ('Quarry', 'クァーリー', '采石机', '採石機', '채석기', 'Cantera', 'Карьер', 'Pedreira'),
    "nooktech.configuration.quarry.tooltip": (
        "The Quarry: clears the chunks chosen on its map down to bedrock, for power alone, shaped by the enchanted books in it.",
        "クァーリー：地図で選んだチャンクを、電力だけで岩盤まで掘ります。入れたエンチャントの本で働きが変わります。",
        "采石机：只靠电力把地图上所选的区块挖到基岩，放入的附魔书会改变它的工作方式。",
        "採石機：只靠電力把地圖上所選的區塊挖到基岩，放入的附魔書會改變它的工作方式。",
        "채석기: 지도에서 고른 청크를 전력만으로 기반암까지 팝니다. 넣은 마법이 부여된 책에 따라 작동이 바뀝니다.",
        "La Cantera: vacía hasta la roca madre los chunks elegidos en su mapa, solo con energía, según los libros encantados que tenga.",
        "Карьер: выкапывает до коренной породы выбранные на карте чанки одной энергией; вложенные чародейские книги меняют его работу.",
        "A Pedreira: esvazia até a rocha-matriz os chunks escolhidos no mapa, só com energia, conforme os livros encantados nela.",
    ),
    "nooktech.configuration.largeQuarry": ('Large Quarry', '大型クァーリー', '大型采石机', '大型採石機', '대형 채석기', 'Cantera grande',
                                           'Большой карьер', 'Pedreira Grande'),
    "nooktech.configuration.largeQuarry.tooltip": (
        "The Large Quarry: the Quarry grown, clearing up to 65 by 65 chunks to bedrock as fast as the power fed in allows. Off, the Quarry stays.",
        "大型クァーリー：クァーリーを大きくしたもの。最大65×65チャンクを、入る電気の分だけ速く岩盤まで掘ります。切ってもクァーリーは残ります。",
        "大型采石机：采石机的放大版，最多把65×65个区块挖到基岩，电力越多越快。关闭后采石机仍保留。",
        "大型採石機：採石機的放大版，最多把65×65個區塊挖到基岩，電力越多越快。關閉後採石機仍保留。",
        "대형 채석기: 채석기를 키운 것으로, 최대 65×65 청크를 들어오는 전력만큼 빠르게 기반암까지 팝니다. 꺼도 채석기는 남습니다.",
        "La Cantera grande: la Cantera en grande, vacía hasta la roca madre hasta 65 por 65 chunks tan rápido como deje la energía. Apagada, la Cantera sigue.",
        "Большой карьер: увеличенный карьер, выкапывает до коренной породы до 65 на 65 чанков так быстро, как позволяет энергия. Выключен — карьер остаётся.",
        "A Pedreira Grande: a Pedreira em grande, esvazia até a rocha-matriz até 65 por 65 chunks tão rápido quanto a energia deixar. Desligada, a Pedreira fica."),
    # ---- the server's settings (nooktech-server.toml, TecServerConfig)
    "nooktech.configuration.section.nooktech.server.toml": ("Server", "サーバー", "服务器", "伺服器", "서버", "Servidor", "Сервер", "Servidor"),
    "nooktech.configuration.section.nooktech.server.toml.title": (
        "Server (the world's, synced to its players)", "サーバー（ワールドの設定。プレイヤーにも送られます）", "服务器（世界的设置，会同步给玩家）",
        "伺服器（世界的設定，會同步給玩家）", "서버 (월드 설정, 플레이어에게도 전달됨)", "Servidor (del mundo, enviado a sus jugadores)",
        "Сервер (настройки мира, передаются игрокам)", "Servidor (do mundo, enviado aos jogadores)"),
    "nooktech.configuration.chunkLoaders": ("Chunk Loaders", "チャンクローダー", "区块加载器", "區塊載入器", "청크 로더", "Cargadores de chunks",
                                            "Загрузчики чанков", "Carregadores de Chunks"),
    "nooktech.configuration.chunkLoaders.tooltip": (
        "What a Chunk Loader keeps loaded - chunks chosen on its map, as far round it as its speed gear reaches (up to 11 × 11) - and what that costs.",
        "チャンクローダーが読み込んだままにするもの（画面の地図で選び、届く範囲は加速ギアしだいで最大11×11チャンク）と、その費用。",
        "区块加载器保持加载的区块（在界面的地图上选择，范围随加速齿轮而定，最大 11×11 个区块）及其耗费。",
        "區塊載入器保持載入的區塊（在介面的地圖上選擇，範圍隨加速齒輪而定，最大 11×11 個區塊）及其耗費。",
        "청크 로더가 불러온 채 유지하는 것(화면의 지도에서 고르며, 범위는 가속 기어에 따라 최대 11×11 청크)과 그 비용.",
        "Lo que mantiene cargado un Cargador de chunks - chunks elegidos en su mapa, tan lejos como alcance su engranaje acelerador (hasta 11 × 11) - y lo que cuesta.",
        "Что держит загруженным загрузчик чанков — чанки, выбранные на его карте, так далеко, как позволяет ускоряющая шестерня (до 11 × 11), — и сколько это стоит.",
        "O que um Carregador de Chunks mantém carregado - chunks escolhidos no mapa dele, até onde a engrenagem aceleradora alcançar (até 11 × 11) - e quanto custa.",
    ),
    "nooktech.configuration.chunksPerPlayer": ("Chunks per player", "1人あたりのチャンク数", "每名玩家的区块数", "每名玩家的區塊數", "플레이어당 청크 수",
                                               "Chunks por jugador", "Чанков на игрока", "Chunks por jogador"),
    "nooktech.configuration.chunksPerPlayer.tooltip": (
        "The chunks one player's Chunk Loaders keep loaded at most, all of them together, in every dimension. Past it, a loader keeps the chunks nearest it and says it is over the limit. 121 by default: one velarium loader's whole 11 × 11.",
        "1人のプレイヤーのチャンクローダーが、全ディメンション合計で保持できるチャンク数の上限。超えると、ローダーは近いチャンクから保持し、上限を超えていると表示します。初期値の121は、ヴェラリウムのギアを入れたローダー1台の11×11全体です。",
        "一名玩家的区块加载器在所有维度中合计最多保持的区块数。超出时，加载器从最近的区块起保持，并显示超出上限。默认 121，即一台装有维拉里姆齿轮的加载器的整个 11×11。",
        "一名玩家的區塊載入器在所有維度中合計最多保持的區塊數。超出時，載入器從最近的區塊起保持，並顯示超出上限。預設 121，即一台裝有維拉里姆齒輪的載入器的整個 11×11。",
        "한 플레이어의 청크 로더가 모든 차원을 합쳐 유지할 수 있는 청크 수의 상한. 넘으면 로더는 가까운 청크부터 유지하고 한도를 넘었다고 알립니다. 기본값 121은 벨라리움 기어를 넣은 로더 한 대의 11×11 전체입니다.",
        "Los chunks que mantienen como mucho los cargadores de un jugador, todos juntos, en todas las dimensiones. Por encima, un cargador mantiene los más cercanos y avisa de que se pasa del límite. 121 por defecto: los 11 × 11 enteros de un cargador con engranaje de velario.",
        "Сколько чанков держат самое большее все загрузчики одного игрока вместе, во всех измерениях. Сверх этого загрузчик держит ближайшие и сообщает о превышении. По умолчанию 121: весь квадрат 11 × 11 одного загрузчика с велариевой шестернёй.",
        "Os chunks que os carregadores de um jogador mantêm no máximo, todos juntos, em todas as dimensões. Acima disso, um carregador mantém os mais próximos e avisa que passou do limite. 121 por padrão: os 11 × 11 inteiros de um carregador com engrenagem de velário.",
    ),
    "nooktech.configuration.ownerOnline": ("Only while the owner is on", "所有者がいる間だけ", "仅在主人在线时", "僅在主人在線時", "주인이 접속해 있을 때만",
                                           "Solo con el dueño conectado", "Только пока владелец в сети", "Só com o dono conectado"),
    "nooktech.configuration.ownerOnline.tooltip": (
        "Keep a Chunk Loader's chunks only while its owner is on the server; they are loaded again when the owner comes back.",
        "所有者がサーバーにいる間だけ、チャンクローダーのチャンクを保持します。所有者が戻ると再び読み込みます。",
        "只在主人在服务器上时保持区块加载器的区块；主人回来后会再次加载。",
        "只在主人在伺服器上時保持區塊載入器的區塊；主人回來後會再次載入。",
        "주인이 서버에 있을 때만 청크 로더의 청크를 유지합니다. 주인이 돌아오면 다시 불러옵니다.",
        "Mantener los chunks de un cargador solo mientras su dueño está en el servidor; se cargan de nuevo cuando vuelve.",
        "Держать чанки загрузчика, только пока его владелец на сервере; они загрузятся снова, когда он вернётся.",
        "Manter os chunks de um carregador só enquanto o dono está no servidor; eles carregam de novo quando ele volta.",
    ),
    "nooktech.configuration.energyPerChunk": ("Power per chunk", "チャンクあたりの電力", "每个区块的耗电", "每個區塊的耗電", "청크당 전력",
                                              "Energía por chunk", "Энергия на чанк", "Energia por chunk"),
    "nooktech.configuration.energyPerChunk.tooltip": (
        "The power each kept chunk costs, in FE a tick (Nookworks' energy use setting applies too).",
        "保持するチャンク1つあたりの電力（FE/t）。Nookworksの消費電力の設定もかかります。",
        "每保持一个区块的耗电，单位 FE/t（Nookworks 的耗电设置同样生效）。",
        "每保持一個區塊的耗電，單位 FE/t（Nookworks 的耗電設定同樣生效）。",
        "유지하는 청크 하나마다 드는 전력(FE/t). Nookworks의 전력 사용 설정도 적용됩니다.",
        "La energía que cuesta cada chunk mantenido, en FE por tic (también se aplica el ajuste de consumo de Nookworks).",
        "Энергия на каждый удерживаемый чанк, в FE за тик (настройка расхода энергии Nookworks тоже действует).",
        "A energia que cada chunk mantido custa, em FE por tick (o ajuste de consumo de Nookworks também vale).",
    ),
    # ---- the Enchantment Extractor
    "block.nooktech.enchantment_extractor": ("Enchantment Extractor", "エンチャント抽出機", "附魔提取机", "附魔提取機", "마법 추출기",
                                             "Desencantadora", "Извлекатель чар", "Extratora de Encantamentos"),
    "tooltip.nooktech.hint.enchantment_extractor": (
        "Takes an item's enchantments off onto Books, one at a time",
        "アイテムのエンチャントを1つずつ本に移します",
        "把物品上的附魔一次一个转移到书上",
        "把物品上的附魔一次一個轉移到書上",
        "아이템의 마법을 하나씩 책으로 옮깁니다",
        "Pasa los encantamientos de un objeto a Libros, de uno en uno",
        "Переносит чары с предмета на Книги по одной",
        "Passa os encantamentos de um item para Livros, um por vez",
    ),
    "gui.nooktech.enchantment_extractor.empty": (
        "Put in an enchanted item, then choose the enchantment to take off",
        "エンチャントされた\nアイテムを入れ、\n取り出す種類を\n選んでください",
        "放入附魔过的物品，\n然后选择要取出的附魔",
        "放入附魔過的物品，\n然後選擇要取出的附魔",
        "마법이 부여된\n아이템을 넣고,\n꺼낼 마법을\n고르세요",
        "Pon un objeto encantado y elige el encantamiento que quieres sacar",
        "Положите зачарованный предмет и выберите, какие чары снять",
        "Coloque um item encantado e escolha o encantamento a retirar",
    ),
    "gui.nooktech.enchantment_extractor.takes_off": (
        "Takes off:",
        "取り出す種類：",
        "取出：",
        "取出：",
        "꺼낼 마법:",
        "Saca:",
        "Снимает:",
        "Retira:",
    ),
    "gui.nooktech.enchantment_extractor.passes": (
        "Items without it pass on below",
        "持っていない\nアイテムは\nそのまま下へ送ります",
        "没有它的物品\n直接送往下方",
        "沒有它的物品\n直接送往下方",
        "그 마법이 없는 아이템은 그대로 아래로 보냅니다",
        "Lo que no lo tenga pasa abajo tal cual",
        "Предметы без них уходят вниз как есть",
        "O que não o tiver passa para baixo como está",
    ),
    "gui.nooktech.enchantment_extractor.chosen": (
        "Takes off: %s",
        "取り出す種類：%s",
        "取出：%s",
        "取出：%s",
        "꺼낼 마법: %s",
        "Saca: %s",
        "Снимает: %s",
        "Retira: %s",
    ),
    "gui.nooktech.enchantment_extractor.cost": (
        "%s levels: %s mB of liquid experience",
        "%sレベル分：液体経験値%s mB",
        "%s 级：%s mB 液态经验",
        "%s 級：%s mB 液態經驗",
        "%s레벨분: 액체 경험치 %s mB",
        "%s niveles: %s mB de experiencia líquida",
        "Уровней: %s, это %s mB жидкого опыта",
        "%s níveis: %s mB de Experiência Líquida",
    ),
    "gui.nooktech.enchantment_extractor.curse": (
        "Curses never come off",
        "呪いは取り出せません",
        "诅咒无法取出",
        "詛咒無法取出",
        "저주는 꺼낼 수 없습니다",
        "Las maldiciones nunca salen",
        "Проклятия не снимаются",
        "Maldições nunca saem",
    ),
    "gui.nooktech.status.no_choice": (
        "Choose an enchantment", "エンチャントを選んでください", "请选择附魔", "請選擇附魔", "마법을 고르세요", "Elige un encantamiento",
        "Выберите чары", "Escolha um encantamento",
    ),
    "gui.nooktech.status.no_choice.detail": (
        "Click the one to take off in the list; it stays chosen for what comes in next",
        "一覧から取り出すエンチャントをクリックしてください。次に入る物にも選ばれたままです",
        "在列表中点击要取出的附魔；之后放入的物品也保持此选择",
        "在列表中點擊要取出的附魔；之後放入的物品也保持此選擇",
        "목록에서 꺼낼 마법을 클릭하세요. 다음에 들어오는 것에도 선택된 채로 남습니다",
        "Haz clic en la lista en el que quieras sacar; sigue elegido para lo que entre después",
        "Щёлкните в списке чары, которые нужно снять; выбор сохранится и для следующих предметов",
        "Clique na lista no que quer retirar; ele continua escolhido para o que entrar depois",
    ),
    "gui.nooktech.status.no_book": (
        "No book", "本がありません", "没有书", "沒有書", "책이 없습니다", "Sin libro", "Нет книги", "Sem livro",
    ),
    "gui.nooktech.status.no_book.detail": (
        "Each enchantment taken off goes onto a plain Book: put Books in the slot under the item",
        "取り出したエンチャントは1つにつき本1冊に移ります。アイテムの下の枠に本を入れてください",
        "每取出一个附魔需要一本书：在物品下方的槽位放入书",
        "每取出一個附魔需要一本書：在物品下方的欄位放入書",
        "꺼낸 마법 하나마다 책 한 권이 필요합니다. 아이템 아래 칸에 책을 넣으세요",
        "Cada encantamiento que sale va a un Libro: pon Libros en la ranura bajo el objeto",
        "Каждые снятые чары ложатся на Книгу: положите Книги в ячейку под предметом",
        "Cada encantamento retirado vai para um Livro: coloque Livros no espaço abaixo do item",
    ),
    "message.nooktech.enchantment_extractor.experience_only": (
        "An Enchantment Extractor takes Liquid Experience alone",
        "エンチャント抽出機に入れられるのは液体経験値だけです",
        "附魔提取机只接受液态经验",
        "附魔提取機只接受液態經驗",
        "마법 추출기에는 액체 경험치만 넣을 수 있습니다",
        "Una Desencantadora solo acepta Experiencia líquida",
        "Извлекатель чар принимает только жидкий опыт",
        "Uma Extratora de Encantamentos só aceita Experiência Líquida",
    ),
    "message.nooktech.enchantment_extractor.no_room": (
        "No room in the Enchantment Extractor for that (%s / %s mB)",
        "エンチャント抽出機に入りきりません（%s / %s mB）",
        "附魔提取机里放不下（%s / %s mB）",
        "附魔提取機裡放不下（%s / %s mB）",
        "마법 추출기에 들어갈 공간이 없습니다 (%s / %s mB)",
        "No cabe eso en la Desencantadora (%s / %s mB)",
        "В извлекателе чар нет для этого места (%s / %s mB)",
        "Não há espaço na Extratora de Encantamentos para isso (%s / %s mB)",
    ),
    "nooktech.configuration.enchantmentExtractor": ("Enchantment Extractor", "エンチャント抽出機", "附魔提取机", "附魔提取機", "마법 추출기",
                                                    "Desencantadora", "Извлекатель чар", "Extratora de Encantamentos"),
    "nooktech.configuration.enchantmentExtractor.tooltip": (
        "Takes one enchantment at a time off an item onto a plain Book, paid in Liquid Experience at the anvil's price and power. Curses stay.",
        "アイテムのエンチャントを1つずつ本に移す機械。金床と同じ値段を液体経験値で払い、電力で動きます。呪いは取り出せません。",
        "把物品上的附魔一次一个转移到书上的机器，以液态经验支付与铁砧相同的价格，靠电力运转。诅咒无法取出。",
        "把物品上的附魔一次一個轉移到書上的機器，以液態經驗支付與鐵砧相同的價格，靠電力運轉。詛咒無法取出。",
        "아이템의 마법을 하나씩 책으로 옮기는 기계. 모루와 같은 값을 액체 경험치로 내고 전력으로 움직입니다. 저주는 꺼낼 수 없습니다.",
        "Pasa los encantamientos de un objeto a un Libro de uno en uno, pagando en Experiencia líquida el precio del yunque, con energía. Las maldiciones se quedan.",
        "Переносит чары с предмета на Книгу по одной, за жидкий опыт по цене наковальни и энергию. Проклятия остаются.",
        "Passa os encantamentos de um item para um Livro um por vez, pagando em Experiência Líquida o preço da bigorna, com energia. Maldições ficam.",
    ),
    "jei.nooktech.info.enchantment_extractor": (
        "Takes one enchantment off an enchanted item onto a plain Book, the item keeping its other enchantments, its durability and its repair cost as they were; an Enchanted Book with several is split so, one per Book (one with a single enchantment is not taken). Choose the enchantment in its screen's list: the choice is kept as a kind, so a line fed by hopper goes on taking that kind off, and what comes in without it passes on below unchanged. Curses never come off. A job costs what an Anvil charges to put that enchantment on from a book, in full, each level priced as a level-30 player pays for it (as the Enchanter prices its levels), paid in Nookworks' Liquid Experience (piped in by Experience Pipe or poured in from a bucket or bottle), and power. What it makes goes into the container below, or with none there drops below. Broken, it keeps its liquid experience in its item.",
        "エンチャントされたアイテムからエンチャントを1つ取り出して本に移します。アイテムに残るほかのエンチャント、耐久値、修理コストは元のままです。エンチャントが複数付いたエンチャントの本は、同じように1冊に1つずつ分けられます（エンチャントが1つだけの本は入れられません）。取り出すエンチャントは画面の一覧で選びます。選んだ種類は記憶されるので、ホッパーで流し込むラインではその種類を取り出し続け、それを持たない物はそのまま下へ送ります。呪いは取り出せません。1回の費用は、そのエンチャントを本から付けるときに金床が求めるレベルそのままです。1レベルはレベル30のプレイヤーが払う分の経験値で数え（エンチャント機と同じ）、Nookworksの液体経験値（経験値パイプで送るか、バケツや瓶で注ぎます）と電力で払います。できた物は下の容器に入り、なければ下に落とします。壊しても液体経験値はアイテムに残ります。",
        "从附魔物品上取出一个附魔转移到书上，物品的其余附魔、耐久和修复花费保持原样；带有多个附魔的附魔书也能这样一本一个地拆分（只有一个附魔的书不能放入）。在界面的列表中选择要取出的附魔：所选种类会被记住，用漏斗送入的生产线会一直取出这一种，没有它的物品原样送往下方。诅咒无法取出。每次的费用就是用铁砧从书上附上该附魔所需的全部等级，每级按 30 级玩家支付的经验计价（与附魔机相同），以 Nookworks 液态经验（用经验管道送入，或用桶、瓶倒入）和电力支付。产物进入下方容器，没有容器时掉在下方。破坏后液态经验会保留在物品中。",
        "從附魔物品上取出一個附魔轉移到書上，物品的其餘附魔、耐久和修復花費保持原樣；帶有多個附魔的附魔書也能這樣一本一個地拆分（只有一個附魔的書不能放入）。在介面的列表中選擇要取出的附魔：所選種類會被記住，用漏斗送入的生產線會一直取出這一種，沒有它的物品原樣送往下方。詛咒無法取出。每次的費用就是用鐵砧從書上附上該附魔所需的全部等級，每級按 30 級玩家支付的經驗計價（與附魔機相同），以 Nookworks 液態經驗（用經驗管道送入，或用桶、瓶倒入）和電力支付。產物進入下方容器，沒有容器時掉在下方。破壞後液態經驗會保留在物品中。",
        "마법이 부여된 아이템에서 마법을 하나 꺼내 책으로 옮깁니다. 아이템의 나머지 마법, 내구도, 수리 비용은 그대로입니다. 마법이 여러 개 붙은 마법이 부여된 책도 이렇게 한 권에 하나씩 나눌 수 있습니다(마법이 하나뿐인 책은 넣을 수 없습니다). 꺼낼 마법은 화면의 목록에서 고릅니다. 고른 종류는 기억되므로, 호퍼로 넣는 라인에서는 그 종류를 계속 꺼내고, 그것이 없는 것은 그대로 아래로 보냅니다. 저주는 꺼낼 수 없습니다. 한 번의 비용은 그 마법을 책에서 붙일 때 모루가 요구하는 레벨 그대로를 30레벨 플레이어가 내는 경험치로 계산하며(마법 부여기와 같음), Nookworks 액체 경험치(경험치 파이프로 넣거나 양동이나 병으로 붓습니다)와 전력으로 냅니다. 결과물은 아래 컨테이너에 들어가고, 없으면 아래로 떨어뜨립니다. 부숴도 액체 경험치는 아이템에 남습니다.",
        "Saca un encantamiento de un objeto encantado y lo pasa a un Libro; el objeto conserva sus otros encantamientos, su durabilidad y su coste de reparación tal cual. Un Libro encantado con varios se separa así, uno por Libro (uno con un solo encantamiento no se admite). Elige el encantamiento en la lista de su pantalla: la elección se guarda como un tipo, así que una línea con tolvas sigue sacando ese tipo, y lo que entra sin él pasa abajo sin cambios. Las maldiciones nunca salen. Cada trabajo cuesta lo que cobra un Yunque por poner ese encantamiento desde un libro, completo, cada nivel al precio que paga un jugador de nivel 30 (como la Encantadora), en experiencia líquida de Nookworks (por Tubería de experiencia o vertida con un cubo o un frasco), y energía. Lo que hace va al contenedor de abajo o, si no hay ninguno, cae por debajo. Al romperla, guarda su experiencia líquida en el objeto.",
        "Снимает одни чары с зачарованного предмета на Книгу; у предмета остаются прочие чары, прочность и стоимость починки, как были. Чародейская книга с несколькими чарами так же делится, по одной на Книгу (книга с одними чарами не принимается). Чары выбираются в списке на экране: выбор запоминается как вид, так что линия с воронками продолжает снимать этот вид, а предметы без него уходят вниз без изменений. Проклятия не снимаются. Работа стоит столько же, сколько наковальня берёт за наложение этих чар с книги, полностью, каждый уровень по цене игрока 30-го уровня (как у Зачаровывателя), жидким опытом Nookworks (по трубе опыта или из ведра или бутылочки) и энергией. Результат уходит в контейнер снизу, а без него выпадает вниз. Сломанный, он сохраняет жидкий опыт в предмете.",
        "Retira um encantamento de um item encantado e o passa para um Livro; o item mantém os outros encantamentos, a durabilidade e o custo de reparo como estavam. Um Livro Encantado com vários é dividido assim, um por Livro (um com um só encantamento não é aceito). Escolha o encantamento na lista da tela: a escolha fica guardada como um tipo, então uma linha alimentada por Funil continua retirando esse tipo, e o que entra sem ele passa para baixo sem mudanças. Maldições nunca saem. Cada trabalho custa o que uma Bigorna cobra para pôr esse encantamento a partir de um livro, completo, cada nível ao preço que um jogador de nível 30 paga (como a Encantadora), em Experiência Líquida de Nookworks (por Cano de Experiência ou despejada com um balde ou frasco), e energia. O resultado vai para o recipiente abaixo ou, sem nenhum, cai por baixo. Quebrada, guarda a Experiência Líquida no item.",
    ),
    "subtitles.nooktech.block.enchantment_extractor.run": (
        "Enchantment Extractor grinds",
        "エンチャント抽出機がガリガリと削る",
        "附魔提取机：嘎吱研磨",
        "附魔提取機嘎吱研磨",
        "마법 추출기가 드르륵거림",
        "Desencantadora raspa",
        "Извлекатель чар скрежещет",
        "Extratora de Encantamentos raspa",
    ),
    # ---- the Block Breaker, the Block Placer and the Power Meter (dev.nooktech.automation, dev.nooktech.power)
    "block.nooktech.block_breaker": ("Block Breaker", "ブロック破壊機", "方块破坏机", "方塊破壞機", "블록 파괴기", "Rompedora de bloques",
                                     "Разрушитель блоков", "Quebrador de Blocos"),
    "block.nooktech.block_placer": ("Block Placer", "ブロック設置機", "方块放置机", "方塊放置機", "블록 설치기", "Colocadora de bloques",
                                    "Установщик блоков", "Colocador de Blocos"),
    "block.nooktech.power_meter": ("Power Meter", "電力計", "电力计", "電力計", "전력계", "Medidor de energía", "Измеритель мощности",
                                   "Medidor de Energia"),
    "tooltip.nooktech.hint.block_breaker": (
        "Breaks the block in front of it, on power; set it facing what it is to break",
        "前のブロックを電力で壊します。壊す方に向けて置きます",
        "用电力破坏前方的方块；对着要破坏的方向放置",
        "用電力破壞前方的方塊；對著要破壞的方向放置",
        "앞의 블록을 전력으로 부숩니다. 부술 쪽을 향해 놓습니다",
        "Rompe con energía el bloque de delante; se coloca mirando a lo que debe romper",
        "Ломает блок перед собой за энергию; ставится лицом к тому, что ломать",
        "Quebra com energia o bloco à frente; coloque-o virado para o que deve quebrar",
    ),
    "tooltip.nooktech.hint.block_placer": (
        "Sets the blocks in it down in front of it; its mouth faces you as it is set down",
        "中のブロックを前に設置します。置くと口がこちらを向きます",
        "把里面的方块放置到前方；放下时出口朝向你",
        "把裡面的方塊放置到前方；放下時出口朝向你",
        "안의 블록을 앞에 설치합니다. 놓으면 입구가 나를 향합니다",
        "Coloca delante los bloques que lleva; al ponerla, su boca mira hacia ti",
        "Ставит лежащие в нём блоки перед собой; при установке его раструб смотрит на вас",
        "Coloca à frente os blocos que tem; ao ser colocado, a boca fica virada para você",
    ),
    "tooltip.nooktech.hint.power_meter": (
        "Set in a line of Energy Cable: shows the power passing from blue to amber",
        "エネルギーケーブルの途中に置き、青から橙の端子へ通る電力を表示します",
        "接在能量线缆中间，显示从蓝色端子流向橙色端子的电力",
        "接在能量纜線中間，顯示從藍色端子流向橙色端子的電力",
        "에너지 케이블 중간에 놓으면 파랑에서 주황 단자로 지나는 전력을 보여 줍니다",
        "Va en una línea de Cable de energía: muestra la energía que pasa del borne azul al ámbar",
        "Ставится в линию Энергокабеля: показывает энергию, идущую от синего вывода к янтарному",
        "Fica numa linha de Cabo de Energia: mostra a energia que passa do terminal azul ao âmbar",
    ),
    "gui.nooktech.status.nothing_to_break": ("Nothing in front to break", "前に壊すものがありません", "前方没有可破坏的方块",
                                             "前方沒有可破壞的方塊", "앞에 부술 것이 없음", "Nada que romper delante", "Впереди нечего ломать",
                                             "Nada à frente para quebrar"),
    "gui.nooktech.status.cannot_break": ("Can't break what's in front", "前のブロックは壊せません", "无法破坏前方的方块", "無法破壞前方的方塊",
                                         "앞의 블록은 부술 수 없음", "No puede romper lo de delante", "Не может сломать блок впереди",
                                         "Não consegue quebrar o bloco à frente"),
    "gui.nooktech.status.cannot_break.detail": (
        "No tool breaks the block in front of it (bedrock and the like)",
        "前のブロックはどの道具でも壊せません（岩盤など）",
        "前方的方块任何工具都无法破坏（如基岩）",
        "前方的方塊任何工具都無法破壞（如基岩）",
        "앞의 블록은 어떤 도구로도 부술 수 없습니다(기반암 등)",
        "Ninguna herramienta rompe el bloque de delante (la roca madre y similares)",
        "Блок впереди не ломается никаким инструментом (коренная порода и подобное)",
        "Nenhuma ferramenta quebra o bloco à frente (rocha-matriz e afins)",
    ),
    "gui.nooktech.status.front_protected": ("Not allowed here: the front is protected", "前の場所は保護されています",
                                            "前方受保护，无法操作", "前方受保護，無法操作", "앞쪽이 보호되어 있음",
                                            "No se permite: el frente está protegido", "Нельзя: место впереди защищено",
                                            "Proibido: a frente é protegida"),
    "gui.nooktech.status.front_protected.detail": (
        "The place in front of it is on land whoever set it down may not change: a claim (or spawn protection) keeps it",
        "前の場所が、置いた人の手を加えられない土地（保護された土地やスポーン保護）にあります",
        "前方位于放置者无权改动的土地上：受领地保护（或出生点保护）",
        "前方位於放置者無權改動的土地上：受領地保護（或出生點保護）",
        "앞쪽이 놓은 사람이 손댈 수 없는 땅에 있습니다. 영역 보호(또는 스폰 보호)에 막혀 있습니다",
        "El sitio de delante está en un terreno que quien lo colocó no puede cambiar: una protección (o la del punto de aparición) lo impide",
        "Место впереди на земле, которую поставивший не может менять: она защищена приватом (или защитой спавна)",
        "O lugar à frente está num terreno que quem o colocou não pode mudar: uma proteção (ou a do ponto de surgimento) impede",
    ),
    # r21 round 4: the Block Placer before a drive belt (U10-2), the Block Breaker before a barrel too full (U9-4) or with
    # no owner (U9-2), the Enchanter waiting on its Data Bank (U9-1), a stranger at a furnace's pipe (U6-1)
    "gui.nooktech.status.belt_in_way": ("A drive belt runs through the front", "前をベルトが通っています", "前方有传动带经过",
                                        "前方有傳動帶經過", "앞으로 구동 벨트가 지나감", "Por delante pasa una correa de transmisión",
                                        "Впереди проходит приводной ремень", "Uma correia de transmissão passa à frente"),
    "gui.nooktech.status.belt_in_way.detail": (
        "Nothing is set down in a drive belt's way, by hand or by machine: move the belt, or point the Placer elsewhere",
        "ドライブホイールのベルトが通る場所には、手でも機械でも置けません。ベルトを動かすか、設置機の向きを変えてください",
        "传动带经过的地方，徒手和机器都无法放置：请移开传动带，或让放置机朝向别处",
        "傳動帶經過的地方，徒手和機器都無法放置：請移開傳動帶，或讓放置機朝向別處",
        "구동 벨트가 지나가는 곳에는 손으로도 기계로도 놓을 수 없습니다. 벨트를 옮기거나 설치기를 다른 쪽으로 돌리세요",
        "En el camino de una correa de transmisión no se coloca nada, ni a mano ni con máquinas: mueve la correa o apunta la Colocadora a otro lado",
        "На пути приводного ремня ничего не ставится ни рукой, ни машиной: перенесите ремень или поверните установщик",
        "Nada é colocado no caminho de uma correia de transmissão, nem à mão nem por máquina: mude a correia ou vire o Colocador para outro lado",
    ),
    "gui.nooktech.status.too_full_to_break": ("The barrel in front is too full to break", "前の樽は中身が多すぎて壊せません",
                                              "前方的桶装得太满，无法破坏", "前方的桶裝得太滿，無法破壞", "앞의 통이 너무 차서 부술 수 없음",
                                              "El barril de delante está demasiado lleno para romperlo",
                                              "Бочка впереди слишком полна, чтобы её сломать", "O barril à frente está cheio demais para quebrar"),
    "gui.nooktech.status.too_full_to_break.detail": (
        "A Storage Barrel holding more than a hand may break is not broken by machines either: take some out of it first",
        "手で壊せないほど中身の入った大容量樽は、機械でも壊せません。先に中身を減らしてください",
        "装得太满、徒手无法破坏的大容量桶，机器也无法破坏：请先取出一些",
        "裝得太滿、徒手無法破壞的大容量桶，機器也無法破壞：請先取出一些",
        "손으로 부술 수 없을 만큼 가득 찬 저장통은 기계로도 부술 수 없습니다. 먼저 내용물을 덜어 내세요",
        "Un barril de almacenamiento con más de lo que se puede romper a mano tampoco lo rompen las máquinas: saca algo antes",
        "Бочку хранения, которую из-за содержимого нельзя сломать рукой, не ломают и машины: сначала выньте часть",
        "Um barril de armazenamento com mais do que se pode quebrar à mão também não é quebrado por máquinas: tire algo antes",
    ),
    "gui.nooktech.status.block_breaker.no_owner.detail": (
        "Set down by no player, it breaks nothing: break it and set it down again yourself",
        "プレイヤーが置いたものではないので、何も壊しません。一度壊して、自分で置き直してください",
        "不是玩家放置的，因此不会破坏任何东西：请拆下后自己重新放置",
        "不是玩家放置的，因此不會破壞任何東西：請拆下後自己重新放置",
        "플레이어가 놓은 것이 아니라서 아무것도 부수지 않습니다. 부순 뒤 직접 다시 놓으세요",
        "No la puso ningún jugador, así que no rompe nada: rómpela y vuelve a ponerla tú",
        "Его поставил не игрок, поэтому он ничего не ломает: сломайте его и поставьте заново сами",
        "Nenhum jogador o colocou, então não quebra nada: quebre-o e coloque-o de novo você mesmo",
    ),
    "gui.nooktech.status.no_bank.detail": (
        "The Data Bank beside it needs power and the enchantment learned at that level",
        "隣のデータバンクに電気と、そのレベルの記録が必要です",
        "旁边的数据库需要有电，并已记住该等级",
        "旁邊的資料庫需要有電，並已記住該等級",
        "옆의 데이터 뱅크에 전기와 그 레벨의 기록이 필요합니다",
        "El Banco de datos de al lado necesita energía y el encantamiento aprendido a ese nivel",
        "Банку данных рядом нужны энергия и эти чары на этом уровне",
        "O Banco de Dados ao lado precisa de energia e do encantamento aprendido nesse nível",
    ),
    "gui.nooktech.enchanter.bank.book_known": ("Already learned: take the book out", "覚えている本です：本を出してください",
                                              "已记住：请取回书", "已記住：請取回書", "이미 기억함: 책을 꺼내세요",
                                              "Ya aprendido: saca el libro", "Уже изучено: заберите книгу", "Já aprendido: tire o livro"),
    "gui.nooktech.status.waiting_pulse": ("Waiting for a redstone pulse", "レッドストーン信号を待っています", "等待红石信号", "等待紅石訊號",
                                          "레드스톤 신호를 기다리는 중", "Esperando un pulso de redstone", "Ждёт импульса редстоуна",
                                          "Esperando um pulso de redstone"),
    "gui.nooktech.status.waiting_pulse.detail": (
        "It works once each time a signal comes on",
        "信号が入るたびに1回動きます",
        "每次信号接通工作一次",
        "每次訊號接通運作一次",
        "신호가 들어올 때마다 한 번 작동합니다",
        "Trabaja una vez cada vez que llega una señal",
        "Срабатывает один раз на каждый сигнал",
        "Trabalha uma vez a cada sinal",
    ),
    "gui.nooktech.status.nothing_to_place": ("No blocks to place", "設置するブロックがありません", "没有可放置的方块", "沒有可放置的方塊",
                                             "설치할 블록이 없음", "Sin bloques que colocar", "Нет блоков для установки", "Sem blocos para colocar"),
    "gui.nooktech.status.front_taken": ("The space in front is taken", "前の場所がふさがっています", "前方已被占用", "前方已被佔用",
                                        "앞자리가 막혀 있음", "El espacio de delante está ocupado", "Место впереди занято",
                                        "O espaço à frente está ocupado"),
    "gui.nooktech.status.front_taken.detail": (
        "It sets blocks only where one could go by hand: into air, water, grass and the like",
        "手で置けるところ（空気、水、草など）にだけブロックを置きます",
        "只会在手能放置方块的地方放置：空气、水、草等",
        "只會在手能放置方塊的地方放置：空氣、水、草等",
        "손으로 놓을 수 있는 곳(공기, 물, 풀 등)에만 블록을 놓습니다",
        "Solo coloca bloques donde podría ponerse uno a mano: en aire, agua, hierba y similares",
        "Ставит блоки только туда, куда можно поставить рукой: в воздух, воду, траву и подобное",
        "Só coloca blocos onde se poderia pôr um à mão: no ar, na água, na grama e afins",
    ),
    "gui.nooktech.status.cannot_place": ("Can't place that there", "そこには置けません", "无法放置在那里", "無法放置在那裡",
                                         "거기에는 놓을 수 없음", "No se puede colocar ahí", "Туда не поставить", "Não dá para colocar ali"),
    "gui.nooktech.status.cannot_place.detail": (
        "The block in its first filled slot can't stand in front of it (a sapling wants soil, a torch something to stand on), or a creature is in the way",
        "最初の枠のブロックは前の場所に置けません（苗木には土、松明には支えが必要など）。生き物がじゃましていることもあります",
        "第一个有物品的槽位中的方块无法放在前方（树苗需要泥土、火把需要依附），也可能有生物挡着",
        "第一個有物品的槽位中的方塊無法放在前方（樹苗需要泥土、火把需要依附），也可能有生物擋著",
        "첫 번째로 채워진 칸의 블록은 앞에 놓을 수 없습니다(묘목은 흙, 횃불은 받침이 필요 등). 생물이 막고 있을 수도 있습니다",
        "El bloque de su primera casilla llena no puede ir delante (un brote necesita tierra, una antorcha apoyo), o hay una criatura en medio",
        "Блок из первой занятой ячейки нельзя поставить впереди (саженцу нужна земля, факелу опора), или мешает существо",
        "O bloco do primeiro espaço ocupado não pode ficar à frente (uma muda precisa de terra, uma tocha de apoio), ou há uma criatura no caminho",
    ),
    "gui.nooktech.status.no_flow": ("No power coming in", "電力が入ってきていません", "没有电力输入", "沒有電力輸入", "들어오는 전력이 없음",
                                    "No entra energía", "Энергия не поступает", "Nenhuma energia entrando"),
    "gui.nooktech.status.no_receiver": ("Nothing takes the power", "電力の受け手がありません", "没有接收电力的设备", "沒有接收電力的設備",
                                        "전력을 받을 곳이 없음", "Nada recibe la energía", "Энергию никто не берёт",
                                        "Nada recebe a energia"),
    "gui.nooktech.status.no_receiver.detail": (
        "Power waits in it: nothing at its amber terminal takes it (no machine or cable there, or all full)",
        "電力が中で待っています。橙の端子の先に受け取るものがありません（機械やケーブルがない、またはすべて満タン）",
        "电力停在其中：橙色端子另一侧没有接收的设备（没有机器或线缆，或全部已满）",
        "電力停在其中：橙色端子另一側沒有接收的設備（沒有機器或纜線，或全部已滿）",
        "전력이 안에서 기다리고 있습니다. 주황 단자 너머에 받을 것이 없습니다(기계나 케이블이 없거나 모두 가득 참)",
        "La energía espera dentro: nada en su borne ámbar la recibe (ni máquina ni cable, o todo lleno)",
        "Энергия ждёт внутри: у янтарного вывода её никто не берёт (нет машины или кабеля, либо всё заполнено)",
        "A energia espera dentro: nada no terminal âmbar a recebe (nenhuma máquina ou cabo, ou tudo cheio)",
    ),
    "gui.nooktech.block_breaker.target": (
        "Breaks the block in front of it", "前のブロックを壊します", "破坏前方的方块", "破壞前方的方塊", "앞의 블록을 부숩니다",
        "Rompe el bloque de delante", "Ломает блок перед собой", "Quebra o bloco à frente",
    ),
    "gui.nooktech.power_meter.now": ("Now", "現在", "当前", "目前", "현재", "Ahora", "Сейчас", "Agora"),
    "gui.nooktech.power_meter.second": (
        "Avg 1 s",
        "1秒平均",
        "1 秒平均",
        "1 秒平均",
        "1초 평균",
        "Med. 1 s",
        "Ср. 1 с",
        "Méd. 1 s",
    ),
    "gui.nooktech.power_meter.ten": (
        "Avg 10 s",
        "10秒平均",
        "10 秒平均",
        "10 秒平均",
        "10초 평균",
        "Med. 10 s",
        "Ср. 10 с",
        "Méd. 10 s",
    ),
    "gui.nooktech.power_meter.value": ("%s FE/t", "%s FE/t", "%s FE/t", "%s FE/t", "%s FE/t", "%s FE/t", "%s FE/t", "%s FE/t"),
    "gui.nooktech.power_meter.now.hint": (
        "What passed through it last tick", "直前の1ティックに通った量", "上一刻通过的电量", "上一刻通過的電量", "직전 1틱에 통과한 양",
        "Lo que pasó en el último tic", "Сколько прошло за последний тик", "O que passou no último tick",
    ),
    "gui.nooktech.power_meter.second.hint": (
        "Per tick, on average over the last second: what a comparator reads",
        "直前1秒間の1ティックあたりの平均。コンパレーターはこの値を読みます",
        "最近 1 秒内每刻的平均值：比较器读取的就是它",
        "最近 1 秒內每刻的平均值：比較器讀取的就是它",
        "직전 1초 동안의 틱당 평균. 비교기는 이 값을 읽습니다",
        "Por tic, de media en el último segundo: lo que lee un comparador",
        "За тик, в среднем за последнюю секунду: это читает компаратор",
        "Por tick, em média no último segundo: é o que o comparador lê",
    ),
    "gui.nooktech.power_meter.ten.hint": (
        "Per tick, on average over the last ten seconds", "直前10秒間の1ティックあたりの平均", "最近 10 秒内每刻的平均值",
        "最近 10 秒內每刻的平均值", "직전 10초 동안의 틱당 평균", "Por tic, de media en los últimos diez segundos",
        "За тик, в среднем за последние десять секунд", "Por tick, em média nos últimos dez segundos",
    ),
    "gui.nooktech.power_meter.scale": (
        "Full at %s FE/t",
        "%s FE/tで最大",
        "%s FE/t 时满格",
        "%s FE/t 時滿格",
        "%s FE/t에서 최대",
        "Lleno a %s FE/t",
        "Макс. при %s FE/t",
        "Cheio a %s FE/t",
    ),
    "gui.nooktech.power_meter.scale.hint": (
        "A comparator beside it gives 15 at this or more",
        "隣のコンパレーターはこの値以上で15",
        "旁边的比较器在此值及以上时输出 15",
        "旁邊的比較器在此值及以上時輸出 15",
        "옆의 비교기는 이 값 이상이면 15",
        "Un comparador al lado da 15 con esto o más",
        "Компаратор рядом даёт 15 при этом значении и выше",
        "Um comparador ao lado dá 15 com isto ou mais",
    ),
    "gui.nooktech.power_meter.jade": ("Now %s · 1 s %s · 10 s %s FE/t", "現在 %s・1秒 %s・10秒 %s FE/t", "当前 %s · 1 秒 %s · 10 秒 %s FE/t",
                                      "目前 %s · 1 秒 %s · 10 秒 %s FE/t", "현재 %s · 1초 %s · 10초 %s FE/t", "Ahora %s · 1 s %s · 10 s %s FE/t",
                                      "Сейчас %s · 1 с %s · 10 с %s FE/t", "Agora %s · 1 s %s · 10 s %s FE/t"),
    "jei.nooktech.info.block_breaker": (
        "Breaks the block in front of it as its owner would with a netherite pickaxe - no enchantment, no tool put in: it works on power alone - taking as long as that pickaxe would (stone a quarter of a second, obsidian eight), at the Quarry's price: 40 FE and 40 FE for each point of the block's hardness. What drops goes into the container below, or with none there drops below; pointing down, into the container on top of it, or onto it. A container broken has its contents taken in too. It never breaks bedrock or liquids, nor a Storage Barrel too full to break by hand until some is taken out of it; it does nothing where its owner may not break blocks (another's claim, spawn protection), and nothing at all if set down by no player (another mod's placer, a command). Set against the block it is to break: its front faces it. Its redstone mode: run with a signal, and it breaks one block for each pulse (a button, a clock); always run, and it breaks on and on.",
        "前のブロックを、置いた人がネザライトのツルハシで掘るように壊します。エンチャントも道具も入れず、電力だけで動きます。かかる時間はそのツルハシと同じで（石は0.25秒、黒曜石は8秒）、費用はクァーリーと同じく40 FEにブロックの硬さ1につき40 FEです。落ちた物は下の容器に入り、なければ下に落とします。下向きに置いたときは上の容器に入れるか、上に出します。容器を壊したときは中身も取り込みます。岩盤や液体は壊さず、手で壊せないほど詰まった大容量樽も、中身を減らすまでは壊しません。置いた人がブロックを壊せない場所（他人の保護された土地やスポーン保護）では何もせず、プレイヤー以外が置いたもの（他のMODの設置機やコマンド）は何も壊しません。壊したいブロックに向けて置くと、前がそちらを向きます。レッドストーン設定が「信号オンで動く」なら信号1回につき1個（ボタンやクロック回路）、「常に動く」なら壊し続けます。",
        "像放置者用下界合金镐那样破坏前方的方块：不附魔，也不放入工具，只靠电力工作。所需时间与该镐相同（石头 0.25 秒，黑曜石 8 秒），费用与采石机相同：40 FE，外加方块每点硬度 40 FE。掉落物进入下方容器，没有容器时掉在下方；朝下放置时，则放入上方容器或从上方弹出。破坏容器时其中物品也会被收取。不会破坏基岩和液体，装得太满、徒手无法破坏的大容量桶在取出一些之前也不会破坏；在放置者无权破坏方块的地方（他人领地、出生点保护）不工作，不是玩家放置的（其他模组的放置器、命令）则什么都不破坏。对着要破坏的方块放置，正面会朝向它。红石设置为“有信号时运行”时，每个信号破坏一个方块（按钮、时钟电路）；“始终运行”则持续破坏。",
        "像放置者用獄髓鎬那樣破壞前方的方塊：不附魔，也不放入工具，只靠電力運作。所需時間與該鎬相同（石頭 0.25 秒，黑曜石 8 秒），費用與採石機相同：40 FE，外加方塊每點硬度 40 FE。掉落物進入下方容器，沒有容器時掉在下方；朝下放置時，則放入上方容器或從上方彈出。破壞容器時其中物品也會被收取。不會破壞基岩和液體，裝得太滿、徒手無法破壞的大容量桶在取出一些之前也不會破壞；在放置者無權破壞方塊的地方（他人領地、出生點保護）不運作，不是玩家放置的（其他模組的放置器、指令）則什麼都不破壞。對著要破壞的方塊放置，正面會朝向它。紅石設定為「有訊號時運作」時，每個訊號破壞一個方塊（按鈕、時脈電路）；「總是運作」則持續破壞。",
        "놓은 사람이 네더라이트 곡괭이로 캐듯 앞의 블록을 부숩니다. 마법 부여도 도구도 넣지 않고 전력만으로 작동합니다. 걸리는 시간은 그 곡괭이와 같고(돌 0.25초, 흑요석 8초), 비용은 채석기와 같이 40 FE에 블록 경도 1당 40 FE입니다. 떨어진 것은 아래 컨테이너에 들어가고, 없으면 아래로 떨어집니다. 아래를 향해 놓으면 위의 컨테이너에 넣거나 위로 내보냅니다. 컨테이너를 부수면 안의 물건도 거둡니다. 기반암과 액체는 부수지 않고, 손으로 부술 수 없을 만큼 가득 찬 저장통도 내용물을 덜어 낼 때까지는 부수지 않습니다. 놓은 사람이 블록을 부술 수 없는 곳(남의 보호 구역, 스폰 보호)에서는 아무것도 하지 않으며, 플레이어가 놓지 않은 것(다른 모드의 설치기, 명령어)은 아무것도 부수지 않습니다. 부술 블록에 대고 놓으면 앞면이 그쪽을 향합니다. 레드스톤 설정이 '신호로 작동'이면 신호 한 번에 하나(버튼, 클럭 회로), '항상 작동'이면 계속 부숩니다.",
        "Rompe el bloque de delante como lo haría su dueño con un pico de netherita, sin encantamiento ni herramienta: funciona solo con energía, tarda lo que tardaría ese pico (la piedra un cuarto de segundo, la obsidiana ocho) y cuesta lo que la Cantera: 40 FE y 40 FE por cada punto de dureza del bloque. Lo que suelta va al contenedor de abajo o, si no hay, cae por debajo; mirando hacia abajo, al contenedor de encima o encima de ella. Al romper un contenedor recoge también lo que tenía. Nunca rompe la roca madre ni líquidos, ni un barril de almacenamiento demasiado lleno para romperlo a mano hasta que se saque algo; no hace nada donde su dueño no puede romper bloques (la protección de otro, la del punto de aparición), y nada en absoluto si no la puso ningún jugador (la colocadora de otro mod, un comando). Se coloca contra el bloque que debe romper: su frente lo mira. Con «Funcionar con señal» rompe un bloque por pulso (un botón, un reloj); con «Funcionar siempre», sin parar.",
        "Ломает блок перед собой так, как его владелец ломал бы незеритовой киркой, — без чар и без инструмента: работает только на энергии, тратит столько же времени, сколько эта кирка (камень за четверть секунды, обсидиан за восемь), и столько же энергии, сколько Карьер: 40 FE и ещё 40 FE за каждую единицу прочности блока. Выпавшее уходит в контейнер снизу, а без него выпадает вниз; смотрящий вниз кладёт в контейнер сверху или выбрасывает наверх. Ломая контейнер, забирает и его содержимое. Не ломает коренную породу и жидкости, а бочку хранения, слишком полную, чтобы сломать её рукой, — пока из неё не вынут часть; ничего не делает там, где владелец не может ломать блоки (чужой приват, защита спавна), и совсем ничего, если его поставил не игрок (установщик другого мода, команда). Ставится к блоку, который нужно ломать: передом к нему. В режиме «Работать при сигнале» ломает по блоку на импульс (кнопка, часы), в режиме «Работать всегда» — без остановки.",
        "Quebra o bloco à frente como o dono o quebraria com uma picareta de netherita, sem encantamento nem ferramenta: funciona só com energia, leva o tempo que essa picareta levaria (pedra num quarto de segundo, obsidiana em oito) e custa o mesmo que a Pedreira: 40 FE e 40 FE por ponto de dureza do bloco. O que cai vai para o recipiente abaixo ou, sem nenhum, cai por baixo; virado para baixo, vai para o recipiente em cima ou sai por cima. Ao quebrar um recipiente, recolhe também o conteúdo. Nunca quebra rocha-matriz nem líquidos, nem um barril de armazenamento cheio demais para quebrar à mão até que se tire algo; não faz nada onde o dono não pode quebrar blocos (proteção de outro, a do ponto de surgimento), e nada mesmo se nenhum jogador o colocou (o colocador de outro mod, um comando). Coloque-o contra o bloco a quebrar: a frente fica virada para ele. Em “Ligar com sinal” quebra um bloco por pulso (um botão, um relógio); em “Sempre ligado”, sem parar.",
    ),
    "jei.nooktech.info.block_placer": (
        "Sets the blocks in its nine slots down in the space in front of it as its owner would set them by hand: a log lies along its line, stairs and furnaces face back at it, a sapling wants its soil, and nothing is set where its owner may not place (another's claim, spawn protection). It sets from the first slot whose block can stand there, passing over a slot whose block cannot for the next. It sets blocks only into air, water, grass and the like. 20 FE a block. Blocks go in from automation on any side. Set down, its mouth faces you. Its redstone mode: run with a signal, and it sets one block for each pulse; always run, and it sets one every few ticks, on and on.",
        "9つの枠のブロックを、前の空間へ置いた人が手で置くように設置します。原木は向きに沿って置かれ、階段やかまどはこちらを向き、苗木には土が必要で、置いた人が置けない場所（他人の保護された土地やスポーン保護）には置きません。使うのは前に置けるブロックが入っている最初の枠で、置けないブロックの枠は飛ばして次の枠を試します。置けるのは空気、水、草などの場所だけです。1ブロックにつき20 FE。ブロックはどの面からでも自動で入れられます。置くと口がこちらを向きます。レッドストーン設定が「信号オンで動く」なら信号1回につき1個、「常に動く」なら数ティックごとに置き続けます。",
        "把九个槽位中的方块像放置者亲手放置一样放到前方：原木沿方向摆放，楼梯和熔炉朝向它，树苗需要泥土，放置者无权放置的地方（他人领地、出生点保护）不会放置。它从第一个装有能放在那里的方块的槽位取用，放不下的方块所在的槽位会被跳过，改试下一个。只会放在空气、水、草等位置。每个方块 20 FE。方块可从任意面自动送入。放下时出口朝向你。红石设置为“有信号时运行”时每个信号放一个；“始终运行”则每隔几刻持续放置。",
        "把九個槽位中的方塊像放置者親手放置一樣放到前方：原木沿方向擺放，樓梯和熔爐朝向它，樹苗需要泥土，放置者無權放置的地方（他人領地、出生點保護）不會放置。它從第一個裝有能放在那裡的方塊的槽位取用，放不下的方塊所在的槽位會被跳過，改試下一個。只會放在空氣、水、草等位置。每個方塊 20 FE。方塊可從任意面自動送入。放下時出口朝向你。紅石設定為「有訊號時運作」時每個訊號放一個；「總是運作」則每隔幾刻持續放置。",
        "아홉 칸의 블록을 놓은 사람이 손으로 놓듯 앞 공간에 설치합니다. 원목은 방향을 따라 놓이고, 계단과 화로는 이쪽을 향하며, 묘목에는 흙이 필요하고, 놓은 사람이 놓을 수 없는 곳(남의 보호 구역, 스폰 보호)에는 놓지 않습니다. 앞에 놓을 수 있는 블록이 든 첫 칸부터 쓰며, 놓을 수 없는 블록의 칸은 건너뛰고 다음 칸을 시도합니다. 공기, 물, 풀 같은 자리에만 놓습니다. 블록 하나에 20 FE. 블록은 어느 면에서든 자동으로 넣을 수 있습니다. 놓으면 입구가 나를 향합니다. 레드스톤 설정이 '신호로 작동'이면 신호 한 번에 하나, '항상 작동'이면 몇 틱마다 계속 놓습니다.",
        "Coloca delante los bloques de sus nueve casillas como su dueño los pondría a mano: un tronco queda a lo largo de su línea, escaleras y hornos miran hacia ella, un brote necesita tierra, y no coloca nada donde su dueño no puede (la protección de otro, la del punto de aparición). Usa la primera casilla cuyo bloque pueda ponerse allí: se salta la de un bloque que no puede y prueba la siguiente. Solo los pone en aire, agua, hierba y similares. 20 FE por bloque. Los bloques entran por automatización por cualquier lado. Al ponerla, su boca mira hacia ti. Con «Funcionar con señal» coloca uno por pulso; con «Funcionar siempre», uno cada pocos tics, sin parar.",
        "Ставит блоки из своих девяти ячеек в пространство перед собой так, как владелец поставил бы их рукой: бревно ложится вдоль линии, ступени и печи смотрят на него, саженцу нужна земля, и ничего не ставится там, где владельцу нельзя (чужой приват, защита спавна). Берёт из первой ячейки, блок которой может там стоять; ячейку с блоком, который не может, пропускает и пробует следующую. Ставит только в воздух, воду, траву и подобное. 20 FE за блок. Блоки подаются автоматикой с любой стороны. При установке его раструб смотрит на вас. В режиме «Работать при сигнале» ставит по блоку на импульс, в режиме «Работать всегда» — каждые несколько тиков без остановки.",
        "Coloca à frente os blocos dos seus nove espaços como o dono os poria à mão: um tronco fica ao longo da linha, escadas e fornalhas ficam viradas para ele, uma muda precisa de terra, e nada é colocado onde o dono não pode (proteção de outro, a do ponto de surgimento). Usa o primeiro espaço cujo bloco possa ficar ali: pula o de um bloco que não pode e tenta o seguinte. Só coloca no ar, na água, na grama e afins. 20 FE por bloco. Os blocos entram por automação por qualquer lado. Ao ser colocado, a boca fica virada para você. Em “Ligar com sinal” coloca um por pulso; em “Sempre ligado”, um a cada poucos ticks, sem parar.",
    ),
    "jei.nooktech.info.power_meter": (
        "Set in a line of Energy Cable, or between a generator and a machine: power comes in at its blue terminal (its back) and goes out of its amber one (its front), to the machine there or shared among the machines of the cable there - none is made or lost, and none goes back into its own blue side. It shows what passes on every other face, lit (FE a tick, over the last second), and on its screen now, over 1 second and over 10. A comparator beside it reads the last second's flow on the scale chosen on its screen (15 at the scale or more). Up to 100,000 FE a tick. Set down, its blue terminal faces you; Nookworks' Wrench turns it. Its redstone mode can switch the line off.",
        "エネルギーケーブルの途中や、発電機と機械の間に置きます。電力は青い端子（背面）から入り、橙の端子（前面）から出て、その先の機械へ、またはその先のケーブルにつながる機械へ分けて送られます。電力が増えたり減ったりすることはなく、自分の青い端子へ戻ることもありません。通った量は端子以外の面に光って表示され（直前1秒の1ティックあたりのFE）、画面では現在・1秒平均・10秒平均を表示します。隣のコンパレーターは直前1秒の流れを、画面で選んだ目盛りで読みます（目盛り以上で15）。最大で毎ティック100,000 FE。置くと青い端子がこちらを向き、Nookworksのレンチで向きを変えられます。レッドストーン設定でラインを止めることもできます。",
        "接在能量线缆中间，或放在发电机和机器之间：电力从蓝色端子（背面）进入，从橙色端子（正面）输出，送往那里的机器，或分配给那里线缆连接的机器——不会凭空产生或损失，也不会回流到自己的蓝色端子。通过的电量以发光数字显示在端子以外的各面上（最近 1 秒每刻的 FE），界面上显示当前、1 秒平均和 10 秒平均。旁边的比较器按界面上选择的刻度读取最近 1 秒的流量（达到刻度及以上为 15）。每刻最多 100,000 FE。放下时蓝色端子朝向你，可用 Nookworks 的扳手转向。红石设置可以切断线路。",
        "接在能量纜線中間，或放在發電機和機器之間：電力從藍色端子（背面）進入，從橙色端子（正面）輸出，送往那裡的機器，或分配給那裡纜線連接的機器——不會憑空產生或損失，也不會回流到自己的藍色端子。通過的電量以發光數字顯示在端子以外的各面上（最近 1 秒每刻的 FE），介面上顯示目前、1 秒平均和 10 秒平均。旁邊的比較器按介面上選擇的刻度讀取最近 1 秒的流量（達到刻度及以上為 15）。每刻最多 100,000 FE。放下時藍色端子朝向你，可用 Nookworks 的扳手轉向。紅石設定可以切斷線路。",
        "에너지 케이블 중간이나 발전기와 기계 사이에 놓습니다. 전력은 파란 단자(뒷면)로 들어와 주황 단자(앞면)로 나가, 그쪽 기계로, 또는 그쪽 케이블에 이어진 기계들에 나뉘어 보내집니다. 전력이 늘거나 줄지 않으며, 자기 파란 단자로 되돌아가지도 않습니다. 통과한 양은 단자 이외의 면에 빛나는 숫자로 표시되고(직전 1초의 틱당 FE), 화면에서는 현재, 1초 평균, 10초 평균을 보여 줍니다. 옆의 비교기는 직전 1초의 흐름을 화면에서 고른 눈금으로 읽습니다(눈금 이상이면 15). 틱당 최대 100,000 FE. 놓으면 파란 단자가 나를 향하며, Nookworks의 렌치로 돌릴 수 있습니다. 레드스톤 설정으로 라인을 끊을 수도 있습니다.",
        "Se pone en una línea de Cable de energía, o entre un generador y una máquina: la energía entra por su borne azul (detrás) y sale por el ámbar (delante), a la máquina de allí o repartida entre las máquinas del cable de allí; no se crea ni se pierde nada, y nada vuelve a su propio lado azul. Muestra lo que pasa en sus otras caras, iluminado (FE por tic, en el último segundo), y en su pantalla ahora, en 1 segundo y en 10. Un comparador al lado lee el flujo del último segundo en la escala elegida en su pantalla (15 con la escala o más). Hasta 100.000 FE por tic. Al ponerlo, su borne azul mira hacia ti; la Llave inglesa de Nookworks lo gira. Su modo de redstone puede cortar la línea.",
        "Ставится в линию Энергокабеля или между генератором и машиной: энергия входит в синий вывод (сзади) и выходит из янтарного (спереди) — в машину там или поровну машинам кабеля там; ничего не создаётся и не теряется, и ничего не уходит обратно в его синюю сторону. Сколько проходит, светится на остальных гранях (FE за тик за последнюю секунду), а на экране — сейчас, за 1 секунду и за 10. Компаратор рядом читает поток за последнюю секунду по шкале, выбранной на экране (15 при значении шкалы и выше). До 100 000 FE за тик. При установке синий вывод смотрит на вас; Гаечный ключ Nookworks поворачивает его. Режим редстоуна может отключить линию.",
        "Fica numa linha de Cabo de Energia, ou entre um gerador e uma máquina: a energia entra pelo terminal azul (atrás) e sai pelo âmbar (à frente), para a máquina ali ou repartida entre as máquinas do cabo ali; nada é criado ou perdido, e nada volta ao seu próprio lado azul. Mostra o que passa nas outras faces, iluminado (FE por tick, no último segundo), e na tela agora, em 1 segundo e em 10. Um comparador ao lado lê o fluxo do último segundo na escala escolhida na tela (15 com a escala ou mais). Até 100.000 FE por tick. Ao ser colocado, o terminal azul fica virado para você; a Chave Inglesa de Nookworks o gira. O modo de redstone pode cortar a linha.",
    ),
    "nooktech.configuration.blockBreaker": ("Block Breaker", "ブロック破壊機", "方块破坏机", "方塊破壞機", "블록 파괴기", "Rompedora de bloques",
                                            "Разрушитель блоков", "Quebrador de Blocos"),
    "nooktech.configuration.blockBreaker.tooltip": (
        "The Block Breaker: breaks the block in front of it as a netherite pickaxe would, for power alone, on a redstone pulse or on and on.",
        "ブロック破壊機：前のブロックをネザライトのツルハシのように電力だけで壊します。レッドストーン信号ごとに、または連続で動きます。",
        "方块破坏机：像下界合金镐一样只靠电力破坏前方的方块，按红石信号逐次或持续工作。",
        "方塊破壞機：像獄髓鎬一樣只靠電力破壞前方的方塊，按紅石訊號逐次或持續運作。",
        "블록 파괴기: 앞의 블록을 네더라이트 곡괭이처럼 전력만으로 부숩니다. 레드스톤 신호마다, 또는 계속 작동합니다.",
        "La Rompedora de bloques: rompe el bloque de delante como un pico de netherita, solo con energía, por pulso de redstone o sin parar.",
        "Разрушитель блоков: ломает блок перед собой, как незеритовая кирка, одной энергией, по импульсу редстоуна или без остановки.",
        "O Quebrador de Blocos: quebra o bloco à frente como uma picareta de netherita, só com energia, por pulso de redstone ou sem parar.",
    ),
    "nooktech.configuration.coordinateTransporter": ("Coordinate Transporter", "座標転送機", "坐标传送机", "座標傳送機", "좌표 전송기",
                                                     "Transportador de coordenadas", "Координатный транспортёр", "Transportador de Coordenadas"),
    "nooktech.configuration.coordinateTransporter.tooltip": (
        "The Coordinate Transporter: sends power, liquid, blocks and items through walls to exits it opens at coordinates near it.",
        "座標転送機：近くの座標に開いた出口へ、電力・液体・ブロック・アイテムを壁越しに送ります。",
        "坐标传送机：把电力、液体、方块和物品隔墙送到它在附近坐标打开的出口。",
        "座標傳送機：把電力、液體、方塊和物品隔牆送到它在附近座標打開的出口。",
        "좌표 전송기: 근처 좌표에 연 출구로 전력·액체·블록·아이템을 벽 너머까지 보냅니다.",
        "El Transportador de coordenadas: envía energía, líquido, bloques y objetos a través de paredes a salidas que abre en coordenadas cercanas.",
        "Координатный транспортёр: отправляет энергию, жидкость, блоки и предметы сквозь стены к выходам, которые открывает в координатах рядом.",
        "O Transportador de Coordenadas: envia energia, líquido, blocos e itens através de paredes para saídas que abre em coordenadas próximas.",
    ),
    "nooktech.configuration.blockPlacer": ("Block Placer", "ブロック設置機", "方块放置机", "方塊放置機", "블록 설치기", "Colocadora de bloques",
                                           "Установщик блоков", "Colocador de Blocos"),
    "nooktech.configuration.blockPlacer.tooltip": (
        "The Block Placer: sets the blocks in it down in front of it as its owner would, on a redstone pulse or on and on.",
        "ブロック設置機：中のブロックを、置いた人が手で置くように前へ設置します。レッドストーン信号ごとに、または連続で動きます。",
        "方块放置机：像放置者亲手放置一样把里面的方块放到前方，按红石信号逐次或持续工作。",
        "方塊放置機：像放置者親手放置一樣把裡面的方塊放到前方，按紅石訊號逐次或持續運作。",
        "블록 설치기: 안의 블록을 놓은 사람이 손으로 놓듯 앞에 설치합니다. 레드스톤 신호마다, 또는 계속 작동합니다.",
        "La Colocadora de bloques: pone delante los bloques que lleva como lo haría su dueño, por pulso de redstone o sin parar.",
        "Установщик блоков: ставит лежащие в нём блоки перед собой, как поставил бы владелец, по импульсу редстоуна или без остановки.",
        "O Colocador de Blocos: coloca à frente os blocos que tem como o dono faria, por pulso de redstone ou sem parar.",
    ),
    "nooktech.configuration.powerMeter": ("Power Meter", "電力計", "电力计", "電力計", "전력계", "Medidor de energía", "Измеритель мощности",
                                          "Medidor de Energia"),
    "nooktech.configuration.powerMeter.tooltip": (
        "The Power Meter: passes power through and shows how much, now and over 1 and 10 seconds, with a comparator reading it.",
        "電力計：電力を通しながら、その量を現在・1秒平均・10秒平均で表示します。コンパレーターでも読めます。",
        "电力计：让电力通过并显示其流量（当前、1 秒平均、10 秒平均），比较器也可读取。",
        "電力計：讓電力通過並顯示其流量（目前、1 秒平均、10 秒平均），比較器也可讀取。",
        "전력계: 전력을 통과시키며 그 양을 현재, 1초 평균, 10초 평균으로 보여 줍니다. 비교기로도 읽을 수 있습니다.",
        "El Medidor de energía: deja pasar la energía y muestra cuánta, ahora y en 1 y 10 segundos; un comparador la lee.",
        "Измеритель мощности: пропускает энергию и показывает, сколько проходит, сейчас и за 1 и 10 секунд; его читает компаратор.",
        "O Medidor de Energia: deixa a energia passar e mostra quanto, agora e em 1 e 10 segundos; um comparador o lê.",
    ),
    "subtitles.nooktech.block.block_breaker.run": (
        "Block Breaker grinds",
        "ブロック破壊機がガリガリと削る",
        "方块破坏机：嘎吱研磨",
        "方塊破壞機嘎吱研磨",
        "블록 파괴기가 드르륵거림",
        "Rompedora de bloques raspa",
        "Разрушитель блоков скрежещет",
        "Quebrador de Blocos raspa",
    ),
    "subtitles.nooktech.block.block_placer.run": (
        "Block Placer pushes",
        "ブロック設置機がガシャンと押し出す",
        "方块放置机：哐当推出",
        "方塊放置機哐噹推出",
        "블록 설치기가 철컥 밀어냄",
        "Colocadora de bloques empuja",
        "Установщик блоков выталкивает",
        "Colocador de Blocos empurra",
    ),
}

# The Coordinate Transporter (a prototype, 2026-12-09): its blocks, its screen, its Wrench messages.
FACINGS8 = {
    "down": (("Down", "↓"), ("下", "下"), ("下", "下"), ("下", "下"), ("아래", "↓"), ("Abajo", "↓"), ("Вниз", "↓"), ("Baixo", "↓")),
    "up": (("Up", "↑"), ("上", "上"), ("上", "上"), ("上", "上"), ("위", "↑"), ("Arriba", "↑"), ("Вверх", "↑"), ("Cima", "↑")),
    "north": (("North", "N"), ("北", "北"), ("北", "北"), ("北", "北"), ("북", "북"), ("Norte", "N"), ("Север", "С"), ("Norte", "N")),
    "south": (("South", "S"), ("南", "南"), ("南", "南"), ("南", "南"), ("남", "남"), ("Sur", "S"), ("Юг", "Ю"), ("Sul", "S")),
    "west": (("West", "W"), ("西", "西"), ("西", "西"), ("西", "西"), ("서", "서"), ("Oeste", "O"), ("Запад", "З"), ("Oeste", "O")),
    "east": (("East", "E"), ("東", "東"), ("东", "东"), ("東", "東"), ("동", "동"), ("Este", "E"), ("Восток", "В"), ("Leste", "L")),
}
TRANSPORTER = {
    "block.nooktech.coordinate_transporter": ("Coordinate Transporter", "座標転送機", "坐标传送机", "座標傳送機", "좌표 전송기",
                                              "Transportador de coordenadas", "Координатный транспортёр", "Transportador de Coordenadas"),
    "block.nooktech.transporter_exit": ("Transporter Exit", "転送口", "传送出口", "傳送出口", "전송 출구", "Salida de transporte",
                                        "Выход транспортёра", "Saída de Transporte"),
    "tooltip.nooktech.hint.coordinate_transporter": (
        "Sends power, liquid, blocks and items through walls to up to eight coordinates near it; sneak-click it with a Wrench to set them",
        "電力・液体・ブロック・アイテムを、近くの最大8か所の座標へ壁越しに送ります。レンチでしゃがみクリックして座標を登録します",
        "把电力、液体、方块和物品隔墙送到附近最多8个坐标；用扳手潜行点击它来登记坐标",
        "把電力、液體、方塊和物品隔牆送到附近最多8個座標；用扳手潛行點擊它來登記座標",
        "전력·액체·블록·아이템을 근처 최대 8곳의 좌표로 벽 너머까지 보냅니다. 렌치로 웅크려 클릭해 좌표를 등록합니다",
        "Envía energía, líquido, bloques y objetos a través de paredes a hasta ocho coordenadas cercanas; agáchate y haz clic con la Llave inglesa para fijarlas",
        "Отправляет энергию, жидкость, блоки и предметы сквозь стены в до восьми координат рядом; щёлкните по нему Гаечным ключом крадучись, чтобы задать их",
        "Envia energia, líquido, blocos e itens através de paredes para até oito coordenadas próximas; agache e clique com a Chave Inglesa para defini-las",
    ),
    "gui.nooktech.transporter.mode.energy": ("Energy", "電力", "电力", "電力", "전력", "Energía", "Энергия", "Energia"),
    "gui.nooktech.transporter.mode.energy.hint": (
        "Power from its cables goes out of every exit into the cable or machine there",
        "ケーブルから入った電力を、各出口からそこのケーブルや機械へ送ります",
        "从线缆进入的电力从每个出口送进那里的线缆或机器",
        "從纜線進入的電力從每個出口送進那裡的纜線或機器",
        "케이블로 들어온 전력을 각 출구에서 그곳의 케이블이나 기계로 보냅니다",
        "La energía de sus cables sale por cada salida hacia el cable o la máquina de allí",
        "Энергия из кабелей выходит из каждого выхода в кабель или машину там",
        "A energia dos cabos sai por cada saída para o cabo ou a máquina ali",
    ),
    "gui.nooktech.transporter.mode.liquid": ("Liquid", "液体", "液体", "液體", "액체", "Líquido", "Жидкость", "Líquido"),
    "gui.nooktech.transporter.mode.liquid.hint": (
        "Liquid from its pipes goes out of every exit into the pipe or machine there",
        "パイプから入った液体を、各出口からそこのパイプや機械へ送ります",
        "从管道进入的液体从每个出口送进那里的管道或机器",
        "從管道進入的液體從每個出口送進那裡的管道或機器",
        "파이프로 들어온 액체를 각 출구에서 그곳의 파이프나 기계로 보냅니다",
        "El líquido de sus tuberías sale por cada salida hacia la tubería o la máquina de allí",
        "Жидкость из труб выходит из каждого выхода в трубу или машину там",
        "O líquido dos canos sai por cada saída para o cano ou a máquina ali",
    ),
    "gui.nooktech.transporter.mode.block": ("Block", "ブロック", "方块", "方塊", "블록", "Bloque", "Блок", "Bloco"),
    "gui.nooktech.transporter.mode.block.hint": (
        "A block from its slots is set in each exit's cell; once that block is gone, the exit opens again",
        "スロットのブロックを各出口のマスに設置します。そのブロックがなくなると、出口がまた開きます",
        "把槽位里的方块放在每个出口的格子里；那个方块没了，出口会再打开",
        "把槽位裡的方塊放在每個出口的格子裡；那個方塊沒了，出口會再打開",
        "슬롯의 블록을 각 출구 칸에 설치합니다. 그 블록이 사라지면 출구가 다시 열립니다",
        "Coloca un bloque de sus ranuras en la celda de cada salida; cuando ese bloque desaparece, la salida se abre otra vez",
        "Ставит блок из своих ячеек в клетку каждого выхода; когда блока не станет, выход откроется снова",
        "Coloca um bloco dos seus espaços na célula de cada saída; quando esse bloco some, a saída se abre de novo",
    ),
    "gui.nooktech.transporter.mode.dispenser": ("Dispenser", "ディスペンサー", "发射器", "發射器", "발사기", "Dispensador", "Раздатчик", "Ejetor"),
    "gui.nooktech.transporter.mode.dispenser.hint": (
        "Each redstone pulse, every exit does what a Dispenser facing its way would do with one item",
        "信号1回ごとに、各出口がその向きのディスペンサーと同じことをアイテム1つでします",
        "每次红石脉冲，每个出口都像朝它方向的发射器一样处理一个物品",
        "每次紅石脈衝，每個出口都像朝它方向的發射器一樣處理一個物品",
        "레드스톤 신호마다 각 출구가 그 방향의 발사기처럼 아이템 하나를 처리합니다",
        "Con cada pulso, cada salida hace con un objeto lo que haría un Dispensador orientado como ella",
        "С каждым импульсом каждый выход делает с одним предметом то же, что Раздатчик, смотрящий туда же",
        "A cada pulso, cada saída faz com um item o que um Ejetor virado para o mesmo lado faria",
    ),
    "gui.nooktech.transporter.mode.dropper": ("Dropper", "ドロッパー", "投掷器", "投擲器", "공급기", "Soltador", "Выбрасыватель", "Liberador"),
    "gui.nooktech.transporter.mode.dropper.hint": (
        "Items put in go at once into the container each exit faces, or drop out of the exit with none there",
        "入れたアイテムを、すぐに各出口が向いている容器へ送ります。容器がなければ出口から落とします",
        "放进的物品立刻送进每个出口朝向的容器；没有容器就从出口掉出",
        "放進的物品立刻送進每個出口朝向的容器；沒有容器就從出口掉出",
        "넣은 아이템을 곧바로 각 출구가 향한 보관함으로 보냅니다. 보관함이 없으면 출구에서 떨어뜨립니다",
        "Lo que entra va enseguida al contenedor al que mira cada salida, o cae por la salida si no hay ninguno",
        "Положенное сразу уходит в контейнер, на который смотрит каждый выход, а без него выпадает из выхода",
        "O que entra vai na hora para o contêiner para onde cada saída aponta, ou cai pela saída se não houver",
    ),
    "gui.nooktech.transporter.energy": ("Power: %s / %s FE", "電力：%s / %s FE", "电力：%s / %s FE", "電力：%s / %s FE", "전력: %s / %s FE",
                                        "Energía: %s / %s FE", "Энергия: %s / %s FE", "Energia: %s / %s FE"),
    "gui.nooktech.transporter.liquid": ("%s: %s / %s mB", "%s：%s / %s mB", "%s：%s / %s mB", "%s：%s / %s mB", "%s: %s / %s mB",
                                        "%s: %s / %s mB", "%s: %s / %s mB", "%s: %s / %s mB"),
    "gui.nooktech.transporter.liquid.none": ("No liquid", "液体なし", "无液体", "無液體", "액체 없음", "Sin líquido", "Нет жидкости", "Sem líquido"),
    "gui.nooktech.transporter.turn": ("Facing %s: click to turn", "向き：%s（クリックで回す）", "朝向：%s（点击转动）", "朝向：%s（點擊轉動）",
                                      "방향: %s (클릭해 돌리기)", "Hacia: %s (clic para girar)", "Направление: %s (щелчок — повернуть)",
                                      "Virado para: %s (clique para girar)"),
    "gui.nooktech.transporter.delete": ("Delete this coordinate: its exit closes", "この座標を消します（出口が閉じます）", "删除这个坐标（出口会关闭）",
                                        "刪除這個座標（出口會關閉）", "이 좌표를 지웁니다 (출구가 닫힘)", "Borrar esta coordenada: su salida se cierra",
                                        "Удалить эту координату: её выход закроется", "Apagar esta coordenada: sua saída se fecha"),
    "gui.nooktech.transporter.target": ("Coordinate %s: %s", "座標%s：%s", "坐标%s：%s", "座標%s：%s", "좌표 %s: %s", "Coordenada %s: %s",
                                        "Координата %s: %s", "Coordenada %s: %s"),
    "gui.nooktech.transporter.target.at": ("At %s, %s, %s", "位置：%s, %s, %s", "位置：%s, %s, %s", "位置：%s, %s, %s", "위치: %s, %s, %s",
                                           "En %s, %s, %s", "Место: %s, %s, %s", "Em %s, %s, %s"),
    # ways told from the machine (MachineFrame): its front, its own right, up; and short, for a row and a button
    "gui.nooktech.transporter.way.front": ("Front", "前", "前", "前", "앞", "Delante", "Вперёд", "Frente"),
    "gui.nooktech.transporter.way.back": ("Back", "後ろ", "后", "後", "뒤", "Detrás", "Назад", "Trás"),
    "gui.nooktech.transporter.way.right": ("Right", "右", "右", "右", "오른쪽", "Derecha", "Вправо", "Direita"),
    "gui.nooktech.transporter.way.left": ("Left", "左", "左", "左", "왼쪽", "Izquierda", "Влево", "Esquerda"),
    "gui.nooktech.transporter.way.up": ("Up", "上", "上", "上", "위", "Arriba", "Вверх", "Cima"),
    "gui.nooktech.transporter.way.down": ("Down", "下", "下", "下", "아래", "Abajo", "Вниз", "Baixo"),
    "gui.nooktech.transporter.way.front.short": ("F", "前", "前", "前", "앞", "Fr", "Вп", "Fr"),
    "gui.nooktech.transporter.way.back.short": ("B", "後", "后", "後", "뒤", "At", "Нз", "Tr"),
    "gui.nooktech.transporter.way.right.short": ("R", "右", "右", "右", "우", "De", "Пр", "Di"),
    "gui.nooktech.transporter.way.left.short": ("L", "左", "左", "左", "좌", "Iz", "Лв", "Es"),
    "gui.nooktech.transporter.way.up.short": ("↑", "上", "上", "上", "↑", "↑", "↑", "↑"),
    "gui.nooktech.transporter.way.down.short": ("↓", "下", "下", "下", "↓", "↓", "↓", "↓"),
    "gui.nooktech.transporter.way.compass": ("%s (%s)", "%s（%s）", "%s（%s）", "%s（%s）", "%s (%s)", "%s (%s)", "%s (%s)", "%s (%s)"),
    "gui.nooktech.transporter.offset.part": ("%s %s", "%s%s", "%s%s", "%s%s", "%s %s", "%s %s", "%s %s", "%s %s"),
    "gui.nooktech.transporter.offset": ("%s, %s, %s", "%s・%s・%s", "%s、%s、%s", "%s、%s、%s", "%s, %s, %s", "%s, %s, %s", "%s, %s, %s",
                                        "%s, %s, %s"),
    "gui.nooktech.transporter.front_is": ("Its front faces %s", "この機械の前：%s", "这台机器的前方：%s", "這台機器的前方：%s", "이 기계의 앞: %s",
                                          "Su frente da al %s", "Перед машины: %s", "A frente dela dá para o %s"),
    "gui.nooktech.transporter.axis.forward": ("Back – front", "前後", "前后", "前後", "앞뒤", "Detrás – delante", "Назад – вперёд", "Trás – frente"),
    "gui.nooktech.transporter.axis.right": ("Left – right", "左右", "左右", "左右", "좌우", "Izquierda – derecha", "Влево – вправо", "Esquerda – direita"),
    "gui.nooktech.transporter.axis.up": ("Down – up", "上下", "上下", "上下", "위아래", "Abajo – arriba", "Вниз – вверх", "Baixo – cima"),
    "gui.nooktech.transporter.axis.hint": ("Drag the slider or type a number (%s to %s)", "スライダーを動かすか数字を入れます（%s〜%s）",
                                           "拖动滑块或输入数字（%s~%s）", "拖動滑桿或輸入數字（%s~%s）", "슬라이더를 움직이거나 숫자를 입력 (%s~%s)",
                                           "Mueve el deslizador o escribe un número (de %s a %s)", "Двигайте ползунок или введите число (от %s до %s)",
                                           "Arraste o controle ou digite um número (de %s a %s)"),
    "gui.nooktech.transporter.page.add": ("Add a coordinate", "座標を追加", "添加坐标", "新增座標", "좌표 추가", "Añadir una coordenada",
                                          "Добавить координату", "Adicionar uma coordenada"),
    "gui.nooktech.transporter.add.facing.label": ("Exit faces", "出口の向き", "出口朝向", "出口朝向", "출구 방향", "Salida hacia", "Выход", "Saída para"),
    "gui.nooktech.transporter.target.status.waiting": ("Waiting to open", "開くのを待っています", "等待打开", "等待打開", "열리기를 기다리는 중",
                                                       "Esperando para abrirse", "Ждёт открытия", "Esperando para abrir"),
    "gui.nooktech.transporter.target.status.open": ("Exit open", "出口が開いています", "出口已打开", "出口已打開", "출구가 열려 있음",
                                                    "Salida abierta", "Выход открыт", "Saída aberta"),
    "gui.nooktech.transporter.target.status.filled": ("Its block stands there", "ブロックが置かれています", "方块已放在那里", "方塊已放在那裡",
                                                      "블록이 놓여 있음", "Su bloque está ahí", "Там стоит её блок", "O bloco está lá"),
    "gui.nooktech.transporter.target.status.blocked": ("Something is in the way", "ふさがっています", "被挡住了", "被擋住了", "막혀 있음",
                                                       "Algo estorba", "Что-то мешает", "Algo está no caminho"),
    "gui.nooktech.transporter.target.status.protected": ("Its owner may not build there", "保護されていて開けません", "主人不能在那里建造",
                                                         "主人不能在那裡建造", "주인이 그곳에 지을 수 없음", "Su dueño no puede construir ahí",
                                                         "Владелец не может строить там", "O dono não pode construir ali"),
    "gui.nooktech.transporter.target.status.anchored": ("Held by a Warp Anchor", "ワープアンカーに止められています", "被传送锚阻止", "被傳送錨阻止",
                                                        "워프 앵커에 막힘", "Lo retiene un Ancla de teletransporte", "Удерживается Якорем телепортации",
                                                        "Retido por uma Âncora de Teleporte"),
    "gui.nooktech.transporter.target.status.unloaded": ("Not loaded", "読み込まれていません", "未加载", "未載入", "불러오지 않음", "Sin cargar",
                                                        "Не загружено", "Não carregado"),
    "gui.nooktech.transporter.target.facing": ("Facing: %s", "向き：%s", "朝向：%s", "朝向：%s", "방향: %s", "Hacia: %s", "Направление: %s",
                                               "Virado para: %s"),
    "gui.nooktech.transporter.target.any": ("Sends anything", "何でも送ります", "什么都送", "什麼都送", "무엇이든 보냄", "Envía cualquier cosa",
                                            "Отправляет что угодно", "Envia qualquer coisa"),
    "gui.nooktech.transporter.target.only": ("Only: %s", "これだけ：%s", "仅：%s", "僅：%s", "이것만: %s", "Solo: %s", "Только: %s", "Só: %s"),
    "gui.nooktech.transporter.target.only_exact": ("Only: %s (exactly)", "これだけ（中身まで）：%s", "仅（完全一致）：%s", "僅（完全一致）：%s",
                                                   "이것만 (완전 일치): %s", "Solo (exacto): %s", "Только (точно): %s", "Só (exato): %s"),
    "gui.nooktech.transporter.exact.off": ("Filters: the item alone (any potion, enchantment or wear)",
                                           "フィルター：種類だけ（ポーションの効果・エンチャント・耐久値は見ない）",
                                           "过滤：仅看物品种类（不看药水效果、附魔、耐久）", "過濾：僅看物品種類（不看藥水效果、附魔、耐久）",
                                           "필터: 종류만 (물약 효과·마법 부여·내구도는 보지 않음)",
                                           "Filtros: solo el objeto (cualquier poción, encantamiento o desgaste)",
                                           "Фильтры: только предмет (любое зелье, чары или износ)",
                                           "Filtros: só o item (qualquer poção, encantamento ou desgaste)"),
    "gui.nooktech.transporter.exact.on": ("Filters: exactly (the same potion, enchantments, wear and name)",
                                          "フィルター：中身まで（ポーションの効果・エンチャント・耐久値・名前も同じもの）",
                                          "过滤：完全一致（药水效果、附魔、耐久、名称都相同）", "過濾：完全一致（藥水效果、附魔、耐久、名稱都相同）",
                                          "필터: 완전 일치 (물약 효과·마법 부여·내구도·이름까지 같은 것)",
                                          "Filtros: exactos (la misma poción, encantamientos, desgaste y nombre)",
                                          "Фильтры: точно (то же зелье, чары, износ и название)",
                                          "Filtros: exatos (a mesma poção, encantamentos, desgaste e nome)"),
    "gui.nooktech.transporter.exact.click": ("Click to switch", "クリックで切り替え", "点击切换", "點擊切換", "클릭하여 전환", "Clic para cambiar",
                                             "Нажмите, чтобы переключить", "Clique para alternar"),
    "gui.nooktech.transporter.page": ("Coordinates %s–%s", "座標%s〜%s", "坐标%s–%s", "座標%s–%s", "좌표 %s~%s", "Coordenadas %s–%s",
                                      "Координаты %s–%s", "Coordenadas %s–%s"),
    "gui.nooktech.transporter.add": ("Add", "追加", "添加", "新增", "추가", "Añadir", "Добавить", "Adicionar"),
    "gui.nooktech.transporter.add.facing": ("The new exit faces %s: click to turn", "新しい出口の向き：%s（クリックで回す）", "新出口朝向：%s（点击转动）",
                                            "新出口朝向：%s（點擊轉動）", "새 출구 방향: %s (클릭해 돌리기)", "La nueva salida mira hacia: %s (clic para girar)",
                                            "Новый выход смотрит: %s (щелчок — повернуть)", "A nova saída fica virada para: %s (clique para girar)"),
    "gui.nooktech.transporter.add.hint": (
        "Adds the place the sliders are set to, from the transporter (each within %s blocks)",
        "スライダーで決めた位置を追加します（転送機からそれぞれ%sマス以内）",
        "添加用滑块定好的位置（离传送机各在%s格内）",
        "新增用滑桿定好的位置（離傳送機各在%s格內）",
        "슬라이더로 정한 위치를 추가합니다 (전송기에서 각각 %s칸 이내)",
        "Añade el lugar fijado con los deslizadores (cada uno a %s bloques del transportador como mucho)",
        "Добавляет место, заданное ползунками (каждое не дальше %s блоков от транспортёра)",
        "Adiciona o lugar definido nos controles (cada um a até %s blocos do transportador)",
    ),
    "gui.nooktech.transporter.status.no_targets": (
        "No coordinates yet",
        "座標がありません",
        "还没有坐标",
        "還沒有座標",
        "좌표 없음",
        "Sin coordenadas",
        "Нет координат",
        "Sem coordenadas",
    ),
    "gui.nooktech.transporter.status.running": (
        "Sending: %s/%s open",
        "送っています（出口 %s/%s）",
        "正在传送（出口 %s/%s）",
        "正在傳送（出口 %s/%s）",
        "보내는 중 (출구 %s/%s)",
        "Enviando: %s/%s abiertas",
        "Отправляет: %s/%s",
        "Enviando: %s/%s abertas",
    ),
    "gui.nooktech.transporter.status.idle": (
        "Idle: %s/%s open",
        "待機中（出口 %s/%s）",
        "待机（出口 %s/%s）",
        "待機（出口 %s/%s）",
        "대기 중 (출구 %s/%s)",
        "En espera: %s/%s abiertas",
        "Ожидает: %s/%s",
        "Parado: %s/%s abertas",
    ),
    "gui.nooktech.transporter.status.no_power": ("No power", "電力が足りません", "电力不足", "電力不足", "전력 부족", "Sin energía", "Нет энергии",
                                                 "Sem energia"),
    "gui.nooktech.transporter.status.waiting_pulse": (
        "Waiting for a pulse: %s/%s",
        "信号待ち（出口 %s/%s）",
        "等待脉冲（出口 %s/%s）",
        "等待脈衝（出口 %s/%s）",
        "신호 대기 (출구 %s/%s)",
        "Esperando pulso: %s/%s",
        "Ждёт импульса: %s/%s",
        "Esperando pulso: %s/%s",
    ),
    "gui.nooktech.transporter.status.redstone": (
        "Stopped by redstone",
        "レッドストーンで停止中",
        "被红石停止",
        "被紅石停止",
        "레드스톤으로 멈춤",
        "Parado por redstone",
        "Стоп по сигналу",
        "Parado pela redstone",
    ),
    "gui.nooktech.transporter.status.nothing": ("Nothing to send", "送るものがありません", "没有可送的东西", "沒有可送的東西", "보낼 것이 없음",
                                                "Nada que enviar", "Нечего отправлять", "Nada para enviar"),
    "gui.nooktech.transporter.status.cannot_place": (
        "No block of its fits there",
        "置けるブロックがありません",
        "没有能放的方块",
        "沒有能放的方塊",
        "놓을 블록 없음",
        "Ningún bloque cabe ahí",
        "Блок туда не встаёт",
        "Nenhum bloco cabe ali",
    ),
    "gui.nooktech.transporter.status.protected": (
        "Protected: may not build",
        "保護されていて置けません",
        "受保护，不能建造",
        "受保護，不能建造",
        "보호 구역이라 못 놓음",
        "Zona protegida",
        "Территория защищена",
        "Área protegida",
    ),
    "gui.nooktech.transporter.status.empty": ("No liquid", "液体がありません", "没有液体", "沒有液體", "액체 없음", "Sin líquido", "Нет жидкости",
                                              "Sem líquido"),
    "gui.nooktech.transporter.status.no_receiver": (
        "Nothing takes it at the exits",
        "出口に受け取り先がありません",
        "出口没有接收方",
        "出口沒有接收方",
        "출구에 받을 곳 없음",
        "Nada lo recibe",
        "Некому принять",
        "Nada recebe",
    ),
    "gui.nooktech.transporter.status.blocked": ("Nowhere to send it", "送り先がいっぱいです", "没有地方可送", "沒有地方可送", "보낼 곳이 가득 참",
                                                "No hay adónde enviarlo", "Некуда отправлять", "Não há para onde enviar"),
    "message.nooktech.transporter.link_start": (
        "Setting coordinates (%s/%s): click block faces with the Wrench; sneak-click the transporter to end",
        "座標を登録します（%s/%s）。レンチでブロックの面をクリック。転送機をしゃがみクリックで終わります",
        "登记坐标（%s/%s）：用扳手点击方块的面；潜行点击传送机结束",
        "登記座標（%s/%s）：用扳手點擊方塊的面；潛行點擊傳送機結束",
        "좌표 등록 중 (%s/%s): 렌치로 블록 면을 클릭. 전송기를 웅크려 클릭하면 끝",
        "Fijando coordenadas (%s/%s): haz clic en caras de bloques con la Llave inglesa; agáchate y haz clic en el transportador para terminar",
        "Задание координат (%s/%s): щёлкайте Гаечным ключом по граням блоков; щёлкните по транспортёру крадучись, чтобы закончить",
        "Definindo coordenadas (%s/%s): clique em faces de blocos com a Chave Inglesa; agache e clique no transportador para terminar",
    ),
    "message.nooktech.transporter.link_end": ("Coordinates set: %s", "座標の登録を終えました（%sか所）", "坐标登记结束：%s个", "座標登記結束：%s個",
                                              "좌표 등록 끝: %s곳", "Coordenadas fijadas: %s", "Координаты заданы: %s", "Coordenadas definidas: %s"),
    "message.nooktech.transporter.not_yours": ("This transporter is someone else's", "ほかの人の転送機です", "这是别人的传送机", "這是別人的傳送機",
                                               "다른 사람의 전송기입니다", "Este transportador es de otra persona", "Этот транспортёр чужой",
                                               "Este transportador é de outra pessoa"),
    "message.nooktech.transporter.turned": ("Exit facing %s", "出口の向き：%s", "出口朝向：%s", "出口朝向：%s", "출구 방향: %s", "Salida hacia: %s",
                                            "Выход смотрит: %s", "Saída virada para: %s"),
    "message.nooktech.transporter.link_lost": ("The transporter is gone or out of reach", "転送機が見つかりません", "找不到传送机", "找不到傳送機",
                                               "전송기를 찾을 수 없음", "El transportador no está o está fuera de alcance", "Транспортёр пропал или далеко",
                                               "O transportador sumiu ou está fora de alcance"),
    "message.nooktech.transporter.added": ("Added: %s (%s/%s)", "追加しました：%s（%s/%s）", "已添加：%s（%s/%s）", "已新增：%s（%s/%s）",
                                           "추가함: %s (%s/%s)", "Añadida: %s (%s/%s)", "Добавлено: %s (%s/%s)", "Adicionada: %s (%s/%s)"),
    "message.nooktech.transporter.refused.full": ("No room for more coordinates", "これ以上登録できません", "不能再登记了", "不能再登記了",
                                                  "더 등록할 수 없음", "No caben más coordenadas", "Больше координат не поместится",
                                                  "Não cabem mais coordenadas"),
    "message.nooktech.transporter.refused.too_far": ("Too far: each within %s blocks of the transporter", "遠すぎます（転送機からそれぞれ%sマス以内）",
                                                     "太远（离传送机各在%s格内）", "太遠（離傳送機各在%s格內）", "너무 멂 (전송기에서 각각 %s칸 이내)",
                                                     "Demasiado lejos: cada una a %s bloques del transportador como mucho",
                                                     "Слишком далеко: каждая не дальше %s блоков от транспортёра",
                                                     "Longe demais: cada uma a até %s blocos do transportador"),
    "message.nooktech.transporter.refused.self": ("That is the transporter itself", "転送機そのものの位置です", "那是传送机本身", "那是傳送機本身",
                                                  "전송기 자신의 위치입니다", "Ese es el propio transportador", "Это сам транспортёр",
                                                  "Esse é o próprio transportador"),
    "message.nooktech.transporter.refused.twice": ("That coordinate is already set", "その座標はもう登録されています", "那个坐标已经登记了",
                                                   "那個座標已經登記了", "그 좌표는 이미 등록됨", "Esa coordenada ya está fijada",
                                                   "Эта координата уже задана", "Essa coordenada já está definida"),
}
for facing, texts in FACINGS8.items():
    TRANSPORTER[f"gui.nooktech.transporter.facing.{facing}"] = tuple(t[0] for t in texts)
T.update(TRANSPORTER)

# The Bulkhead Node and its Plasma Bulkhead (the user, 2026-12-10): the wall a Wither cannot break.
BULKHEAD = {
    "block.nooktech.bulkhead_node": ("Bulkhead Node", "隔壁ノード", "隔壁节点", "隔壁節點", "격벽 노드", "Nodo de mamparo", "Узел переборки",
                                     "Nó de Antepara"),
    "block.nooktech.plasma_bulkhead": ("Plasma Bulkhead", "プラズマ隔壁", "等离子隔壁", "電漿隔壁", "플라스마 격벽", "Mamparo de plasma",
                                       "Плазменная переборка", "Antepara de Plasma"),
    "nooktech.configuration.bulkhead": ("Bulkhead Node", "隔壁ノード", "隔壁节点", "隔壁節點", "격벽 노드", "Nodo de mamparo", "Узел переборки",
                                        "Nó de Antepara"),
    "nooktech.configuration.bulkhead.tooltip": (
        "The Bulkhead Node: four at a rectangle's corners raise a wall of plasma between them that nothing passes or breaks, once each is filled with power.",
        "隔壁ノード：長方形の角に4つ置くと、何も通さず何にも壊されないプラズマの壁を間に張ります。それぞれ電力を満タンにしてから使います。",
        "隔壁节点：在长方形的四个角各放一个，就会在它们之间张开什么都无法通过、什么都打不破的等离子墙；每个都要先充满电力。",
        "隔壁節點：在長方形的四個角各放一個，就會在它們之間張開什麼都無法通過、什麼都打不破的電漿牆；每個都要先充滿電力。",
        "격벽 노드: 직사각형의 네 모서리에 하나씩 두면, 그 사이에 아무것도 지나가지 못하고 무엇으로도 부술 수 없는 플라스마 벽을 칩니다. 각각 전력을 가득 채운 뒤 씁니다.",
        "El Nodo de mamparo: cuatro en las esquinas de un rectángulo levantan entre ellos un muro de plasma que nada atraviesa ni rompe, una vez llenos de energía.",
        "Узел переборки: четыре узла по углам прямоугольника поднимают между собой стену плазмы, которую ничто не проходит и не ломает, когда каждый заряжен.",
        "O Nó de Antepara: quatro nos cantos de um retângulo erguem entre si uma parede de plasma que nada atravessa nem quebra, depois de carregados de energia.",
    ),
    "tooltip.nooktech.hint.bulkhead_node": (
        "Four at a rectangle's corners, up to 16 blocks apart, raise a wall of plasma that nothing passes or breaks. Fill each with 10,000,000 FE first, then switch it with a click or redstone. Clicking the wall with both hands empty switches off its nearest corner",
        "長方形の角に4つ置くと（間隔は最大16ブロック）、何も通さず何にも壊されないプラズマの壁を張ります。まず1つずつ10,000,000 FEを充電し、クリックかレッドストーンでオンオフします。両手とも空にして壁をクリックすると、一番近い角がオフになります",
        "在长方形的四个角各放一个（间隔最多16格），就会张开什么都无法通过、什么都打不破的等离子墙。先给每个充入10,000,000 FE，再用点击或红石开关。双手都空着点击墙壁，会关掉最近的那个角",
        "在長方形的四個角各放一個（間隔最多16格），就會張開什麼都無法通過、什麼都打不破的電漿牆。先給每個充入10,000,000 FE，再用點擊或紅石開關。雙手都空著點擊牆壁，會關掉最近的那個角",
        "직사각형의 네 모서리에 하나씩 두면(간격 최대 16블록), 아무것도 지나가지 못하고 무엇으로도 부술 수 없는 플라스마 벽을 칩니다. 먼저 각각 10,000,000 FE를 충전한 뒤 클릭이나 레드스톤으로 켜고 끕니다. 양손을 비우고 벽을 클릭하면 가장 가까운 모서리가 꺼집니다",
        "Cuatro en las esquinas de un rectángulo, a hasta 16 bloques, levantan un muro de plasma que nada atraviesa ni rompe. Llena cada uno con 10.000.000 FE y luego actívalo con un clic o redstone. Un clic en el muro con las dos manos vacías apaga la esquina más cercana",
        "Четыре узла по углам прямоугольника, до 16 блоков друг от друга, поднимают стену плазмы, которую ничто не проходит и не ломает. Сначала зарядите каждый на 10 000 000 FE, затем переключайте щелчком или редстоуном. Щелчок по стене с пустыми руками выключает ближайший угол",
        "Quatro nos cantos de um retângulo, a até 16 blocos, erguem uma parede de plasma que nada atravessa nem quebra. Carregue cada um com 10.000.000 FE e então ligue-o com um clique ou redstone. Um clique na parede com as duas mãos vazias desliga o canto mais próximo",
    ),
    "message.nooktech.bulkhead_node.charging": (
        "Charging: %s%% (it switches on once full)", "充電中：%s%%（満タンになるとオンにできます）", "充电中：%s%%（充满后才能开启）",
        "充電中：%s%%（充滿後才能開啟）", "충전 중: %s%% (가득 차면 켤 수 있습니다)", "Cargando: %s%% (se activa una vez lleno)",
        "Зарядка: %s%% (включится, когда зарядится полностью)", "Carregando: %s%% (liga quando estiver cheio)"),
    "message.nooktech.bulkhead_node.on": ("Bulkhead Node: on", "隔壁ノード：オン", "隔壁节点：开", "隔壁節點：開", "격벽 노드: 켜짐",
                                          "Nodo de mamparo: activado", "Узел переборки: включён", "Nó de Antepara: ligado"),
    "message.nooktech.bulkhead_node.off": ("Bulkhead Node: off", "隔壁ノード：オフ", "隔壁节点：关", "隔壁節點：關", "격벽 노드: 꺼짐",
                                           "Nodo de mamparo: desactivado", "Узел переборки: выключен", "Nó de Antepara: desligado"),
    "message.nooktech.plasma_bulkhead.off": (
        "The nearest corner's node switched off", "一番近い角の隔壁ノードをオフにしました", "已关掉最近那个角的隔壁节点", "已關掉最近那個角的隔壁節點",
        "가장 가까운 모서리의 격벽 노드를 껐습니다", "Se apagó el nodo de la esquina más cercana", "Узел ближайшего угла выключен",
        "O nó do canto mais próximo foi desligado"),
    "gui.nooktech.bulkhead_node.charging": ("Charging: %s%%", "充電中：%s%%", "充电中：%s%%", "充電中：%s%%", "충전 중: %s%%", "Cargando: %s%%",
                                            "Зарядка: %s%%", "Carregando: %s%%"),
    "gui.nooktech.bulkhead_node.filling": (
        "Charging: it switches on once full", "充電中：満タンになるとオンにできます", "充电中：充满后才能开启", "充電中：充滿後才能開啟",
        "충전 중: 가득 차면 켤 수 있습니다", "Cargando: se activa una vez lleno", "Зарядка: включится, когда зарядится полностью",
        "Carregando: liga quando estiver cheio"),
    "gui.nooktech.bulkhead_node.on": ("On", "オン", "开", "開", "켜짐", "Activado", "Включён", "Ligado"),
    "gui.nooktech.bulkhead_node.off": ("Off", "オフ", "关", "關", "꺼짐", "Desactivado", "Выключен", "Desligado"),
    "gui.nooktech.bulkhead_node.held": (
        "Switched off by hand: redstone waits until it is clicked on", "手でオフにしたため、クリックでオンにするまでレッドストーンは効きません",
        "已用手关闭：点击开启之前，红石不起作用", "已用手關閉：點擊開啟之前，紅石不起作用", "손으로 껐기 때문에, 클릭으로 켤 때까지 레드스톤이 듣지 않습니다",
        "Apagado a mano: la redstone espera a que se active con un clic", "Выключен вручную: редстоун не сработает, пока его не включат щелчком",
        "Desligado à mão: a redstone espera até ele ser ligado com um clique"),
    "gui.nooktech.bulkhead_node.faces": ("Faces raised at this corner: %s", "この角で張っている面：%s", "这个角张开的面：%s", "這個角張開的面：%s",
                                         "이 모서리에서 친 면: %s", "Caras levantadas en esta esquina: %s", "Поднятых граней у этого угла: %s",
                                         "Faces erguidas neste canto: %s"),
    "gui.nooktech.bulkhead_node.blocked": (
        "A face is kept down by %s at %s, %s, %s", "%s（%s, %s, %s）があるため、面を張れません", "%s（%s, %s, %s）挡住了，无法张开面",
        "%s（%s, %s, %s）擋住了，無法張開面", "%s(%s, %s, %s) 때문에 면을 칠 수 없습니다", "%s en %s, %s, %s impide levantar una cara",
        "%s в %s, %s, %s мешает поднять грань", "%s em %s, %s, %s impede erguer uma face"),
    "gui.nooktech.bulkhead_node.claimed": (
        "A face reaches where its owner may not build", "持ち主が建てられない場所にかかるため、面を張れません", "面会伸到主人不能建造的地方，无法张开",
        "面會伸到主人不能建造的地方，無法張開", "주인이 지을 수 없는 곳에 걸려 면을 칠 수 없습니다", "Una cara llega adonde su dueño no puede construir",
        "Грань заходит туда, где владелец не может строить", "Uma face chega aonde o dono não pode construir"),
}
T.update(BULKHEAD)

# Each sound of ours (dev.nooktech.registry.TecSounds) and what it plays: vanilla's sounds by their events (no sound file of
# Mojang's is carried), at a volume and pitch of their own - a machine's, now and then while it works, kept low so a row
# of them is no din. Its subtitle is subtitles.nooktech.<name> in the table above.
SOUNDS = {
    # pebbles in a shaken sieve: gravel and sand, small
    "block.electric_sifter.run": [("minecraft:block.gravel.hit", 0.5, 1.25), ("minecraft:block.sand.hit", 0.5, 1.1)],
    # the reel's ratchet
    "block.fishing_machine.run": [("minecraft:entity.fishing_bobber.retrieve", 0.3, 1.5)],
    # the bottles over its burner, softer than the brewing stand's when a brewing is done
    "block.auto_brewer.run": [("minecraft:block.brewing_stand.brew", 0.3, 1.0)],
    # the book in it, its pages turning as an enchanting table's book's do
    "block.enchanter.run": [("minecraft:item.book.page_turn", 0.6, 1.0)],
    # its wheel at the item's enchantment, softly, and the new book's page turned
    "block.enchantment_extractor.run": [("minecraft:block.grindstone.use", 0.15, 1.4), ("minecraft:item.book.page_turn", 0.5, 1.1)],
    # hay in the trough
    "block.feeder.run": [("minecraft:block.grass.step", 0.45, 0.9)],
    # the wire hauled through its die, taut on the turning capstans: a chain's creak, now and then a thin squeal
    "block.wire_drawer.run": [("minecraft:block.chain.step", 0.35, 0.8), ("minecraft:block.grindstone.use", 0.12, 1.6)],
    # its knife scraping a pumpkin out: the carve's wet cut, softer, and the flesh's squelch
    # vanilla's stonecutter's own saw, lower: its counterpart for wood
    # vanilla's smithing table's own blow
    "block.powered_smithing_table.run": [("minecraft:block.smithing_table.use", 0.3, 0.9)],
    # vanilla's loom's own
    "block.powered_loom.run": [("minecraft:ui.loom.take_result", 0.35, 0.9)],
    "block.woodcutter.run": [("minecraft:ui.stonecutter.take_result", 0.3, 0.8)],
    "block.pumpkin_carver.run": [("minecraft:block.pumpkin.carve", 0.2, 1.3), ("minecraft:block.slime_block.step", 0.12, 1.2)],
    # its arm coming down on the plate: a crafter's clack, softer, and now and then the ram's hiss
    "block.auto_crafter.run": [("minecraft:block.crafter.craft", 0.3, 1.0), ("minecraft:block.piston.extend", 0.1, 1.5)],
    # its anchor's low hum, a beacon's far down and soft
    "block.chunk_loader.run": [("minecraft:block.beacon.ambient", 0.25, 0.6)],
    # its auger biting into stone far below, heard at the machine: a grindstone's rasp, low, and stone giving way
    "block.quarry.run": [("minecraft:block.grindstone.use", 0.15, 0.6)],
    # its cutter at the block in front: a grindstone's rasp, short and high, and stone giving
    "block.block_breaker.run": [("minecraft:block.grindstone.use", 0.12, 1.3), ("minecraft:block.stone.hit", 0.3, 0.9)],
    # its ram pushing a block out, softer than a piston
    "block.block_placer.run": [("minecraft:block.piston.extend", 0.15, 1.3)],
    # the fire in its firebox, as a furnace's and Nookworks' Generator's
    # the set humming at speed
    # its rollers, softly: a run is many belts
    "block.conveyor_belt.run": [("minecraft:entity.minecart.riding", 0.08, 1.4)],
    # a speed gear or an electrode clicked into its fitting from the hand: an iron latch's snap, small and quick
    # a Zipline Handle's hook taking the cable; its pulley running along it, higher than a cart on rails (louder and
    # higher the faster it runs: ZiplineTrolleySound)
    "entity.zipline_trolley.hook": [("minecraft:block.chain.place", 0.9, 1.3)],
    "entity.zipline_trolley.roll": [("minecraft:entity.minecart.riding", 0.6, 1.6)],
    # a Wire Rope's eye made fast at an anchor, and let go: a chain's, lower than Nookworks' Thin Chain's (steel rope)
    "item.zipline_cable.tie": [("minecraft:block.chain.place", 0.9, 0.95)],
    "item.zipline_cable.untie": [("minecraft:block.chain.break", 0.8, 1.0)],
}


# ---- what the texts are checked against after writing: Nookworks' and vanilla's own names in each language
# the Nookworks the add-on is built against (build.gradle, gradle.properties nookworks_version_floor): its names are the ones
# a player sees beside the add-on's
NOOKWORKS_JAR = MOD / "libs/nookworks-1.13.0-mc26.3.jar"  # the release needs 1.13.0, its published jar (build.gradle)
NEOFORM = Path.home() / ".gradle/caches/neoformruntime"
# vanilla's things the texts name, by their keys, with how English running text names them (a plural, lowercase): where
# the English text names one, each other language's text names it by the game's own name for it there
VANILLA = {
    "block.minecraft.brewing_stand": r"brewing stands?", "block.minecraft.enchanting_table": r"enchanting tables?",
    "block.minecraft.bookshelf": r"bookshel(f|ves)", "item.minecraft.fishing_rod": r"fishing rods?",
    "enchantment.minecraft.luck_of_the_sea": r"luck of the sea", "enchantment.minecraft.lure": r"\blure\b",
    "block.minecraft.blast_furnace": r"blast furnaces?", "block.minecraft.coal_block": r"blocks? of coal",
    "item.minecraft.lapis_lazuli": r"lapis lazuli", "item.minecraft.dried_kelp": r"dried kelp", "item.minecraft.blaze_powder": r"blaze powder",
    "item.minecraft.dragon_breath": r"dragon's breath", "item.minecraft.glass_bottle": r"glass bottles?",
    "block.minecraft.hopper": r"(?<!feed )\bhoppers?\b", "block.minecraft.chest": r"\bchests?\b",
    "block.minecraft.crafting_table": r"crafting tables?", "item.minecraft.string": r"\bstring\b(?! (a|the) )",
    "item.minecraft.shears": r"\bshears\b", "item.minecraft.golden_carrot": r"golden carrots?", "item.minecraft.potion": r"\bpotions?\b",
    "item.minecraft.bucket": r"\bbuckets?\b", "item.minecraft.wheat": r"\bwheat\b", "item.minecraft.carrot": r"(?<!golden )\bcarrots?\b",
    "item.minecraft.copper_ingot": r"copper ingots?", "item.minecraft.iron_ingot": r"iron ingots?", "entity.minecraft.horse": r"\bhorses?\b",
    "block.minecraft.jukebox": r"jukebox(es)?", "block.minecraft.note_block": r"note blocks?",
}
# the shorter word Nookworks' own texts use in running text for one of them (its zh a bucket 桶 for the game's 铁桶, its
# ja a horse 馬 for ウマ), taken as well
VANILLA_ALSO = {"item.minecraft.bucket": {"zh_cn": "桶", "zh_tw": "桶"}, "entity.minecraft.horse": {"ja_jp": "馬"}}
# a name of ours that holds a word of Nookworks' name for something else, and is not named after that thing: the Wire
# Rope (steel wire, the zipline's and the ropeway's cable) is no Nookworks Rope (its fibre rope)
NOT_NAMED_AFTER = {"item.nooktech.zipline_cable": ("block.nookworks.rope",),
                   # a pressure plate is no dinner plate
                   "gui.nooktech.woodcutter.shape.pressure_plate": ("block.nookworks.plate",),
                   # chest minecarts and chest boats, by the game's own names for them (zh 运输矿车, 儲物礦車): no chest of its own
                   "jei.nooktech.info.large_quarry": ("block.minecraft.chest",)}
# languages whose words do not change with their place in a sentence, so a name is found as it stands; Spanish and
# Portuguese loosely (any case, no accents, a plural taken back to its singular); Russian's cases are left to the eye
EXACT = ("ja_jp", "zh_cn", "zh_tw", "ko_kr")
LOOSE = ("es_es", "pt_br")


def singular(word):
    """A Spanish or Portuguese word (lowercase, no accents) taken back from its plural, near enough to find a name by."""
    if word.endswith("oes") and len(word) > 4:
        return word[:-3] + "ao"  # poções: poção
    if word.endswith("ones") and len(word) > 5:
        return word[:-2]  # pociones: poción
    if word.endswith("ais") and len(word) > 4:
        return word[:-3] + "al"  # musicais: musical
    if len(word) > 3:
        word = word.removesuffix("s").removesuffix("e")  # baldes, balde: bald; motores, motor: motor
    return word


def loose(text):
    """{@code text} as a Spanish or Portuguese name is looked for in it: lowercase, no accents, each word singular."""
    plain = "".join(c for c in unicodedata.normalize("NFD", text.lower()) if not unicodedata.combining(c))
    return re.sub(r"\w+", lambda word: singular(word.group()), plain)


def named_as(code, name, text):
    if code in EXACT:
        return name in text
    return loose(name) in loose(text)


def vanilla_names():
    """The game's own language files for {@code CODES}, as the dev runs have them (English in the client jar, the rest
    among its assets), or None where they are not there."""
    version = next(line.split("=", 1)[1].strip() for line in (MOD / "gradle.properties").read_text(encoding="utf-8").splitlines()
                   if line.startswith("minecraft_version="))
    manifest = NEOFORM / "artifacts" / f"minecraft_{version}_version_manifest.json"
    client = NEOFORM / "artifacts" / f"minecraft_{version}_client.jar"
    if not manifest.exists() or not client.exists():
        return None
    index = json.loads((NEOFORM / "assets/indexes" / f"{json.loads(manifest.read_text(encoding='utf-8'))['assets']}.json").read_text(encoding="utf-8"))
    names = {}
    with zipfile.ZipFile(client) as jar:
        names["en_us"] = json.loads(jar.read("assets/minecraft/lang/en_us.json"))
    for code in CODES[1:]:
        digest = index["objects"][f"minecraft/lang/{code}.json"]["hash"]
        names[code] = json.loads((NEOFORM / "assets/objects" / digest[:2] / digest).read_text(encoding="utf-8"))
    return names


def check_names():
    """The texts call Nookworks' things and vanilla's by their own names in every language: wherever the English text names
    one (Nookworks' by its English name as it stands, vanilla's as running text has it), each other language's text has
    that language's name for it - Nookworks' Sifter is 筛分机, so the Electric Sifter is 电动筛分机. A text that names it
    otherwise is a mistake to be fixed here. Russian is not checked: its names change with their case."""
    problems = []
    with zipfile.ZipFile(NOOKWORKS_JAR) as jar:
        nookworks = {code: json.loads(jar.read(f"assets/nookworks/lang/{code}.json")) for code in CODES}
    # Nookworks' names longest first, each taken out of the English once looked for: its Magnet Chest is no Magnet
    things = [(key, re.compile(r"\b" + re.escape(english) + r"\b"), nookworks) for key, english in
              sorted(nookworks["en_us"].items(), key=lambda item: len(item[1]), reverse=True)
              if key.startswith(("block.nookworks.", "item.nookworks.")) and len(english) >= 4]
    vanilla = vanilla_names()
    if vanilla is None:
        print("(vanilla's language files not found under ~/.gradle: its names were not checked)")
    else:
        things += [(key, re.compile(pattern, re.IGNORECASE), vanilla) for key, pattern in VANILLA.items()]
    # the add-on's own names, taken out of the English before it is searched: the Industrial Blast Furnace is not vanilla's
    ours = sorted((texts[0] for key, texts in T.items() if key.startswith(("block.nooktech.", "item.nooktech."))), key=len, reverse=True)
    for key, texts in T.items():
        english_text = texts[0]
        for name in ours:
            if name != english_text:
                english_text = english_text.replace(name, "")
        own_name = key.startswith(("block.nooktech.", "item.nooktech."))
        for thing, english, names in things:
            if own_name and names is vanilla:
                continue  # a name of ours may hold a vanilla word in English (Industrial Blast Furnace) and not in another language
            if not english.search(english_text):
                continue
            if thing in NOT_NAMED_AFTER.get(key, ()):
                continue
            if names is nookworks:
                english_text = english.sub(" ", english_text)
            for code, text in zip(CODES[1:], texts[1:]):
                name = names[code].get(thing)
                also = VANILLA_ALSO.get(thing, {}).get(code)
                if name and (code in EXACT or code in LOOSE) and not named_as(code, name, text) and not (also and also in text):
                    problems.append(f"{key} [{code}]: names {names['en_us'][thing]!r} not as {name!r}")
    if problems:
        raise SystemExit("names not as Nookworks' or vanilla's own:\n  " + "\n  ".join(problems))


# ---- and against the room a screen gives them, in the game's own font
# A machine screen's status line runs from x 18 to its width (176) less 14, cut short with an ellipsis past that; its
# title from x 8 to 4 short of the panel's edge (client/TecScreen: Nookworks' machine tabs hold its redstone mode and a
# heat machine's power slider in their Settings tab, the top bar the title alone) - a Long Hopper's and the Quarry's to
# 4 short of the redstone button's place at x 156, where the hopper's button stands and the Quarry's Start button ends
# (tools/check_titles.py measures the Quarry's to its button)
STATUS_ROOM = 176 - 32
REDSTONE_X = 156
TITLE_ROOM = REDSTONE_X - 4 - 8
MACHINE_TITLE_ROOM = 176 - 4 - 4 - 8
BAR_TITLES = ("long_hopper_intake", "long_hopper_outlet", "quarry")
SCREENS = ("ropeway_station", "electric_sifter", "fishing_machine", "auto_brewer", "enchanter", "enchantment_extractor", "feeder", "wire_drawer", "pumpkin_carver", "woodcutter", "powered_smithing_table", "powered_loom", "tape_deck", "centrifuge", "auto_crafter", "chunk_loader",
           "quarry", "block_breaker", "block_placer", "power_meter", "battery", "large_battery", "long_hopper_intake", "long_hopper_outlet",
           "coke_oven", "blast_furnace", "sinter_machine", "lime_kiln", "converter", "arc_furnace", "desulfurizer", "tar_still", "dye_works")
# a status's line: its own, a block's own kind's, a layout's own words for one (TecLayout#idleKey, not its .detail), and
# the line a screen says in a status's place (TecLayout#missingLine), and the Motor's own two in its status's place
# (client/MotorScreen#statusLine)
STATUS_LINE = re.compile(r"^gui\.nooktech\.(?:(?:[a-z_]+\.)?status\.[a-z_]+|status\.[a-z_]+\.[a-z_]+(?<!\.detail)|desulfurizer\.no_generator"
                         r"|motor\.(?:jammed|sharing))$")
# the languages whose titles and status lines are made to fit: there a shorter wording is to be had, and it is the
# user's own language among them; the European languages' longer ones may be cut and are read whole on hover, as
# Nookworks' own are
FITTED = ("ja_jp", "zh_cn", "zh_tw", "ko_kr")
# what the game's bitmap fonts leave to Unifont (CJK, Hangul): a glyph of at most 16 pixels drawn at half, and a pixel on
UNIFONT = 9


def font_advances():
    """
    The game's default font's advance for each character its bitmaps draw, as its BitmapProvider measures them (the
    glyph's last column, scaled, and a pixel), from the client jar the dev runs use; None where the jar is not there.
    """
    version = next(line.split("=", 1)[1].strip() for line in (MOD / "gradle.properties").read_text(encoding="utf-8").splitlines()
                   if line.startswith("minecraft_version="))
    client = NEOFORM / "artifacts" / f"minecraft_{version}_client.jar"
    if not client.exists():
        return None
    from PIL import Image
    advances = {" ": 4}
    with zipfile.ZipFile(client) as jar:
        for provider in json.loads(jar.read("assets/minecraft/font/include/default.json"))["providers"]:
            if provider["type"] != "bitmap":
                continue
            space, path = provider["file"].split(":")
            image = Image.open(io.BytesIO(jar.read(f"assets/{space}/textures/{path}"))).convert("RGBA")
            rows = provider["chars"]
            cell_w, cell_h = image.width // len(rows[0]), image.height // len(rows)
            scale = provider.get("height", 8) / cell_h
            alpha = image.getchannel("A").load()
            for r, row in enumerate(rows):
                for c, char in enumerate(row):
                    if char == "\0" or char in advances:
                        continue
                    last = max((x + 1 for x in range(cell_w) for y in range(cell_h) if alpha[c * cell_w + x, r * cell_h + y]), default=0)
                    advances[char] = int(0.5 + last * scale) + 1
    return advances


def text_width(advances, text):
    return sum(advances.get(char, UNIFONT if ord(char) >= 0x1100 else 6) for char in text)


def check_fit():
    """
    In Japanese, Chinese and Korean, every screen's title and every status line fits the room its screen gives it, so
    none is cut short with an ellipsis: a line's numbers taken as two figures (a count of outlets, of things on their
    way). A line that does not fit is to be worded shorter here, its
    detail line saying the rest.
    """
    advances = font_advances()
    if advances is None:
        print("(the game's client jar not found under ~/.gradle: the texts' widths were not checked)")
        return
    problems = []
    for i, code in enumerate(CODES):
        if code not in FITTED:
            continue
        for block in SCREENS:
            room = TITLE_ROOM if block in BAR_TITLES else MACHINE_TITLE_ROOM
            title = T[f"block.nooktech.{block}"][i]
            if text_width(advances, title) > room:
                problems.append(f"block.nooktech.{block} [{code}]: {text_width(advances, title)} px, room for {room}")
        for key, texts in T.items():
            if STATUS_LINE.match(key):
                line = re.sub(r"%(\d\$)?[sd]", "00", texts[i]).replace("%%", "%")
                if text_width(advances, line) > STATUS_ROOM:
                    problems.append(f"{key} [{code}]: {text_width(advances, line)} px, room for {STATUS_ROOM}")
    if problems:
        raise SystemExit("texts wider than their screens' room:\n  " + "\n  ".join(problems))


# ---- Nookworks' own texts that name its Sorter Gears, in the add-on's words (the user, round 2: 「言い換えて」): with
# the add-on installed they are the speed gears (加速ギア, their item names: upgrade/UpgradeEvents), so a resource pack
# built into the add-on (on only while machine upgrades are: client/TecClient) overrides each of Nookworks' keys whose
# text names them, in every language - Nookworks' own text with its words for the gears swapped for ours. Its files are
# untouched; without the add-on, or with its upgrades off, its texts are as they were.
SPEED_GEAR_PACK = MOD / "src/main/resources/resourcepacks/speed_gear_names"
# each language's words for the gears as Nookworks' texts have them (the forms its sentences use) and ours for them, in
# the order they are swapped
GEAR_WORDS = {
    "en_us": (("Sorter Gear", "Speed Gear"), ("sorter gears", "speed gears")),
    "ja_jp": (("ソーターギア", "加速ギア"),),
    "zh_cn": (("分拣齿轮", "加速齿轮"),),
    "zh_tw": (("分類齒輪", "加速齒輪"),),
    "ko_kr": (("분류기 기어", "가속 기어"),),
    "es_es": (("Engranaje de clasificador", "Engranaje acelerador"), ("engranajes de clasificador", "engranajes aceleradores")),
    "ru_ru": (("Шестерня сортировщика", "Ускоряющая шестерня"), ("шестерня сортировщика", "ускоряющая шестерня"),
              ("шестерню сортировщика", "ускоряющую шестерню"), ("шестерни сортировщика.", "ускоряющие шестерни.")),
              # (not "ячейку шестерни сортировщика предметов": the item sorter's gear slot)
    # its slot's hint calls it just Engrenagem
    "pt_br": (("Engrenagem de Classificador", "Engrenagem Aceleradora"), ("engrenagens de classificador", "engrenagens aceleradoras"),
              ("Engrenagem:", "Engrenagem Aceleradora:")),
}
GEARS = ("gold", "diamond", "netherite", "velarium")


# Texts a screen breaks into lines itself (the font's split), by the room it gives them: the width in pixels and the most
# lines shown. The font breaks at a space, or anywhere in a run without one - so Japanese and Chinese, which have none,
# were cut mid-word (「…されたア / イテム…」): they are broken in the text at phrase boundaries ("\n", which the font
# keeps), each line short enough that the font never breaks it again; Korean where its spaces fall badly.
WRAPPED = {
    # the Monitor's Sound page: the quiet lines under what is joined (MonitorScreen: the panel's width less its margins,
    # four lines to the panel's rim)
    "gui.nooktech.monitor.visualizer.sources.detail": (176 - 16, 4),
    "gui.nooktech.monitor.visualizer.no_sources.detail": (176 - 16, 4),
    # the Powered Smithing Table's armour stand's well with nothing to show: its width less its margins, three lines
    "gui.nooktech.powered_smithing_table.stand": (54 - 6, 4),
    "gui.nooktech.enchantment_extractor.empty": (91, 5),  # the list's well, less its margins (EnchantmentExtractorScreen)
    "gui.nooktech.enchantment_extractor.passes": (91, 3),  # under the kind it takes off
    "gui.nooktech.storage.settings.choose": (88, 8),  # the settings page (StorageScreen)
    "gui.nooktech.storage.empty.no_containers": (146, 3),  # across the empty item list
    "gui.nooktech.storage.empty.none_chosen": (146, 3),
    "gui.nooktech.storage.empty.no_match": (146, 3),
    "gui.nooktech.storage.empty.nothing": (146, 3),
    # the Data Bank page's words in its bay (client/databank/DataBankPage TEXT_W - 2): with no bank, four lines under its
    # head; with no power, its want and the ten-hour rule, two lines each, over its status display
    "gui.nooktech.mob_data_bank.none.detail": (158, 4),
    "gui.nooktech.mob_data_bank.unpowered.detail": (158, 3),
    "gui.nooktech.mob_data_bank.rule": (158, 2),
}
# of those, the words centred on a plate (the Storage Terminal's empty list): a line the font breaks never leaves one word
# alone under the rest (the plate as wide as the long line round a lone word) - broken in the text where it would
# of those, the texts a screen breaks with TecScreen.wrap, which breaks Japanese and Chinese between their characters
CJK_WRAPPED = ("gui.nooktech.monitor.visualizer.sources.detail", "gui.nooktech.monitor.visualizer.no_sources.detail",
               "gui.nooktech.powered_smithing_table.stand")
PLATED = ("gui.nooktech.storage.empty.no_containers", "gui.nooktech.storage.empty.none_chosen", "gui.nooktech.storage.empty.no_match",
          "gui.nooktech.storage.empty.nothing")


def wrapped_lines(advances, text, width):
    """{@code text} as the game's font breaks it in {@code width}: at its newlines, then at spaces; None if a run with no
    space in it is wider than the room, so the font would break it mid-word."""
    lines = []
    for paragraph in text.split("\n"):
        line = ""
        for word in paragraph.split(" "):
            if text_width(advances, word) > width:
                return None
            joined = word if not line else line + " " + word
            if line and text_width(advances, joined) > width:
                lines.append(line)
                line = word
            else:
                line = joined
        lines.append(line)
    return lines


def check_wrapped():
    """Every text a screen wraps, in every language, breaks only where it should and fits the lines it has."""
    advances = font_advances()
    if advances is None:
        return
    problems = []
    for key, (width, most) in WRAPPED.items():
        for code, text in zip(CODES, T[key]):
            lines = wrapped_lines(advances, text, width)
            if lines is None and key in CJK_WRAPPED:
                # broken by the screen between its characters (TecScreen.wrap, Nookworks' CjkLines): its lines by its width,
                # one more allowed for where a line may not break
                if -(-text_width(advances, text) // width) + 1 > most + 1:
                    problems.append(f"{key} [{code}]: about {-(-text_width(advances, text) // width)} lines, room for {most}")
            elif lines is None:
                problems.append(f"{key} [{code}]: a run wider than {width} px, broken mid-word (break it in the text)")
            elif len(lines) > most:
                problems.append(f"{key} [{code}]: {len(lines)} lines, room for {most}")
            elif key in PLATED:
                for paragraph in text.split("\n"):
                    broken = wrapped_lines(advances, paragraph, width)
                    if len(broken) > 1 and " " not in broken[-1]:
                        problems.append(f"{key} [{code}]: '{broken[-1]}' left alone on its line (break it in the text)")
    if problems:
        raise SystemExit("wrapped texts that do not fit:\n  " + "\n  ".join(problems))



# A JEI page's note (compat.jei.ProcessCategory): two lines of 148 px under its slots, the page no taller (r24 review,
# GM-08: a third line was cut off in four languages). Its figures counted as three wide each.
JEI_NOTE_W, JEI_NOTE_LINES = 148, 2


def check_jei_notes():
    """Every JEI page's note fits its two lines in every language: at spaces, or for Japanese and Chinese by its width."""
    advances = font_advances()
    if advances is None:
        return
    problems = []
    for key, texts in T.items():
        if not key.startswith("jei.nooktech.note."):
            continue
        for code, text in zip(CODES, texts):
            shown = re.sub(r"%(\d+\$)?s", "000", text)
            lines = wrapped_lines(advances, shown, JEI_NOTE_W)
            count = len(lines) if lines is not None else -(-text_width(advances, shown) // JEI_NOTE_W)
            if lines is None and code not in ("ja_jp", "zh_cn", "zh_tw"):
                problems.append(f"{key} [{code}]: a run wider than {JEI_NOTE_W} px")
            elif count > JEI_NOTE_LINES:
                problems.append(f"{key} [{code}]: {count} lines, room for {JEI_NOTE_LINES}")
    if problems:
        raise SystemExit("JEI notes that do not fit:\n  " + "\n  ".join(problems))

# Labels a screen writes on one line in a room it gives them, cut short with an ellipsis past it (MachineStyle#fitText):
# the room in pixels and the figures each is checked with, as two and three figures (a network joins up to 128
# containers; a Monitor is at most 16 by 9). Checked in every language, not only FITTED: a cut label in a settings panel
# reads as unfinished whichever the language; a longer figure still is cut, and read whole on hover.
STORAGE_SIDE_W = 108  # the Storage Terminal's side drawer (storage/StorageMenu SIDE_W)
STORAGE_HEAD = STORAGE_SIDE_W - 36  # its head's two lines, right of the first container's icon (client/storage/StorageScreen)
MONITOR_INFO_W = 176 - 7 - 124  # the Monitor Controller's figures beside its preview (client/monitor/MonitorScreen INFO_W)
STORAGE_STATUS = 170  # the Storage Terminal's status line, inside its display (client/storage/StorageScreen STATUS_W - 20)
MOTOR_LINE = 142  # the Motor's two lines under its Turn button, x 26 to 8 short of its edge (client/MotorScreen)
MOTOR_BUTTON = 116 - 4  # inside the Turn button's bevel: its words are centered and never cut, so they must fit it
METER_LABEL = 50 - 4  # a Power Meter display's label (client/PowerMeterScreen DISPLAY_W, less its bezel)
METER_SCALE = 132  # the Power Meter's scale button, its words right of the comparator drawn on it (client/PowerMeterScreen)
CHUNK_INFO_W = 176 - 7 - (28 + 7 * 11 + 6)  # the Chunk Loader's figures beside its map (client/ChunkLoaderScreen INFO_W)
QUARRY_COLUMN_W = 66  # the Quarry's book and discard columns' labels (client/QuarryScreen COLUMN_W)
BATTERY_ROOM = 124 - 6 - 30  # a battery's figures under its bar, left of its faces (power/BatteryFaceMap#room at gauge x 30)
# the Monitor Controller's rooms (client/monitor/MonitorScreen): its four page tabs' words together (its tabs share the
# panel's 162 px, 2 px between them and 6 px of bevel each: tabEdges gives a longer word the room a shorter one leaves), the
# words left of a row's box (THRESHOLD_X - 10, INTERVAL_X - 10, SWATCH_X - 10, SIZE_X - 10), the Fill button's and the
# stock page's match button's words (FILL_W - 6, MATCH_W - 4)
MONITOR_TABS = 162 - 3 * 2 - 4 * 6
MONITOR_THRESHOLD = 54 - 10
MONITOR_ROW_LABEL = 40 - 10
MONITOR_FILL = 51 - 6
MONITOR_MATCH = 176 - 7 - (54 + 48 + 4) - 4
# its photo page's camera button's words (CAMERA_W - 6), the list's heading left of it (CAMERA_X - 4 - 8), the word under
# a photo already shown (THUMB_W + 2) and the words across the list's place with no photos (imageWidth - 16)
MONITOR_CAMERA = 64 - 6
MONITOR_CAMERA_TITLE = 176 - 7 - 64 - 4 - 8
MONITOR_THUMB = 30 + 2
MONITOR_WIDE = 176 - 16
# the Stock Sensor's (client/storage/StockSensorScreen): its item's two lines left of its signal (SIGNAL_X - 6 - TEXT_X),
# its signal over its lamps (WIDTH - 7 - SIGNAL_X), its rows' labels (COUNT_X - 10) and its buttons' words
STOCK_TEXT = 124 - 6 - 34
STOCK_SIGNAL = 176 - 7 - 124
STOCK_LABEL = 52 - 10
STOCK_MODE = 61 - 2
DATA_BANK_LINE = 176 - 28  # the Data Bank page's two status lines, x 18 to 10 short of its edge (client/databank/DataBankPage)
DATA_BANK_GRID = 11 * 13 - 2  # the Data Bank page's grid, a line written across it (client/databank/DataBankPage)
# a mob's name in a Data Bank line, as a middling one (a longer one is cut, and read whole on hover); a duration as its
# longest, the whole ten hours its data is kept without power, as the line first reads (0.3.0's check: the Japanese line,
# fitted to nine hours and more, was cut at ten)
MOB = "Zombie"
LEFT = ("gui.nooktech.time.hm", "10", "00")
ROOMS = {
    "gui.nooktech.storage.settings": (STORAGE_SIDE_W - 16, ((),)),
    "gui.nooktech.storage.settings.all": (STORAGE_HEAD, (("12",), ("128",))),
    "gui.nooktech.storage.settings.many": (STORAGE_HEAD, (("12",), ("128",))),
    "gui.nooktech.storage.settings.together": (STORAGE_HEAD, ((),)),
    "gui.nooktech.storage.settings.at": (STORAGE_HEAD, (("12", "64", "-34"), ("-123", "64", "-456"))),
    "gui.nooktech.storage.settings.ender": (STORAGE_HEAD, ((),)),
    "gui.nooktech.storage.settings.slots": (STORAGE_SIDE_W - 16, (("10", "54"), ("999", "999"))),
    "gui.nooktech.storage.settings.locked": (STORAGE_SIDE_W - 30, ((),)),
    "gui.nooktech.storage.settings.unlocked": (STORAGE_SIDE_W - 30, ((),)),
    "gui.nooktech.storage.settings.insert": (STORAGE_SIDE_W - 16, ((),)),
    "gui.nooktech.storage.settings.extract": (STORAGE_SIDE_W - 16, ((),)),
    "gui.nooktech.monitor.screen": (MONITOR_INFO_W, ((),)),
    "gui.nooktech.monitor.power": (MONITOR_INFO_W, ((),)),
    "gui.nooktech.monitor.photo": (MONITOR_INFO_W, ((),)),
    "gui.nooktech.monitor.lines": (MONITOR_INFO_W, ((),)),
    "gui.nooktech.monitor.scale": (MONITOR_INFO_W, ((),)),
    "gui.nooktech.monitor.size_of": (MONITOR_INFO_W, (("16", "9"),)),
    "gui.nooktech.monitor.rate": (MONITOR_INFO_W, (("144",),)),
    "gui.nooktech.monitor.of": (MONITOR_INFO_W, (("12", "12"),)),
    "gui.nooktech.storage.status.line": (STORAGE_STATUS, (("12", "12", "345"),)),
    # the Motor at x16 (480 rpm) drawing a machine's 640 FE/t and 64 idle; its way the longer of the two
    "gui.nooktech.motor.turning": (MOTOR_LINE, (("gui.nooktech.motor.reverse_short", "480"), ("gui.nooktech.motor.forward_short", "480"))),
    "gui.nooktech.motor.turn_stopped": (MOTOR_LINE, (("gui.nooktech.motor.reverse_short",), ("gui.nooktech.motor.forward_short",))),
    "gui.nooktech.motor.draw": (MOTOR_LINE, (("640", "64"),)),
    "gui.nooktech.motor.button": (MOTOR_BUTTON, (("gui.nooktech.motor.auto", "gui.nooktech.motor.reverse_short"),
                                                 ("gui.nooktech.motor.auto", "gui.nooktech.motor.forward_short"))),
    "gui.nooktech.power_meter.now": (METER_LABEL, ((),)),
    "gui.nooktech.power_meter.second": (METER_LABEL, ((),)),
    "gui.nooktech.power_meter.ten": (METER_LABEL, ((),)),
    "gui.nooktech.power_meter.scale": (METER_SCALE, (("100,000",),)),
    "gui.nooktech.chunk_loader.kept": (CHUNK_INFO_W, ((),)),
    "gui.nooktech.chunk_loader.power": (CHUNK_INFO_W, ((),)),
    "gui.nooktech.chunk_loader.allowance": (CHUNK_INFO_W, ((),)),
    "gui.nooktech.chunk_loader.owner": (CHUNK_INFO_W, ((),)),
    "gui.nooktech.chunk_loader.of": (CHUNK_INFO_W, (("121", "121"),)),
    "gui.nooktech.chunk_loader.rate": (CHUNK_INFO_W, (("1,210",),)),
    "gui.nooktech.quarry.books": (QUARRY_COLUMN_W, ((),)),
    "gui.nooktech.quarry.discard": (QUARRY_COLUMN_W, ((),)),
    # a Large Battery's most in or out a tick (power/BatteryBlockEntity LARGE_RATE)
    "gui.nooktech.battery.in": (BATTERY_ROOM, (("8,000",),)),
    "gui.nooktech.battery.out": (BATTERY_ROOM, (("8,000",),)),
    # the Data Bank page's status lines (its first: power; its second: what the last click did, or what to do next)
    "gui.nooktech.mob_data_bank.status.running": (DATA_BANK_LINE, (("12", "100"),)),
    "gui.nooktech.mob_data_bank.status.running.one": (DATA_BANK_LINE, (("1", "100"),)),
    "gui.nooktech.mob_data_bank.status.no_power": (DATA_BANK_LINE, (LEFT,)),
    "gui.nooktech.mob_data_bank.status.no_power.empty": (DATA_BANK_LINE, ((),)),
    "gui.nooktech.mob_data_bank.egg.known": (DATA_BANK_LINE, ((),)),
    "gui.nooktech.mob_data_bank.hint.empty": (DATA_BANK_LINE, ((),)),
    "gui.nooktech.mob_data_bank.hint.click": (DATA_BANK_LINE, ((),)),
    "gui.nooktech.mob_data_bank.cooldown": (DATA_BANK_LINE, (("5s",),)),
    "gui.nooktech.mob_data_bank.last": (DATA_BANK_LINE, ((MOB, "gui.nooktech.time.hm", "1", "05"),)),
    "gui.nooktech.mob_data_bank.result.switched": (DATA_BANK_LINE, ((MOB,),)),
    "gui.nooktech.mob_data_bank.result.already": (DATA_BANK_LINE, ((MOB,),)),
    "gui.nooktech.mob_data_bank.result.not_known": (DATA_BANK_LINE, ((),)),
    "gui.nooktech.mob_data_bank.result.not_spawnable": (DATA_BANK_LINE, ((),)),
    "gui.nooktech.mob_data_bank.result.no_power": (DATA_BANK_LINE, ((),)),
    "gui.nooktech.mob_data_bank.result.no_power_to_switch": (DATA_BANK_LINE, (("10,000",),)),
    "gui.nooktech.mob_data_bank.result.cooldown": (DATA_BANK_LINE, ((),)),
    "gui.nooktech.mob_data_bank.result.no_spawners": (DATA_BANK_LINE, ((),)),
    "gui.nooktech.mob_data_bank.result.registered": (DATA_BANK_LINE, ((),)),
    "gui.nooktech.mob_data_bank.result.mapped": (DATA_BANK_LINE, ((),)),
    "gui.nooktech.mob_data_bank.pick": (DATA_BANK_LINE, (("15",),)),
    "gui.nooktech.mob_data_bank.map.hint": (DATA_BANK_LINE, ((),)),
    "gui.nooktech.mob_data_bank.pick.none": (DATA_BANK_GRID, ((),)),
    # the Monitor Controller's tabs, its stock page's figures and labels, its photo and text pages' labels
    "gui.nooktech.monitor.visualizer.type": (MONITOR_ROW_LABEL, ((),)),
    "gui.nooktech.monitor.visualizer.colour": (MONITOR_ROW_LABEL, ((),)),
    "gui.nooktech.monitor.visualizer.back": (MONITOR_ROW_LABEL, ((),)),
    "gui.nooktech.monitor.stock_lines": (MONITOR_INFO_W, ((),)),
    "gui.nooktech.monitor.network": (MONITOR_INFO_W, ((),)),
    "gui.nooktech.monitor.containers": (MONITOR_INFO_W, (("12",), ("128",))),
    "gui.nooktech.monitor.not_joined": (MONITOR_INFO_W, ((),)),
    "gui.nooktech.monitor.threshold": (MONITOR_THRESHOLD, ((),)),
    "gui.nooktech.monitor.interval": (MONITOR_ROW_LABEL, ((),)),
    "gui.nooktech.monitor.text_colour": (MONITOR_ROW_LABEL, ((),)),
    "gui.nooktech.monitor.back_colour": (MONITOR_ROW_LABEL, ((),)),
    "gui.nooktech.monitor.size": (MONITOR_ROW_LABEL, ((),)),
    "gui.nooktech.monitor.fill": (MONITOR_FILL, ((),)),
    "gui.nooktech.monitor.fit": (MONITOR_FILL, ((),)),
    "gui.nooktech.monitor.camera": (MONITOR_CAMERA, ((),)),
    "gui.nooktech.monitor.camera.close": (MONITOR_CAMERA, ((),)),
    "gui.nooktech.monitor.camera.title": (MONITOR_CAMERA_TITLE, ((),)),
    "gui.nooktech.monitor.camera.on": (MONITOR_THUMB, ((),)),
    "gui.nooktech.monitor.camera.none": (MONITOR_WIDE, ((),)),
    "gui.nooktech.stock.match.wear_ignored": (MONITOR_MATCH, ((),)),
    "gui.nooktech.stock.match.exact": (MONITOR_MATCH, ((),)),
    "gui.nooktech.stock.match.item_only": (MONITOR_MATCH, ((),)),
    # the Stock Sensor's
    "gui.nooktech.stock_sensor.held": (STOCK_TEXT, (("12",), ("1,234",))),
    "gui.nooktech.stock_sensor.no_item": (STOCK_TEXT, ((),)),
    "gui.nooktech.stock_sensor.signal": (STOCK_SIGNAL, (("15",),)),
    "gui.nooktech.stock_sensor.count": (STOCK_LABEL, ((),)),
    "gui.nooktech.stock.match": (STOCK_LABEL, ((),)),
    "gui.nooktech.stock_sensor.mode.below": (STOCK_MODE, ((),)),
    "gui.nooktech.stock_sensor.mode.proportion": (STOCK_MODE, ((),)),
    # the Ropeway Station's grids' names, each over its 3x3 grid (machine/TecLayout ROPEWAY_STATION, client/TecMachineScreen)
    "gui.nooktech.ropeway_station.send": (3 * 18 - 2, ((),)),
    "gui.nooktech.ropeway_station.received": (3 * 18 - 2, ((),)),
    # its heads: the book's count over its bar, and with no bank the words in its place (client/databank/DataBankPage BAR_W)
    "gui.nooktech.mob_data_bank.book": (114, (("88", "88"), ("123", "123"))),
    "gui.nooktech.mob_data_bank.none": (160 - 30 + 8, ((),)),
    "gui.nooktech.mob_data_bank.loading": (160 - 30 + 8, ((),)),
}


def check_rooms():
    """
    Every one-line label in its room, in every language, with its figures as two and three figures. A figure that is a
    key of the table is that key's own text in the label's language (the Motor's button says its setting in words),
    itself filled by the figures after it.
    """
    advances = font_advances()
    if advances is None:
        return
    problems = []
    for key, (width, cases) in ROOMS.items():
        for i, (code, text) in enumerate(zip(CODES, T[key])):
            for figures in cases:
                line = text.replace("%%", "%")
                for figure in figures:
                    figure = T[figure][i] if figure in T else figure
                    line = re.sub(r"%(\d\$)?[sd]", lambda _: figure, line, count=1)
                if text_width(advances, line) > width:
                    problems.append(f"{key} [{code}]: '{line}' {text_width(advances, line)} px, room for {width}")
    tabs = [f"gui.nooktech.monitor.tab.{page}" for page in ("photos", "text", "stock", "visualizer")]
    for i, code in enumerate(CODES):
        widths = [text_width(advances, T[key][i]) for key in tabs]
        if sum(widths) > MONITOR_TABS:
            problems.append(f"the Monitor's four tabs [{code}]: {widths} = {sum(widths)} px, room for {MONITOR_TABS}")
    if problems:
        raise SystemExit("labels wider than their room:\n  " + "\n  ".join(problems))


# a half-width colon after Japanese: Japanese writes the full-width one (取り出す種類：%s), as Nookworks' texts do
HALF_COLON = re.compile(r"[぀-ヿ一-鿿＀-￯]:")


def check_colons():
    """No Japanese text puts a half-width colon after its words."""
    ja = CODES.index("ja_jp")
    problems = [f"{key}: {texts[ja]!r}" for key, texts in T.items() if HALF_COLON.search(texts[ja])]
    if problems:
        raise SystemExit("Japanese with a half-width colon (write '：'):\n  " + "\n  ".join(problems))


def speed_gear_pack():
    """Writes the pack: every key of Nookworks' whose text names the gears in any language, in all of them; checks its
    item names are the add-on's own and that none of Nookworks' words for the gears is left."""
    with zipfile.ZipFile(NOOKWORKS_JAR) as jar:
        nookworks = {code: json.loads(jar.read(f"assets/nookworks/lang/{code}.json")) for code in CODES}
    keys = sorted({key for code in CODES for key, text in nookworks[code].items() if any(word in text for word, _ in GEAR_WORDS[code])})
    lang = SPEED_GEAR_PACK / "assets/nookworks/lang"
    lang.mkdir(parents=True, exist_ok=True)
    for i, code in enumerate(CODES):
        table = {}
        for key in keys:
            text = nookworks[code][key]
            for word, ours in GEAR_WORDS[code]:
                text = text.replace(word, ours)
            table[key] = text
        for gear in GEARS:
            if table[f"item.nookworks.{gear}_sorter_gear"] != T[f"item.nooktech.{gear}_speed_gear"][i]:
                raise SystemExit(f"{code}: {table[f'item.nookworks.{gear}_sorter_gear']!r} is not the add-on's name for the {gear} gear")
        left = [key for key, text in table.items() if any(word in text for word, _ in GEAR_WORDS[code] if word != "Engrenagem:")]
        if left:
            raise SystemExit(f"{code}: Nookworks' word for the gears left in {left}")
        (lang / f"{code}.json").write_bytes((json.dumps(table, ensure_ascii=False, indent=2) + "\n").encode("utf-8"))
    for copy, source in COPIES.items():
        (lang / f"{copy}.json").write_bytes((lang / f"{source}.json").read_bytes())
    meta = {"pack": {"description": {"translate": "pack.nooktech.speed_gear_names.description"}, "min_format": 97, "max_format": [97, 1]}}
    (SPEED_GEAR_PACK / "pack.mcmeta").write_bytes((json.dumps(meta, indent=2) + "\n").encode("utf-8"))
    print(f"speed gear names: {len(keys)} of Nookworks' keys overridden")


def check_keys_once():
    """No key twice in T: Python keeps the last and drops the first without a word, as the game does a language file's."""
    tree = ast.parse(Path(__file__).read_text(encoding="utf-8"))
    table = next(node.value for node in tree.body if isinstance(node, ast.Assign) and getattr(node.targets[0], "id", None) == "T")
    keys = [key.value for key in table.keys if isinstance(key, ast.Constant)]
    twice = sorted({key for key in keys if keys.count(key) > 1})
    if twice:
        raise SystemExit(f"keys written twice: {twice}")


def merge_extra_lang():
    """Adds the texts of every {@code lang_*.py} beside this script (a feature's own table, its T in the same form)."""
    import importlib.util
    for path in sorted(Path(__file__).parent.glob("lang_*.py")):
        spec = importlib.util.spec_from_file_location(path.stem, path)
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        for key, texts in module.T.items():
            if key in T:
                raise SystemExit(f"{path.name}: {key} is already in the table")
            T[key] = texts
        SOUNDS.update(getattr(module, "SOUNDS", {}))


def edition_texts():
    """Puts in the texts tools/edition_texts.py gives for the game this build is for (gradle.properties' minecraft_version):
    a vanilla thing the game renamed in its version is named as there (26.4's pt_br Jukebox)."""
    import importlib.util
    version = next(line.split("=", 1)[1].strip() for line in (MOD / "gradle.properties").read_text(encoding="utf-8").splitlines()
                   if line.startswith("minecraft_version="))
    spec = importlib.util.spec_from_file_location("edition_texts", Path(__file__).parent / "edition_texts.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    import hashlib
    for edition, languages in module.TEXTS.items():
        for code, texts in languages.items():
            for key, text in texts.items():
                if key not in T:
                    raise SystemExit(f"edition_texts.py: {key} is not in the table")
                written_from = module.WRITTEN_FROM.get(edition, {}).get(code, {}).get(key)
                now = hashlib.sha256(T[key][CODES.index(code)].encode("utf-8")).hexdigest()[:12]
                if written_from != now:
                    raise SystemExit(f"edition_texts.py: {edition}'s {code} {key} was written from another text than the table's "
                                     f"now ({now}): write it again from that, and give WRITTEN_FROM its hash")
                if version != edition and not version.startswith(edition + "."):
                    continue
                edited = list(T[key])
                edited[CODES.index(code)] = text
                T[key] = type(T[key])(edited)


def main():
    merge_extra_lang()
    edition_texts()
    check_keys_once()
    LANG.mkdir(parents=True, exist_ok=True)
    for i, code in enumerate(CODES):
        table = {}
        for key, texts in T.items():
            if len(texts) != len(CODES):
                raise SystemExit(f"{key}: {len(texts)} texts, not {len(CODES)}")
            table[key] = texts[i]
        (LANG / f"{code}.json").write_bytes((json.dumps(table, ensure_ascii=False, indent=2) + "\n").encode("utf-8"))
    for copy, source in COPIES.items():
        (LANG / f"{copy}.json").write_bytes((LANG / f"{source}.json").read_bytes())
    # A sound own_sounds.json lists (tools/sounds/gen_sounds.py writes it: files of its own, or another of our sounds'
    # event) plays that; the rest play vanilla's events as SOUNDS says.
    own_file = Path(__file__).parent / "sounds" / "own_sounds.json"
    own = json.loads(own_file.read_bytes()) if own_file.exists() else {}
    for name in own:
        if name not in SOUNDS:
            raise SystemExit(f"{own_file.name}: {name} is not in SOUNDS")
    sounds = {}
    for name, plays in SOUNDS.items():
        subtitle = f"subtitles.nooktech.{name}"
        if subtitle not in T:
            raise SystemExit(f"{name}: no subtitle {subtitle}")
        sounds[name] = {"subtitle": subtitle, "sounds": own[name] if name in own else
                        [{"name": event, "type": "event", "volume": volume, "pitch": pitch} for event, volume, pitch in plays]}
    (LANG.parent / "sounds.json").write_bytes((json.dumps(sounds, indent=2) + "\n").encode("utf-8"))
    print(f"{len(T)} keys in {len(CODES)} languages, copied to {', '.join(COPIES)}; {len(sounds)} sounds")
    speed_gear_pack()
    check_names()
    check_fit()
    check_wrapped()
    check_jei_notes()
    check_rooms()
    check_colons()


if __name__ == "__main__":
    main()
