# Референсы визуала и источники Naruto

## Marvel и DC на Minecraft 1.20.1

Публичные счётчики CurseForge проверены 25 ноября 2026 года и округлены. Они описывают все загрузки проекта. В таблице отдельно указано, где проверен код, а где доступна страница автора с заявленными возможностями.

| Проект | Что проверено | Применение |
|---|---|---|
| [Palladium / ThreeTAG](https://www.curseforge.com/minecraft/mc-mods/threetag-palladium) · ≈4,12 млн | [Ветка 1.20.1 на GitHub](https://github.com/ThreeTAG/Palladium/tree/8745544608397f9ef0affffdd1ed866200e68391). У [LightningBeamRenderer](https://github.com/ThreeTAG/Palladium/blob/8745544608397f9ef0affffdd1ed866200e68391/common/src/main/java/net/threetag/palladium/client/energybeam/LightningBeamRenderer.java) луч состоит из сегментов с настраиваемой частотой изменения и seed от игрока. [ParticleEmitter](https://github.com/ThreeTAG/Palladium/blob/8745544608397f9ef0affffdd1ed866200e68391/common/src/main/java/net/threetag/palladium/client/particleemitter/ParticleEmitter.java) переводит позицию и движение эмиттера от части тела в мир и отдельно настраивает перспективу. В примерах есть Cyclops eye laser и разряды от рук. | Якорь глаза/руки, раздельные профиль заряжания и рендер луча. Для Chidori и Kirin добавим кадровое сглаживание между выборками, сохранив выраженные ломаные ветви. |
| [Palladium AfterImage](https://github.com/ThreeTAG/Palladium/blob/8745544608397f9ef0affffdd1ed866200e68391/common/src/main/java/net/threetag/palladium/client/renderer/trail/AfterImageTrailRenderer.java) | Отдельные сегменты имеют расстояние, срок жизни и плавное затухание. Система может показывать копию персонажа. | Для Shunshin и Dash использовать редкие снимки позы и ограниченный клиентский буфер. Для теней, дракона и меча лучше строить ленту по образцам траектории, которая дешевле повторного рендера тела. |
| [Timeless Heroes / duzos](https://github.com/duzos/superhero/tree/765281c554d5b22ff3f6751b08da873877ea0777) | Проверены `minecraft_version=1.20.1` и [IronManEntityRenderer](https://github.com/duzos/superhero/blob/765281c554d5b22ff3f6751b08da873877ea0777/src/main/java/mc/duzo/timeless/client/render/entity/IronManEntityRenderer.java). Базовый проход рисует модель, опциональный emissive-проход использует максимальный упакованный свет. В коде самого референса отмечено общее изменяемое состояние модели. | KCM, Amaterasu, Susanoo и Bijūdama получают основную геометрию и отдельный направленный световой слой. Инициализацию позы сделать для каждой сущности. |
| [FSang18’s Heroes](https://www.curseforge.com/minecraft/mc-mods/fsang18s-heropack) · ≈953 тыс. | Авторская страница подтверждает аддон Palladium для 1.20.1 и образы Iron Man, Kryptonians, оптических лучей, отдельных моделей экипировки. Это справка по набору и образу, открытая реализация конкретных умений в этом исследовании не подтверждена. | По позе, месту выхода луча и силуэту предмета зритель должен различать разные умения с тем же классом рендера. |
| [Satsu Iron Man addon](https://www.curseforge.com/minecraft/mc-mods/satsu-iron-man-addon) · ≈615 тыс. | Публично подтверждён 1.20.1 Forge и набор костюмов Iron Man. Открытый исходник данного аддона не подтверждён. | Направление по отдельным акцентам на руках и корпусе, разные слои у собираемого и уже надетого эффекта. |
| [Dreyse Heroes](https://modrinth.com/mod/dreyse-heroes) и [FuriousMorpher’s Marvel Mod](https://www.curseforge.com/minecraft/mc-mods/wildfyre-mods-marvel-mod) | Dreyse — DC-ориентированный аддон с открыто описанной тяжёлой посадкой и 3D-костюмами в версии 1.20.1. FuriousMorpher имеет публикации 1.20.1 и отдельные Marvel-профили. На этих страницах проверены версия и заявленные функции. | Тяжёлый контакт большого персонажа передавать посадкой корпуса и следом опоры, скорость — отдельным звуком/лентой. |

Ссылки из предыдущего исследования также остаются полезными для аниме-постановки: [Roundabout показывает короткую покадровую вспышку контакта](https://github.com/Hydraheads/RoundaboutMod/blob/84da1e5708ac7d471399c1c6cc8ae4ebdc658e54/common/src/main/java/net/hydra/jojomod/particles/PunchImpactParticle.java#L21), [JJKR показывает раскладку кадров направленного разреза](https://github.com/Tyrimir/JJKR/blob/c5db2e3e04bb8680e1b46d57f7ed0eb92ce538d9/src/main/resources/assets/jujutsucraftaddon/particles/horizontal_slash_2.json), [Cobblemon показывает разделение подготовки, запуска и принятого попадания в сцене Shadow Ball](https://gitlab.com/cable-mc/cobblemon/-/raw/ffe005511dd0d3ba68377fa3f95906b3837d9a0e/common/src/main/resources/data/cobblemon/action_effects/moves/shadowball.json). Разные приёмы адаптируются на текущем рендере проекта.

Технические опоры для целевой версии: [Forge SimpleImpl 1.20.1](https://docs.minecraftforge.net/en/1.20.1/networking/simpleimpl/), [Forge Particles 1.20.1](https://docs.minecraftforge.net/en/1.20.1/gameeffects/particles/), [GeckoLib 4, события ключевых кадров](https://github.com/bernie-g/geckolib/wiki/Keyframe-Triggers-%28Geckolib4%29), [Blockbench, привязки частиц и звука](https://www.blockbench.net/wiki/guides/minecraft-particles-sounds/).

## Как проверялся канон

Карточки используют мангу Naruto как основной ориентир, официальный обзор или эпизод как сцену, а семейство техник — только там, где точного каноничного соответствия нет. Доступ глаз, принадлежность клану, физическое поведение и визуальный образ рассматриваются отдельно. У ряда техник публичная ссылка подтверждает персонажа или контекст. В таких карточках спорный вариант обозначен как адаптация либо игровая техника. Точные цвета, ритм и длительность игрового VFX — проектные решения. [Официальный каталог глав VIZ](https://www.viz.com/shonenjump/chapters/naruto)

### C01

Начальные техники Naruto, теневые клоны и обучение контролю чакры. Официальная ретроспектива показывает боевых клонов против Забузы; том 35, глава 319 — ускоренную тренировку через множественные копии. Возврат фиксированной доли чакры к этому не приравниваем. Для деталей подъёма/воды и подмены использовать сцену соответствующей арки, а Dash и второй воздушный прыжок сохранять как игровые варианты. [Naruto, ранние главы и тренировка](https://naruto-official.com/en/news/01_1610) · [Ретроспектива начала и Страны Волн](https://naruto-official.com/en/news/01_1282)

### C02

Вращающаяся сжатая чакра в ладони и её дальнейшее развитие через природу ветра. При постановке различать удерживаемый шар и метательный Rasenshuriken. [Rasengan](https://naruto-official.com/en/news/01_1802) · [Развитие техники Minato и Naruto](https://naruto-official.com/en/news/01_1521)

### C03

Разряд в руке, высокая скорость выпада и роль Sharingan для более безопасного наведения. Nagashi и другие разряды Sasuke используют сходную визуальную природу, а не один шаблон столкновения. [Chidori](https://naruto-official.com/en/news/01_1715) · [Kakashi](https://naruto-official.com/en/news/01_1903)

### C04

Страна Волн служит ориентиром для Water Dragon, водяных игл Haku, зеркальных панелей и земли/воды ранних боёв. Рассматривать иглы и зеркала как разные образы. [Арка Страны Волн](https://naruto-official.com/en/news/01_1282) · [Kakashi против Zabuza](https://naruto-official.com/en/anime/naruto1/list/01_233) · [Crystal Ice Mirrors](https://naruto-official.com/en/anime/naruto1/list/01_237)

### C05

Огненная школа Sasuke, развитие Mangekyō и природная молния Kirin. Авторитет для Kirin — бой с Itachi, глава 391. [Sasuke, первая часть](https://naruto-official.com/en/news/01_1856) · [Sasuke, вторая часть](https://naruto-official.com/en/news/01_1858) · [Глава 391](https://www.viz.com/shonenjump/naruto-chapter-391/chapter/4784)

### C06

Itachi и способность глаз, огонь, иллюзии и образы ворон; число ударов, время субъективной сцены и точный профиль ворон остаются игровыми. [Itachi](https://naruto-official.com/en/news/01_1814)

### C07

Исходы передачи глаза, пространственное действие Obito и отличный по роли фокус Kakashi. Короткий dash Kamui в моде — игровой вариант. [Obito](https://naruto-official.com/en/news/01_1706) · [Kakashi](https://naruto-official.com/en/news/01_1903)

### C08

Shisui как опора для Shunshin и редкого незаметного влияния Kotoamatsukami. Принуждение AI и ограничения PvP определяет мод. [Официальный материал о Shisui](https://naruto-official.com/news/01_1625)

### C09

Школа Hyūga, видение чакры, вращение и последовательные удары Gentle Fist. Параметры тенкецу, HUD и радиус sensing задаёт игра. [Neji](https://naruto-official.com/news/01_1817) · [Hinata](https://naruto-official.com/news/01_1668) · [Эпизод Byakugan Battle](https://naruto-official.com/en/anime/naruto1/list/01_270) · [Бой Neji и Naruto](https://naruto-official.com/en/anime/naruto1/list/01_271)

### C10

Тени Shikamaru, связь с поверхностью и сцены с Asuma. Отдельные числа длительности, сила света и правила прерывания в карточках относятся к моду. [Shikamaru](https://naruto-official.com/en/news/01_1910) · [Hidan](https://naruto-official.com/en/news/01_1749)

### C11

Семейства Akimichi, Inuzuka, Yamanaka и Aburame. Для каждого точное именное применение уточнять по главам сцены. Боковые игровые варианты в карточках помечены отдельно. [Ретроспектива ранних арок](https://naruto-official.com/en/news/01_1282) · [Эпизод борьбы Sakura и Ino](https://naruto-official.com/en/anime/naruto1/list/01_266) · [Главы Naruto у VIZ](https://www.viz.com/shonenjump/chapters/naruto)

### C12

Tsunade как опора для медицинской чакры и роли Sakura в медицинской школе. Способ лечения, область и числовая сила задаются игровым профилем. [Tsunade](https://naruto-official.com/en/news/01_1868) · [Казекагэ и Sakura](https://naruto-official.com/en/news/01_1308)

### C13

Jiraiya и жабий договор, Senjutsu, неподвижность и риск ошибки в обучении природной энергии. Тип зверя определяется договором персонажа. [Jiraiya](https://naruto-official.com/en/news/01_1643) · [Обучение Sage Mode](https://naruto-official.com/en/news/01_1321)

### C14

Размеченная формула и мгновенное перемещение Minato. Описание варианта в Boruto используется для термина, а правила классического профиля сверяются по оригинальным сценам Minato. [Minato](https://naruto-official.com/en/news/01_1517) · [Flying Raijin в официальной базе](https://naruto-official.com/en/news/01_1709)

### C15

Врата, изменение позы и цена последних стадий. Красный пар восьмых врат привязан к сюжетному виду, доступ и исход в моде отмечаются отдельно. [Might Guy](https://naruto-official.com/en/news/01_1673) · [Ретроспектива финала](https://naruto-official.com/en/news/01_1355)

### C16

Hashirama и Mokuton, у Yamato задачи дерева различаются по масштабу. Общие названия Earth/Great Breakthrough и оригинальные древесные профили отмечены как семейства или адаптации. [Hashirama](https://naruto-official.com/en/news/01_1627) · [Ретроспектива появления Yamato](https://naruto-official.com/en/news/01_1308)

### C17

Сюжетные сцены Deidara, Sasori и Kazekage, глина и железный песок. Магнетизм предметов и профиль взрывного клона мода — варианты реализации. [Deidara](https://naruto-official.com/news/01_1781) · [Казекагэ и битва Sasori](https://naruto-official.com/en/news/01_1308)

### C18

Арка Pain, роли путей и гравитация. Chibaku Tensei раскрывается в главе 439. Для Preta, Naraka, Animal и Rinne Rebirth различать поглощение, ремонт связанного тела, призыв и отдельную технику воскрешения. [Арка Pain](https://naruto-official.com/en/news/01_1321) · [Planetary Devastation](https://naruto-official.com/en/anime/naruto2/list/01_611) · [Том 47](https://naruto-official.com/en/comics/01_129)

### C19

Kushina и сцена удержания Курамы цепями. Редкая техника крови и персонаж дают более точное описание, чем универсальное правило для любого Uzumaki. [Kushina](https://naruto-official.com/news/01_1833) · [Рождение Naruto](https://naruto-official.com/en/news/01_1519)

### C20

Курама, природа бидзю, покровы и обучение управлению хвостатой чакрой. Формула роста силы по хвостам в коде — баланс мода, каноничный образ бомбы привязан к заряду и выпущенному снаряду. [Kurama](https://naruto-official.com/en/news/01_1896) · [Приручение Курамы](https://naruto-official.com/en/news/01_1327) · [Тренировка с Killer Bee](https://naruto-official.com/en/anime/naruto2/list/01_708)

### C21

Darui и Laser Circus во время встречи Кагэ, глава 464. В анимированной модели важны несколько направляемых лучей. Материалы молниевого покрова Raikage изучаются в боях той же арки. [Том 49](https://naruto-official.com/comics/01_131) · [Арка пяти Кагэ](https://naruto-official.com/en/news/01_1321)

### C22

Ритуал Hidan и стихийные маски Kakuzu. Приоритет — кровь и круг для ритуала, один мощный направленный электрический фронт для Gian. [Hidan](https://naruto-official.com/en/news/01_1749) · [Официальный обзор Akatsuki](https://naruto-official.com/en/news/01_2332)

### C23

Эпизоды поиска Sasuke показывают разные роли техники Akimichi, Inuzuka, тени и связку с напарниками. Для точного имени уровня Human Boulder и Gatsūga карточка разделяет исходный приём и игровое управление. [Sasuke Retrieval](https://naruto-official.com/en/news/01_1296)

### C24

Madara, Susanoo и военные сцены. Для Gunbai и огненных стен постановка отсылает к форме веера и фронта, отдельная сила и доступ к оружию настраиваются в моде. [Madara](https://naruto-official.com/en/news/01_1663) · [Война](https://naruto-official.com/en/news/01_1333)

### C25

Temari, веер, направленное движение ветра и сцены поддержки. Для общего Daitoppa использовать силуэт ветра, не переносить в его доступ особенности Temari. [Sasuke Retrieval](https://naruto-official.com/en/news/01_1296)
