# /// script
# dependencies = ["pillow"]
# ///
"""Decode the campaign, check both streams and pack the finished ads for posting."""
import json
from pathlib import Path
import subprocess
from zipfile import ZipFile
from PIL import Image

out = Path(__file__).resolve().parents[1]/'out'
names = ['Return', 'Zoom', 'Weather', 'Mining', 'Chat', 'Treasure', 'Survival']
sheet = Image.new('RGB', (7*198, 4*348), '#171525')
for column, name in enumerate(names):
    file = out/f'{name}.mp4'
    streams = json.loads(subprocess.check_output(['ffprobe','-v','error','-show_streams','-of','json',file]))['streams']
    video = next(s for s in streams if s['codec_type']=='video')
    audio = next(s for s in streams if s['codec_type']=='audio')
    assert (video['width'],video['height'],video['avg_frame_rate'],audio['channels'])==(1080,1920,'60/1',2)
    duration = float(video['duration'])
    assert abs(duration-float(audio['duration'])) < .05
    data = subprocess.check_output(['ffmpeg','-v','error','-xerror','-i',file,'-vf','scale=192:342:flags=area','-pix_fmt','rgb24','-f','rawvideo','-','-map','0:a','-f','null','-'])
    size = 192*342*3
    frames = len(data)//size
    assert frames == round(duration*60)
    for row,frac in enumerate([.11,.36,.65,.94]):
        pos = round(frames*frac)*size
        sheet.paste(Image.frombytes('RGB',(192,342),data[pos:pos+size]),(198*column+3,348*row+3))
    print(name,duration,frames)
sheet.save(out/'Phaze-Seven.jpg',quality=94)
with ZipFile(out/'Phaze-Seven.zip','w') as archive:
    for name in names:
        archive.write(out/f'{name}.mp4',f'{name}.mp4')
    archive.write(out/'Phaze-Seven.jpg','Preview.jpg')
