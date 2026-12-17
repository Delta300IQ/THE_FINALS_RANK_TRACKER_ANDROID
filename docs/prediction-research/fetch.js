const fs=require('fs');const lb=JSON.parse(fs.readFileSync('lb.json','utf8')).data;
const N=80;const idx=[];for(let k=0;k<N;k++)idx.push(Math.min(lb.length-1,Math.floor(k*lb.length/N)+((k*37)%Math.floor(lb.length/N))));
fs.mkdirSync('h',{recursive:true});
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
(async()=>{let ok=0;for(const i of idx){const name=lb[i].name;const f='h/'+i+'.json';if(fs.existsSync(f)){ok++;continue}
 try{const res=await fetch('https://www.davg25.com/app/the-finals-leaderboard-tracker/api/vaiiya/player-overview/?history=true&timestamps=true',{method:'POST',headers:{'Content-Type':'application/json','Accept':'application/json','User-Agent':'Mozilla/5.0','Origin':'https://www.davg25.com','Referer':'https://www.davg25.com/app/the-finals-leaderboard-tracker/'},body:JSON.stringify({meta:{id:name,range:15552000,time:'Europe/Paris'},history:{name:true}})});
  if(res.ok){const d=await res.json();fs.writeFileSync(f,JSON.stringify({lbRank:i+1,rs:lb[i].rankScore,history:(d.history||[]).map(x=>[x.points,Date.parse(x.timestamp)])}));ok++}else console.log('HTTP',res.status,i)}catch(e){console.log('err',i,e.message)}
 await sleep(1500)}console.log('ok',ok,'/',idx.length)})();
