import fs from 'node:fs';
import {fileURLToPath} from 'node:url';
process.chdir(fileURLToPath(new URL('.',import.meta.url)));
fs.mkdirSync('public',{recursive:true});
for(const asset of ['mark.png','silkscreen.woff2','archivo-black.woff2']) fs.copyFileSync('../../public2d/'+asset,'public/'+asset);
const rate=48000, mix=new Float64Array(rate*12), tau=2*Math.PI;
let seed=90210;
function sound(frame,duration,hz,end,amp,wave='sin',pan=0){
  let phase=0,noise=0;
  for(let i=0;i<duration*rate;i++){
    const t=i/rate,u=t/duration,k=frame*800+i;
    if(k>=mix.length) break;
    phase+=(end+(hz-end)*(1-u)**3)/rate;
    const s=Math.sin(phase*tau);
    if(wave==='noise'&&i%3===0) noise=(seed=seed*16807%2147483647)/1073741824-1;
    const v=wave==='noise'?noise:wave==='chip'?Math.tanh(3*s)*.78+.22*Math.sin(phase*tau*2):wave==='tri'?Math.asin(s)*.64:s;
    mix[k]+=v*amp*Math.min(1,t*450)*(1-u)**(wave==='noise'?3:1.4);
  }
}
const freq=n=>440*2**((n-69)/12);
function note(f,n,d,a,w='chip'){const h=freq(n);sound(f,d,h*1.005,h,a,w)}
const roots=[38,34,41,36,38,43,45,38];
const melody=[74,77,81,0,84,81,77,76,74,0,77,81,86,0,84,81,81,0,79,77,0,76,77,0,72,76,79,84,0,79,76,72,74,81,86,0,89,88,86,81,79,82,86,89,91,0,89,86,85,81,76,81,85,88,93,0,86,0,81,86];
for(let j=0;j<60;j++){
  const f=j*12,r=roots[j>>3],quiet=f>=120&&f<288;
  if(j%2===0){
    if(!quiet)sound(f,.22,170,46,.43);
    if(j%4===2){sound(f,.15,0,0,.21,'noise');sound(f,.09,250,155,.14)}
    note(f,r,.32,quiet?.12:.31,'tri');
  }else note(f,r+12,.14,.14,'tri');
  sound(f+6,.055,0,0,.08,'noise');
  if(melody[j]){note(f,melody[j],.18,quiet?.055:.132);note(f+18,melody[j],.21,.034,'tri')}
  if(j%4===1)for(const n of [12,[38,43].includes(r)?15:16,19])note(f,r+n,.26,.076,'tri');
}
for(let f=0;f<288;f+=48){sound(f,.21,118,51,.57);sound(f+9,.17,102,44,.43)}
for(const f of [0,120,288,480,576]){sound(f,.16,300,980,.16);sound(f+6,.16,720,1420,.082)}
for(const f of [312,336,360])sound(f,.13,280,640,.18);
for(const f of [408,432,456])for(let j=0;j<4;j++){sound(f+j*2,.085,0,0,.39,'noise');sound(f+j*2,.07,500-j*55,86,.19)}
for(const f of [480,576,624]) [74,78,81,86].forEach((n,i)=>note(f+i*4,n,.46,.22,'tri'));
const wav=Buffer.alloc(44+mix.length*2);
wav.write('RIFF');wav.writeUInt32LE(wav.length-8,4);wav.write('WAVEfmt ',8);wav.writeUInt32LE(16,16);wav.writeUInt16LE(1,20);wav.writeUInt16LE(1,22);wav.writeUInt32LE(rate,24);wav.writeUInt32LE(rate*2,28);wav.writeUInt16LE(2,32);wav.writeUInt16LE(16,34);wav.write('data',36);wav.writeUInt32LE(wav.length-44,40);
mix.forEach((x,i)=>wav.writeInt16LE(Math.round(30400*Math.tanh(1.54*x)*Math.min(1,(mix.length-i)/9200)),44+i*2));
fs.writeFileSync('public/survival.wav',wav);
