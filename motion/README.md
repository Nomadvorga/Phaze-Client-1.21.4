# Phaze Client film

An original 20.8-second module ad in two compositions, with a separate 3D camera and type layout for each aspect ratio. Both run at 60 fps. The first punch lands on frame 96. The other three hits land on frames 192, 228 and 264.

## Deliverables

| File under `out/` | Use |
| --- | --- |
| `Phaze-Client.mp4` | 1920 × 1080, widescreen |
| `Phaze-Client-Vertical.mp4` | 1080 × 1920, vertical |
| `Phaze-Music.wav` | Original 150 BPM electronic score |
| `Phaze-SFX.wav` | Hits, debris, key switches, footsteps, wind, chimes and transitions |

The stereo stems start together at frame zero. Mix both at unity gain to recreate `public/mix.wav`. The music and effects are synthesized locally at 48 kHz. The short pause before the first hit is intentional.

## Edit and render

Run commands from `motion/`. When `public/` is already populated, use `npm run studio` to preview or `npm run render` to export both MP4s. `npm run wide` and `npm run vertical` export a single composition. `npm run preview -- 96 132 438 720 1156` writes proof frames for both layouts into `out/review/`.

On a fresh checkout, install Node.js 22 and uv. The asset generator uses a local OpenGL 4.3 context. The scripts were built on Windows with an NVIDIA GPU. The first run downloads the Python runtime and dependencies through uv and the Remotion browser through its CLI.

```sh
npm ci
npm run prepare-assets
npm run check
npm run render
```

With FFmpeg and ffprobe on the path, `uv run tools/check_exports.py` decodes both files, checks the frame counts, compares their audio against the master and confirms a red flash at each impact.

Generated media, browser binaries and dependencies are excluded from Git. Allow about 3 GB for `public/` and additional space for the temporary Remotion bundle and exports. Only the Phaze mark and the existing Inter and JetBrains Mono typefaces are read from `../src/main/resources/assets/`. The display face is Anton from Fontsource.

## Where to change the film

- `src/Film.tsx` contains the end card, destination URL, transitions and composition sizes. `src/Duel.tsx`, `src/Run.tsx` and `src/Flight.tsx` contain module titles, impact effects and HUD animation. `src/design.tsx` holds typography and timing helpers.
- `timeline.json` gives the main cues in frames. `tools/world.py` defines shots and camera paths. `tools/actors.py` builds and poses the two original characters and the flexible cape. The shaders in `tools/shaders/` light the world and turn the Phaze mark into a 3D end logo.
- `tools/render.py` writes plates, transparent foregrounds and projected camera coordinates into `public/`. `npm run prepare-assets -- --only images --aspect wide --range 96 176` updates only the first hit in widescreen. The end frame is exclusive. Use `npm run prepare-assets -- --only images` after edits affecting all scenes.
- `tools/score.py` defines the arrangement, synth voices, effects and master. Run `npm run prepare-assets -- --only music` to update the two stems and the mix. Run the full asset preparation after changing cues that affect both sound and picture.
