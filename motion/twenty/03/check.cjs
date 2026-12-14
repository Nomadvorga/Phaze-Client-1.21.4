const {execFileSync}=require('node:child_process');
const name=process.argv[2];
const path=`${__dirname}/../../out/${name}.mp4`;
if(process.argv.includes('--finish')){
 const temp=`${__dirname}/${name}-trim.mp4`;
 execFileSync('ffmpeg',['-v','error','-y','-i',path,'-i',`${__dirname}/public/${name.slice(0,2).toLowerCase()}.wav`,'-map','0:v','-map','1:a','-c:v','copy','-c:a','aac','-b:a','192k','-movflags','+faststart','-t','12',temp]);
 require('node:fs').renameSync(temp,path);
}
const {streams,format}=JSON.parse(execFileSync('ffprobe',['-v','error','-show_streams','-show_format','-of','json',path]));
console.log(name,format.duration,streams.map(({codec_name,width,height,r_frame_rate,nb_frames,duration})=>({codec_name,width,height,r_frame_rate,nb_frames,duration})));
execFileSync('ffmpeg',['-v','error','-y','-threads','2','-i',path,'-vf',`select='eq(n,36)+eq(n,139)+eq(n,178)+eq(n,229)+eq(n,275)+eq(n,345)+eq(n,403)+eq(n,510)+eq(n,650)',scale=234:416,tile=3x3`,'-frames:v','1',`${__dirname}/${name}.png`]);
const audio=execFileSync('ffmpeg',['-v','error','-i',path,'-vn','-ac','1','-f','s16le','pipe:1'],{maxBuffer:2000000});
let peak=0,total=0;
for(let i=0;i<audio.length;i+=2){const v=audio.readInt16LE(i)/32768;peak=Math.max(peak,Math.abs(v));total+=v*v;}
console.log({peak,rms:Math.sqrt(total*2/audio.length)});
