const fs=require('fs');fs.mkdirSync(__dirname+'/sound',{recursive:true});
for(const ru of [false,true]){
 const sr=48000,a=new Float32Array(sr*12),pi=2*Math.PI;let seed=82;
 function play(at,d,f,v,k='bell',slide=0){for(let i=0;i<d*sr;i++){
 const t=i/sr,x=t/d,p=pi*(f*t+slide*t*x/2),s=Math.sin(p),n=(seed=seed*16807%2147483647)/1073741824-1;
 const w=k==='kick'?Math.sin(pi*(48*t+3*(1-Math.exp(-52*t)))):k==='hat'?n:k==='air'?n*Math.sin(Math.PI*x):k==='bass'?s+.3*Math.sin(2*p):k==='chip'?Math.tanh(3*s):s+.42*Math.sin(2.01*p)+.17*Math.sin(4*p);
 a[Math.round(at*sr)+i]+=v*w*Math.min(1,i/100)*Math.pow(1-x,k==='air'?1:k==='bass'?0.65:3);
 }}
 const beat=ru?.6:.5,hz=m=>440*2**((m-69)/12);
 for(let j=0;j<(ru?20:24);j++){
 const root=(ru?[38,34,41,36,38]:[41,44,39,37,41,44])[j>>2],t=j*beat;
 play(t,.56,hz(root),.24,'bass');if(!ru||j%2===0)play(t,.31,0,.36,'kick');if(j%2)play(t,.21,0,.14,'hat');play(t+beat*.5,.12,0,.068,'hat');
 for(let i=0;i<2;i++){let m=root+24+(ru?[0,7,12,15,14,7,3,10]:[12,7,0,7,10,12,15,7])[j%4*2+i];play(t+i*beat*.5,ru?.86:.29,hz(m),ru?.128:.095,ru?'bell':'chip');play(t+i*beat*.5+.225,.39,hz(m+12),.034)}
 }
 if(ru){for(const t of [.4,2.4,5.4,7.8,9.6]){play(t,.22,450,.27,'bell',370);play(t+.12,.59,1100,.15)}for(let i=0;i<5;i++){play(4.2+.24*i,.21,175+i*37,.32,'bass',-90);play(4.2+.24*i,.093,0,.14,'hat')}}
 else{play(1.68,.38,0,.24,'air');play(2,.45,185,.46,'kick');play(2,.33,0,.31,'hat');for(const t of [2.5,4,6,9]){play(t,.19,340,.29,'chip',490);play(t+.1,.61,990,.17)}play(5.8,.36,0,.19,'air')}
 const b=Buffer.alloc(44+a.length*2);b.write('RIFF');b.writeUInt32LE(b.length-8,4);b.write('WAVEfmt ',8);[16,65537,sr,sr*2,1048578].forEach((x,i)=>b.writeUInt32LE(x,16+i*4));b.write('data',36);b.writeUInt32LE(a.length*2,40);a.forEach((x,i)=>b.writeInt16LE(31000*Math.tanh(x*1.55)*Math.min(1,(a.length-i)/16500),44+i*2));fs.writeFileSync(__dirname+'/sound/'+(ru?'RU':'EN')+'.wav',b);
}
