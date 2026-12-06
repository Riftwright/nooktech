"""The Ropeway's texts added in 0.3.0's review fixes, merged into tools/gen_lang.py's table as lang_ropeway.py's are:
which end of a line sends by itself (a gondola leaves on its own only from the station it was hung at; the far station
loads it only while it calls there), on the Ropeway Station's hint and a JEI page of its own.

Each key with its eight: en_us, ja_jp, zh_cn, zh_tw, ko_kr, es_es, ru_ru, pt_br.
"""

T = {
    "jei.nooktech.info.ropeway_sending": (
        "Which end sends: a gondola leaves by itself only from the station it was hung at, when its load is full or 30 seconds after the first of it; the other station loads it only while it calls there. For a line that sends from one end, hang the gondola at that end - or send it from the other with a redstone pulse, or a redstone clock for a steady run.",
        "どちら側から送るか：ゴンドラが自動で出発するのは、掛けた側の駅からだけです（満杯になるか、最初の荷から30秒たったとき）。反対側の駅は、ゴンドラが来ている間だけ荷物を積みます。片側から送る路線では、送る側の駅にゴンドラを掛けてください。反対側から送るときはレッドストーン信号で、定期的に走らせるならレッドストーンクロックで出発させます。",
        "哪一端发送：吊斗只会从挂上它的那座索道站自动出发（装满时，或第一件货物装上后过 30 秒）；另一座索道站只在吊斗停靠时给它装货。只从一端发货的线路，请把吊斗挂在发货的那一端；要从另一端发送，就用红石脉冲，想定时运行就用红石时钟电路。",
        "哪一端發送：吊斗只會從掛上它的那座索道站自動出發（裝滿時，或第一件貨物裝上後過 30 秒）；另一座索道站只在吊斗停靠時給它裝貨。只從一端發貨的線路，請把吊斗掛在發貨的那一端；要從另一端發送，就用紅石脈衝，想定時運轉就用紅石時脈電路。",
        "어느 쪽에서 보내는가: 곤돌라는 건 쪽 역에서만 자동으로 출발합니다(가득 차거나 첫 짐을 싣고 30초가 지났을 때). 반대쪽 역은 곤돌라가 와 있는 동안에만 짐을 싣습니다. 한쪽에서 보내는 노선이라면 보내는 쪽 역에 곤돌라를 거세요. 반대쪽에서 보낼 때는 레드스톤 신호로, 정기적으로 운행하려면 레드스톤 클럭으로 출발시킵니다.",
        "Qué extremo envía: una Góndola sale sola solo desde la estación donde se colgó, cuando va llena o 30 segundos después de su primera carga; la otra estación solo la carga mientras está allí. Para una línea que envía desde un extremo, cuelga la Góndola en ese extremo, o envíala desde el otro con un pulso de redstone, o con un reloj de redstone para que vaya y venga sin parar.",
        "Какой конец отправляет: гондола сама отправляется только со станции, на которой её повесили, — полной или через 30 секунд после первого груза; другая станция грузит её, лишь пока она там стоит. Если линия отправляет с одного конца, повесьте гондолу на этом конце — или отправляйте её с другого импульсом редстоуна, а для постоянного хода — тактовым генератором редстоуна.",
        "Qual ponta envia: uma gôndola parte sozinha só da estação onde foi pendurada, cheia ou 30 segundos após a primeira carga; a outra estação só a carrega enquanto ela está lá. Para uma linha que envia de uma ponta, pendure a gôndola nessa ponta - ou envie-a da outra com um pulso de redstone, ou com um relógio de redstone para que vá e volte sem parar.",
    ),
}
