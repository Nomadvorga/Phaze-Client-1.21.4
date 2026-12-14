const fs=require('fs');fs.mkdirSync(__dirname+'/public',{recursive:true});
for(const ru of [false,true]){
 const sr=48000,n=sr*12,a=new Float32Array(n),b=Buffer.alloc(n*2+44);let seed=93;
 function voice(s,h,d,v,k='pluck'){
  for(let i=0,j=Math.round(sr*s);i<sr*d&&i+j<n;i++){
   const t=i/sr,p=6.283185*h*t,r=t/d,noise=(seed=seed*16807%2147483647)/1073741824-1;
   let x=Math.sin(p)+.23*Math.sin(2.003*p)+.1*Math.sin((ru?4.01:3)*p);
   if(k==='kick')x=Math.sin(p+15*(1-Math.exp(-33*t)));
   if(k==='tap')x=.6*noise+Math.sin(p+2*Math.sin(p*.43));
   if(k==='spark')x=Math.sin(p*(1+.27*r))+.4*Math.sin(p*2);
   if(k==='hat')x=noise;
   a[i+j]+=x*v*Math.min(1,t/(k==='pad'?.15:.003))*Math.exp(-r*(k==='pad'?1:5))*Math.min(1,(1-r)*8);
  }
 }
 const hz=m=>440*2**((m-69)/12);
 const chords=ru?[[50,57,64,66,69],[47,54,62,66,69],[43,50,59,62,69],[45,52,61,64,71],[50,57,62,66,73]]:[[41,48,57,60,64],[45,52,60,64,67],[38,45,53,60,65],[43,50,59,62,65],[41,48,57,60,67],[48,55,60,64,72]];
 chords.forEach((c,j)=>{
  const beat=ru?.6:.5,s=j*beat*4;
  c.forEach((m,i)=>voice(s+.018*i,hz(m),beat*4.5,.049,'pad'));
  for(let i=0;i<8;i++){
   const t=s+i*beat/2,m=c[(ru?[2,3,4,3,1,2,4,3]:[1,3,2,4,1,2,4,3])[i]];
   voice(t,hz(m+12),ru?1.45:.52,i%3?.085:.14);voice(t+.375,hz(m+12),.6,.023);
   if(i%4===0||(!ru&&i===5))voice(t,hz(c[0]-12),.96,.21);
   if(!ru){if(i%2===0)voice(t,49,.32,.25,'kick');voice(t,1,.09,.043,'hat');if(i%4===2)voice(t,192,.17,.088,'tap')}
  }
 });
 if(ru)[120,270,420,570].forEach((f,j)=>{[0,7,12].forEach((m,i)=>voice(f/60+i*.063,hz(79+j+m),.49,.089,'spark'));for(let i=0;i<7;i++)voice(f/60-.32+.04*i,1,.16,.008+i*.004,'hat')});
 else {for(const f of [120,210,540])voice(f/60,670,.31,.13,'spark');for(let f=240;f<=480;f+=30){voice(f/60,124,.21,.3,'tap');voice(f/60,390+f,.12,.09)}}
 b.write('RIFF');b.writeUInt32LE(n*2+36,4);b.write('WAVEfmt ',8);[16,1,1,sr,sr*2,2,16].forEach((x,i)=>b.writeUIntLE(x,[16,20,22,24,28,32,34][i],[4,2,2,4,4,2,2][i]));b.write('data',36);b.writeUInt32LE(n*2,40);
 a.forEach((x,i)=>b.writeInt16LE(Math.round(29700*Math.tanh(x*1.45)*Math.min(1,(n-i)/18000)),44+2*i));fs.writeFileSync(__dirname+'/public/'+(ru?'grove':'arch')+'.wav',b)
}
