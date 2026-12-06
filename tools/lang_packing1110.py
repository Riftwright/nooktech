"""The texts of packing (dev.nooktech.packing; the user, 2026-11-10, DECISIONS "Baler packing: the spec"), merged into
tools/gen_lang.py's table as the other lang_*.py are: the Packing Wrap that packs a Nookworks Storage Barrel whole, the
Packed Storage Barrel it makes, and the Cargo Bales a Ropeway Station makes with a Nookworks Baler beside it - their
names, tooltips, hints and JEI pages, what the wrap says when it may not pack, the station's Jade lines, and the part's
setting. Nookworks calls its scrap bale a ベール (スクラップベール), so the cargo's is a 貨物ベール.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    # ---- names
    "item.nooktech.packing_wrap": ("Packing Wrap", "梱包材", "打包材料", "打包材料", "포장재", "Material de embalaje",
                                   "Упаковочный материал", "Material de Embalagem"),
    "item.nooktech.packed_storage_barrel": ("Packed Storage Barrel", "梱包された大容量樽", "打包好的大容量桶", "打包好的大容量桶",
                                            "포장된 저장통", "Barril embalado", "Бочка в упаковке", "Barril Embalado"),
    # named after the barrel in it: "Packed Iron Storage Barrel"
    "block.nooktech.packed_storage_barrel": ("Packed Storage Barrel", "梱包された大容量樽", "打包好的大容量桶", "打包好的大容量桶",
                                             "포장된 저장통", "Barril embalado", "Бочка в упаковке", "Barril Embalado"),
    "item.nooktech.packed_storage_barrel.of": ("Packed %s", "梱包された%s", "打包好的%s", "打包好的%s", "포장된 %s", "%s embalado",
                                               "%s в упаковке", "%s Embalado"),
    "item.nooktech.bale": ("Cargo Bale", "貨物ベール", "货物捆", "貨物捆", "화물 뭉치", "Bala de carga", "Грузовой тюк", "Fardo de Carga"),
    # named after what is in it: "Cargo Bale (Cobblestone)"
    "item.nooktech.bale.of": ("Cargo Bale (%s)", "貨物ベール（%s）", "货物捆（%s）", "貨物捆（%s）", "화물 뭉치 (%s)", "Bala de carga (%s)",
                              "Грузовой тюк (%s)", "Fardo de Carga (%s)"),

    # ---- tooltips
    "tooltip.nooktech.packed_storage_barrel.unpack": (
        "Set it down, then use it with an empty hand to unpack it", "置いてから素手で使うと、梱包がほどけて樽が出てきます",
        "放下后空手使用，即可拆开包装取出木桶", "放下後空手使用，即可拆開包裝取出木桶", "내려놓은 뒤 빈손으로 사용하면 포장이 풀리고 통이 나옵니다",
        "Colócalo y úsalo con la mano vacía para desembalarlo", "Поставьте и используйте пустой рукой, чтобы распаковать",
        "Coloque-o e use-o de mão vazia para desembalá-lo"),
    # what it holds most of, under Nookworks' own line for a barrel item's contents: "Cobblestone × 101,000"
    "tooltip.nooktech.packed_storage_barrel.line": ("%s × %s", "%s × %s", "%s × %s", "%s × %s", "%s × %s", "%s × %s", "%s × %s", "%s × %s"),
    "tooltip.nooktech.packed_storage_barrel.more": (
        "and %s more kinds", "ほか%s種類", "另有 %s 种", "另有 %s 種", "외 %s종", "y %s tipos más", "и ещё видов: %s", "e mais %s tipos"),
    "tooltip.nooktech.packed_storage_barrel.empty": (
        "Made by using a Packing Wrap on a Storage Barrel", "大容量樽に梱包材を使うとできます", "对大容量桶使用打包材料即可得到",
        "對大容量桶使用打包材料即可得到", "저장통에 포장재를 사용하면 만들어집니다", "Se obtiene usando material de embalaje en un barril",
        "Получается, если использовать упаковочный материал на бочке", "Obtido usando Material de Embalagem em um barril"),
    # what it holds: "Cobblestone × 512 (8 stacks)"
    "tooltip.nooktech.bale.holds": (
        "%s × %s (%s stacks)", "%s × %s（%sスタック）", "%s × %s（%s 组）", "%s × %s（%s 組）", "%s × %s (%s묶음)", "%s × %s (%s pilas)",
        "%s × %s (стопок: %s)", "%s × %s (%s pilhas)"),
    "tooltip.nooktech.bale.open": (
        "Use to open it", "使うとほどけます", "使用即可拆开", "使用即可拆開", "사용하면 풀립니다", "Úsala para abrirla", "Используйте, чтобы развязать",
        "Use-o para abri-lo"),
    "tooltip.nooktech.bale.empty": (
        "Baled by a Ropeway Station with a Baler beside it", "ベーラーを隣に置いたロープウェイ駅がまとめます", "由旁边放着打包机的索道站打包",
        "由旁邊放著打包機的索道站打包", "옆에 베일러를 둔 로프웨이 역이 묶습니다", "La hace una estación de teleférico con una empacadora al lado",
        "Делает станция канатной дороги с пакетировочным прессом рядом", "Feito por uma Estação de Teleférico com uma Enfardadeira ao lado"),

    # ---- hints
    # packed where it stands, then broken to carry (the user, 2026-11-12)
    "tooltip.nooktech.hint.packing_wrap": (
        "Use on a Storage Barrel to pack it where it stands, everything in it; break the packing to carry it",
        "大容量樽に使うと、中身ごとその場で梱包します。壊すと持ち運べます",
        "对大容量桶使用，可连同里面的一切就地打包；打掉即可带走",
        "對大容量桶使用，可連同裡面的一切就地打包；打掉即可帶走",
        "저장통에 사용하면 내용물째 그 자리에서 포장합니다. 부수면 들고 다닐 수 있습니다",
        "Úsalo en un barril para embalarlo donde está, con todo su contenido; rómpelo para llevártelo",
        "Используйте на бочке, чтобы упаковать её на месте со всем содержимым; сломайте упаковку, чтобы унести",
        "Use em um barril para embalá-lo onde está, com tudo o que tem dentro; quebre-o para levá-lo"),

    # ---- what the wrap says when it may not pack
    "message.nooktech.packing.only_barrels": (
        "Only a Storage Barrel can be packed", "梱包できるのは大容量樽だけです", "只能打包大容量桶", "只能打包大容量桶",
        "포장할 수 있는 것은 저장통뿐입니다", "Solo se pueden embalar barriles", "Упаковать можно только бочку",
        "Só é possível embalar barris"),
    "message.nooktech.packing.too_much": (
        "Too many different things are kept in it to pack it", "中身の種類が多すぎて梱包できません", "里面的东西种类太多，无法打包",
        "裡面的東西種類太多，無法打包", "내용물의 종류가 너무 많아 포장할 수 없습니다", "Guarda demasiadas cosas distintas para embalarlo",
        "В ней слишком много разных вещей, чтобы её упаковать", "Há coisas diferentes demais nele para embalá-lo"),
    "message.nooktech.packing.not_yours": (
        "It isn't yours to pack", "あなたが梱包してよい樽ではありません", "这不是你能打包的", "這不是你能打包的",
        "당신이 포장할 수 있는 통이 아닙니다", "No es tuyo para embalarlo", "Это не ваше, упаковать нельзя", "Não é seu para embalar"),
    # a packed barrel in a claim that lets its user use it, not break it (r1 T1-CMP-003)
    "message.nooktech.packing.not_yours_to_open": (
        "It isn't yours to unpack", "あなたが開けてよい梱包ではありません", "这不是你能拆开的包装", "這不是你能拆開的包裝",
        "당신이 풀 수 있는 포장이 아닙니다", "No es tuyo para desembalarlo", "Это не ваше, распаковать нельзя", "Não é seu para desembalar"),
    # a creative player with no free slot: a bale's contents (r1 T1-CMP-001; the wrap's packed barrel too until it packed in
    # place, 2026-11-12)
    "message.nooktech.packing.no_room": (
        "No free slot in your inventory", "インベントリに空きがありません", "物品栏没有空位", "物品欄沒有空位", "보관함에 빈칸이 없습니다",
        "No tienes ningún hueco libre en el inventario", "В инвентаре нет свободной ячейки", "Não há espaço livre no inventário"),

    # ---- the station's Jade lines with a Baler beside it: lang_baler1114.py (the Baler a machine, 2026-11-14)

    # ---- JEI
    "jei.nooktech.info.packing_wrap": (
        'Kraft paper and steel strapping, for shipping a Nookworks Storage Barrel whole. Use it on a Storage Barrel: the barrel - everything in it, its name and its tier - is packed where it stands into a Packed Storage Barrel, facing you, and the wrap is used up. Break it - quickly, with an axe - and it is one item to carry. A packed barrel takes one slot, goes into no barrel, crate, shulker box or bundle, never despawns, and fire, lava and explosions leave it be. Set down, by hand or from a Block Placer, it stands packed, facing whoever set it; use it with an empty hand and the packing comes off, the barrel standing there turned the same way, and the wrap is gone. Left packed, it breaks quickly back into the packed item - an explosion too - and no piston moves it. Only Storage Barrels can be packed, and none on land claimed by someone else.',
        'クラフト紙と鋼のバンドで、Nookworks の大容量樽を丸ごと運ぶためのものです。大容量樽に使うと、樽が中身・名前・ランクごとその場で「梱包された大容量樽」になり（荷札があなたの方を向きます）、梱包材は使い切られます。壊すと（斧なら速く壊せます）1つのアイテムになり、持ち運べます。梱包された樽は1マスに1個で、樽・木箱・シュルカーボックス・バンドルには入らず、地面に落ちても消えず、炎や溶岩、爆発でも無くなりません。手やブロック設置機で置くと梱包のまま置かれ、置いた人の方を向きます。素手で使うと梱包がほどけ、同じ向きで樽が出てきます。梱包材は残りません。開けずに壊すと、すぐに梱包されたアイテムに戻ります（爆発でも同じ）。ピストンでは動きません。梱包できるのは大容量樽だけで、ほかの人の保護された土地の樽は梱包できません。',
        '牛皮纸和钢带，用来整个运送 Nookworks 的大容量桶。对大容量桶使用，桶会连同其中的一切、名称和等级，就地打包成“打包好的大容量桶”，朝向你，打包材料随之用掉。把它打掉（用斧头很快），就成了一个可以带走的物品。打包好的桶一格只放一个，放不进木桶、木箱、潜影盒或收纳袋，掉在地上不会消失，火、岩浆和爆炸都伤不了它。用手或方块放置机放下时，它保持打包状态，朝向放置者；空手使用即可拆开包装，木桶以同样的朝向出现，打包材料不会留下。不拆开就打掉，它会立刻变回打包好的物品（爆炸也一样），活塞推不动它。只能打包大容量桶，他人领地里的桶不能打包。',
        '牛皮紙和鋼帶，用來整個運送 Nookworks 的大容量桶。對大容量桶使用，桶會連同其中的一切、名稱和等級，就地打包成「打包好的大容量桶」，朝向你，打包材料隨之用掉。把它打掉（用斧頭很快），就成了一個可以帶走的物品。打包好的桶一格只放一個，放不進木桶、木箱、界伏盒或束口袋，掉在地上不會消失，火、熔岩和爆炸都傷不了它。用手或方塊放置機放下時，它保持打包狀態，朝向放置者；空手使用即可拆開包裝，木桶以同樣的朝向出現，打包材料不會留下。不拆開就打掉，它會立刻變回打包好的物品（爆炸也一樣），活塞推不動它。只能打包大容量桶，他人領地裡的桶不能打包。',
        "크라프트지와 강철 밴드로, Nookworks의 저장통을 통째로 옮기기 위한 것입니다. 저장통에 사용하면 통이 내용물·이름·등급째로 그 자리에서 '포장된 저장통'이 되어 당신 쪽을 보고, 포장재는 다 쓰입니다. 부수면(도끼로 빨리 부술 수 있습니다) 들고 다닐 수 있는 아이템 하나가 됩니다. 포장된 통은 한 칸에 하나이며, 통·궤짝·셜커 상자·꾸러미에 들어가지 않고, 땅에 떨어져도 사라지지 않으며, 불이나 용암, 폭발에도 없어지지 않습니다. 손이나 블록 설치기로 놓으면 포장된 채로 놓이고 놓은 사람 쪽을 봅니다. 빈손으로 사용하면 포장이 풀리고 같은 방향으로 통이 나옵니다. 포장재는 남지 않습니다. 풀지 않고 부수면 바로 포장된 아이템으로 돌아오며(폭발도 마찬가지), 피스톤으로는 움직이지 않습니다. 포장할 수 있는 것은 저장통뿐이며, 다른 사람의 보호 구역에 있는 통은 포장할 수 없습니다.",
        'Papel kraft y fleje de acero, para enviar entero un barril de Nookworks. Úsalo en un barril: el barril, con todo su contenido, su nombre y su nivel, queda embalado donde está como un Barril embalado, mirando hacia ti, y el material se gasta. Rómpelo (con un hacha, enseguida) y es un solo objeto para llevar. Un barril embalado ocupa una casilla, no entra en ningún barril, cajón, caja de shulker ni saco, nunca desaparece, y el fuego, la lava y las explosiones no le hacen nada. Colocado a mano o con una colocadora de bloques, queda embalado, mirando hacia quien lo colocó; úsalo con la mano vacía y el embalaje se quita: el barril queda ahí, mirando igual, y el material no queda. Sin abrir, se rompe enseguida y vuelve a ser el Barril embalado (también con una explosión), y ningún pistón lo mueve. Solo se pueden embalar barriles, y ninguno en terreno reclamado por otro.',
        'Крафт-бумага и стальная лента, чтобы перевозить бочку Nookworks целиком. Используйте его на бочке: она со всем содержимым, именем и уровнем упаковывается прямо на месте в «Бочку в упаковке», повёрнутую к вам, а материал расходуется. Сломайте её (топором - быстро), и это один предмет, который можно унести. Упакованная бочка занимает одну ячейку, не кладётся ни в бочку, ни в ящик, ни в шалкеровый ящик, ни в мешок, никогда не исчезает, и ей не страшны огонь, лава и взрывы. Поставленная рукой или установщиком блоков, она стоит в упаковке, повёрнутая к тому, кто её поставил; используйте её пустой рукой - упаковка снимается, и на месте стоит бочка, повёрнутая так же; материала не остаётся. Нераспакованная, она быстро ломается обратно в упакованный предмет (и при взрыве тоже), а поршни её не двигают. Упаковать можно только бочки, и не на чужой защищённой земле.',
        'Papel kraft e fita de aço, para enviar um barril do Nookworks inteiro. Use-o em um barril: o barril, com tudo o que tem dentro, seu nome e seu nível, é embalado onde está como um Barril Embalado, virado para você, e o material se gasta. Quebre-o (com um machado, rápido) e é um só item para levar. Um barril embalado ocupa um espaço, não entra em nenhum barril, caixote, caixa de shulker ou saco, nunca some, e fogo, lava e explosões não o afetam. Colocado à mão ou com um Colocador de Blocos, fica embalado, virado para quem o colocou; use-o de mão vazia e a embalagem sai: o barril fica ali, virado do mesmo jeito, e o material não fica. Sem abrir, ele se quebra rápido de volta no Barril Embalado (numa explosão também), e nenhum pistão o move. Só é possível embalar barris, e nenhum em terra protegida por outra pessoa.'),

    # ---- the setting
    "nooktech.configuration.packing": ("Packing", "梱包", "打包", "打包", "포장", "Embalaje", "Упаковка", "Embalagem"),
    "nooktech.configuration.packing.tooltip": (
        "Packing: the Packing Wrap that packs a Nookworks Storage Barrel whole, everything in it, into one item, and Cargo Bales a Ropeway Station makes of its cargo with a Nookworks Baler beside it.",
        "梱包。Nookworks の大容量樽を中身ごと1つのアイテムにする梱包材と、Nookworks のベーラーを隣に置いたロープウェイ駅が積み荷をまとめる貨物ベール。",
        "打包：把 Nookworks 的大容量桶连同里面的一切打包成一个物品的打包材料，以及旁边放着 Nookworks 打包机的索道站把货物打成的货物捆。",
        "打包：把 Nookworks 的大容量桶連同裡面的一切打包成一個物品的打包材料，以及旁邊放著 Nookworks 打包機的索道站把貨物打成的貨物捆。",
        "포장. Nookworks의 저장통을 내용물째 아이템 하나로 만드는 포장재와, 옆에 Nookworks의 베일러를 둔 로프웨이 역이 짐을 묶는 화물 뭉치.",
        "Embalaje: el material de embalaje que embala un barril de Nookworks entero, con todo su contenido, en un solo objeto, y las balas de carga que hace con su carga una estación de teleférico con una empacadora de Nookworks al lado.",
        "Упаковка: упаковочный материал, который упаковывает бочку Nookworks целиком, со всем содержимым, в один предмет, и грузовые тюки, которые станция канатной дороги с пакетировочным прессом Nookworks рядом делает из своего груза.",
        "Embalagem: o Material de Embalagem que embala um barril do Nookworks inteiro, com tudo o que tem dentro, em um só item, e os Fardos de Carga que uma Estação de Teleférico com uma Enfardadeira do Nookworks ao lado faz com sua carga."),
}
