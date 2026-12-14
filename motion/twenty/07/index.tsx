import React from 'react';
import {Audio,Composition,registerRoot,staticFile,useCurrentFrame} from 'remotion';
const dark='#151537',cream='#fff9dc',mint='#6fffd4',gold='#ffdb57',pink='#ff587a';
const list=(n:number,fn:(i:number)=>React.ReactNode)=>Array.from({length:n},(_,i)=><React.Fragment key={i}>{fn(i)}</React.Fragment>);
const clamp=(x:number)=>Math.max(0,Math.min(1,x)),ease=(x:number)=>{x=clamp(x);return x*x*(3-2*x)},pop=(x:number)=>1+2.6*(clamp(x*5)-1)**3+1.6*(clamp(x*5)-1)**2;
function label(txt:string,y:number,size:number,color=cream,x=540,stroke=0){return <text x={x} y={y} fill={color} stroke={dark} strokeWidth={stroke} paintOrder="stroke" textAnchor="middle" fontFamily="Arial Black,Arial,sans-serif" fontWeight={900} letterSpacing={-size*.042} fontSize={size}>{txt}</text>}
function block(x:number,y:number,w:number,h:number,fill:string,line=0){return <rect {...{x,y,fill}} width={w} height={h} stroke={dark} strokeWidth={line}/>}
function avatar(x:number,y:number,dir:number,s:number,t:number,step:number,raise:number,happy:boolean,ru:boolean){
 const alt=dir<0,c=ru?(alt?'#fa6384':mint):(alt?'#aa88ff':gold),shade=ru?(alt?'#ad365e':'#228ea3'):(alt?'#674ab4':'#e47b29'),skin=alt?'#ffc695':'#c97751',hair=alt?'#772d49':'#292143';
 const limb=(arm:boolean,back:boolean,angle:number)=><g transform={`translate(${arm?(back?3:-3):(back?2:-2)} ${arm?-22:-10}) rotate(${angle})`}>
 {block(-2,-2,4,12,arm?(back?shade:c):(back?'#252347':'#413965'),.45)}{block(-2,5,4,1,arm?cream:c)}{block(-2,7,4,3,arm?skin:cream,.36)}{!arm&&block(-2,9,5,1,shade,.32)}</g>;
 return <g transform={`translate(${x} ${y}) scale(${s*dir} ${s}) rotate(${step*.075} 0 -10)`}>
 {limb(false,true,step)}{limb(false,false,-step)}{limb(true,true,raise-step*.5)}
 {block(-4,-24,8,12,c,.5)}{block(-4,-16,8,4,shade)}{block(-4,-13,8,1,dark)}{block(1,-21,1,5,cream)}{block(-4,-24,8,2,dark)}{block(2,-22,2,3,cream)}
 {limb(true,false,-raise*.52+step*.6)}
 <g transform={`translate(0 ${Math.sin(t*6)*.17}) rotate(${happy?-6:5} 0 -24)`}>
 {block(-4,-32,8,8,skin,.5)}{block(-4,-32,8,2,hair)}{block(-4,-30,2,5,hair)}{block(-2,-30,2,1.6,hair)}{block(2,-30,2,1,hair)}
 {block(-4.6,-32.6,9,1.8,c,.35)}{block(-4.5,-31.2,1.8,4.8,shade)}{block(-4.8,-28.6,2.4,3,c,.3)}{block(-4.2,-28,1.2,1.8,cream)}
 {alt?<>{block(-3,-34.2,2,1.6,c,.3)}{block(2,-34.2,2,1.6,c,.3)}</>:block(.5,-31,4.8,.8,shade,.25)}
 {[-1.4,2.5].map(i=><g key={i}>{block(i,-28,1.2,happy?.55:1.65,dark)}{happy?block(i+.3,-28.3,.65,.5,dark):block(i+.6,-27.85,.42,.5,cream)}{block(i-.5,-26,.99,.45,'#fd7369')}</g>)}
 {block(.6,-25.7,1.6,happy?.9:.35,dark)}{happy&&block(.6,-25.7,1.6,.4,cream)}</g></g>
}
function bubble(x:number,y:number,w:number,msg:string,c:string,t:number,sz=67,side=1){return t<0?null:<g transform={`translate(${x} ${y+6*Math.sin(t*5)}) scale(${pop(t)})`}>
 {block(-w/2,-80,w,160,dark,12)}{block(-w/2,-95,w,160,c,10)}<path d={`M${side*60} 60v58l${side*60} -58`} fill={c} stroke={dark} strokeWidth={9}/>{label(msg,8,sz,dark,0)}</g>}
