import {ReactNode} from 'react';
import {cancelRender, continueRender, delayRender, random} from 'remotion';

export const ink='#131b26', paper='#fff9e9', mint='#43f6ac', dark='#00694f',
  butter='#ffde51', violet='#bc9dff', peach='#ff9f71', rose='#ff6159';
export const display='Archivo', pixel='Silkscreen';
export type View={f:number;w:number;h:number;v:boolean;mark:string};

export const unit=(t:number,delay=0,duration=1)=>Math.max(0,Math.min(1,(t-delay)/duration));
export const ease=(t:number,delay=0,duration=14)=>1-(1-unit(t,delay,duration))**4;
export const smooth=(t:number,delay=0,duration=12)=>{
  const u=unit(t,delay,duration);
  return u*u*(3-2*u);
};
export const bounce=(t:number,start=0,duration=15)=>{
  const r=unit(t,start,duration)-1;
  return 1+2.72*r**3+1.72*r**2;
};
export const mix=(a:number,b:number,k:number)=>a+(b-a)*k;
export const mod=(a:number,n:number)=>((a%n)+n)%n;
export const range=(count:number)=>Array.from({length:count},(_,i)=>i);
export const at=(x:number,y:number,r=0,z=1)=>`translate(${x} ${y}) rotate(${r}) scale(${z})`;

// Embed the logo in SVG so it can be clipped into the fabric and the moving stickers.
export const loadArt=async (url:(file:string)=>string)=>{
  const id=delayRender('Print assets');
  try {
    const fonts=[[display,'archivo-black'],[pixel,'silkscreen']];
    await Promise.all(fonts.map(async ([name,path])=>{
      const face=await new FontFace(name,`url("${url(path+'.woff2')}")`).load();
      document.fonts.add(face);
    }));
    const response=await fetch(url('mark.png'));
    if(!response.ok) throw new Error('Missing Phaze logo. Run npm run prepare-2d.');
    const bytes=new Uint8Array(await response.arrayBuffer());
    return 'data:image/png;base64,'+btoa(String.fromCharCode(...bytes));
  } catch(error){
    cancelRender(error as Error);
    return '';
  } finally {continueRender(id);}
};

export const Patterns=()=> <defs>
  {[[ink,'dots'],[paper,'lightdots']].map(([color,id])=>
    <pattern key={id} id={id} width="18" height="18" patternUnits="userSpaceOnUse" patternTransform="rotate(28)">
      <circle cx={9} cy={9} r={3.6} fill={color}/>
    </pattern>)}
  <pattern id="squares" width="80" height="80" patternUnits="userSpaceOnUse">
    <path fill={ink} d="M0 0H40V40H0ZM40 40H80V80H40Z"/>
  </pattern>
  <linearGradient id="dotFade" x1="0" x2="1" y1="0" y2="1">
    <stop offset="0" stopColor="white"/><stop offset=".36" stopColor="black"/>
    <stop offset=".69" stopColor="black"/><stop offset="1" stopColor="white"/>
  </linearGradient>
  <mask id="fade"><rect width="100%" height="100%" fill="url(#dotFade)"/></mask>
</defs>;

export const Sheet=({color,night=false}:{color:string;night?:boolean})=><>
  <rect width="100%" height="100%" fill={color}/>
  <rect width="100%" height="100%" fill={`url(#${night?'lightdots':'dots'})`} opacity={night?.27:.25} mask="url(#fade)"/>
</>;

export const Spark=({x,y,r,color=paper,angle=0,line=ink}:{x:number;y:number;r:number;color?:string;angle?:number;line?:string})=><g transform={at(x,y,angle,r/50)}>
  <path d="M0 -58Q4 -9 44 0Q6 4 0 58Q-4 8 -44 0Q-5 -4 0 -58Z" strokeLinejoin="round" fill={color} stroke={line} strokeWidth={4}/>
</g>;

export const burstPath=(n:number,r1:number,r2:number)=>range(n*2).map(i=>{
  const theta=i*Math.PI/n;
  const r=i%2?r1:r2*(.89+.24*random(i+8));
  return `${i?'L':'M'}${Math.cos(theta)*r} ${Math.sin(theta)*r}`;
}).join('')+'Z';

export const RayFan=({x,y,t,color=paper,opacity=.27}:{x:number;y:number;t:number;color?:string;opacity?:number})=><g transform={at(x,y,t*.153)} fill={color} opacity={opacity}>
  {range(24).map(i=><path key={i} d={`M${55+random(i+60)*172} 0L2450 ${-120*random(i*54)}V${50+120*random(i*33)}Z`} transform={`rotate(${15*i})`}/>)}
</g>;

type TypeProps={children:string;x:number;y:number;width:number;height:number;fill?:string;line?:string;outline?:number;
  angle?:number;slant?:number;shadow?:number;t?:number;pixelated?:boolean};

// Position by the centre of the cap height. A second ink pull creates the printed shadow.
export const Type=({children,x,y,width,height,fill=ink,line=ink,outline=0,angle=0,slant=0,shadow=0,t=40,pixelated=false}:TypeProps)=>{
  const k=bounce(t,0,15);
  if(t<=0) return null;
  const content=<text x={0} y={height*.5} textAnchor="middle" textLength={width} lengthAdjust="spacingAndGlyphs"
    fontFamily={pixelated?pixel:display} fontSize={height/(pixelated?.7:.688)} letterSpacing={height*(pixelated?-.024:-.082)}
    paintOrder="stroke" strokeWidth={outline*2} strokeLinejoin="round">{children}</text>;
  return <g transform={`${at(x,y+(1-k)*height*.38,angle+9*(1-k))} skewX(${slant}) scale(${.5+.5*k} ${k})`} opacity={unit(t,0,4)}>
    {shadow!==0&&<g transform={`translate(${shadow*.39} ${shadow})`} fill={line} stroke={line}>{content}</g>}
    <g fill={fill} stroke={outline>0?line:'none'}>{content}</g>
  </g>;
};

export const Ticket=({x,y,w,h,angle=0,color=butter,children,t=20}:{x:number;y:number;w:number;h:number;angle?:number;color?:string;children:ReactNode;t?:number})=>
  <g transform={at(x,y,angle,bounce(t,0,15))}>
    <rect x={-w/2+7} y={-h/2+9} width={w} height={h} fill={ink} stroke={ink} strokeWidth={7} rx={h*.14}/>
    <rect x={-w/2} y={-h/2} width={w} height={h} fill={color} stroke={ink} strokeWidth={7} rx={h*.14}/>
    {children}
  </g>;

export const Signature=({mark,v}:{mark:string;v:boolean})=><g transform={at(v?66:76,v?116:67,-3,v?1.09:1)}>
  <path d="M-13 -38H212L203 32H-22Z" fill={ink} stroke={paper} strokeWidth={4}/>
  <image href={mark} x={-10} y={-27} width={44} height={45} transform="rotate(10)"/>
  <Type x={113} y={-4} width={141} height={29} slant={-8} fill={mint}>PHAZE</Type>
</g>;

export const Wind=({t,w,h,color=paper,count=29,rate=1}:{t:number;w:number;h:number;color?:string;count?:number;rate?:number})=><g fill={color}>
  {range(count).map(i=>{
    const y=random(i+39)*h, speed=17+random(i)*85, length=70+random(i+71)*260;
    const x=mod(random(i+81)*(w+400)-t*speed*rate,w+400)-300;
    return <path key={i} transform={at(x,y,-3)} opacity={.28+random(i+54)*.68} d={`M0 0L${length} -5V${random(i+82)*12}Z`}/>;
  })}
</g>;
