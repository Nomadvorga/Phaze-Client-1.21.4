import {random} from 'remotion';
import {at,bounce,burstPath,butter,ease,ink,mint,mix,paper,range,RayFan,rose,Sheet,smooth,Spark,Ticket,Type,unit,View,violet} from './art';
import {Player} from './Player';
import cue from './timing.json';

export const Cover=({f,w,h,v}:View)=>{
  const close=ease(f,0,22),snap=smooth(f,39,11);
  const size=(v?59:73)*(1+.27*(1-close)-.28*snap);
  const x=w*(v?.195:.206), y=(v?1043:575)+size*15.5;
  const scale=bounce(f,0,16)*(1-snap);
  const mid=v?682:537;
  const split=`M${w*.5+169} -10L${w*.5-41} ${h*.436}H${w*.5+96}L${w*.5-176} ${h+10}`;
  return <>
    <Sheet color={mint}/>
    <path d={`${split}H${w+10}V-10Z`} fill={violet}/>
    <RayFan x={w/2} y={mid} t={f} opacity={.39}/>
    <path d={split} stroke={ink} strokeWidth={31} fill="none"/>
    <path d={split} stroke={paper} strokeWidth={12} fill="none"/>
    <rect width="100%" height="100%" fill="url(#dots)" mask="url(#fade)" opacity={.34}/>
    <Player f={f+12} x={x-100*(1-close)} y={y} size={size} lean={3} look={-3+3*Math.sin(f*.12)} arm={-21} backArm={-62}/>
    <Player f={f} flip rival x={w-x+100*(1-close)} y={y-19} size={size} lean={3} look={-5+4*ease(f,22,9)} arm={-26} backArm={-36}/>
    <g transform={at(w/2,mid+(v?-213:0),-7+Math.sin(f*.16)*1.5,scale*(v?1.13:1))}>
      <path d={burstPath(17,283,351)} transform="scale(1.17 .8)" fill={ink} stroke={ink} strokeWidth={12}/>
      <path d={burstPath(17,283,351)} transform="scale(1.12 .76)" fill={butter} stroke={paper} strokeWidth={8}/>
      <Type x={0} y={-30} width={718} height={158} fill={paper} outline={12} shadow={17} slant={-7}>PHAZE</Type>
      <Type x={8} y={113} width={357} height={59} fill={mint} outline={8} shadow={7} slant={-7}>CLIENT</Type>
      <Spark x={329} y={-122} r={64} angle={20}/><Spark x={-302} y={117} r={51} angle={-6}/>
    </g>
    <g opacity={1-snap}>
      <Ticket x={w/2} y={v?1514:939} h={86} w={v?601:553} angle={3} t={f-18} color={paper}>
        <Type x={-3} y={0} height={33} width={v?523:492} pixelated>YOUR GAME. YOUR WAY.</Type>
      </Ticket>
    </g>
  </>;
};

const Boom=({x,y,age,power}:{x:number;y:number;age:number;power:number})=>{
  if(age<0||age>53) return null;
  const u=ease(age,-2,46);
  return <g transform={at(x,y,0,power)}>
    <g transform={`rotate(${u*15})`} opacity={1-smooth(age,3,15)}>
      <path transform={`scale(${.5+.55*bounce(age,0,8)})`} d={burstPath(13,54,223)} fill={butter} stroke={ink} strokeWidth={6}/>
      <path d={burstPath(12,42,137)} fill={paper}/>
      <circle r={30+u*178} stroke={paper} strokeWidth={15-13*u} fill="none"/>
    </g>
    {range(29).map(i=>{
      const a=i*2.4, r=(55+random(i+432)*457)*u;
      const tx=r*Math.cos(a),ty=r*Math.sin(a)+age**2*.084;
      const size=(10+random(i+978)*22)*(1-smooth(age,i%13+14,25));
      return i%4===0?<Spark key={i} x={tx} y={ty} angle={age*1.9} r={size*1.7} color={i%3?paper:butter}/>:
        <rect key={i} width={size} height={size} fill={[mint,butter,paper,rose][i%4]} transform={at(tx,ty,i*24+age*4)} stroke={ink} strokeWidth={size*.12}/>;
    })}
  </g>;
};

const Title=({t,x,y,v,count,age}:{t:number;x:number;y:number;v:boolean;count:number;age:number})=>{
  const switching=smooth(t,71,20);
  if(t<0) return null;
  if(t<86) return <g transform={at(x-switching*830,y,-6+switching*21,v?1.14:1)}>
    <Type x={-50} y={-121} height={154} width={379} t={t-2} fill={paper} line={ink} slant={-5} outline={10} shadow={14}>HIT</Type>
    <Type x={-9} y={58} height={155} width={595} t={t-6} fill={rose} line={ink} slant={-5} outline={10} shadow={14}>COLOR</Type>
    <g transform={at(217,-117,18,bounce(t,10,19))}><Spark x={0} y={0} r={65} color={butter}/></g>
    <Ticket x={-17} y={238} w={429} h={89} t={t-12} angle={3} color={paper}>
      <rect x={-185} y={-24} width={49} height={49} stroke={ink} strokeWidth={5} fill="#f00"/>
      <Type x={34} y={0} width={256} height={41} pixelated>#FF0000</Type>
    </Ticket>
  </g>;
  const wave=1+.17*Math.exp(-age/6)*Math.cos(age*.39);
  return <g transform={at(x,y+(v?55:0),-6,bounce(t,86,16)*(v?1.07:1))}>
    <g transform={at(0,0,0,wave)}>
      <path d={burstPath(20,243,303)} fill={butter} stroke={ink} strokeWidth={8}/>
      <path d={burstPath(20,221,276)} fill="url(#dots)" opacity={.2}/>
      <Type x={7} y={-20} width={376} height={227} slant={-9} fill={paper} outline={12} shadow={12}>{`x${count}`}</Type>
    </g>
    <Type x={-24} y={135} height={102} width={554} fill={mint} outline={9} shadow={13} slant={-8}>COMBO</Type>
    <Type x={-33} y={242} height={53} width={380} fill={paper} outline={7} shadow={5} slant={-8}>COUNTER</Type>
  </g>;
};

