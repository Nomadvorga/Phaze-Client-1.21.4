# Phaze Client · Block adventures

[English reel](../out/blocks/Stories-EN.mp4) · [Русская подборка](../out/blocks/Stories-RU.mp4) · [All 20 individual films](../out/blocks/Phaze-20.zip)

Each link opens a separate vertical MP4. Both reels follow the same timing.

| Start | English | Русский |
| --- | --- | --- |
| 0:00 | [Armor Notifier](../out/blocks/EN01.mp4) | [Paper Doll](../out/blocks/RU01.mp4) |
| 0:12 | [Item Physics](../out/blocks/EN02.mp4) | [Item Pickup Logger](../out/blocks/RU02.mp4) |
| 0:24 | [Free Look](../out/blocks/EN03.mp4) | [Elytra Utility](../out/blocks/RU03.mp4) |
| 0:36 | [Potion HUD](../out/blocks/EN04.mp4) | [Saturation](../out/blocks/RU04.mp4) |
| 0:48 | [Block Overlay](../out/blocks/EN05.mp4) | [Waila HUD](../out/blocks/RU05.mp4) |
| 1:00 | [Glint Colorizer](../out/blocks/EN06.mp4) | [Color Correction](../out/blocks/RU06.mp4) |
| 1:12 | [AutoGG](../out/blocks/EN07.mp4) | [Translator](../out/blocks/RU07.mp4) |
| 1:24 | [Movement Speed](../out/blocks/EN08.mp4) | [Coordinates HUD](../out/blocks/RU08.mp4) |
| 1:36 | [Custom Fog](../out/blocks/EN09.mp4) | [Bright](../out/blocks/RU09.mp4) |
| 1:48 | [Day Counter](../out/blocks/EN10.mp4) | [Lock Slot](../out/blocks/RU10.mp4) |

## Story guide

| Clip | English | Русский |
| --- | --- | --- |
| 01 | A diver's helmet gives out just before the treasure chest opens. | Король сбегает на рыбалку и вылавливает ещё одну корону. |
| 02 | A miner hunts for a missing rail while a pig rides off in a cart. | Последний блок обсидиана чуть не падает в лаву. Дома уже ждёт пёс. |
| 03 | A runner turns back for a stranded teammate. | Полёт через золотое кольцо заканчивается прыжком на блоке слизи. |
| 04 | A puppy is stranded across lava as fire resistance runs out. | Путник видит мираж и строит настоящий оазис. |
| 05 | A rhythm puzzle opens the rooftop dance floor. | За книжной полкой друзья устроили тайный праздник. |
| 06 | Two racers in matching gold build toward each other. | На серой стене проступает подарок лучшему другу. |
| 07 | The winner takes home a crown several sizes too big. | Лава поднимается. Напарникам нужно понять друг друга и встать на две плиты. |
| 08 | An ice boat racer breaks the record and plows into a snowbank. | Курьер доставляет торт на небесную базу и получает чаевые за подъём. |
| 09 | Two friends disagree about whether there's a bridge in the fog. | Последний факел погас, а алмазы оказались под носом. |
| 10 | A castle grows around the builder's first dirt hut. | Игрок случайно нажимает Q в полёте. Ведро воды остаётся в запертом слоте. |

## Source and export

The first eight pairs have numbered source folders. `valley.py` renders pairs 09 and 10 and imports drawing helpers from `../stories/tides.py`. Run `uv run blocks/valley.py EN10` from `motion/` to rebuild the castle short. Use `proof` in place of the film ID for a storyboard of all four.

To package the existing renders from `motion/`, use FFmpeg and ffprobe on the path and run the following commands.

```powershell
uv run twenty/package.py --blocks
uv run stories/reels.py --blocks
uv run stories/check_reels.py --blocks
```

The ZIPs contain the original mixes. The two-minute reels balance sound levels across cuts. The final check compares the opening, middle and closing frames of every segment and the full audio of each short with its source.
