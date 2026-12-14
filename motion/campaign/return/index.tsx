import {AbsoluteFill,Composition,Html5Audio,Img,random,registerRoot,staticFile,useCurrentFrame} from 'remotion';
import {at,bounce,ease,loadArt,mix,mod,range,smooth,Spark,Type,unit} from '../../src/print/art';
import {Player} from '../../src/print/Player';

if(typeof document!=='undefined') void loadArt(staticFile);
const plum='#251733',apricot='#ff975e',cream='#fff2cb',ice='#65ffe0';
const gem=<g strokeLinejoin="bevel">
  <path d="M-35 -41H35L57 -11L0 55L-57 -11Z" fill="#10bba9" stroke={plum} strokeWidth="10"/>
  <path d="M-35 -41H35L57 -11H-57Z" fill={ice}/><path d="M-26 -11L0 55L26 -11Z" fill="#48eacb"/>
  <path d="M-35 -41L-26 -11L0 -41ZM-57 -11H-26L0 55Z" fill="#baffee"/><path d="M0 -41L26 -11H-26Z" fill="white"/>
</g>;

function Canyon({f,drop,run}:{f:number;drop:number;run:number}){
  return <>
    <defs>
      <linearGradient id="dusk" x2="0" y2="1"><stop stopColor="#672b61"/><stop offset=".38" stopColor="#fa6e61"/><stop offset=".72" stopColor="#ffbf60"/></linearGradient>
      <g id="mesa"><path d="M0 0H44V-82H65V-257H87V-288H191V-251H227V-82H263V0H320V1700H0Z"/><path d="M66 -254H111V-120H91V-56H46V-81H66ZM170 -260H192V-176H170Z" fill={apricot} opacity=".29"/></g>
      <pattern id="stone" width="380" height="310" patternUnits="userSpaceOnUse"><rect width="380" height="310" fill="#46203e"/><path d="M0 0H380V47H0ZM0 97H380V206H0Z" fill="#351a38"/><path d="M0 63H139V83H0ZM170 145H231V176H170ZM280 229H380V257H280Z" fill="#662642"/></pattern>
    </defs>
    <rect width="1080" height="1920" fill="url(#dusk)"/>
    <circle cx={813-run*.035} cy={873-drop*.14} r="217" fill="#ffdf88"/>
    {range(32).map(i=><rect key={i} x={mod(random(i)*1100-f*.25,1100)} y={random(i+8)*700} width="5" height="5" fill={cream} opacity={.55+.42*Math.sin(i+f*.073)}/>)}
    {[0,1].map(n=><g key={n} fill={n?'#a34452':'#da5852'} transform={at(0,1180+n*201-drop*(.25+n*.15))}>
      {range(7).map(i=><use key={i} href="#mesa" transform={`translate(${mod(i*312-run*(.22+n*.23)+n*180,2184)-348} ${random(i+n)*120}) scale(1 ${.56+random(i+4)*1.24})`}/>)}</g>)}
    {range(26).map(i=><rect key={i} transform={at(mod(i*87-2*f-run*.6,1112),mod(155*i-f*1.8-drop,1910),45)} width={6+i%7} height={6+i%7} fill={cream} opacity={.62}/>)}
  </>;
}
const Rock=({x,y,width}:{x:number;y:number;width:number})=><g transform={at(x,y)}>
  <rect width={width} height="1900" fill="url(#stone)"/>
  <rect width={width} height="106" fill="#b84546"/><rect width={width} height="52" fill={apricot}/><rect width={width} height="16" fill={cream}/>
  {range(Math.floor(width/120)).map(i=><path key={i} transform={at(i*120,28)} d="M0 0H40V40H74V61H0Z" fill="#df5c44"/>)}</g>;

