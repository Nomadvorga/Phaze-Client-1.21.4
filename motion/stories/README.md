# Phaze short stories

Each language has ten original 12-second stories. The filenames match the earlier campaign by feature. All new exports go to `motion/out/stories/`.

| Reel time | English | Русский |
| --- | --- | --- |
| 0:00 | [Keep the Scarf](../out/stories/EN01.mp4) · Armor Notifier | [Лис, ты где?](../out/stories/RU01.mp4) · Paper Doll |
| 0:12 | [No Peeking](../out/stories/EN02.mp4) · Item Physics | [Кто взял печенье?](../out/stories/RU02.mp4) · Item Pickup Logger |
| 0:24 | [Who’s After Me?](../out/stories/EN03.mp4) · Free Look | [Торт к полуночи](../out/stories/RU03.mp4) · Elytra Utility |
| 0:36 | [The Hat Heist](../out/stories/EN04.mp4) · Potion HUD | [Оба первые!](../out/stories/RU04.mp4) · Saturation |
| 0:48 | [One Block Left](../out/stories/EN05.mp4) · Block Overlay | [Иди, я проверил!](../out/stories/RU05.mp4) · Waila HUD |
| 1:00 | [Best Fit Wins](../out/stories/EN06.mp4) · Glint Colorizer | [Пять лет спустя](../out/stories/RU06.mp4) · Color Correction |
| 1:12 | [One Heart Each](../out/stories/EN07.mp4) · AutoGG | [Утка?!](../out/stories/RU07.mp4) · Translator |
| 1:24 | [Last Train](../out/stories/EN08.mp4) · Movement Speed | [Сокровище на пляже](../out/stories/RU08.mp4) · Coordinates HUD |
| 1:36 | [Is That a Shark?](../out/stories/EN09.mp4) · Custom Fog | [Кто там в темноте?](../out/stories/RU09.mp4) · Bright |
| 1:48 | [Day 100](../out/stories/EN10.mp4) · Day Counter | [Её цветок](../out/stories/RU10.mp4) · Lock Slot |

## Editing and export

Pairs 01 through 08 each have a numbered source folder. Pairs 09 and 10 share `tides.py`.

From `motion/`, use `uv run stories/tides.py proof` to inspect the last four storyboards. `uv run stories/tides.py EN09` renders one film. Omit the ID to render all four. The artwork uses `public/mark.png` and `public/inter_bold.otf`.

After rendering the shorts, run these commands from `motion/` with FFmpeg and ffprobe on the path.

```powershell
uv run twenty/package.py --stories
uv run stories/reels.py
```

The first command decodes each video and audio track, checks frame counts and duration, then creates contact sheets and ZIP archives. Supply pair numbers such as `--stories 09 10` to check only those films. The second command joins each language into a two-minute viewing copy and adjusts sound levels for consecutive playback. The ZIPs contain the individual mixes.
