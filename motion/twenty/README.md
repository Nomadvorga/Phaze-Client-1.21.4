# Phaze Client short ads

Each numbered folder contains two different stories. `EN` and `RU` refer to the language of the on-screen copy. The final videos live in `motion/out/`. Each cut runs for 720 frames at 60 fps in portrait format.

## Island and diamond ads

From `motion/`, with the original project assets prepared, run

```powershell
uv run twenty/10/score.py
foreach ($id in 'EN10','RU10') {
  npx remotion render twenty/10/index.tsx $id "out/$id.mp4" --public-dir=twenty/10/public --concurrency=2 --bundle-cache=false
}
```

The island sequence compresses 100 in-game days into a time lapse. The diamond scene illustrates locking a hotbar slot to prevent accidental drops.

## Packaging all 20 ads

With FFmpeg and ffprobe installed, run `uv run twenty/package.py` from `motion/` after rendering all 20 MP4s. The script decodes each video and its audio, checks duration and format, and creates separate language packs and a combined ZIP. The numbered JPEG sheets sample the opening, demonstration, payoff and final call to action.
