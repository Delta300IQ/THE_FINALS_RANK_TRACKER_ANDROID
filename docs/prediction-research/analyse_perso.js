const d=JSON.parse(require('fs').readFileSync(process.argv[2],'utf8'));
for(const [season,arr] of Object.entries(d)){
  const e=arr.slice().sort((a,b)=>a.ts-b.ts);
  const rows=[];for(let i=1;i<e.length;i++)rows.push({rs:e[i-1].rank,d:e[i].rank-e[i-1].rank,dt:(e[i].ts-e[i-1].ts)/60000,imp:(e[i].notes||[]).includes('Leaderboard Import')});
  console.log(`\nSaison ${season}: ${e.length} entrées, ${rows.length} deltas, RS ${Math.min(...e.map(x=>x.rank))}..${Math.max(...e.map(x=>x.rank))}, import auto: ${rows.filter(r=>r.imp).length}`);
  const g=rows.filter(r=>r.d>0),l=rows.filter(r=>r.d<0),z=rows.filter(r=>r.d==0);
  console.log(`gains ${g.length} moy ${Math.round(g.reduce((a,r)=>a+r.d,0)/g.length)} | pertes ${l.length} moy ${Math.round(l.reduce((a,r)=>a+r.d,0)/l.length)} | nuls ${z.length}`);
  // par tranche de 2500
  const b={};rows.forEach(r=>{const k=Math.floor(r.rs/2500)*2500;(b[k]=b[k]||[]).push(r.d)});
  Object.keys(b).sort((a,c)=>a-c).forEach(k=>{const v=b[k],gg=v.filter(x=>x>0),ll=v.filter(x=>x<0);const m=a=>a.length?Math.round(a.reduce((s,x)=>s+x,0)/a.length):'-';console.log(`  RS ${k}-${+k+2499}: n=${v.length} winrate ${Math.round(gg.length*100/v.length)}% gain moy ${m(gg)} perte moy ${m(ll)} net moy ${m(v)}`)});
  // regression lineaire gain vs rs et perte vs rs
  const reg=a=>{const n=a.length;if(n<3)return null;const mx=a.reduce((s,r)=>s+r.rs,0)/n,my=a.reduce((s,r)=>s+r.d,0)/n;let sxy=0,sxx=0,syy=0;a.forEach(r=>{sxy+=(r.rs-mx)*(r.d-my);sxx+=(r.rs-mx)**2;syy+=(r.d-my)**2});const b=sxy/sxx;return {pente_par_1000RS:Math.round(b*1000),corr:(sxy/Math.sqrt(sxx*syy)).toFixed(2),n}};
  console.log('  gains vs RS',JSON.stringify(reg(g)),' pertes vs RS',JSON.stringify(reg(l)));
  const big=rows.filter(r=>Math.abs(r.d)>1500);console.log('  deltas > 1500 (probablement plusieurs matchs cumulés):',big.length, big.slice(0,5).map(r=>r.d+' en '+Math.round(r.dt)+'min').join(', '));
  console.log('  distribution |delta|:',[200,400,600,800,1000,1500,99999].map((t,i,a)=>`${i?a[i-1]:0}-${t}: ${rows.filter(r=>Math.abs(r.d)>(i?a[i-1]:0)&&Math.abs(r.d)<=t).length}`).join(' | '));
}