function scene(ru:boolean,t:number){const end=t>=(ru?9.6:9),ac=ru?mint:gold;
 const rush=ease((t-1.38)/.62),hit=ease((t-2)/.48),back=ease((t-3.35)/.55),close=ease((t-5.5)/.7),walk=ease((t-5.4)/2.2);
 return <svg width="1080" height="1920" viewBox="0 0 1080 1920">
 <defs><linearGradient id="sky" x2="0" y2="1">{(ru?['#101233','#383d93','#24cfcb',dark]:['#341449','#d12c5c','#ff9950','#56153c']).map((c,i)=><stop key={i} offset={i*.27} stopColor={c}/>)}</linearGradient></defs>
 {block(0,0,1080,1920,'url(#sky)')}
 {ru?<><circle cx={831} cy={687-t*4} r={139} fill="#fff6c0"/><circle cx={878} cy={643-t*4} r={124} fill="#344289"/>
 {list(72,i=><path transform={`translate(${i*197%1080} ${i*353%990}) scale(${.68+.48*Math.sin(t*3+i)})`} d="M0 -13L3 -3L12 0L3 3L0 13L-3 3L-12 0L-3 -3Z" fill={cream}/>)}
 {list(2,k=><g transform={`translate(${-t*5*(k+1)} ${k*135})`}>{list(9,i=><g transform={`translate(${i*175-100} ${890+112*Math.sin(i*8+k)})`}><path d="M-290 550L0 0L290 550" fill={k?'#225180':'#4874ae'}/><path d="M-60 114L0 0L60 114L15 85L0 114L-20 74" fill={k?'#81dfe1':'#bfe9ee'}/></g>)}</g>)}</>:<>
 <circle cx={540} cy={995} r={414} fill={gold}/><g transform={`translate(540 995) rotate(${t*3})`} opacity=".15">{list(17,i=><path transform={`rotate(${i*360/17})`} d="M0 0L-80 -1300H80Z" fill={cream}/>)}</g>
 {list(2,i=><g transform={`translate(${i*1080} 0) scale(${i?-1:1} 1)`}>{block(56,675,18,505,dark)}<g transform="translate(45 646) rotate(18)">{block(-100,-60,242,132,dark)}{list(8,j=>block(-88+j%4*58,-48+Math.floor(j/4)*58,46,46,cream))}</g></g>)}
 {list(4,j=><g transform={`translate(0 ${1060+j*71})`}>{block(0,0,1080,80,'#592252')}{list(24,i=>block(46*i,-14+12*Math.sin(t*9+i+j),31,39,[pink,'#bd416b',gold,'#8d3567'][(i*13+j*7)%4]))}</g>)}</>}
 {list(12,i=>{let x=i*90;return ru&&i>2&&i<8?null:<g>{block(x,1350,90,570,ru?'#172b52':'#361a42')}{block(x,1350,90,72,ru?'#338b95':'#a3425d',4)}{block(x,1350,90,24,ac)}{block(x+12,1434,24,25,ru?'#26466c':'#622146')}</g>})}
 {ru&&list(5,i=>{let d=t-4.2-i*.24;return d<0?null:<g transform={`translate(${270+90*i} ${1350+186*(1-ease(d/.19))})`}>{block(0,0,90,90,'#b5654b',5)}{block(0,0,90,23,'#ffcd86')}{block(0,47,90,7,'#713658')}{block(20,29,43,6,'#ff9364')}</g>})}
 {ru?<>
 {avatar(143+walk*255,1350-24*Math.abs(Math.sin(walk*15.708)),1,14,t,Math.sin(walk*31.416)*30,t>7.5?108+18*Math.sin(t*10):t>4&&t<5.5?49+28*Math.sin(t*26):10,t>5,true)}
 {avatar(933-walk*251,1350-24*Math.abs(Math.sin(walk*15.708)),-1,14,t,-Math.sin(walk*31.416)*30,t>7.5?103:67+20*Math.sin(8*t),t>2,true)}
 {t<5.4?<>{bubble(540,561,886,'Лис: Build a bridge!',cream,t-.4,67)}{bubble(540,754,886,'Лис: Построй мост!',mint,t-2.4,66)}</>:t<7.8?bubble(358,694,510,'Я: Готово!',mint,t-5.4,68,-1):bubble(540,700,642,'Получилось!',cream,t-7.8,75)}
 </>:<>
 {avatar(219+218*rush-194*hit+139*close,1350-158*Math.sin(Math.PI*rush)-65*Math.abs(Math.sin(close*Math.PI*2)),1,16,t,32*Math.sin(rush*9.425),t<2.4?12+80*rush:90+Math.sin(t*9)*16,t>2,false)}
 {avatar(858-rush*185+650*hit-462*back-163*close,1350-235*Math.sin(hit*Math.PI)-78*Math.sin(close*Math.PI),-1,16,t,-hit*30*(1-back),t<2?38:t<4?10:96+17*Math.sin(8*t),t>3,false)}
 {t>=2&&t<2.48&&<g transform={`translate(552 990) scale(${1-hit})`}>{list(13,i=><path transform={`rotate(${i*360/13})`} d="M-40 0L0 -360L42 0" fill={cream}/>)}{label('KO!',52,161,pink,0,16)}</g>}
 {t<6?<>{bubble(285,686,412,'You: GG',gold,t-2.5,78,-1)}{bubble(796,665,440,'Rio: gg!',cream,t-4,78)}</>:bubble(540,644,690,'Rematch?',cream,t-6,95)}
 </>}
 {t>(ru?7.6:5.94)&&list(32,i=>block((i*383+t*31)%1080,((i*341+t*138)%1050)+390,12,24,[mint,pink,gold,cream][i%4]))}
 {block(0,1480,1080,440,dark)}
 {!end?<>{label('Phaze Client',144,61,ac)}{label(ru?(t<2.4?'Что он пишет?':t<5.4?'А, нужен мост!':'Теперь вместе!'):(t<2?'LAST HIT':t<6?'YOU WIN!':'GOOD GAME'),353,ru?107:136,cream,540,15)}
 {label(ru?'Переводчик':'AutoGG',1619,103,ac)}{label(ru?'Перевод прямо под сообщением':t<6?'Sends GG after your final hit.':'You’re ready for round two.',1727,ru?53:62)}</>:<g opacity={ease((t-(ru?9.6:9))/.15)}>{label('Phaze Client',312,137,cream,540,14)}{label(ru?'Играй вместе с друзьями':'Close match. New friend.',413,ru?65:72,ac,540,9)}{block(92,1550,896,176,ac)}{label(ru?'Скачай на Modrinth':'Get it on Modrinth',1664,74,dark)}</g>}
 </svg>}
function Ad({ru}:{ru:boolean}){const t=useCurrentFrame()/60;return <><Audio src={staticFile((ru?'RU':'EN')+'.wav')}/>{scene(ru,t)}</>}
registerRoot(()=> <>{[false,true].map(ru=><Composition key={String(ru)} id={ru?'RU07':'EN07'} component={Ad} defaultProps={{ru}} width={1080} height={1920} fps={60} durationInFrames={720}/>)}</>);
