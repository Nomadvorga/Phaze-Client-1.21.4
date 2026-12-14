import {mkdirSync,writeFileSync} from 'node:fs';
mkdirSync('sound',{recursive:true});
const sr=48000, tau=Math.PI*2, sin=Math.sin;
for(const sea of [false,true]){
 const mix=new Float32Array(12*sr);
 let seed=98721;
 const noise=()=> (seed=seed*16807%2147483647)/1073741824-1;
 function play(start,len,amp,fn){for(let i=0,j=Math.round(start*sr);i<len*sr&&j+i<mix.length;i++)mix[i+j]+=amp*Math.min(1,i/60,(len*sr-i)/500)*fn(i/sr,i/sr/len)}
 function note(at,key,len,amp,soft=false){let hz=440*2**((key-69)/12);play(at,len,amp,(t,u)=>{let x=t*tau*hz;return Math.exp(-u*(soft?2:3))*(sin(x)+.32*sin(x*2.003)+.18*sin(x*(sea?3.01:3))+(sea?0:.19*sin(5*x)))})}
 const beat=sea?.6:.4;
 for(let b=0;b<12/beat;b++){
  let at=b*beat, root=(sea?[38,34,41,36,38]:[29,29,32,27,29,32,36,29])[Math.floor(b/4)];
  if(sea){
   if(b%4===0)for(let n of [0,7,12])note(at,root+n,2.7,.112,true);
   let m=[74,76,77,81,77,74,70,72,69,72,77,81,79,76,72,67,74,81,86,81][b];
   note(at,m,1.28,.16,true);note(at+.3,root+19,.65,.085);note(at+.45,m,1,.04);
   if(b%2===0)play(at,.46,.2,t=>sin(tau*(78*t-18*t*t))*Math.exp(-8*t));
  }else{
   play(at,.29,.48,t=>sin(tau*(48*t+2.1*(1-Math.exp(-48*t))))*Math.exp(-11*t));
   if(b%2)play(at,.16,.21,t=>(noise()+sin(1180*t)*.6)*Math.exp(-21*t));
   for(let k of [0,.5,.75]){note(at+k*beat,root+(k===.75?12:0),.16,.22);play(at+k*beat,.062,.095,t=>noise()*Math.exp(-52*t))}
   for(let k of [0,1]){let m=root+24+[0,7,12,15,19,12,7,10][b%4*2+k];note(at+k*.2,m,.21,.115);note(at+k*.2+.3,m,.16,.035)}
  }
 }
 if(sea){let smooth=0;play(0,12,.22,t=>(smooth=.96*smooth+.04*noise())*(.65+.35*sin(2.8*t)))}
 for(let a of sea?[0,2.4,5.4,9]:[0,2.4,4.8,7.2,9.6]){
  let lp=0;play(Math.max(0,a-.3),.62,.23,(t,u)=>{lp=.81*lp+.19*noise();return sin(Math.PI*u)**3*(lp+sin(tau*(sea?500*t-280*t*t:105*t+420*t*t))*.45)});
  if(sea){for(let k=0;k<6;k++)play(a+k*.12,.04,.11,t=>(noise()+sin(t*8300))*Math.exp(-120*t));note(a+.72,93,.8,.09)}
  else play(a,.19,.19,t=>sin(tau*(940*t-1700*t*t))*Math.exp(-23*t));
 }
 const data=Buffer.alloc(44+mix.length*2);data.write('RIFF');data.write('WAVEfmt ',8);data.write('data',36);
 for(let [i,n] of [[4,data.length-8],[16,16],[24,sr],[28,sr*2],[40,data.length-44]])data.writeUInt32LE(n,i);
 for(let [i,n] of [[20,1],[22,1],[32,2],[34,16]])data.writeUInt16LE(n,i);
 mix.forEach((v,i)=>data.writeInt16LE(29500*Math.tanh(v*(sea?1.65:1.15))*Math.min(1,(mix.length-i)/15000),44+i*2));
 writeFileSync(`sound/${sea?'RU':'EN'}.wav`,data);
}
