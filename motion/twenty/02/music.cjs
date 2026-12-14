const fs=require('fs');fs.mkdirSync(__dirname+'/media',{recursive:true});
for(const ru of [false,true]){
 const rate=48000,a=new Float32Array(rate*12),tau=Math.PI*2;let seed=431;
 function hit(at,d,f,g,type='key',end=f){let phase=0,lp=0;for(let i=0;i<d*rate;i++){
 const t=i/rate,p=t/d,k=Math.round(at*rate)+i;phase+=tau*(end+(f-end)*(1-p)**5)/rate;
 const noise=(seed=seed*16807%2147483647)/1073741824-1;lp+=.14*(noise-lp);
 let wave=type==='hat'?noise-lp:type==='sweep'?lp*Math.sin(p*Math.PI)*3:type==='drum'?Math.sin(phase)+.32*lp:type==='bass'?Math.tanh(2*Math.sin(phase)):Math.sin(phase+.52*Math.sin(phase*(ru?3:2))*(1-p))+.25*Math.sin(2.01*phase);
 a[k]+=wave*g*Math.min(1,i/75)*(1-p)**(type==='sweep'?0.4:type==='bass'?1:3);
 }}
 const note=n=>440*2**((n-69)/12),b=ru?.375:.5;
 for(let j=0;j<12/b;j++){
 const t=j*b,r=(ru?[38,43,35,40,38,43,33,38]:[41,36,38,34,36,41])[j>>2];
 if(j%4!==3)hit(t,.29,175,.39,'drum',49);
 if(j%2){hit(t,.15,220,.21,'drum',155);hit(t+.009,.16,0,.13,'hat')}
 hit(t+b*.5,.09,0,.09,'hat');hit(t,b*.88,note(r),.23,'bass');
 if(j%4===3)hit(t+b*.5,.17,note(r+7),.16,'bass');
 for(let n of [0,1]){const l=(ru?[12,19,24,null,28,26,null,19]:[24,null,19,24,null,31,26,19])[j%4*2+n];if(l){hit(t+n*b/2,.34,note(r+l),.135);hit(t+n*b/2+.15,.27,note(r+l),.038)}}
 }
 for(const f of ru?[120,195,270,345,555]:[120,300,555])hit(f/60-.24,.31,0,.42,'sweep');
 for(const f of ru?[165,240,315,360,405,450,570]:[240,360,405,450,570]){
 const t=f/60;if(!ru){hit(t,.38,290,.58,'drum',55);hit(t,.19,0,.22,'hat')}
 const n=(ru?74:67)+(f/15%5)*2;hit(t,.32,note(n),.26);hit(t+.075,.42,note(n+7),.19)}
 const buf=Buffer.alloc(44+a.length*2);buf.write('RIFF');buf.writeUInt32LE(buf.length-8,4);buf.write('WAVEfmt ',8);[16,65537,rate,rate*2,1048578].forEach((x,i)=>buf.writeUInt32LE(x,16+i*4));buf.write('data',36);buf.writeUInt32LE(buf.length-44,40);a.forEach((x,i)=>buf.writeInt16LE(30000*Math.tanh(x*1.55)*Math.min(1,(a.length-i)/11520),44+i*2));fs.writeFileSync(__dirname+`/media/${ru?'RU':'EN'}02.wav`,buf)
}
