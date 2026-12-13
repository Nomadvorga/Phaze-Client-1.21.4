import {interpolateColors} from 'remotion';
import {at, butter, ink, mint, paper, range} from './art';

// Skin coordinates are in pixels. The hip is (0, 0), with 12 pixels above and below it.
type PlayerProps={x:number;y:number;size:number;f:number;flip?:boolean;rival?:boolean;
  lean?:number;look?:number;arm?:number;backArm?:number;leg?:number;backLeg?:number;
  hit?:number;cape?:number;mark?:string;opacity?:number;ghost?:string};
type Skin={main:string;bright:string;shade:string;dark:string;hair:string;hair2:string;
  skin:string;skin2:string;shoe:string;eye:string;white:string;trim:string;black:string;outline:string};

const mintHood:Skin={main:'#3feaab',bright:'#a5ffce',shade:'#00b785',dark:'#087866',hair:'#3c2636',hair2:'#653848',
  skin:'#f7ae79',skin2:'#cb7158',shoe:'#0e6d59',eye:'#09ab86',white:paper,trim:butter,black:'#28354a',outline:ink};
const grape:Skin={main:'#aa88ff',bright:'#e0cdff',shade:'#7b51d2',dark:'#462d90',hair:'#311e58',hair2:'#593175',
  skin:'#bc7159',skin2:'#8a4552',shoe:'#6e42bc',eye:'#ffb42e',white:paper,trim:'#ffa55a',black:'#332840',outline:ink};
const red:Skin={main:'#ff142a',bright:'#ff4335',shade:'#eb071a',dark:'#bb0013',hair:'#de0016',hair2:'#f3000c',
  skin:'#ff231a',skin2:'#ef0214',shoe:'#d60000',eye:'#bf001a',white:'#ff5245',trim:'#ff4434',black:'#c4081b',outline:'#720222'};

function dye(p:Skin,amount:number,solid?:string):Skin{
  if (!solid && amount===0) return p;
  return Object.fromEntries((Object.keys(p) as (keyof Skin)[]).map(k=>[k,solid??interpolateColors(amount,[0,.85,1],[p[k],red[k],k==='outline'?'#880419':'#ff0000'])])) as Skin;
}

const Head=({p,rival,blink}:{p:Skin;rival:boolean;blink:boolean})=><g stroke="none">
  <path d="M-5.27 -7.89L-2.88 -8.91H5.23V-.64L2.9 .33H-5.27Z" fill={p.dark} stroke={p.outline} strokeWidth={.42}/>
  <path d="M-5.27 -7.89L-2.88 -8.91H5.23L2.8 -7.89Z" fill={p.bright}/>
  <rect x={-2.99} y={-7.94} width={8.1} height={7.94} fill={p.main}/>
  <path d="M-5.13 -7.72H-2.9V.11H-4V-1H-5.13Z" fill={p.shade}/>
  <path d="M-4.98 -6.8H-4V-5.6H-5ZM-4 -2.8H-3V-1.8H-4Z" fill={p.dark}/>
  <path d="M-2.92 -4H-2V-6H4.94V-.26H-1V-1H-2.92Z" fill={p.skin}/>
  <path d="M-2 -4H-1V-2H0V-1H2V-.2H-1V-1H-2ZM2.09 -2.27H3.06V-1.6H2.09Z" fill={p.skin2}/>
  <path d="M-3 -7.26H5.1V-6H4.2V-5H3.14V-5.94H2.12V-4.97H.99V-4.05H0V-5.03H-1V-3H-2V-1.98H-3Z" fill={p.hair}/>
  <path d="M-1.96 -7H1V-6H-1V-5H-1.96ZM2.89 -7H4.92V-6.25H2.89Z" fill={p.hair2}/>
  <path d="M-3.07 -7.91H5.12V-6.92H-2V-5.96H-3.07Z" fill={p.main}/>
  <path d="M-3 -7.9H-.95V-7.18H-3ZM3.96 -7.9H5.04V-7.12H3.96Z" fill={p.bright}/>
  <path d="M-5.24 -7.89L-2.88 -8.91H5.23V-.64L2.9 .33H-5.24Z" fill="none" stroke={p.outline} strokeWidth={.4}/>
  <g transform={`translate(0 -3.62) scale(1 ${blink?.16:1})`}>
    <path d="M-.86 0H.98V1H-.86ZM3.06 0H4.94V1H3.06Z" fill={p.white}/>
    <path d="M.03 -.08H1.06V1.01H.03ZM4 -.08H5V1H4Z" fill={p.outline}/>
    <path d="M.03 .6H1.06V1H.03ZM4 .6H5V1H4Z" fill={p.eye}/>
  </g>
  <path d="M-.93 -4.35H1.04V-3.91H-.93ZM3.03 -4.45H4.98V-4H3.03Z" fill={p.hair}/>
  {rival?<>
    <path d="M-4 -7H-3V-8H-1V-9H2V-8H5.72V-7H-.95V-6H-3V-1H-4Z" fill={p.main} stroke={p.outline} strokeWidth={.3}/>
    <path d="M-1.04 -8.35H2V-7.55H-1.04Z" fill={p.bright}/>
    <path d="M-3.95 -3.7H-2.32V-1.97H-3.95Z" fill={p.trim} stroke={p.outline} strokeWidth={.24}/>
  </>:<>
    <path d="M-4 -5V-7.94H-3.04V-5.03Z" fill={p.outline}/>
    <path d="M-5.18 -5.06H-2.37V-1.96H-5.18Z" fill={p.black} stroke={p.outline} strokeWidth={.27}/>
    <path d="M-4.82 -4.61H-2.93V-2.46H-4.82Z" fill={p.trim}/>
    <path d="M-4.35 -4.16H-3.27V-2.95H-4.35Z" fill={p.white}/>
  </>}
