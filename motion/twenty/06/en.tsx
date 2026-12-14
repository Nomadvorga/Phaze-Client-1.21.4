import React from 'react';
import {registerRoot,Composition,Audio,staticFile,useCurrentFrame} from 'remotion';
const star='M0 -1 Q.04 -.05 1 0 Q.04 .05 0 1 Q-.04 .05 -1 0 Q-.04 -.05 0 -1';
const shape='M-174 -256 L90 -256 L90 25 L155 25 L155 69 L236 69 L236 228 L-174 228Z';
function Ad(){
 const f=useCurrentFrame(),s=Math.floor(f/120),t=f%120,p=Math.exp(-t/8),h=[266,345,48,168,(t*3+170)%360,328][s],c=`hsl(${h},100%,58%)`,l=`hsl(${h},100%,84%)`,d=`hsl(${h},80%,22%)`;
 const grad=(id:string,colors:string[],vertical=false)=><linearGradient id={id} x2={vertical?0:1} y2={vertical?1:0}>{colors.map((x,i)=><stop key={i} offset={i/(colors.length-1)} stopColor={x}/>)}</linearGradient>;
 return <><Audio src={staticFile('runway.wav')}/><svg width="1080" height="1920" fontFamily="Arial" textAnchor="middle" fill="white">
 <defs>
 <radialGradient id="spot"><stop stopColor={l}/><stop offset=".44" stopColor={c}/><stop offset=".76" stopColor={d}/><stop offset="1" stopColor="#0c0815"/></radialGradient>
 {grad('metal',['#100b21',d,c,'#fff',l,d,'#171227','#483e62','#161125'])}
 {grad('patent',['#100d20','#382e56','#151222',d,c,'#fff',c,d,'#131222'],true)}
 {grad('edge',['#fff',l,c,d,'#120f24','#594d7f',l,'#fff'])}
 {grad('flash',[d,c,'white',l,c,d])}
 <clipPath id="shoe"><path d={shape}/></clipPath>
 <g id="boot" stroke="#0d091d" strokeWidth="5" strokeLinejoin="round">
 <path d={shape} fill="url(#metal)"/>
 <path d="M-174 -256L-91 -306H170L90 -256Z" fill="url(#edge)"/>
 <path d="M-128 -267L-78 -295H125L76 -267Z" fill="#140e26"/>
 <path d="M90 -256L170 -306V-25L235 -25V19H316V178L236 228V69H155V25H90Z" fill={d}/>
 <path d="M90 25L170 -25H235L155 25ZM155 69L235 19H316L236 69Z" fill="url(#edge)"/>
 <path d="M90 -256L170 -306V-221L90 -171ZM236 69L316 19V146L236 196Z" fill="url(#patent)"/>
 <path d="M-174 -256H90V-172H-174ZM-174 171H236V228H-174Z" fill="url(#edge)"/>
 <path d="M-174 68H-95V15H32V69H236V174H-174Z" fill="url(#patent)"/>
 <path d="M-173 -235H88M-172 190H235M-172 -188H87L169 -238M237 191L314 143" fill="none" stroke={l} strokeWidth="7"/>
 <path d="M-85 -103H-51V-136H-18V-103H15V-69H-18V-36H-51V-69H-85Z" fill={c}/>
 <path d={star} transform="translate(-35 -86) scale(43)" stroke="none"/>
 <g clipPath="url(#shoe)" stroke="none" opacity=".77"><g transform={`translate(${(f*(s===4?17:10))%920-460} 0) skewX(-31)`}><rect x="-52" y="-280" width="104" height="540" fill="url(#flash)"/><rect x="80" y="-280" width="14" height="540"/></g></g>
 </g></defs>
 <rect width="1080" height="1920" fill="#0c0815"/><ellipse cx="540" cy="969" rx="935" ry="818" fill="url(#spot)"/>
 {[0,1,2].map(i=><ellipse key={i} cx="540" cy="945" rx={650+i*21} ry={315+i*24} transform={`rotate(${-36+10*Math.sin(f/67)} 540 945)`} stroke={l} strokeWidth={i?1:4} fill="none"/>)}
 <g transform={`translate(540 ${952+26*Math.sin(f/20)}) scale(${.94+p*.21}) rotate(${6*Math.sin(f/31)+p*19})`}>
 <use href="#boot" transform={`translate(149 ${-96+34*Math.sin(f/17)}) rotate(18) scale(.94)`}/>
 <use href="#boot" transform={`translate(-229 ${146-30*Math.sin(f/17)}) rotate(-13) scale(1.09)`}/>
 </g>
 {Array.from({length:15},(_,i)=><path key={i} d={star} transform={`translate(${540+(350+i%3*47)*Math.cos(i*7+f/290)} ${961+471*Math.sin(i*7+f/290)}) scale(${8+51*(.5+.5*Math.sin(f/8+i))**5})`}/>)}
 <text x="540" y="139" fontWeight="900" fontSize="53" letterSpacing="-2">Phaze Client</text>
 <text x="540" y="265" fontSize="42" letterSpacing="6" fontWeight="700" fill={l}>{s===0?'ENCHANTED BOOTS':s===5?'CUSTOM GLINT':'PICK YOUR GLINT'}</text>
 <text x="528" y={449+p*65} fontSize={[156,238,198,147,170,137][s]} fontFamily="Georgia" fontStyle="italic" letterSpacing="-8">{['Purple again?', 'Ruby','Golden','Turquoise','Rainbow','Your shine.'][s]}</text>
 {s<5?<g><text x="540" y="1597" fontSize="64" fontWeight="700" letterSpacing="-2">{s===0?'Change the shine.':s===4?'Let the colors cycle.':'Same boots. New color.'}</text>
 {[266,345,48,168,h].map((v,i)=><g key={i} transform={`translate(${312+i*114} 1725)`}><circle r="34" fill={i===4?'url(#edge)':`hsl(${v},100%,60%)`}/>{i===s&&<circle r="45" fill="none" stroke="white" strokeWidth="4"/>}</g>)}</g>:<g><rect x="142" y="1550" width="796" height="145" rx="73"/><text x="540" y="1645" fill="#10091a" fontSize="62" fontWeight="900" letterSpacing="-2">Get it on Modrinth</text></g>}
 </svg></>
}
registerRoot(()=> <Composition id="EN06" component={Ad} width={1080} height={1920} fps={60} durationInFrames={720}/>);
