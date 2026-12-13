import {useEffect,useState} from 'react';
import {AbsoluteFill,Composition,Html5Audio,Img,registerRoot,staticFile,useCurrentFrame,useVideoConfig} from 'remotion';
import {at,bounce,burstPath,butter,display,ease,ink,loadArt,mint,paper,Patterns,range,RayFan,Sheet,Signature,smooth,Spark,Ticket,Type,unit,View,violet} from './art';
import {Clash,Cover} from './Clash';
import {Track} from './Track';
import {Valley} from './Valley';
import {Player} from './Player';
import cue from './timing.json';

const Finale=({f,w,h,v,mark}:View)=>{
  const t=f-cue.logo;
  const logoY=v?453:197, center=v?869:503;
  const right=1-ease(t,16,39);
  const size=v?12:15.8;
  return <>
    <Sheet color={mint}/>
    <RayFan x={w/2} y={center} t={t} color={paper} opacity={.25}/>
    <g transform={at(w/2,logoY,-13+16*ease(t,1,26)+4*Math.sin(t*.09),bounce(t,0,24)*(v?1.37:1))}>
      <path d={burstPath(16,131,172)} fill={ink} stroke={paper} strokeWidth={7}/>
      <image href={mark} x={-83} y={-89} width={166} height={178}/>
      <Spark x={-154} y={-67} r={48} color={butter}/><Spark x={134} y={92} r={41} color={violet}/>
    </g>
    <g transform={at(w/2,center,-5)}>
      <Type x={0} y={-47} width={v?840:1034} height={v?175:186} t={t-10} fill={paper} slant={-6} shadow={17} outline={11}>PHAZE</Type>
      <Type x={-4} y={116} width={v?547:576} height={v?95:101} t={t-16} fill={butter} slant={-6} shadow={13} outline={9}>CLIENT</Type>
    </g>
    {[false,true].map((flip,i)=><g key={i} transform={at((flip?w:0)+(flip?-1:1)*((v?121:247)-485*right),v?1416:808)}>
      <Player x={0} y={Math.sin(t*.1)*11} f={f+25*i} flip={flip} rival={flip} size={size} lean={-6} look={5}
        leg={7} backLeg={-7} arm={10} backArm={-135+21*Math.sin(t*.176+i)}/>
    </g>)}
    <g transform={at(w/2,v?1171:771,0,bounce(t,30,15))}>
      <text fontFamily={display} textAnchor="middle" y={0} fill={ink} fontSize={v?38:42} letterSpacing={-2}>For Minecraft Java on Fabric</text>
    </g>
    <Ticket x={w/2} y={v?1536:904} w={v?863:901} h={v?118:106} color={ink} t={t-43}>
      <path transform={at(v?-371:-395,0)} d="M-7 -25H7V2H23L0 22L-23 2H-7ZM-23 26H23V32H-23Z" fill={mint}/>
      <text x={40} y={15} fontSize={v?43:46} fill={paper} fontFamily={display} textAnchor="middle" letterSpacing={-1.6}>modrinth.com/mod/phazeclient</text>
    </Ticket>
    <rect y={h-55} width={w} height={55} fill="url(#squares)"/>
  </>;
};

const Wipe=({f,w,h}:View)=>{
  const transition=[cue.faceoff,cue.keys,cue.sprint,cue.cape,cue.sky,cue.waypoint,cue.logo].find(frame=>Math.abs(f-frame)<12);
  if (!transition)return null;
  const t=f-transition;
  if (transition===cue.logo||transition===cue.keys) {
    const k=t<=0?smooth(t,-11,11):1-smooth(t,0,10);
    return <g transform={at(w/2,h/2,t*3,1.35*k)}>
      <path d={burstPath(15,922,1466)} fill={ink} stroke={paper} strokeWidth={33}/>
      <path d={burstPath(15,834,1312)} fill={transition===cue.logo?mint:butter}/>
      <path d={burstPath(15,649,1084)} fill="url(#dots)" opacity={.23}/>
    </g>;
  }
  return <g>{range(15).map(i=>{
    const d=Math.abs(i-7)*.54;
    const rise=unit(t,-10+d,12),fall=unit(t,-2+d,10);
    const y=Math.floor(i*h/15);
    return <g key={i}>
      <rect x={w*fall} y={y} width={Math.max(0,w*(rise-fall))} height={Math.ceil(h/15)+1} fill={i%2===0?ink:paper}/>
      <rect x={w*fall} y={y} width={Math.max(0,w*(rise-fall)-43)} height={Math.ceil(h/15)+1} fill={transition===cue.cape?butter:mint}/>
    </g>;
  })}</g>;
};

let resources:Promise<string>|undefined;
const Film=()=>{
  const f=useCurrentFrame();
  const {width:w,height:h}=useVideoConfig();
  const [mark,setMark]=useState('');
  useEffect(()=>{
    resources??=loadArt(staticFile);
    resources.then(setMark);
  },[]);
  const p={w,h,f,mark,v:h>w};
  const Scene=f<cue.faceoff?Cover:f<cue.keys?Clash:f<cue.sky?Track:f<cue.logo?Valley:Finale;
  return <AbsoluteFill style={{background:ink}}>
    <Html5Audio src={staticFile('mix.wav')}/>
    <svg width={w} height={h} viewBox={`0 0 ${w} ${h}`}>
      <Patterns/>
      <Scene {...p}/>
      {f>=cue.faceoff&&f<cue.logo&&<Signature {...p}/>}
      <Wipe {...p}/>
    </svg>
    <Img src={staticFile('paper.png')} style={{position:'absolute',width:'106%',height:'106%',opacity:.108,mixBlendMode:'soft-light',top:'-3%',left:'-3%',transform:`translate(${Math.floor(f/5)%3*10}px,0)`}}/>
  </AbsoluteFill>;
};

const Compositions=()=><>
  <Composition id="Phaze-2D-Wide" component={Film} fps={cue.fps} durationInFrames={cue.end} width={1920} height={1080}/>
  <Composition id="Phaze-2D-Vertical" component={Film} fps={cue.fps} durationInFrames={cue.end} width={1080} height={1920}/>
</>;
registerRoot(Compositions);