</g>;

const Limb=({p,foot=false,back=false}:{p:Skin;foot?:boolean;back?:boolean})=><g>
  <rect x={-2} y={foot?0:-1.64} width={4} height={12} stroke={p.outline} strokeWidth={.39} fill={foot?p.black:back?p.shade:p.main}/>
  <g transform={`translate(0 ${foot?0:-1.64})`}>
    {foot?<>
      <path d="M-1.85 0H-.43V8H-1.85ZM-.44 1.5H.5V4H-.44ZM-.47 7H1V8.5H-.47Z" fill={p.outline}/>
      <path d="M-1.83 2.4H-.86V5.28H-1.83ZM-.8 2.4H.17V3.44H-.8Z" fill={p.dark}/>
      <path d="M.68 4.47H1.79V6.14H.68Z" fill={p.shade}/>
      <path d="M-2 8.52H1.97V9.96H2.37V12H-2Z" fill={back?p.shade:p.white} stroke={p.outline} strokeWidth={.33}/>
      <path d="M-1.81 9.6H.29V10.41H1.86V11.2H-1.81Z" fill={p.shoe}/>
      <rect x={-.82} y={8.82} width={1.86} height={.63} fill={p.main}/>
    </>:<>
      <path d="M-1.83 .16H-.69V6H.24V8.97H-1.83Z" fill={back?p.dark:p.shade}/>
      <path d="M-1.24 .25H1.78V1.22H.74V2.15H-.21V1.21H-1.24Z" fill={p.bright}/>
      <path d="M-1.82 3.66H1.82V4.65H-1.82ZM-1.82 5.27H1.82V5.93H-1.82Z" fill={p.white}/>
      <path d="M-1.82 7.02H-.77V8.07H-1.82Z" fill={p.dark}/>
      <path d="M-1.81 9H1.8V11.79H-1.81Z" fill={p.skin}/>
      <path d="M-1.81 9H-.72V10.81H.18V11.79H-1.81Z" fill={p.skin2}/>
      <path d="M-1.83 8.27H1.83V9.19H-1.83Z" fill={p.black}/>
      <path d="M-.88 8.27H.34V9.19H-.88Z" fill={p.trim}/>
    </>}
  </g>
</g>;

