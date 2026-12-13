# /// script
# requires-python = ">=3.12,<3.13"
# dependencies = ["moderngl==5.13.0", "numpy==2.5.5", "scipy==1.18.1", "pillow==13.0.0", "opencv-python-headless>=4.12"]
# ///
"""Prepare the local assets for the two Remotion compositions."""
import argparse
import json
from pathlib import Path
from shutil import copyfile

ROOT = Path(__file__).resolve().parents[1]
PUBLIC = ROOT / 'public'
ASSETS = ROOT.parent / 'src/main/resources/assets'
TIMING = json.loads((ROOT / 'timeline.json').read_text())


def assets():
    PUBLIC.mkdir(exist_ok=True)
    copyfile(ASSETS / 'phaze/textures/menu/phaze_brand.png', PUBLIC / 'mark.png')
    for font in ['inter_bold', 'jetbrains_mono_bold']:
        copyfile(ASSETS / f'minecraft/fonts/{font}.otf', PUBLIC / f'{font}.otf')
    copyfile(ROOT / 'node_modules/@fontsource/anton/files/anton-latin-400-normal.woff2', PUBLIC / 'anton.woff2')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--only', choices=['music', 'images', 'assets'])
    parser.add_argument('--aspect', choices=['wide', 'vertical'])
    parser.add_argument('--frames', type=int, nargs='+', help='Render individual frames, e.g. --frames 0 96')
    parser.add_argument('--range', type=int, nargs=2, help='Render [start, end) frames')
    args = parser.parse_args()
    assets()
    if args.only in (None, 'music'):
        from score import make_score
        make_score(TIMING, ROOT / 'out', PUBLIC)
    if args.only in (None, 'images'):
        from render import Renderer
        for aspect in ([args.aspect] if args.aspect else ['wide', 'vertical']):
            frames = args.frames or range(*(args.range or [0, TIMING['end']]))
            renderer = Renderer(aspect, PUBLIC, TIMING)
            renderer.render(frames)
            renderer.close()


if __name__ == '__main__':
    main()
