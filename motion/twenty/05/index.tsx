import React from 'react';
import {AbsoluteFill,Audio,Composition,registerRoot,staticFile,useCurrentFrame} from 'remotion';
import '@fontsource/archivo-black';
const range=(n:number)=>Array.from({length:n},(_,i)=>i);
const ease=(x:number)=>{x=Math.max(0,Math.min(1,x));return x*x*(3-2*x)};
const {sin,cos}=Math;
const gradient=(id:string,...colors:string[])=><linearGradient id={id} x2="0" y2="1">{colors.map((c,i)=><stop key={i} offset={i/(colors.length-1)} stopColor={c}/>)}</linearGradient>;
const cross=<path d="M-21 0H21M0 -21V21" stroke="#152438" strokeWidth="11"/>;
const reticle=<>{cross}<path d="M-20 0H20M0 -20V20" stroke="white" strokeWidth="5"/></>;
const stone=['#fff6ca','#f4b579','#b36165'],gold=['#fff689','#ffac25','#da532d'],tile=['#82f7db','#1da99f','#22617c'],rock=['#534474','#413766','#282649'];
const top='M0 -40L80 0 0 40 -80 0Z',left='M-80 0L0 40V130L-80 90Z',right='M0 40L80 0V90L0 130Z';
function cube(i:number,j:number,h:number,c:string[],k:string,lit='',dy=0){return <g key={k} transform={`translate(${(i-j)*80} ${(i+j)*40-h*90+dy})`} strokeLinejoin="round">
 {[top,left,right].map((d,l)=><path key={l} d={d} fill={c[l]} stroke="#392749" strokeWidth="2.5"/>)}
 <path d="M-76 6L-4 42V124M4 43L76 7" stroke="#fff" opacity=".46" fill="none" strokeWidth="4"/>
 <path d="M-65 40l18 9v10l-18 -9zM-36 95l25 12v10l-25 -12zM36 53l26 -13v12L36 65z" opacity=".14" fill="#2d204c"/>
 {c===gold&&<path d="M-40 42l21 34 -21 12 -21 -34zM40 42l21 12 -21 34 -21 -12z" fill="#fff8ab"/>}
 {lit&&<>{[top,left,right].map((d,l)=><path key={l} d={d} fill={lit} fillOpacity={lit==='#57ffef'?.48:0} stroke={lit} strokeWidth="7"/>)}</>}
 </g>}
const build=[[-2,1],[-2,2],[2,1],[2,2],[-2,3],[2,3],[-2,4],[2,4],[-1,4],[1,4],[0,4]];
function Arch({f}:{f:number}){
 const stage=Math.min(10,Math.max(1,Math.floor((f-240)/30)+2)),[x,y]=build[stage];
 const zoom=1+.32*ease(f/115)-.48*ease((f-216)/254)+.035*sin(f/88);
 const px=x*80,py=x*40-y*90;
 return <>
 <defs>{gradient('sky','#201443','#714391','#fa8474','#ffda8a','#744081','#241848')}</defs>
 <rect width="1080" height="1920" fill="url(#sky)"/>
 <circle cx={540+sin(f/230)*130} cy={950-f*.16} r="344" fill="#ffecaa"/>
 {range(16).map(i=><path key={i} transform={`translate(${(i*397+f*.34)%1650-430} ${610+i*59})`} d="M0 0h66v-17h44v-19h85v20h50v16h120v10H0Z" fill="#ffe8b8" opacity=".42"/>)}
 {range(3).map(l=><path key={l} fill={['#be5778','#703875','#332153'][l]} d={`M-10 1940V${1150+l*193} `+range(26).map(i=>`H${i*46}V${1160+l*188-Math.round(4*sin(i*.46+l)+2*cos(i*1.32))*34}`).join(' ')+'V1940Z'}/>)}
 <g transform={`translate(${540-135*(zoom-1)} ${1170+sin(f/44)*10}) scale(${zoom})`}>
 {range(3).map(l=>range(7).flatMap(a=>range(5).map(b=>{let i=a-3,j=b-2;if(Math.abs(i)+Math.abs(j)>2+l||l<2&&(a<5&&b<3&&a+b<5))return null;return cube(i,j,l-2,l===2?(i===0?gold:tile):rock,`${l}-${a}-${b}`)})))}
 {range(build.length).sort((a,b)=>build[a][0]-build[b][0]).map(n=>{const [i,h]=build[n],t=f-240-(n-2)*30;if(n>=2&&t< -10)return null;return cube(i,0,h,h===4?(i===0?gold:tile):h===1?gold:stone,'b'+n,n===stage&&f>=120&&f<507?(f<210?'#fff652':'#57ffef'):'',n<2?0:-170*(1-ease((t+10)/10)))})}
 {f<507&&<g transform={`translate(${px+120*(1-ease(f/115))} ${py+10*(1-ease(f/115))})`}>{reticle}</g>}
 {f>=240&&f<510&&range(12).map(i=>{let r=(f%30)/30;return <rect key={i} x={px+sin(i*13)*(55+90*r)} y={py+cos(i*13)*80*r-60*r} width={14*(1-r)} height={14*(1-r)} fill="#fffac0"/>})}
 </g></>}
