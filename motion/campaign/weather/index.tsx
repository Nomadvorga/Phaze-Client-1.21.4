import React from 'react';
import {AbsoluteFill,Audio,Composition,Img,registerRoot,staticFile,useCurrentFrame,random} from 'remotion';

const list=(n:number)=>Array.from({length:n},(_,i)=>i);
const r=(i:number)=>random(i+37);
const ease=(x:number)=>x<=0?0:x>=1?1:x*x*(3-2*x);
const cream='#fff6db';
function Cat({t,small,hug}:{t:number,small:boolean,hug:number}){
 const fur=small?'#ffac51':'#353047',dark=small?'#d76735':'#211f38';
 const bob=Math.sin(t*4+Number(small))*3;
 return <g transform={`translate(${small?655-hug*43:425+hug*43} 1530) scale(${small?-.79:1} ${small?.79:1})`}>
  <ellipse cy="4" rx="106" ry="18" fill="#241329" opacity=".5"/>
  <path d={`M-30 -10 Q-210 32 -178 ${-79+bob*5} q10 -38 39 -28`} stroke={fur} strokeWidth="38" fill="none" strokeLinecap="round"/>
  <path d={`M-178 ${-79+bob*5} q10 -38 39 -28`} stroke={small?cream:'#706181'} strokeWidth="39" fill="none" strokeLinecap="round"/>
  <path d="M-84 0Q-117 -45 -72 -102L-46 -181H46L71 -101Q114 -44 84 0Z" fill={fur}/>
  <path d="M-82 -80L-27 -67 -92 -58M-92 -39L-41 -31 -93 -18M88 -66L37 -54 93 -44" fill={dark}/>
  <g transform={`translate(${hug*12} ${bob}) rotate(${hug*11-5+Math.sin(t*2)*2} 0 -170)`}>
   <path d="M-58 -168L-125 -109L-94 -114L-91 -88L-22 -162" fill={small?'#256c83':'#ca3645'}/>
   <rect x="-65" y="-182" width="130" height="38" rx="14" fill={small?'#67d7ce':'#ff5144'}/>
   <path d="M-83 -241L-92 -317L-34 -278Q0 -286 34 -278L91 -317L82 -239Q113 -155 0 -157Q-111 -155 -83 -241" fill={fur} stroke={small?'#ffdc87':'#746083'} strokeWidth="4"/>
   <path d="M-38 -275L-24 -238L-19 -279M-11 -280L0 -222L12 -280M24 -278L29 -242L42 -280" fill={dark}/>
   <path d="M-73 -206L-126 -211M-74 -194L-117 -182M73 -206L126 -211M74 -194L117 -182" stroke={fur} strokeWidth="5"/>
  </g>
 </g>
}
function Lake(){
 const t=useCurrentFrame()/60;
 const step=(a:number,b:number)=>ease((t-a)/(b-a));
 const clear=step(2.26,3.65), dusk=step(5,7.78),hug=step(7.1,8.05),end=step(9.22,9.78);
 const ink=(a:string,b:string,c:string)=>'rgb('+[0,2,4].map(i=>{const v=(s:string)=>parseInt(s.slice(i,i+2),16);return Math.round(v(a)*(1-clear)+v(b)*(clear-dusk)+v(c)*dusk)}).join(',')+')';
 const sunX=742-202*dusk, sunY=635+306*dusk;
 const zoom=1+.064*step(0,2.3)-.064*clear+.08*step(5,9.2)-.08*end;
 const land=ink('183853','165265','472847');
 const words=[
 [0,2.36,'I promised you','a sunset.',112],
 [2.36,4.87,'Weather Changer','Clear the rain.',100],
 [4.87,7.3,'Time Changer','Pick sunset.',110],
 [7.3,9.34,'Just like','I promised.',116],
 ] as const;
 return <AbsoluteFill style={{background:'#252342',fontFamily:'Archivo'}}>
 <style>{`@font-face{font-family:Archivo;src:url(${staticFile('archivo-black.woff2')})}`}</style>
 <Audio src={staticFile('lake.wav')}/>
 <svg width="1080" height="1920" viewBox="0 0 1080 1920">
 <defs>
 <linearGradient id="sky" x2="0" y2="1"><stop stopColor={ink('192441','176899','392450')}/><stop offset=".59" stopColor={ink('486583','58bada','ed6369')}/><stop offset="1" stopColor={ink('aac9ce','fff1c3','ffcf6e')}/></linearGradient>
 <linearGradient id="lake" x2="0" y2="1"><stop stopColor={ink('8bb0c2','7bdfd9','ffab6d')}/><stop offset=".55" stopColor={ink('35557a','20879f','9c466c')}/><stop offset="1" stopColor="#282544"/></linearGradient>
 <path id="pine" d="M-4 0V-19L-42 -13L-20 -47L-34 -43L-14 -75L-26 -70L0 -126L28 -68L15 -75L36 -40L22 -47L43 -13L4 -19V0Z"/>
 <path id="cloud" d="M0 0Q28 -65 97 -59C114 -159 238 -186 284 -91Q347 -126 389 -43Q454 -49 476 0Z"/>
 </defs>
 <g transform={`translate(540 1080) scale(${zoom}) translate(-540 -1080)`}>
 <rect width="1080" height="1120" fill="url(#sky)"/>
 <g opacity={clear} transform={`translate(${sunX} ${sunY})`}>
 {[300,240,183].map(a=><circle key={a} r={a+Math.sin(t*3)*5} fill="#ffeb97" opacity=".18"/>)}
 <circle r={129+43*dusk} fill="#fffaaf"/>
 </g>
 <g fill={cream} opacity={dusk}>{list(39).map(i=><path key={i} d="M0 -15L3 -3L10 0L3 3L0 15L-3 3L-10 0L-3 -3Z" transform={`translate(${r(i)*1080} ${r(50+i)*750}) scale(${.55+.4*Math.sin(t*4+i)})`}/>)}</g>
 {list(8).map(i=>{const sign=i%2?1:-1;return <g key={i} transform={`translate(${(sign>0?450:170)+sign*(clear*(438+i*12)+t*5)+100*Math.sin(i*7)} ${725+i*29}) scale(${1.4-.08*i})`}>
 <use href="#cloud" y="10" fill="#192345" opacity=".21"/><use href="#cloud" fill={ink(i%3?'637d98':'829ab0','fff6d9','ffb87e')}/></g>})}
 <g opacity={clear}>{[0,1].map(i=><use key={i} href="#cloud" transform={`translate(${i?891-t*7:-206+t*9} ${i?825:682}) scale(1 .55)`} fill={ink('8896b0','fff9df','ff9976')}/>)}</g>
 <g transform={`translate(${(t-3)*131-110} ${720-19*t})`} fill="none" stroke={land} opacity={clear} strokeWidth="6">{list(5).map(i=><path key={i} transform={`translate(${-i*68} ${i%2*36+i*15}) scale(${1-i*.1} ${.5+.7*Math.sin(t*7+i)})`} d="M-29 -16Q-6 -14 0 0Q12 -17 31 -16"/>)}</g>
 <path d="M-20 812L149 702L390 919L482 854L623 964L882 732L1100 902V1120H-20Z" fill={ink('587393','5b9db5','cf5866')}/>
 <path d="M149 702L236 886L190 863L270 1040L389 919ZM882 732L790 965L867 913L837 1020L1100 902Z" fill={ink('435c81','4884a7','b03e60')}/>
 <path d="M67 755L149 702L254 797L174 769L145 793L122 749ZM794 811L882 732L977 806L914 788L897 804L860 775Z" fill={ink('abc3d2','fff7dc','ffb381')}/>
 {list(2).map(j=><g key={j} fill={j?land:ink('334f71','307b90','81385b')} transform={`translate(540 0) scale(${1+j*(zoom-1)} 1) translate(-540 0)`}>
 {list(66).map(i=>{const x=i*18-45,y=1078+j*75-(Math.abs(x-540)*.35)+24*Math.sin(i*.2+j);return <g key={i} transform={`translate(${x} ${y})`}><rect width="19" height="290"/><use href="#pine" transform={`scale(${.21+r(i+100*j)*.62})`}/></g>})}
 </g>)}
 <rect y="1080" width="1080" height="840" fill="url(#lake)"/>
 {list(100).map(i=><rect key={i} x={r(i+50)*1150-100+24*Math.sin(t*1.7+i)} y={1090+700*r(i)} width={30+r(i+40)*151} height={3+i%8} rx="5" fill={i%2?cream:land} opacity=".26"/>)}
 <g opacity={clear} fill="#fff3a4">{list(28).map(i=><rect key={i} x={sunX-100+r(i)*95+Math.sin(t*3+i)*32} y={1084+i*12} width={185-i*4} height={4+i%6} rx="4"/>)}</g>
 {[-1,1].map(s=><g key={s} transform={`translate(${540+s*552} 0) scale(${-s} 1)`} fill={land}>
 <path d="M0 983L191 1090L302 1112L0 1124Z"/>{list(7).map(i=><use key={i} href="#pine" transform={`translate(${i*35} ${1060+i*7}) scale(${(7-i)*.39+r(i+s)*.5})`}/>)}</g>)}
 <path d="M276 1432H804L1180 2000H-100Z" fill="#241d37"/>
 {list(9).map(i=>{const y=1432+30*i+4*i*i,w=265+(y-1432)*.63,h=30+8*i;return <g key={i} transform={`translate(540 ${y})`}>
 <path d={`M${-w} 0H${w}l${h*.63} ${h}H${-w-h*.63}Z`} fill={ink('595471','ba7a54',i%2?'985068':'884360')}/>
 <path d={`M${-w} 2H${w}`} stroke="#ffcb8d" strokeWidth="4" opacity=".55"/>
 {[-1,1].map(s=><circle key={s} cx={s*(w-28)} cy={h*.54} r="5" fill="#422843"/>)}
 </g>})}
 <Cat t={t} small={false} hug={hug}/><Cat t={t} small hug={hug}/>
 <g transform={`translate(540 ${1155-step(7.9,10)*82}) scale(${step(7.83,8.1)*(1+.08*Math.sin(t*8))})`}><path fill="#f74252" stroke={cream} strokeWidth="5" d="M-6 36V24H-18V12H-30V0H-42V-30H-30V-42H-6V-30H6V-42H30V-30H42V0H30V12H18V24H6V36Z"/></g>
 {[-1,1].map(s=><g key={s} transform={`translate(${540+s*527} 1920) scale(${-s} 1)`}>{list(20).map(i=><path key={i} fill={i%2?'#252341':'#392949'} transform={`translate(${r(i)*220-105} 58) rotate(${r(81+i)*85-27+4*Math.sin(i+t*2)}) scale(${.55+r(i+38)})`} d="M0 0Q-47 -128 0 -313Q61 -155 0 0"/>)}</g>)}
 <g opacity={1-step(2.35,3.08)} stroke="#d0edff">{list(215).map(i=><path key={i} d={`M${(r(i)*1200+3600-284*t)%1200-60} ${(r(i+500)*2070+t*(1370+300*r(i)))%2070-80}l-10 50`} strokeWidth={2+i%4} opacity={.24+r(i)*.44}/>)}</g>
 </g>
 {words.map(([a,b,line,title,size],i)=>{const feature=i===1||i===2;const enter=step(a,a+.27);return <g key={a} transform={`translate(540 ${330+(1-enter)*54-step(b-.22,b)*48})`} opacity={(i?enter:1)*(1-step(b-.22,b))} textAnchor="middle" fill={cream} letterSpacing="-4">
 {feature&&<rect x="-289" width="578" y="-65" height="94" rx="47" fill="#24223f"/>}
 <text fontSize={feature?49:100} letterSpacing={feature?-1:-5}>{line}</text>
 <text y="143" fontSize={size} fill="#212341" opacity=".38">{title}</text>
 <text y="136" fontSize={size} stroke="#212341" strokeOpacity=".18" strokeWidth="7" paintOrder="stroke">{title}</text></g>})}
 </svg>
 <AbsoluteFill style={{alignItems:'center',color:cream,opacity:end,transform:`translateY(${80*(1-end)}px)`}}>
 <Img src={staticFile('mark.png')} style={{width:160,marginTop:154}}/>
 <div style={{fontSize:123,letterSpacing:-7,marginTop:18}}>Phaze Client</div>
 <div style={{fontSize:51,background:cream,color:'#382340',borderRadius:75,padding:'23px 49px',marginTop:25,letterSpacing:-2}}>Get it on Modrinth</div>
 </AbsoluteFill>
 <AbsoluteFill style={{backgroundImage:`url(${staticFile('paper.png')})`,mixBlendMode:'overlay',opacity:.58}}/>
 </AbsoluteFill>;
}
registerRoot(()=> <Composition id="Weather" component={Lake} durationInFrames={720} width={1080} height={1920} fps={60}/>);
