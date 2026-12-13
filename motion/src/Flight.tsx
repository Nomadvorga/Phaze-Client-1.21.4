import {AbsoluteFill, interpolateColors} from 'remotion';
import cue from '../timeline.json';
import {centered, ease, ink, mint, mono, paper, pop, pos, ramp, s, Shade, Shot, Word} from './design';

const colors=['#67aaff','#ff803f','#b179ff','#2ef7ae'];
const times=[cue.sky,...cue.tints];

const Sky = ({f,v}: Shot) => {
  const t=f-cue.sky;
  const selected=times.filter(time=>f>=time).length-1;
  const cursor=cue.tints.reduce((i,frame) => i+s(f,frame-3,18),0);
  const tint=interpolateColors(cursor,[0,1,2,3],colors);
  const exit=s(f,837,26);
  const x=v?112:111;
  const y=v?290:329;
  const dx=v?337:238;
  const age=f-times[selected];
  return <AbsoluteFill style={{opacity:1-exit}}>
    <Shade to={v?'bottom':'right'} amount={.9}/>
    <div style={{transform:`translateY(${-exit*350}px)`}}>
      <Word x={x+(v?273:23)} y={y} t={t-4} width={v?296:279} height={v?144:150} color={tint}>SKY</Word>
      <Word x={x} y={y+(v?166:171)} width={v?848:679} height={v?147:126} t={t-7}>CUSTOMIZER</Word>
      <div style={{...pos(dx,y+(v?374:366)),display:'flex',gap:36,background:'#06101ce8',padding:'24px 32px',borderRadius:72,transform:`scale(${pop(t,12,20)})`}}>
        {colors.map((color,i)=><div key={color} style={{width:58,height:58,background:color,borderRadius:'50%',
          transform:`scale(${1-.22*Math.min(1,Math.abs(i-cursor))})`}}/>)}
        <div style={{...pos(22+cursor*94,14),borderRadius:'50%',width:78,height:78,border:'4px solid white',boxShadow:`0 0 20px ${tint}`}}/>
      </div>
    </div>
    {age<26&&<AbsoluteFill style={{background:`linear-gradient(100deg,transparent 32%, ${tint}99 50%,transparent 68%)`,
      mixBlendMode:'screen',transform:`translateX(${ramp(age,0,25)*230-115}%)`}}/>}
  </AbsoluteFill>;
};

const Marker = ({f,v,w,h,anchor}: Shot) => {
  const t=f-cue.waypoint;
  const x=anchor[2]*w,y=anchor[3]*h;
  const exit=s(f,cue.logo-25,21);
  const labelY=v?308:762;
  const branch=1-ease(t,0,22);
  const grow=1+Math.pow(1-anchor[4]/50,2)*.47;
  return <AbsoluteFill style={{opacity:1-exit}}>
    <Shade to={v?'bottom':'top'} amount={.71}/>
    <Word x={v?105:1021} y={labelY} t={t+1} width={v?847:748} height={v?156:131} reverse>WAYPOINTS</Word>
    <div style={{...centered(x,y-(v?126:93)-branch*197,`scale(${pop(t,0,21)*grow})`),transformOrigin:'50% 100%',
      background:ink,color:paper,display:'flex',alignItems:'center',gap:17,padding:'15px 25px',borderRadius:14,boxShadow:'0 10px 24px #01373155',
      fontFamily:mono,whiteSpace:'nowrap',fontSize:v?37:32}}>
      <svg width={36} height={42} viewBox="0 0 36 42"><path fill={mint} fillRule="evenodd" d="M18 40S2 24 2 16a16 16 0 1132 0c0 8-16 24-16 24M18 9a7 7 0 100 14 7 7 0 100-14"/></svg>
      <span>Home</span><span style={{color:mint}}>{anchor[4]} m</span>
      <div style={{...pos('50%','100%'),border:'14px solid transparent',borderTopColor:ink,transform:'translateX(-50%)'}}/>
    </div>
    <div style={{...centered(x,y,`rotate(45deg) scale(${pop(t,6,15)})`),width:29,height:29,background:mint,border:`5px solid ${ink}`}}/>
    {[0,1,2].map(i=>{
      const u = ((t+i*20)%60)/60;
      return <div key={i} style={{...centered(x,y,`rotate(45deg)`),width:35+u*157,height:35+u*157,border:`${4-u*3}px solid ${ink}`,
        borderRadius:9,opacity:(1-u)**2*(1-branch)}}/>;
    })}
  </AbsoluteFill>;
};

export const Flight = (props: Shot) => props.f<cue.waypoint?<Sky {...props}/>:<Marker {...props}/>;
