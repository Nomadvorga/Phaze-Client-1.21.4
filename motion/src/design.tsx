import {CSSProperties} from 'react';
import {AbsoluteFill, cancelRender, continueRender, delayRender, Img, staticFile} from 'remotion';

export const mint = '#45ffbc';
export const paper = '#f7fff9';
export const ink = '#061215';
export const mono = 'JetBrains';
export const headline = 'Anton';

if (typeof document !== 'undefined') {
  const hold = delayRender('Phaze typefaces');
  const fonts = [[headline,'anton.woff2'],['Inter','inter_bold.otf'],[mono,'jetbrains_mono_bold.otf']];
  Promise.all(fonts.map(async ([name, file]) => {
    const face = await new FontFace(name, `url("${staticFile(file)}")`).load();
    document.fonts.add(face);
  })).then(() => continueRender(hold), cancelRender);
}

export const ramp = (x: number, start: number, duration: number) => Math.min(1, Math.max(0, (x - start) / duration));
export const ease = (x: number, start: number, duration: number) => 1 - (1 - ramp(x,start,duration)) ** 4;
export const s = (x: number, start: number, duration: number) => {
  const u = ramp(x,start,duration);
  return u*u*(3-2*u);
};
export const punch = (x: number, length: number) => x < 0 ? 0 : Math.exp(-x/length);
export const pop = (x: number, offset = 0, duration = 16) => {
  const u = ramp(x,offset,duration) - 1;
  return 1 + 2.45*u**3 + 1.45*u**2;
};
export const pos = (left: number|string,top: number|string): CSSProperties => ({position:'absolute',left,top});
export const centered = (x: number|string,y: number|string, transform=''): CSSProperties => ({
  ...pos(x,y),transform:`translate(-50%, -50%) ${transform}`,
});

export type Shot = {f: number; w: number; h: number; v: boolean; plate: string; anchor: number[]};

// Cap-height and advances in the bundled Anton face. Align from the ink, independent of the line box.
const advances = [.4854,.4785,.4741,.4932,.4116,.3989,.4849,.499,.2266,.4663,.4722,.3975,.7461,.498,.4863,.4722,.4937,.4766,.4614,.3955,.4736,.4692,.7119,.4839,.4463,.4102,.2344,.2285,.4941,.3306,.4941,.4941,.4941,.4941,.4941,.4941,.4941,.4941];
const widthOf = (letter: string) => advances['ABCDEFGHIJKLMNOPQRSTUVWXYZ .0123456789'.indexOf(letter)] ?? .5;

type WordProps = {
  children: string; x: number; y: number; width: number; height?: number; t: number;
  color?: string; skew?: number; outline?: number; stagger?: number; duration?: number;
  style?: CSSProperties; reverse?: boolean;
};

export const Word = ({children, x, y, width, height, t, color=paper, skew=-8, outline=0, stagger=1.05, duration=14, style, reverse=false}: WordProps) => {
  const glyphs = [...children];
  const advance = glyphs.reduce((sum,c) => sum + widthOf(c),0);
  const size = (height ?? width/advance*.86)/.86;
  const scale = width/(size*advance);
  return <div style={{...pos(x,y),width:width/scale,height:size*.86,transform:`skewX(${skew}deg) scaleX(${scale})`,transformOrigin:'left center',display:'flex',...style}}>
    {glyphs.map((letter,i) => {
      const age = t-(reverse ? glyphs.length-i-1 : i)*stagger;
      const k = ease(age,0,duration);
      return <div key={i} style={{
        fontFamily:headline,fontSize:size,lineHeight:.86,width:widthOf(letter)*size,
        transformOrigin:'50% 84%', color:outline ? 'transparent' : color,WebkitTextStroke:outline ? `${outline}px ${color}` : undefined,
        transform:`translate3d(${(1-k)*(reverse?1:-1)*size*.16}px,${(1-k)*size*.68}px,0) rotate(${(1-k)*13}deg) scaleY(${.5+.5*k})`,
        opacity:ramp(age,0,5),whiteSpace:'pre',
      }}>{letter}</div>;
    })}
  </div>;
};

export const Plate = ({src}: {src: string}) => <Img src={staticFile(src)} style={{...pos(0,0),width:'100%',height:'100%'}}/>;

export const Shade = ({to,amount=1,style}: {to: string; amount?: number; style?: CSSProperties}) =>
  <AbsoluteFill style={{background:`linear-gradient(to ${to}, #030812e3, #05081288 25%, transparent 58%)`,opacity:amount,...style}}/>;

export const Brand = ({f,v}: Shot) => {
  const u = ease(f,44,17);
  return <div style={{...pos(v?62:68,v?107:51),display:'flex',alignItems:'center',gap:13,color:paper,
    opacity:u*(1-ramp(f,1027,16)),transform:`translateX(${(u-1)*90}px)`,filter:'drop-shadow(0 2px 10px #0008)'}}>
    <Img src={staticFile('mark.png')} style={{height:v?55:45,transform:'rotate(10deg)'}}/>
    <span style={{fontSize:v?30:26,letterSpacing:-1.4,transform:'skewX(-9deg)'}}>PHAZE CLIENT</span>
  </div>;
};

export const Chevrons = ({x,y,size,t,count=3,color=mint}: {x:number; y:number; size:number; t:number; count?:number; color?:string}) =>
  <div style={{...pos(x,y),display:'flex',transform:'skew(-10deg)'}}>
    {Array.from({length:count},(_,i) => <div key={i} style={{width:size*.57,height:size,marginLeft:-size*.038,background:color,
      clipPath:'polygon(0 0,48% 0,100% 50%,48% 100%,0 100%,50% 50%)',opacity:(.61+.39*Math.sin(t*.27-i*1.27))*ease(t,i*2,10)}}/>)}
  </div>;
