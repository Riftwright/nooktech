"""The end-game parts' texts (DECISIONS, "End-game parts, 0.3.0"), merged into tools/gen_lang.py's table.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br. Nookworks' things by its own names in each
language (gen_lang's check_names).
"""

T = {
    "item.nooktech.steel_wire": ("Steel Wire", "鋼線", "钢丝", "鋼絲", "강철 와이어", "Alambre de acero", "Стальная проволока", "Arame de Aço"),
    "item.nooktech.steel_balls": ("Steel Balls", "鋼球", "钢珠", "鋼珠", "강철 볼", "Bolas de acero", "Стальные шарики", "Esferas de Aço"),
    "item.nooktech.bearing_races": ("Bearing Races", "ベアリングの軌道輪", "轴承套圈", "軸承套圈", "베어링 궤도륜", "Pistas de rodamiento",
                                    "Кольца подшипника", "Pistas de Rolamento"),
    "item.nooktech.precision_bearing": ("Precision Bearing", "精密ベアリング", "精密轴承", "精密軸承", "정밀 베어링", "Rodamiento de precisión",
                                        "Прецизионный подшипник", "Rolamento de Precisão"),
    "item.nooktech.forged_rotor": ("Forged Rotor", "鍛造ローター", "锻造转子", "鍛造轉子", "단조 회전자", "Rotor forjado", "Кованый ротор", "Rotor Forjado"),
    # the Armature: once the High-Speed Motor; a motor's wound rotor, a part (the user, 2026-11-03; id renamed 2026-11-04)
    "item.nooktech.armature": ("Armature", "電機子", "电枢", "電樞", "전기자", "Inducido", "Якорь электродвигателя", "Induzido"),
    "item.nooktech.magnetic_tape": ("Magnetic Tape", "磁気テープ", "磁带", "磁帶", "자기 테이프", "Cinta magnética", "Магнитная лента", "Fita Magnética"),
    "tooltip.nooktech.hint.forged_rotor": (
        "Pressed from nine Hardened Steel in a Compressor with a Netherite or Velarium Speed Gear",
        "焼き入れ鋼9個を、ネザライトかヴェラリウムの加速ギアを付けた圧縮機で押し固めて作ります",
        "用装有下界合金或维拉里姆加速齿轮的压缩机，把九个淬火钢压制而成",
        "用裝有獄髓或維拉里姆加速齒輪的壓縮機，把九個淬火鋼壓製而成",
        "담금질 강철 9개를 네더라이트나 벨라리움 가속 기어를 끼운 압축기로 눌러 만듭니다",
        "Se prensa con nueve de Acero templado en una Compactadora con un Engranaje acelerador de netherita o de velario",
        "Прессуется из девяти закалённой стали в компакторе с незеритовой или велариевой ускоряющей шестернёй",
        "Prensado de nove Aço Temperado num Compactador com uma Engrenagem Aceleradora de Netherita ou de Velário",
    ),
    "jei.nooktech.note.netherite_gear": ("Only with a Netherite or Velarium Speed Gear fitted", "ネザライト以上の加速ギアが必要",
                                         "需装下界合金以上的加速齿轮", "需裝獄髓以上的加速齒輪",
                                         "네더라이트나 벨라리움 가속 기어를 끼웠을 때만",
                                         "Solo con Engranaje de netherita o de velario",
                                         "Только с незеритовой или велариевой шестернёй",
                                         "Só com Engrenagem de Netherita ou de Velário"),
    "jei.nooktech.info.precision_parts": (
        "The end-game machines' parts, made with the add-on's own machines. The Wire Drawer draws a Steel Ingot into four Steel Wire, each cut by hand into four Steel Balls. Eight Hardened Steel in a ring make eight Bearing Races; two races, two Steel Balls and a Graphite for the lubricant make a Precision Bearing. Nine Hardened Steel pressed in Nookworks' Compressor make a Forged Rotor - only with a Netherite or Velarium Speed Gear fitted to it. A Hardened Steel core wound in six Copper Wire, its shaft on two Precision Bearings, is an Armature. Iron Dust bound with Pitch on Fine Paper makes Magnetic Tape. They build the Centrifuge, the Data Bank, the Quarry and the Ropeway Station.",
        "終盤の機械の部品です。このアドオンの機械で作ります。伸線機で鋼鉄インゴット1個から鋼線4本、鋼線1本を手で切ると鋼球4個。焼き入れ鋼8個を輪に並べるとベアリングの軌道輪8個、軌道輪2個と鋼球2個、潤滑の黒鉛1個で精密ベアリングになります。焼き入れ鋼9個を Nookworks の圧縮機で押し固めると鍛造ローターに。ただし、ネザライトかヴェラリウムの加速ギアを付けた圧縮機でだけです。焼き入れ鋼の芯に銅線6本を巻き、精密ベアリング2個で軸を受けると電機子。鉄の粉をピッチで上質紙に塗り固めると磁気テープ。遠心分離機・データバンク・クァーリー・ロープウェイ駅に使います。",
        "后期机器的零件，用本附属模组自己的机器制作。拉丝机把一个钢锭拉成四根钢丝，每根钢丝用手切成四颗钢珠。八个淬火钢摆成一圈得到八个轴承套圈；两个套圈、两份钢珠和一个作润滑剂的石墨合成一个精密轴承。九个淬火钢在 Nookworks 的压缩机中压成锻造转子——只有装了下界合金或维拉里姆加速齿轮的压缩机才行。在淬火钢铁芯上绕六根铜线、用两个精密轴承支撑转轴，就是电枢。用沥青把铁粉粘在优质纸上就是磁带。它们用来建造离心机、数据库、采石机和索道站。",
        "後期機器的零件，用本附加模組自己的機器製作。拉絲機把一個鋼錠拉成四根鋼絲，每根鋼絲用手切成四顆鋼珠。八個淬火鋼擺成一圈得到八個軸承套圈；兩個套圈、兩份鋼珠和一個作潤滑劑的石墨合成一個精密軸承。九個淬火鋼在 Nookworks 的壓縮機中壓成鍛造轉子——只有裝了獄髓或維拉里姆加速齒輪的壓縮機才行。在淬火鋼鐵芯上繞六根銅線、用兩個精密軸承支撐轉軸，就是電樞。用瀝青把鐵粉黏在優質紙上就是磁帶。它們用來建造離心機、資料庫、採石機和索道站。",
        "후반 기계의 부품으로, 이 애드온의 기계로 만듭니다. 신선기로 강철 주괴 1개에서 강철 와이어 4개, 와이어 1개를 손으로 자르면 강철 볼 4개. 담금질 강철 8개를 고리 모양으로 놓으면 베어링 궤도륜 8개, 궤도륜 2개와 강철 볼 2개, 윤활용 흑연 1개로 정밀 베어링이 됩니다. 담금질 강철 9개를 Nookworks의 압축기로 누르면 단조 회전자가 됩니다. 단, 네더라이트나 벨라리움 가속 기어를 끼운 압축기에서만입니다. 담금질 강철 심에 구리선 6개를 감고 정밀 베어링 2개로 축을 받치면 전기자. 철 가루를 피치로 고급 종이에 발라 굳히면 자기 테이프. 원심 분리기, 데이터 뱅크, 채석기, 로프웨이 역에 씁니다.",
        "Las piezas de las máquinas del final del juego, hechas con las propias máquinas del complemento. La Trefiladora estira un Lingote de acero en cuatro Alambres de acero, y cada uno se corta a mano en cuatro Bolas de acero. Ocho de Acero templado en anillo hacen ocho Pistas de rodamiento; dos pistas, dos Bolas de acero y un Grafito como lubricante hacen un Rodamiento de precisión. Nueve de Acero templado prensados en la Compactadora de Nookworks hacen un Rotor forjado, solo con un Engranaje acelerador de netherita o de velario puesto. Un núcleo de Acero templado bobinado con seis Alambres de cobre, con su eje sobre dos Rodamientos de precisión, es un Inducido. Polvo de hierro unido con Brea sobre Papel fino hace Cinta magnética. Con ellas se construyen la Centrifugadora, el Banco de datos, la Cantera y la Estación de teleférico.",
        "Детали машин позднего этапа, сделанные машинами самого дополнения. Волочильный станок вытягивает стальной слиток в четыре стальные проволоки, а каждую вручную режут на четыре стальных шарика. Восемь закалённой стали кольцом дают восемь колец подшипника; два кольца, два стальных шарика и графит для смазки дают прецизионный подшипник. Девять закалённой стали, спрессованные в компакторе Nookworks, дают кованый ротор — только с незеритовой или велариевой ускоряющей шестернёй в нём. Сердечник из закалённой стали, обмотанный шестью медными проволоками, с валом на двух прецизионных подшипниках — якорь электродвигателя. Железный порошок, скреплённый пеком на тонкой бумаге, — магнитная лента. Из них строят центрифугу, банк данных, карьер и станцию канатной дороги.",
        "As peças das máquinas do fim do jogo, feitas com as próprias máquinas do complemento. A Trefiladora estica um Lingote de Aço em quatro Arames de Aço, e cada um é cortado à mão em quatro Esferas de Aço. Oito Aço Temperado em anel fazem oito Pistas de Rolamento; duas pistas, duas Esferas de Aço e um Grafite como lubrificante fazem um Rolamento de Precisão. Nove Aço Temperado prensados no Compactador do Nookworks fazem um Rotor Forjado, só com uma Engrenagem Aceleradora de Netherita ou de Velário instalada. Um núcleo de Aço Temperado enrolado com seis Fios de Cobre, com o eixo sobre dois Rolamentos de Precisão, é um Induzido. Pó de Ferro unido com Piche sobre Papel Fino faz Fita Magnética. Com elas se constroem a Centrífuga, o Banco de Dados, a Pedreira e a Estação de Teleférico.",
    ),
}
