const fs=require('fs');const dir=process.argv[2];
let C=[[32500,669,493],[37500,574,513],[42500,461,515],[47500,313,339],[52500,206,228],[57500,120,145],[62500,64,70],[67500,20,20]];
const MODE=process.argv[3]||"curve";if(process.argv[4])C=JSON.parse(fs.readFileSync(process.argv[4],"utf8"));
const interp=(rs,col)=>{if(rs<=C[0][0])return C[0][col];if(rs>=C[C.length-1][0])return C[C.length-1][col];for(let i=1;i<C.length;i++)if(rs<=C[i][0]){const t=(rs-C[i-1][0])/(C[i][0]-C[i-1][0]);return C[i-1][col]+t*(C[i][col]-C[i-1][col])}};
let seed=7;const rnd=()=>{seed=(seed*1103515245+12345)%2147483648;return seed/2147483648};
const gauss=()=>{let u=0,v=0;while(!u)u=rnd();v=rnd();return Math.sqrt(-2*Math.log(u))*Math.cos(2*Math.PI*v)};
function model(hist){hist=hist.filter(h=>h.d!==0&&Math.abs(h.d)<=2500).slice(-60);const n=hist.length;const w=hist.map((_,i)=>Math.pow(0.5,(n-1-i)/20));
 const W=[],L=[];hist.forEach((h,i)=>(h.d>0?W:L).push({h,w:w[i]}));const sw=w.reduce((a,b)=>a+b,0),swW=W.reduce((a,x)=>a+x.w,0);
 if(process.env.PARTS){const P=process.env.PARTS.split(',').map(Number),c=[Math.min(5,n),Math.max(0,Math.min(5,n-5)),Math.max(0,n-10)];
  const u=hist.map((_,i)=>{const a=n-1-i,b=a<5?0:a<10?1:2;return P[b]/c[b]});const su=u.reduce((a,b)=>a+b,0),q=u.reduce((a,b)=>a+b*b,0),eff=su*su/q,raw=hist.reduce((a,h,i)=>a+(h.d>0?u[i]:0),0)/su;
  return {p:(raw*eff+5)/(eff+10),eff:eff+10,W,L,long:(W.length+5)/(n+10)}}
 return {p:(swW+5)/(sw+10),eff:sw+10,W,L}}
