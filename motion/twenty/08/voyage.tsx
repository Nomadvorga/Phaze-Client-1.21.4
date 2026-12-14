import React from 'react';
import {useCurrentFrame} from 'remotion';
const navy='#092842',cream='#fff1cc',gold='#ffbd62',coral='#f14a37';
const range=(n:number)=>Array.from({length:n},(_,i)=>i);
const ease=(x:number)=>.5-.5*Math.cos(Math.PI*Math.max(0,Math.min(1,x)));
export function Voyage(){
 const f=useCurrentFrame(), t=f/60,scene=t<2.4?0:t<5.4?1:t<9?2:3;
 const yaw=95+85*ease(t/1.5)+90*ease((t-2.4)/1.45)-90*ease((t-5.4)/1.45);
 const angle=yaw-180;
 return <svg width="1080" height="1920" style={{background:navy,fontFamily:'Georgia',textAnchor:'middle'}} fill={cream}>
 <defs>
 <linearGradient id="sky" x2="0" y2="1"><stop stopColor="#143a5a"/><stop offset=".55" stopColor="#ed8861"/><stop offset="1" stopColor={gold}/></linearGradient>
 <clipPath id="arch"><path d="M60 1420V845a480 480 0 0 1 960 0v575Z"/></clipPath>
 <clipPath id="tape"><rect x="110" width="860" y="1480" height="174"/></clipPath>
 </defs>
 <rect x="30" y="30" width="1020" height="1860" rx="14" stroke={gold} strokeWidth="3" fill="none"/>
 <text x="540" y="134" fontSize="69" fontWeight="bold">Phaze Client</text>
  <text x="540" y="278" fontWeight="bold" fontSize={85} fill={gold}>{['Где наш маяк?','Сверь координаты','Уже близко!','Мы на месте!'][scene]}</text>
 <g clipPath="url(#arch)">
 <rect y="350" width="1080" height="830" fill="url(#sky)"/>
 {range(37).map(i=><path key={i} transform={`translate(${(i*137+f*.06)%1080} ${400+i*79%390}) scale(${.5+.4*Math.sin(i+t*2)})`} d="M0 -16L3 -3L12 0L3 3L0 16L-3 3L-12 0L-3 -3Z"/>)}
 <g transform="translate(540 800)">
 <circle r="316" stroke={cream} strokeWidth="2" fill="none"/>
 {range(72).map(i=><path key={i} transform={`rotate(${i*5})`} stroke={cream} strokeWidth={i%9?2:6} d={`M0 -316v${i%9?14:35}`}/>)}
 {['С','В','Ю','З'].map((v,i)=><text key={v} x={360*Math.sin(i*Math.PI/2)} y={20-360*Math.cos(i*Math.PI/2)} fontSize="58" fontWeight="bold">{v}</text>)}
 <circle r="242" fill={cream}/>
 {range(8).map(i=><g key={i} transform={`rotate(${45*i}) scale(${i%2?.6:1})`}><path d="M0 -238L-44 0H0Z" fill="#edb469"/><path d="M0 -238L44 0H0Z" fill={gold}/></g>)}
 <g transform={`rotate(${angle})`}><path d="M0 -272L-48 0H48Z" fill={coral}/><path d="M0 -272V0H48Z" fill="#9b3036"/><path d="M0 272L-48 0H48Z" fill={navy}/><path d="M0 272V0H48Z" fill="#146074"/></g>
 <circle r="34" stroke={navy} strokeWidth="9" fill={gold}/><circle r="10" fill={navy}/></g>
 <path transform={`translate(${-angle*1.5} 0)`} d="M-100 1100L140 860L300 1040L365 990L562 1130L840 950L885 990L1100 790L1300 1100V1240H-100Z" fill="#355372"/>
 <g transform={`translate(${1170-285*ease((t-5.4)/1.5)} 1065)`}>
 <path d="M-19 -140L-360 -205L-360 -104Z" fill={gold} opacity={.26+.18*Math.sin(t*5)}/>
 <path d="M-40 0L-20 -125H20L40 0Z"/><path d="M-33 -38L-29 -66H29L33 -38ZM-24 -98L-20 -125H20L24 -98Z" fill={coral}/>
 <rect x="-20" y="-158" width="40" height="32" fill={gold} stroke={navy} strokeWidth="6"/><path d="M-35 -158L0 -187L35 -158Z" fill={navy}/></g>
 {range(6).map(i=><g key={i} transform={`translate(${-(f*(i+1)*.34)%220} ${1080+i*73})`}>
 <path d={`M0 0${'q55 -40 110 0t110 0'.repeat(7)}v150H0Z`} fill={['#248699','#146478','#155269','#0e4158','#0c354b',navy][i]} stroke="#81d6c1" strokeWidth="3"/>
 {range(8).map(k=><path key={k} d={`M${k*210+i*54%200} 46h${25+k*5}`} stroke={gold} strokeWidth="4"/>)}
 </g>)}
 <g transform={`translate(${350+t*32} ${1305+Math.sin(t*4)*13}) rotate(${Math.sin(t*3)*4})`}>
 <path d="M-178 -65H188L130 0H-112Z" fill={navy} stroke={gold} strokeWidth="6"/><path d="M-145 -42H160" stroke={coral} strokeWidth="12"/>
 <path d="M0 -64V-337" stroke={navy} strokeWidth="12"/><path d="M0 -339L-96 -320L0 -298Z" fill={coral}/>
 <path d="M-10 -285Q-156 -206 -161 -90H-10Z"/><path d="M10 -263L154 -88H10Z" fill={gold}/><path d="M-30 -231L-104 -110H-30Z" fill={coral}/></g></g>
 <path d="M60 1420V845a480 480 0 0 1 960 0v575" stroke={gold} strokeWidth="5" fill="none"/>
  <text x="540" y="1500" fontSize="51" fontFamily="Arial">Маяк · 128 64 −72</text>
  <text x="540" y="1610" fontSize="72" fontFamily="Arial" fontWeight="bold" fill={gold}>X {Math.round(96+32*ease((t-2.4)/3))}　Y 64　Z −{Math.round(38+34*ease((t-5.4)/3.6))}</text>
 <path d="M115 1660H965" stroke={gold} strokeWidth="2"/>
  <text x="540" y="1754" fontFamily="Arial" fontSize="54" fontWeight="bold">{['Координаты на экране','Плыви до X 128','Теперь до Z −72','Скачай на Modrinth'][scene]}</text>
 </svg>
}
