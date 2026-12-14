import React from 'react';
import {AbsoluteFill,Audio,Composition,Img,registerRoot,staticFile,useCurrentFrame} from 'remotion';

const ink='#102942',paper='#fff2cd',gold='#ffca57';
const seq=(n:number,fn:(i:number)=>React.ReactNode)=>Array.from({length:n},(_,i)=><React.Fragment key={i}>{fn(i)}</React.Fragment>);
const rand=(i:number)=>Math.abs(Math.sin(i*381.7+15)*23421)%1;
function pine(x:number,y:number,h:number,color:string){return <path fill={color} transform={`translate(${x} ${y}) scale(${h/100})`} d="M-2 0v-15l-20 2 10-13-7 1 12-17-8 2 10-19-6 2 8-18-4 2L0-100 8-72l-4 1 9 19-6-2 10 19-6-1 10 15-6-2 9 12-21-4V0Z"/>}
function Fox({t}:{t:number}){
 const wake=t>7.24&&t<8.9, blink=t>8.04&&t<8.15;
 return <g transform="translate(-11 5) scale(.1)">
 <ellipse cx="110" cy="1" rx="123" ry="10" fill={ink} opacity=".6"/>
 <g transform={`translate(0 ${2*Math.sin(4*t)})`}>
 <path fill="#cb3c23" d="M14-9v-54h15v-16h80v14h31v58Z"/><path fill="#ff7c28" d="M14-21v-42h15v-16h73v12H57v12H36v34Z"/>
 <g transform={`rotate(${wake?-5:3} 148 -16) translate(0 ${wake?-14:0})`}>
 <path fill={ink} d="M93-75v-45h30v31h49v-31h30v45Z"/><path fill="#f36a29" d="M93-101h30v15h49v-15h30v78H93Z"/>
 <path fill="#ffa139" d="M93-101h7v15h77v7h-77v41h-7Z"/>
 <path fill={paper} d="M85-52h28v8h14v9h40v-9h14v-8h29v20h-12v11H98v-11H85Z"/>
 {[105,174].map(x=><g key={x} fill={ink}>{wake&&!blink?<><rect x={x+4} y={-68} width="13" height="19"/><rect x={x+5} y="-67" width="5" height="6" fill="white"/></>:<path transform={`translate(${x} -59)`} d="M0 0h6v4h10v-4h6v10H0Z"/>}</g>)}
 <path fill="#ffd68e" d="M125-46h45v24h-45Z"/><path fill={ink} d="M137-48h21v11h-21Z"/>
 </g></g>
 <path fill="#ff7e27" d="M0-45h48v12h57v9h42V0H18v-9H0Z"/><path fill="#e44a22" d="M0-21h23v10h105V0H18v-9H0Z"/>
 <path fill={paper} d="M110-26h42v-7h26v23h-13V0h-55v-8h9v-10h-9Z"/><path fill="#793637" d="M183-16h28V0h-28Z"/>
 {wake?<path transform={`translate(159 ${-145-8*Math.sin(5*t)}) scale(3)`} fill="#ff4839" stroke={paper} strokeWidth=".8" d="M0 2v-5h2v-2h4v2h2v-2h4v2h2v5L7 9Z"/>:seq(3,i=><text x={138+i*17} y={-128-i*23+6*Math.sin(t*4-i)} fill={paper} fontSize={20+i*4} fontFamily="Archivo" opacity={.65+.35*Math.sin(4*t-i)}>z</text>)}
 </g>
}
function Beacon({t}:{t:number}){return <g>
 <path fill={paper} d="M-21 9H21L32 164H-32Z"/><path fill="#ed5234" d="M-23 34H23L25 67H-25ZM-28 102H28L30 134H-30Z"/>
 <path fill={ink} opacity=".38" d="M-21 9H22v9H-7l-4 145h-21Z"/>
 {seq(4,i=><path fill={ink} transform={`translate(0 ${24+i*34})`} d="M-3 4v-9h6v9Z"/>)}
 <path fill={ink} d="M-23 6V-29h46V6ZM-28-28v-4l26-14v-12h4v12l26 14v4Z"/>
 <path fill="#cf4032" d="M-27-32L0-46l27 14Z"/><path fill="#ff8c39" d="M0-46l27 14H10Z"/>
 <circle cy="-56" r="3" fill={gold}/><path fill="#e83729" d={`M1-54l19 ${4+2*Math.sin(t*6)}L1-45Z`}/>
 {seq(3,i=><rect x={-21+i*14.5} y="-26" width="13" height="30" fill="url(#glass)"/>)}
 <path fill={paper} opacity=".4" d="M-21-26h10L-21-9ZM-6.5-26H6L-6.5-7ZM8-26h8L8-11Z"/>
 <circle cy="-18" r={4+.5*Math.sin(4*t)} fill="#fffad2"/>
 <path fill={ink} d="M-32 5h64v5h-5l-6 6h-42l-6-6h-5Z"/><path fill="#347685" d="M-32 6h64v2h-64ZM-22 10h44v2h-44Z"/>
 {[-1,1].map(s=><g key={s} transform={`scale(${s} 1)`} stroke={ink} fill="none" strokeWidth="1.4"><path d="M14 5V-7h17V5M22-7V5M14-2h17"/></g>)}
 <path fill={gold} d="M-32 4.5h64V6h-64Z"/><Fox t={t}/>
 </g>}
