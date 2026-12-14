import React from 'react';
import {Audio,Composition,registerRoot,staticFile,useCurrentFrame} from 'remotion';
const ink='#211935',paper='#fff5dc',gold='#ffcd42',mint='#55f2cb';
const seq=(n:number)=>Array.from({length:n},(_,i)=>i),cl=(n:number)=>Math.max(0,Math.min(1,n)),out=(n:number)=>1-(1-cl(n))**3;
const pop=(n:number)=>out(n/16)+.18*Math.sin(cl(n/22)*Math.PI);
function word(s:string,y:number,w:number,size:number,c=paper,r=0,x=540){return <g transform={`translate(${x} ${y}) rotate(${r})`}><text textAnchor="middle" fontFamily="Impact, sans-serif" fontSize={size} fill={c} stroke={ink} strokeWidth={12} paintOrder="stroke" textLength={w} lengthAdjust="spacingAndGlyphs" style={{filter:'drop-shadow(4px 9px 0px #211935)'}}>{s}</text></g>}
function star(x:number,y:number,s:number,c=paper){return <path transform={`translate(${x} ${y}) scale(${s})`} fill={c} d="M0 -60L10 -11 48 0 10 10 0 60 -10 10 -48 0 -10 -10Z"/>}
function burst(x:number,y:number,t:number){return t>=0&&t<35&&<g transform={`translate(${x} ${y})`}>{seq(14).map(i=><g key={i} transform={`rotate(${i*25.7}) translate(0 ${-80-out(t/35)*(200+60*(i%3))})`}>{star(0,0,1-t/35,i%2?gold:paper)}</g>)}</g>}
// Three cut-paper jewels and a folded gold bar
const shapes=['M-180 -45L-92 -145H92L180 -45 0 161Z','M-180 16L-140 -83 83 -128 168 -70 187 25 -85 102Z','M-130 -90L-65 -156H65L130 -90V90L65 156H-65L-130 90Z'];
function loot(i:number,x:number,y:number,s:number,r=0,h=1){return <g transform={`translate(${x} ${y}) rotate(${r}) scale(${s} ${s*h})`} strokeLinejoin="round">
 <path d={shapes[i]} fill={ink} stroke={ink} strokeWidth={47} transform="translate(5 13)"/><path d={shapes[i]} fill={['#43dfec',gold,'#3ee58a'][i]} stroke={paper} strokeWidth={19}/>
 {i===0?<><path fill="#1a8dc4" d="M-180 -45H180L0 161Z"/><path fill="#63ffed" d="M-85 -45H85L0 161Z"/><path fill="#285895" d="M85 -45H180L0 161Z"/><path fill="#ccfffb" d="M-180 -45L-92 -145 -85 -45 0 -145 85 -45 92 -145H-92Z"/><path fill="#fff" d="M-75 -30H-32L-12 98Z"/></>:i===1?<><path fill="#e48124" d="M-180 16L-140 -83 -45 -27 -85 102Z"/><path fill="#ffad14" d="M-45 -27L168 -70 187 25 -85 102Z"/><path fill="#fff4ac" d="M-140 -83L83 -128 168 -70 -45 -27Z"/><path fill={gold} d="M-8 -110L45 -120 -23 -32 -45 -27 -65 -40Z"/><path fill="#fff398" d="M-23 -32L-58 94 -85 102 -45 -27Z"/></>:<><path fill="#087960" d="M-130 -90L0 0 130 -90V90L65 156H-65L-130 90Z"/><path fill="#95ffc0" d="M-130 -90L-65 -156H65L130 -90 0 0Z"/><path fill="#17c384" stroke="#bcffbb" strokeWidth={9} d="M-79 -66L-41 -104H41L79 -66V66L41 104H-41L-79 66Z"/><path fill="#62ec92" d="M-73 34V-62L-39 -98H50Z"/></>}
 {star(-95,-86,.86,'white')}{star(108,9,.36,'white')}
 </g>}
