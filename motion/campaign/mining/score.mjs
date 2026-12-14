import {copyFileSync,mkdirSync,writeFileSync} from 'node:fs';
import {fileURLToPath} from 'node:url';
process.chdir(fileURLToPath(new URL('.',import.meta.url)));
mkdirSync('public',{recursive:true});
for(const file of ['mark.png','archivo-black.woff2','silkscreen.woff2'])copyFileSync('../../public2d/'+file,'public/'+file);
copyFileSync('../../node_modules/@fontsource/anton/files/anton-latin-400-normal.woff2','public/anton.woff2');
const sr=48000,n=12*sr,L=new Float64Array(n),R=L.slice(),tau=Math.PI*2;
let seed=68;
const noise=()=>((seed=Math.imul(1664525,seed)+1013904223>>>0)/2147483648-1);
const sin=x=>Math.sin(tau*x), hz=k=>440*2**((k-69)/12);
function play(frame,len,amp,fn,pan=0){
  for(let i=0,j=Math.round(frame*800);i<len*sr&&j<n;i++,j++){
    let x=amp*fn(i/sr,i/(len*sr))*Math.min(1,(len*sr-i)/350);
    L[j]+=x*(1-pan);R[j]+=x*(1+pan);
  }
}
function gem(f,key,v=.16,p=0){
  for(let j=0;j<4;j++)play(f+j*8,1.1,v*.36**j,t=>Math.min(1,t*520)*Math.exp(-6*t)*(sin(hz(key)*t)+.35*sin(hz(key)*2.01*t)+.22*sin(hz(key)*3.95*t)),j%2?-.5:p);
}
// 180 BPM. Sixteenth-note pulse synth over a half-time break.
for(let q=0;q<144;q++){
  const f=q*5,b=q%16,bar=q>>4,root=[38,34,38,36,34,36,38,41,38][bar];
  if(f>=155&&f<210||f>690)continue;
  if([0,6,10,14].includes(b)){
    play(f,.28,.6,t=>sin(49*t+2.8*(1-Math.exp(-48*t)))*Math.exp(-14*t));
    play(f,.19,.28,t=>Math.tanh(1.8*sin(hz(root+(b===14?12:0))*t))*Math.min(1,t*46)*Math.exp(-6*t));
  }
  if(b===8||b===15&&bar%2){
    play(f,.22,b===8?.31:.13,t=>(noise()+sin(184*t+.65*(1-Math.exp(-110*t)))*Math.exp(-17*t))*Math.exp(-17*t));
  }
  let prev=0;
  if(q%2===0||b>12)play(f,b===6?.115:.046,.073,t=>{const a=noise(),x=a-prev;prev=a;return x*Math.exp(-t*(b===6?31:75))},b%4?.38:-.3);
  const key=root+24+[0,7,12,15,19,12,7,12][b>>1]+([36,41,34].includes(root)&&b===6?1:0);
  if(q%2===0)play(f,.135,.105,t=>Math.min(1,t*500)*Math.exp(-16*t)*(Math.tanh(3*sin(t*hz(key)))+.38*sin(t*hz(key)*2.006)),.32*sin(q/9));
  if(b===0||b===12)gem(f, [81,77,81,79,77,79,81,84,81][bar]-(b===12?5:0),.125,.23);
}
for(const f of [15,55,95,135]){
  play(f-10,.165,.14,(t,x)=>noise()*x*x,-.25);
  play(f,.32,.43,t=>(noise()+sin(112*t+1.2*(1-Math.exp(-71*t))))*Math.exp(-25*t));
  for(let j=0;j<6;j++)play(f+2+j*1.5,.08,.14,t=>noise()*Math.exp(-75*t),noise()*.7);
  gem(f,86,.16,.3);
}
gem(160,92,.43);gem(164,99,.19);
for(const f of [280,400,480,560]){
  play(f-16,.43,.15,(t,x)=>noise()*Math.sin(Math.PI*x)**5,.15);
  play(f,.45,.36,t=>sin(48*t+2*(1-Math.exp(-25*t)))*Math.exp(-9*t));
}
play(480,.12,.32,t=>(sin(920*t)+noise())*Math.exp(-52*t));
for(const f of [480,560,640])[74,81,86,89].forEach((k,i)=>gem(f+i*5,k,.2,.2));
const wav=Buffer.alloc(44+4*n);
wav.write('RIFF');wav.writeUInt32LE(wav.length-8,4);wav.write('WAVEfmt ',8);
[16,0,1,2,48000,0,60928,2,4,16].forEach((x,i)=>wav.writeUInt16LE(x,16+2*i));
wav.write('data',36);wav.writeUInt32LE(4*n,40);
for(let i=0;i<n;i++)for(let j=0;j<2;j++)wav.writeInt16LE(Math.round(28200*Math.tanh((j?R:L)[i]*1.45)*Math.min(1,(n-i)/18800)),44+4*i+j*2);
writeFileSync('public/vein.wav',wav);
