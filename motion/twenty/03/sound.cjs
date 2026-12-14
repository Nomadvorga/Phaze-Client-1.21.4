const fs=require('fs'),R=48000,T=Math.PI*2
fs.mkdirSync(__dirname+'/public',{recursive:true})
for(const ru of [false,true]){
 const a=new Float32Array(R*12),b=ru?.5:.4
 let seed=194,noise=()=>((seed=seed*16807%2147483647)/1073741824-1)
 function play(start,len,v,fn){for(let i=0,j=Math.round(start*R);i<len*R&&j+i<a.length;i++)a[j+i]+=v*fn(i/R,i/R/len)*Math.min(1,i/80,(len*R-i)/480)}
 function note(t,n,len,v,pad=false){let f=T*440*2**((n-69)/12);play(t,len,v,(s,u)=>(Math.sin(f*s)+.35*Math.sin(f*s*2.003)+.16*Math.sin(f*s*.996))*(pad?Math.sin(Math.PI*u):Math.exp(-5*u)))}
 function air(t,l,v,speed){let x=0,y=0;play(t,l,v,(s,u)=>{x+=(noise()-x)*speed;y+=(x-y)*.021;return (x-y)*Math.sin(Math.PI*u)**2})}
 const chords=ru?[[50,57,61,66],[45,52,59,61],[47,54,57,62],[43,50,57,59],[50,57,61,66],[45,52,59,64]]:[[41,48,52,57],[43,50,55,59],[45,52,55,60],[48,55,59,64],[41,48,52,57],[43,50,55,59],[48,55,59,64],[48,55,59,64]]
 chords.forEach((c,i)=>{
 let t=i*b*4;c.forEach(n=>note(t,n,b*5,.046,true));note(t,c[0]-12,2*b,.23);note(t+2.5*b,c[0]-12,1.5*b,.17)
 ;(ru?[1,2,3,2,1,3,2,0]:[2,-1,3,1,-1,2,0,1]).forEach((k,j)=>{if(k>=0){let n=c[k]+12+(j===5?12:0);note(t+j*b/2,n,.63,.105);note(t+j*b/2+b*.75,n,.58,.031)}})
 for(let j=0;j<4;j++){let d=t+j*b;if(j%2===0||(!ru&&j===3))play(d,.27,.32,s=>Math.sin(T*(50*s-2*Math.exp(-55*s)))*Math.exp(-15*s));else air(d-.04,.16,.29,.42);air(d+b*.5,.064,.1,.93)}
 })
 if(ru){for(let t of [1.5,3.5]){air(t-.02,.085,.7,.75);[78,85].forEach((n,i)=>note(t+i*.08,n,.42,.22))}air(3.9,1.36,.85,.13);air(4.6,7.4,.24,.065);air(6.7,1.45,.63,.102)}else{for(let t=0;t<10;t+=.2)air(t,.078,.21,.24);air(1.85,1.5,.64,.12);air(5.65,1.9,.68,.14)}
 air(8.96,1.04,.56,.18);[0,7,12].forEach((n,i)=>note(9.5+i*.105,(ru?74:72)+n,1.5,.18))
 const out=Buffer.alloc(a.length*2+44);out.write('RIFF');out.writeUInt32LE(out.length-8,4);out.write('WAVEfmt ',8);[16,65537,R,R*2,1048580].forEach((x,i)=>out.writeUInt32LE(x,16+i*4));out.write('data',36);out.writeUInt32LE(out.length-44,40);a.forEach((x,i)=>out.writeInt16LE(31000*Math.tanh(x*1.55)*Math.min(1,(a.length-i)/18000),44+2*i));fs.writeFileSync(__dirname+'/public/'+(ru?'ru':'en')+'.wav',out)
}
