import React,{useLayoutEffect,useRef} from 'react';
import {AbsoluteFill,Audio,Composition,registerRoot,staticFile,useCurrentFrame} from 'remotion';
const {sin,cos,PI,max,min,floor}=Math;
const sat=(x:number)=>max(0,min(1,x)),ease=(x:number)=>sat(x)**2*(3-2*sat(x)),rand=(n:number)=>Math.abs(sin(777*n+1)*12763)%1,wrap=(x:number,n:number)=>((x%n)+n)%n;
function draw(c:CanvasRenderingContext2D,t:number,ru:boolean){
 const rect=(x,y,w,h,f)=>{c.fillStyle=f;c.fillRect(Math.round(x),Math.round(y),Math.ceil(w),Math.ceil(h))},poly=(f,...p)=>{c.fillStyle=f;c.beginPath();p.forEach(([x,y])=>c.lineTo(x,y));c.closePath();c.fill()},grad=(a,b,...cols)=>{let g=c.createLinearGradient(0,a,0,b);cols.forEach((s,i)=>g.addColorStop(i/(cols.length-1),s));return g},circle=(x,y,r,f)=>{c.fillStyle=f;c.beginPath();c.arc(x,y,r,0,7);c.fill()},local=(x,y,s,fn,r=0)=>{c.save();c.translate(x,y);c.rotate(r);c.scale(s,s);fn();c.restore()};
 const turn=ease((t-2)/1.85)-ease((t-5.85)/1.85),ang=turn*2.78,fly=ease((t-4.25)/.96),d=max(0,t-4.25),bank=sin(d*1.85)*fly,pan=ru?bank*43:ang*98,white='#fff7dc',ink='#171635',mint='#66ffdd';
 rect(0,0,360,641,ru?grad(0,600,'#080e36','#222565','#6368bc','#f5afca','#6199cf'):grad(0,570,'#281750','#713778','#fa7869','#ffd988','#e35b78'));
 if(ru)for(let i=-25;i<220;i++){let y=190+sin(i*.03+t*.47)*38+cos(i*.057)*19;rect(i*2,y-144,2,150,grad(y-144,y+6,'#25ffd900','#4dffe444','#57ffdc99','#78fce300'))}
 for(let i=0;i<105;i++){let x=wrap(rand(i)*360-pan*.16,360),y=rand(i+333)*(ru?276:168);c.globalAlpha=.5+.43*sin(i+3*t);rect(x,y,1,1,white);if(i%14===0){rect(x-2,y,5,1,white);rect(x,y-2,1,5,white)}}c.globalAlpha=1;
 const sx=ru?257-pan*.36:277-pan*.68,sy=ru?226:259;
 let glow=c.createRadialGradient(sx,sy,12,sx,sy,153);glow.addColorStop(0,ru?'#b6faff99':'#fff989da');glow.addColorStop(1,'#ffffcc00');rect(0,0,360,600,glow);circle(sx,sy,ru?35:51,ru?'#dbffff':white);
 for(let i=0;i<28;i++){let x=wrap(rand(i+78)*660-pan*.73-t*(3+i%5),660)-150,y=177+rand(i+30)*203;rect(x,y,25+rand(i)*110,2+i%4,'#fff3df59');rect(x+10,y-3,15+i,4,'#fff6dd55')}
 for(let k=0;k<3;k++){
 let base=341+k*56;for(let j=0;j<8;j++){let x=wrap(j*125-pan*(1+k*.35)-t*4*k,1000)-250,y=base-27-86*rand(j+k*21),f=ru?['#7574bc','#464d98','#292e6e'][k]:['#e27782','#ad5278','#67356a'][k];poly(f,[x-147,base+40],[x,y],[x+126,base+40]);poly(ru?'#cfeaff':'#ffc39f',[x,y],[x-45,y+(base+40-y)*.306],[x-21,y+17],[x-20,y+28],[x+1,y+11],[x+18,y+26],[x+13,y+14],[x+42,y+(base+40-y)/3]);poly('#21174733',[x,y],[x+126,base+40],[x-27,base+40],[x+6,y+42])}
 rect(0,base+37,360,220,grad(base+37,base+110,ru?'#6269ac':'#aa4b72',ru?'#a6e0ed':'#ffd19a'));
 for(let i=0;i<22;i++){let x=wrap(i*37-pan*(1.3+k*.7)-t*(8+k*4),814)-80,y=base+12+rand(i+k)*34;rect(x-32,y,85,21,ru?'#afc8ef':'#ffb194');rect(x-15,y-8,45,16,ru?'#d1edff':'#ffdbac')}
 }
 rect(0,494,360,160,grad(494,640,ru?'#afc8ef':'#ffb194',ru?'#2c437d':'#5a2862'));
 function pine(x,y,s){local(x,y,s,()=>{rect(-2,-9,4,10,ink);for(let i=0;i<4;i++){let w=4+i*2;rect(-w,-33+i*6,w*2,8,ru?'#203364':'#42305a');rect(-w,-33+i*6,w*2,2,ru?'#cffaff':'#ffae73')}})}
 function island(x,y,s){local(x,y,s,()=>{for(let i=-5;i<=5;i++){let h=19+(5-Math.abs(i))*8+rand(i)*17;rect(i*9,0,9,h,i<0?'#572a58':'#843868');rect(i*9,0,9,rand(i)*15+6,'#bd5068');if(i%3===0)rect(i*9,h+7,5,6,'#8b395f')}rect(-45,-6,99,8,'#ff9857');rect(-45,-7,99,3,white);pine(-28,-6,1.25);pine(-13,-6,.8);pine(42,-6,.67);rect(4,-42,21,36,'#fb9470');rect(4,-42,7,36,'#914168');rect(2,-49,25,9,ink);rect(6,-47,16,5,'#fff6a4');poly('#5a2351',[-2,-49],[14,-67],[31,-49]);rect(14,-78,1,15,ink);rect(14,-78,13,6,'#ff4560');rect(15,-27,5,9,ink);rect(-6,0,6,83,grad(0,83,'#fff3bc','#ffdac000'))})}
 if(!ru){for(let i=0;i<5;i++)island(wrap(90+i*272-pan*1.78-t*18,1360)-54,294+i%3*42+5*sin(t+i),.57+i%3*.23);
 for(let i=0;i<3;i++)local(wrap(344+i*186-pan*1.34-t*7,850)-38,213+i*19+7*sin(t+i),.6+i*.19,()=>{rect(-8,20,16,16,ink);rect(-6,22,12,9,'#ffb565');for(let j=-3;j<=3;j++){let h=26-j*j*1.57;rect(j*7-3,-h,7,h*2,j%2?'#ffcc77':'#d33058')}rect(-7,34,14,9,'#69264c')});
 // Perspective projection of a straight causeway and articulated runner.
 const a=sin(ang),b=cos(ang),pt=(x,y,z)=>{let depth=max(.12,8+z*b-x*a);return [180+260*(x*b+z*a)/depth,292+260*(4.1-y)/depth]};
 for(let i=-65;i<66;i++){let z=i-wrap(t*5,1);if(z*b< -7)continue;let u=z+.99;poly((i+floor(t*5))%2?'#ad5361':'#c56b62',pt(-1.65,0,z),pt(1.65,0,z),pt(1.65,0,u),pt(-1.65,0,u));for(let sign of [-1,1]){let x=sign*1.65;poly('#ffb566',pt(x,0,z),pt(x-sign*.17,0,z),pt(x-sign*.17,0,u),pt(x,0,u));if(sign===1)poly('#522448',pt(x,0,z),pt(x,-.5,z),pt(x,-.5,u),pt(x,0,u))}}
 const step=t*5*PI,bob=.12*Math.abs(sin(step)),faces=[];
 function box(x,y,z,w,h,l,f,side,rot=0,pivot=y){const p=(i,j,k)=>{let v=y+j*h-pivot,q=k*l/2;return pt(x+i*w/2,pivot+bob+v*cos(rot)-q*sin(rot),z+q*cos(rot)+v*sin(rot))};let s=b>0?-1:1;faces.push([z*b-x*a,()=>{poly(f,p(-1,0,s),p(1,0,s),p(1,1,s),p(-1,1,s));poly(side,p(1,0,-1),p(1,0,1),p(1,1,1),p(1,1,-1));poly('#ffca95',p(-1,1,-1),p(1,1,-1),p(1,1,1),p(-1,1,1))}])}
 for(let i of [-1,1]){let r=i*sin(step)*.83;box(i*.21,0,0,.4,1.2,.41,'#28204a','#423572',r,1.2);box(i*.61,1.17,0,.4,1.2,.42,'#35265a','#5b4380',-r,2.36)}
 box(0,1.2,0,.81,1.2,.5,'#271c44','#463372');box(0,2.4,0,.84,.84,.84,b<0?'#ffa478':ink,'#3b2854');faces.sort((x,y)=>y[0]-x[0]).forEach(x=>x[1]());
 const face=(x,y,w,h,z,f)=>poly(f,pt(x,y+bob,z),pt(x+w,y+bob,z),pt(x+w,y+h+bob,z),pt(x,y+h+bob,z));if(b<0){face(-.42,2.96,.84,.28,.425,ink);face(-.42,2.84,.32,.13,.425,ink);for(let i of [-.3,.12])face(i,2.68,.17,.13,.426,ink)}else {face(-.23,1.56,.46,.48,-.26,mint);face(-.11,1.68,.22,.24,-.27,ink)}face(-.49,2.27,.98,.2,b>0?-.43:.43,'#ff4729');
 }else{
 for(let i=0;i<56;i++){let z=wrap(rand(i)*1.3+d*.46,1.3),x=180+(i%2?1:-1)*(86+rand(i+66)*270)*z-bank*36*z,y=316+z*z*318;pine(x,y,z*z*1.9)}
 rect(0,425+d*380,360,240,'#1b2353');rect(0,425+d*380,360,15,'#aff5ff');rect(0,439+d*380,360,6,'#5989bf');
 local(180+bank*54,315+sin(t*3)*3+fly*(34+20*cos(d*2))-35*sin(fly*PI),1-.22*fly,()=>{
 for(let s of [-1,1]){rect(s*7-7,65-fly*23,13,43-fly*25,'#202049');rect(s*7-7,99-fly*48,13,10,'#596f99');rect(s*21-7,24,14,41-19*fly,'#305485');rect(s*21-7,54-18*fly,14,7,mint)}rect(-14,24,28,42,'#233264');rect(-15,-4,30,30,ink);rect(-15,-4,30,4,'#c8afff');rect(-15,12,30,5,'#7a5cbd');rect(-16,23,32,6,mint);
 if(t>=3.5)for(let s of [-1,1]){c.save();c.scale(s,1);c.translate(1,29);c.rotate(-fly*(1.22+.05*sin(4*t)));for(let j=0;j<6;j++){let h=(58-j*6)*(1+fly*1.03);rect(-j*5,0,6,h,'#201945');rect(-j*5,2,5,h-7,['#8779e2','#bba6ff','#9286ed','#796ad0','#6152bc','#463388'][j]);rect(-j*5,h-12,5,6,mint)}c.restore()}
 },bank*.42);
 if(t<4.35)local(180,504+ease((t-4)/.35)*210,1,()=>{for(let i=-4;i<=4;i++){rect(i*32-16,-16,32,32,ink);rect(i*32-14,-14,28,28,'#40416c')}let x=t<1.5?-64:32;for(let s of [-1,1]){rect(x-17,s*16-1,35,3,mint);rect(x+s*16-1,-17,3,35,mint);rect(-64+s*8-3,-10,6,10,'#bcffff');if(t<3.5)for(let j=0;j<3;j++)rect(32+s*(3+j*3)-2,-8,3,20-j*4,j===0?white:'#ba9aff')}rect(-72,-6,16,16,'#50e6ef');rect(-70,5,12,4,'#1486a3')});
 }
 for(let i=0;i<46;i++){let z=wrap(rand(i)+t*(ru?.24:.18)+d*fly*.38,1),x=180+(rand(i+9)-.5)*700*z-pan*.3,y=280+rand(i+3)*410*z;c.globalAlpha=z;rect(x,y,z*3,ru?z*(2+fly*15):z*3,white)}c.globalAlpha=1;
}
const Film=({ru}:{ru:boolean})=>{const t=useCurrentFrame()/60,ref=useRef<HTMLCanvasElement>(null);useLayoutEffect(()=>draw(ref.current!.getContext('2d')!,t,ru),[t,ru]);
 const end=t>=9.45,lines=ru?[[0,'Пора','лететь?'],[1.5,'Выбери элитры','одной клавишей'],[3.5,'Надень','элитры'],[4.65,'И лети!',''],[7,'Куда','дальше?']]:[[0,'What’s','behind you?'],[2,'Free Look',''],[3.88,'Look back.',''],[5.9,'Keep running.',''],[7.8,'Stay on course.','']];
 const [start,top,sub]=end?[9.45,'Phaze Client',ru?'Скачай на Modrinth':'Get it on Modrinth']:lines.filter(l=>t>=Number(l[0])).pop()!;let a=ease((t-Number(start))/.23),accent=ru?'#83ffdf':'#ffdf81';
 return <AbsoluteFill style={{background:'#161531',fontFamily:'Segoe UI, Arial',fontWeight:900,color:'white',textAlign:'center'}}><Audio src={staticFile(ru?'ru.wav':'en.wav')}/><canvas width={360} height={640} ref={ref} style={{width:'100%',height:'100%',imageRendering:'pixelated'}}/>
 <AbsoluteFill style={{background:'linear-gradient(#110a3299,transparent 36%,transparent 75%,#120d3499)'}}/>
 <div style={{position:'absolute',width:'100%',top:end?256:191,transform:`translateY(${(1-a)*42}px) scale(${.91+.09*a})`,lineHeight:1.09,letterSpacing:-5,textShadow:'0 7px 0 #241543,0 12px 25px #16133d66',fontSize:min(146,1570/String(top).length)}}>{top}<br/><span style={{color:accent,fontSize:end?77:min(137,1560/String(sub).length),letterSpacing:-3}}>{sub}</span></div>
 {!end&&<div style={{position:'absolute',bottom:157,width:'100%',fontSize:55,letterSpacing:-2,textShadow:'0 4px 0 #26183d'}}>Phaze Client</div>}</AbsoluteFill>};
registerRoot(()=> <>{[false,true].map(ru=><Composition key={String(ru)} id={ru?'RU03':'EN03'} component={Film} defaultProps={{ru}} durationInFrames={720} fps={60} width={1080} height={1920}/>)}</>);