function Coast({t}:{t:number}){return <>
 <circle cx="134" cy="-231" r="202" fill="#ffce71" opacity=".32"/><circle cx="134" cy="-231" r="168" fill="#fff5b6"/>
 {seq(16,i=><path fill={i%2?paper:'#ffbaa0'} opacity=".65" transform={`translate(${rand(i)*1260-700+t*4} ${-545+rand(i+40)*506}) scale(${.35+rand(i+70)})`} d="M-155 0l86-6 21-12 30-2L4-37h44l35 21h45l14 9 107 7Z"/>)}
 {seq(7,i=><path fill={ink} transform={`translate(${-349+i*38+t*10} ${-235+rand(i)*98}) scale(${.4+rand(i+3)*.8})`} d={`M-24 ${-10+6*Math.sin(5*t+i)}Q-8-9 0 0Q9-9 24 ${-10+6*Math.sin(5*t+i)}Q10-6 0 6Q-12-6-24 ${-10+6*Math.sin(5*t+i)}`}/>)}
 {seq(3,i=><g transform={`translate(0 ${i*62})`}><path fill={['#bd6270','#754f71','#365472'][i]} d={`M-800 240V-320 ${Array.from({length:27},(_,j)=>`L${j*50-650} ${100-Math.abs(j-13)*23-rand(j+i*32)*124}`).join(' ')}V240Z`}/>
 {seq(27,j=><path fill={['#ffae7e','#af6672','#526986'][i]} d={`M${j*50-650} ${100-Math.abs(j-13)*23-rand(j+i*32)*124}l-22 112 67 97Z`}/>)}</g>)}
 <path fill="url(#sea)" d="M-800 173H800v890H-800Z"/>
 {seq(210,i=>{let y=178+rand(i+1)*770;return <path fill={i%4===0?paper:'#9df7d6'} opacity={.15+rand(i)*.5} d={`M${rand(i+17)*1400-700+8*Math.sin(t*2+i)} ${y}l${rand(i+9)*110} 0 -19 ${1+y*.005}Z`}/>})}
 {seq(52,i=><rect x={108+Math.sin(i*2+t)*i*3} y={179+i*6} width={rand(i)*100+10} height={2+rand(i)*6} fill="#ffdf90" opacity={1-i/56}/>)}
 <path fill="#c8ffe8" d="M-306 235l236-16 233 4 122 24-312 7Z"/>
 <path fill="#193451" d="M-276 238l53-21 24-38 73-7 30-19 167-4 25 17 66 11 23 32 45 27Z"/>
 <path fill="#356477" d="M-225 218l30-35 57-4-22 19-4 25ZM-115 234l26-71 87-8-35 26-14 33ZM52 155l76 29 29 49H87Z"/>
 <path fill="#78a259" d="M-211 186l88-19 34-21H66l104 37-109-12-108-9Z"/>
 {seq(53,i=>{let x=rand(i)*350-175;return pine(x,151+Math.abs(x)*.18,15+rand(i+1)*77,i%2?'#103d4b':'#19635c')})}
 <path fill={paper} d="M32 154v-27h47v27Z"/><path fill="#e74b2d" d="M24 129l12-17h38l14 17Z"/><path fill={ink} d="M42 154v-19h10v19ZM60 135h12v10H60Z"/>
 <Beacon t={t}/>
 {[-1,1].map(s=><g key={s} transform={`scale(${s} 1) translate(0 ${s*82})`}>
 <path fill="#174458" d="M655-60L460 92l-8 168-159 44-19 53-86 44 483 38Z"/>
 {seq(32,i=>pine(300+i*10,340-i*6,rand(i+11)*237+54,'#174458'))}
 <path fill={ink} d="M0 940l234-227 156-218 280-170v900H-40Z"/>
 {seq(14,i=>pine(162+i*32,870-i*28,150+rand(i+23)*510,ink))}
 {seq(58,i=>{let x=rand(i)*510+80,y=1060-x*.75-rand(i+5)*132;return <g transform={`translate(${x} ${y}) rotate(${12*Math.sin(t+i)})`}><path stroke="#36877d" strokeWidth="5" d="M0 0l12 127M4 52l29-38"/><path fill={i%2?gold:'#fa6347'} d="M0 0l-15-16 13 2 8-12 4 13 12-1-14 15Z"/></g>})}</g>)}
 </>}
