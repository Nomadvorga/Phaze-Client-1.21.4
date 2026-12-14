import {mkdirSync,copyFileSync,writeFileSync} from 'node:fs';
import {fileURLToPath} from 'node:url';
process.chdir(fileURLToPath(new URL('.',import.meta.url)));
mkdirSync('public',{recursive:true});
for(const f of ['mark.png','archivo-black.woff2','silkscreen.woff2'])copyFileSync('../../public2d/'+f,'public/'+f);
const rate=48000,L=rate*12,a=new Float32Array(L),b=new Float32Array(L),tau=Math.PI*2,s=Math.sin;
let seed=73;
function play(start,dur,amp,pan,fn){
 let lp=0;
 for(let i=0,k=Math.round(start*rate);i<dur*rate&&k<L;i++,k++){
  seed=(Math.imul(1664525,seed)+1013904223)>>>0;
  const n=seed/2147483648-1,t=i/rate;lp+=.09*(n-lp);
  const v=fn(t,n,lp)*amp*Math.min(1,i/65,(dur-t)*60);
  a[k]+=v*(1-pan);b[k]+=v*(1+pan);
 }
}
function bell(t,m,v,p=0){const w=tau*440*2**((m-69)/12);
 play(t,1.25,v,p,x=>Math.exp(-5*x)*(s(w*x)+.35*s(w*x*2.007)+.29*s(w*x*3.97)*Math.exp(-14*x)));
}
const chords=[[38,57,60,65,69],[34,53,57,62,65],[41,57,60,65,72],[36,55,62,64,67],[34,53,57,62,69],[38,57,62,65,74]];
chords.forEach(([r,...c],j)=>{
 const t=j*2;
 c.forEach((m,i)=>{const w=tau*440*2**((m-69)/12);play(t,2.3,.041,(i-1.5)*.33,x=>Math.min(1,x*6,2.3-x)*(s(w*x)+.55*s(w*1.004*x)));});
 [0,.75,1,1.625].forEach((d,i)=>play(t+d,i%2?.24:.52,.24,0,x=>{let q=x*tau*440*2**((r-69+(i===3?12:0))/12);return (s(q)+.32*s(2*q))*Math.exp(-4*x)}));
 [2,3,1,0,2,1,3,2].forEach((k,i)=>{if(i!==3&&i!==6)bell(t+i*.25,c[k]+12,.091,i%2?.32:-.32)});
});
for(let i=0;i<23;i++){
 const t=i*.5;
 if(i%2===0||i===9)play(t,.36,.41,0,x=>s(tau*(48*x+2.2*(1-Math.exp(-51*x))))*Math.exp(-12*x));
 else play(t,.2,.18,0,(x,n,l)=>(.8*n+2*l+.35*s(1210*x))*Math.exp(-17*x));
 play(t+.25,.11,.072,.2,(x,n,l)=>(n-l)*Math.exp(-32*x));
}
for(const [t,p] of [[.5,-.4],[1,.45],[1.5,0],[2.5,-.45],[3.25,.45],[4,0]]){
 play(t,.16,.19,p,x=>s(tau*(940*x-2400*x*x))*Math.exp(-28*x));bell(t,76+Math.round(9*p),.105,p);
}
for(const t of [2.25,5,7,9]){
 play(t-.36,.75,.44,0,(x,n,l)=>l*Math.exp(-Math.abs(x-.36)*9)*s(600*x+4200*x*x));
 play(t,.55,.3,0,x=>s(tau*(72*x+1.7*(1-Math.exp(-39*x))))*Math.exp(-8*x));
}
for(const t of [4,5,7,9,10]) [74,77,81,86,89].forEach((m,i)=>bell(t+i*.071,m,t===4?.1:.145,(i-2)*.28));
for(let i=0;i<9;i++)bell(5.6+i*.135,[81,84,89,93,91,89,88,84,79][i],.08,s(i)*.55);
for(const ch of [a,b])for(let i=14400;i<L;i++)ch[i]+=.175*ch[i-14400];
const buf=Buffer.alloc(44+L*4);buf.write('RIFF');buf.writeUInt32LE(buf.length-8,4);buf.write('WAVEfmt ',8);buf.writeUInt32LE(16,16);buf.writeUInt16LE(1,20);buf.writeUInt16LE(2,22);buf.writeUInt32LE(rate,24);buf.writeUInt32LE(rate*4,28);buf.writeUInt16LE(4,32);buf.writeUInt16LE(16,34);buf.write('data',36);buf.writeUInt32LE(L*4,40);
for(let i=0;i<L;i++)for(let j=0;j<2;j++)buf.writeInt16LE(29500*Math.tanh((j?b:a)[i]*1.65)*Math.min(1,(L-i)/24000),44+4*i+2*j);
writeFileSync('public/score.wav',buf);
