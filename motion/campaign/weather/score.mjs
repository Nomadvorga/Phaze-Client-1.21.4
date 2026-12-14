import {copyFileSync, mkdirSync, writeFileSync} from 'node:fs';
import {fileURLToPath} from 'node:url';
process.chdir(fileURLToPath(new URL('.',import.meta.url)));
mkdirSync('public',{recursive:true});
for(const file of ['mark.png','archivo-black.woff2','paper.png']) copyFileSync('../../public2d/'+file,'public/'+file);
const sr=48000,n=12*sr, channels=[new Float64Array(n),new Float64Array(n)],tau=2*Math.PI;
let seed=895;
const noise=()=>2*(seed=seed*16807%2147483647)/2147483647-1;
function add(start,len,pan,fn){
 const offset=Math.round(sr*start);
 for(let i=0;i<len*sr && offset+i<n;i++){
  const x=fn(i/sr);
  channels[0][offset+i]+=x*Math.sqrt(1-pan);channels[1][offset+i]+=x*Math.sqrt(1+pan);
 }
}
function tine(time,key,vol,pan=0){
 const w=tau*440*2**((key-69)/12);
 add(time,3,pan,t=>vol*(1-Math.exp(-220*t))*Math.exp(-2.1*t)*(Math.sin(w*t+.45*Math.exp(-9*t)*Math.sin(2*w*t))+.28*Math.sin(2.004*w*t)+.17*Math.sin(3.98*w*t)*Math.exp(-6*t)));
}
// Six bars, felt keys over a slow swell of bowed fifths.
[[38,57,62,65,69],[34,53,60,62,65],[41,57,60,65,67],[36,55,60,64,67],[34,53,57,62,65],[41,53,60,65,69]].forEach(([bass,...keys],bar)=>{
 const at=bar*2;
 for(const side of [-1,1]) add(at,3.8,side*.74,t=>.045*Math.sin(Math.PI*t/3.8)**2* [bass,bass+12,...keys].reduce((sum,k,i)=>sum+Math.sin(tau*t*440*2**((k-69+side*.042)/12))*(i<2?1:.38),0));
 tine(at,bass,.21);keys.forEach((k,i)=>tine(at+i*.045,k,.083,i*.24-.4));
 if(bar>0 && bar<5) [1,3,2].forEach((i,j)=>tine(at+1+j*.25,keys[i],.066,.3));
});
[[0,77],[.75,76],[1,72],[2.5,74],[3,77],[3.75,79],[4,81],[5,77],[5.5,76],[6,79],[6.75,84],[7.5,79],[8,81],[8.25,84],[9,77],[9.75,76],[10,77],[10.5,84]].forEach(([t,k])=>tine(t,k,.125,-.16));
for(const a of channels)for(let i=16800;i<n;i++)a[i]+=a[i-16800]*.23;
for(const side of [-1,1]){
 let low=0;
 add(0,3.2,side,t=>{low+=.26*(noise()-low);return low*.12*Math.min(1,3.2-t)});
 for(let i=0;i<90;i++){const at=(noise()+1)*1.43,hz=500+300*noise();add(at,.13,noise(),t=>.028*Math.sin(tau*hz*t*(1+3*t))*Math.exp(-40*t))}
}
for(const at of [2.5,5,7.95,9.5]){
 let low=0;add(at-.35,.65,0,t=>{low+=.075*(noise()-low);return .39*low*Math.sin(Math.PI*t/.65)**3});
 add(at,.22,0,t=>.19*Math.sin(tau*(420*t-780*t*t))*Math.exp(-24*t));
}
for(const at of [3.48,3.66,4.13])add(at,.145,.5,t=>.046*Math.sin(tau*t*(1540+3600*t))*Math.sin(Math.PI*t/.145)**2);
for(const [at,key] of [[7.96,89],[8.09,93],[9.53,84]])tine(at,key,.09,.2);
const b=Buffer.alloc(44+n*4);b.write('RIFF');b.writeUInt32LE(b.length-8,4);b.write('WAVEfmt ',8);b.writeUInt32LE(16,16);b.writeUInt16LE(1,20);b.writeUInt16LE(2,22);b.writeUInt32LE(sr,24);b.writeUInt32LE(sr*4,28);b.writeUInt16LE(4,32);b.writeUInt16LE(16,34);b.write('data',36);b.writeUInt32LE(n*4,40);
for(let i=0;i<n;i++)for(let c=0;c<2;c++)b.writeInt16LE(Math.round(31200*Math.tanh(channels[c][i]*1.65)*Math.min(1,i/900,(n-i)/22000)),44+4*i+2*c);
writeFileSync('public/lake.wav',b);