export const Clash=({f,w,h,v}:View)=>{
  const hits=[cue.hit,...cue.combo];
  const count=hits.filter(n=>n<=f).length;
  const t=f-cue.hit, age=f-(hits[count-1]??-999), next=hits[count]??999;
  const first=count===1;
  const recovery=first?86:33;
  const impact=unit(age,first?5:1,recovery-3);
  const wind=smooth(f,next-21,13)*(1-smooth(f,next-8,8));
  const strike=Math.max(smooth(f,next-7,7),1-smooth(impact,.06,.34));
  const push=ease(impact,0,.57)*(count===4?1.1:1-smooth(impact,.53,.47));
  const air=Math.sin(impact*Math.PI), walk=1-smooth(f,50,22);
  const travel=walk*Math.sin((f-52)*.26);
  const flash=1-smooth(age,5,8)*.15-smooth(impact,.52,.31)*.85;
  const field=smooth(f,54,28);
  const size=(v?19.7:21.9)*(1-.11*push+.08*Math.exp(-age/6));
  const cx=v?w/2:mix(w*.5,1254,field);
  const y=v?1213:665;
  const hx=cx-size*(9.5+walk*6.8+1.4*wind+4.5*push);
  const rx=cx+size*(10.2+walk*6.8+5.95*push);
  const shake=25*Math.exp(-age*.152);
  const cut=smooth(f,159,14);
  const langle=travel*47+wind*13+strike*39+push*14;
  return <>
    <Sheet color={count>1?violet:butter}/>
    <RayFan x={cx} y={y-10*size} color={paper} t={f} opacity={.61}/>
    <g transform={at(Math.sin(f*2)*shake,Math.cos(f*2)*shake*.64)}>
      <path d={`M-160 ${y+size*12+65}L${w+40} ${y+size*12-50}V${h+90}H-160Z`} fill={ink}/>
      <path d={`M-60 ${y+size*12+77}L${w+60} ${y+size*12-38}`} stroke={mint} strokeWidth={17}/>
      <path d={`M-60 ${y+size*12+110}L${w+60} ${y+size*12-5}`} stroke={paper} strokeWidth={7} strokeDasharray="39 32"/>
      {v?<>
        <path d={`M-60 -60H${w+60}V675L-60 810Z`} fill={cut>.5?ink:mint} stroke={ink} strokeWidth={11}/>
        <path d="M-50 794L1150 654" stroke={paper} strokeWidth={8}/>
      </>:<>
        <path d={`M-80 -60H842L612 ${h+80}H-80Z`} fill={cut>.5?ink:mint} stroke={ink} strokeWidth={12}/>
        <path d={`M820 -60L590 ${h+80}`} stroke={paper} strokeWidth={8}/>
      </>}
      <rect width={w} height={h} fill={cut>.5?'url(#lightdots)':'url(#dots)'} mask="url(#fade)" opacity={.35}/>
      {range(2).map(i=><ellipse key={i} cx={i?rx:hx} cy={y+size*11.45} rx={size*(i?10-5*air:10)} ry={size*.97} fill={ink} opacity={.34}/>)}
      <Title t={t} x={v?w*.5:373} y={v?407:496} v={v} count={count} age={age}/>
      <Player x={hx} y={y-1.9*size*Math.abs(travel)} f={f} size={size} lean={5-12*wind+6*strike+travel*5}
        look={-3+5*wind-5*strike} arm={12+37*strike-36*wind-travel*35} backArm={-18+83*wind-96*strike+travel*51}
        leg={langle} backLeg={-langle}/>
      <Player x={rx} y={y-size*(6.4*air+push*1.6)} size={size} f={f} rival flip hit={Math.max(0,flash)}
        lean={4-push*28} look={-2-push*9} leg={-8+41*push} backLeg={11-60*push}
        arm={-8-75*push} backArm={-24+74*push}/>
      <Boom x={hx+15*size} y={y-size*9.8} age={age} power={v?.85:1}/>
    </g>
    {f<cue.hit&&<g transform={at(v?w/2:365,v?414:521,-8,(1-smooth(f,68,7))*bounce(f,48,12))}>
      <Type x={0} y={-68} width={508} height={132} outline={10} shadow={13} fill={paper}>MAKE</Type>
      <Type x={0} y={92} width={609} height={134} outline={10} shadow={13} fill={butter}>IT HIT.</Type>
    </g>}
    {v&&<g transform={at(0,1682,-1)}><rect width={w} height={61} fill="url(#squares)"/>
      <path d="M-20 0H1150" stroke={paper} strokeWidth={33} strokeDasharray="40 40"/></g>}
  </>;
};
