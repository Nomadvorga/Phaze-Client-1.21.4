import React from 'react';
import {Audio,Composition,registerRoot,staticFile,useCurrentFrame} from 'remotion';
const palettes=[
 ['192a52','839cc2','ffe1c8','a48ca5','59688b','38556d','172f4b','0b1d35','afd7dc','41698a','fff1d7'],
 ['531746','ff6347','ffda55','fa8050','c43c49','862455','481647','210e36','ffbd41','df3957','fff5b0'],
 ['131c63','328aff','9dffed','67b7fb','4270dc','274aa6','172769','090e39','65fff5','147ad4','eaffff'],
 ['361468','fb458c','ffbc4e','fc6964','be368b','71349e','222268','0e103f','01f5de','0077a8','fffccd'],
 ['171856','8656f5','ff9977','ee557f','a12d94','512e99','281870','0b1035','ffaf91','5542be','fff5aa']
].map(p=>p.map(x=>'#'+x));
const series=(n:number,fn:(i:number)=>React.ReactNode)=>Array.from({length:n},(_,i)=>fn(i));
function Lake(){
 const f=useCurrentFrame(),s=Math.floor(f/144),u=f%144,m=Math.min(1,u/26),v=(1-Math.cos(Math.PI*m))/2;
 const colors=palettes[s].map((color,i)=>`rgb(${[1,3,5].map(j=>Math.round(parseInt(color.slice(j,j+2),16)*v+parseInt(palettes[Math.max(0,s-1)][i].slice(j,j+2),16)*(1-v))).join(',')})`);
 const [night,sky,haze,peach,ridge,mid,front,ink,surf,blue,sun]=colors;
 const title=[['Краски мира','поблекли?'],['Добавь','тепла'],['Или немного','прохлады'],['Сделай цвета','сочнее'],['Выбери свои','цвета']][s];
 const ramp=(id:string,...stops:string[])=><linearGradient id={id} x2="0" y2="1">{stops.map((x,i)=><stop key={i} offset={i/(stops.length-1)} stopColor={x}/>)}</linearGradient>;
 return <><Audio src={staticFile('lake.wav')}/><svg width="1080" height="1920" fill="#fff9e7" fontFamily="Arial" fontWeight="700">
 <defs>{ramp('sky',night,sky,haze)}{ramp('lake',surf,blue,ink,ink)}{ramp('snow',sun,peach)}
 <path id="pine" d="M0 -180L-19 -123L-10 -125L-33 -85L-19 -88L-48 -42L-26 -48L-58 -12L-6 -18V0H6V-18L58 -12L26 -48L48 -42L19 -88L33 -85L10 -125L19 -123Z"/>
 <g id="land">
 <path fill={peach} d="M-100 970L180 747L345 875L443 815L506 879L750 732L904 820L1200 620V1120H-100Z"/>
 <path fill={ridge} d="M-100 900L208 586L264 674L296 689L422 841L466 820L715 1030L1022 692L1200 766V1120H-100Z"/>
 <path fill="url(#snow)" d="M86 712L208 586L264 674L296 689L422 841L466 820L574 912L456 846L434 875L336 805L324 833L221 659L235 721L197 687L158 744L168 688Z"/>
 <path fill={mid} d="M-100 710L176 884L202 876L277 939L336 923L546 1043L698 980L823 872L871 880L1022 692L1200 812V1120H-100Z"/>
 <path fill={peach} d="M620 1030L698 980L823 872L871 880L1022 692L961 845L930 839L856 933L811 914Z"/>
 <path fill={front} d="M-110 842L445 1085H675L1200 892V1121H-110Z"/>
 {series(69,i=>{let x=i*19-100;return <use key={i} href="#pine" fill={front} transform={`translate(${x} ${1118-Math.abs(x-547)*.37}) scale(${.16+.22*Math.cos(i*22)**2})`}/>})}
 <path fill={ink} d="M-100 1052L276 1081L469 1119H-100Z"/>
 <g transform="translate(217 1069)"><path fill={ink} d="M-84 22V-64L-29 -123H57L104 -58V24Z"/><path fill={sun} d="M-95 -57L-29 -130H61L108 -59H20L-29 -111L-78 -57ZM-48 -51H-23V-15H-48ZM28 -47H45V-19H28ZM55 -47H72V-19H55Z"/></g>
 {series(8,i=><use key={i} href="#pine" fill={ink} transform={`translate(${i<4?i*48-49:322+i*14} ${1100+i*2}) scale(${i<4?1.7-.3*i:1.4-.15*i})`}/>)}
 </g></defs>
 <rect width="1080" height="1120" fill="url(#sky)"/>
 <g transform={`translate(540 1120) scale(${1+.00021*f}) translate(-540 -1120)`}>
 <circle cx="678" cy={761+28*Math.cos(f/115)} r="171" fill={sun}/>
 {series(6,i=><path key={i} transform={`translate(${(i*342+f*.28)%1530-360} ${591+41*i})`} fill={sun} opacity=".6" d="M0 0L109 -6L135 -20H217L251 -9L389 0Z"/>)}
 <rect y="1120" width="1080" height="860" fill="url(#lake)"/>
 <use href="#land" transform="translate(0 1881.6) scale(1 -.68)" opacity=".58"/>
 <use href="#land"/>
 {series(88,i=><rect key={i} x={(i*177.87)%1110-65+18*Math.cos(f/35+i)} y={1121+(i*47.5)%486} width={39+i%9*12} height={2+i%5} fill={surf} opacity=".44"/>)}
 {series(42,i=><ellipse key={i} cx={680+Math.sin(i*34+f/33)*(20+2*i)} cy={1125+i*8} rx={16+34*Math.sin(i+f/38)**2} ry={2+i*.056} fill={sun}/>)}
 <g transform={`translate(${417+f*.32} ${1280+4*Math.sin(f/19)})`}><path d="M-83 0H89L65 24H-56Z M0 0V-169H5V0Z" fill={ink}/><path d="M-6 -158L-6 -10H-77ZM12 -123L72 -11H12Z" fill={sun}/><path d="M-61 31H63L80 39H-54ZM-6 44V146L-65 44Z" opacity=".36" fill={sun}/></g>
 </g>
 {series(4,i=><path key={i} transform={`translate(${382+i*75+f*.39} ${640+i*24+14*Math.sin(i+f/32)}) scale(.85 ${.8+.42*Math.sin(f/9+i)})`} fill={ink} d="M-38 -16Q-10 -12 0 0Q15 -21 39 -17Q13 -12 0 10Z"/>)}
 <path d="M0 1370L238 1510L490 1540L720 1510L1080 1370V1920H0Z" fill={ink}/>
 {series(14,i=><use key={i} href="#pine" fill={ink} transform={`translate(${i<7?i*39:1080-(i-7)*39} ${1420+(i%7)*23}) scale(${(2.3-(i%7)*.31)*(.81+.19*Math.cos(i*5))})`}/>)}
 <text x="77" y="136" fontSize="54" letterSpacing="-2">Phaze Client</text>
 <g transform={`translate(${76+(s?115*Math.exp(-u/6):0)} 0)`}><text y="314" fontSize="124" letterSpacing="-6">{title[0]}</text><text y="472" fontFamily="Georgia" fontStyle="italic" letterSpacing="-5" fontSize="156">{title[1]}</text></g>
 {s===4?<g><rect x="104" y="1570" width="872" height="148" rx="74" fill={sun}/><text x="540" y="1665" fontSize="62" textAnchor="middle" fill={ink}>Скачай на Modrinth</text></g>:<g><text x="540" y="1626" fontSize="58" textAnchor="middle">{['Цветокоррекция','Тёплые оттенки','Холодные оттенки','Насыщенные цвета'][s]}</text>{colors.slice(1,7).map((x,i)=><rect key={i} x={216+108*i} y="1694" width="108" height="40" fill={x}/>)}</g>}
 </svg></>
}
registerRoot(()=> <Composition id="RU06" component={Lake} width={1080} height={1920} fps={60} durationInFrames={720}/>);
