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
        "ベルトコンベアのひと続きの長さです。",
        "一条传送带最长可以有多长。",
        "一條輸送帶最長可以有多長。",
        "컨베이어 벨트 한 줄의 최대 길이.",
        "Lo larga que puede ser una línea de cintas transportadoras.",
        "Какой длины может быть одна линия конвейерной ленты.",
        "O comprimento que uma linha de esteiras transportadoras pode ter.",
    ),
    "nooktech.configuration.longestRun": ("Longest Run", "ひと続きの最大", "一条的最大长度", "一條的最大長度", "한 줄의 최대 길이",
                                          "Línea más larga", "Самая длинная линия", "Linha mais longa"),
    "nooktech.configuration.longestRun.tooltip": (
        "The most belts in one run, those carrying into it counted. A longer run stands still. A longer limit asks more of the server.",
        "ひと続きのベルトの最大数（流れ込むベルトも数えます）。超えると動きません。長くするほどサーバーの負荷が増えます。",
        "一条传送带最多有几格（汇入的也算）。超过就不动。设得越长，服务器负担越大。",
        "一條輸送帶最多有幾格（匯入的也算）。超過就不動。設得越長，伺服器負擔越大。",
        "한 줄에 이을 수 있는 최대 벨트 수(흘러드는 벨트도 셉니다). 넘으면 움직이지 않습니다. 길게 할수록 서버 부담이 늘어납니다.",
        "Las cintas que caben como mucho en una línea, contando las que desembocan en ella. Una más larga no se mueve. Cuanto más alto el límite, más pide al servidor.",
        "Сколько лент самое большее в одной линии, считая впадающие в неё. Более длинная стоит. Чем выше предел, тем больше нагрузка на сервер.",
        "As esteiras que cabem no máximo em uma linha, contando as que desembocam nela. Uma mais longa não se move. Quanto maior o limite, mais pede do servidor.",
    ),
}
