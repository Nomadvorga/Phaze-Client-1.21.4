import {random} from 'remotion';
import {at,bounce,butter,ease,ink,mint,mod,paper,range,RayFan,Sheet,smooth,Spark,Ticket,Type,unit,View,violet,Wind} from './art';
import {Player} from './Player';
import cue from './timing.json';

export const Runner=({x,ground,size,f,mark,pace=1,air=0,cape=0,trail=false}:{x:number;ground:number;size:number;f:number;mark:string;pace?:number;air?:number;cape?:number;trail?:boolean})=>{
  const stride=Math.sin((f-400)*Math.PI/12)*pace*(1-air)+air*.94;
  const hip=ground-size*(12-.94*Math.abs(stride))-air*size*10;
  const pose={f,size,lean:5+10*pace-4*air,look:-9,leg:stride*53,backLeg:-stride*53,arm:-stride*50,backArm:stride*50};
  return <>
    <ellipse cx={x} cy={ground+4} rx={size*(10-air*5)} ry={size*.8} fill={ink} opacity={.29}/>
    {trail&&[3,2,1].map(i=><Player {...pose} key={i} x={x-i*size*5.8} y={hip} ghost={i===2?butter:violet} opacity={.62-i*.14}/>)}
    <Player {...pose} x={x} y={hip} cape={cape} mark={mark}/>
    {pace>0&&range(12).map(i=>{
      const k=mod(f+i*14.9,26)/26,r=(1-k)*(18+random(i)*18);
      return <rect key={i} transform={at(x-size*(4+k*19),ground-75*Math.sin(k*3.14)*random(98+i),k*187)} width={r} height={r} fill={i%2?paper:butter} stroke={ink} strokeWidth={3} opacity={1-k}/>;
    })}
  </>;
};

const Keys=({f,v,w}:View)=>{
  const t=f-cue.keys;
  const keys:[string,number,number,number,number,number][]=[['W',0,-165,142,132,0],['A',-156,-18,142,132,1],['S',0,-18,142,132,-1],['D',156,-18,142,132,3],[' ',0,100,454,70,5],['LMB',-119,208,217,118,2],['RMB',119,208,217,118,4]];
  return <>
    <Sheet color={violet}/>
    <path d={v?'M-10 934L1100 835V1950H-10Z':'M1000 -20H1940V1100H737Z'} fill={butter} stroke={ink} strokeWidth={12}/>
    <RayFan x={v?540:1371} y={v?1320:580} t={t} opacity={.31}/>
    <path d={`M-50 ${v?1575:926}H2000V2000H-50Z`} fill={ink}/>
    <rect y={v?1589:939} width={w} height={70} fill="url(#squares)"/>
    <Runner x={(v?474:1314)+Math.sin(t*.092)*94} ground={v?1577:929} size={v?18:22} f={f} mark="" pace={smooth(t,20,12)} air={.41*smooth(t,101,14)}/>
    <g transform={at(v?536:464,v?629:631,-5,v?.92:1.06)}>
      {keys.map(([key,x,y,width,height,index],i)=>{
        const age=f-cue.press[index];
        const pressed=index>=0&&age>=0&&(index===0||age<13);
        const k=bounce(t,i*1.6,15);
        return <g key={key} transform={at(x,y+(pressed?11:0),0,k)}>
          <rect x={-width/2+3} y={-height/2+(pressed?4:17)} width={width} height={height} rx={18} fill={ink} stroke={ink} strokeWidth={10}/>
          <rect x={-width/2} y={-height/2} width={width} height={height} rx={18} fill={pressed?mint:paper} stroke={ink} strokeWidth={9}/>
          {key===' '?<path d="M-79 -9V11H79V-9" stroke={ink} strokeWidth={9} fill="none"/>:
            <Type x={-3} y={0} width={key.length===1?75:149} height={key.length===1?61:45} pixelated>{key}</Type>}
          {pressed&&age<12&&<Spark x={width*.5} y={-height*.47} r={46*Math.sin(age/12*Math.PI)} color={butter}/>}
        </g>;
      })}
    </g>
    <Type x={v?529:464} y={v?274:253} width={v?903:787} height={v?117:109} angle={-5} t={t-2} outline={8} shadow={12} fill={paper}>KEYSTROKES</Type>
  </>;
};

export const Track=(p:View)=>{
  const {f,v,w,h,mark}=p;
  if(f<cue.sprint)return <Keys {...p}/>;
  const cape=f>=cue.cape;
  const t=f-(cape?cue.cape:cue.sprint);
  const ground=v?1485:896;
  const air=Math.sin(unit(f,cue.jump,43)*Math.PI);
  const size=cape?(v?24:25.5):(v?21:19.6);
  const x=cape?w*(v?.724:.687):w*(v?.47:.68)+Math.sin(t*.046)*w*.076;
  const stripe=mod(-f*28,144);
  return <>
    <Sheet color={cape?butter:ink} night={!cape}/>
    <g transform={`skewY(-5) translate(0 ${v?1100:549})`}>
      <rect y={-182} width={w} height={449} fill={cape?mint:violet}/>
      <rect y={-182} width={w} height={132} fill="url(#dots)" opacity={.32}/>
      <path d={`M0 -202H${w}M0 293H${w}`} stroke={cape?ink:mint} strokeWidth={16}/>
      {range(16).map(i=><path key={i} d="M0 0H42L166 178L42 356H0L122 178Z" fill={paper} opacity={.5} transform={at(i*144+stripe-250,-137)}/>)}
    </g>
    <Wind w={w} h={h} t={t} rate={cape?.57:1} color={cape?ink:paper} count={cape?16:28}/>
    <rect x={0} y={ground} width={w} height={h-ground} fill={cape?ink:mint}/>
    <path d={`M0 ${ground+20}H${w}`} stroke={paper} strokeWidth={18}/>
    <path d={`M-280 ${ground+67}H${w+100}`} stroke={cape?mint:ink} strokeWidth={31} strokeDasharray="96 48" strokeDashoffset={-stripe}/>
    <Runner f={f} ground={ground} size={size} x={x} mark={mark} cape={cape?ease(t,-2,26):0} air={air} trail={!cape}/>
    <g transform={at(v?515:cape?390:439,v?382:cape?285:395,-7,bounce(t,0,18))}>
      <Type x={0} y={-62} width={cape?560:639} height={cape?123:163} outline={9} shadow={12} fill={paper} slant={-6}>{cape?'WAVE':'AUTO'}</Type>
      <Type x={0} y={cape?79:117} width={cape?654:754} height={cape?135:157} outline={9} shadow={12} fill={cape?violet:mint} slant={-6} t={t-4}>{cape?'CAPES':'SPRINT'}</Type>
      <Spark x={cape?289:358} y={-146} color={butter} r={46+Math.cos(f*.17)*10}/>
      {!cape&&<Ticket x={-49} y={286} w={414} h={86} t={t-11} color={butter}><Type x={0} y={0} width={341} height={39} pixelated>W HELD</Type></Ticket>}
    </g>
  </>;
};
