// Backtest : on prédit les H matchs suivants à partir des matchs passés, sur toute la saison 11
const d=JSON.parse(require('fs').readFileSync(process.argv[2],'utf8'));const e=d['11'].slice().sort((a,b)=>a.ts-b.ts);
const rs=e.map(x=>x.rank);const del=[];for(let i=1;i<rs.length;i++)del.push({d:rs[i]-rs[i-1],rs:rs[i-1]});
let seed=1;const rnd=()=>{seed=(seed*1103515245+12345)%2147483648;return seed/2147483648};
function sim(hist,start,H,kGain,kLoss,N=2000){ // hist: derniers deltas pondérés
  const w=hist.map((_,i)=>Math.pow(0.5,(hist.length-1-i)/20)); // demi-vie 20 matchs
  const wins=hist.map((h,i)=>({h,w:w[i]})).filter(x=>x.h.d>0),loss=hist.map((h,i)=>({h,w:w[i]})).filter(x=>x.h.d<=0);
  const sw=w.reduce((a,b)=>a+b,0),swW=wins.reduce((a,x)=>a+x.w,0);
  const p=(swW+5)/(sw+10); // taux de victoire pondéré, ramené vers 50 %
  const pick=arr=>{const t=arr.reduce((a,x)=>a+x.w,0);let r=rnd()*t;for(const x of arr){r-=x.w;if(r<=0)return x.h}return arr[arr.length-1].h};
  const ends=[];for(let n=0;n<N;n++){let v=start;for(let k=0;k<H;k++){if(rnd()<p&&wins.length){const s=pick(wins);v+=s.d*Math.exp(-kGain*(v-s.rs)/1000)}else if(loss.length){const s=pick(loss);v+=s.d*Math.exp(kLoss*(v-s.rs)/1000)}v=Math.max(0,v)}ends.push(v)}
  ends.sort((a,b)=>a-b);return {p10:ends[Math.floor(N*.1)],p50:ends[Math.floor(N*.5)],p90:ends[Math.floor(N*.9)]};
}
for(const [kG,kL,lab] of [[0,0,'sans effet du rang'],[0.03,0.03,'effet modéré (-3%/1000RS)'],[0.06,0.06,'effet fort (-6%/1000RS)']]){
 for(const H of [5,10,20]){let inside=0,tot=0,err=0,naive=0;
  for(let t=20;t+H<rs.length;t++){const r=sim(del.slice(0,t),rs[t],H,kG,kL,800);const act=rs[t+H];tot++;if(act>=r.p10&&act<=r.p90)inside++;err+=Math.abs(act-r.p50);naive+=Math.abs(act-(rs[t]+H*(del.slice(0,t).reduce((a,x)=>a+x.d,0)/t)))}
  console.log(`${lab.padEnd(28)} H=${String(H).padStart(2)} : réel dans la zone 80% = ${(inside*100/tot).toFixed(0)}% (${tot} tests), écart médian moyen ${Math.round(err/tot)} RS, droite de tendance ${Math.round(naive/tot)} RS`)}}
