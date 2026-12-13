import {interpolateColors,random} from 'remotion';
import {at,bounce,butter,ease,ink,mint,mix,mod,paper,range,rose,smooth,Spark,Ticket,Type,unit,View} from './art';
import {Runner} from './Track';
import cue from './timing.json';

const skies=[['#65caff','#b2eaff','#fff2bc','#87c7d6','#66b1b5'],['#ff7956','#ffbd64','#fff9ab','#df8174','#b4546d'],
  ['#423390','#a47af2','#fff5ae','#6555b1','#443778'],['#3de6bb','#9affcf','#ffee84','#64beaa','#428e8a']];

const House=({x,y,t,scale}:{x:number;y:number;t:number;scale:number})=><g transform={at(x,y,0,scale)}>
  {range(4).map(i=>{
    const u=mod(t/93+i*.25,1);
    return <rect key={i} x={88+u*53+10*Math.cos(u*8)} y={-347-u*173} width={17+u*20} height={20+u*19} fill={paper} opacity={1-u}/>;
  })}
  <path d="M78 -350H127V-206H78Z" fill={rose} stroke={ink} strokeWidth={7}/>
  <path d="M-182 0V-204L0 -303L182 -204V0Z" fill="#ffbc73" stroke={ink} strokeWidth={9}/>
  {range(6).map(i=><path key={i} d={`M-178 ${-17-i*32}H177`} stroke="#d38350" strokeWidth={6}/>)}
  <path d="M-206 -185V-224H-165V-249H-124V-274H-83V-299H-42V-324H42V-299H83V-274H124V-249H165V-224H206V-185H148V-211H108V-236H65V-260H22V-283H-22V-260H-65V-236H-108V-211H-148V-185Z" fill={rose} stroke={ink} strokeWidth={9}/>
  <rect x={-45} y={-150} width={90} height={151} fill="#845054" stroke={ink} strokeWidth={8}/>
  <rect x={-27} y={-122} width={54} height={45} fill={butter} stroke={ink} strokeWidth={5}/>
  <rect x={15} y={-58} width={15} height={15} fill={butter}/>
  {[-1,1].map(side=><g key={side} transform={at(side*115,-98)}>
    <rect x={-35} y={-40} width={70} height={80} fill={butter} stroke={ink} strokeWidth={7}/>
    <path d="M-35 0H35M0 -40V40" stroke={ink} strokeWidth={6}/>
    <path d="M-44 52H44" stroke={ink} strokeWidth={13}/>
  </g>)}
</g>;

const Pine=({x,y,size,color}:{x:number;y:number;size:number;color:string})=><g transform={at(x,y,0,size)}>
  <rect x={-16} y={-156} width={32} height={156} fill={ink}/>
  {[0,1,2].map(i=><g key={i} transform={at(0,-62-i*63,0,1-i*.2)}>
    <path d="M-86 0V-36H-60V-72H-30V-106H30V-72H60V-36H86V0Z" fill={color} stroke={ink} strokeWidth={6}/>
    <path d="M-79 -9H-40V-39H-11V-68H3V-8Z" fill={ink} opacity={.21}/>
  </g>)}
</g>;

const Landscape=({w,h,v,f,ground,travel,tint}:{w:number;h:number;v:boolean;f:number;ground:number;travel:number;tint:number})=>{
  const tones=skies[0].map((_,i)=>interpolateColors(tint,[0,1,2,3],skies.map(row=>row[i])));
  const sunX=w*(v?.82:.79),sunY=h*(v?.4:.28)+Math.sin(tint*2)*48;
  const night=Math.max(0,1-Math.abs(2-tint));
  return <>
    <defs><linearGradient id="sky" x1="0" y1="0" x2="0" y2="1"><stop stopColor={tones[0]}/><stop offset="1" stopColor={tones[1]}/></linearGradient></defs>
    <rect width={w} height={h} fill="url(#sky)"/>
    <rect width={w} height={h} fill="url(#lightdots)" mask="url(#fade)" opacity={.43}/>
    <g transform={at(sunX,sunY,0,v?.83:1)}>
      {range(12).map(i=><rect key={i} x={-6} y={-150} width={12} height={31} fill={tones[2]} transform={`rotate(${i*30+f*.29})`} opacity={1-night}/>)}
      <rect x={-83} y={-83} width={166} height={166} fill={tones[2]}/>
      <path d="M-83 -83H83V83H-83Z" fill="none" stroke={tones[2]} strokeWidth={37} opacity={.24}/>
      <rect x={-27} y={-99} width={137} height={127} fill={tones[0]} opacity={night}/>
    </g>
    <g opacity={night}>{range(45).map(i=><Spark key={i} x={random(i+98)*w} y={random(i+825)*ground*.76} r={6+10*random(i)} line={paper}/>)}</g>
    {range(10).map(i=><path key={i} transform={at(mod(i*404-travel*.12-1.4*f,w+630)-360,111+random(7+i)*ground*.51,0,.57+random(i)*.87)}
      d="M-80 0H-28V-23H27V-50H94V-28H154V-12H222V7H-80Z" fill={paper} opacity={.7-night*.45}/>)}
    {[0,1].map(n=>{
      const block=n?40:54;
      const delta=travel*(n?.38:.18),offset=Math.floor(delta/block);
      return <g key={n} fill={tones[n+3]}>
        {range(Math.ceil(w/block)+2).map(i=>{
          const k=i+offset;
          const rise=Math.round(2.2*Math.sin(k*.28+n*9)+1.1*Math.cos(k*.63)+random(k)*1.3);
          return <rect key={i} x={i*block-mod(delta,block)} y={ground-(n?222:415)-rise*block*.86} width={block+1} height={840}/>;
        })}
      </g>;
    })}
    {range(8).map(i=><Pine key={i} x={mod(i*330-travel*.61,w+514)-231} y={ground} size={.55+random(33+i)*.99} color={i%3?'#267f68':'#3da674'}/>)}
    <rect y={ground} width={w} height={h-ground} fill="#ad6e54"/>
    <path d={`M0 ${ground+40}H${w}`} stroke={ink} strokeWidth={86}/>
    <path d={`M0 ${ground+38}H${w}`} stroke="#40b678" strokeWidth={71}/>
    <path d={`M0 ${ground+16}H${w}`} stroke="#9df385" strokeWidth={27}/>
    {range(Math.ceil(w/75)+3).map(i=>{
      const x=mod(i*75-travel,(Math.ceil(w/75)+3)*75)-100;
      return <g key={i} transform={at(x,ground)}>
        <path d={`M0 28H26V${48+i%3*10}H51V30H75V72H0Z`} fill="#228460"/>
        <rect x={13} y={116+random(i*77)*164} width={34} height={28} fill={i%2?'#9b5849':'#d28d68'}/>
        {i%4===0&&<path d="M0 -5V-34H11V-21H26V-52H40V-13H54V-28H69V-5Z" fill="#277958"/>}
      </g>;
    })}
  </>;
};