const pick=arr=>{const t=arr.reduce((a,x)=>a+x.w,0);let r=rnd()*t;for(const x of arr){r-=x.w;if(r<=0)return x.h}return arr[arr.length-1].h};
const FADE=+process.env.FADE||0;function step(m,v,p,k){const win=rnd()<(FADE?Math.min(.98,Math.max(.02,p+(m.long-m.p)*(1-Math.pow(.5,k/FADE)))):p);const arr=win?m.W:m.L;let d;if(!arr.length)d=win?interp(v,1):-interp(v,2);else{const s=pick(arr);d=MODE==="none"?s.d:s.d*interp(v,win?1:2)/interp(s.rs,win?1:2)}return Math.max(0,v+d)}
function band(m,start,H,unc,N=400){const e=[];for(let n=0;n<N;n++){const p=unc?Math.min(.98,Math.max(.02,m.p+gauss()*Math.sqrt(m.p*(1-m.p)/m.eff))):m.p;let v=start;for(let k=0;k<H;k++)v=step(m,v,p,k);e.push(v)}e.sort((a,b)=>a-b);return [e[Math.floor(N*.1)],e[Math.floor(N*.5)],e[Math.floor(N*.9)]]}
function reach(m,start,goal,M,unc,N=400){let c=0;for(let n=0;n<N;n++){const p=unc?Math.min(.98,Math.max(.02,m.p+gauss()*Math.sqrt(m.p*(1-m.p)/m.eff))):m.p;let v=start,k=0;while(v<goal&&k<M){v=step(m,v,p,k);k++}if(v>=goal)c++}return c/N}
const seqs=[];for(const f of fs.readdirSync(dir)){const h=JSON.parse(fs.readFileSync(dir+'/'+f)).history.sort((a,b)=>a[1]-b[1]);let cur=[];for(let i=0;i<h.length;i++){const v=h[i][0];if(cur.length&&v===cur[cur.length-1])continue;if(cur.length&&Math.abs(v-cur[cur.length-1])>3000){if(cur.length>40)seqs.push(cur);cur=[]}cur.push(v)}if(cur.length>40)seqs.push(cur)}
console.log('séquences',seqs.length,'longueurs ≥70:',seqs.filter(s=>s.length>=70).length,'≥120:',seqs.filter(s=>s.length>=120).length);
const H0=s=>t=>{const h=[];for(let i=1;i<=t;i++)h.push({rs:s[i-1],d:s[i]-s[i-1]});return h};
// A. zone RS sur 20/50/100 matchs
for(const unc of [true])for(const H of [20,50,100]){let tot=0,ins=0,lo=0,hi=0,err=0;
 for(const s of seqs.filter(q=>(process.env.HI?q[0]>=45000:true)))for(let t=20;t+H<s.length;t+=10){if(s[t]<(+process.env.MINRS||0))continue;const m=model(H0(s)(t));const [a,med,b]=band(m,s[t],H,unc);const act=s[t+H];tot++;if(act<a)lo++;else if(act>b)hi++;else ins++;err+=Math.abs(act-med)}
 console.log(`Zone ${unc?'avec doute niveau':'niveau fixe     '} H=${String(H).padStart(3)}: dans zone ${(ins*100/tot).toFixed(0)}% (sous ${(lo*100/tot).toFixed(0)}%, au-dessus ${(hi*100/tot).toFixed(0)}%) | erreur moy ${Math.round(err/tot)} | ${tot} tests`)}
{const mean=x=>x.reduce((a,b)=>a+b,0)/x.length;for(const [nom,ok] of [['5 derniers >=80%, global <=50%',(r,g)=>r>=.8&&g<=.5],['5 derniers <=20%, global >=50%',(r,g)=>r<=.2&&g>=.5]]){const D=[],A=[],E=[];let ins=0;
 for(const s of seqs)for(let t=20;t+20<s.length;t+=5){const h=H0(s)(t).slice(-60),w=h.map(x=>x.d>0?1:0);if(!ok(mean(w.slice(-5)),mean(w)))continue;const m=model(h),[a,med,b]=band(m,s[t],20,true);D.push(med-s[t]);A.push(s[t+20]-s[t]);E.push(Math.abs(med-s[t+20]));if(s[t+20]>=a&&s[t+20]<=b)ins++}
 console.log(`${nom} : ${D.length} cas, 20 matchs : variation annoncée ${Math.round(mean(D))}, réelle ${Math.round(mean(A))}, erreur moy ${Math.round(mean(E))}, dans zone ${(ins*100/D.length).toFixed(0)}%`)}}
// B. probabilité d'atteindre un objectif en M matchs (ce qu'affiche la carte)
for(const unc of [true]){const bins=Array.from({length:5},()=>({n:0,p:0,y:0}));let brier=0,base=0,tot=0;const ys=[];const rows=[];
 for(const s of seqs)for(let t=20;t<s.length;t+=10)if(s[t]>=(+process.env.MINRS||0))for(const G of [2500,5000,10000])for(const M of [20,50,100]){if(t+M>=s.length)continue;
  const m=model(H0(s)(t));const pr=reach(m,s[t],s[t]+G,M,unc,300);let y=0;for(let k=1;k<=M;k++)if(s[t+k]>=s[t]+G){y=1;break}rows.push([pr,y,G,M])}
 const mean=rows.reduce((a,r)=>a+r[1],0)/rows.length;
 for(const [pr,y] of rows){const b=bins[Math.min(4,Math.floor(pr*5))];b.n++;b.p+=pr;b.y+=y;brier+=(pr-y)**2;base+=(mean-y)**2}
 console.log(`\nObjectif ${unc?'avec doute niveau (= app)':'niveau fixe'} : ${rows.length} cas, Brier ${(brier/rows.length).toFixed(3)} vs ${(base/rows.length).toFixed(3)} sans modèle (taux réel moyen ${(mean*100).toFixed(0)}%)`);
 bins.forEach((b,i)=>b.n&&console.log(`  annoncé ${i*20}-${i*20+20}% : ${String(b.n).padStart(4)} cas, annoncé moyen ${(b.p*100/b.n).toFixed(0)}%, réel ${(b.y*100/b.n).toFixed(0)}%`));
 for(const M of [20,50,100]){const r=rows.filter(x=>x[3]===M);if(!r.length)continue;console.log(`  M=${M}: annoncé moyen ${(r.reduce((a,x)=>a+x[0],0)*100/r.length).toFixed(0)}% / réel ${(r.reduce((a,x)=>a+x[1],0)*100/r.length).toFixed(0)}% (${r.length} cas)`)}}
