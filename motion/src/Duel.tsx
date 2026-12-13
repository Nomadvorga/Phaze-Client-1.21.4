import {AbsoluteFill, random} from 'remotion';
import cue from '../timeline.json';
import {centered, ease, ink, mint, mono, paper, Plate, pop, pos, punch, ramp, s, Shade, Shot, Word} from './design';

const hits = [cue.hit,...cue.combo];

export const FaceOff = ({f,w,h,v}: Shot) => {
  const turn = f >= 32;
  const t = turn ? f-32 : f;
  const size = v ? 778 : 489;
  const x = v ? w/2-size/2 : (turn?w-620:116);
  const y = v ? h*.755 : h*.711;
  const enter = ease(t,-1,9);
  const exit = s(f,39,9);
  return <AbsoluteFill style={{opacity:1-exit}}>
    <Shade to="top" amount={.64}/>
    <div style={{transform:`translateX(${(1-enter)*-192+exit*244}px)`}}>
      <Word x={x} y={y} t={f+3} width={size} height={v?153:116} duration={9} color={turn?'#ffcb73':paper}>PHAZE CLIENT</Word>
      <div style={{...pos(x-7,y+(v?180:140)),width:size,display:'flex',gap:7,alignItems:'center',transform:'skew(-12deg)',opacity:ease(f,3,10)}}>
        {[.6,.17,.08,.04].map((p,i)=><div key={i} style={{width:`${p*100}%`,height:8,background:turn?'#ffa847':mint,opacity:1-i*.19}}/>)}
      </div>
    </div>
    {Array.from({length:8},(_,i)=>{
      const p = ramp(t,-2+i*.53,9);
      return <div key={i} style={{...pos((p*1.8-.7)*w,i*h/8),height:h/8+1,width:.69*w,opacity:(1-p)*.42,
        background:`linear-gradient(90deg, transparent, ${turn?'#ff8a22':mint})`,mixBlendMode:'screen'}}/>;
    })}
  </AbsoluteFill>;
};

const Red = ({f,v,plate}: Shot) => {
  const t=f-cue.hit;
  const move=s(t,68,15);
  const lift=1-ease(t,1,14);
  const x=v?92:82, y=v?269:316;
  const swatchY=v?495:700;
  return <AbsoluteFill style={{opacity:1-move}}>
    <Shade to={v?'bottom':'right'} amount={.83}/>
    <AbsoluteFill style={{transform:`translateX(${(lift+move)*-245}px) rotate(${-2-lift*7}deg)`,transformOrigin:'20% 50%'}}>
      {v ? <Word x={x} y={y} t={t-2} width={891} height={187}>HIT COLOR</Word> : <>
        <Word x={x+31} y={y} t={t-1} width={240} height={159}>HIT</Word>
        <Word x={x} y={y+176} t={t-4} width={436} height={170}>COLOR</Word>
      </>}
      <div style={{...pos(v?305:x-12,swatchY),display:'flex',alignItems:'center',gap:16,
        transform:`scale(${pop(t,10,15)})`,transformOrigin:'left',background:ink,padding:'12px 23px',borderRadius:12}}>
        {['#ff0000','#ff8431','#f156ff','#526dff','#22ffb8'].map((color,i)=>{
          const picked=i===0;
          return <div key={color} style={{width:33,height:33,borderRadius:7,background:color,outline:picked?`3px solid ${paper}`:'none',outlineOffset:3,
            transform:`scale(${ease(t,10+i,9)})`}}/>;
        })}
        <span style={{color:paper,fontFamily:mono,fontSize:31,marginLeft:9}}>#FF0000</span>
      </div>
    </AbsoluteFill>
    <Plate src={plate+'.png'}/>
  </AbsoluteFill>;
};

const Combo = ({f,h,w,v,plate}: Shot) => {
  const t=f-176;
  const index=hits.filter(h=>h<=f).length;
  const age=f-hits[index-1];
  const bounce=punch(age,7);
  const x=v?120:108, y=v?273:267;
  const exit=s(f,279,9);
  return <AbsoluteFill style={{opacity:1-exit}}>
    <Shade to={v?'bottom':'right'} amount={.82}/>
    <AbsoluteFill style={{transform:`translateY(${exit*-288}px)`}}>
      <Word x={x+10} y={y} width={v?814:414} height={v?151:106} t={t} duration={12} stagger={.67}>COMBO</Word>
      <Word x={x+(v?230:14)} y={y+(v?175:130)} width={v?334:349} height={v?227:261} t={t-4} color={index>1?'#ff533f':mint}
        style={{transformOrigin:'30% 50%',scale:String(1+bounce*.39),filter:`drop-shadow(-8px 10px 0px ${ink})`}}>{`0${index}`}</Word>
      <div style={{...pos(x+(v?236:-21),y+(v?428:422)),display:'flex',gap:8,transform:'skewX(-14deg)',opacity:ease(t,7,8)}}>
        {[1,2,3,4].map(i=><div key={i} style={{width:82,height:15,background:i<=index?paper:'#ffffff47'}}/>)}
      </div>
    </AbsoluteFill>
    <Plate src={plate+'.png'}/>
    {v && <div style={{...centered(w/2,h*.81),fontFamily:mono,fontSize:34,opacity:ease(t,0,8),color:paper}}>COMBO COUNTER</div>}
  </AbsoluteFill>;
};

// One-frame star, then tapered ink trails and an expanding ring over the 3D particles.
export const Impact = ({f,w,h,anchor}: Shot) => {
  const n=hits.filter(k=>f>=k).length;
  const age=f-hits[n-1];
  if (!n || age>28) return null;
  const k=ramp(age,0,28), progress=ease(age,-1,29);
  const x=w*anchor[0],y=h*anchor[1];
  return <AbsoluteFill>
    <svg width={w} height={h} style={pos(0,0)}>
      <g transform={`translate(${x},${y}) rotate(${-18+progress*23})`}>
        {[0,1].map(i=><ellipse key={i} rx={progress*(302+i*81)} ry={progress*(390+120*i)} fill="none" stroke={i?'#ff7051':paper}
          strokeWidth={i?3:9} opacity={Math.max(0,.94-2*k)}/>) }
        {Array.from({length:58},(_,i)=>{
          const a=random(i*41)*360, r=26+(140+random(i+57)*830)*progress;
          const length=(i%4===0?411:151)*random(i+115)*(1-k)**2;
          const width=3+random(i+10)*20;
          return <path key={i} transform={`rotate(${a})`} fill={i%3===1?'#ff3523':paper} opacity={Math.max(0,1-k*1.5)}
            d={`M${r},0 l${length*.35},${width*.5} L${r+length},0 l${-length*.65},${-width*.49}Z`}/>;
        })}
      </g>
    </svg>
    <AbsoluteFill style={{background:`radial-gradient(circle at ${x}px ${y}px,#fffef8,#ffce6e77 11%,transparent 51%)`,opacity:punch(age,4)}}/>
  </AbsoluteFill>;
};

export const Duel = (props: Shot) => {
  const {f} = props;
  if(f<48) return <FaceOff {...props}/>;
  if(f<cue.hit) return null;
  return <>
    {f<176?<Red {...props}/>:<Combo {...props}/>}
    <Impact {...props}/>
  </>;
};
