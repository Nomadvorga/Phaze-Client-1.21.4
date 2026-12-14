import {AbsoluteFill,Composition,Html5Audio,Img,registerRoot,staticFile,useCurrentFrame,delayRender,continueRender,cancelRender,random} from 'remotion';
import {at,bounce,ease,mix,mod,range,smooth,Spark,unit} from '../../src/print/art';
if(typeof document!=='undefined'){
 const id=delayRender('Inter');
 new FontFace('Book',`url(${staticFile('inter_bold.otf')})`).load().then(font=>{document.fonts.add(font);continueRender(id)},cancelRender);
}
const white='#fff7e1',ink='#111937',mint='#79ffcd',coral='#ff6350';
const text=(s:string,y:number,size:number,w:number,color=white,t=44)=><g transform={at(540,y,0,bounce(t,0,16))}><text fontFamily="Book" fontSize={size} letterSpacing={-size*.054} textAnchor="middle" y={size*.34} textLength={w} lengthAdjust="spacingAndGlyphs" fill={color}>{s}</text></g>;
const tree=<g><rect x="-16" y="-180" width="32" height="180" fill="#874655"/>{[0,1,2].map(i=><g key={i} transform={at(0,-52-75*i,0,1-i*.17)}><path d="M-93 0V-51H-61V-103H-27V-147H27V-103H61V-51H93V0Z" fill="#0e645b"/><path d="M-93 -18V-51H-61V-103H-27V-147H14V-83H-18V-46H-44V-18Z" fill="#69c175"/></g>)}</g>;
function Island({f}:{f:number}){
 const day=Math.round(1+99*unit(f,67,413)), night=(1-Math.cos(unit(f,60,420)*Math.PI*5))*.5;
 const grow=(n:number)=>bounce(f,n,32);
 const lines=f<180?['One island.','100 days.',0]:f<360?['Phaze counts','the days.',180]:['You build','the memories.',360];
 return <>
  <defs><linearGradient id="peach" x2="0" y2="1"><stop stopColor="#864989"/><stop offset=".45" stopColor="#ff9272"/><stop offset=".73" stopColor="#ffdf92"/></linearGradient></defs>
  <rect width="1080" height="1920" fill="url(#peach)"/><rect width="1080" height="1920" fill="#172355" opacity={night*.93}/>
  {range(48).map(i=><Spark key={i} x={random(i)*1080} y={random(i+52)*1190} r={4+random(i+88)*10} color={white} line="none" angle={f*.3}/>)}
  <g transform={at(540,1370,unit(f,60,420)*900-41)}>{[0,180].map(i=><g key={i} transform={`rotate(${i})`}><circle cy="-666" r="140" fill={white} opacity=".2"/><circle cy="-666" r="110" fill={i?'#cbf5ff':'#ffe685'}/></g>)}</g>
  {range(8).map(i=><path key={i} transform={at(mod(i*327-f*.83,1560)-310,600+i*67)} fill={white} opacity=".35" d="M0 0H83V-21H154V-52H225V-24H260V-9H323V14H0Z"/>)}
  <rect y="1240" width="1080" height="700" fill="#24869b"/><rect y="1240" width="1080" height="700" fill={ink} opacity={night*.76}/>
  {range(60).map(i=><rect key={i} x={mod(random(i+46)*1320-f*(i%4+1)*.52,1320)-180} y={1240+random(i)*670} width={30+random(i)*125} height={4+i%7} fill={i%3?white:mint} opacity={.14+random(i)*.36}/>)}
  <g transform={at(540,1310+Math.sin(f*.036)*6)}>
    <path d="M-420 0H420V88H340V126H-325V91H-420Z" fill="#b86b5d"/><rect x="-420" width="840" height="60" fill="#64be73"/><rect x="-420" width="840" height="21" fill="#bbeb83"/>
    <g transform={at(-288,0,0,.22+.78*grow(54))}>{tree}</g><g transform={at(315,0,0,1.21*grow(96))}>{tree}</g>
    {range(6).map(i=><g key={i} transform={at(0,-i*50-(1-grow(144+i*20))*400,0,grow(144+i*20))}><rect x="-211" y="-51" width="422" height="51" fill={i%2?'#ffa862':'#f9975a'}/><path d="M-210 -4H210" stroke="#c46447" strokeWidth="8"/></g>)}
    <g transform={at(0,-300,0,grow(288))}><rect x="92" y="-198" width="64" height="152" fill="#a04d50"/>{range(5).map(i=><g key={i}><rect y={-i*43-43} x={-260+i*43} width={520-i*86} height="44" fill="#a5324a"/><rect y={-i*43-43} x={-260+i*43} width={520-i*86} height="29" fill={coral}/></g>)}</g>
    <g transform={at(0,0,0,grow(336))}><rect x="-50" y="-191" width="100" height="191" fill="#743846"/><circle cx="23" cy="-86" r="10" fill="#ffdf50"/>{[-132,132].map(x=><g key={x} transform={at(x,-146)}><rect x="-49" y="-57" width="98" height="114" fill="#ffec82" stroke="#723345" strokeWidth="13"/><path d="M0 -55V55M-48 0H48" stroke="#a75143" strokeWidth="9"/></g>)}</g>
    {range(6).map(i=><g key={i} transform={at((i%2?-1:1)*(105+Math.floor(i/2)*107),14,0,grow(384+i*9))}><path d="M0 0V-54" stroke="#196444" strokeWidth="13"/><path d="M-31 -62H31M0 -93V-31" stroke={i%2?'#ff7091':'#ffdd58'} strokeWidth="24"/><rect x="-9" y="-71" width="18" height="18" fill={white}/></g>)}
  </g>
  {text(String(lines[0]),295,124,697,white,f-Number(lines[2])+6)}{text(String(lines[1]),437,138,904,white,f-Number(lines[2])-1)}
  <rect x="313" y="1480" width="454" height="123" rx="62" fill={ink}/>{text(`Day ${day}`,1539,78,190+String(day).length*42,mint)}
 </>;
}
const diamond=<g><path d="M-155 -47L-83 -126H83L155 -47L0 146Z" fill="#18a5c9" stroke={ink} strokeWidth="17"/><path d="M-155 -47L-83 -126H83L155 -47Z" fill={mint}/><path d="M-155 -47H-74L0 146Z" fill="#9efaf2"/><path d="M-74 -47H74L0 146Z" fill="#35e3da"/><path d="M-74 -47L0 -126L74 -47Z" fill="white"/></g>;
function Lock({f}:{f:number}){
 const on=f>=277,stage=f<180?0:f<360?1:2, t=f-180*stage;
 const jump=smooth(f,78,32)*(1-smooth(f,132,46));
 const tap=Math.sin(unit(f,402,25)*Math.PI);
 const title=[['Алмаз','в лаву?!'],['Закрепи','ячейку.'],['Алмаз','на месте!']][stage];
 return <>
  <rect width="1080" height="1920" fill={on?'#153c53':'#431c4b'}/>
  {range(28).map(i=><path key={i} d="M90 0L1530 82V-60Z" fill={on?'#1c5264':'#602456'} transform={at(540,961,i*360/28+f*.09)}/>)}
  <path d="M0 1440H180V1510H341V1560H643V1460H903V1380H1080V1920H0Z" fill="#ff5734"/>
  {range(45).map(i=><rect key={i} x={mod(77*i+f*1.7,1280)-200} y={1570+random(i)*360} width={80+random(i)*106} height={20+i%5*9} fill={i%2?'#ffbc38':'#e22b30'}/>)}
  {range(32).map(i=><rect key={i} transform={at(random(i)*1080,1670-mod(f*3+144*i,680),45,1-mod(f*3+144*i,680)/680)} width="26" height="26" fill="#ffe388"/>)}
  {text(title[0],332,153,stage===1?776:548,white,t+5)}{text(title[1],511,159,840,on?mint:'#ffbe47',t-2)}
  <g transform={at(540,988,0,1-.1*tap)}>
   {[-1,0,1].map(i=><g key={i} transform={at(i*456,0)}><rect x="-210" y="-196" width="420" height="420" rx="62" fill={ink}/><rect x="-210" y="-210" width="420" height="420" rx="62" stroke={i?'#9970ac':on?mint:white} strokeWidth={i?9:22} fill={ink}/>
   {i!==0&&<g opacity=".65" transform={at(0,0,i*12,.72)}>{i<0?<path d="M-128 -105H-65V-133H65V-105H128V46H89V110H-89V46H-128Z" fill={coral}/>:<path d="M-104 -98H100V94H-104Z" fill="#b47653"/>}<path d="M-86 -83H-21V-35H-86Z" fill={white}/></g>}</g>)}
   <g transform={at(0,459*jump+39*tap+Math.sin(f*.09)*10,34*jump)}>{diamond}<Spark x={99} y={-101} r={38+10*Math.cos(f*.21)} line="none"/></g>
   <g transform={at(171,158,-9,bounce(f,244,23))}><path d={`M-50 -9V-60A50 50 0 0 1 50 -60V${on?-9:-47}`} fill="none" stroke={white} strokeWidth="26"/><rect x="-86" y="-28" width="172" height="132" rx="25" fill={on?mint:'#ffd456'} stroke={ink} strokeWidth="11"/><circle cy="25" r="21" fill={ink}/><rect x="-11" y="28" width="22" height="40" fill={ink}/></g>
  </g>
  {on&&range(10).map(i=><Spark key={i} x={540+367*Math.cos(i*.628)} y={985+321*Math.sin(i*.628)} r={bounce(f,277+i*2,22)*(25+10*Math.sin(i+f*.13))} color={mint} line="none"/>)}
  {stage===2&&<g transform={at(540,1412,0,bounce(t,16,16))}><rect x="-428" y="-57" width="856" height="114" rx="57" fill={ink}/><g transform="translate(-540 -1412)">{text('Случайно не выбросишь',1412,61,765,white)}</g></g>}
 </>;
}
function Film({ru}:{ru:boolean}){
 const f=useCurrentFrame(), end=f>=570;
 return <AbsoluteFill><Html5Audio src={staticFile(ru?'ru.wav':'en.wav')}/><svg viewBox="0 0 1080 1920">
  {!end&&(ru?<Lock f={f}/>:<Island f={f}/>)}
  <circle cx="540" cy="963" r={1160*smooth(f,547,23)} fill={ink}/>
  {end&&<>{range(20).map(i=><Spark key={i} x={540+501*Math.cos(i*.314+.04*Math.sin(f*.05))} y={930+774*Math.sin(i*.314)} r={18+10*Math.cos(i*7+f*.12)} color={i%2?mint:coral} line="none"/>)}{text('Phaze Client',875,134,832,white,f-578)}{text(ru?'Блокировка ячейки':'Day Counter',1030,69,ru?659:479,mint,f-587)}<rect x="212" y="1245" width="656" height="135" rx="68" fill={mint}/>{text(ru?'Скачать на Modrinth':'Get it on Modrinth',1310,59,532,ink,f-598)}</>}
 </svg><Img src={staticFile('mark.png')} style={{position:'absolute',width:end?246:75,left:end?417:78,top:end?422:90,transform:`scale(${end?bounce(f,568,17):1})`}}/></AbsoluteFill>;
}
registerRoot(()=><>{[false,true].map(ru=><Composition key={String(ru)} id={ru?'RU10':'EN10'} component={Film} defaultProps={{ru}} durationInFrames={720} fps={60} width={1080} height={1920}/>)}</>);
