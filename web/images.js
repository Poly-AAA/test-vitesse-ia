/* ---- images ---- */
const toile=(w,h=w)=>{const c=document.createElement('canvas');c.width=w;c.height=h;return c};
function trameC(src,n){ // pixels en 27 couleurs
  const c=toile(n),x=c.getContext('2d',{willReadFrequently:true});x.drawImage(src,0,0,n,n);const im=x.getImageData(0,0,n,n),d=im.data,v=new Float32Array(n*n*3);
  for(let i=0;i<n*n;i++){const r=d[i*4],g=d[i*4+1],b=d[i*4+2],l=.3*r+.59*g+.11*b;[r,g,b].forEach((u,k)=>v[i*3+k]=(l+(u-l)*1.35-128)*1.12+128)}
  for(let y=0;y<n;y++)for(let i=0;i<n;i++)for(let k=0;k<3;k++){const p=(y*n+i)*3+k,q=v[p]<64?0:v[p]<192?128:255,e=v[p]-q;if(i+1<n)v[p+3]+=e*7/16;if(y+1<n){if(i)v[p+n*3-3]+=e*3/16;v[p+n*3]+=e*5/16;if(i+1<n)v[p+n*3+3]+=e/16}d[(y*n+i)*4+k]=q}
  for(let i=0;i<n*n;i++)d[i*4+3]=255;x.putImageData(im,0,0);return c}
const arr=c=>{const x=c.getContext('2d');x.globalCompositeOperation='destination-in';x.beginPath();x.roundRect(0,0,c.width,c.height,c.width*.24);x.fill();x.globalCompositeOperation='source-over';return c};
function noeud(src,nom,cat){
  const p=toile(8),px=p.getContext('2d',{willReadFrequently:true});px.drawImage(src,0,0,8,8);const d=px.getImageData(0,0,8,8).data,f=[];let R=0,G=0,Bl=0;
  for(let i=0;i<64;i++){R+=d[i*4];G+=d[i*4+1];Bl+=d[i*4+2];f.push(d[i*4]/255,d[i*4+1]/255,d[i*4+2]/255)}R/=64;G/=64;Bl/=64;const l=(R+G+Bl)/3,ch=R-Bl;
  return{nom,cat:cat||(ch>22?'Chauds':ch<-14?'Froids':l>175?'Clairs':l<75?'Sombres':'Neutres'),f,b1:arr(trameC(src,40)),src:arr(src)}}
function dessin(i,n){ // volumes simples, juste pour essayer sans photos
  const c=toile(n),x=c.getContext('2d'),im=x.createImageData(n,n),d=im.data;
  const P=[[250,246,236,210,70,40],[20,22,30,230,226,215],[244,190,90,150,40,30],[150,196,226,20,60,120],[150,150,146,235,235,230],[252,252,250,30,90,150],[34,18,16,235,110,50],[214,96,60,250,226,190],[40,96,140,240,240,236]][i%9],t=i%6,r=i*1.7;
  for(let y=0;y<n;y++)for(let X=0;X<n;X++){let u=(X/n-.5)*2,v=(y/n-.5)*2,s=-1;
    const q=Math.hypot(u,v),A=u*Math.cos(r)+v*Math.sin(r),Bb=-u*Math.sin(r)+v*Math.cos(r);
    if(t===0&&q<.66){const z=Math.sqrt(.4356-q*q)/.66;s=borne((-u*.5-v*.6)/.66*.6+z*.75,0,1)}
    if(t===1){const h=(q-.48)/.22;if(Math.abs(h)<1)s=borne(Math.sqrt(1-h*h)*.6+(-A)*.5+.1,0,1)}
    if(t===2&&Math.abs(v)<.7){const w=.3+.16*Math.sin(v*4+r);if(Math.abs(u)<w)s=borne(Math.sqrt(1-(u/w)**2)*.5-u/w*.45+.2,0,1)}
    if(t===3)s=.5+.5*Math.sin(A*9+Math.sin(Bb*4)*1.6);
    if(t===4&&Math.abs(A)<.5&&Math.abs(Bb)<.5)s=A+Bb>0?.25:A>Bb?.6:.95;
    if(t===5){const k=Math.floor((v+1)*4);if(Math.abs(u)<.2+k*.085)s=.95-((v+1)*4-k)*.75}
    const o=(y*n+X)*4,b=1-(v+1)*.09;
    for(let j=0;j<3;j++)d[o+j]=s<0?P[j]*b:lerp(P[j+3]*.35,P[j+3]*1.08,s);d[o+3]=255}
  x.putImageData(im,0,0);return c}
