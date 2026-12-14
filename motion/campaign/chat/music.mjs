import {mkdirSync,copyFileSync,writeFileSync} from 'node:fs';
const dir=new URL('./public/',import.meta.url);
mkdirSync(dir,{recursive:true});
for(const name of ['archivo-black.woff2','mark.png'])copyFileSync(new URL('../../../public2d/'+name,dir),new URL(name,dir));
const rate=48000,n=12*rate,a=new Float64Array(n),tau=2*Math.PI;
let seed=123;
const rand=()=>((seed=seed*16807%2147483647)/1073741824-1);
function hit(f,d,v,fn){for(let i=0,j=Math.round(f*800);i<d*rate&&j+i<n;i++)a[j+i]+=v*fn(i/rate,i/rate/d)*Math.min(1,i/50,(d*rate-i)/500)}
function note(f,m,d,v,h=.25){let w=tau*440*2**((m-69)/12);hit(f,d,v,(t,x)=>(Math.sin(w*t+h*Math.sin(2*w*t))+h*Math.sin(w*t*2.002))*Math.exp(-4*x))}
const chords=[[41,60,64,67,69],[45,60,64,67,71],[38,57,60,64,65],[43,59,62,65,69],[41,60,64,67,69],[36,55,60,64,67]];
for(const [b,[root,...ch]] of chords.entries()){
 const start=b*120;
 for(let k=0;k<16;k++){
  const f=start+k*7.5;
  if(f>=690||f>=165&&f<207)continue;
  if([0,6,8,11].includes(k)){
   hit(f,.3,.53,(t,x)=>Math.sin(tau*(49*t+2.6*(1-Math.exp(-53*t))))*Math.exp(-6*x));
   note(f+1,root+(k===11?7:0),.46,.36,.32);
  }
  if(k%8===4)hit(f,.18,.24,(t,x)=>(rand()+.45*Math.sin(1200*t))*Math.exp(-5*x));
  hit(f,.065,k%4===2?.11:.046,(t,x)=>rand()*Math.exp(-6*x));
  if([2,7,10,14].includes(k))ch.forEach(m=>note(f,m,.32,.074));
  if([0,3,6,9,10,14].includes(k)&&b!==1){let m=ch[[0,2,3,1,2,0][[0,3,6,9,10,14].indexOf(k)]]+12;note(f,m,.3,.115,.48);note(f+11.25,m,.24,.034)}
 }
}
for(const [i,f] of [0,15,30,45,60,75,90,105,120,135,150,180,360,390,450,540,600].entries())hit(f,.14,.3,(t,x)=>Math.sin(tau*(310+i%4*55)*t*(.6+x))*Math.exp(-4*x));
for(const f of [165,345,525])hit(f,.36,.13,(t,x)=>rand()*Math.sin(x*Math.PI)**4);
for(const [f,m] of [[180,88],[187,96],[360,76],[367,79],[375,84],[450,81],[458,84],[540,84],[600,79],[660,76],[667,79],[675,84]])note(f,m,.73,.29,.13);
const out=Buffer.alloc(44+n*2);out.write('RIFF');out.write('WAVEfmt ',8);out.write('data',36);
for(const [p,v] of [[4,n*2+36],[16,16],[24,rate],[28,rate*2],[40,n*2]])out.writeUInt32LE(v,p);
for(const [p,v] of [[20,1],[22,1],[32,2],[34,16]])out.writeUInt16LE(v,p);
a.forEach((s,i)=>out.writeInt16LE(Math.round(28800*Math.tanh(s*1.75)*Math.min(1,(n-i)/8000)),44+2*i));
writeFileSync(new URL('chat.wav',dir),out);