const flowers=[['#ffad71','#f5404e','#ae2845'],['#9ceeff','#477cf9','#3836af'],['#fffde1','#ebe7ff','#b9b6e0']];
function flower(i:number,f:number){const c=flowers[i];return <g transform={`skewX(${sin(f/43+i)*2})`}>
 <path fill="#86c858" d="M-12 0V-400h24V0zM0 -108h-60v-30h-47v-47h-30v-62h63v31h43v45H0Z"/>
 <path fill="#43a46e" d="M0 -65v-63h32v-46h50v-36h66v64h-29v45H66v36Z"/>
 <g transform="translate(0 -375)">{i===0?<><path fill={c[1]} d="M-140 -48h46v-44h76v31h70v-33h55v50h37v94H90v46H-80V54h-60Z"/><path fill={c[0]} d="M-140 -48h46v-44h76v31h-44v57h-78Z"/><path fill={c[2]} d="M-80 54h50V20h80V-8h94v58H90v46H-80Z"/></>:<>{range(8).map(j=><path key={j} transform={`rotate(${j*45})`} d={i===1?'M-34 0V-95h-16v-40h34v23h28v-36h32v86H28V0Z':'M-37 0V-115h18v-22h43v22h15V0Z'} fill={c[j%2]} />)}<rect x="-49" y="-49" width="98" height="98" fill={i===1?c[2]:'#ffb128'}/><rect x="-46" y="-46" width="60" height="43" fill={i===1?'#71baff':'#ffdf52'}/></>}</g></g>}
function Grove({f}:{f:number}){
 const n=Math.min(2,Math.max(0,Math.floor((f-120)/150))),t=f-120-n*150;
 const pan=ease((f-224)/46)+ease((f-374)/46),end=ease((f-555)/42),zoom=.74+.48*ease(f/125)-.58*end;
 return <>
 <defs>{gradient('wood','#051e2b','#0b554f','#ffdf8b','#66a160','#092930','#051724')}</defs>
 <rect width="1080" height="1920" fill="url(#wood)"/>
 {range(14).map(i=><g key={i} transform={`translate(${i*134-140-pan*(i%2?128:220)} 0)`} opacity={i%2?.27:.54} fill="#0d4145"><path d="M0 0h80v600l96 -140v90L80 708v756H0V868l-92 -120v-78L0 760Z"/><circle r="260" cy={260+i%4*61}/></g>)}
 {range(6).map(i=><path key={i} d="M0 0h80l-430 1460h-240Z" fill="#ffecae" opacity=".075" transform={`translate(${600+i*201-f*.24} 0)`}/>)}
 <g transform={`translate(540 ${1030+sin(f/56)*12}) scale(${zoom}) translate(${-540*(pan*(1-end)+end)} 375)`}>
 {range(22).map(i=><g key={i} transform={`translate(${i*136-800} 0)`}><ellipse rx="184" ry="84" fill="#387848"/>{range(5).map(j=><path key={j} transform={`rotate(${sin(i*8+j*4)*65}) scale(${.45+.5*cos(i*j)})`} d="M0 0Q-80 -100 0 -220Q80 -100 0 0" fill={['#4a984d','#7fb543','#255e43'][j%3]}/>)}</g>)}
 <rect x="-1600" width="4100" height="1400" fill="#123e37"/>
 {range(3).map(i=><g key={i} transform={`translate(${540*i} 0)`}>{flower(i,f)}</g>)}
 </g>
 {range(24).map(i=><g key={i} transform={`translate(${i%2?1110:-30} ${680+i*57}) scale(${i%2?-1:1} 1) rotate(${sin(i*7)*52+sin(f/58+i)*5})`}><path fill={['#062832','#0a3a39','#0e5041'][i%3]} d={`M0 0Q120 -115 ${174+sin(i)*95} 0Q100 72 0 0`}/></g>)}
 {f<564&&<g transform={`translate(${540-210*(1-ease(f/120))} ${1030+sin(f/56)*12})`}>{reticle}{t>=0&&<circle r={185+100*ease(t/34)} stroke="#fffcc2" strokeWidth="5" fill="none" opacity={1-ease(t/34)}/>}</g>}
 {t>=0&&t<113&&f<555&&<g transform={`translate(540 ${671+30*(1-ease(t/10))})`} opacity={ease(t/9)*(1-ease((t-102)/11))}><rect x="-220" y="-61" width="440" height="122" rx="27" fill="#051e29" stroke="#bbffa3" strokeWidth="3"/><g transform="translate(-149 43) scale(.18)">{flower(n,f)}</g><text x="29" y="19" fontSize="55" fontWeight="bold" fill="white">{['Мак','Василёк','Ромашка'][n]}</text></g>}
 </>}