function landscape(f:number){const multi=f>=300;return <>
 <rect width={1080} height={1920} fill="#ffaf46"/><circle cx={540} cy={890} r={450} fill="#ffdd72"/>
 <g transform={`translate(540 890) rotate(${f/12})`}>{seq(18).map(i=><path key={i} transform={`rotate(${20*i})`} d="M0 0L-94 -1400H94Z" fill="#fff596" opacity={.32}/>)}</g>
 {[0,1].map(i=><g key={i} transform={`translate(${i?810-f/4:-100+f/4} ${i?765:610})`}><path fill={paper} d="M0 0H87V-48H153V-105H300V-41H370V38H0Z"/></g>)}
 <path fill="#dd663e" d="M0 820H115V990H235V1100H805V945H948V864H1080V1400H0Z"/>
 <path fill="#874358" d="M0 1000H76V1090H165V1200H855V1100H1010V980H1080V1450H0Z"/>
 <rect y={1190} width={1080} height={730} fill="#743a3b"/>
 {seq(90).map(i=><rect key={i} x={i%10*108} y={1190+Math.floor(i/10)*92} width={108} height={92} fill={['#924535','#af5739','#723739','#984a3b'][i*i*7%11%4]}/>)}
 <path fill="#237450" d="M0 1180H1080V1520H930V1600H838V1510H610V1560H410V1505H200V1590H80V1510H0Z"/>
 <path fill="#80bd39" d="M0 1180H1080V1470H870V1520H780V1470H390V1510H230V1470H0Z"/>
 <path fill="#d0ec56" d="M0 1180H1080V1410H0Z"/>
 {seq(27).map(i=><rect key={i} x={i*137%1080} y={1200+i*83%190} width={52} height={12} fill="#afd041"/>)}
 {(multi?[1,0,2]:[0]).map((i,j)=>{const at=multi?360+j*45:240,t=f-at,p=cl(1+t/(multi?66:120)),x=multi?208+j*330:540,y=multi?1290+(j%2)*57:1290,hover=f<120;
 return <g key={i}><ellipse cx={x} cy={y+23} rx={multi?152:320} ry={multi?38:76} opacity={.2+.32*(hover?0:p)} fill={ink}/>
 {(!multi||t>=-66)&&loot(i,x+(multi?(1-p)*(j-1)*220:0),hover?885+45*Math.sin(f/16):y-(multi?560:390)*(1-p*p),multi?.77:1.55,hover?12*Math.sin(f/21):multi?(p-1)*235:(p-1)*360,hover?1:.29+.71*Math.abs(Math.sin((1-p)*Math.PI*2.5)))}{burst(x,y,t)}</g>})}
 {f<120?<>{word('WHY DOES',337,740,190,paper,-3)}{word('LOOT FLOAT?',542,913,202,mint,-3)}</>:f<240?<>{word('GIVE IT',320,640,190,paper,3)}{word('A SPIN.',533,784,241,gold,3)}</>:f<300?word('THUD!',490,870,318,mint,-6):<>{word('DROPPED LOOT',323,900,164,paper,-3)}{word('LANDS FLAT.',533,916,208,mint,-3)}</>}
 {word('ITEM PHYSICS',1700,612,106,gold,2)}
 </>}
function bag(f:number){const t=f%75,bump=f>=165&&f<345?Math.max(0,Math.sin(cl((t-15)/22)*Math.PI)):0;return <g transform={`translate(540 ${1260+12*Math.cos(f/8)}) rotate(${3*Math.sin(f/13)}) scale(${1+bump*.12} ${1-bump*.1})`} stroke={ink} strokeWidth={22} strokeLinejoin="round">
 <path d="M-100 -216V-322Q0 -385 100 -322V-216" fill="none" strokeWidth={57}/><path d="M-100 -216V-322Q0 -385 100 -322V-216" fill="none" strokeWidth={24} stroke={gold}/>
 <rect x={-361} y={-19} width={722} height={260} rx={53} fill="#bf3059"/><rect x={-293} y={-263} width={586} height={570} rx={99} fill="#ec4a4d"/>
 <rect x={-245} y={-225} width={490} height={149} rx={72} fill={ink}/>
 <path fill="#ff8059" d="M-289 -176Q0 -63 289 -176V-4L197 67H-197L-289 -4Z"/>
 <rect x={-214} y={102} width={428} height={165} rx={30} fill="#c83955"/><path d="M-193 157H186"/><rect x={108} y={144} width={42} height={66} fill={gold} strokeWidth={10}/>
 {[-163,100].map(x=><g key={x}><rect x={x} y={-122} width={63} height={215} fill="#974047"/><rect x={x-12} y={-55} width={87} height={70} rx={7} fill={gold} strokeWidth={14}/></g>)}
 {star(0,-28,.89,gold)}</g>}
