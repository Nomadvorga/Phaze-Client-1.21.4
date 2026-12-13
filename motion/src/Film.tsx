import {AbsoluteFill, Composition, Html5Audio, Sequence, staticFile, useCurrentFrame, useVideoConfig} from 'remotion';
import cue from '../timeline.json';
import wideAnchors from '../public/wide/anchors.json';
import verticalAnchors from '../public/vertical/anchors.json';
import {Brand, centered, ease, ink, mint, mono, paper, Plate, pos, punch, ramp, s, Shot, Word} from './design';
import {Duel} from './Duel';
import {Run} from './Run';
import {Flight} from './Flight';

const EndCard = ({f,v,w}: Shot) => {
  const t = f-cue.logo;
  const enter=ease(t,51,18);
  const y=v?1038:577;
  const width=v?841:1042;
  const height=v?155:174;
  const cta = ease(t,59,18);
  const size=v?40:35;
  return <AbsoluteFill>
    <Word x={(w-width)/2} y={y} width={width} height={height} t={t-40} duration={16} stagger={1.24}>PHAZE CLIENT</Word>
    <div style={{...centered(w/2,y+height+(v?73:63),`translateY(${(1-enter)*56}px)`),opacity:enter,
      color:'#d2f4e9',fontSize:v?38:36,letterSpacing:-1,whiteSpace:'nowrap'}}>For Minecraft Java on Fabric</div>
    <div style={{...centered(w/2,y+height+(v?209:178),`translateY(${(1-cta)*57}px) scale(${.92+.08*cta})`),opacity:cta,
      borderRadius:18,background:mint,display:'flex',gap:21,alignItems:'center',whiteSpace:'nowrap',overflow:'hidden',padding:'18px 34px',
      fontFamily:mono,color:ink,fontSize:size,letterSpacing:-1,boxShadow:'0 8px 42px #00ff9924'}}>
      <svg viewBox="0 0 32 32" width={size} height={size} stroke={ink} strokeWidth={3.5} strokeLinecap="round" strokeLinejoin="round" fill="none">
        <path d="M16 3 V21 M8 14 L16 22 L24 14 M4 22 V28 H28 V22"/>
      </svg>
      modrinth.com/mod/phazeclient
      <div style={{...pos(`${-37+151*ramp(t,87,39)}%`,0),background:'linear-gradient(90deg,transparent,#ffffff9a,transparent)',height:'100%',width:'29%',transform:'skewX(-21deg)'}}/>
    </div>
    <AbsoluteFill style={{backgroundColor:'#020608',opacity:s(t,cue.end-cue.logo-14,14)}}/>
  </AbsoluteFill>;
};

const Transitions = ({f,w,h}: Shot) => {
  const cut=[cue.keys,cue.sprint,cue.cape,cue.sky,cue.waypoint,cue.logo].find(k=>Math.abs(f-k)<12);
  if(cut===undefined) return null;
  const t=f-cut;
  if(cut===cue.waypoint || cut===cue.sprint) return <AbsoluteFill style={{background:`radial-gradient(ellipse at center, transparent 24%, ${mint}b8)`,opacity:punch(t,5)}}/>;
  if(cut===cue.logo || cut===cue.sky) {
    const strength=t<0 ? ramp(t,-9,9)**3 : punch(t,3.5);
    return <AbsoluteFill style={{background:`radial-gradient(ellipse, ${paper}, ${mint})`,opacity:strength}}/>;
  }
  return <AbsoluteFill style={{transform:'skewX(-16deg) scale(1.5)'}}>
    {Array.from({length:7},(_,i)=>{
      const k=s(t,-9+i*.69,12);
      return <div key={i} style={{...pos(w*(2.2*k-1.1),h*i/7),width:w*1.07,height:h/7+1,
        background:[ink,mint,'#d9fff1',mint,ink,mint,ink][i],opacity:i%2?.89:.97}}/>;
    })}
  </AbsoluteFill>;
};

const Film = () => {
  const f=useCurrentFrame();
  const {width:w,height:h}=useVideoConfig();
  const v=h>w;
  const anchors:Record<string,number[]>=v?verticalAnchors:wideAnchors;
  const shot:Shot={f,w,h,v,anchor:anchors[f],plate:`${v?'vertical':'wide'}/${String(f).padStart(4,'0')}`};
  return <AbsoluteFill style={{overflow:'hidden',background:ink,color:paper,fontFamily:'Inter'}}>
    <Html5Audio src={staticFile('mix.wav')}/>
    <Plate src={shot.plate+'.jpg'}/>
    <Sequence name="Hit Color + Combo Counter" durationInFrames={cue.keys}><Duel {...shot}/></Sequence>
    <Sequence name="Keystrokes / Auto Sprint / Wave Capes" from={cue.keys} durationInFrames={cue.sky-cue.keys}><Run {...shot}/></Sequence>
    <Sequence name="Sky Customizer / Waypoints" from={cue.sky} durationInFrames={cue.logo-cue.sky}><Flight {...shot}/></Sequence>
    <Sequence name="Phaze Client" from={cue.logo}><EndCard {...shot}/></Sequence>
    {f>=48 && f<cue.logo && <Brand {...shot}/>}
    <Transitions {...shot}/>
  </AbsoluteFill>;
};

export const Compositions = () => <>
  <Composition id="Phaze-Wide" component={Film} width={1920} height={1080} fps={cue.fps} durationInFrames={cue.end}/>
  <Composition id="Phaze-Vertical" component={Film} width={1080} height={1920} fps={cue.fps} durationInFrames={cue.end}/>
</>;
