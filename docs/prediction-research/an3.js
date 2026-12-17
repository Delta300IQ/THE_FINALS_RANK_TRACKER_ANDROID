// Courbe gain/perte selon le RS : moyennes brutes + effet « intra-joueur » (effets fixes joueur × tranche)
const fs=require('fs');const dir=process.argv[2];const BAND=+process.argv[3]||2500;
const rows=[];let players=0;
for(const f of fs.readdirSync(dir)){const h=JSON.parse(fs.readFileSync(dir+'/'+f)).history.sort((a,b)=>a[1]-b[1]);let n=0;
 for(let i=1;i<h.length;i++){const dt=(h[i][1]-h[i-1][1])/60000,d=h[i][0]-h[i-1][0];if(d===0||dt>35||Math.abs(d)>1600)continue;
  rows.push({p:f,rs:h[i-1][0],d});n++}if(n)players++}
console.log(`${players} joueurs, ${rows.length} matchs (variations ≤35 min, ≤1600 RS)`);
const band=rs=>Math.floor(rs/BAND)*BAND;
function fe(sign){const R=rows.filter(r=>sign*r.d>0).map(r=>({p:r.p,b:band(r.rs),y:Math.log(sign*r.d)}));
 const a={},c={};R.forEach(r=>{a[r.p]=0;c[r.b]=0});
 for(let it=0;it<50;it++){const sc={},nc={};R.forEach(r=>{sc[r.b]=(sc[r.b]||0)+r.y-a[r.p];nc[r.b]=(nc[r.b]||0)+1});for(const b in c)c[b]=sc[b]/nc[b];
  const sa={},na={};R.forEach(r=>{sa[r.p]=(sa[r.p]||0)+r.y-c[r.b];na[r.p]=(na[r.p]||0)+1});for(const p in a)a[p]=sa[p]/na[p]}
 // nb de joueurs qui ont joué dans la tranche ET ailleurs (ceux qui informent la forme)
 const pb={};R.forEach(r=>{(pb[r.p]=pb[r.p]||new Set()).add(r.b)});const inf={};R.forEach(r=>{if(pb[r.p].size>1)(inf[r.b]=inf[r.b]||new Set()).add(r.p)});
 return {c,inf,n:R.reduce((o,r)=>(o[r.b]=(o[r.b]||0)+1,o),{})}}
const G=fe(1),L=fe(-1);
const raw={};rows.forEach(r=>{const b=band(r.rs);const o=raw[b]=raw[b]||{g:[],l:[]};(r.d>0?o.g:o.l).push(Math.abs(r.d))});
const mean=a=>a.reduce((s,x)=>s+x,0)/a.length;
// ancrage : niveau brut moyen sur 35–42,5k (là où il y a le plus de données)
const ref=Object.keys(raw).map(Number).filter(b=>b>=35000&&b<42500);
const anchor=(fx,key)=>{let s=0,n=0;ref.forEach(b=>{if(fx.c[b]!==undefined){s+=Math.log(mean(raw[b][key]))-fx.c[b];n++}});return s/n};
const kG=anchor(G,'g'),kL=anchor(L,'l');
console.log('Tranche   | matchs | gain brut | gain intra-joueur (joueurs) | perte brute | perte intra-joueur (joueurs)');
const curve=[];
Object.keys(raw).map(Number).sort((x,y)=>x-y).forEach(b=>{const o=raw[b];if(o.g.length<40||o.l.length<40)return;
 const gf=Math.exp(G.c[b]+kG),lf=Math.exp(L.c[b]+kL);const ig=(G.inf[b]||new Set()).size,il=(L.inf[b]||new Set()).size;
 console.log(`${(b/1000).toFixed(1).padStart(5)}-${((b+BAND)/1000).toFixed(1).padEnd(5)}| ${String(o.g.length+o.l.length).padStart(6)} | ${String(Math.round(mean(o.g))).padStart(9)} | ${String(Math.round(gf)).padStart(10)} (${String(ig).padStart(3)})              | ${String(Math.round(mean(o.l))).padStart(11)} | ${String(Math.round(lf)).padStart(10)} (${String(il).padStart(3)})`);
 if(ig>=8&&il>=8)curve.push([b+BAND/2,Math.round(gf),Math.round(lf)])});
console.log('\nCourbe intra-joueur (tranches avec ≥8 joueurs informatifs):\n'+JSON.stringify(curve));
fs.writeFileSync(process.argv[4]||'curve.json',JSON.stringify(curve));