function russian(f:number){const end=f>=345;return <>
 <rect width={1080} height={1920} fill="#633cca"/><rect width={1080} height={1920} fill="url(#grid)"/>
 <circle cx={540} cy={1050} r={480} fill="#8050ed"/>
 {seq(18).map(i=><g key={i}>{star(i*311%1080,200+(i*367+f*1.5)%1470,.3+.26*Math.sin(f/9+i),i%2?mint:paper)}</g>)}
 {f<120?<>{word('ЧТО Я',326,595,202,gold,-5)}{word('ПОДОБРАЛ?',545,923,194,paper,-5)}</>:end?<>{word('В ЧАТЕ ВИДНО,',320,908,144,paper,2)}{word('ЧТО И СКОЛЬКО',501,945,148,gold,2)}</>:word('ЗАБИРАЙ!',373,882,192,gold,-3)}
 <g transform={end?`translate(540 ${1510-1260*.49}) scale(.49) translate(-540 0)` :''}><ellipse cx={540} cy={1604} rx={351} ry={49} fill={ink} opacity={.54}/>{bag(f)}</g>
 {f<120?seq(3).map(i=><g key={i}>{loot(i,215+i*326+21*Math.sin(f/12+i),774-(i%2)*48+28*Math.cos(f/12+i),.72,18*Math.sin(f/14+i))}</g>):!end?seq(3).map(i=>{const t=f-120-i*75,p=cl(t/45);return <g key={i}>{t>=0&&t<45&&loot(i,540+(i%2?1:-1)*340*(1-p)**3,660+425*p*p,1.18*(1-p**5),360*(1-p))}{burst(540,1060,t-45)}</g>}):null}
 {['Алмаз ×3','Золотой слиток ×2','Изумруд ×5'].map((name,i)=>{const t=f-(end?360+i*45:165+i*75);if(t<0||(!end&&t>=30))return null;return <g key={i} transform={`translate(${540-(1-out(t/15))*1060} ${end?715+213*i:632}) rotate(${i%2?2:-2})`}>
 <path fill={ink} d="M-480 -92H480V91H-347L-402 130V91H-480Z"/>{loot(i,-376,0,.37)}<text x={-271} y={18} fontFamily="Arial" fontWeight="900" fontSize={52} fill={paper} textLength={i===1?722:589} lengthAdjust="spacingAndGlyphs"><tspan fill={gold}>[Подобрано] </tspan>{name}</text></g>})}
 </>}
function Ad({ru}:{ru:boolean}){const frame=useCurrentFrame(),f=5*Math.floor(frame/5),t=f-555;return <><Audio src={staticFile((ru?'RU':'EN')+'02.wav')}/><svg width="1080" height="1920" viewBox="0 0 1080 1920">
 <defs><pattern id="grid" width="78" height="78" patternUnits="userSpaceOnUse" patternTransform="rotate(-8)"><path d="M0 78V0H78" stroke="#a397ff" strokeWidth="4" fill="none" opacity=".45"/></pattern><pattern id="dots" width="9" height="9" patternUnits="userSpaceOnUse"><circle r="1.6" cx="3" cy="3" fill={ink} opacity=".14"/></pattern></defs>
 {t<15&&(ru?russian(f):landscape(f))}
 {t>=0&&<g><circle cx={540} cy={960} r={1180*out(t/15)} fill={ru?'#452594':ink}/>{t>=10&&<>
 {seq(16).map(i=><g key={i} transform={`translate(540 583) rotate(${i*22.5+f/4})`}><path d="M-10 315L10 315 0 460Z" fill={i%2?mint:gold}/></g>)}
 <g transform={`translate(540 566) scale(${pop(t-10)})`}>{ru?<g transform="scale(.74) translate(-540 -1260)">{bag(f)}</g>:loot(0,0,0,1.44,9*Math.sin(t/14))}</g>
 {word('Phaze Client',1160,932,212,paper,-3)}
 <g transform={`translate(540 1400) scale(${pop(t-25)}) rotate(2)`}><path fill={mint} d="M-475 -96H463L482 86H-461Z"/><text y={34} textAnchor="middle" fontFamily="Impact" fill={ink} fontSize={98} textLength={811} lengthAdjust="spacingAndGlyphs">{ru?'Скачай на Modrinth':'Get it on Modrinth'}</text></g></>}</g>}
 <rect width={1080} height={1920} fill="url(#dots)"/>
 </svg></>}
registerRoot(()=> <>{[false,true].map(ru=><Composition key={+ru} id={(ru?'RU':'EN')+'02'} component={Ad} defaultProps={{ru}} width={1080} height={1920} fps={60} durationInFrames={720}/>)}</>);
