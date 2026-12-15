"""Texts for the user's answers to the r21 author points (2026-11-06), merged into tools/gen_lang.py's table.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    # the Centrifuge takes two Scrap a run (X09-1): one alone waits for its second
    "gui.nooktech.status.centrifuge.missing_ingredients.detail": (
        "Two Scrap a run: it waits for the second",
        "スクラップは2個で1回分です。2個目を待っています",
        "两个废金属为一次：正在等待第二个",
        "兩個廢金屬為一次：正在等待第二個",
        "고철은 2개가 한 번 분량입니다. 두 번째를 기다리는 중입니다",
        "Dos Chatarras por tanda: espera la segunda",
        "Два металлолома за раз: ждёт второй",
        "Duas Sucatas por vez: espera a segunda",
    ),
    # the Compressor holding Graphite or Hardened Steel without the speed gear its pressing asks for (a hand may put them in
    # at its screen without it, 2026-11-06): its status line, and on hover which gear (%s: the item; %s: the gear, or two)
    "gui.nooktech.status.compressor.needs_gear": ("Needs a better speed gear", "もっと上の加速ギアが必要です", "需要更好的加速齿轮",
                                                  "需要更好的加速齒輪", "더 좋은 가속 기어가 필요함", "Necesita un engranaje mejor",
                                                  "Нужна шестерня получше", "Precisa de uma engrenagem melhor"),
    "gui.nooktech.status.compressor.needs_gear.detail": (
        "%s is pressed only with a %s fitted",
        "%sは%sを付けたときだけ圧縮できます",
        "%s只有装上%s时才能压缩",
        "%s只有裝上%s時才能壓縮",
        "%s은(는) %s을(를) 끼웠을 때만 압축됩니다",
        "%s solo se prensa con este engranaje puesto: %s",
        "%s прессуется только с такой шестернёй: %s",
        "%s só é prensado com esta engrenagem instalada: %s",
    ),
    "gui.nooktech.status.compressor.gear_either": ("%s or %s", "%sか%s", "%s或%s", "%s或%s", "%s 또는 %s", "%s o %s", "%s или %s", "%s ou %s"),
    # a running gondola's chain rattle (D13-10: it creaked every few seconds as it ran; it creaks only as one boards)
    "subtitles.nooktech.entity.gondola.rattle": ("Gondola rattles", "ゴンドラがカタカタ鳴る", "吊斗：咔嗒作响", "吊斗咔嗒作響",
                                                 "곤돌라가 덜컹거림", "Góndola traquetea", "Гондола позвякивает", "Gôndola chacoalha"),
    # the server operator's command (D12-4): what keeps chunks loaded, and freeing a Chunk Loader's or a Quarry's
    "commands.nooktech.chunks.header": ("Kept loaded by Nook Technology (%s):", "Nook Technology が読み込んでいるもの（%s件）：",
                                        "Nook Technology 保持加载的区块（%s 处）：", "Nook Technology 保持載入的區塊（%s 處）：",
                                        "Nook Technology가 불러온 것(%s개):", "Mantenido cargado por Nook Technology (%s):",
                                        "Держит загруженным Nook Technology (%s):", "Mantido carregado pelo Nook Technology (%s):"),
    "commands.nooktech.chunks.none": ("Nothing of Nook Technology keeps chunks loaded", "Nook Technology でチャンクを読み込んでいるものはありません",
                                      "Nook Technology 没有保持加载任何区块", "Nook Technology 沒有保持載入任何區塊",
                                      "Nook Technology가 불러온 청크는 없습니다", "Nada de Nook Technology mantiene chunks cargados",
                                      "Nook Technology не держит загруженных чанков", "Nada do Nook Technology mantém chunks carregados"),
    "commands.nooktech.chunks.loader": ("Chunk Loader, %s %s, owner %s: %s chunks", "チャンクローダー（%s %s、所有者 %s）：%s チャンク",
                                        "区块加载器，%s %s，主人 %s：%s 个区块", "區塊載入器，%s %s，主人 %s：%s 個區塊",
                                        "청크 로더, %s %s, 주인 %s: 청크 %s개", "Cargador de chunks, %s %s, dueño %s: %s chunks",
                                        "Загрузчик чанков, %s %s, владелец %s: чанков — %s", "Carregador de Chunks, %s %s, dono %s: %s chunks"),
    "commands.nooktech.chunks.quarry": ("Quarry, %s %s, owner %s: %s chunks", "クァーリー（%s %s、所有者 %s）：%s チャンク",
                                        "采石机，%s %s，主人 %s：%s 个区块", "採石機，%s %s，主人 %s：%s 個區塊",
                                        "채석기, %s %s, 주인 %s: 청크 %s개", "Cantera, %s %s, dueño %s: %s chunks",
                                        "Карьер, %s %s, владелец %s: чанков — %s", "Pedreira, %s %s, dono %s: %s chunks"),
    "commands.nooktech.chunks.ropeway": ("Ropeway line from the station at %s %s: %s chunks, while its gondolas run",
                                         "ロープウェイの路線（%s %s の駅から）：%s チャンク（ゴンドラが走っている間だけ）",
                                         "索道线路（从 %s %s 的站）：%s 个区块，仅在缆车运行时",
                                         "索道線路（從 %s %s 的站）：%s 個區塊，僅在纜車運行時",
                                         "로프웨이 노선(%s %s의 역에서): 청크 %s개, 곤돌라가 달리는 동안만",
                                         "Línea de teleférico desde la estación en %s %s: %s chunks, mientras corren sus góndolas",
                                         "Линия канатной дороги от станции %s %s: чанков — %s, пока ходят её гондолы",
                                         "Linha de teleférico da estação em %s %s: %s chunks, enquanto suas gôndolas andam"),
    "commands.nooktech.chunks.released_loader": (
        "The Chunk Loader at %s lets its chunks go: it keeps none until a player chooses them on its screen again",
        "%s のチャンクローダーはチャンクを手放しました。プレイヤーが画面でチャンクを選び直すまで何も読み込みません",
        "%s 的区块加载器已放开其区块：在玩家于界面上重新选择区块之前，它不保持任何区块",
        "%s 的區塊載入器已放開其區塊：在玩家於介面上重新選擇區塊之前，它不保持任何區塊",
        "%s의 청크 로더가 청크를 놓았습니다. 플레이어가 화면에서 청크를 다시 고를 때까지 아무것도 불러오지 않습니다",
        "El Cargador de chunks en %s suelta sus chunks: no mantiene ninguno hasta que un jugador los vuelva a elegir en su pantalla",
        "Загрузчик чанков в %s отпустил свои чанки: он не держит ни одного, пока игрок снова не выберет их на его экране",
        "O Carregador de Chunks em %s soltou seus chunks: não mantém nenhum até que um jogador os escolha de novo na tela dele",
    ),
    "commands.nooktech.chunks.released_quarry": ("The Quarry at %s is stopped and lets its chunks go", "%s のクァーリーを止め、チャンクを手放させました",
                                                 "%s 的采石机已停止并放开其区块", "%s 的採石機已停止並放開其區塊",
                                                 "%s의 채석기를 멈추고 청크를 놓게 했습니다", "La Cantera en %s se detiene y suelta sus chunks",
                                                 "Карьер в %s остановлен и отпустил свои чанки", "A Pedreira em %s parou e soltou seus chunks"),
    "commands.nooktech.chunks.not_here": ("No Chunk Loader or Quarry at %s", "%s にチャンクローダーもクァーリーもありません",
                                          "%s 没有区块加载器或采石机", "%s 沒有區塊載入器或採石機",
                                          "%s에 청크 로더도 채석기도 없습니다", "No hay Cargador de chunks ni Cantera en %s",
                                          "В %s нет ни загрузчика чанков, ни карьера", "Não há Carregador de Chunks nem Pedreira em %s"),
}

# a running gondola's hanger: a chain's light rattle, low (the creak, an iron door's, kept for one boarding)
SOUNDS = {
    "entity.gondola.rattle": [("minecraft:block.chain.step", 0.45, 0.85)],
}