// Draw the travelling wave in strips so the hem, border and printed mark bend together.
const Cape=({f,extension,mark}:{f:number;extension:number;mark:string})=>{
  const count=32;
  const rise=(t:number)=>t*(3.4*Math.sin(t*6.8-f*.136)+2.15*Math.cos(t*3.1+1.1-f*.052));
  const top=(t:number)=>-11.4+rise(t)+t*3.1;
  const bottom=(t:number)=>top(t)+5.3+t*4.3;
  const x=(t:number)=>-3-t*extension*23;
  const edge=(t:number)=>x(t);
  const shape=range(count+1).map(i=>`${i?'L':'M'}${edge(i/count)} ${top(i/count)}`).join('')+
    range(count+1).map(i=>`L${x(1-i/count)} ${bottom(1-i/count)}`).join('')+'Z';
  if(extension<.02)return null;
  return <g>
    <path d={shape} fill={ink} stroke={paper} strokeWidth={.78}/>
    <path d={shape} fill={ink} stroke={ink} strokeWidth={.38}/>
    {range(count).map(i=>{
      const t=i/count, next=(i+1)/count;
      const y=top(t),dx=x(t)-x(next),dy=top(next)-y,dh=bottom(t)-y;
      const left=(1-next)*23;
      return <g key={i} transform={`matrix(${dx} ${-dy} 0 ${dh/10} ${x(next)} ${top(next)})`}>
        <rect width={1.05} height={10} fill={i<3?'#1f4d4e':i>28?'#144249':ink}/>
        <path d="M0 .49H1.03V1.08H0ZM0 8.79H1.03V9.42H0Z" fill={mint}/>
        {(i===30||i===28)&&<rect width={.65} height={10} fill={mint}/>}
        {left>2&&left<16&&<svg x={0} y={0} width={1.02} height={10} viewBox={`${left} 0 ${23/count} 10`} preserveAspectRatio="none" overflow="hidden">
          <image href={mark} x={5.82} y={1.34} width={7.4} height={7.4}/>
        </svg>}
      </g>;
    })}
  </g>;
};

export const Player=({x,y,size,flip=false,rival=false,f,lean=0,look=0,arm=9,backArm=-8,leg=4,backLeg=-4,hit=0,cape=0,mark='',opacity=1,ghost}:PlayerProps)=>{
  const p=dye(rival?grape:mintHood,hit,ghost);
  const blink=(Math.floor(f)+(rival?24:0))%123<4;
  return <g transform={`translate(${x} ${y}) scale(${(flip?-1:1)*size} ${size})`} opacity={opacity}>
    <g transform={`rotate(${lean})`}>
      {cape>0&&<Cape f={f} extension={cape} mark={mark}/>}
      <g transform={at(3.52,-10.28,backArm)}><Limb p={p} back/></g>
    </g>
    <g transform={at(1.73,-.09,backLeg)}><Limb p={p} foot back/></g>
    <g transform={at(-1.7,-.09,leg)}><Limb p={p} foot/></g>
    <g transform={`rotate(${lean})`}>
      <path d="M-3.98 -12H3.88V.1H-3.98Z" fill={p.main} stroke={p.outline} strokeWidth={.44}/>
      <path d="M-3.78 -11.88H-1.9V-7H-1V-3H-2V-1H-3.78Z" fill={p.shade}/>
      <path d="M-3.9 -11.81H3.87V-10H3.09V-9.05H.3V-10.06H-3.9Z" fill={p.dark}/>
      <path d="M-.86 -10H.04V-6.91H-.86ZM2.74 -10H3.49V-7.9H2.74Z" fill={p.white}/>
      <path d="M-.94 -4.07H3.13V-2.01H-1.95V-3.13H-.94ZM-3.77 -1.19H3.67V-.07H-3.77Z" fill={p.shade}/>
      <path d="M.41 -7.06H2.73V-5.61H1.24V-4.85H.41Z" fill={p.outline}/>
      <rect x={1.24} y={-6.58} width={.83} height={.46} fill={p.white}/>
      <g transform={at(-3.56,-10.25,arm)}><Limb p={p}/></g>
      <g transform={at(.37,-12.05,look)}><Head p={p} rival={rival} blink={blink}/></g>
    </g>
  </g>;
};
