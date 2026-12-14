import React from 'react';
import {AbsoluteFill,Audio,Composition,registerRoot,staticFile,useCurrentFrame} from 'remotion';
import '@fontsource/anton/latin-400.css';
import {Voyage} from './voyage';
const ink='#121027',red='#ff4028',lime='#e2ff49',white='#fff6de';
const seq=(n:number,fn:(i:number)=>React.ReactNode)=>Array.from({length:n},(_,i)=><React.Fragment key={i}>{fn(i)}</React.Fragment>);
function Runner({phase,jump}:{phase:number,jump:number}){
 const swing=Math.sin(phase)*55*(1-jump)+55*jump;
 const limb=(arm:boolean,near:boolean)=><g transform={`translate(0 ${arm?2:14}) rotate(${swing*(near?1:-1)*(arm?-1:1)}) translate(-2 -2)`} stroke={ink} strokeWidth={.28}>
 <rect width="4" height="12" fill={arm?near?red:'#a32634':near?'#453c76':'#292345'}/>
 <path d="M0 7h4v1H0zM0 9h4v3H0z" fill={near?white:lime}/><path d="M0 10h3v1H0z" fill={ink} stroke="none"/></g>;
 return <g transform={`translate(555 ${1548-24*(14*Math.cos(.209)+10*Math.cos(Math.abs(swing)*Math.PI/180-.209)+2*Math.sin(Math.abs(swing)*Math.PI/180-.209))-225*jump}) scale(24) rotate(12)`}>
 {limb(false,false)}{limb(true,false)}<rect x="-2" width="4" height="12" fill={white} stroke={ink} strokeWidth=".25"/><path d="M-2 9h4v2h-4z" fill={ink}/>
 <path d={`M0 0L-6 1L-12 ${-1+Math.sin(phase)}L-19 0L-13 -3L-7 -2Z`} fill={lime}/>
 <rect x="-4" y="-8" width="8" height="8" fill={white} stroke={ink} strokeWidth=".35"/>
 <path d="M-4 -7h8v1h-8zM-4 -2h8v1h-8z" fill={red}/><path d="M-2 -5.8H4.3V-2.6H-2Z" fill={ink}/><path d="M1 -5h3v1.5H0Z" fill={lime}/><path d="M-4 -5h2v2h-2z" fill={ink}/>
 {limb(false,true)}{limb(true,true)}</g>
}
function Race(){
 const f=useCurrentFrame(),s=Math.floor(f/144),a=f%144,end=s===4;
 const d=f+Math.max(0,f-144)*.5+Math.max(0,f-288)*.35;
 const jump=s===2?.63*Math.pow(Math.sin(a*Math.PI/72),2):0;
 const speed=[4.32,5.61,7.13,5.61,5.61][s];
 const val=(speed+([0,4.32,5.61,7.13,5.61][s]-speed)*Math.exp(-a/9)).toFixed(2);
 return <svg width="1080" height="1920" style={{background:ink,fontFamily:'Anton'}}>
 <defs><pattern id="flag" width="104" height="104" patternUnits="userSpaceOnUse" patternTransform={`translate(${-d*6} 0)`}><rect width="104" height="104" fill={white}/><path d="M0 0h52v52H0zM52 52h52v52H52z"/></pattern></defs>
 <g transform="rotate(-7 540 960)">
 <rect x="-200" width="1500" y="-150" height="855" fill={end?lime:red}/>
 <circle cx="490" cy="1050" r={390+10*Math.cos(f*Math.PI/12)} fill={red}/>
 {seq(33,i=><rect x={1300-(i*337+d*(6+i%10))%2000} y={710+i*27} width={100+i%7*79} height={i%5===0?13:4} fill={i%3?ink:lime}/>) }
 <rect x="-200" width="1500" y="1560" height="104" fill="url(#flag)"/>
 <ellipse cx="525" cy="1542" rx={220-70*jump} ry="15" fill={lime}/>
 <Runner phase={d*Math.PI/22} jump={jump}/>
 <g transform={`translate(${Math.exp(-a/5)*-340} 0) skewX(-8)`}>
 <text x="610" y="386" textAnchor="middle" fontSize="213" textLength="895" lengthAdjust="spacingAndGlyphs" fill={ink}>{['HOW FAST?','SPRINT!','JUMP!','YOUR SPEED','Phaze Client'][s]}</text>
 <text x="625" y={end?640:602} textAnchor="middle" fontSize={end?122:208} fill={end?ink:white}>{end?'Get it on Modrinth':val}{!end&&<tspan fontSize="115"> m/s</tspan>}</text></g>
 </g>
 <text x="62" y="117" fontSize="60" fill={ink}>Phaze Client</text><path d="M828 69h54l-30 48h-54zm75 0h54l-30 48h-54zm75 0h54l-30 48h-54z" fill={ink}/>
 <text x="540" y="1810" fontSize="74" textAnchor="middle" fill={lime}>{['Check your walking speed','Watch the numbers climb','Sprint and jump','See it as you play','Movement Speed'][s]}</text>
 </svg>
}
const Ad=({ru}:{ru:boolean})=><AbsoluteFill>{ru?<Voyage/>:<Race/>}<Audio src={staticFile(ru?'RU.wav':'EN.wav')}/></AbsoluteFill>;
registerRoot(()=> <>{[false,true].map(ru=><Composition key={String(ru)} id={ru?'RU08':'EN08'} component={Ad} defaultProps={{ru}} width={1080} height={1920} fps={60} durationInFrames={720}/>)}</>);
