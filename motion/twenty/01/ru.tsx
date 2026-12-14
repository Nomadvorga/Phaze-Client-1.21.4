import React from 'react';
import {Audio,Composition,registerRoot,staticFile,useCurrentFrame} from 'remotion';
const plum='#290f35',ivory='#fff6dc',rose='#ff3879',gold='#ffcb61';
const range=(n:number)=>Array.from({length:n},(_,i)=>i);
function Model({step,look}:{step:number,look:number}){
 const [coat,shade,light,pants]=[[rose,'#af124e','#ffa5bd','#54328f'],['#83eddd','#12868b','#efffe7','#243d66'],['#c799ff','#7141b2','#ffe1ff','#471645']][look];
 const skin='#ef986a',hair='#431d32';
 function block(x:number,y:number,width:number,height:number,d:number,color:string,side:string){return <g stroke={plum} strokeWidth={.1} strokeLinejoin="round"><path d={`M${x} ${y}l${d} ${-.5*d}h${width}v${height}l${-d} ${.5*d}Z`} fill={side}/><path d={`M${x} ${y}l${d} ${-.5*d}h${width}l${-d} ${.5*d}Z`} fill={light}/><rect x={x} y={y} width={width} height={height} fill={color}/></g>}
 function leg(i:number){return <g transform={`translate(${i<0?-4:0} 20) rotate(${step*i*14} 2 0)`}>
 {block(0,0,4,12,1.35,pants,plum)}<path fill={shade} d="M0 0H4V1H0ZM0 5H4V6H0Z"/><path d="M.3 1H1V5H.3ZM.3 6H1V8H.3Z" fill={coat}/>
 {block(-.08,8,4.16,4,1.35,ivory,shade)}<path d="M0 9H4V10H0ZM0 11H4V12H0Z" fill={coat}/><path d="M1 9H2V10H1Z" fill={gold}/></g>}
 function arm(i:number){return <g transform={`translate(${i<0?-8:4} 8) rotate(${-i*10-step*i*9} 2 0)`}>
 {block(0,0,4,12,1.35,coat,shade)}<path fill={skin} d="M0 10H4V12H0Z"/><path fill={light} d="M0 0H1V7H0ZM0 8H4V9H0Z"/><path fill={plum} d="M0 9H4V10H0Z"/><path fill={gold} d="M1 9H2V10H1Z"/>
 <path fill={ivory} d="M1 3H2V2H3V3H4V4H3V5H2V4H1Z"/></g>}
 return <g transform={`translate(-.8 ${-16+Math.abs(step)*.45})`}>
 {arm(1)}{leg(1)}{leg(-1)}{block(-4,8,8,12,1.35,coat,shade)}
 <path fill={plum} d="M-2 8H2V10H1V17H-2ZM-4 18H4V20H-4Z"/>
 <path fill={light} d="M-4 8H-2V10H-1V12H-2V11H-3V10H-4ZM1 10H2V8H4V10H3V11H2V12H1ZM-4 16H4V17H-4Z"/>
 <path fill={gold} d="M-1 10H1V11H-1ZM-1 18H1V20H-1ZM2 13H3V14H2Z"/>{arm(-1)}
 <g transform={`rotate(${step*3} 0 8)`}>{block(-4,0,8,8,2.7,hair,plum)}
 <path fill={skin} d="M-4 3H2V4H3V8H-4Z"/><path fill={hair} d="M-4 3H-1V4H-4ZM0 3H2V5H1V4H0Z"/>
 <path fill={ivory} d="M-4 5H-2V6H-4ZM0 5H2V6H0Z"/><path fill={plum} d="M-3 5H-2V6H-3ZM1 5H2V6H1Z"/>
 <path fill="#db5853" d="M-2 7H0V7.5H-2ZM-4 6H-3V6.5H-4ZM1 6H2V6.5H1Z"/>
 {block(-4.25,-.65,8.5,3,2.7,coat,shade)}<path fill={light} d="M-4 0H-2V1H-4ZM-2 1H0V2H-2Z"/>
 <path fill={gold} d="M2 1H3V0H4V1H5V2H4V3H3V2H2ZM3 6H4V8H3Z"/></g></g>
}
function Ad(){
 const f=useCurrentFrame(),s=f<180?0:f<360?1:f<540?2:3,end=s===3,t=f%180;
 const step=Math.sin(f*Math.PI/36),look=f<108?0:f<360?1:f<468?2:0;
 const dark=s===1||end,fg=dark?ivory:plum,ac=dark?'#ffabcc':'#a50e54';
 const line=(txt:string,y:number,width:number,h:number,italic=false,color=fg)=><text x="540" y={y} textAnchor="middle" fontFamily={italic?'Georgia':'Arial'} fontWeight="bold" fontStyle={italic?'italic':'normal'} fill={color} fontSize={h} textLength={width} lengthAdjust="spacingAndGlyphs">{txt}</text>;
 const doll=<Model step={step} look={look}/>;
 return <><Audio src={staticFile('silk.wav')}/><svg width="1080" height="1920">
 <defs><linearGradient id="sky" x2=".4" y2="1"><stop stopColor={dark?plum:'#ffded5'}/><stop offset="1" stopColor={dark?'#84235b':'#ff85b1'}/></linearGradient><linearGradient id="cat" x2="0" y2="1"><stop stopColor={dark?'#fc74b0':'#ffbc76'}/><stop offset="1" stopColor={ivory}/></linearGradient>
 <pattern id="checks" width="184" height="184" patternUnits="userSpaceOnUse" patternTransform={`translate(0 ${f%72*184/72}) skewX(-27)`}><path d="M0 0H92V92H0ZM92 92H184V184H92Z" fill={plum}/></pattern></defs>
 <rect width="1080" height="1920" fill="url(#sky)"/>
 {range(6).map(i=><rect key={i} x={155-i*38} y={513-i*17} width={770+i*76} rx={385+i*38} height="1410" fill={i===0?'url(#cat)':'none'} stroke={fg} opacity={i===0?1:.45} strokeWidth="3"/>)}
 <path d="M0 1345H1080V1920H0Z" fill="url(#sky)"/><path d="M0 1345H1080V1920H0Z" fill="url(#checks)" opacity=".15"/>
 <path d="M273 1345H807L1290 1920H-210Z" fill={dark?plum:ivory}/>
 <ellipse cx="540" cy="1376" rx={232+step*16} ry="34" fill={dark?rose:plum} opacity=".5"/>
 {range(12).map(i=><g key={i} transform={`translate(${(i%2?895:160)+Math.sin(i*7)*80} ${552+Math.floor(i/2)*151}) scale(${.67+.47*Math.sin(i*6.8+f*.086)})`}><path d="M0 -87Q4 -6 62 0Q4 6 0 87Q-4 6 -62 0Q-4 -6 0 -87" fill={i%3?ivory:gold} stroke={plum} strokeWidth="2"/></g>)}
 <g transform={`translate(${540+step*14} 979) scale(${24.2+1.3*Math.cos(t*.09)})`}>{doll}</g>
 {(s===1||s===2)&&<g transform={`translate(186 680) scale(${s===1?Math.min(1,.12+t/15):1})`}><rect x="-126" y="-177" width="252" height="354" rx="126" fill={plum} stroke={gold} strokeWidth="5"/><g transform="scale(8.7)">{doll}</g></g>}
 <path d="M68 109H306M774 109H1012M87 1752H993" stroke={fg} strokeWidth="3"/>
 {line(end?'ТВОЙ СТИЛЬ':'Phaze Client',128,380,58)}
 <g transform={`translate(${85*Math.exp(-t*.17)} 0)`}>
 {line(['Покажи','Твой скин','Мини-копия','Phaze'][s],309, end?671:816,174,true,ac)}
 {line(['свой стиль','в углу экрана','движется','Client'][s],461, end?700:920,146)}</g>
 {end?<><rect x="106" y="1486" width="868" height="150" rx="75" fill={ivory}/>{line('Скачай на Modrinth',1585,751,79,false,plum)}</>:line(['Как тебе мой скин?','Даже от первого лица','вместе с тобой'][s],1579,828,88,true)}
 {range(4).map(i=><circle key={i} cx={486+36*i} cy="1692" r={s===i?11:5} fill={fg}/>)}
 {[108,180,360,468,540].map(k=>f>=k&&f<k+11&&<rect key={k} width="1080" height="1920" fill="white" opacity={.76*(1-(f-k)/11)**3}/>)}
 </svg></>
}
registerRoot(()=> <Composition id="RU01" component={Ad} width={1080} height={1920} fps={60} durationInFrames={720}/>);
