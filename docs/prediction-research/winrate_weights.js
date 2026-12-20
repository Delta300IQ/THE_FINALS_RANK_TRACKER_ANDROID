// Quelle pondération du winrate prédit le mieux les 5/10/20 matchs suivants ?
const fs=require('fs');const dir=process.argv[2];
const seqs=[];let pid=0;for(const f of fs.readdirSync(dir)){pid++;const h=JSON.parse(fs.readFileSync(dir+'/'+f)).history.sort((a,b)=>a[1]-b[1]);let cur=[];const push=()=>{if(cur.length>40)seqs.push({pid,s:cur})};for(const [v] of h){if(cur.length&&v===cur[cur.length-1])continue;if(cur.length&&Math.abs(v-cur[cur.length-1])>3000){push();cur=[]}cur.push(v)}push()}
// cas : wins des 60 derniers (0 = plus récent)
const cases=[];for(const {pid,s} of seqs){const w=[];for(let i=1;i<s.length;i++)w.push(s[i]>s[i-1]?1:0);
 for(let t=20;t+20<=w.length;t+=5){const past=w.slice(Math.max(0,t-60),t).reverse();const f=n=>w.slice(t,t+n).reduce((a,b)=>a+b,0)/n;const av=(a,b)=>past.slice(a,b).reduce((x,y)=>x+y,0)/past.slice(a,b).length;
  cases.push({pid,past,f5:f(5),f10:f(10),f20:f(20),r5:av(0,5),r10:av(0,10),all:av(0,60),rs:s[t]})}}
console.log('joueurs',new Set(cases.map(c=>c.pid)).size,'cas',cases.length,'winrate moyen futur',(cases.reduce((a,c)=>a+c.f20,0)/cases.length).toFixed(3));
const W={};for(const hl of [3,5,8,12,20,40,1e9])W['demi-vie '+(hl>1e8?'infinie':hl)]=i=>Math.pow(.5,i/hl);
for(const [a,b,c] of [[3,2,1],[4,3,1],[5,4,1],[5,4,.5],[5,4,.25],[10,8,1],[1,.8,0],[2,1.5,1],[1.5,1.25,1]])W[`paliers ${a}/${b}/${c}`]=i=>i<5?a:i<10?b:c;
const P0=[0,2,5,10,20,40];
function pred(c,w,k){let s=0,t=0;const n=c.past.length;for(let i=0;i<n;i++){s+=w[i]*c.past[i];t+=w[i]}// poids normalisés : t² / Σw² = matchs effectifs
 let q=0;for(let i=0;i<n;i++)q+=w[i]*w[i];const eff=t*t/q;return ((s/t)*eff+k*.5)/(eff+k)}
const sets={tous:cases,'comme toi (5 derniers ≥80%, global ≤50%)':cases.filter(c=>c.r5>=.8&&c.all<=.5),'10 derniers ≥80%, global ≤50%':cases.filter(c=>c.r10>=.8&&c.all<=.5),'série noire (5 derniers ≤20%, global ≥50%)':cases.filter(c=>c.r5<=.2&&c.all>=.5),'RS < 40k':cases.filter(c=>c.rs<40000)};
for(const [n,cs] of Object.entries(sets)){if(!cs.length){console.log(n,'0 cas');continue}const m=k=>(cs.reduce((a,c)=>a+c[k],0)*100/cs.length).toFixed(1);
 console.log(`\n== ${n} : ${cs.length} cas, ${new Set(cs.map(c=>c.pid)).size} joueurs | passé: 5 dern ${m('r5')}% 10 dern ${m('r10')}% global ${m('all')}% | RÉEL ensuite: 5 → ${m('f5')}%  10 → ${m('f10')}%  20 → ${m('f20')}%`);
 const out=[];for(const [wn,wf] of Object.entries(W)){const w=Array.from({length:60},(_,i)=>wf(i));for(const k of P0){const e={5:0,10:0,20:0};let mean=0;for(const c of cs){const p=pred(c,w,k);mean+=p;e[5]+=(p-c.f5)**2;e[10]+=(p-c.f10)**2;e[20]+=(p-c.f20)**2}out.push({wn,k,r5:Math.sqrt(e[5]/cs.length),r10:Math.sqrt(e[10]/cs.length),r20:Math.sqrt(e[20]/cs.length),mean:mean/cs.length})}}
 const best={};for(const o of out)if(!best[o.wn]||o.r20<best[o.wn].r20)best[o.wn]=o;
 for(const o of Object.values(best).sort((a,b)=>a.r20-b.r20))console.log(`  ${o.wn.padEnd(20)} k=${String(o.k).padStart(2)} RMSE 5:${o.r5.toFixed(4)} 10:${o.r10.toFixed(4)} 20:${o.r20.toFixed(4)} winrate annoncé ${(o.mean*100).toFixed(1)}%`)}
// régression : poids libres par bloc (5 derniers, 6-10, 11-20, 21+) -> wr des 20 suivants, erreur type par joueur (bootstrap)
const cs=cases.filter(c=>c.past.length>=40);const X=cs.map(c=>{const a=(i,j)=>c.past.slice(i,j).reduce((x,y)=>x+y,0)/c.past.slice(i,j).length;return [1,a(0,5),a(5,10),a(10,20),a(20,60)]});
function ols(idx,key){const p=5,A=Array.from({length:p},()=>Array(p+1).fill(0));for(const i of idx){const x=X[i],y=cs[i][key];for(let a=0;a<p;a++){for(let b=0;b<p;b++)A[a][b]+=x[a]*x[b];A[a][p]+=x[a]*y}}for(let i=0;i<p;i++){const d=A[i][i];for(let j=i;j<=p;j++)A[i][j]/=d;for(let r=0;r<p;r++)if(r!==i){const f=A[r][i];for(let j=i;j<=p;j++)A[r][j]-=f*A[i][j]}}return A.map(r=>r[p])}
const by={};cs.forEach((c,i)=>(by[c.pid]??=[]).push(i));const ids=Object.keys(by);
for(const key of ['f5','f10','f20']){const b=ols(cs.map((_,i)=>i),key);const bs=[];for(let r=0;r<200;r++){const idx=[];for(let j=0;j<ids.length;j++)idx.push(...by[ids[Math.floor(Math.random()*ids.length)]]);bs.push(ols(idx,key))}
 const se=b.map((_,j)=>{const m=bs.reduce((a,x)=>a+x[j],0)/200;return Math.sqrt(bs.reduce((a,x)=>a+(x[j]-m)**2,0)/200)});
 console.log(`\nRégression ${key} (${cs.length} cas) poids par bloc -> constante ${b[0].toFixed(3)} | 5 derniers ${b[1].toFixed(3)}±${se[1].toFixed(3)} (par match ${(b[1]/5).toFixed(4)}) | 6-10 ${b[2].toFixed(3)}±${se[2].toFixed(3)} (${(b[2]/5).toFixed(4)}) | 11-20 ${b[3].toFixed(3)}±${se[3].toFixed(3)} (${(b[3]/10).toFixed(4)}) | 21-60 ${b[4].toFixed(3)}±${se[4].toFixed(3)} (~${(b[4]/40).toFixed(4)})`)}
