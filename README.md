# Magic Delirium

Minecraft 1.21.1 · NeoForge 21.1.267 · JDK 21 · JEI 19.21.2.313

JEI подключён через Gradle для runClient. В обычной игре положи оба JAR в mods, если JEI ещё не установлен. Огнесрыг поджигает блоки огненными шарами при включённом doFireTick. Не сажай его у деревянных строений.

Gradle loads JEI for runClient. For a regular installation, put both jars in mods unless you already have JEI. Emberburp sets blocks on fire with fireballs when doFireTick is on. Keep it away from wooden buildings.

## Дневник грибника

Соедини книгу и коричневый гриб. Открой дневник правой кнопкой. Выбери гриб или зелье в оглавлении. Листай колесом мыши или стрелками. Правая кнопка возвращает в оглавление, а из инструкции по варке — к предыдущему развороту.

Грибы встречаются в новых чанках. Ростки не дают добычи, дождись полного роста. Нажми ПКМ по грибу, чтобы услышать реплику. Посади разные виды рядом, чтобы услышать спор. Реплики появляются над говорящим грибом без подписи. Для режима без мата включи `cleanLanguage = true` в `config/magicdelirium-common.toml` на сервере или в одиночной игре.

## Варка

В JEI у медного котла есть отдельная категория для десяти зелий и связки. Для «Взлётного супа» подходит шерсть любого цвета.

1. Выложи 7 медных слитков буквой U и поставь медный котёл над костром, огнём или лавой.
2. Налей воду. Сначала добавь гриб, затем четыре предмета в порядке из дневника. Используй ПКМ или бросай предметы в котёл. До начала кипения ингредиенты можно забрать ПКМ пустой рукой.
3. Грибное Поле необязательно. Сажай грибы на уровне котла в квадрате 11×11. Shift + ПКМ по котлу открывает карту. Наведи курсор на гриб или закрепи его щелчком, чтобы увидеть связи. При розливе каждой порции учитываются посадки и погода в этот момент.
4. Котёл закипит сам. Через 6 секунд появятся искры.
5. Нажми по котлу бутылочкой. Одна варка даёт одно зелье, оно окажется в руке. Используй ПКМ. «Хоровод», «Клейстер», «Гром в банке», «Скатертью» и «Пламеплюй» разбиваются при попадании. Остальные зелья нужно выпить.

## Field guide

Craft a book with a brown mushroom. Open the guide and select a mushroom or potion from the contents. Use the wheel or arrows to turn pages. Right-click to return to the contents or leave the brewing instructions.

Look in newly generated chunks. Harvest fully grown mushrooms only. Use one to hear it speak. Plant different species close together to hear arguments. Speech appears above the speaking mushroom without names. Set `cleanLanguage = true` in the server or single-player `config/magicdelirium-common.toml` to replace profanity.

## Brewing

JEI lists all ten potions and the belt under the copper cauldron. Any wool colour works for Sky Soup.

1. Arrange 7 copper ingots in a U and place the copper cauldron above a lit campfire, fire or lava.
2. Add water, then a mushroom and four ingredients in the order shown in the guide. Right-click or toss items into the pot. Right-click with an empty hand before boiling to get ingredients back.
3. The Mushroom Field is optional. Plant level with the cauldron in an 11×11 square. Shift + right-click the cauldron to inspect it. Hover or click a mushroom to see links. Each dose uses current plants and weather at bottling.
4. Boiling starts automatically. Wait six seconds for sparks.
5. Use a glass bottle on the cauldron. Each batch puts one potion in your hand. Use throws Riot Tea, Glue Stew, Jar of Boom, Scram and Flamespitter. Hold Use to drink the other potions.

## Сборка / Build

```powershell
.\gradlew.bat build
```

`build/libs/MagicDelirium1.21.1-1.3.0.jar`


## Текстуры зелий / Potion art

[16x16px pixelart potions](https://opengameart.org/content/16x16px-pixelart-potions) — TearOfTheStar, [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/). Из набора взяты десять спрайтов в исходном размере. Ten sprites were extracted at their original resolution.

Particle sprites by Kenney (CC0) — https://kenney.nl/assets/particle-pack

## Связка зелий

В нагретый медный котёл с водой добавь 16 кожи, 8 нитей и 3 разных редких гриба. Начни с кожи или нити. Сила, радиус и длительность должны быть не ниже 30 каждый в начале и конце варки.

Shift + ПКМ открывает восемь ячеек. Положи в них зелья мода. Держи связку в руке и зажми Shift, чтобы увидеть ячейки. Колесо переключает непустые ячейки. ПКМ бросает выбранное зелье, а для питья удерживай ПКМ.

## Potion belt

Use a heated copper cauldron filled with water. Add 16 leather, 8 string and 3 distinct rare mushrooms. Start with leather or string. Power, range and duration must each reach 30 at the start and finish.

Shift + right click opens eight slots for Magic Delirium potions. Hold Shift with the belt in hand to see the slots and scroll through filled ones. Right click to throw or hold to drink.

## Характеристики зелий / Potion stats

Без посадок зелье получает 1/1/1. Наведи курсор на зелье и зажми Shift. Одинаковые зелья с одинаковыми характеристиками складываются по 16. Радиус и длительность меняются на 10% базовой величины за уровень относительно 1 там, где у эффекта есть радиус или время действия.

Without plants, brewing gives 1/1/1. Hover and hold Shift to see stats. Matching potions with the same stats stack to 16. Each radius or duration point above or below 1 adds or subtracts 10% of the base value where applicable.

| Зелье / Potion | Что меняет сила / Power |
|---|---|
| Хоровод / Riot Tea | Урон в драке / Fight damage |
| Клейстер / Glue Stew | Торможение цели / Drag |
| Гром в банке / Jar of Boom | Урон и отбрасывание / Damage and knockback |
| Термос / Thermos | Защита / Damage reduction |
| Взлётный суп / Sky Soup | Число дополнительных прыжков / Extra jumps |
| Ответочка / Payback | Отражение 40% + 10 процентных пунктов за единицу / 40% plus 10 percentage points per level |
| Скатертью / Scram | Дальность переноса / Teleport distance |
| Тихий час / Nap Time | Лечение / Healing |
| Ревизор / Tax Audit | Время остаточной подсветки / Outline persistence |
| Пламеплюй / Flamespitter | Урон и снижение лечения / Damage and healing reduction |

Пример для теста / Test command

```mcfunction
/give @s magicdelirium:brew_prickle[magicdelirium:stats={power:3,radius:1,duration:2}] 16
```
