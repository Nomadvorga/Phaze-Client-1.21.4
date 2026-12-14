import fs from 'node:fs';
process.chdir(new URL('.',import.meta.url).pathname.replace(/^\/(\w:)/,'$1').replaceAll('%20',' '));
fs.mkdirSync('public',{recursive:true});
for(const f of ['mark.png','archivo-black.woff2'])fs.copyFileSync('../../public2d/'+f,'public/'+f);
fs.copyFileSync('../../node_modules/@fontsource/anton/files/anton-latin-400-normal.woff2','public/anton.woff2');
const rate=48000,n=rate*12,a=[new Float32Array(n),new Float32Array(n)],tau=2*Math.PI;
let seed=13;
const noise=()=>2*(seed=seed*16807%2147483647)/2147483647-1;
function play(at,len,pan,fn){for(let i=0,j=Math.round(at*rate);i<len*rate&&j+i<n;i++){
 const x=fn(i/rate,i/len/rate)*Math.min(1,i/48,(len*rate-i)/300);
 a[0][j+i]+=x*(1-pan);a[1][j+i]+=x*(1+pan);
}}
function note(at,m,len,vol,pan=0,soft=false){const w=tau*440*2**((m-69)/12);
 play(at,len,pan,(t,u)=>vol*(soft?Math.sin(Math.PI*u)**.7:Math.exp(-4*u))*(Math.sin(w*t)+.36*Math.sin(w*t*2.002)+.16*Math.sin(w*t*3.01)+.1*Math.sin(w*t*4.02)));
}
const chords=[[50,57,62,66,69,76],[45,52,61,64,69,73],[47,54,62,66,71,74],[43,50,59,62,69,71],[50,57,62,66,69,74],[43,50,59,62,66,69],[45,52,61,64,69,76],[50,57,62,66,69,74]];
chords.forEach((c,b)=>{let s=b*1.5;
 c.forEach((m,i)=>note(s,m,1.97,i<2?.072:.034,(i%2-.5)*.8,true));
 note(s,c[0]-12,1.48,.22);
 [2,3,4,5,4,3].forEach((k,i)=>{if(b!==7||i<4)note(s+i*.25,c[k],.93,.095,(i%3-1)*.32)});
 if(b<7)for(const i of [0,.75,1.25])play(s+i,.39,0,t=>.235*Math.sin(tau*(56*t+3*(1-Math.exp(-34*t))))*Math.exp(-12*t));
 if(b<7)for(let i=0;i<6;i++) play(s+i*.25,.12,.25,t=>noise()*(i===3?.085:.024)*Math.exp(-38*t));
});
for(const [t,m] of [[0,78],[.75,76],[1.25,74],[1.5,73],[2.5,69],[3,71],[3.75,74],[4.5,78],[5,81],[5.5,83],[6,81],[7.5,79],[8,78],[8.5,74],[9,76],[9.75,73],[10.5,74]])note(t,m,1.3,.105,-.09,true);
for(const [s,len] of [[1.5,1.6],[3.25,1],[4.25,1],[5.25,1],[8.4,1.65]]){
 let lo=0,slow=0;
 play(s,len,0,(t,u)=>{lo+=(noise()-lo)*(.025+.18*Math.sin(Math.PI*u)**4);slow+=(lo-slow)*.015;return (lo-slow)*.38*Math.sin(Math.PI*u)**2});
 for(let j=0;j<2;j++)play(s+j*.048,.085,-.16,t=>(.21*noise()+.22*Math.sin(6900*t))*Math.exp(-75*t));
}
for(const [s,m] of [[6.23,86],[6.38,93],[7.25,90],[7.39,93],[7.53,98],[10,74],[10.09,81],[10.18,86]])note(s,m,1.1,.112,.19);
const out=Buffer.alloc(44+n*4);out.write('RIFF');out.writeUInt32LE(out.length-8,4);out.write('WAVEfmt ',8);out.writeUInt32LE(16,16);out.writeUInt16LE(1,20);out.writeUInt16LE(2,22);out.writeUInt32LE(rate,24);out.writeUInt32LE(rate*4,28);out.writeUInt16LE(4,32);out.writeUInt16LE(16,34);out.write('data',36);out.writeUInt32LE(n*4,40);
for(let i=0;i<n;i++)for(let c=0;c<2;c++){
 const d=i-18000;if(d>=0)a[c][i]+=.19*a[1-c][d];
 out.writeInt16LE(29800*Math.tanh(a[c][i]*1.55)*Math.min(1,(n-i)/23000),44+i*4+c*2);
}
fs.writeFileSync('public/score.wav',out);