function Ad(){
 const t=useCurrentFrame()/60;
 function ease(a:number,b:number){const v=Math.max(0,Math.min(1,(t-a)/(b-a)));return v*v*(3-2*v)}
 const end=ease(8.4,10.05),intro=1-ease(1.42,1.95),mid=ease(1.85,2.3)*(1-ease(6.52,6.94)),found=ease(6,6.36)*(1-ease(8.35,8.7));
 const zoom=2**((2*ease(1.5,3.15)+ease(3.25,4.36)+ease(4.25,5.36)+ease(5.25,6.32))*(1-end));
 const y=990+35*Math.sin(t*.56)-100*end;
 return <AbsoluteFill style={{background:ink,color:paper,fontFamily:'Archivo',textAlign:'center'}}>
 <style>{`@font-face{font-family:Anton;src:url(${staticFile('anton.woff2')})}@font-face{font-family:Archivo;src:url(${staticFile('archivo-black.woff2')})}`}</style>
 <Audio src={staticFile('score.wav')}/>
 <svg width="1080" height="1920" style={{position:'absolute'}}>
 <defs>{Object.entries({sky:['#113951','#348597','#ffa47b','#ffda86'],sea:['#6cdbbf','#16668a','#102942'],glass:['#fff7aa','#ffc34e','#df5232','#6b3441']}).map(([id,colors])=><linearGradient key={id} id={id} x2="0" y2="1">{colors.map((c,i)=><stop key={i} offset={i/(colors.length-1)} stopColor={c}/>)}</linearGradient>)}</defs>
 <g transform={`translate(${540+18*Math.sin(t*1.1)} ${y}) scale(${zoom})`}>
 <rect x="-800" y="-1060" width="1600" height="1290" fill="url(#sky)"/><Coast t={t}/></g></svg>
 <AbsoluteFill style={{background:`linear-gradient(rgba(8,27,52,${.46+.39*Math.max(mid,found)}),transparent 34%,transparent 60%,#081e37ea 94%)`}}/>
 <div style={{position:'absolute',top:110,width:'100%',display:'flex',alignItems:'center',justifyContent:'center',gap:14,fontSize:39,letterSpacing:3,opacity:1-end}}><Img src={staticFile('mark.png')} style={{width:56}}/>PHAZE CLIENT</div>
 <div style={{position:'absolute',top:230,width:'100%',fontFamily:'Anton',fontSize:161,lineHeight:1.06,textShadow:`0 8px ${ink}`,opacity:intro,transform:`translateY(${(1-intro)*-90}px)`}}>SPOT THE <span style={{color:gold}}>FOX?</span></div>
 <div style={{position:'absolute',top:217,width:'100%',fontFamily:'Anton',fontSize:158,textShadow:`0 8px ${ink}`,opacity:mid}}>ZOOM <span style={{color:gold}}>{Math.round(zoom)}×</span></div>
 <div style={{position:'absolute',top:1570,width:'100%',fontSize:61,opacity:mid*(1-ease(5.35,5.78)),textShadow:`0 5px ${ink}`}}>Scroll to get closer.</div>
 <div style={{position:'absolute',top:1490,width:'100%',fontFamily:'Anton',fontSize:132,opacity:found,textShadow:`0 8px ${ink}`}}>THERE <span style={{color:gold}}>YOU ARE!</span></div>
 <AbsoluteFill style={{opacity:ease(9.53,10.1),alignItems:'center',transform:`translateY(${90*(1-end)}px)`}}>
 <Img src={staticFile('mark.png')} style={{marginTop:115,width:148}}/>
 <div style={{fontFamily:'Anton',fontSize:167,textShadow:`0 8px ${ink}`}}>PHAZE CLIENT</div>
 <div style={{marginTop:'auto',marginBottom:252,background:gold,color:ink,padding:'30px 54px',fontSize:61,boxShadow:`0 10px ${ink}`,transform:'rotate(-3deg)'}}>Get it on Modrinth</div></AbsoluteFill>
 </AbsoluteFill>
}
registerRoot(()=> <Composition id="Zoom" component={Ad} width={1080} height={1920} durationInFrames={720} fps={60}/>);
