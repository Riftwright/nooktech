"""The storage, tank and automation texts added in the 0.2.0 polish - kept beside gen_lang.py's own and merged into its
table (its merge_extra_lang): each key with its eight, en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br."""

T = {
    # JEI's + on the Storage Terminal, an ingredient there only in locked containers (compat.jei.StorageTransfer): told
    # apart from one that is not there at all, so the player knows to unlock rather than to fetch
    "gui.nooktech.storage.jei.locked": ("Only in locked containers", "ロック中のコンテナにしかありません", "只在锁定的容器里",
                                        "只在鎖定的容器裡", "잠긴 컨테이너에만 있습니다", "Solo en contenedores bloqueados",
                                        "Только в запертых хранилищах", "Só em recipientes trancados"),
    # an item's tooltip in the terminal's list, under how many are stored: which containers hold it, their tiles edged
    # in brass meanwhile (client.storage.StorageScreen) - more than one by how many, one by its name and place
    "gui.nooktech.storage.item.in": ("In %s containers", "%s個のコンテナに保管", "在 %s 个容器里", "在 %s 個容器裡",
                                     "컨테이너 %s개에 있음", "En %s contenedores", "В хранилищах: %s", "Em %s recipientes"),
    "gui.nooktech.storage.item.in_one": ("In %s at %s, %s, %s", "%s（%s, %s, %s）に保管", "在 %s（%s, %s, %s）里",
                                         "在 %s（%s, %s, %s）裡", "%s(%s, %s, %s)에 있음", "En %s (%s, %s, %s)",
                                         "В хранилище: %s (%s, %s, %s)", "Em %s (%s, %s, %s)"),
}
