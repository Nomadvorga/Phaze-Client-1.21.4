"""Join ten shorts per language with consistent encoding and aligned audio."""
from pathlib import Path
import json, subprocess, sys

out=Path(__file__).resolve().parents[1]/'out'/('blocks' if '--blocks' in sys.argv else 'stories')
def run(*args):
    return subprocess.check_output(args,cwd=out)

for lang in ('EN','RU'):
    inputs=[]
    pcm=out/'review'/f'{lang}.pcm'
    with pcm.open('wb') as track:
        for i in range(1,11):
            name=f'{lang}{i:02}.mp4'
            inputs.extend(['-threads','2','-i',name])
            data=run('ffmpeg','-v','error','-i',name,'-vn','-ar','48000','-ac','2','-af','loudnorm=I=-16:TP=-1.5:LRA=9,aresample=48000,apad,atrim=end_sample=576000','-f','s16le','-')
            assert len(data)==576000*4
            track.write(data)
    dst=f'Stories-{lang}.mp4'
    filters=''.join(f'[{i}:v]setsar=1,format=yuv420p,settb=1/60,setpts=N[v{i}];' for i in range(10))
    filters+=''.join(f'[v{i}]' for i in range(10))+'concat=n=10:v=1:a=0,settb=1/60,setpts=N[video]'
    run('ffmpeg','-v','error','-y',*inputs,'-f','s16le','-ar','48000','-ac','2','-i',pcm,'-filter_complex',filters,'-map','[video]','-map','10:a','-r','60','-c:v','libx264','-preset','veryfast','-threads','8','-crf','17','-pix_fmt','yuv420p','-c:a','aac','-b:a','256k','-movflags','+faststart',dst)
    info=json.loads(run('ffprobe','-v','error','-show_streams','-of','json',dst))['streams']
    assert int(info[0]['nb_frames'])==7200 and all(abs(float(s['duration'])-120)<.05 for s in info)
    run('ffmpeg','-v','error','-xerror','-threads','4','-i',dst,'-f','null','-')
    print(dst,flush=True)
    pcm.unlink()
