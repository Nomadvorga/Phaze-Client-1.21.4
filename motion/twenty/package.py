# /// script
# dependencies = ["pillow"]
# ///
"""Validate finished videos and publish language-specific collections."""
import json
from pathlib import Path
import subprocess
import sys
from zipfile import ZipFile
from PIL import Image,ImageDraw,ImageFont

out=Path(__file__).resolve().parents[1]/'out'
font=ImageFont.truetype(str(out.parent/'public/inter_bold.otf'),21)
if '--blocks' in sys.argv:
    out=out/'blocks'
    sys.argv.remove('--blocks')
elif '--stories' in sys.argv:
    out=out/'stories'
    sys.argv.remove('--stories')
def inspect(name):
    file=out/f'{name}.mp4'
    streams=json.loads(subprocess.check_output(['ffprobe','-v','error','-show_streams','-of','json',file]))['streams']
    video=next(s for s in streams if s['codec_type']=='video')
    audio=next(s for s in streams if s['codec_type']=='audio')
    assert (video['width'],video['height'],video['avg_frame_rate'])==(1080,1920,'60/1') and audio['channels'] in (1,2),name
    assert abs(float(audio['duration'])-12)<.05 and float(video['duration'])==12,name
    raw=subprocess.check_output(['ffmpeg','-v','error','-xerror','-threads','3','-i',file,'-vf','scale=216:384:flags=area','-pix_fmt','rgb24','-f','rawvideo','-'])
    pcm=subprocess.check_output(['ffmpeg','-v','error','-xerror','-i',file,'-vn','-ar','8000','-ac','1','-f','s16le','-'])
    assert max(memoryview(pcm).cast('h'))>1000,name
    size=216*384*3
    assert len(raw)==720*size,name
    print(name,video['codec_name'],audio['codec_name'],file.stat().st_size)
    times=(83,255,509,662) if out.name in ('stories','blocks') else (83,255,457,662)
    return [Image.frombytes('RGB',(216,384),raw[i*size:(i+1)*size]) for i in times]

def frames(name):
    file=out/f'{name}.mp4'
    cache=out/'review'/f'{name}-checked.png'
    cache.parent.mkdir(exist_ok=True)
    if cache.exists() and cache.stat().st_mtime_ns>max(file.stat().st_mtime_ns,Path(__file__).stat().st_mtime_ns):
        with Image.open(cache) as image:
            return [image.crop((216*i,0,216*(i+1),384)) for i in range(4)]
    images=inspect(name)
    strip=Image.new('RGB',(864,384))
    for j,image in enumerate(images):strip.paste(image,(216*j,0))
    strip.save(cache)
    return images

if sys.argv[1:]:
    for number in sys.argv[1:]:
        for lang in ('EN','RU'):frames(lang+number)
    sys.exit()

for lang in ['EN','RU']:
    sheets=[Image.new('RGB',(1140,850),'#0e1423') for _ in range(4)]
    for i in range(10):
        name=f'{lang}{i+1:02}'
        for sheet,image in zip(sheets,frames(name)):
            x,y=i%5*228+6,i//5*425+5
            sheet.paste(image,(x,y))
            ImageDraw.Draw(sheet).text((x+108,y+400),name,fill='#7affe3',font=font,anchor='mm')
    for j,sheet in enumerate(sheets):
        sheet.save(out/f'Phaze-{lang}-{j}.jpg',quality=93)

for group in ('EN','RU','20'):
    with ZipFile(out/f'Phaze-{group}.zip','w') as archive:
        for lang in (['EN','RU'] if group=='20' else [group]):
            for i in range(1,11):
                name=f'{lang}{i:02}.mp4'
                archive.write(out/name,f'{lang}/{name}')
            archive.write(out/f'Phaze-{lang}-1.jpg',f'{lang}/Preview.jpg')
