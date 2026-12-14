# Naruto 1.12.2 — инвентарь локального донора

Связанные документы: [решения и очереди](TAILED_BEASTS_AND_ITEMS_PROPOSAL.md), [приёмка первой партии](BIJU_COMBAT_AND_GEAR_QA.md). Срез текущих ID в этом каталоге был снят **до I1**: затем зарегистрированы коса Хидана и полевой плащ АНБУ, существующая Нуйбари обновлена. Каталог перечисляет **300 уникальных ID** в объединении моделей, строк локализации и найденных простых регистраций. Это не «300 пригодных предметов».

## Объём и способ проверки

- [Модели предметов](../../narutomod1-12-2-port/models/item): **253 JSON**; 150 с родителем в narutomod:custom, 97 с родителем item, 6 с родителем narutomod:block. Родитель custom ещё не гарантирует полноценный 3D-объём: нужно смотреть геометрию и итоговый рендер. В [models/custom](../../narutomod1-12-2-port/models/custom) лежат **130 JSON**: несколько предметов и состояний могут использовать один родительский файл.
- [Локализация](../../narutomod1-12-2-port/lang/en_us.lang): **281 ключ item**, из них 271 непустой и 10 пустых; ещё 6 ключей tile. **37** непустых item-ключей без одноимённой модели, **19** моделей без одноимённого item-ключа (сюда входят блоки и состояния). В таблице пустой текст и отсутствующий ключ различаются.
- [Байткод](../../narutomod-1-12-2-jutsus/item): **196 внешних классов**, плюс вложенные. Обнаружено **226** уникальных строковых ID в вызовах setRegistryName при чтении внешних и подходящих вложенных классов через javap. Это положительные совпадения, не исчерпывающий runtime registry; отсутствие в колонке не доказывает, что класс ничего не регистрирует. Например, имя модели и внутренний идентификатор могут различаться.
- [Текущий NarutoItems](../../src/main/java/com/sekwah/narutomod/item/NarutoItems.java): **90 ID** с учётом фабрик свитков и повязок, **15** точных совпадений с объединением донора (14 — при сравнении только моделей). Синонимы и похожие вещи отмечены отдельно; точный ID не гарантирует одинаковую механику или одинаковый арт.
- Происхождение: [AHZNB’s Naruto ShinobiCraft 0.3.1 beta](https://www.curseforge.com/minecraft/mc-mods/ahznbs-naruto-mod/files/5967126); у [публичной страницы проекта](https://www.curseforge.com/minecraft/mc-mods/ahznbs-naruto-mod) статус All Rights Reserved. Это каталог для анализа и производства своих моделей, не список разрешённых файлов на перенос.

## Что уже есть и насколько оно 3D

Цифры ниже — элементы JSON текущих родителей, **не число полигонов на экране** и не оценка внешнего вида. Аксессуар в GUI может быть плоским, а надетый — иметь отдельный рендер; для одежды это проверяется отдельно.

| Сейчас в моде | Родитель / объём | Решение |
| --- | --- | --- |
| Самехада | 1107 элементов, основная текстура 512×512, побайтно совпадает с донором | Визуальный эталон и контрольная сцена. Проверить подтверждение прав перед следующей публичной поставкой. |
| Хирамэкарэй | 1566 элементов | Уже тяжелее Самехады по числу элементов. Измерить отрисовку и визуальное качество, не увеличивать число деталей ради числа. |
| Гунбай / кунай / Нуйбари | 576 / 274 / 234 элемента | Существующие ID сохранить. Для Нуйбари сначала геометрия ушка и трос; для куная — хват, ось и бюджет массы дропов. |
| Киба / Кубикирибочо / Шибуки / Кабутовари | 139 / 132 / 114 / 83 элемента | Важнее профиль и материалы: пары Киба и Кабутовари должны читаться раздельно, у Шибуки — встроенный свиток. |
| Веер Темари | item/generated | Реальная точка для апгрейда: секции, шарнир, открытая и закрытая формы; текущий ID оставить. |
| Плащ Акацуки / броня АНБУ | item/generated у иконок; отдельные [AkatsukiCloakModel](../../src/main/java/com/sekwah/narutomod/client/model/item/model/AkatsukiCloakModel.java), [AnbuArmorModel](../../src/main/java/com/sekwah/narutomod/client/model/item/model/AnbuArmorModel.java) и [AnbuMaskModel](../../src/main/java/com/sekwah/narutomod/client/model/item/model/AnbuMaskModel.java) | Надетый 3D уже существует. Дорабатывать текущий каркас и отображение вещи в руке/на земле, не начинать с дубликатов. |

У семейства Каге локализация содержит больше слотов, чем поддерживают отдельные модели. В байткоде явно найдены шляпы пяти Каге и отдельные нагрудные предметы Хокаге и Казекаге. Не превращать лишние строки локализации в «найденные готовые сапоги» или в обязанность делать фальшивые дубликаты. К каждой выбранной семье прикладывать тест надетой модели (не только иконки), перечень её реальных слотов и роль в прогрессии.
+## Физическое оружие и метательные — 34

Новые уникальные — I1/I2. Обычные метательные — I4. Уникальная механика важнее числа предметов.

| Legacy ID | Название в доноре | Модель / регистрация | Текущий мод и решение |
| --- | --- | --- | --- |
| `adamantine_nyoi` | Adamantine Nyoi | custom · `ItemAdamantineNyoi` | I2 — телескоп и упор; связь с Энмой позднее. |
| `anbu_sword` | Anbu Sword | custom · `ItemAnbuSword` | I2 — лёгкий клинок и ножны; не перекрашенная катана. |
| `black_receiver` | Black Receiver | custom · `ItemBlackReceiver` | I2 — ограниченный инструмент контроля; не бесконечный стан. |
| `chakra_blades` | Chakra Blades | custom · `ItemChakraBlades` | `chakra_blade`: Одна запись в реестре; не заводить вторую ради двух рук. |
| `chokuto` | Chokuto | custom · `ItemChokuto` | I2 — сначала отличить от текущих katana/kusanagi. |
| `claw` | Triple bladed claw | custom · `ItemClaw` | Отдельное оружие только если есть собственная роль. |
| `cleaver` | Cleaver Sword | custom · `ItemCleaver` | Кандидат; сначала отличить от текущего оружия. |
| `folding_fan` | Giant Folding Fan | `ItemFoldingFan` | `folding_fan` уже есть. Есть, но текущая GUI/hand-модель item/generated. Сделать механически раскрывающийся 3D-веер. |
| `fuma_shuriken` | Fuma Shuriken | custom · `ItemFumaShuriken` | `fuma_shuriken` уже есть. Не дублировать; ревизия существующего. |
| `gaunlet` | Metal Gauntlet | custom · `ItemGaunlet` | Не править опечатку донорского ID через импорт; сперва роль и жест. |
| `gunbai` | Gunbai | custom · `ItemGunbai` | `gunbai` уже есть. Не дублировать; ревизия существующего. |
| `hiramekarei_sword` | Hiramekarei Sword | custom · `ItemHiramekareiSword` | `hiramekarei`: Прямой аналог по назначению. Сверить расхождение ID модели и байткода. |
| `kabutowari` | Kabutowari | custom · `ItemKabutowari` | `kabutowari` уже есть. Не дублировать; ревизия существующего. |
| `kiba_blades` | Kiba Blades | custom · `ItemKibaBlades` | `kiba_blades` уже есть. Не дублировать; ревизия существующего. |
| `kunai` | Kunai | custom · `ItemKunai` | `kunai` уже есть. I4 — текущая 3D-модель уже есть; приоритет точному хвату. |
| `kunai_3prong` | 3-prong Kunai | custom · `ItemKunai3prong` | `hiraishin_kunai`: Пересечение силуэтов, не равно способности. |
| `kunai_blade` | Kunai Blade | custom · `ItemKunaiBlade` | Кандидат; сначала отличить от текущего оружия. |
| `kunai_explosive` | Kunai Explosive | custom · `ItemKunaiExplosive` | `explosive_kunai`: Прямой аналог. |
| `kunai_hiraishin` | Kunai Hiraishin | custom · `ItemKunaiHiraishin` | `hiraishin_kunai`: Прямой аналог; не дублировать метку. |
| `kusanagi_sword` | Kusanagi Sword | custom · `ItemKusanagiSword` | `kusanagi`: Прямой аналог. |
| `nuibari_sword` | Nuibari Sword | custom · `ItemNuibariSword` | `nuibari`: Прямой аналог; образец редизайна I1. |
| `poison_senbon` | Poison Senbons | custom · `ItemPoisonSenbon` | I4 — дозировка и ограничение расхода, никакой постоянной мгновенной метки. |
| `sage_staff` | Truth Seeking Shakujo | custom · `ItemSageStaff` | Реликвия только при согласовании прогрессии Six Paths. |
| `samehada` | Samehada | custom · `ItemSamehada` | `samehada` уже есть. Визуальный эталон; существующий ID не дублировать. |
| `scythe_hidan` | Scythe 3-blade | custom · `ItemScytheHidan` | I1 — три лезвия, трос, собственная постановка. |
| `scythe_madara` | Scythe Madara | custom · `ItemScytheMadara` | I2 — другой профиль лезвия и рукояти; не скин косы Хидана. |
| `senbon` | Senbon | custom · `ItemSenbon` | `senbon` уже есть. Не дублировать; ревизия существующего. |
| `senbon_arm` | Puppet poison senbon arm canon | custom · `ItemSenbonArm` | Вернуть в ветку марионеток, не отдельное базовое оружие. |
| `shibuki_sword` | Shibuki Sword | custom · `ItemShibukiSword` | `shibuki`: Прямой аналог. |
| `shuriken` | Shuriken | custom · `ItemShuriken` | `shuriken` уже есть. I4 — сохранить текущий ID, проверка метательной оси. |
| `sound_gaunlet` | Sound Reflecting Gauntlet | custom · `ItemSoundGaunlet` | Кандидат; сначала отличить от текущего оружия. |
| `spear_retractable` | Retractable Spear | `ItemSpearRetractable` | Кандидат; сначала отличить от текущего оружия. |
| `yagura_staff` | Yagura Staff | custom · `ItemYaguraStaff` | I2 — крюк, обвязка, характерный силуэт; не перенос заодно водных техник. |
| `zabuza_sword` | Kubikiribocho | custom · `ItemZabuzaSword` | `kubikiribocho`: Прямой аналог, ID не трогать. |

## Одежда, маски и броня — 105

I3 после образца АНБУ. Строка слота без модели/байткода не является обязательной частью комплекта.

| Legacy ID | Название в доноре | Модель / регистрация | Текущий мод и решение |
| --- | --- | --- | --- |
| `akatsuki_robebody` | Akatsuki Robe | item · `ItemAkatsukiRobe` | `akatsuki_cloak`: Аналог; сохранить ID, заново решить отделку и капюшон. |
| `akatsuki_robehelmet` | Akatsuki Hat | item · `ItemAkatsukiRobe` | Группировать по семейству; отдельно подтвердить слот. |
| `anbu_robebody` | Anbu Robe Body | item · `ItemAnbuRobe` | `anbu_armor`: Частичный аналог: отдельный плащ не равен броне. |
| `anbu_robeboots` | Anbu Robe Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `anbu_robehelmet` | Anbu Robe Helmet | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `anbu_robelegs` | Anbu Robe Leggings | — | Только локализация: не обязательная часть нового комплекта. |
| `clothes_hokagebody` | Hokage Robe | item · `ItemClothesHokage` | Группировать по семейству; отдельно подтвердить слот. |
| `clothes_hokageboots` | (пустой ключ) | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `clothes_hokagehelmet` | Hokage Hat | item · `ItemClothesHokage` | Группировать по семейству; отдельно подтвердить слот. |
| `clothes_hokagelegs` | (пустой ключ) | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `clothes_kazekagebody` | Kage Robe | item · `ItemClothesKazekage` | Группировать по семейству; отдельно подтвердить слот. |
| `clothes_kazekageboots` | (пустой ключ) | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `clothes_kazekagehelmet` | Kazekage Hat | item · `ItemClothesKazekage` | Группировать по семейству; отдельно подтвердить слот. |
| `clothes_kazekagelegs` | (пустой ключ) | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `clothes_mizukagebody` | Clothes Mizukage Body | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `clothes_mizukageboots` | Clothes Mizukage Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `clothes_mizukagehelmet` | Mizukage Hat | item · `ItemClothesMizukage` | Группировать по семейству; отдельно подтвердить слот. |
| `clothes_mizukagelegs` | Clothes Mizukage Leggings | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `clothes_raikagebody` | Clothes Raikage Body | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `clothes_raikageboots` | Clothes Raikage Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `clothes_raikagehelmet` | Raikage Hat | item · `ItemClothesRaikage` | Группировать по семейству; отдельно подтвердить слот. |
| `clothes_raikagelegs` | Clothes Raikage Leggings | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `clothes_tsuchikagebody` | Clothes Tsuchikage Body | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `clothes_tsuchikageboots` | Clothes Tsuchikage Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `clothes_tsuchikagehelmet` | Tsuchikage Hat | item · `ItemClothesTsuchikage` | Группировать по семейству; отдельно подтвердить слот. |
| `clothes_tsuchikagelegs` | Clothes Tsuchikage Leggings | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `gourdbody` | Iron Sand Gourd | item · `ItemGourd` | Группировать по семейству; отдельно подтвердить слот. |
| `mask_anbu_1helmet` | Mask Anbu | item · `ItemMaskAnbu1` | `цветные *_anbu_mask`: Семейство уже есть; соответствие конкретной маске сверить по арту, не по номеру. |
| `mask_anbu_2helmet` | Mask Anbu | item · `ItemMaskAnbu2` | `цветные *_anbu_mask`: Семейство уже есть; соответствие конкретной маске сверить по арту, не по номеру. |
| `mask_anbu_3helmet` | Mask Anbu | item · `ItemMaskAnbu3` | `цветные *_anbu_mask`: Семейство уже есть; соответствие конкретной маске сверить по арту, не по номеру. |
| `mask_anbu_4helmet` | Mask Anbu | item · `ItemMaskAnbu4` | `цветные *_anbu_mask`: Семейство уже есть; соответствие конкретной маске сверить по арту, не по номеру. |
| `mask_obito_1helmet` | Mask Obito | item · `ItemMaskObito1` | Группировать по семейству; отдельно подтвердить слот. |
| `mask_obito_warbody` | Mask Obito War Body | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `mask_obito_warboots` | Mask Obito War Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `mask_obito_warhelmet` | Mask Obito (4th Ninja War) | item · `ItemMaskObitoWar` | Группировать по семейству; отдельно подтвердить слот. |
| `mask_obito_warlegs` | Mask Obito War Leggings | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor` | Ninja Armor | item | Базовый ресурс/локализация; не считать конкретным комплектом. |
| `ninja_armor_amehelmet` | Forehead Protector (Amegakure) | item · `ItemNinjaArmorAme` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_amelegs` | Ninja Suit (Amegakure) | item · `ItemNinjaArmorAme` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_anbubody` | Chest Armor (Anbu) | item · `ItemNinjaArmorAnbu` | `anbu_armor`: Существующая база АНБУ. |
| `ninja_armor_anbuboots` | Ninja Boots (Anbu) | item | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_anbuhelmet` | Ninja Armor Anbu Helmet | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_anbulegs` | Ninja Pants (Anbu) | item · `ItemNinjaArmorAnbu` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_fishnetslegs` | Ninja Fishnets Shirt and Pants | item · `ItemNinjaArmorFishnets` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_iwabody` | Flak Jacket (Iwagakure) | item · `ItemNinjaArmorIwa` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_iwaboots` | Ninja Boots (Iwagakure) | item | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_iwahelmet` | Forehead Protector (Iwagakure) | item · `ItemNinjaArmorIwa` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_iwalegs` | Ninja Pants (Iwagakure) | item · `ItemNinjaArmorIwa` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_jiraiyabody` | Jiraiya Jacket | item · `ItemNinjaArmorJiraiya` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_jiraiyaboots` | Ninja Armor Jiraiya Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_jiraiyahelmet` | Jiraiya Forehead Protector | item · `ItemNinjaArmorJiraiya` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_jiraiyalegs` | Jiraiya Clothes | item · `ItemNinjaArmorJiraiya` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_jumpsuitlegs` | Jumpsuit | item · `ItemNinjaArmorJumpsuit` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_kiribody` | Flak Jacket (Kirigakure) | item · `ItemNinjaArmorKiri` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_kiriboots` | Ninja Boots (Kirigakure) | item | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_kirihelmet` | Forehead Protector (Kirigakure) | item · `ItemNinjaArmorKiri` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_kirilegs` | Ninja Pants (Kirigakure) | item · `ItemNinjaArmorKiri` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_konohabody` | Flak Jacket (Konoha) | item · `ItemNinjaArmorKonoha` | `flak_jacket / flak_jacket_new`: Близкие варианты; проверить силуэт и слот. |
| `ninja_armor_konohaboots` | (пустой ключ) | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_konohahelmet` | Forehead Protector (Konoha) | item · `ItemNinjaArmorKonoha` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_konohalegs` | Ninja Pants (Konoha) | item · `ItemNinjaArmorKonoha` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_kumobody` | Flak Jacket (Kumogakure) | item · `ItemNinjaArmorKumo` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_kumoboots` | Ninja Boots (Kumogakure) | item | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_kumohelmet` | Forehead Protector (Kumogakure) | item · `ItemNinjaArmorKumo` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_kumolegs` | Ninja Pants (Kumogakure) | item · `ItemNinjaArmorKumo` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_naruto_sbody` | Naruto Jacket | item · `ItemNinjaArmorNarutoS` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_naruto_sboots` | Ninja Armor Naruto S Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_naruto_shelmet` | Ninja Armor Naruto S Helmet | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_naruto_slegs` | Naruto Pants | item · `ItemNinjaArmorNarutoS` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_obito_warbody` | Obito Suit (4th Ninja War) | item · `ItemNinjaArmorObitoWar` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_obito_warboots` | Ninja Armor Obito War Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_obito_warhelmet` | Ninja Armor Obito War Helmet | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_obito_warlegs` | Ninja Armor Obito War Leggings | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_otobody` | Ninja Outfit (Otogakure) | item · `ItemNinjaArmorOto` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_otoboots` | (пустой ключ) | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_otohelmet` | Ninja Mask (Otogakure) | item · `ItemNinjaArmorOto` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_otolegs` | Ninja Leggings (Otogakure) | item · `ItemNinjaArmorOto` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_sakura_1body` | Sakura Vest | item · `ItemNinjaArmorSakura1` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_sakura_1boots` | Ninja Armor Sakura 1 Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_sakura_1helmet` | Ninja Armor Sakura 1 Helmet | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_sakura_1legs` | Sakura Leggings | item · `ItemNinjaArmorSakura1` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_soundbody` | Ninja Armor Sound Body | item · `ItemNinjaArmorSound` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_soundboots` | Ninja Armor Sound Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_soundhelmet` | Ninja Armor Sound Helmet | item · `ItemNinjaArmorSound` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_soundlegs` | Ninja Armor Sound Leggings | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_sunabody` | Flak Jacket (Sunagakure) | item · `ItemNinjaArmorSuna` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_sunaboots` | Ninja Boots (Sunagakure) | item | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_sunahelmet` | Forehead Protector (Sunagakure) | item · `ItemNinjaArmorSuna` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_sunalegs` | Ninja Pants (Sunagakure) | item · `ItemNinjaArmorSuna` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_war_1body` | 1st Ninja War Body Armor | item · `ItemNinjaArmorWar1` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_war_1boots` | Ninja Armor War 1 Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_war_1helmet` | Facial Protector (Konoha) | item · `ItemNinjaArmorWar1` | Группировать по семейству; отдельно подтвердить слот. |
| `ninja_armor_war_1legs` | Ninja Armor War 1 Leggings | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `robe` | Robe | item | Базовый ресурс; не выдавать как отдельную готовую одежду. |
| `robe_jiraiyabody` | Jiraiya Robe | item · `ItemRobeJiraiya` | Группировать по семейству; отдельно подтвердить слот. |
| `robe_jiraiyaboots` | Robe Jiraiya Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `robe_jiraiyahelmet` | Robe Jiraiya Helmet | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `robe_jiraiyalegs` | Robe Jiraiya Leggings | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `samurai_armorbody` | Samurai Armor | item · `ItemSamuraiArmor` | Группировать по семейству; отдельно подтвердить слот. |
| `samurai_armorboots` | Samurai Armor Boots | — | Только строка локализации. Группировать по семейству; отдельно подтвердить слот. |
| `samurai_armorhelmet` | Samurai Helmet | item · `ItemSamuraiArmor` | Группировать по семейству; отдельно подтвердить слот. |
| `samurai_armorlegs` | Samurai Leggings | item · `ItemSamuraiArmor` | Группировать по семейству; отдельно подтвердить слот. |
| `uchihabody` | Uchiha Body | item · `ItemUchiha` | Группировать по семейству; отдельно подтвердить слот. |
| `uchihaboots` | Ninja Sandles | item · `ItemUchiha` | Группировать по семейству; отдельно подтвердить слот. |
| `uchihalegs` | Uchiha Leggings | item · `ItemUchiha` | Группировать по семейству; отдельно подтвердить слот. |

## Инструменты, расходники и экономика — 12

I4. Медицинские/командные предметы и валюта требуют готовой системы; не добавлять пустышки.

| Legacy ID | Название в доноре | Модель / регистрация | Текущий мод и решение |
| --- | --- | --- | --- |
| `biju_map` | Tailed Beast Map | custom · `ItemBijuMap` | I4 — направление к активной встрече, с разрешения сервера. |
| `explosive_tag` | Explosive Tag | block | I4 — общая механика с explosive_kunai и Hiraishin; не весь донорский блок как есть. |
| `medical_scroll` | Medical Scroll | custom · `ItemMedicalScroll` | Кандидат I4; только при готовой механике. |
| `poisonbomb` | Poison Bomb | custom · `ItemPoisonbomb` | Кандидат I4; только при готовой механике. |
| `ryo_100` | 100 Ryo | item · `ItemRyo100` | Кандидат I4; только при готовой механике. |
| `ryo_1000` | Ryo 1,000 | item · `ItemRyo1000` | Кандидат I4; только при готовой механике. |
| `ryo_10000` | Ryo 10,000 | custom · `ItemRyo10000` | Кандидат I4; только при готовой механике. |
| `ryo_1_m` | Ryo 1,000,000 | custom · `ItemRyo1M` | Кандидат I4; только при готовой механике. |
| `smoke_bomb` | Smoke Bomb | custom · `ItemSmokeBomb` | `smoke_bomb` уже есть. Не дублировать; ревизия существующего. |
| `summoning_contract` | Summoning Contract | custom · `ItemSummoningContract` | Кандидат I4; только при готовой механике. |
| `tailed_beast_map` | Tailed Beast Map | — | Локализационный ключ; не второй предмет для biju_map. |
| `team_scroll` | Team Scroll | custom · `ItemTeamScroll` | Кандидат I4; только при готовой механике. |

## Еда и таблетки — 11

I4 по серии: пиалы, рис, упаковка пилюль. Не переносить старые эффекты, баланс или редкость без проверки.

| Legacy ID | Название в доноре | Модель / регистрация | Текущий мод и решение |
| --- | --- | --- | --- |
| `chakrafruit` | Chakra Fruit | item · `ItemChakraFruit` | Кандидат I4; сначала определить роль. |
| `curryand_rice` | Curry and Rice | item · `ItemCurryandRice` | Кандидат I4; сначала определить роль. |
| `curryof_life` | Curry of Life | item · `ItemCurryofLife` | Кандидат I4; сначала определить роль. |
| `ichiraku_ramen` | Ichiraku Ramen | item · `ItemIchirakuRamen` | Кандидат I4; сначала определить роль. |
| `military_rations_pill` | Military Rations Pill | item · `ItemMilitaryRationsPill` | `soldier_pill`: Функциональный аналог; не утверждение об одинаковом эффекте. |
| `military_rations_pill_gold` | Military Rations Pill - Gold | item · `ItemMilitaryRationsPillGold` | Кандидат I4; сначала определить роль. |
| `onigiri` | Onigiri | item · `ItemOnigiri` | Кандидат I4; сначала определить роль. |
| `rice` | Rice | item · `ItemRice` | Кандидат I4; сначала определить роль. |
| `sake` | Sake | item · `ItemSake` | Кандидат I4; сначала определить роль. |
| `tea` | Tea | item · `ItemTea` | Кандидат I4; сначала определить роль. |
| `whitezetsuflesh` | White Zetsu Flesh | item · `ItemWhiteZetsuFlesh` | Кандидат I4; сначала определить роль. |

## Состояния, производные и визуалы при броске — 18

Не расширять лут/креатив отдельными записями. Некоторые производные в старой версии — настоящие технические предметы; в нашей схеме предпочесть состояние или entity model.

| Legacy ID | Название в доноре | Модель / регистрация | Текущий мод и решение |
| --- | --- | --- | --- |
| `folding_fan_0` | — | custom | Не отдельный новый предмет. |
| `folding_fan_1` | — | custom | Не отдельный новый предмет. |
| `gauntlet_thrown` | Metal Gauntlet | custom · `ItemGauntletThrown` | Не отдельный новый предмет. |
| `gunbai_blocking` | — | custom | Не отдельный новый предмет. |
| `gunbai_thrown` | — | custom | Не отдельный новый предмет. |
| `kabutowari_axe` | Kabutowari Axe | custom · `ItemKabutowariAxe` | Не отдельный новый предмет. |
| `kabutowari_hammer` | Kabutowari Hammer | custom · `ItemKabutowariHammer` | Не отдельный новый предмет. |
| `nuibari_thrown` | Nuibari Sword | custom · `ItemNuibariThrown` | Не отдельный новый предмет. |
| `scythe_hidan_thrown` | Scythe 3-blade | custom · `ItemScytheHidanThrown` | Не отдельный новый предмет. |
| `scythe_madara_thrown` | — | custom | Не отдельный новый предмет. |
| `spear_retractable_0` | — | custom | Не отдельный новый предмет. |
| `spear_retractable_1` | — | custom | Не отдельный новый предмет. |
| `spear_retractable_2` | — | custom | Не отдельный новый предмет. |
| `spear_retractable_3` | — | custom | Не отдельный новый предмет. |
| `spear_retractable_4` | — | custom | Не отдельный новый предмет. |
| `spear_retractable_5` | — | custom | Не отдельный новый предмет. |
| `spear_retractable_6` | — | custom | Не отдельный новый предмет. |
| `spear_retractable_7` | — | custom | Не отдельный новый предмет. |

## Представления дзюцу, додзюцу и временных форм — 60

Не добавлять как обычный лут. Если нужна модель, её владелец — способность или слот существующей системы.

| Legacy ID | Название в доноре | Модель / регистрация | Текущий мод и решение |
| --- | --- | --- | --- |
| `ashbones` | All-Killing Ash Bones | custom · `ItemAshBones` | Актив способности; не обычный лут. |
| `asuracanon` | Asura Canon | custom · `ItemAsuraCanon` | Актив способности; не обычный лут. |
| `asurapatharmorbody` | Asura Path Bodygear | item · `ItemAsuraPathArmor` | Актив способности; не обычный лут. |
| `bakuton` | Explosion Release | custom · `ItemBakuton` | Актив способности; не обычный лут. |
| `biju_cloakbody` | Biju Cloak Body | item · `ItemBijuCloak` | Актив способности; не обычный лут. |
| `biju_cloakhelmet` | Biju Cloak Helmet | item · `ItemBijuCloak` | Актив способности; не обычный лут. |
| `biju_cloaklegs` | Biju Cloak Leggings | item · `ItemBijuCloak` | Актив способности; не обычный лут. |
| `bone_armorbody` | Bone Armor | item · `ItemBoneArmor` | Актив способности; не обычный лут. |
| `bone_drill` | Bone Drill | custom · `ItemBoneDrill` | Актив способности; не обычный лут. |
| `bone_sword` | Bone Sword | custom · `ItemBoneSword` | Актив способности; не обычный лут. |
| `byakuganhelmet` | Byakugan | custom · `ItemByakugan` | `byakugan_eye`: Родственная функция, но разные носители/слоты. |
| `byakurinnesharinganbody` | (пустой ключ) | — | Только строка локализации. Актив способности; не обычный лут. |
| `byakurinnesharinganboots` | (пустой ключ) | — | Только строка локализации. Актив способности; не обычный лут. |
| `byakurinnesharinganhelmet` | Fake Rinne Sharingan | item · `ItemByakuRinnesharingan` | Актив способности; не обычный лут. |
| `byakurinnesharinganlegs` | (пустой ключ) | — | Только строка локализации. Актив способности; не обычный лут. |
| `dojutsu` | Dojutsu | item | Актив способности; не обычный лут. |
| `doton` | Earth Release | custom · `ItemDoton` | Актив способности; не обычный лут. |
| `eightgates` | Eight Gates Release | custom · `ItemEightGates` | Актив способности; не обычный лут. |
| `futon` | Wind Release | custom · `ItemFuton` | Актив способности; не обычный лут. |
| `futton` | Boil Release | custom · `ItemFutton` | Актив способности; не обычный лут. |
| `hyoton` | Ice Release | custom · `ItemHyoton` | Актив способности; не обычный лут. |
| `ice_senbon` | Ice Senbon | custom · `ItemIceSenbon` | Актив способности; не обычный лут. |
| `inton` | Yin Release | custom · `ItemInton` | Актив способности; не обычный лут. |
| `iryo_jutsu` | Medical Ninjutsu | custom · `ItemIryoJutsu` | Актив способности; не обычный лут. |
| `ishiken` | Ishiken | custom · `ItemIshiken` | Актив способности; не обычный лут. |
| `jinton` | Dust Release | custom · `ItemJinton` | Актив способности; не обычный лут. |
| `jiton` | Magnet Release | custom · `ItemJiton` | Актив способности; не обычный лут. |
| `jutsu` | Jutsu | item | Актив способности; не обычный лут. |
| `kagutsuchiswordranged` | Kagutsuchi Sword | custom · `ItemKagutsuchiSwordRanged` | Актив способности; не обычный лут. |
| `kamuishuriken` | Kamui Shuriken | custom · `ItemKamuiShuriken` | Актив способности; не обычный лут. |
| `katon` | Fire Release | custom · `ItemKaton` | Актив способности; не обычный лут. |
| `kekkei_mora` | Kekkei Mora | custom · `ItemKekkeiMora` | Актив способности; не обычный лут. |
| `mangekyosharinganeternalhelmet` | Eternal Mangekyo Sharingan | custom · `ItemMangekyoSharinganEternal` | Актив способности; не обычный лут. |
| `mangekyosharinganhelmet` | Mangekyo Sharingan - Amaterasu | custom · `ItemMangekyoSharingan` | Актив способности; не обычный лут. |
| `mangekyosharinganobitohelmet` | Mangekyo Sharingan - Kamui | custom · `ItemMangekyoSharinganObito` | Актив способности; не обычный лут. |
| `mokuton` | Wood Release | custom · `ItemMokuton` | Актив способности; не обычный лут. |
| `ninjutsu` | Ninjutsu | custom · `ItemNinjutsu` | Актив способности; не обычный лут. |
| `raiton` | Lightning Release | custom · `ItemRaiton` | Актив способности; не обычный лут. |
| `ranton` | Storm Release | custom · `ItemRanton` | Актив способности; не обычный лут. |
| `rinneganbody` | Rinne Sharingan Body | item · `ItemRinnegan` | Актив способности; не обычный лут. |
| `rinneganboots` | (пустой ключ) | — | Только строка локализации. Актив способности; не обычный лут. |
| `rinneganhelmet` | Rinnegan | custom · `ItemRinnegan` | `rinnegan_eye`: Родственная функция, но не предмет-броня. |
| `rinneganlegs` | Rinne Sharingan Leggings | item · `ItemRinnegan` | Актив способности; не обычный лут. |
| `rinnesharinganbody` | 6 Path Body | — | Только строка локализации. Актив способности; не обычный лут. |
| `senjutsu` | Senjutsu | custom · `ItemSenjutsu` | Актив способности; не обычный лут. |
| `shakuton` | Scorch Release | custom · `ItemShakuton` | Актив способности; не обычный лут. |
| `sharinganhelmet` | Sharingan | custom · `ItemSharingan` | `sharingan_eye`: Родственная функция, но не предмет-броня. |
| `shikotsumyaku` | Skeletal Control | custom · `ItemShikotsumyaku` | Актив способности; не обычный лут. |
| `six_path_senjutsu` | Six Path Senjutsu | custom · `ItemSixPathSenjutsu` | Актив способности; не обычный лут. |
| `steam_armorbody` | Steam Armor Shirt | item · `ItemSteamArmor` | Актив способности; не обычный лут. |
| `steam_armorhelmet` | Steam Armor Hat | item · `ItemSteamArmor` | Актив способности; не обычный лут. |
| `steam_armorlegs` | Steam Armor Leggings | item · `ItemSteamArmor` | Актив способности; не обычный лут. |
| `suiton` | Water Release | custom · `ItemSuiton` | Актив способности; не обычный лут. |
| `tenseigan_chakra_mode` | Tenseigan Chakra Mode | custom · `ItemTenseiganChakraMode` | Актив способности; не обычный лут. |
| `tenseiganbody` | Tenseigan Chakra | item · `ItemTenseigan` | Актив способности; не обычный лут. |
| `tenseiganhelmet` | Tenseigan | custom · `ItemTenseigan` | Актив способности; не обычный лут. |
| `tenseiganlegs` | Tenseigan Chakra | item · `ItemTenseigan` | Актив способности; не обычный лут. |
| `totsuka_sword` | Totsuka Sword | custom · `ItemTotsukaSword` | Актив способности; не обычный лут. |
| `yooton` | Lava Release | custom · `ItemYooton` | Актив способности; не обычный лут. |
| `yoton` | Yang Release | custom · `ItemYoton` | Актив способности; не обычный лут. |

## Свитки техник — 52

Сверить семантику с текущими свитками и дзюцу; общий арт плюс отдельный знак. Не добавлять отсутствующую технику только потому, что в доноре есть иконка.

| Legacy ID | Название в доноре | Модель / регистрация | Текущий мод и решение |
| --- | --- | --- | --- |
| `scroll_3rd_kazekage` | 3rd Kazekage puppet scroll | custom · `ItemScroll3rdKazekage` | Сопоставить с каталогом дзюцу. |
| `scroll_big_blow` | Wind Release - Great Breakthrough | custom · `ItemScrollBigBlow` | Сопоставить с каталогом дзюцу. |
| `scroll_body_replacement` | Body Replacement jutsu | custom · `ItemScrollBodyReplacement` | Сопоставить с каталогом дзюцу. |
| `scroll_cellular_activation` | Medical Ninjutsu - Cellular Activation jutsu | custom · `ItemScrollCellularActivation` | Сопоставить с каталогом дзюцу. |
| `scroll_chidori` | Lightning Release - Chidori | custom · `ItemScrollChidori` | `scroll_chidori` уже есть. Не дублировать; ревизия существующего. |
| `scroll_earth_golem` | Earth Release: Golem Jutsu | custom · `ItemScrollEarthGolem` | Сопоставить с каталогом дзюцу. |
| `scroll_earth_sandwich` | Earth Release - Mountain sandwich | custom · `ItemScrollEarthSandwich` | Сопоставить с каталогом дзюцу. |
| `scroll_earth_spears` | Earth Release - Earth Flow Spears | custom · `ItemScrollEarthSpears` | `scroll_earth_spikes`: Близкая техника; сверить механику до замены. |
| `scroll_earth_wall` | Earth Release - Earth Wall jutsu scroll | custom · `ItemScrollEarthWall` | `scroll_earth_wall` уже есть. Не дублировать; ревизия существующего. |
| `scroll_enhanced_strength` | Medical Ninjutsu - Chakra Enhanced Strength | custom · `ItemScrollEnhancedStrength` | Сопоставить с каталогом дзюцу. |
| `scroll_false_darkness` | Lightning Release - False Darkness | custom · `ItemScrollFalseDarkness` | `scroll_false_darkness` уже есть. Не дублировать; ревизия существующего. |
| `scroll_fire_annihilation` | Fire Release - Great Fire Annihilation | custom · `ItemScrollFireAnnihilation` | Сопоставить с каталогом дзюцу. |
| `scroll_fire_stream` | Fire Release - Great Flame | custom · `ItemScrollFireStream` | Сопоставить с каталогом дзюцу. |
| `scroll_flame_formation` | Fire Release: Uchiha Flame Formation | custom · `ItemScrollFlameFormation` | Сопоставить с каталогом дзюцу. |
| `scroll_flame_slice` | Fire Release: Cloud Style Flame Slice | custom · `ItemScrollFlameSlice` | Сопоставить с каталогом дзюцу. |
| `scroll_futon_chakra_flow` | Wind Release - Chakra Flow | custom · `ItemScrollFutonChakraFlow` | Сопоставить с каталогом дзюцу. |
| `scroll_futon_vacuum` | Wind Release - Air Bullets | custom · `ItemScrollFutonVacuum` | Сопоставить с каталогом дзюцу. |
| `scroll_genjutsu` | Genjutsu scroll | custom · `ItemScrollGenjutsu` | Сопоставить с каталогом дзюцу. |
| `scroll_great_fireball` | Fire Release - Great Fireball jutsu | custom · `ItemScrollGreatFireball` | `scroll_fireball`: Проверить привязку дзюцу; не второй свиток за другой ID. |
| `scroll_healing` | Medical Ninjutsu - Healing jutsu | custom · `ItemScrollHealing` | Сопоставить с каталогом дзюцу. |
| `scroll_hiding_in_ash` | Fire Release - Hiding In Ash | custom · `ItemScrollHidingInAsh` | Сопоставить с каталогом дзюцу. |
| `scroll_hiding_in_camouflage` | Hiding In Camouflage jutsu | custom · `ItemScrollHidingInCamouflage` | Сопоставить с каталогом дзюцу. |
| `scroll_hiding_in_mist` | Water Release - Hiding In Mist | custom · `ItemScrollHidingInMist` | Сопоставить с каталогом дзюцу. |
| `scroll_hiding_in_rock` | Earth Release - Hiding In Rock scroll | custom · `ItemScrollHidingInRock` | Сопоставить с каталогом дзюцу. |
| `scroll_hiraishin` | Flying Thunder God Jutsu | custom · `ItemScrollHiraishin` | `scroll_flying_thunder_god`: Та же техника. |
| `scroll_hiruko` | Hiruko Puppet Scroll | custom · `ItemScrollHiruko` | Сопоставить с каталогом дзюцу. |
| `scroll_kage_bunshin` | Shadow Clone jutsu | custom · `ItemScrollKageBunshin` | `scroll_shadow_clone`: Та же техника. |
| `scroll_karasu` | Karasu Puppet Scroll | custom · `ItemScrollKarasu` | Сопоставить с каталогом дзюцу. |
| `scroll_kikaichu_sphere` | Hiden Technique: Kikaichu Sphere | custom · `ItemScrollKikaichuSphere` | Сопоставить с каталогом дзюцу. |
| `scroll_kirin` | Lightning Release - Kirin | custom · `ItemScrollKirin` | Сопоставить с каталогом дзюцу. |
| `scroll_lightning_beast` | Lightning Release: Lightning Beast | custom · `ItemScrollLightningBeast` | Сопоставить с каталогом дзюцу. |
| `scroll_lightning_chakra_mode` | Lightning Release - Lightning Chakra Mode scroll | custom · `ItemScrollLightningChakraMode` | Сопоставить с каталогом дзюцу. |
| `scroll_lightning_panther` | Lightning Release: Black Panther | custom · `ItemScrollLightningPanther` | Сопоставить с каталогом дзюцу. |
| `scroll_mind_transfer` | Mind Body Transfer scroll | custom · `ItemScrollMindTransfer` | Сопоставить с каталогом дзюцу. |
| `scroll_multi_size` | Yang Release - Multi-Size jutsu | custom · `ItemScrollMultiSize` | Сопоставить с каталогом дзюцу. |
| `scroll_poison_mist` | Medical Ninjutsu - Poison Mist jutsu | custom · `ItemScrollPoisonMist` | Сопоставить с каталогом дзюцу. |
| `scroll_puppet` | Puppet Jutsu | custom · `ItemScrollPuppet` | Сопоставить с каталогом дзюцу. |
| `scroll_rasengan` | Rasengan | custom · `ItemScrollRasengan` | `scroll_rasengan` уже есть. Не дублировать; ревизия существующего. |
| `scroll_sanshouo` | Sansh?uo Puppet Scroll | custom · `ItemScrollSanshouo` | Сопоставить с каталогом дзюцу. |
| `scroll_sealing_4_symbols` | Four Symbols Sealing Jutsu | custom · `ItemScrollSealing4Symbols` | Сопоставить с каталогом дзюцу. |
| `scroll_sealing_chains` | Adamantine Sealing Chains | custom · `ItemScrollSealingChains` | Сопоставить с каталогом дзюцу. |
| `scroll_shadow_imitation` | Shadow Imitation Scroll | custom · `ItemScrollShadowImitation` | Сопоставить с каталогом дзюцу. |
| `scroll_swamp_pit` | Earth Release: Hell Swamp | custom · `ItemScrollSwampPit` | Сопоставить с каталогом дзюцу. |
| `scroll_transformation` | Transformation Jutsu | custom · `ItemScrollTransformation` | Сопоставить с каталогом дзюцу. |
| `scroll_vacuum_wave` | Wind Release: Vacuum Wave | custom · `ItemScrollVacuumWave` | Сопоставить с каталогом дзюцу. |
| `scroll_water_cannon` | Water Release - Water Cannon Ball | custom · `ItemScrollWaterCannon` | Сопоставить с каталогом дзюцу. |
| `scroll_water_dragon` | Water Release - Water Dragon Bullet | custom · `ItemScrollWaterDragon` | `scroll_water_dragon` уже есть. Не дублировать; ревизия существующего. |
| `scroll_water_prison` | Water Release - Water Prison jutsu | custom · `ItemScrollWaterPrison` | Сопоставить с каталогом дзюцу. |
| `scroll_water_shark` | Water Release - Water Shark Bullet jutsu | custom · `ItemScrollWaterShark` | Сопоставить с каталогом дзюцу. |
| `scroll_water_shockwave` | Water Release - Water Shockwave | custom · `ItemScrollWaterShockwave` | Сопоставить с каталогом дзюцу. |
| `scroll_water_stream` | Water Release - Water Bullet | custom · `ItemScrollWaterStream` | Сопоставить с каталогом дзюцу. |
| `scroll_wind_blade` | Wind Release: Blade of Wind | custom · `ItemScrollWindBlade` | Сопоставить с каталогом дзюцу. |

## Техническое, блоки и служебное — 8

Исключить из очереди предметов. Проверять заодно только при миграции конкретной связанной механики.

| Legacy ID | Название в доноре | Модель / регистрация | Текущий мод и решение |
| --- | --- | --- | --- |
| `amaterasublock` | Amaterasu Flame | block | Вне очереди. |
| `kamuiblock` | Kamui Block | block | Вне очереди. |
| `kamuidimension` | Kamui Dimension Portal Igniter | — | Только строка локализации. Вне очереди. |
| `light_source` | Light Source | block | Вне очереди. |
| `on_body` | On Body | item | Вне очереди. |
| `portalblock` | Portal Block | block | Вне очереди. |
| `water_still` | Water Still | block | Вне очереди. |
| `zzz` | Zzz | item · `ItemZzz` | Вне очереди. |

