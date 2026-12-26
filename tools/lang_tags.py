"""The names of the tags the add-on's pack carries (the user, 2026-12-25: 「いいよ。」 to naming them in the eight
languages), merged into tools/gen_lang.py's table as the other lang_*.py are. The key is NeoForge's for a tag
(Tags#getTagTranslationKey: tag.item.<namespace>.<path, its slashes dots>; tag.block..., tag.fluid...). JEI names a
tag by it - the pages of an item's, a block's and a liquid's tags among its uses ("Item Tags", "Block Tags", "Fluid
Tags"), and the line under a recipe slot that takes a tag of more than one thing - and Nookworks' Precision Sorter
lists a sample's item tags by it; a tag without one is shown by its id ("#c:benzene"), or in the sorter by what is
in it.

Named here: the tags of the common namespace that are the add-on's to name - NeoForge's own ("Ingots", "Dusts",
"Buckets", "Storage Blocks") have their names from NeoForge, the item tags' in the eight languages from Nookworks -
and the add-on's own two item tags. The item tags in the forms Nookworks' texts give NeoForge's ("Iron Ingots"
鉄インゴット, "Iron Storage Blocks" 鉄ブロック, "Water Buckets" 水入りバケツ, "Lingotes de hierro", "Железные слитки", "Вёдра
воды"), the things by the add-on's own names of them - where the two part, the thing's own name in that language
comes before the form (02_Nookworks' word, 2026-12-25: its dusts are the items' names as they stand); a block tag
as its item tag, NeoForge's way; a fluid tag by the liquid's own name, NeoForge's way ("Water"). The word that tells
a line from its neighbours comes first and a line is short - the sorter's list cuts one at about eleven Japanese
letters or eighteen Latin ones - so the storage blocks are "Bloques de acero", "Blocos de Aço", "강철 블록", as
Nookworks' own since (the series' sheet for all of this: nook_pack's series/TAGS.md, checked by its
tools/series_tags.py).
Not named: the add-on's own block tags, its entity type tags and its enchantment tag - they say how a machine
behaves and are a pack maker's to read by their ids, as Nookworks' own are - and a tag of the game's or of Nookworks'
that the pack adds to, theirs to name. An own item tag is named only where a player sorts by it: from Nookworks'
next version the Precision Sorter lists an add-on's own tags by their names alone, so a name puts a line in its
list. gametest/DataTests#tagNames holds it both ways: every item tag of the pack's
under `c` or `nooktech` and every block and fluid tag under `c` has a name, and nothing here names a tag the pack
does not carry.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    "tag.item.c.buckets.benzene": (
        "Benzene Buckets", "ベンゼン入りバケツ", "苯桶", "苯桶", "벤젠 양동이",
        "Cubos con benceno", "Вёдра бензола", "Baldes de Benzeno"),
    "tag.item.c.buckets.coal_tar": (
        "Coal Tar Buckets", "コールタール入りバケツ", "煤焦油桶", "煤焦油桶", "콜타르 양동이",
        "Cubos con alquitrán de hulla", "Вёдра каменноугольной смолы", "Baldes de Alcatrão de Hulha"),
    "tag.item.c.buckets.creosote": (
        "Creosote Oil Buckets", "クレオソート油入りバケツ", "杂酚油桶", "雜酚油桶", "크레오소트유 양동이",
        "Cubos con aceite de creosota", "Вёдра креозотового масла", "Baldes de Óleo de Creosoto"),
    "tag.item.c.coal_coke": (
        "Coal Coke", "コークス", "焦炭", "焦炭", "코크스",
        "Coque", "Кокс", "Coque"),
    "tag.item.c.dusts.coal": (
        "Coal Dusts", "石炭の粉", "煤粉", "煤粉", "석탄 가루",
        "Polvos de carbón", "Угольная пыль", "Pós de Carvão"),
    # the Coke Breeze, under the name Immersive Engineering's coke dust has: by the thing's own name but in English
    "tag.item.c.dusts.coal_coke": (
        "Coal Coke Dusts", "粉コークス", "焦粉", "焦粉", "분코크스",
        "Cisco de coque", "Коксовая мелочь", "Moinha de Coque"),
    "tag.item.c.dusts.iron": (
        "Iron Dusts", "鉄の粉", "铁粉", "鐵粉", "철 가루",
        "Polvos de hierro", "Железный порошок", "Pós de Ferro"),
    "tag.item.c.dusts.limestone": (
        "Limestone Dusts", "石灰石の粉", "石灰石粉", "石灰石粉", "석회석 가루",
        "Polvos de caliza", "Известняковый порошок", "Pós de Calcário"),
    "tag.item.c.dusts.slag": (
        "Slag Dusts", "スラグの粉", "炉渣粉", "爐渣粉", "슬래그 가루",
        "Polvos de escoria", "Шлаковый порошок", "Pós de Escória"),
    # the thing is Pig Iron, an ingot by no name of its own: Japanese, Chinese and Russian go by the thing's own name, as
    # Nookworks' texts do there (its Hay Bale 干草の俵 "Снопы сена" for NeoForge's "Wheat Storage Blocks"); the rest by the form
    "tag.item.c.ingots.pig_iron": (
        "Pig Iron Ingots", "銑鉄", "生铁", "生鐵", "선철 주괴",
        "Lingotes de arrabio", "Чугун", "Lingotes de Ferro-Gusa"),
    "tag.item.c.ingots.steel": (
        "Steel Ingots", "鋼鉄インゴット", "钢锭", "鋼錠", "강철 주괴",
        "Lingotes de acero", "Стальные слитки", "Lingotes de Aço"),
    "tag.item.c.nuggets.steel": (
        "Steel Nuggets", "鋼鉄塊", "钢粒", "鋼粒", "강철 조각",
        "Pepitas de acero", "Кусочки стали", "Pepitas de Aço"),
    "tag.item.c.slag": (
        "Slag", "スラグ", "炉渣", "爐渣", "슬래그",
        "Escoria", "Шлак", "Escória"),
    "tag.item.c.storage_blocks.steel": (
        "Steel Storage Blocks", "鋼鉄ブロック", "钢块", "鋼方塊", "강철 블록",
        "Bloques de acero", "Стальные блоки", "Blocos de Aço"),
    "tag.item.c.storage_blocks.tempered_velarium": (
        "Tempered Velarium Storage Blocks", "焼き入れしたヴェラリウムブロック", "淬火维拉里姆块", "淬火維拉里姆方塊", "담금질한 벨라리움 블록",
        "Bloques de velario templado", "Блоки закалённого велария", "Blocos de Velário Temperado"),
    # copper wire is a "fio" in Brazil and iron or steel wire an "arame", as the three items are named
    "tag.item.c.wires": (
        "Wires", "金属線", "金属线", "金屬線", "금속선",
        "Alambres", "Проволока", "Fios e Arames"),
    "tag.item.c.wires.copper": (
        "Copper Wires", "銅線", "铜线", "銅線", "구리선",
        "Alambres de cobre", "Медная проволока", "Fios de Cobre"),
    "tag.item.c.wires.iron": (
        "Iron Wires", "鉄線", "铁丝", "鐵絲", "철사",
        "Alambres de hierro", "Железная проволока", "Arames de Ferro"),
    "tag.item.c.wires.steel": (
        "Steel Wires", "鋼線", "钢丝", "鋼絲", "강철 와이어",
        "Alambres de acero", "Стальная проволока", "Arames de Aço"),
    # the add-on's own: what the Animal Feeder takes, and what sifting soul soil can turn up
    "tag.item.nooktech.feeder_food": (
        "Animal Feeder Food", "給餌機の餌", "喂食器饲料", "餵食器飼料", "가축 급이기 먹이",
        "Pienso del comedero", "Корм для кормушки", "Ração do Comedouro"),
    "tag.item.nooktech.soul_soil_finds": (
        "Soul Soil Finds", "ソウルソイルから出る収集品", "灵魂土筛出的收藏品", "靈魂土篩出的收藏品", "영혼 흙에서 나오는 수집품",
        "Hallazgos de la tierra de almas", "Находки из почвы душ", "Achados da Terra das Almas"),
    # the two blocks' tags, as their item tags above
    "tag.block.c.storage_blocks.steel": (
        "Steel Storage Blocks", "鋼鉄ブロック", "钢块", "鋼方塊", "강철 블록",
        "Bloques de acero", "Стальные блоки", "Blocos de Aço"),
    "tag.block.c.storage_blocks.tempered_velarium": (
        "Tempered Velarium Storage Blocks", "焼き入れしたヴェラリウムブロック", "淬火维拉里姆块", "淬火維拉里姆方塊", "담금질한 벨라리움 블록",
        "Bloques de velario templado", "Блоки закалённого велария", "Blocos de Velário Temperado"),
    # the three liquids' tags, each by the liquid's own name
    "tag.fluid.c.benzene": (
        "Benzene", "ベンゼン", "苯", "苯", "벤젠",
        "Benceno", "Бензол", "Benzeno"),
    "tag.fluid.c.coal_tar": (
        "Coal Tar", "コールタール", "煤焦油", "煤焦油", "콜타르",
        "Alquitrán de hulla", "Каменноугольная смола", "Alcatrão de Hulha"),
    "tag.fluid.c.creosote": (
        "Creosote Oil", "クレオソート油", "杂酚油", "雜酚油", "크레오소트유",
        "Aceite de creosota", "Креозотовое масло", "Óleo de Creosoto"),
}
