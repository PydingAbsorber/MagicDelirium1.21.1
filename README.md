# Magic Delirium

Minecraft 1.21.1 · NeoForge 21.1.267 · JDK 21 · JEI 19.21.2.313

JEI подключён через Gradle для runClient. В обычной игре положи оба JAR в mods, если JEI ещё не установлен. Жаробес разводит настоящий огонь при включённом doFireTick. Не сажай его у деревянных строений.

Gradle loads JEI for runClient. For a regular installation, put both jars in mods unless you already have JEI. Hothead starts real fires when doFireTick is on. Keep it away from wooden buildings.

## Дневник грибника

Соедини книгу и коричневый гриб. Открой дневник правой кнопкой. Выбери гриб или зелье в оглавлении. Листай колесом мыши или стрелками. Правая кнопка возвращает в оглавление, а из инструкции по варке — к предыдущему развороту.

Грибы встречаются в новых чанках. Ростки не дают добычи, дождись полного роста. Нажми ПКМ по грибу, чтобы услышать реплику. Посади разные виды рядом, чтобы услышать спор. Реплики появляются над прицелом без подписи. Для режима без мата включи `cleanLanguage = true` в `config/magicdelirium-common.toml` на сервере или в одиночной игре.

## Варка

1. Выложи 7 медных слитков буквой U и поставь медный котёл над зажжённым костром.
2. Нажми по котлу ведром воды, затем адским наростом. Добавь гриб и второй ингредиент, указанные на левой странице. До перемешивания можно забрать ингредиенты, присев и нажав ПКМ пустой рукой.
3. На правой странице показан вид сверху. Котёл стоит в центре, одна клетка равна одному блоку. Наведи курсор на гриб, чтобы увидеть его название. Сажай на высоте котла. Всю схему можно повернуть на четверть, половину или три четверти оборота. Грибы остаются на месте.
4. Помешай палкой. Если схема не совпадает, дорожка искр приведёт к первой недостающей посадке. После исправления снова помешай. Дождись золотого цвета через 6 секунд. Если огонь погас, зажги его и снова нажми по котлу.
5. Выбери одну добавку. Редстоун даёт две порции. Светопыль даёт четыре сердца поглощения на минуту. Драконье дыхание расширяет радиус метательных зелий и «Термоса» на 6 блоков. Остальные зелья с этой добавкой действуют и на игроков в пределах 6 блоков от выпившего.
6. Набери зелье пустым пузырьком. Используй ПКМ. «Хоровод», «Клейстер», «Гром в банке», «Скатертью» и «Огнежор» разбиваются при попадании. Остальные зелья нужно выпить.

## Field guide

Craft a book with a brown mushroom. Open the guide and select a mushroom or potion from the contents. Use the wheel or arrows to turn pages. Right-click to return to the contents or leave the brewing instructions.

Look in newly generated chunks. Harvest fully grown mushrooms only. Use one to hear it speak. Plant different species close together to hear arguments. Speech appears above the crosshair without names. Set `cleanLanguage = true` in the server or single-player `config/magicdelirium-common.toml` to replace profanity.

## Brewing

1. Arrange 7 copper ingots in a U and place the copper cauldron above a lit campfire.
2. Use a water bucket, then nether wart. Add the mushroom and ingredient on the left page in order. Before stirring, sneak and use an empty hand to recover both ingredients.
3. The right page shows a top view. Each square is one block. Hover over a mushroom to see its name. Plant level with the kettle. You can rotate the entire pattern in quarter turns. Plants remain in place.
4. Stir with a stick. Follow sparks to the next missing plant and stir again. Wait six seconds for the mixture to turn gold. If the fire goes out, relight it and use the kettle again.
5. Pick one finish. Redstone makes two doses. Glowstone dust adds four absorption hearts for a minute. Dragon’s breath adds six blocks to the range of thrown potions and Thermos. Other potions share their effects with players within six blocks of the drinker.
6. Fill a glass bottle. Use throws Riot Tea, Glue Stew, Jar of Boom, Scram and Fire Feast. Hold Use to drink the other potions.

## Сборка / Build

```powershell
.\gradlew.bat build
```

`build/libs/MagicDelirium1.21.1-1.3.0.jar`


## Текстуры зелий / Potion art

[16x16px pixelart potions](https://opengameart.org/content/16x16px-pixelart-potions) — TearOfTheStar, [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/). Из набора взяты десять спрайтов в исходном размере. Ten sprites were extracted at their original resolution.
