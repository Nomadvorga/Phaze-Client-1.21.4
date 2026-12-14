import React from 'react';
import {AbsoluteFill, Audio, Composition, Img, registerRoot, staticFile, useCurrentFrame} from 'remotion';
import '@fontsource/archivo-black/latin-400.css';

function Film({ru}:{ru:boolean}){
 const f=useCurrentFrame(),t=f/60,i=Math.floor(t/3),p=t%3;
 const ease=(x:number)=>.5-.5*Math.cos(Math.PI*Math.min(1,Math.max(0,x)));
 const on=ease((t-2.85)/.85),change=ease((t-5.9)/1.4),end=ease((t-8.9)/.7);
 const accent=ru?'#78fff8':change>.5?'#ffbcdb':'#98ffdc';
 const drift=ru?Math.cos(t*.49):Math.sin(t*.39-1.4);
 const layer=(name:string,k:number,opacity=1,x=0,y=0)=> <Img src={staticFile(name+'.png')} style={{position:'absolute',width:1440,height:1944,left:-180,top:-12,imageRendering:'pixelated',opacity,transform:`translate(${drift*k+x}px,${y}px) scale(${1+(ru?.26*change-.18*end:.12*t/12)+k*t*.00005})`}}/>;
 const lines=(ru?[['Где же','алмазы?'],['Включи','полную яркость'],['Вот они!','Прямо под ногами.'],['Phaze Client','Полная яркость']]:[['Lost in','the woods?'],['Roll in','the fog.'],['Choose','your color.'],['Phaze Client','Custom Fog']])[i];
 const visible=(i===0?1:ease(p*4))*(i===3?1:ease((3-p)*5));
 return <AbsoluteFill style={{background:'#08091a',fontFamily:ru?'Arial, sans-serif':'Archivo Black',fontWeight:ru?900:400,color:'white',textAlign:'center'}}>
 <Audio src={staticFile(ru?'mine.wav':'forest.wav')}/>
 {ru?<>{layer('mine',14)}{layer('walls',43)}{layer('ore',88)}{layer('rim',139)}<AbsoluteFill style={{background:'#040418',opacity:.88*(1-on)}}/></>:<>
 {layer('lake',8)}{layer('ridge',33)}{layer('mist',22,.1+.85*on,120*Math.sin(.51*t),-110)}{layer('tower',65)}
 {layer('mist',46,.15+.85*on,-125*Math.sin(.73*t),50-105*on)}{layer('mist',68,.65*on,145*Math.cos(.42*t),120)}
 <AbsoluteFill style={{background:'linear-gradient(#641f9a,#ff66ac 51%,#57277e 75%)',mixBlendMode:'color',opacity:change*.85}}/>{layer('shore',144)}</>}
 <AbsoluteFill style={{background:'linear-gradient(#05061bf5, #06051b99 24%,transparent 39%, transparent 66%,#05051ad9 86%, #05051a)'}}/>
 {Array.from({length:43},(_,j)=>{const s=3+j%7;return <div key={j} style={{position:'absolute',width:s,height:s,background:'#ffed98',boxShadow:'0 0 14px 4px #ff952e',opacity:(ru?.24+.76*on:1)*(.52+.46*Math.sin(t*2+j)),left:(j*313)%1080+38*Math.sin(t+j),top:1490-(j*157+t*(ru?78:25))%840}}/>})}
 <AbsoluteFill style={{background:ru?'#ffdd94':'#e6ffff',opacity:i?.26*Math.exp(-p*9):0}}/>
 <div style={{position:'absolute',top:193,width:'100%',opacity:visible,transform:`translateY(${(1-visible)*54}px) scale(${1+.016*p})`,textShadow:'0 6px 20px #02011899',letterSpacing:-4,lineHeight:1.04}}>
 <div style={{fontSize:i===3?121:ru?146:143}}>{lines[0]}</div>
 <div style={{color:accent,fontSize:i===3?74:ru?[149,102,84][i]:[134,183,134][i],marginTop:13,letterSpacing:i===3?-2:-4}}>{lines[1]}</div></div>
 <div style={{position:'absolute',top:1504,width:'100%',opacity:visible,fontSize:ru?58:52,letterSpacing:-1}}>
 {i===3?<span style={{display:'inline-block',padding:'28px 55px',color:'#0a1022',background:accent,boxShadow:`0 10px ${ru?'#24878e':'#b76294'}`,clipPath:'polygon(0 16px,16px 16px,16px 0,100% 0,100% 94%,97% 94%,97% 110%,0 110%)'}}>{ru?'Скачай на Modrinth':'Get it on Modrinth'}</span>:<>{i===1&&<div style={{width:558,height:12,margin:'0 auto 36px',background:'#ffffff35'}}><div style={{background:accent,height:'100%',width:`${14+86*on}%`}}/></div>}{(ru?['Хоть глаз выколи.','Яркость','Копай здесь!']:['Phaze Client','Fog thickness','Custom Fog'])[i]}</>}
 </div></AbsoluteFill>
}
registerRoot(()=> <>{['EN09','RU09'].map(id=><Composition key={id} id={id} component={Film} defaultProps={{ru:id==='RU09'}} fps={60} width={1080} height={1920} durationInFrames={720}/>)}</>);
