const fs=require('fs');
// courbe mesurée (moyennes par tranche, toutes variations) : RS -> gain moyen, perte moyenne
const C=[[32500,669,493],[37500,574,513],[42500,461,515],[47500,313,339],[52500,206,228],[57500,120,145],[62500,64,70],[67500,20,20]];
const interp=(rs,col)=>{if(rs<=C[0][0])return C[0][col];if(rs>=C[C.length-1][0])return C[C.length-1][col];for(let i=1;i<C.length;i++)if(rs<=C[i][0]){const t=(rs-C[i-1][0])/(C[i][0]-C[i-1][0]);return C[i-1][col]+t*(C[i][col]-C[i-1][col])}};
let seed=7;const rnd=()=>{seed=(seed*1103515245+12345)%2147483648;return seed/2147483648};
function sim(hist,start,H,mode,N=600){const w=hist.map((_,i)=>Math.pow(0.5,(hist.length-1-i)/20));
 const W=[],L=[];hist.forEach((h,i)=>(h.d>0?W:L).push({h,w:w[i]}));const sw=w.reduce((a,b)=>a+b,0),swW=W.reduce((a,x)=>a+x.w,0);const p=(swW+5)/(sw+10);
 const pick=arr=>{const t=arr.reduce((a,x)=>a+x.w,0);let r=rnd()*t;for(const x of arr){r-=x.w;if(r<=0)return x.h}return arr[arr.length-1].h};
 const ends=[];for(let n=0;n<N;n++){let v=start;for(let k=0;k<H;k++){const win=rnd()<p;const arr=win?W:L;if(!arr.length)continue;const s=pick(arr);
  let f=1;if(mode==='curve')f=interp(v,win?1:2)/interp(s.rs,win?1:2);else if(mode==='exp3')f=Math.exp((win?-0.03:0.03)*(v-s.rs)/1000);
  v=Math.max(0,v+s.d*f)}ends.push(v)}ends.sort((a,b)=>a-b);return [ends[Math.floor(N*.1)],ends[Math.floor(N*.5)],ends[Math.floor(N*.9)]]}
function bt(seqs,lab){for(const mode of ['none','exp3','curve']){for(const H of [10,20]){let tot=0,ins=0,err=0;
 for(const s of seqs){for(let t=20;t+H<s.length;t+=5){const hist=[];for(let i=1;i<=t;i++)hist.push({rs:s[i-1],d:s[i]-s[i-1]});const [a,m,b]=sim(hist.slice(-60),s[t],H,mode);const act=s[t+H];tot++;if(act>=a&&act<=b)ins++;err+=Math.abs(act-m)}}
 console.log(`${lab} ${mode.padEnd(5)} H=${H}: dans zone 80% = ${(ins*100/tot).toFixed(0)}% | erreur médiane ${Math.round(err/tot)} RS | ${tot} tests`)}}}
// séquences joueurs : suite des scores à chaque changement (≈ 1 match par changement), saisons séparées par sauts > 3000
const seqs=[];for(const f of fs.readdirSync('h')){const h=JSON.parse(fs.readFileSync('h/'+f)).history.sort((a,b)=>a[1]-b[1]);let cur=[];for(let i=0;i<h.length;i++){const v=h[i][0];if(cur.length&&v===cur[cur.length-1])continue;if(cur.length&&Math.abs(v-cur[cur.length-1])>3000){if(cur.length>40)seqs.push(cur);cur=[]}cur.push(v)}if(cur.length>40)seqs.push(cur)}
const lo=seqs.filter(s=>s[0]<45000),hi=seqs.filter(s=>s[0]>=45000);console.log('séquences',seqs.length,'(bas',lo.length,'haut',hi.length+')');
bt(lo,'RS < 45k ');bt(hi,'RS ≥ 45k ');
const me=JSON.parse(fs.readFileSync(process.argv[2],'utf8'))['11'].sort((a,b)=>a.ts-b.ts).map(x=>x.rank);bt([me],'Toi S11  ');
