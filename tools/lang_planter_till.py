"""The texts of the Planter's tilling (the user, 2026-11-23: 「植え付け機に耕地モードを足すっていう手もあるかな」, only with
the add-on: upgrade.PlanterTilling), merged into tools/gen_lang.py's table as the other lang_*.py are: the button of
the Planter's Settings tab (client.TillButton) - its name read aloud, its state beside it, what it does on hover - and
the page JEI shows of the Planter.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. Blocks by the game's own names in each
(coarse dirt: 砂土 / 粗泥, Tierra estéril, Каменистая земля, Terra Infértil).
"""

T = {
    "gui.nooktech.planter.till": ("Till the ground", "地面を耕す", "翻耕地面", "翻耕地面", "땅 갈기", "Arar el suelo", "Вспашка земли",
                                  "Arar o solo"),
    "gui.nooktech.planter.till.on": ("Till: on", "耕す：オン", "翻耕：开", "翻耕：開", "땅 갈기: 켜짐", "Arar: sí", "Вспашка: вкл.",
                                     "Arar: sim"),
    "gui.nooktech.planter.till.off": ("Till: off", "耕す：オフ", "翻耕：关", "翻耕：關", "땅 갈기: 꺼짐", "Arar: no", "Вспашка: выкл.",
                                      "Arar: não"),
    "gui.nooktech.planter.till.tooltip": (
        "Tills its field before planting, where the space above is clear",
        "植える前に、上が空いた範囲の地面を耕します",
        "种植前翻耕范围内上方空着的地面",
        "種植前翻耕範圍內上方空著的地面",
        "심기 전에 위가 빈 범위의 땅을 갑니다",
        "Ara su campo antes de plantar, donde el espacio de encima está vacío",
        "Перед посадкой вспахивает поле там, где сверху пусто",
        "Ara o seu campo antes de plantar, onde o espaço acima está vazio",
    ),
    "jei.nooktech.info.planter_till": (
        "With Nook Technology installed its screen's Settings tab has a Till switch: switched on, it tills the ground of its field before planting. Dirt and grass become farmland, coarse dirt becomes dirt.",
        "Nook Technologyを入れていると、画面の「調整」タブに「耕す」の切り替えがあります。オンにすると、植える前に、植える範囲の地面を耕します。土や草ブロックは耕地に、粗い土は土になります。",
        "安装 Nook Technology 后，它界面的“设置”标签页里有“翻耕”开关：打开后，种植前先翻耕种植范围内的地面。泥土和草方块变成耕地，砂土变成泥土。",
        "安裝 Nook Technology 後，它介面的「設定」分頁裡有「翻耕」開關：打開後，種植前先翻耕種植範圍內的地面。泥土和草地變成耕地，粗泥變成泥土。",
        "Nook Technology를 설치하면 화면의 '설정' 탭에 '땅 갈기' 전환이 생깁니다. 켜면 심기 전에 심는 범위의 땅을 갑니다. 흙과 잔디 블록은 경작지가, 거친 흙은 흙이 됩니다.",
        "Con Nook Technology instalado, la pestaña Ajustes de su pantalla tiene un interruptor Arar: encendido, ara el suelo de su campo antes de plantar. La tierra y el césped pasan a tierra de cultivo, la tierra estéril a tierra.",
        "С Nook Technology на вкладке «Настройки» её экрана есть переключатель «Вспашка»: если он включён, она перед посадкой вспахивает землю своего поля. Земля и дёрн становятся пашней, каменистая земля — землёй.",
        "Com Nook Technology instalado, a aba Ajustes da sua tela tem uma chave Arar: ligada, ela ara o solo do seu campo antes de plantar. Terra e bloco de grama viram terra arada, terra infértil vira terra.",
    ),
}
