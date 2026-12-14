import fs from 'node:fs';
const R=48000,S=Math.sin,T=Math.PI*2;
fs.mkdirSync(new URL('public/',import.meta.url),{recursive:true});
for(const ru of [false,true]){
 const a=new Float32Array(R*12);let seed=45;
 const noise=()=>((seed=seed*16807%2147483647)/1073741824-1);
 function play(start,len,fn){let k=Math.round(start*R);for(let i=0;i<len*R&&i+k<a.length;i++)if(i+k>=0)a[i+k]+=fn(i/R)*Math.min(1,i/60,(len*R-i)/600)}
 function note(t,n,len,v,kind=0){const w=440*T*2**((n-69)/12);play(t,len,x=>v*Math.exp(-x*(kind===2?1:3.8)/len)*(kind===2?Math.min(1,x*4):1)*(S(w*x+(.3+kind*.2)*S(w*x*2.001))+.23*S(1.004*w*x)+.17*S(w*x*3.01)))}
 const chords=ru?[[50,57,61,66],[45,52,59,64],[47,54,57,62],[43,50,59,62],[50,57,61,64]]:[[41,48,56,60],[44,51,58,63],[37,44,53,60],[39,46,55,58],[41,48,56,63],[41,48,56,60]];
 const b=ru?.6:.5;
 for(let j=0;j<chords.length;j++){
  const c=chords[j],t=j*b*4;
  c.forEach((p,i)=>note(t+i*.033,p,4.4*b,.062,2));
  (ru?[1,2,3,2,3,1,2,3]:[3,2,1,3,2,3,1,2]).forEach((k,i)=>{if(ru||i%3!==1)note(t+i*b/2,c[k]+12+(i===5?12:0),ru?1.18:.42,.103,1)});
  for(let i=0;i<4;i++){
   let u=t+i*b;
   if(!ru||i%2===0)play(u,.32,x=>.46*S(T*(48*x+2.2*(1-Math.exp(-34*x))))*Math.exp(-13*x));
   note(u+(ru?0:.19),c[0]-12+(i===3?7:0),b*.78,.22);
   if(i%2)play(u,.18,x=>.15*(noise()+.5*S(1240*x))*Math.exp(-24*x));
   play(u+b/2,.09,x=>.072*noise()*Math.exp(-40*x));
  }
 }
 for(const t of (ru?[0,2.4,4.8,7.2,9.6]:[0,2,4,6,8,10])){
  let low=0;play(t-.22,.53,x=>{low+=.09*(noise()-low);return .55*low*S(Math.PI*x/.53)**2});
  if(ru)for(let i=0;i<3;i++)play(t+.09*i,.3,x=>.1*S(T*(410+130*i)*x*(1+.95*x))*Math.exp(-15*x));
  else [84,91,96].forEach((p,i)=>note(t+i*.052,p,.68,.102,1));
 }
 const buf=Buffer.alloc(44+2*a.length);buf.write('RIFF');buf.writeUInt32LE(buf.length-8,4);buf.write('WAVEfmt ',8);buf.writeUInt32LE(16,16);buf.writeUInt16LE(1,20);buf.writeUInt16LE(1,22);buf.writeUInt32LE(R,24);buf.writeUInt32LE(2*R,28);buf.writeUInt16LE(2,32);buf.writeUInt16LE(16,34);buf.write('data',36);buf.writeUInt32LE(a.length*2,40);
 a.forEach((x,i)=>buf.writeInt16LE(Math.round(30200*Math.tanh(x*1.28)*Math.min(1,(a.length-i)/19000)),44+i*2));fs.writeFileSync(new URL(`public/${ru?'lake':'runway'}.wav`,import.meta.url),buf)
}
