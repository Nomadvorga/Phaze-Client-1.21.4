import React from 'react';
import {AbsoluteFill,Audio,Composition,Img,registerRoot,staticFile,useCurrentFrame} from 'remotion';
import '@fontsource/archivo-black/latin-400.css';
import '@fontsource/silkscreen/latin-700.css';
const arr=(n:number)=>Array.from({length:n},(_,i)=>i);
const pix=(s:string)=>staticFile(s+'.png');
const clamp=(n:number)=>Math.max(0,Math.min(1,n));
const pop=(n:number)=>1-Math.exp(-12*n)*Math.cos(13*n);
const Ad=({ru}:{ru:boolean})=>{
 const t=useCurrentFrame()/60,end=t>=9,mid=t>=3&&!end;
 const accent=ru?'#ffca57':'#77ffeb', dark=ru?'#391322':'#190f34';
 const beat=t>=9?9:t>=5?5:t>=3?3:0;
 const lines=ru? (end?['Phaze Client','']:t>=5?['Сначала уходит','насыщение']:mid?['Верхний ряд —','насыщение']:['Надолго ли','хватит хлеба?']):
 (end?['Phaze Client','']:t>=5?['Under 10 seconds?','The name pulses.']:mid?['See the time','left on Speed.']:['How long will','Speed last?']);
 const bite=t<1.5||t>=3?0:Math.floor((t-1)*2),dt=(t%0.5);
 const left=14-Math.floor(t),sat=t<3?0:t<5?Math.min(3,Math.floor((t-3)/.15)+1):Math.max(0,7-Math.floor(t));
 const zoom=1+.04*Math.sin(Math.PI*t/6)**2;
 const center:React.CSSProperties={position:'absolute',width:'100%',textAlign:'center'};
 return <AbsoluteFill style={{background:dark,color:'#fff6da',fontFamily:ru?'Arial, sans-serif':'Archivo Black',fontWeight:ru?900:400,imageRendering:'pixelated'}}>
 <Audio src={staticFile(ru?'ru.wav':'en.wav')}/>
 <Img src={pix(ru?'oven':'shop')} style={{width:'100%',height:'100%',transform:`scale(${zoom})`}}/>
 <AbsoluteFill style={{background:`radial-gradient(ellipse 420px 470px at 50% 52%, ${ru?'#ffb423':'#e248ff'}aa, transparent)`,opacity:.72+.22*Math.sin(6*t)}}/>
 {arr(34).map(i=>{const u=(i*.618+t*(.16+i%5*.04))%1;return <div key={i} style={{position:'absolute',left:114+(i*179)%850+32*Math.sin(i+t*3),top:1290-u*750,opacity:Math.sin(Math.PI*u),width:i%4?10:30,height:i%4?10:36,background:ru?'#ffdf84':i%2?'#feceff':accent,clipPath:i%4?'none':'polygon(40% 0,60% 0,60% 38%,100% 38%,100% 62%,60% 62%,60% 100%,40% 100%,40% 62%,0 62%,0 38%,40% 38%)'}}/>})}
 {ru&&arr(3).map(i=><div key={i} style={{position:'absolute',left:380+i*140,top:670+30*Math.cos(t*4+i),opacity:.64}}>{arr(14).map(j=><div key={j} style={{position:'absolute',left:18*Math.sin(j*.5+t*5+i),top:j*12,width:16,height:13,background:'#fff9da',opacity:j/15}}/>)}</div>)}
 <Img src={pix(ru?'bread'+bite:'brew')} style={{position:'absolute',width:ru?720:448,left:ru?180:316,top:(ru?820:655)+Math.sin(3*t)*19,transform:`translateX(${bite*58}px) rotate(${Math.sin(t*2)*4+(bite?12*Math.exp(-12*dt):0)}deg) scale(${(1+.055*Math.sin(t*3))*(bite?1-.17*Math.exp(-10*dt):1)*(end||t>=3&&t<3.5?1+.15*(1-pop(t-beat)):1)})`}}/>
 {ru&&bite>0&&arr(15).map(i=><div key={i} style={{position:'absolute',left:705+dt*(i*61%710-220),top:990-dt*(i*93%800)+dt*2200*dt,width:16+i%3*6,height:16,background:i%2?'#ffdb70':'#d86928',opacity:1-dt*2}}/>)}
 {!ru&&[.12,.42,1,1.3,1.7,2.1,2.35,8.7].map((a,i)=>{const u=(t-a)*1.6;return u>=0&&u<1?<div key={i} style={{position:'absolute',left:520+95*Math.sin(u*4+i),top:680-u*190,width:38,height:38,border:'7px solid #fda3ff',opacity:1-u,transform:`scale(${.4+u})`}}/>:null})}
 {!end&&<div style={{...center,top:122,color:accent,font:'700 44px Silkscreen',letterSpacing:2}}>Phaze Client</div>}
 <div style={{...center,top:end?258:230,lineHeight:1.09,fontSize:end?123:ru?106:t>=5?88:111,letterSpacing:-4,textShadow:`0 10px ${dark}`,transform:`translateY(${beat?40*(1-pop(t-beat)):0}px) scale(${beat?.87+.13*pop(t-beat):1})`}}>{lines[0]}<div style={{color:accent}}>{lines[1]}</div></div>
 {end?<div style={{...center,top:1400,transform:`scale(${.85+.15*pop(t-9)})`}}><div style={{display:'inline-block',background:accent,color:dark,padding:'33px 55px',fontSize:ru?72:69,boxShadow:`0 14px ${ru?'#bf5b2e':'#368ca2'}`,letterSpacing:-2}}>{ru?'Скачай на Modrinth':'Get it on Modrinth'}</div></div>:
 ru?<div style={{...center,top:1340,background:'#311221ed',padding:'16px 0 24px',borderBlock:'6px solid #c27545'}}>
 {[1,0].map(k=><div key={k} style={{height:96,display:'flex',justifyContent:'center'}}>{arr(10).map(i=><Img key={i} src={pix('food'+Number(k||i>=(mid?0:2)))} style={{width:86,height:86,opacity:k&&i<10-sat?0:1,transform:`scale(${k&&sat&&i>=10-sat?pop(Math.max(0,t-3-(9-i)*.15)):1})`}}/>)}</div>)}
 <div style={{fontSize:56,marginTop:16,color:accent}}>{mid?'Нижний ряд — голод':'Шкала голода'}</div></div>:
 mid?<div style={{position:'absolute',left:185,top:1340,width:710,display:'flex',alignItems:'center',justifyContent:'center',gap:44,background:'#0e0b24ef',border:'7px solid #766599',padding:'22px 0',transform:`scale(${.85+.15*pop(t-3)})`}}>
 <svg width="155" height="155" viewBox="0 0 18 18" shapeRendering="crispEdges"><path fill="#87eaff" d="M0 4h8v2H0zM2 8h5v2H2zM0 12h6v2H0z"/><path fill="#fff" d="M10 2h6v7h-2v2h-2v2h-2v2H6v-3h2V9h2z"/><path fill="#637cc6" d="M12 3h2v5h-2zM8 12h3v2H8z"/></svg>
 <div style={{fontSize:78,lineHeight:1.17}}><div style={{color:'#55ff55',opacity:left<10?.725+.275*Math.sin(t*5):1}}>Speed</div><div style={{fontSize:92,transformOrigin:'left',transform:`scale(${1+.1*Math.exp(-13*(t%1))})`}}>0:{String(left).padStart(2,'0')}</div></div></div>:
 <div style={{...center,top:1430,fontSize:70,color:accent}}>Speed <span style={{color:'#fff6da'}}>0:{left}</span></div>}
 </AbsoluteFill>
};
registerRoot(()=> <>{[false,true].map(ru=><Composition key={String(ru)} id={ru?'RU04':'EN04'} component={Ad} defaultProps={{ru}} width={1080} height={1920} fps={60} durationInFrames={720}/>)}</>);
