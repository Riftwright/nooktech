"""The Monitor's Sound page - its audio visualizer - and the Audio Cable, merged into tools/gen_lang.py's table.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. The jukebox and the note block are
named as the game names them in each language (gen_lang's VANILLA checks it).
"""

T = {
    "block.nooktech.audio_cable": ("Audio Cable", "音声ケーブル", "音频线缆", "音訊纜線", "오디오 케이블", "Cable de audio", "Аудиокабель",
                                   "Cabo de Áudio"),
    # ---- the controller's fourth page
    "gui.nooktech.monitor.tab.visualizer": ("Sound", "音", "声音", "聲音", "소리", "Sonido", "Звук", "Som"),
    "gui.nooktech.monitor.visualizer.type": ("Type", "種類", "样式", "樣式", "종류", "Tipo", "Вид", "Tipo"),
    "gui.nooktech.monitor.visualizer.colour": ("Color", "色", "颜色", "顏色", "색", "Color", "Цвет", "Cor"),
    "gui.nooktech.monitor.visualizer.back": ("Back", "背景", "背景", "背景", "배경", "Fondo", "Фон", "Fundo"),
    # ---- its types
    "gui.nooktech.monitor.visualizer.type.bars": ("Bars", "バー", "柱条", "柱條", "막대", "Barras", "Столбики", "Barras"),
    "gui.nooktech.monitor.visualizer.type.mirror": ("Mirror", "ミラー", "镜像", "鏡像", "거울", "Espejo", "Зеркало", "Espelho"),
    "gui.nooktech.monitor.visualizer.type.lines": ("Lines", "ライン", "线条", "線條", "선", "Líneas", "Линии", "Linhas"),
    "gui.nooktech.monitor.visualizer.type.disc": ("Disc", "ディスク", "圆盘", "圓盤", "원반", "Disco", "Диск", "Disco"),
    "gui.nooktech.monitor.visualizer.type.fall": ("Waterfall", "滝", "瀑布", "瀑布", "폭포", "Cascada", "Водопад", "Cascata"),
    # ---- its colours, calmer than the dyes'
    "gui.nooktech.monitor.visualizer.colour.slate": ("Slate Blue", "灰青", "灰蓝", "灰藍", "회청색", "Azul pizarra", "Серо-голубой", "Azul-ardósia"),
    "gui.nooktech.monitor.visualizer.colour.sage": ("Sage Green", "くすんだ緑", "灰绿", "灰綠", "회녹색", "Verde salvia", "Серо-зелёный", "Verde-sálvia"),
    "gui.nooktech.monitor.visualizer.colour.amber": ("Amber", "琥珀色", "琥珀色", "琥珀色", "호박색", "Ámbar", "Янтарный", "Âmbar"),
    "gui.nooktech.monitor.visualizer.colour.brick": ("Dusty Red", "くすんだ赤", "砖红", "磚紅", "벽돌색", "Rojo teja", "Кирпичный", "Vermelho-telha"),
    "gui.nooktech.monitor.visualizer.colour.wisteria": ("Wisteria", "藤色", "藤紫", "藤紫", "연보라", "Glicina", "Сиреневый", "Glicínia"),
    "gui.nooktech.monitor.visualizer.colour.sand": ("Sand", "砂色", "沙色", "沙色", "모래색", "Arena", "Песочный", "Areia"),
    "gui.nooktech.monitor.visualizer.colour.aqua": ("Pale Aqua", "水色", "水蓝", "水藍", "물색", "Aguamarina", "Аквамарин", "Água-marinha"),
    "gui.nooktech.monitor.visualizer.colour.white": ("White", "白", "白", "白", "흰색", "Blanco", "Белый", "Branco"),
    "gui.nooktech.monitor.visualizer.back.black": ("Black", "黒", "黑", "黑", "검정", "Negro", "Чёрный", "Preto"),
    "gui.nooktech.monitor.visualizer.back.navy": ("Navy", "濃紺", "藏青", "藏青", "남색", "Azul marino", "Тёмно-синий", "Azul-marinho"),
    "gui.nooktech.monitor.visualizer.back.charcoal": ("Dark Gray", "濃い灰色", "深灰", "深灰", "진회색", "Gris oscuro", "Тёмно-серый", "Cinza-escuro"),
    # ---- what is joined
    "gui.nooktech.monitor.visualizer.sources": (
        "Jukeboxes: %s, note blocks: %s", "ジュークボックス %s、音符ブロック %s", "唱片机 %s，音符盒 %s", "唱片機 %s，音階盒 %s",
        "주크박스 %s, 소리 블록 %s", "Tocadiscos: %s, bloques musicales: %s", "Проигрыватели: %s, нотные блоки: %s",
        "Toca-discos: %s, blocos musicais: %s"),
    "gui.nooktech.monitor.visualizer.no_sources": (
        "No sound source joined", "音源がつながっていません", "未连接音源", "未連接音源", "이어진 음원이 없습니다", "Sin fuente de sonido unida",
        "Источник звука не подключён", "Nenhuma fonte de som ligada"),
    # the screen off: the controller listens for nothing until it is on, so its count of sources is no news
    "gui.nooktech.monitor.visualizer.screen_off": (
        "Sound sources aren't looked for while the screen is off", "画面がオフの間は音源を探しません", "屏幕关闭时不查找音源",
        "螢幕關閉時不尋找音源", "화면이 꺼져 있는 동안에는 음원을 찾지 않습니다", "Con la pantalla apagada no se buscan fuentes de sonido",
        "Пока экран выключен, источники звука не ищутся", "Com a tela desligada, não se procuram fontes de som"),
    "gui.nooktech.monitor.visualizer.no_sources.detail": (
        "Set a jukebox or note block against the controller, or run Audio Cable from it to them.",
        "ジュークボックスか音符ブロックをコントローラーに隣接させるか、音声ケーブルでつないでください。",
        "请把唱片机或音符盒紧贴控制器放置，或用音频线缆把它们接到控制器上。",
        "請把唱片機或音階盒緊貼控制器放置，或用音訊纜線把它們接到控制器上。",
        "주크박스나 소리 블록을 컨트롤러에 붙여 놓거나 오디오 케이블로 이어 주세요.",
        "Pon un tocadiscos o un bloque musical junto al controlador, o tiende Cable de audio desde él hasta ellos.",
        "Поставьте проигрыватель или нотный блок вплотную к контроллеру либо протяните от него к ним аудиокабель.",
        "Coloque um toca-discos ou um bloco musical encostado ao controlador, ou leve Cabo de Áudio dele até eles."),
    "gui.nooktech.monitor.visualizer.sources.detail": (
        "The screen shows the nearest jukebox that is playing, with every joined note block over it.",
        "鳴っているジュークボックスのうちいちばん近い1台と、つないだ音符ブロックすべてを、重ねて映します。",
        "屏幕显示正在播放的唱片机中最近的一台，并把接上的所有音符盒叠加显示在上面。",
        "螢幕顯示正在播放的唱片機中最近的一台，並把接上的所有音階盒疊加顯示在上面。",
        "재생 중인 주크박스 가운데 가장 가까운 한 대와, 이어진 소리 블록 모두를 겹쳐서 비춥니다.",
        "Se muestra el tocadiscos más cercano que suene y, encima, todos los bloques musicales unidos.",
        "Экран показывает ближайший играющий проигрыватель, а поверх него — все подключённые нотные блоки.",
        "A tela mostra o toca-discos mais próximo que estiver tocando, com todos os blocos musicais ligados por cima."),
    # on the screen in the world, with nothing joined
    "gui.nooktech.monitor.screen.no_sources": (
        "Join a jukebox or note block to the controller", "コントローラーにジュークボックスか音符ブロックをつないでください",
        "请把唱片机或音符盒接到控制器上", "請把唱片機或音階盒接到控制器上", "컨트롤러에 주크박스나 소리 블록을 이어 주세요",
        "Une un tocadiscos o un bloque musical al controlador", "Подключите к контроллеру проигрыватель или нотный блок",
        "Ligue um toca-discos ou um bloco musical ao controlador"),
    "gui.nooktech.monitor.jade.sources": (
        "Sound: jukeboxes %s, note blocks %s", "音源：ジュークボックス %s、音符ブロック %s", "音源：唱片机 %s，音符盒 %s",
        "音源：唱片機 %s，音階盒 %s", "음원: 주크박스 %s, 소리 블록 %s", "Sonido: tocadiscos %s, bloques musicales %s",
        "Звук: проигрыватели — %s, нотные блоки — %s", "Som: toca-discos %s, blocos musicais %s"),
    "gui.nooktech.monitor.jade.no_sources": (
        "Sound: nothing joined", "音源：つながっていません", "音源：未连接", "音源：未連接", "음원: 이어지지 않음", "Sonido: nada unido",
        "Звук: ничего не подключено", "Som: nada ligado"),
    # ---- JEI
    "jei.nooktech.info.audio_cable": (
        "Joins a jukebox or note blocks to a Monitor Controller, whose Sound page shows what they play. A jukebox or note block set against the controller is joined without cable. The cable branches freely and reaches 64 blocks from the controller. With several jukeboxes playing, the screen shows the nearest; every joined note block shows. It carries no items and no power.",
        "ジュークボックスや音符ブロックをモニターコントローラーにつなぎます。コントローラーの「音」ページが、その音を映します。コントローラーに隣接させたジュークボックスや音符ブロックは、ケーブルなしでつながります。ケーブルは自由に分岐でき、コントローラーから64ブロックまで届きます。複数のジュークボックスが鳴っているときは、いちばん近い1台を映します。つないだ音符ブロックはすべて映ります。アイテムや電力は運びません。",
        "把唱片机或音符盒接到显示控制器上，控制器的“声音”页会显示它们播放的声音。紧贴控制器放置的唱片机或音符盒不用线缆也算接上。线缆可以随意分支，最远可达离控制器64格。多台唱片机同时播放时，屏幕显示最近的一台；接上的音符盒全部显示。它不传送物品，也不传送电力。",
        "把唱片機或音階盒接到顯示控制器上，控制器的「聲音」頁會顯示它們播放的聲音。緊貼控制器放置的唱片機或音階盒不用纜線也算接上。纜線可以隨意分支，最遠可達離控制器64格。多台唱片機同時播放時，螢幕顯示最近的一台；接上的音階盒全部顯示。它不傳送物品，也不傳送電力。",
        "주크박스나 소리 블록을 모니터 컨트롤러에 잇습니다. 컨트롤러의 '소리' 페이지가 그 소리를 비춥니다. 컨트롤러에 붙여 놓은 주크박스나 소리 블록은 케이블 없이도 이어집니다. 케이블은 자유롭게 갈라지며 컨트롤러에서 64블록까지 닿습니다. 주크박스 여러 대가 재생 중이면 가장 가까운 한 대를 비추고, 이어진 소리 블록은 모두 비춥니다. 아이템이나 전력은 나르지 않습니다.",
        "Une un tocadiscos o bloques musicales a un Controlador de monitor, cuya página Sonido muestra lo que suenan. Un tocadiscos o un bloque musical puesto junto al controlador queda unido sin cable. El cable se ramifica libremente y llega a 64 bloques del controlador. Si suenan varios tocadiscos, la pantalla muestra el más cercano; todos los bloques musicales unidos se muestran. No lleva objetos ni energía.",
        "Подключает проигрыватель или нотные блоки к контроллеру монитора: его страница «Звук» показывает то, что они играют. Проигрыватель или нотный блок, стоящий вплотную к контроллеру, подключён и без кабеля. Кабель свободно ветвится и тянется на 64 блока от контроллера. Если играет несколько проигрывателей, экран показывает ближайший; все подключённые нотные блоки показываются. Предметы и энергию он не передаёт.",
        "Liga um toca-discos ou blocos musicais a um Controlador de Monitor, cuja página Som mostra o que eles tocam. Um toca-discos ou um bloco musical encostado ao controlador fica ligado sem cabo. O cabo se ramifica livremente e alcança 64 blocos a partir do controlador. Com vários toca-discos tocando, a tela mostra o mais próximo; todos os blocos musicais ligados aparecem. Ele não leva itens nem energia."),
}