export const Valley=({w,h,v,f,mark}:View)=>{
  const sky=f<cue.waypoint;
  const t=f-(sky?cue.sky:cue.waypoint);
  const tint=cue.tints.reduce((value,onset)=>value+smooth(f,onset,15),0);
  const ground=v?1520:880;
  const distance=unit(f,cue.waypoint,cue.arrive-cue.waypoint);
  const easeStop=distance<.75?distance:distance-(distance-.75)**2/.5;
  const travel=sky?(f-cue.sky)*12:(cue.waypoint-cue.sky)*12+easeStop*(cue.arrive-cue.waypoint)*12;
  const homeX=w*(v?.708:.736)+(1-easeStop/.875)*w*.554;
  const houseScale=v?.98:1.15;
  const runX=mix(w*(v?.38:.31),w*(v?.312:.497),distance);
  const steer=smooth(f,815,15);
  const labelX=mix(w*.37,v?w*.5:homeX,ease(t,0,23));
  const actualX=Math.min(w-(v?203:227),labelX);
  const labelY=ground-houseScale*350-144+Math.sin(t*.13)*8;
  const arrived=f>=cue.arrive;
  return <>
    <Landscape {...{w,h,v,f,travel,ground,tint}}/>
    {!sky&&<House x={homeX} y={ground} t={t} scale={houseScale}/>}
    <Runner f={f} x={sky?w*(v?.37:.61)-steer*w*(v?0:.30):runX} ground={ground} size={v?16.4:15.48} pace={1-smooth(f,cue.arrive-15,16)} mark={mark} cape={.65-.38*distance} air={arrived?.45*Math.sin(unit(f,cue.arrive,24)*Math.PI):0}/>
    {sky?<g transform={at(v?523:455,v?362:299,-5,1-smooth(t,160,15))}>
      <Type x={-74} y={-36} width={432} height={145} fill={butter} slant={-5} t={t} outline={10} shadow={12}>SKY</Type>
      <Type x={0} y={110} width={v?881:779} height={106} fill={paper} outline={9} shadow={11} t={t-4}>CUSTOMIZER</Type>
      <Ticket x={-8} y={272} w={406} h={92} t={t-10} color={paper} angle={4}>
        {skies.map((swatch,i)=><rect key={i} x={-168+i*95} y={-25} width={49} height={49} fill={swatch[0]} stroke={ink} strokeWidth={4}/>)}
        <path d="M-32 -17V-32H-17M17 -32H32V-17M32 17V32H17M-17 32H-32V17" transform={at(-144+tint*95,0)} fill="none" stroke={ink} strokeWidth={6}/>
      </Ticket>
    </g>:<>
      <Type x={v?w/2:524} y={v?364:248} width={v?847:889} height={v?136:126} angle={-6} t={t} outline={9} shadow={13} fill={paper}>WAYPOINTS</Type>
      <g transform={at(actualX,labelY,0,bounce(t,4,16))}>
        <path d="M-22 40L0 74L22 40" fill={ink}/>
        <Ticket x={0} y={0} w={v?361:407} h={90} color={arrived?butter:mint}>
          <path transform={at(v?-134:-149,0)} d="M-23 -8L0 -28L23 -8H14V17H-14V-8ZM-4 17V4H4V17" fill={ink} fillRule="evenodd"/>
          <Type x={25} y={0} width={v?235:266} height={33} pixelated>{arrived?'HOME!':`HOME ${Math.ceil(36*(1-easeStop/.875))}m`}</Type>
        </Ticket>
        <path d="M0 87V128" stroke={ink} strokeWidth={6} strokeDasharray="9 6"/>
        <path d="M0 109L18 127L0 145L-18 127Z" fill={butter} stroke={ink} strokeWidth={6}/>
      </g>
      {arrived&&range(14).map(i=>{
        const u=ease(f,cue.arrive,31),theta=i*2.4;
        return <Spark key={i} x={homeX+u*260*Math.cos(theta)} y={ground-241+229*u*Math.sin(theta)} r={32*u} color={i%3===0?rose:butter} angle={u*100}/>;
      })}
    </>}
    {v&&<path d={`M0 ${h-91}H${w}`} stroke={ink} strokeWidth={23} strokeDasharray="24 24" opacity={.57}/>}
  </>;
};
