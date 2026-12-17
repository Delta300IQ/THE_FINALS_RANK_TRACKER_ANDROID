const fs=require('fs');const rows=[];const lens=[];
for(const f of fs.readdirSync('h')){const p=JSON.parse(fs.readFileSync('h/'+f));const h=p.history.sort((a,b)=>a[1]-b[1]);
 for(let i=1;i<h.length;i++){const dt=(h[i][1]-h[i-1][1])/60000;const d=h[i][0]-h[i-1][0];if(d===0)continue;
  // un intervalle avec changement, précédé et suivi d'intervalles SANS changement => isolé => 1 seul match très probable
  const prevSame=i>=2&&h[i-1][0]===h[i-2][0], nextSame=i+1<h.length&&h[i+1][0]===h[i][0];
  rows.push({rs:h[i-1][0],d,dt,iso:prevSame&&nextSame,pid:f,t:h[i][1]});}}
const show=(R,lab)=>{console.log('\n'+lab+' : n='+R.length);const band=5000,b={};R.forEach(r=>{const k=Math.floor(r.rs/band)*band;(b[k]=b[k]||[]).push(r.d)});
 const m=a=>a.length?Math.round(a.reduce((s,x)=>s+x,0)/a.length):'-';
 Object.keys(b).sort((x,y)=>x-y).forEach(k=>{const v=b[k];if(v.length<60)return;const g=v.filter(x=>x>0),l=v.filter(x=>x<0);console.log(`  ${(+k/1000)}k-${(+k+band)/1000}k n=${String(v.length).padStart(5)} gains ${String(Math.round(g.length*100/v.length)).padStart(2)}% | gain moy ${String(m(g)).padStart(5)} | perte moy ${String(m(l)).padStart(6)} | net ${String(m(v)).padStart(5)}`)});
 const fit=sign=>{const a=R.filter(r=>sign*r.d>0).map(r=>({x:r.rs/1000,y:Math.log(sign*r.d)}));const n=a.length,mx=a.reduce((s,r)=>s+r.x,0)/n,my=a.reduce((s,r)=>s+r.y,0)/n;let sxy=0,sxx=0;a.forEach(r=>{sxy+=(r.x-mx)*(r.y-my);sxx+=(r.x-mx)**2});const bb=sxy/sxx;const res=a.reduce((s,r)=>s+(r.y-my-bb*(r.x-mx))**2,0)/(n-2);return `${((Math.exp(bb)-1)*100).toFixed(1)}% ±${(Math.sqrt(res/sxx)*196).toFixed(1)} (n=${n})`};
 console.log('  par +1000 RS : gains '+fit(1)+' | pertes '+fit(-1));};
const all=rows.filter(r=>Math.abs(r.d)<=1600&&r.dt<=35);
const iso=all.filter(r=>r.iso);
console.log('|Δ| distribution isolés:',[300,600,900,1200,1600].map((t,i,a)=>`${i?a[i-1]:0}-${t}:${iso.filter(r=>Math.abs(r.d)>(i?a[i-1]:0)&&Math.abs(r.d)<=t).length}`).join(' '));
show(iso,'Variations isolées (1 match quasi certain)');
show(all,'Toutes variations ≤35 min et ≤1600');
fs.writeFileSync('iso.json',JSON.stringify(iso));
