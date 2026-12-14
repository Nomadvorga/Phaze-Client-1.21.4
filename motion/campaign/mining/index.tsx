import React,{useLayoutEffect,useRef} from 'react';
import {AbsoluteFill,Audio,Composition,Img,registerRoot,staticFile,useCurrentFrame} from 'remotion';

const mint='#6fffe5', ink='#0c0821', gold='#ffd66d', coral='#ff6862';
const clamp=(x:number)=>Math.max(0,Math.min(1,x));
const ease=(x:number)=>1-(1-clamp(x))**3;
const rand=(i:number)=>Math.abs(Math.sin(i*3765.142+5)*5423)%1;
function paint(c:CanvasRenderingContext2D,f:number){
 const box=(x:number,y:number,w:number,h:number,color:string)=>{c.fillStyle=color;c.fillRect(Math.round(x),Math.round(y),w,h)};
 const glow=(x:number,y:number,r:number,color:string)=>{const g=c.createRadialGradient(x,y,0,x,y,r);g.addColorStop(0,color);g.addColorStop(1,color.slice(0,7)+'00');c.fillStyle=g;c.fillRect(x-r,y-r,r*2,r*2)};
 const star=(x:number,y:number,k:number,color='white')=>{box(x-k,y,k*2+1,1,color);box(x,y-k,1,k*2+1,color);if(k>3)box(x-1,y-1,3,3,color)};
 box(0,0,180,320,ink);
 const a=f<160?(f+25)%40:100;
 const hit=Math.max(0,1-a/10);
 const depth=22*ease(f/60)+f*.046+ease((f-260)/38)*36+ease((f-536)/35)*50;
 glow(90,165,138,'#462289');
 for(let l=0;l<3;l++){
   for(let i=0;i<170;i++){
    let x=i%10*20-10,y=Math.floor(i/10)*29-24-Math.floor(depth*(l+1)*.4)%29;
    const id=i+10*Math.floor(depth*(l+1)*.4/29)+l*72;
    if(Math.abs(x+10-90)<30+l*22+rand(id)*25)continue;
    box(x,y,20,29,['#291859','#1b1042',ink][l]);
    box(x+1,y,19,2,['#36206a','#25154e','#170d35'][l]);
    for(let j=0;j<6;j++)box(x+rand(id+j)*14,y+rand(id+j+21)*24,5,3,['#321d64','#241549','#140c30'][l]);
   }
 }
 function crystal(x:number,y:number,h:number,slope:number,cyan:boolean){
   const p=cyan?['#0d3770','#126fb2','#18cacf','#76ffed','#e8ffff']:['#381766','#692ecc','#a359ff','#e596ff','#fff3ff'];
   let w=Math.ceil(h*.15);
   glow(x+h*slope,y-h*.72,h*.86,cyan?'#00ffde66':'#ad36ff70');
   for(let j=0;j<h;j++){
    const mid=x+j*slope,d=Math.ceil(w*Math.min(1,(h-j)/(w*2))),yy=y-j;
    box(mid-d,yy,2*d,1,p[j<h*.35?0:1]);
    box(mid-d,yy,d,1,p[j<h*.45?1:2]);
    box(mid-d,yy,1,1,p[3]);
    if(d<w)box(mid-d,yy,d+1,1,p[3]);
    if(j>h*.4)box(mid,yy,1,1,p[4]);
    if(j>h*.63&&j<h*.7)box(mid+1,yy,Math.floor(d*.55),1,p[2]);
   }
   if(Math.sin(f*.09+x)>.56)star(x+h*slope,y-h,Math.round(4*Math.sin(f*.09+x)));
 }
 for(const side of [0,1]){
  c.save();if(side){c.translate(180,320);c.scale(-1,-1)}
  for(let i=0;i<5;i++){
    const y=(i*104+side*54-Math.floor(depth*.72)+520)%520-55;
    crystal(1,y,48,.28,false);crystal(5,y,31,.59,true);crystal(4,y,22,.05,false);
    box(0,y,18,11,ink);box(0,y,18,2,'#5f32aa');
  }c.restore();
 }
 for(let i=0;i<76;i++){
   const x=rand(i)*180,y=(rand(i+420)*320-f*(.03+rand(i)*.14)+320)%320;
   c.globalAlpha=.55+.4*Math.sin(f*.08+i);box(x,y,1,1,i%2?mint:'#dd92ff');c.globalAlpha=1;
 }
 for(let i=0;i<12;i++)crystal(i*17,335,32+Math.floor(rand(i)*29+5*Math.sin(f/50+i)),.26*Math.sin(i*3),i%3===0);
 function pick(x:number,y:number,size:number,ang:number,spare=false){
   c.save();c.translate(x,y);c.rotate(ang);c.scale(size,size);
   const p=[ink,'#633456','#b76746','#ffb65a','#fffbb1',...(spare?['#445173','#8796af','#c9dcef','#ffffff']:['#403394','#047790','#00d6c4','#bdfff5'])];
   const pixels=new Map<string,number>();
   function tile(x:number,y:number,w:number,h:number,v:number){for(let i=x;i<x+w;i++)for(let j=y;j<y+h;j++)pixels.set(`${i},${j}`,v)}
   tile(-2,-16,4,33,1);tile(-1,-16,2,33,2);tile(1,-16,1,30,3);
   for(let j=4;j<16;j+=4){tile(-2,j,4,2,5);tile(0,j,2,1,7)}
   tile(-3,15,6,2,3);tile(-2,17,4,1,1);
   for(const s of [-1,1])for(let i=1;i<18;i++){
     const t=-14+Math.floor((i/6)**2),h=6-Math.floor(i/4);
     tile(i*s,t,1,h,5);tile(i*s,t,1,h-1,6);tile(i*s,t,1,Math.max(1,h-2),7);tile(i*s,t,1,1,8);
     if((i*s+Math.floor(f/2)+400)%40<3)tile(i*s,t,1,h-1,8);
   }
   tile(-3,-15,7,8,1);tile(-3,-15,7,6,3);tile(-2,-14,5,5,5);tile(-1,-13,3,3,7);tile(0,-13,1,2,8);tile(-2,-16,5,1,4);
   for(const outline of [true,false])pixels.forEach((v,k)=>{const [u,b]=k.split(',').map(Number);box(u-(outline?1:0),b-(outline?1:0),outline?3.04:1.04,outline?3.04:1.04,p[outline?0:v])});
   c.restore();
 }
 if(f<160){
   const swing=clamp((a-28)/12)**2+1-ease(a/20);
   const angle=.31+1.06*swing;
   c.save();c.translate(Math.round(hit*rand(f)*5),Math.round(-hit*4));
   glow(83,170,81,'#14efdc83');
   for(let i=0;i<4;i++)crystal(24+i*12,229,25+Math.floor(rand(i)*26),-.16,i%2===0);
   box(0,225,180,29,'#100b26');box(0,225,180,3,'#583497');
   for(let i=0;i<3;i++){
     const x=101+i*32,y=195-i*12;
     box(x,y,32,44,'#27194c');box(x,y,32,3,'#9874df');box(x,y+3,3,34,'#6043a2');
     for(let j=0;j<19;j++){let u=x+rand(j+i)*25,v=y+4+rand(j+72)*26;box(u,v,6,5,j%3?'#423070':'#20bcb6');if(j%3===0)box(u,v,4,2,mint)}
   }
   // Swing about the base of the handle.
   pick(53+36*Math.sin(angle),191-36*Math.cos(angle),2.55,angle);
   for(let i=0;i<29;i++){
    const t=a/24,x=122+(rand(i)*150-90)*t,y=195-(rand(80+i)*135)*t+125*t*t;
    if(y<226&&a<26)box(x,y,1+Math.floor(rand(i)*4),3,[mint,gold,'#b575ff'][i%3]);
   }
   if(hit){glow(126,195,52*hit,'#ffcf62');star(126,195,Math.ceil(hit*23))}c.restore();
 }else if(f<560){
   const y=151+Math.round(3*Math.sin(f*.09)),saved=f>=480;
   glow(90,y,81,f<280?'#ec35469f':'#1affd989');
   if(f<280)for(let i=0;i<12;i++){
     const r=53+((f-160)*.9+i*12)%37;
     box(90+Math.cos(i*2.4)*r,y+Math.sin(i*2.4)*r,2,3,coral);
   }
   pick(90,y,2.6+.21*Math.exp(-((f%40)/6)),.68+.12*Math.sin(f*.07));
   for(let i=0;i<6;i++)star(91+56*Math.cos(i*2.1+f*.02),y+48*Math.sin(i*2.1+f*.02),Math.floor(2+2*Math.sin(i+f*.14)));
   if(f>=400){
     for(let i=0;i<2;i++){
       const x=37+56*i;box(x,219,50,50,ink);box(x+2,221,46,46,'#342257');pick(x+25,242,1.02,.74,!!i);box(x+6,263,38,2,ink);box(x+6,263,i?34:2,2,i?mint:coral);
     }
     const x=37+Math.round(56*ease((f-480)/9));
     for(let i=0;i<2;i++){box(x,219+i*48,50,2,'white');box(x+i*48,219,2,50,'white')}
     const u=66+Math.round(56*ease((f-435)/39)),v=256+Math.round(17*(1-ease((f-435)/39))+5*Math.exp(-Math.abs(f-480)/3));
     for(let j=0;j<14;j++)box(u,v+j,Math.min(j+1,14-j+5),1,'white');
     if(saved){for(let i=0;i<12;i++){const t=(f-480)/60;star(90+Math.cos(i*1.9)*68*t,y+Math.sin(i*1.9)*61*t,Math.round(4*(1-t)),gold)}}
   }
 }else{
   glow(90,106,80,'#0dfcda85');
   for(let i=0;i<22;i++){const t=(f-560)*.45+i*14,r=33+t%63;star(90+Math.sin(i*5)*r,107+Math.cos(i*5)*r,Math.floor(rand(i)*3),mint)}
   pick(90,258+3*Math.sin(f*.1),1.57,.66+.09*Math.cos(f*.1));
 }
}
function Mining(){
 const f=useCurrentFrame(),ref=useRef<HTMLCanvasElement>(null);
 useLayoutEffect(()=>paint(ref.current!.getContext('2d')!,f),[f]);
 const start=[560,480,400,280,160,0].find(t=>t<=f)!;
 const pop=1-.2*(1-ease((f-start)/9));
 const text=(s:string,y:number,size:number,color='white',font='anton',bg?:string)=><div style={{position:'absolute',top:y,left:'50%',transform:`translateX(-50%) scale(${pop})`,color,fontFamily:font,fontSize:size,lineHeight:1.2,whiteSpace:'nowrap',textShadow:bg?'none':'0 9px #100821,0 0 29px #090417',background:bg,padding:bg?'16px 26px':0,boxShadow:bg?'0 10px #0b061e':undefined}}>{s}</div>;
 const title=(s:string,t:string,color=mint)=><>{text(s,222,128)}{text(t,375,155,color)}</>;
 return <AbsoluteFill style={{background:ink}}>
  <style>{['anton','silkscreen','archivo-black'].map(font=>`@font-face{font-family:${font};src:url('${staticFile(font+'.woff2')}')}`).join('')}</style>
  <Audio src={staticFile('vein.wav')}/>
  <canvas width={180} height={320} ref={ref} style={{width:1080,height:1920,imageRendering:'pixelated'}}/>
  {f<560&&text('PHAZE CLIENT',113,44,mint,'silkscreen')}
  {f<160?<>{title('YOUR FAVORITE','PICKAXE.')}{text(`${53-Math.floor((f+25)/40)} USES LEFT`,1436,64,ink,'silkscreen',f<135?gold:coral)}</>:
   f<280?<>{title('ABOUT TO','BREAK?',coral)}<div style={{position:'absolute',top:1316,left:83,width:914,padding:'35px 0',textAlign:'center',background:'#09061aef',font:'49px/1.4 archivo-black',borderLeft:`10px solid ${coral}`,color:gold}}>[Phaze] <span style={{color:'white'}}>Diamond Pickaxe:</span><br/><span style={{color:coral}}>low durability</span> (49 left)</div></>:
   f<400?<>{title('PICKAXE','NOTIFIER')}{text('A ping and a chat warning',1316,54,'white','archivo-black')}{text('before it breaks.',1404,62,mint,'archivo-black')}</>:
   f<480?title('SWITCH TO','A SPARE.',gold):f<560?title('FAVORITE','SAVED!'):
   <><Img src={staticFile('mark.png')} style={{position:'absolute',width:342,height:342,top:456,left:369,transform:`scale(${pop}) rotate(${Math.sin(f*.07)*3}deg)`}}/>{text('PHAZE CLIENT',855,149)}{text('Get it on Modrinth',1134,66,ink,'archivo-black',mint)}</>}
 </AbsoluteFill>;
}
registerRoot(()=> <Composition id="Mining" component={Mining} width={1080} height={1920} fps={60} durationInFrames={720}/>);