function Story(){
  const f=useCurrentFrame(),fall=unit(f,42,63)**2,drop=fall*1170;
  const back=f>=300,pace=unit(f,300,192),run=pace*2080;
  const tilt=Math.sin(f*Math.PI/10),boom=f-105,step=back?1-smooth(f,464,22):1;
  const x=back?310+220*pace:123+Math.min(f,42)*10+fall*86;
  const y=(back?1410:1210+fall*200)-202-19*Math.abs(tilt)*step-136*Math.sin(Math.PI*unit(f,485,57));
  const head=(a:string,b:string,on:number,color=ice)=><g transform={at(540,399,-4)}>
    <Type x={0} y={-86} width={Math.min(900,a.length*119)} height={137} t={f-on+5} fill={cream} shadow={12} outline={7} line={plum}>{a}</Type>
    <Type x={0} y={78} width={Math.min(908,b.length*125)} height={147} t={f-on-3} fill={color} shadow={12} outline={7} line={plum}>{b}</Type>
  </g>;
  return <AbsoluteFill style={{background:plum}}>
    <Html5Audio src={staticFile('return.wav')}/>
    <svg viewBox="0 0 1080 1920">
      <Canyon f={f} drop={drop} run={run}/>
      <g transform={at(0,boom<0?0:Math.sin(boom*1.8)*40*Math.exp(-boom*.13))}>
        {!back&&<Rock x={-62} y={1210-drop} width={480}/>}
        <Rock x={-mod(run,380)} y={2580-drop} width={1500}/>
        {back&&range(7).map(i=><g key={i} transform={at(i*433+264-run,1410,0,.64+random(i)*.91)} fill="#632046"><path d="M-29 0V-86H-86V-173H-57V-120H-29V-231H29V-157H56V-199H86V-123H29V0Z"/><path d="M-29 -231H-16V-15H-29ZM-86 -173H-75V-100H-86Z" fill="#fe795b"/></g>)}
        {(f<105||back)&&<Player f={f} x={x} y={y} size={17} lean={step*10} look={fall&&!back?19:-5} arm={!back&&f>42?126:tilt*52*step} backArm={!back&&f>42?-139:-tilt*52*step-115*(1-step)} leg={tilt*52*step} backLeg={-tilt*52*step}/>}
        {boom>=0&&range(4).map(i=>{
          const u=unit(boom,0,44+i*3),k=smooth(f,467+i*12,12);
          const dx=mix(615,262+i*182,ease(u,0,1))+(back?2080-run:0);
          return <g key={i} transform={at(mix(dx,x,k),mix(1150+u*157-410*Math.sin(u*Math.PI)+15*Math.sin(i+f*.12),y-150,k),360*u+i*9-16,1-k)}>{gem}<Spark x={-41} y={-45} r={18+11*Math.sin(f*.15+i)} line={cream}/></g>;
        })}
        {boom>=0&&boom<42&&range(40).map(i=>{
          const u=ease(boom,0,42);return <rect key={i} transform={at(615+u*491*Math.cos(i*4),1195+u*437*Math.sin(i*4),i+boom*5,1-u)} width="69" height="69" fill={i%2?cream:ice}/>;
        })}
      </g>
      {f<105?head('ONE BAD','STEP.',0,apricot):f<178?head('MY','DIAMONDS!',105):f<300?head('PHAZE SAVES','THE SPOT.',180):f<480?head('FOLLOW THE','NUMBERS.',301):head('GOT THEM','BACK!',480)}
      {f>=180&&f<480&&<g transform={at(540,765-60*smooth(f,301,29),0,bounce(f,179,17))}>
        <rect x="-442" y="-93" width="884" height="182" rx="22" fill={plum} stroke={cream} strokeWidth="5"/>
        <Type x={0} y={-45} width={411} height={32} pixelated fill={cream}>SAVED IN CHAT</Type>
        <Type x={0} y={28} width={780} height={49} pixelated fill="#ff887b">[Death] 128 64 -72</Type>
      </g>}
      {back&&f<480&&<Type x={540} y={1550} height={48} width={546} fill={f>=450?ice:cream} pixelated>{`${Math.round(52+76*unit(f,300,150))} 64 -72`}</Type>}
      {f>=480&&range(12).map(i=><Spark key={i} x={540+404*Math.cos(i*2.4)} y={1056+373*Math.sin(i*2.4)} r={bounce(f,481+i*2,16)*(38+15*Math.sin(f*.12+i))} color={i%2?cream:ice} line={plum}/>)}
      {f>=552&&<g transform={at(540,960,0,ease(f,552,24))}><path d="M0 -1480L1480 0L0 1480L-1480 0Z" fill={ice}/><path d="M0 -1360L1360 0L0 1360L-1360 0Z" fill={plum}/></g>}
      {f>=570&&<>
        {range(8).map(i=><g key={i} transform={at(540+490*Math.cos(i*.785+f*.007),856+831*Math.sin(i*.785+f*.007),f*.7+i*60,.62)} opacity={1-smooth(Math.abs(Math.sin(i*.785+f*.007)),.49,.57)*smooth(Math.sin(i*.785+f*.007),0,.4)*(1-smooth(Math.sin(i*.785+f*.007),.78,.9))}>{gem}</g>)}
        <Type x={540} y={836} width={804} height={185} fill={cream} t={f-576}>PHAZE</Type>
        <Type x={540} y={1011} width={610} height={116} fill={ice} t={f-585}>CLIENT</Type>
        <Type x={540} y={1190} width={649} height={53} pixelated fill={cream} t={f-596}>DEATH COORDS</Type>
        <g transform={at(540,1389,0,bounce(f,607,17))}><rect x={-361} y={-67} width="722" height="134" rx="67" fill={ice}/><Type x={0} y={0} width={590} height={44} fill={plum}>Get it on Modrinth</Type></g>
      </>}
    </svg>
    <Img src={staticFile('mark.png')} style={{position:'absolute',left:f<570?72:406,top:f<570?94:371,width:f<570?78:268,transform:`rotate(-7deg) scale(${f<570?1:bounce(f,569,18)})`}}/>
  </AbsoluteFill>;
}
registerRoot(()=><Composition id="Return" component={Story} durationInFrames={720} fps={60} width={1080} height={1920}/>);