function Ad({ru}:{ru:boolean}){const f=useCurrentFrame(),end=ru?570:540;
 const [start,a,b,note]= (ru?[[0,'Что за','цветок?','Наведи на него прицел'],[120,'Это же','мак!','Название сразу на экране'],[270,'А вот и','василёк!','Просто переведи прицел'],[420,'Узнаёшь','ромашку?','Подсказка перед глазами'],[end,'Phaze Client','Что найдёшь дальше?','Скачай на Modrinth']]:[[0,'Which','block?','Line up your next move.'],[120,'Make it','stand out.','Pick your outline color.'],[210,'Add a','splash of color.','Tint the block you’re aiming at.'],[360,'Right on','target.','One block at a time.'],[end,'Phaze Client','Build with precision.','Get it on Modrinth']]).filter(row=>Number(row[0])<=f).at(-1)! as [number,string,string,string];
 const cta=f>=end,accent=ru?'#dcff92':'#78ffea',q=ease((f-start)/16)*(ru&&[120,270].includes(start)?1-ease((f-start-104)/16):1);
 return <AbsoluteFill><Audio src={staticFile(ru?'grove.wav':'arch.wav')}/><svg width="1080" height="1920" textAnchor="middle" fontFamily={ru?'Arial':'Archivo Black'} fontWeight={ru?800:400}>
 {ru?<Grove f={f}/>:<Arch f={f}/>}
 {range(49).map(i=><path key={i} d="M0 -10L3 -3 10 0 3 3 0 10 -3 3 -10 0 -3 -3Z" fill="#fff7b1" opacity={.5+.49*sin(f*.054+i)} transform={`translate(${(i*313+sin(i+f/62)*56)%1080} ${(2300+i*491-f*.49)%1910}) scale(${i%4*.42+.36})`}/>)}
 <defs>{gradient('shade','#05152800',ru?'#051526':'#211338')}</defs><rect y="1380" width="1080" height="540" fill="url(#shade)"/>
 <text x="540" y="147" fontSize="43" fill={accent}>{cta?(ru?'Узнавай мир вокруг':'Block Overlay'):(ru?'Phaze Client':'Phaze Client  /  Block Overlay')}</text>
 <g opacity={q} transform={`translate(540 ${40*(1-q)})`} fill="#fff9e9"><text y="341" fontSize={cta?115:147} letterSpacing="-5">{a}</text><text y="491" fill={accent} fontSize={cta?75:b.length>12?93:145} letterSpacing="-4">{b}</text></g>
 <g transform={`translate(540 ${1650+40*(1-q)})`}>{cta&&<rect x="-418" y="-91" width="836" height="148" fill={accent} rx="74"/>}<text fill={cta?'#102436':'#fff9e9'} fontSize={cta?63:ru?52:49}>{note}</text></g>
 </svg></AbsoluteFill>}
registerRoot(()=> <>{[false,true].map(ru=><Composition key={String(ru)} id={ru?'RU05':'EN05'} component={Ad} defaultProps={{ru}} width={1080} height={1920} fps={60} durationInFrames={720}/>)}</>);
