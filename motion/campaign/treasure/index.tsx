import React from 'react';
import {AbsoluteFill,Audio,Composition,Img,registerRoot,staticFile,useCurrentFrame} from 'remotion';

const gold='#ffdb79',cream='#fff6df',ink='#200e38',sin=Math.sin,cos=Math.cos;
const seq=(n:number)=>Array.from({length:n},(_,i)=>i);
const clamp=(x:number)=>Math.min(1,Math.max(0,x));
const ease=(x:number)=>clamp(x)**2*(3-2*clamp(x));
const pop=(x:number)=>1+(clamp(x)-1)**2*(2.5*clamp(x)-1);
const mix=(a:number,b:number,t:number)=>a+(b-a)*t;
const tr=(x:number,y:number,s=1,r=0)=>`translate(${x} ${y}) rotate(${r}) scale(${s})`;
const star='M0 -32 Q3 -3 24 0 Q3 3 0 32 Q-3 3 -24 0 Q-3 -3 0 -32';
const dyes=[['#ffbbb8','#ee626e','#ae315c','#631847'],['#a0f9e4','#36c7c7','#117697','#1d4167'],['#f2c1ff','#bd6df5','#7932cb','#451486']];
function Box({id,lift=0}:{id:number,lift?:number}){
 const [a,b,c,d]=dyes[id];
 return <g stroke={ink} strokeWidth={5} strokeLinejoin="round">
 <path fill={d} d="M-150 6L0 -69 150 6V88L0 163 -150 88Z"/>
 <path fill={b} d="M-150 6L0 81V163L-150 88Z"/><path fill={c} d="M0 81L150 6V88L0 163Z"/>
 <path fill={lift>0?gold:d} d="M-150 6L0 -69 150 6 0 81Z"/>
 <path fill="#fffeda" stroke="none" opacity={lift} d="M-123 6L0 -54 123 6 0 66Z"/>
 <g transform={tr(0,-lift*148,1,lift*-12)}>
 <path fill={b} d="M-160 -91L0 -171 160 -91V9L0 89 -160 9Z"/>
 <path fill={c} d="M0 -11L160 -91V9L0 89Z"/>
 <path fill={a} d="M-160 -91L0 -171 160 -91 0 -11Z"/>
 <path fill={b} stroke="none" d="M-122 -91L0 -152 122 -91 0 -30Z"/>
 <path fill={a} stroke="none" d="M-80 -91L0 -131 80 -91 0 -51Z"/>
 <path fill={c} stroke="none" d="M-39 -91L0 -110 39 -91 0 -72Z"/>
 <path stroke={cream} strokeWidth={4} fill="none" d="M-154 -89L0 -12 154 -89"/>
 {[-1,1].map(k=><g key={k} transform={`scale(${k} 1) skewY(-26.565)`} stroke="none">
 <path fill={k<0?c:d} d="M14 16H40V46H75V24H103V51H145V86H14Z"/>
 <path fill={k<0?b:c} d="M34 63H59V72H34ZM100 61H126V77H100Z"/>
 <path fill={a} d="M6 3H17V68H6ZM127 7H148V24H127Z"/>
 </g>)}
 </g></g>;
}
function Item({kind}:{kind:number}){
 const [a,b,c]=[['#d0ffff','#42e7fb','#0888bf'],['#ffffbf','#ffc539','#ec7722'],['#bcffde','#3cef87','#0b9183'],['#ffdbef','#ff6488','#bf276b']][kind];
 return <g stroke={ink} strokeWidth={5} strokeLinejoin="round">
 {kind===1?<><path fill={b} d="M-49 1L13 -31 44 -17 50 4 -11 36 -52 20Z"/><path stroke="none" fill={c} d="M-10 16L42 -12 47 3 -11 32Z"/><path fill={a} stroke="none" d="M-42 1L13 -27 37 -16 -17 12Z"/></>:kind===3?<><path fill={b} d="M-29 -41H29V-22H16V-9L37 10V33L21 45H-21L-37 33V10L-16 -9V-22H-29Z"/><path fill={a} d="M-26 -40H26V-21H-26Z"/><path fill={c} stroke="none" d="M-33 17L32 7V31L19 41H-19L-33 31Z"/><path stroke="white" d="M-20 10V23"/></>:<>
 <path fill={b} d="M-46 -10L-22 -39H22L46 -10 0 45Z"/><path fill={a} stroke="none" d="M-40 -12L-20 -36H20L40 -12Z"/><path fill={c} stroke="none" d="M-40 -8H40L0 40 17 -8 0 -36 -17 -8 0 40Z"/><path stroke={cream} strokeWidth={6} d="M-27 -17L-16 -29H-6" fill="none"/>
 </>}
 </g>;
}
const label=(text:string,y:number,size:number,color=cream,pixel=false)=><text x={540} y={y} textAnchor="middle" fontFamily={pixel?'Pixel':'Black'} fontSize={size} letterSpacing={pixel?1:-size*.045} fill={color}>{text}</text>;
function Treasure(){
 const f=useCurrentFrame(),go=(start:number,d=20)=>ease((f-start)/d);
 const demo=go(117,27),focus=go(277,23),found=go(405,24),end=go(524,26);
 const active=f<195?0:f<240?1:2;
 const x=540-319*go(130)+638*go(175)-319*go(220);
 const lift=go(292,31)*(1-go(391,28));
 const items=[2,1,2,-1,3,1,-1,2,1,1,-1,3,2,0,1,3,-1,2,-1,2,1,3,1,-1,2,1,-1];
 return <AbsoluteFill style={{background:'#190d30'}}>
 <style>{`@font-face{font-family:Black;src:url(${staticFile('archivo-black.woff2')})}@font-face{font-family:Pixel;src:url(${staticFile('silkscreen.woff2')})}`}</style>
 <Audio src={staticFile('score.wav')}/>
 <svg width="1080" height="1920" viewBox="0 0 1080 1920">
 <defs>
 <radialGradient id="bg"><stop stopColor="#733ad2"/><stop offset=".58" stopColor="#40206d"/><stop offset="1" stopColor="#150b2b"/></radialGradient>
 <radialGradient id="shine"><stop stopColor="#ffffce"/><stop offset=".4" stopColor="#ffb641" stopOpacity=".54"/><stop offset="1" stopColor="#ff8650" stopOpacity="0"/></radialGradient>
 <pattern id="mesh" width="220" height="110" patternUnits="userSpaceOnUse"><path d="M0 55L110 0 220 55 110 110Z" fill="none" stroke="#deacff" strokeWidth="2" opacity=".09"/></pattern>
 </defs>
 <rect width="1080" height="1920" fill="url(#bg)"/><rect y={f*.12%110-110} width="1080" height="2050" fill="url(#mesh)"/>
 <g transform={tr(540,993-220*end,1+.06*sin(f*.015),f*.085)} fill="none" stroke={gold} opacity=".31">
 {[390,449,464,666,681].map(r=><circle key={r} r={r} strokeWidth="2"/>)}
 {seq(72).map(i=><path key={i} transform={`rotate(${i*5})`} d={i%9===0?'M0 -628L-35 -452 0 -343 35 -452Z M0 -628V-343':`M0 -448v${i%3?12:31}`} strokeWidth="3"/>)}
 </g>
 {seq(68).map(i=><path key={i} transform={tr((i*379+55)%1080,(i*277+2050-f*(.2+i%4*.22)+1920)%1920,(.12+i%5*.115)*(.8+.4*sin(f*.08+i)))} d={star} fill={i%3?gold:cream}/>)}
 <g opacity={1-demo+focus-end}>
 <path d="M-30 1350 Q440 1680 660 1540 C930 1360 1090 1490 967 1560 S550 1350 331 1230 Q-54 1040 237 911 T870 903 Q1040 916 1150 680" stroke={gold} fill="none" strokeDasharray="18 18" strokeWidth="6" strokeDashoffset={-f*2} opacity=".69"/>
 </g>
 {seq(3).map(i=>{
 const mid=i===2,k=mid?0:i?1:-1;
 const pulse=sin(Math.PI*clamp((f-30-i*30)/22));
 const bx=540+k*(316+focus*560),by=(mid?1160:912)+(mid?160:358)*demo-28*pulse+sin(f*.057+i)*10-(mid?focus*54:0)+end*1010;
 const sc=(mid?1.4:.92)+(mid?-.52:-.1)*demo+(mid?.68:0)*focus+.09*pulse;
 return <g key={i} transform={tr(bx,by,sc)}>
 <g transform={tr(0,111+45*pulse-sin(f*.057+i)*10)}>
 <path fill="#251237" stroke={ink} strokeWidth="7" d="M-203 0L0 -102 203 0V30L0 132 -203 30Z"/>
 <path fill="#573287" stroke={gold} strokeWidth="4" d="M-203 0L0 -102 203 0 0 102Z"/>
 <path fill={ink} d="M-166 0L0 -83 166 0 0 83Z"/>
 </g>
 {active===i&&<circle r="245" fill="url(#shine)" opacity={demo}/>}
 <Box id={i} lift={mid?lift:0}/>
 {!demo&&<g transform={tr(0,-222,1+pulse*.16)}><text textAnchor="middle" fill={gold} fontFamily="Black" fontSize="98">?</text></g>}
 </g>})}
 <g opacity={demo*(1-focus)}>
 <g transform={tr(540,839, .88+.12*pop((f-[150,195,240][active])/13))}>
 <rect x="-477" y="-179" width="954" height="367" fill={ink} rx="21"/>
 <rect x="-477" y="-179" width="954" height="350" fill={dyes[active][2]} stroke={dyes[active][0]} strokeWidth="8" rx="21"/>
 {items.map((kind,i)=><g key={i} transform={tr((i%9-4)*99,(Math.floor(i/9)-1)*99)}>
 <rect x="-48" y="-48" width="96" height="96" fill={dyes[active][3]} stroke={i===13&&active===2?gold:dyes[active][1]} strokeWidth={i===13&&active===2?7:3}/>
 {kind>=0&&<g transform={tr(0,0,kind===0&&active===2?.87:.68)}><Item kind={active===2?kind:1+(i+active)%3}/></g>}
 </g>)}
 </g>
 <path transform={tr(x+25,1245+12*sin(f*.13),1,-18)} d="M0 0L2 111 32 87 56 135 83 121 58 74 94 69Z" fill={cream} stroke={ink} strokeWidth="9" strokeLinejoin="round"/>
 {label('Always Show: ON',1590,42,gold,true)}
 </g>
 <g opacity={lift}>
 <circle cx="540" cy="1170" r="360" fill="url(#shine)"/>
 {seq(34).map(i=>{const t=(f*.024+i*.37)%1;return <path key={i} transform={tr(540+sin(i*9)*t*530,1180-t*650,sin(t*Math.PI)*.82,i*55+f)} d={star} fill={gold}/>})}
 </g>
 {seq(9).map(i=>{
 const u=pop((f-300-i*3)/47),angle=i*Math.PI*2/9+f*.029,fade=1-go(400+i*2,25);
 const px=540+u*390*cos(angle),py=1230+u*(-396+289*sin(angle));
 return <g key={i} transform={tr(px,py,u*fade*(1.21+.39*sin(angle)),sin(angle)*28+(1-u)*180)}><Item kind={[1,3,2,1,2,1,3,2,1][i]}/></g>;
 })}
 <g transform={tr(540,1175-357*pop((f-331)/62)+sin(f*.08)*12-335*end,(2.15+found*2.42-end*1.32)*pop((f-331)/52),7*sin(f*.044))}>
 <circle r="88" fill="url(#shine)"/><Item kind={0}/><path d={star} transform={tr(-25,-26,.38+.22*sin(f*.13))} fill="white"/>
 </g>
 <g opacity={1-end}>
 {f<130?<g transform={tr(0,20*(1-go(0)),1)}>{label('Which box',344,142)}{label('has diamonds?',486,111,gold)}</g>:f<300?<g>{label('Shulker Preview',337,101,gold)}{label('Hover to peek inside.',449,73)}</g>:f<417?<g>{label('The purple one!',368,106,gold)}</g>:<g transform={tr(540,377,pop((f-417)/17))}><g transform="translate(-540 -377)">{label('Found ’em!',398,141,gold)}</g></g>}
 </g>
 <g opacity={end} transform={tr(0,65*(1-end))}>
 {label('Phaze Client',1055,136)}{label('Shulker Preview',1151,55,gold,true)}
 <g transform={tr(540,1394, .92+.08*pop((f-579)/23)+.015*sin(f*.08))}>
 <path fill="#a45723" transform="translate(0 13)" d="M-445 0L-381 -84H381L445 0 381 84H-381Z"/>
 <path fill={gold} stroke={cream} strokeWidth="5" d="M-445 0L-381 -84H381L445 0 381 84H-381Z"/>
 <g transform="translate(-540 0)">{label('Get it on Modrinth',23,69,ink)}</g></g>
 </g>
 <rect width="1080" height="1920" fill={cream} opacity={.32*(1-Math.abs(2*go(293,14)-1))}/>
 </svg>
 <div style={{position:'absolute',top:end<.5?110:730,left:0,width:'100%',display:'flex',justifyContent:'center',alignItems:'center',color:cream,fontFamily:'Black',fontSize:43,gap:15,letterSpacing:-2,opacity:Math.abs(1-2*end),transform:`scale(${1+end*.85})`}}><Img src={staticFile('mark.png')} style={{width:65}}/>{end<.5&&'Phaze Client'}</div>
 </AbsoluteFill>;
}
registerRoot(()=> <Composition id="Treasure" component={Treasure} width={1080} height={1920} fps={60} durationInFrames={720}/>);
