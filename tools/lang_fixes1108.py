"""The texts of the 2026-11-08 play-test fixes, merged into tools/gen_lang.py's table as the other lang_*.py are: the
server's setting for how long a Conveyor Belt run may be (TecServerConfig#LONGEST_RUN, nooktech-server.toml's
conveyorBelt.longestRun).

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    "nooktech.configuration.conveyorBelts": ("Conveyor Belts", "ベルトコンベア", "传送带", "輸送帶", "컨베이어 벨트", "Cintas transportadoras",
                                             "Конвейерные ленты", "Esteiras Transportadoras"),
    "nooktech.configuration.conveyorBelts.tooltip": (
        "How long one Conveyor Belt run may be.",
        "ベルトコンベアのひと続きの長さ。",
        "一条传送带最长可以有多长。",
        "一條輸送帶最長可以有多長。",
        "컨베이어 벨트 한 줄의 최대 길이.",
        "Lo larga que puede ser una línea de cintas transportadoras.",
        "Какой длины может быть одна линия конвейерной ленты.",
        "O comprimento que uma linha de esteiras transportadoras pode ter.",
    ),
    "nooktech.configuration.longestRun": ("Longest run", "ひと続きの最大", "一条的最大长度", "一條的最大長度", "한 줄의 최대 길이",
                                          "Línea más larga", "Самая длинная линия", "Linha mais longa"),
    "nooktech.configuration.longestRun.tooltip": (
        "The belts one run holds at most - round its corners, with every belt carrying into it - for its Motors to turn; a longer one stands and says it is too long. 64 by default, up to 1,024. A longer run asks a little more of the server each tick, in step with its length, and runs only through loaded chunks (a Chunk Loader keeps a long line's chunks loaded).",
        "モーターで動かせるひと続き（角の先や横から流れ込むベルトも含む）のベルトの最大数。超えると止まり、長すぎると表示します。初期値は64、最大1,024。長いほどサーバーの負荷が長さに比例して少し増えます。読み込まれたチャンクの中だけで動くので、長い路線はチャンクローダーで読み込んだままにしてください。",
        "电动机能带动的一条传送带（包括转角之后和从侧面汇入的传送带）最多有几格。超过时会停下并显示太长。默认 64，最大 1,024。越长，服务器每刻的负担就按长度略微增加；只在已加载的区块中运转，长线路请用区块加载器保持加载。",
        "馬達能帶動的一條輸送帶（包括轉角之後和從側面匯入的輸送帶）最多有幾格。超過時會停下並顯示太長。預設 64，最大 1,024。越長，伺服器每刻的負擔就按長度略微增加；只在已載入的區塊中運轉，長路線請用區塊載入器保持載入。",
        "모터로 움직일 수 있는 한 줄(모퉁이 너머와 옆에서 흘러드는 벨트 포함)의 최대 벨트 수. 넘으면 멈추고 너무 길다고 알립니다. 기본값 64, 최대 1,024. 길수록 서버 부담이 길이에 비례해 조금 늘어납니다. 불러온 청크 안에서만 움직이므로 긴 노선은 청크 로더로 불러온 채 유지하세요.",
        "Las cintas que caben como mucho en una línea - con sus esquinas y las cintas que desembocan en ella - para que sus Motores la muevan; una más larga se para y avisa de que es demasiado larga. 64 por defecto, hasta 1024. Una línea más larga pide algo más al servidor cada tic, según su longitud, y solo funciona en chunks cargados (un Cargador de chunks mantiene cargados los de una línea larga).",
        "Сколько лент самое большее в одной линии — за поворотами и с лентами, что в неё впадают, — чтобы её крутили моторы; более длинная стоит и сообщает, что слишком длинна. По умолчанию 64, до 1024. Длинная линия чуть больше нагружает сервер каждый тик, соразмерно длине, и работает только в загруженных чанках (загрузчик чанков держит чанки длинной линии загруженными).",
        "As esteiras que cabem no máximo em uma linha - com suas curvas e as esteiras que desembocam nela - para que seus Motores a movam; uma mais longa para e avisa que é longa demais. 64 por padrão, até 1024. Uma linha mais longa pede um pouco mais do servidor a cada tick, conforme seu comprimento, e só funciona em chunks carregados (um Carregador de Chunks mantém carregados os de uma linha longa).",
    ),
}
