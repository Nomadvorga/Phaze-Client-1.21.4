# /// script
# requires-python = ">=3.12,<3.13"
# dependencies = ["numpy==2.5.5", "scipy==1.18.1"]
# ///
"""Decode both final videos, check the full timeline and measure audio alignment."""
from pathlib import Path
import argparse
import json
import subprocess
import numpy as np
from scipy import signal
from scipy.io import wavfile

ROOT = Path(__file__).resolve().parents[1]


def check(path, width, height, cue, rate, reference):
    streams = json.loads(subprocess.check_output([
        'ffprobe', '-v', 'error', '-show_streams', '-of', 'json', path
    ]))['streams']
    video = next(stream for stream in streams if stream['codec_type'] == 'video')
    audio = next(stream for stream in streams if stream['codec_type'] == 'audio')
    assert (video['width'], video['height']) == (width, height)
    assert video['avg_frame_rate'] == f"{cue['fps']}/1"
    assert audio['channels'] == 2
    expected = cue['end']/cue['fps']
    assert abs(float(video['duration'])-expected) < .001
    assert abs(float(audio['duration'])-expected) < .04
    decode = ['ffmpeg','-v','error','-xerror','-i',path]
    samples = np.frombuffer(subprocess.check_output(decode + [
        '-vn','-ac','1','-ar',str(rate),'-f','f32le','-'
    ]), dtype='<f4')
    correlation = signal.correlate(samples,reference,method='fft')
    lag = np.argmax(correlation) - len(reference) + 1
    match = correlation.max() / (np.linalg.norm(reference) * np.linalg.norm(samples))
    assert abs(lag) < rate/cue['fps'] and match > .94, (lag,match)

    # A low-resolution decode is sufficient to verify the colour onset and detect blank frames.
    frames = np.frombuffer(subprocess.check_output(decode + [
        '-an','-vf',f'scale={width//15}:{height//15}:flags=area',
        '-fps_mode','passthrough','-pix_fmt','rgb24','-f','rawvideo','-'
    ]),dtype=np.uint8).reshape(-1, height//15, width//15, 3)
    assert len(frames) == cue['end']
    assert frames[:-14].max(axis=(1,2,3)).min() > 30
    red = (frames[:,:,:,0]>198) & (frames[:,:,:,1]<67) & (frames[:,:,:,2]<69)
    coverage = red.mean(axis=(1,2))
    for hit in [cue['hit'],*cue['combo']]:
        assert coverage[hit] > coverage[hit-1]+.01, (hit,coverage[hit-1:hit+2])
    print(f"{path.name} | {width}x{height}, {len(frames)} frames, {video['duration']} s, "
          f"{video['codec_name']}, {audio['codec_name']} stereo | audio offset {1000*lag/rate:.2f} ms, "
          f"correlation {match:.4f} | four hit flashes verified")


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--2d', action='store_true', dest='flat')
    flat = parser.parse_args().flat
    cue = json.loads((ROOT / ('src/print/timing.json' if flat else 'timeline.json')).read_text())
    rate, master = wavfile.read(ROOT / ('public2d/mix.wav' if flat else 'public/mix.wav'))
    reference = master.astype('float64').mean(axis=1) / 32768
    basename = 'Phaze-2D' if flat else 'Phaze-Client'
    check(ROOT/f'out/{basename}.mp4', 1920, 1080, cue, rate, reference)
    check(ROOT/f'out/{basename}-Vertical.mp4', 1080, 1920, cue, rate, reference)
