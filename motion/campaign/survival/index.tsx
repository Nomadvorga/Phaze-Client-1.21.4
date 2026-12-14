import React from 'react';
import {AbsoluteFill,Audio,Composition,Img,registerRoot,staticFile,useCurrentFrame} from 'remotion';
import '@fontsource/archivo-black/400.css';
import '@fontsource/silkscreen/400.css';

const ink='#200e42', yellow='#ffef73', mint='#66ffcf';
const heart=[
'...####...####...', '..#pppp#.#pppp#..', '.#pwwrrp#prrrrp#.', '#pwwrrrrrrrrrrrd#', '#pwrrrrrrrrrrrrd#', '#prrrrrrrrrrrrrd#', '#rrrrrrrrrrrrrrd#', '#rrrrrrrrrrrrrdd#', '.#rrrrrrrrrrrdd#.', '..#rrrrrrrrrdd#..','...#rrrrrrrdd#...', '....#drrrrdd#....','.....#ddddd#.....','......#ddd#......','.......#d#.......','........#........'];
const loaf=[
'.........#####...', '.......##yyyyy#..','......#yyccyyyo#.', '....##yyyoccayo#.', '...#yyccyyocyao#.', '..#yyyyccyyyyao#.', '.#yyccyyocyaao#..','#yyyyccyyaaao#...', '#yyayyoyaaao#....','#aayaayaaao#.....','#oaaaaaaoo#......','.#oooooo##.......','..######.........'];
const colors:Record<string,string>={'#':ink,p:'#ff98ae',w:'#fffcef',r:'#ff3458',d:'#bc1454',y:'#ffdc72',c:'#c46528',a:'#ff9c35',o:'#913f33'};
const range=(n:number)=>Array.from({length:n},(_,i)=>i);
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
const jump=(t:number)=>Math.abs(Math.sin(t*Math.PI/48));
function Sprite({x,y,size,bread=false,happy=false,face=false,bite=0,angle=0}:{x:number,y:number,size:number,bread?:boolean,happy?:boolean,face?:boolean,bite?:number,angle?:number}){
 const rows=bread?loaf:heart;
 return <g transform={`translate(${x} ${y}) rotate(${angle}) scale(${size/17}) translate(-8.5 ${-rows.length/2})`} shapeRendering="crispEdges">
 {rows.map((row,j)=>[...row].map((c,i)=>{
 const cut=i-j+2*([0,1,0,-1][j%4])+bite*8;
 if(c==='.'||(bite&&cut>=16))return null;
 return <rect key={i} x={i} y={j} width={1.01} height={1.01} fill={bite&&cut>=13?'#fff9bf':colors[c]}/>;
 }))}
 {face&&<g fill={ink}>{[5,11].map(i=>happy?<path key={i} d={`M${i-1} 7v-1h.7V5h1.6v1h.7v1h-.8V6h-1.4v1Z`}/>:<rect key={i} x={i-.2} y={5} width={1.5} height={2.6}/>)}
 <path d={happy?'M7 8h3v1H9v1H8V9H7Z':'M7 9V8h3v1h1v1h-1V9H7v1H6V9Z'}/>
 <path fill="#ff9b99" d="M3 8h2v1H3ZM12 8h2v1h-2Z"/>
 {!happy&&<path fill="#69edff" d="M15 1h1v2h1v2h-3V3h1Z"/>}</g>}
 </g>
}
function World({f,good}:{f:number,good:boolean}){
 return <svg width="1080" height="1920" style={{position:'absolute'}} shapeRendering="crispEdges">
 <defs><linearGradient id="sky" x2="0" y2="1"><stop stopColor={good?'#183099':'#301166'}/><stop offset=".43" stopColor={good?'#198fe1':'#883ad6'}/><stop offset=".74" stopColor={good?'#7fffd9':'#ff978b'}/></linearGradient></defs>
 <rect width="1080" height="1920" fill="url(#sky)"/>
 {range(66).map(i=><path key={i} transform={`translate(${(i*337+1200-f*.6)%1200} ${i*137%1220}) scale(${.4+.3*Math.sin(i+f/15)})`} fill="white" opacity=".75" d="M-6 -24H6V-6H24V6H6V24H-6V6H-24V-6H-6Z"/>)}
 {range(8).map(i=><path key={i} fill="#ffe4fc" opacity=".22" transform={`translate(${(i*487+3200-f*1.3)%1600-370} ${720+i*69})`} d="M0 0h60v-24h70v-24h88v24h44v24h120v22H0Z"/>)}
 {[0,1,2].map(l=><g key={l} fill={(good?['#328aca','#265bb2','#242677']:['#9247b2','#562593','#301861'])[l]}>
 {range(45).map(i=>{const n=i+Math.floor(f*(l+1)/40),h=Math.round((Math.sin(n*.36+l*3)*90+Math.cos(n*.6)*48)/32)*32;
 return <rect key={i} x={40*i-f*(l+1)%40} y={1160+h+l*94} width={41} height={560}/>})}</g>)}
 {range(11).map(i=><path key={i} transform={`translate(${i*130-f*3%130} ${1450-i%3*38})`} fill="#251151" d="M-14 70v-86h-72v-26h22v-30h24v-20h-22v-30h24v-32h22v-34h32v34h22v32h24v30H40v20h24v30h22v26H14V70Z"/>)}
 <rect y="1480" width="1080" height="440" fill={ink}/>
 {range(19).map(i=><g key={i} transform={`translate(${i*64-f*4%64} 1480)`}><path fill="#573191" d="M0 0h64v126H32v30H0Z"/><path fill="#10af9d" d={`M0 0h64v${i%2?72:94}H32V64H0Z`}/><rect width="64" height="44" fill={mint}/><rect width="64" height="14" fill="#e7ffac"/></g>)}
 </svg>
}
const line=(top:number,fontSize:number):React.CSSProperties=>({position:'absolute',top,width:'100%',textAlign:'center',fontSize,lineHeight:1,whiteSpace:'nowrap'});
function Ad(){
 const f=useCurrentFrame(),stage=[120,288,408,480,576].filter(v=>f>=v).length;
 const t=f-[0,120,288,408,480,576][stage],good=stage>=4,cta=stage===5;
 const pulse=Math.exp(-(f%48)/6)+.65*Math.exp(-((f+39)%48)/4);
 const [a,b,caption]=[['ONE','HEART?!','Uh oh...'],['LOW HP','WARNING','Hear your heartbeat.'],['HUNGRY','TOO?!','Bread in your hotbar?'],['AUTO','EAT','Chomp!'],['BACK IN','ACTION!','Hunger topped up.'],['PHAZE','CLIENT','Get it on Modrinth']][stage];
 const move=clamp((f-288)/24),back=clamp((f-480)/20),x=540-240*move*(1-back),y=1020-95*jump(f);
 const scale=1+.12*Math.sin(t*.23)*Math.exp(-t/10);
 return <AbsoluteFill style={{fontFamily:'Archivo Black',color:'white',background:ink}}>
 <Audio src={staticFile('survival.wav')}/><World f={f} good={good}/>
 {stage<2&&<AbsoluteFill style={{background:'radial-gradient(ellipse closest-side,transparent 60%,#ff1645 155%)',opacity:.28+pulse*.7}}/>}
 <svg width="1080" height="1920" style={{position:'absolute'}}>
 <ellipse cx={x} cy="1182" rx={190-jump(f)*55} ry="22" fill={ink} opacity=".48"/>
 {range(12).map(i=>{const q=i*Math.PI/6+f*.008;return <path key={i} fill={i%2?yellow:mint} transform={`translate(${540+Math.cos(q)*(400+32*jump(f))} ${960+Math.sin(q)*270}) rotate(${f+i*20})`} d="M-6 -23H6V-6H23V6H6V23H-6V6H-23V-6H-6Z"/>})}
 <Sprite x={x} y={y} size={(stage<2?465:good?424:342)*(1+(good?.05:.13)*pulse)} face happy={good} angle={Math.sin(f/16)*6}/>
 {stage===1&&[-1,1].map(i=><path key={i} transform={`translate(${540+i*352} ${y-64}) scale(${1+pulse*.24})`} fill={yellow} stroke={ink} strokeWidth={9} d="M-28 -80H28V23H-28ZM-28 42H28V96H-28Z"/>)}
 {(stage===2||stage===3)&&<Sprite x={1250-480*move-160*clamp((t-0)/12)*(stage===3?1:0)} y={1000-112*jump(f+15)} bread size={405} bite={stage===3?1+Math.floor(t/24):0} angle={10*Math.sin(f/11)}/>}
 {stage===3&&range(18).map(i=><rect key={i} x={555+Math.sin(i*17)*t%24*8} y={934+(t%24)*(i%6-6)*3+(t%24)**2*.56} width="19" height="19" fill={i%2?yellow:'#ff912e'}/>)}
 {cta&&[-1,1].map(i=><Sprite key={i} x={540+i*339} y={1000-92*jump(f+i*12)} bread={i===1} size={178} angle={i*14}/>)}
 </svg>
 {!cta&&<div style={{...line(147,46),display:'flex',alignItems:'center',justifyContent:'center',gap:16}}><Img src={staticFile('mark.png')} style={{width:60}}/>Phaze Client</div>}
 <div style={{...line(cta?205:290,0),transform:`rotate(-3deg) scale(${scale})`,WebkitTextStroke:`19px ${ink}`,paintOrder:'stroke fill',textShadow:`0 17px ${ink}`}}>
 {[a,b].map((word,i)=><div key={word} style={{fontSize:word.length>=7?160:word.length>=6?176:207,letterSpacing:-10,color:i?yellow:'white',lineHeight:.96}}>{word}</div>)}
 </div>
 <div style={{...line(1264,cta?67:stage===3?82:57),color:ink,transform:`rotate(${cta?0:2}deg) scale(${scale})`}}><span style={{display:'inline-block',padding:'23px 32px',background:cta?mint:'#fff6cf',border:`10px solid ${ink}`,boxShadow:`0 13px ${ink}`,letterSpacing:-2}}>{caption}</span></div>
 <svg width="1080" height="220" style={{position:'absolute',top:1640}}>
 {range(10).map(i=><g key={i} opacity={cta||i<(stage<2?1:good?10:7)?1:stage>=2&&i===7?.64:.22}><Sprite x={180+80*i} y={82-18*jump(f+i*6)} size={68} bread={cta?i%2===1:stage>=2}/></g>)}
 </svg>
 <div style={{...line(1770,34),fontFamily:'Silkscreen',color:mint}}>{cta?'PHAZE CLIENT':stage<2?'Health':'Hunger'}</div>
 </AbsoluteFill>;
}
registerRoot(()=> <Composition id="Survival" component={Ad} width={1080} height={1920} fps={60} durationInFrames={720}/>);
