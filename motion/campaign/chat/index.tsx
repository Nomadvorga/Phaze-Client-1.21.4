import React from 'react';
import {AbsoluteFill,Audio,Composition,Img,registerRoot,staticFile,useCurrentFrame} from 'remotion';

const ink='#25123f',cream='#fff9e7',pink='#ff548e',mint='#57f7dc',gold='#ffdd39';
const colors=[mint,pink,gold,'#bb9aff','#ff895c'];
const pop=(t:number)=>t<=0?0:1-Math.exp(-t*.25)*Math.cos(t*.24);
const pos=(x:number,y:number,scale=1,r=0):React.CSSProperties=>({position:'absolute',left:x,top:y,transform:`translate(-50%,-50%) rotate(${r}deg) scale(${scale})`});
function Face({id,x,y,size,mood='happy',angle=0}:{id:number,x:number,y:number,size:number,mood?:string,angle?:number}){
 const f=useCurrentFrame()+id*19,c=colors[id],blink=f%119<6,joy=mood==='joy',lost=mood==='lost';
 return <svg viewBox="0 0 200 200" style={{...pos(x,y+7*Math.sin(f*.11),1,angle+4*Math.sin(f*.08)),width:size,overflow:'visible'}}>
 <g fill={c} stroke={ink} strokeWidth={8} strokeLinejoin="round">
 {id===1?<path d="M52 70Q-5 -11 44 5Q73 15 86 57M114 52Q146 -25 169 5Q184 26 149 73"/>:id===0?<path d="M32 95L29 15L92 52H116L175 16L167 99"/>:<path d="M70 59Q33 7 14 49Q7 78 44 94M130 59Q167 7 186 49Q193 78 156 94"/>}
 <rect x="12" y="43" width="176" height="143" rx="67" fill={ink}/><rect x="12" y="36" width="176" height="143" rx="67"/>
 <rect x="26" y="65" width="148" height="103" rx="50" fill={cream} strokeWidth="5"/>
 </g>
 <path d="M45 57Q58 46 77 47" stroke="white" strokeWidth="8" strokeLinecap="round" fill="none"/>
 {[66,134].map((u,i)=><g key={u} transform={`translate(${u},106)`}>
 <ellipse cy={25} cx={i?7:-7} rx={14} ry={7} fill="#ff9da3"/>
 {joy||blink?<path d="M-11 3Q0 -14 11 3" stroke={ink} strokeWidth="8" fill="none" strokeLinecap="round"/>:<g transform={`translate(${lost?8*Math.sin(f*.13):0},0)`}><ellipse rx="11" ry="17" fill={ink}/><circle cx="3" cy="-7" r="4" fill="white"/></g>}
 </g>)}
 {lost?<ellipse cx="100" cy="134" rx="8" ry="10" fill={ink}/>:<path d="M81 126H119Q115 155 100 154Q85 155 81 126Z" fill={pink} stroke={ink} strokeWidth="6" strokeLinejoin="round"/>}
 </svg>;
}
function Word({text,y,s,c=cream,t=30,r=-3}:{text:string,y:number,s:number,c?:string,t?:number,r?:number}){
 return <div style={{...pos(540,y,pop(t),r+1.4*Math.sin(t*.07)),fontSize:s,letterSpacing:'-.065em',color:c,WebkitTextStroke:`${s*.093}px ${ink}`,paintOrder:'stroke fill',textShadow:`0 ${s*.097}px ${ink}`,lineHeight:1}}>{[...text].map((l,i)=><span key={i} style={{display:'inline-block',transform:`translateY(${Math.sin(i*.74+t*.12)*s*.022}px)`}}>{l}</span>)}</div>
}
function Bubble({y,id,txt,t,right=false,focus=false}:{y:number,id:number,txt:React.ReactNode,t:number,right?:boolean,focus?:boolean}){
 return <div style={{...pos(540,y,pop(t), (right?3:-3)+Math.sin(t*.06)),width:920,height:200,display:'flex',alignItems:'center',justifyContent:right?'flex-end':'flex-start',padding:'0 200px'}}>
 <div style={{background:focus?ink:cream,color:focus?cream:ink,border:`9px solid ${ink}`,borderRadius:right?'70px 70px 12px 70px':'70px 70px 70px 12px',padding:'30px 43px',boxShadow:`0 12px ${focus?gold:ink}`,fontSize:focus?82:61,letterSpacing:'-.055em'}}>{txt}</div>
 <Face id={id} x={right?828:92} y={100} size={191} mood={right?'joy':'happy'}/>
 </div>
}
const chat=['who’s on?','meeee','need wood','got some!','any wool?','brb','found a cave','bring snacks','lol','where??','at spawn','wait up','coming!','got bread'];
function Film(){
 const f=useCurrentFrame(),scene=Math.floor(f/180),t=f%180;
 return <AbsoluteFill style={{background:[pink,'#8862ff',mint,'#8752fc'][scene],fontFamily:'Candy',color:ink,whiteSpace:'pre',overflow:'hidden'}}>
 <style>{`@font-face{font-family:Candy;src:url('${staticFile('archivo-black.woff2')}')}*{box-sizing:border-box}`}</style>
 <Audio src={staticFile('chat.wav')}/>
 <AbsoluteFill style={{background:'radial-gradient(#fff4 4px,transparent 5px)',backgroundSize:'48px 48px',backgroundPosition:`${f%48}px ${f%48}px`}}/>
 {scene!==0&&<div style={{...pos(540,940,1,f*.11),width:2600,height:2600,background:'repeating-conic-gradient(#fff2 0deg 9deg,transparent 9deg 22.5deg)'}}/>}
 {Array.from({length:24},(_,i)=><svg key={i} viewBox="0 0 100 100" width={i%3?38:77} style={pos((i*421+35)%1080,((i*247+f*1.7)%2050)-60,1,f*1.5+i*57)}><path d={i%3?'M29 10H71V90H29Z':'M50 4Q54 47 96 50Q55 54 50 96Q45 54 4 50Q45 46 50 4Z'} fill={[gold,cream,pink,mint][i%4]} stroke={ink} strokeWidth="6"/></svg>)}
 {scene<3&&<div style={{...pos(540,140),display:'flex',alignItems:'center',gap:16,fontSize:41,letterSpacing:-2,background:ink,color:cream,padding:'13px 30px',borderRadius:80}}><Img src={staticFile('mark.png')} width={48}/>Phaze Client</div>}
 {scene===0&&<>
 <Word text="BUSY" s={215} y={335} t={t+6}/><Word text="CHAT?" s={221} y={535} c={gold} t={t-5} r={2}/>
 <div style={{position:'absolute',top:680,width:'100%',height:755,overflow:'hidden',maskImage:'linear-gradient(transparent,black 11%,black 88%,transparent)'}}>
 {chat.map((txt,i)=><Bubble key={i} txt={txt} id={i%4+1} right={i%2===1} y={140+(i-t/15)*215} t={t-i*15+45}/>)}
 </div>
 <Face id={0} x={540} y={1640} size={465} mood="lost"/><div style={pos(249,1510,1,-15)}><b style={{fontSize:160}}>?</b></div><div style={pos(819,1460,1,15)}><b style={{fontSize:200}}>?</b></div>
 </>}
 {scene===1&&<>
 <Word text="PING!" y={443} s={260} c={gold} t={t+3}/>
 <Bubble y={858} id={1} focus t={t+3} txt={<><span style={{color:'#ffaa00'}}>Pip</span>, over here!</>}/>
 <Face id={0} x={540} y={1250} size={445*pop(t-4)} mood={t>38?'joy':'happy'}/>
 <Word text="That’s me!" y={1600} s={144} t={t-32} r={3}/>
 </>}
 {scene===2&&<>
 <Word text="Mention" s={184} y={380} t={t+4}/><Word text="Highlight" s={171} y={563} c={gold} t={t-3} r={2}/>
 <Bubble y={858} id={1} focus t={40} txt={<><span style={{color:'#ffaa00'}}>Pip</span>, over here!</>}/>
 <Bubble y={1100} id={0} right t={t-30} txt="found you!"/>
 {[1,0].map(i=><Face key={i} id={i} x={540+(i?-1:1)*(197+280*(1-pop(t-77)))} y={1530-75*Math.max(0,Math.sin((t-85)*.106))} angle={i?10:-10} size={423} mood="joy"/>)}
 <svg viewBox="0 0 100 100" width="155" style={pos(540,1310,pop(t-90))}><path d="M50 90L10 48C-9 14 29 0 50 25C71 0 109 14 90 48Z" fill={pink} stroke={ink} strokeWidth={7}/></svg>
 </>}
 {scene===3&&<>
 <div style={{...pos(540,430,pop(t+4),-8+4*Math.sin(t*.06)),background:ink,borderRadius:93,padding:42,boxShadow:`0 17px ${mint}`}}><Img width={237} src={staticFile('mark.png')}/></div>
 <Word text="Phaze" s={243} y={766} t={t+3}/><Word text="Client" s={235} y={968} t={t-4} c={gold} r={2}/>
 <div style={{...pos(540,1280,pop(t-21)*(1+.028*Math.sin(t*Math.PI/15)),-3),fontSize:75,background:mint,letterSpacing:-4,padding:'36px 55px',border:`10px solid ${ink}`,boxShadow:`0 16px ${ink}`,borderRadius:100}}>Get it on Modrinth</div>
 {[1,0].map(i=><Face key={i} id={i} x={i?286:794} y={1700+450*(1-pop(t-32-i*7))} size={435} angle={i?14:-14} mood="joy"/>)}
 </>}
 </AbsoluteFill>
}
registerRoot(()=> <Composition id="Chat" component={Film} width={1080} height={1920} fps={60} durationInFrames={720}/>);
