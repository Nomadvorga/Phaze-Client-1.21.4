# /// script
# dependencies = ["numpy"]
# ///
"""Compare each 12-second segment against the original picture and sound."""
from pathlib import Path
import subprocess, sys
import numpy as np

out=Path(__file__).resolve().parents[1]/'out'/('blocks' if '--blocks' in sys.argv else 'stories')
def features(name):
    def decode(*args):
        return subprocess.check_output(['ffmpeg','-v','error','-xerror','-i',out/f'{name}.mp4',*args,'-'])
    vid=decode('-vf',r'select=eq(mod(n\,720)\,0)+eq(mod(n\,720)\,359)+eq(mod(n\,720)\,719),scale=90:160:flags=area','-fps_mode','passthrough','-pix_fmt','gray','-f','rawvideo')
    pcm=decode('-vn','-ac','1','-ar','8000','-f','s16le')
    pic=np.frombuffer(vid,np.uint8).astype(float).reshape(-1,3,14400)
    audio=np.frombuffer(pcm,'<i2')[:len(pic)*96000].astype(float).reshape(-1,96000)
    return pic,audio

for lang in ('EN','RU'):
    pic,audio=features('Stories-'+lang)
    assert len(pic)==10
    for i in range(10):
        name=f'{lang}{i+1:02}'
        ref,track=features(name)
        err=np.abs(pic[i]-ref[0]).mean(axis=1).max()
        corr=np.corrcoef(audio[i],track[0])[0,1]
        print(name,round(err,2),round(corr,4))
        assert err<6 and corr>.92
