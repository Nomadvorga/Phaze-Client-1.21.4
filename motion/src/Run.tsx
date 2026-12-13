import {AbsoluteFill} from 'remotion';
import cue from '../timeline.json';
import {centered, Chevrons, ease, ink, mint, mono, paper, Plate, pop, pos, ramp, s, Shade, Shot, Word} from './design';

const keyboard: [string,number,number,number,number,number,number][] = [
  ['W',19,0,16,18,312,389], ['A',0,19,18,18,324,333], ['S',19,19,16,18,0,0], ['D',36,19,18,18,351,367],
  [' ',0,38,54,8,372,385],['LMB',0,47,26,16,337,347],['RMB',28,47,26,16,361,371],
];

const Keys = ({f,v,w,h}: Shot) => {
  const t = f-cue.keys;
  const launch = s(f,372,12);
  const tile = v?6.95:7.6;
  const size = tile*54;
  const x = v?w/2:427;
  const y = v?h*.253:527;
  const scale = (v?.86:1)+launch*1.43;
  return <AbsoluteFill style={{opacity:1-launch}}>
    <Shade to={v?'bottom':'right'} amount={.96}/>
    <div style={{...centered(x,y,`perspective(1700px) scale(${scale}) rotateY(${v?0:17-ease(t,0,37)*8}deg) rotateX(${(1-ease(t,0,31))*36}deg) rotateZ(${v?0:-5}deg)`),
      width:size,height:tile*63,filter:'drop-shadow(0 18px 42px #0010129c)'}}>
      {keyboard.map(([key,left,top,width,height,on,off],i)=>{
        const k=pop(t,i*1.7,16);
        const down=ease(f,on,4)*(1-ease(f,off,5));
        const power=down>.5;
        return <div key={key} style={{...pos(left*tile,top*tile),width:width*tile,height:height*tile,
          borderRadius:tile*1.54,background:power?mint:'#071620eb',color:power?ink:paper,
          border:`2px solid ${power?'#caffed':'#d6fffb77'}`,display:'grid',placeItems:'center',fontFamily:mono,fontSize:tile*(key.length>1?4.9:7.6),
          transform:`translateY(${(1-k)*160+down*6}px) scale(${k*(1-down*.07)})`,opacity:ramp(t,i*1.7,6),
          boxShadow:power?'0 0 28px #45ffbc88,inset 0 0 20px #fff6':'0 6px 0 #03111d,inset 0 3px 10px #d2fff011'}}>
          {key===' '?<div style={{height:6,width:'38%',background:'currentColor',borderRadius:2}}/>:key}
        </div>;
      })}
    </div>
    {v && <Shade to="top" amount={.64}/>}
    <Word x={v?134:114} y={v?1444:825} width={v?780:587} height={v?132:106} t={t-6} duration={12}>KEYSTROKES</Word>
  </AbsoluteFill>;
};

const Sprint = ({f,v,w,h,plate}: Shot) => {
  const t=f-cue.sprint;
  const slide=s(t,70,24);
  const y=v?292:189;
  const height=v?185:305;
  const words:[string,number,number,number][]=v?[['AUTO SPRINT',108,840,0]]:[['AUTO',91,625,0],['SPRINT',1153,673,4]];
  return <AbsoluteFill style={{opacity:1-slide}}>
    <Shade to="bottom" amount={.85}/>
    <div style={{transform:`translateX(${slide*740}px) rotate(-3deg)`,transformOrigin:'center'}}>
      {words.map(([word,x,width,delay])=>[1,0].map(i=><Word key={word+i} x={x+i*18} y={y+i*28} width={width} height={height} t={t-2*i-delay} duration={13} stagger={.74}
        outline={i*3} color={i?mint:paper} skew={-13} style={{opacity:i?.68:.98}}>{word}</Word>))}
      <Chevrons x={v?379:1485} y={y+height+61} size={v?112:97} t={t-4} count={4}/>
    </div>
    <Plate src={plate+'.png'}/>
    <div style={{...centered(v?w/2:417,v?h*.782:890,`skewX(-8deg) scale(${pop(t,5,13)})`),display:'flex',gap:19,alignItems:'center',
      padding:'15px 27px',background:'#05191fed',borderRadius:12,color:paper,fontFamily:mono,fontSize:v?36:31,whiteSpace:'nowrap'}}>
      <span style={{color:ink,background:mint,padding:'3px 16px',borderRadius:6}}>W</span> Sprinting (AutoSprint)
    </div>
  </AbsoluteFill>;
};

const Cape = ({f,v,plate}: Shot) => {
  const t=f-cue.cape;
  const entrance=ease(t,6,20);
  const exit=s(t,109,26);
  const y=v?1337:362;
  const x=v?121:1227;
  return <AbsoluteFill style={{opacity:1-exit}}>
    <Shade to={v?'top':'left'} amount={.96}/>
    <div style={{transform:`translateX(${(1-entrance)*312+exit*471}px) rotate(-3deg)`,transformOrigin:`${x}px ${y}px`,filter:v?'drop-shadow(0 7px 16px #001714cc)':'none'}}>
      {v?<Word x={x} y={y} width={814} height={176} t={t-7} reverse>WAVE CAPES</Word>:<>
        <Word x={x+22} y={y} width={493} height={159} t={t-8} reverse>WAVE</Word>
        <Word x={x} y={y+169} width={558} height={166} t={t-5} reverse color={mint}>CAPES</Word>
      </>}
      <svg width={559} height={94} style={pos(v?241:x-14,y+(v?193:353))}>
        {[0,1,2].map(i=><path key={i} d={Array.from({length:114},(_,k)=>{
          const x=k*5;
          const wave=Math.sin(.025*x-t*.155+i*.5)*18;
          return `${k?'L':'M'} ${x} ${48+wave+(i-1)*12}`;
        }).join(' ')} fill="none" stroke={i?mint:paper} opacity={1-i*.2} strokeWidth={5-i} pathLength={1} strokeDasharray={1} strokeDashoffset={1-ease(t,13+i*4,35)}/>) }
      </svg>
    </div>
    {!v && <Plate src={plate+'.png'}/>}
  </AbsoluteFill>;
};

export const Run = (props: Shot) => props.f<cue.sprint?<Keys {...props}/>:props.f<cue.cape?<Sprint {...props}/>:<Cape {...props}/>;
