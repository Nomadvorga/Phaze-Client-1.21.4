const fs=require('fs');process.chdir(__dirname);fs.mkdirSync('public',{recursive:true});
const rate=48000, tau=2*Math.PI, S=Math.sin;
for(const ru of [false,true]){
 const mix=new Float32Array(rate*12*2);let seed=728;
 function sound(frame,len,vol,fn,pan=0){
  for(let i=0;i<len*rate;i++){
   const t=i/rate,k=2*(Math.round(frame*800)+i),v=vol*fn(t,t/len)*Math.min(1,i/60,(len*rate-i)/460);
   mix[k]+=v*(1-pan);mix[k+1]+=v*(1+pan);
  }
 }
 const noise=()=>2*(seed=seed*16807%2147483647)/2147483647-1;
 function note(f,m,d,v,p=0,bell=false){const w=tau*440*2**((m-69)/12);sound(f,d,v,(t,x)=>Math.exp(-4*x)*(S(w*t+(bell?2:.56)*Math.exp(-12*t)*S(w*t*(bell?3.01:2)))+.24*S(w*2.004*t)),p)}
 const beat=ru?36:30;
 for(let j=0;j<720/beat;j++){
  let f=j*beat, root=(ru?[41,45,38,43,41]:[38,34,41,36,38,45])[j>>2];
  if(!ru&&j===5)continue;
  if(!ru||j%4!==3)sound(f,.33,.58,t=>Math.exp(-12*t)*S(tau*(49*t-2.1*Math.exp(-52*t))));
  if(j%2)for(let k=0;k<3;k++)sound(f+k*.78,.14,.18,(t,x)=>noise()*Math.exp(-5*x),k*.3-.3);
  for(let k=0;k<4;k++)sound(f+k*beat/4,k===2?.117:.041,k===2?.135:.055,(t,x)=>noise()*Math.exp(-4*x),k%2?.45:-.45);
  note(f+beat*.22,root,.5,.38);if(j%2)note(f+beat*.76,root+12,.18,.24);
  if(ru){for(const m of [12,19, j>>2===0||j>=16?28:27,34])note(f+(j%2?18:0),root+m,.85,.105,m%2?.35:-.35);}
  for(let k=0;k<2;k++){const n=(ru?[31,0,36,38,0,34,31,26]:[24,36,0,31,27,0,36,31])[(2*j+k)%8];if(n)note(f+k*beat/2,root+n,ru?.56:.24,.16,k?.3:-.3,ru)}
 }
 for(const f of ru?[108,180,360,468,540]:[60,120,150,300,420,540]){
  sound(f-13,.31,.19,(t,x)=>noise()*S(Math.PI*x)**3*S(tau*(190*t+1100*t*t)));
  if(ru){for(const k of [0,3])sound(f+k,.055,.5,(t,x)=>Math.exp(-5*x)*(noise()+S(4050*t)));[81,88,93].forEach((m,i)=>note(f+i*4,m,.55,.19,i*.45-.5,true))}
  else if(f===150){[0,10,21].forEach((k,i)=>note(f+k,88,.74,.48/(i+1),0,true))}
  else if(f<150)sound(f,.15,.48,t=>S(1700*t-3700*t*t)*Math.exp(-18*t));
  else [74,81,86].forEach((m,i)=>note(f+i*5,m,.65,.31,i*.3-.3,true));
 }
 const b=Buffer.alloc(44+mix.length*2);b.write('RIFF');b.writeUInt32LE(b.length-8,4);b.write('WAVEfmt ',8);[16,131073,rate,rate*4,1048580].forEach((n,i)=>b.writeUInt32LE(n,16+4*i));b.write('data',36);b.writeUInt32LE(b.length-44,40);
 mix.forEach((v,i)=>b.writeInt16LE(29100*Math.tanh(v*1.35)*Math.min(1,(mix.length-i)/29000),44+2*i));fs.writeFileSync(`public/${ru?'silk':'clutch'}.wav`,b);
}
