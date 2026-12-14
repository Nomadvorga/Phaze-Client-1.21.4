import React from 'react';
import {Audio,Composition,registerRoot,staticFile,useCurrentFrame} from 'remotion';
const ink='#151128',paper='#fff8e2',red='#ff4238',yellow='#ffdf29',mint='#44ffcb';
const seq=(n:number)=>Array.from({length:n},(_,i)=>i);
const star=(a:number,b:number,n:number)=>seq(n*2).map(i=>`${Math.cos(i*Math.PI/n)*(i%2?a:b)},${Math.sin(i*Math.PI/n)*(i%2?a:b)}`).join(' ');
const ease=(x:number)=>1-(1-Math.min(1,Math.max(0,x)))**4;
function Boot({fresh=false}){
 const a=fresh?'#c0ff48':'#4af7ff',b=fresh?'#3bb659':'#1593cc',c=fresh?'#15716a':'#384097';
 const d='M-206 -238H78V-175H53V-6H105V39H191V79H235V208H-200V79H-180V-175H-206Z';
 return <g stroke={ink} strokeWidth={13}>
 <path d={d} fill={ink} transform="translate(15 23)" stroke={paper} strokeWidth={46}/><path d={d} fill={b}/>
 <path d="M-180 -180H53V-6H105V39H191V79H235V148H-120V78H-81V-62H-180Z" fill={a}/>
 <path d="M-200 80H-120V148H235V208H-200Z" fill={c}/>
 <path d="M-206 -238H78V-175H-206Z" fill={a}/>
 <path d="M-185 -217H8M-48 -146V-91M135 103H202" stroke="white" strokeWidth={22}/>
 <path d="M-181 112H-142M-103 177H-60M-22 177H21M59 177H102M140 177H183" stroke={a} strokeWidth={21}/>
 <path d="M-163 -47H-117V-90H-80V-47H-31V-6H-80V38H-117V-6H-163Z" fill={yellow}/>
 <path d="M8 -103H54M8 -55H54M43 1H90M88 46H134" strokeWidth={18}/>
 {!fresh&&<path d="M-102 -244V-217H-135V-185H-111V-133M170 34V69H135V97H102V128" fill="none"/>}</g>
}
function Ad(){
 const f=useCurrentFrame(),s=f<150?0:f<300?1:f<420?2:f<540?3:4,t=f-[0,150,300,420,540][s],w=Math.sin(f*Math.PI/30),pop=1+.12*Math.cos(t*.27)*Math.exp(-t*.09),end=s===4;
 const bg=[yellow,red,'#a48aff',mint,ink][s],fg=end?paper:ink;
 const line=(v:string,y:number,size:number,width:number,color=fg)=><text x={540} y={y} fontFamily="Impact" textAnchor="middle" fill={color} fontSize={size} textLength={width} lengthAdjust="spacingAndGlyphs">{v}</text>;
 const pct=f<60?9:f<120?7:f<150?6:5;
 return <><Audio src={staticFile('clutch.wav')}/><svg width="1080" height="1920">
 <defs><pattern id="dot" width="23" height="23" patternUnits="userSpaceOnUse" patternTransform="rotate(30)"><circle r="5" cx="8" cy="8" fill={end?mint:ink}/></pattern></defs>
 <rect width="1080" height="1920" fill={bg}/><path d="M0 0H1080V335L0 1060ZM0 1650L1080 990V1920H0Z" fill="url(#dot)" opacity=".17"/>
 <g transform={`translate(540 973) rotate(${f*.13})`}><polygon points={star(246,1920,24)} opacity=".22" fill={end?'#7661bb':paper}/>
 <polygon points={star(348,564,15)} fill={end?yellow:paper} stroke={ink} strokeWidth="11"/></g>
 {!end&&<><path d="M72 127H315M765 127H1008" stroke={ink} strokeWidth="7"/>{line('Phaze Client',150,65,377)}</>}
 <g transform={`translate(540 375) rotate(-4) skewX(-9) scale(${.83+.17*ease(t/13)}) translate(-540 -375)`}>
 {line(['MY BOOTS','ARMOR','SWAP IN','SAVED MY','Phaze'][s],end?362:370,end?284:190,end?820:854)}
 {line(['ARE AT…','NOTIFIER','THE SPARES!','BOOTS!','Client'][s],end?596:561,end?260:198,848,end?mint:ink)}</g>
 <g transform={`translate(540 ${980+w*18}) scale(${pop})`}>
 {s===2?<><g transform={`translate(${-214-640*ease((t-61)/25)} -66) rotate(-19) scale(.75)`}><Boot/></g><g transform={`translate(${218+650*(1-ease(t/24))-218*ease((t-61)/25)} 42) rotate(12) scale(${.8+.4*ease((t-61)/25)})`}><Boot fresh/></g>
 {t<71&&<path d="M150 160H-32V80L-166 205L-32 320V245H150Z" fill={yellow} stroke={ink} strokeWidth="13"/>}</>:<><g transform={`translate(-145 -63) rotate(${-23+w*4}) scale(.95)`}><Boot fresh={s>=3}/></g><g transform={`translate(104 74) rotate(${9-w*6}) scale(1.12)`}><Boot fresh={s>=3}/></g></>}
 {[-1,1].map(i=><g key={i} transform={`translate(${i*363} ${-i*262}) rotate(${i*13}) scale(${1+i*w*.16})`}><polygon points={star(38,109,4)} fill={s<2?yellow:paper} stroke={ink} strokeWidth="9"/></g>)}
 </g>
 {s===0&&<g transform={`translate(540 1510) rotate(-4) scale(${1+.16*(1-ease((f%60)/19))}) translate(-540 -1510)`}><rect x="143" y="1400" width="794" height="245" rx="15" fill={ink}/>{line(`${pct}%`,1574,191,300,red)}{seq(20).map(i=><rect key={i} x={179+i*36.4} y="1596" width="31" height="23" fill={i<pct/5?red:'#5a5267'}/>)}</g>}
 {s===1&&<g transform={`translate(817 764) rotate(12) scale(${pop})`}><polygon points={star(128,166,12)} fill={yellow} stroke={ink} strokeWidth="9"/><g transform="translate(-540 0)">{line('5%',56,146,173,ink)}</g></g>}
 {s>0&&<g transform={`rotate(${end?0:-3} 540 1520)`}><rect x="79" y="1410" width="922" height="204" fill={end?mint:ink}/>
 {line(['','A ping when your boots','Just in time.','That was close.','Get it on Modrinth'][s],s===1?1494:1553,s===1?74:112,s===1?753:789,end?ink:paper)}
 {s===1&&line('are about to break.',1580,84,697,yellow)}</g>}
 {seq(21).map(i=><path key={i} d={`M${i*60-60} 1780l50 -74h31l-50 74Z`} fill={fg}/>)}
 </svg></>
}
registerRoot(()=> <Composition id="EN01" component={Ad} width={1080} height={1920} fps={60} durationInFrames={720}/>);
