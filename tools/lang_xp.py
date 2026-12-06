"""The Large Experience Tank's texts, merged into tools/gen_lang.py's table.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. Nookworks' things by its own names in each
language (gen_lang's check_names): its Experience Tank 経験値タンク, 经验储罐, 經驗儲罐, 경험치 탱크, Tanque de experiencia,
Бак опыта, Tanque de Experiência.
"""

T = {
    "block.nooktech.large_experience_tank": ("Large Experience Tank", "大型経験値タンク", "大型经验储罐", "大型經驗儲罐", "대형 경험치 탱크",
                                             "Tanque de experiencia grande", "Большой бак опыта", "Tanque de Experiência Grande"),
    # Jade: one tank, or a column of them, as one (args: tanks, amount, capacity, points)
    "gui.nooktech.large_experience_tank": ("Holds %2$s / %3$s mB (%4$s points)", "%2$s / %3$s mB（%4$s ポイント）",
                                           "%2$s / %3$s mB（%4$s 点）", "%2$s / %3$s mB（%4$s 點）", "%2$s / %3$s mB (%4$s 포인트)",
                                           "Contiene %2$s / %3$s mB (%4$s puntos)", "Внутри %2$s / %3$s mB (очков опыта: %4$s)",
                                           "Contém %2$s / %3$s mB (%4$s pontos)"),
    "gui.nooktech.large_experience_tank.empty": ("Empty (holds %2$s mB)", "空（容量 %2$s mB）", "空（容量 %2$s mB）", "空（容量 %2$s mB）",
                                                 "비어 있음 (용량 %2$s mB)", "Vacío (caben %2$s mB)", "Пуст (вмещает %2$s mB)",
                                                 "Vazio (cabem %2$s mB)"),
    "gui.nooktech.large_experience_tank.column": ("%s tanks stacked: %s / %s mB (%s points)", "%s段：%s / %s mB（%s ポイント）",
                                                  "%s 段：%s / %s mB（%s 点）", "%s 段：%s / %s mB（%s 點）", "%s단: %s / %s mB (%s 포인트)",
                                                  "%s tanques apilados: %s / %s mB (%s puntos)", "Баков в столбе: %s; %s / %s mB (очков опыта: %s)",
                                                  "%s tanques empilhados: %s / %s mB (%s pontos)"),
    "gui.nooktech.large_experience_tank.column.empty": ("%s tanks stacked: empty (holds %s mB)", "%s段：空（容量 %s mB）",
                                                        "%s 段：空（容量 %s mB）", "%s 段：空（容量 %s mB）", "%s단: 비어 있음 (용량 %s mB)",
                                                        "%s tanques apilados: vacíos (caben %s mB)", "Баков в столбе: %s; пусто (вмещает %s mB)",
                                                        "%s tanques empilhados: vazios (cabem %s mB)"),
    # a bucket or a bottle refused: Nookworks' own words for its tank, the column's figures
    "message.nooktech.large_experience_tank.too_little": ("Not enough in the tank for that (%s / %s mB)", "タンクの中身が足りません（%s / %s mB）",
                                                          "储罐里的量不够（%s / %s mB）", "儲罐裡的量不夠（%s / %s mB）",
                                                          "탱크에 든 양이 부족합니다 (%s / %s mB)", "No hay suficiente en el tanque para eso (%s / %s mB)",
                                                          "В баке для этого мало опыта (%s / %s mB)", "Não há o bastante no tanque para isso (%s / %s mB)"),
    "message.nooktech.large_experience_tank.no_room": ("No room in the tank for that (%s / %s mB)", "タンクに入りきりません（%s / %s mB）",
                                                       "储罐里放不下（%s / %s mB）", "儲罐裡放不下（%s / %s mB）",
                                                       "탱크에 들어갈 공간이 없습니다 (%s / %s mB)", "No cabe eso en el tanque (%s / %s mB)",
                                                       "В баке нет для этого места (%s / %s mB)", "Não há espaço no tanque para isso (%s / %s mB)"),
    # its item: what it still holds, and that a tank broken keeps it
    "tooltip.nooktech.large_experience_tank.empty": ("Empty (holds %s mB)", "空（容量 %s mB）", "空（容量 %s mB）", "空（容量 %s mB）",
                                                     "비어 있음 (용량 %s mB)", "Vacío (caben %s mB)", "Пуст (вмещает %s mB)", "Vazio (cabem %s mB)"),
    "tooltip.nooktech.large_experience_tank.holds": ("Holds %s / %s mB of liquid experience (%s points)", "液体経験値 %s / %s mB（%s ポイント）",
                                                     "液态经验 %s / %s mB（%s 点）", "液態經驗 %s / %s mB（%s 點）",
                                                     "액체 경험치 %s / %s mB (%s 포인트)", "Contiene %s / %s mB de experiencia líquida (%s puntos)",
                                                     "Жидкого опыта %s / %s mB (очков опыта: %s)", "Contém %s / %s mB de experiência líquida (%s pontos)"),
    "tooltip.nooktech.large_experience_tank.keeps": ("Keeps what it holds when broken", "壊しても中身はそのまま", "破坏后内容物会保留",
                                                     "破壞後內容物會保留", "부숴도 내용물이 남습니다", "Conserva su contenido al romperlo",
                                                     "Сохраняет содержимое, если его сломать", "Mantém o conteúdo ao ser quebrado"),
    "jei.nooktech.info.large_experience_tank": (
        "A steel tank of liquid experience, 256,000 mB - sixteen of Nookworks' Experience Tanks in one block. Pipes, buckets and bottles fill and draw it as they do Nookworks' tank. Large Experience Tanks set one on another, up to sixteen, are one tank: filled from the bottom up, drawn from the top down, read whole by a comparator. Broken, each keeps what it holds. It has no tap: an Experience Tank fed from it by a pipe pours the orbs out.",
        "鋼鉄でできた液体経験値のタンクです。容量は 256,000 mB で、Nookworks の経験値タンク16個分を1ブロックに収めます。パイプ・バケツ・瓶で、Nookworks のタンクと同じように出し入れできます。縦に積んだ大型経験値タンク（16段まで）はひとつのタンクになり、下から順に満たして上から順に抜き出し、コンパレーターは全体の量を読みます。壊してもそれぞれ中身はそのまま。蛇口はないので、オーブとして取り出すときはパイプでつないだ経験値タンクから出します。",
        "钢制的液态经验储罐，容量 256,000 mB——相当于 16 个 Nookworks 的经验储罐装进一个方块。管道、桶和瓶都能像对 Nookworks 的储罐那样装入和取出。大型经验储罐上下叠放（最多 16 段）就成为一个储罐：从下往上装满，从上往下取出，比较器读取总量。破坏后各自保留内容物。它没有龙头：要以经验球取出，就从用管道连接的经验储罐放出。",
        "鋼製的液態經驗儲罐，容量 256,000 mB——相當於 16 個 Nookworks 的經驗儲罐裝進一個方塊。管道、桶和瓶都能像對 Nookworks 的儲罐那樣裝入和取出。大型經驗儲罐上下疊放（最多 16 段）就成為一個儲罐：從下往上裝滿，從上往下取出，比較器讀取總量。破壞後各自保留內容物。它沒有龍頭：要以經驗球取出，就從用管道連接的經驗儲罐放出。",
        "강철로 된 액체 경험치 탱크로, 용량은 256,000 mB - Nookworks의 경험치 탱크 16개를 한 블록에 담습니다. 파이프, 양동이, 병으로 Nookworks의 탱크처럼 넣고 뺄 수 있습니다. 대형 경험치 탱크를 위아래로 쌓으면(16단까지) 하나의 탱크가 되어, 아래부터 채우고 위부터 빼내며 비교기는 전체 양을 읽습니다. 부숴도 각자 내용물이 남습니다. 꼭지가 없으니 구슬로 꺼낼 때는 파이프로 이은 경험치 탱크에서 꺼냅니다.",
        "Un tanque de acero para experiencia líquida, 256.000 mB: dieciséis Tanques de experiencia de Nookworks en un bloque. Las tuberías, los cubos y los frascos lo llenan y lo vacían como al tanque de Nookworks. Los Tanques de experiencia grandes puestos uno sobre otro, hasta dieciséis, son un solo tanque: se llenan de abajo arriba, se vacían de arriba abajo y un comparador lee el total. Al romperlo, cada uno conserva su contenido. No tiene grifo: un Tanque de experiencia alimentado desde él por una tubería vierte los orbes.",
        "Стальной бак жидкого опыта на 256 000 mB — шестнадцать баков опыта Nookworks в одном блоке. Трубы, вёдра и бутылочки наполняют и опорожняют его, как бак Nookworks. Большие баки опыта, поставленные друг на друга (до шестнадцати), — один бак: наполняется снизу вверх, опорожняется сверху вниз, компаратор читает весь объём. Сломанный, каждый сохраняет своё содержимое. Крана нет: сферы выливает бак опыта, питаемый от него по трубе.",
        "Um tanque de aço para experiência líquida, 256.000 mB: dezesseis Tanques de Experiência do Nookworks em um bloco. Canos, baldes e frascos o enchem e esvaziam como ao tanque do Nookworks. Tanques de Experiência Grandes empilhados, até dezesseis, são um só tanque: enchem de baixo para cima, esvaziam de cima para baixo e um comparador lê o total. Quebrado, cada um mantém seu conteúdo. Não tem torneira: um Tanque de Experiência alimentado por ele com um cano derrama os orbes.",
    ),
}
