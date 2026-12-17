const fs=require('fs');const dir=process.argv[2];const lb=JSON.parse(fs.readFileSync(dir+'/lb.json','utf8')).data;
const have=new Set(fs.readdirSync(dir+'/h').map(f=>+f.replace('.json','')));
const cut=lb.findIndex(x=>x.rankScore<45000);console.log('classement: RS>=45k jusqu au rang',cut,'/',lb.length);
const pickRange=(a,b,n)=>{const out=[];for(let k=0;k<n;k++){let i=a+Math.floor((k+0.5)*(b-a)/n);while(have.has(i)&&i<b-1)i++;if(!have.has(i)){out.push(i);have.add(i)}}return out};
const idx=[...pickRange(0,cut,170),...pickRange(cut,lb.length,170)];
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
(async()=>{let ok=0,fail=0;for(const i of idx){const f=dir+'/h/'+i+'.json';if(fs.existsSync(f)){ok++;continue}
 try{const res=await fetch('https://www.davg25.com/app/the-finals-leaderboard-tracker/api/vaiiya/player-overview/?history=true&timestamps=true',{method:'POST',headers:{'Content-Type':'application/json','Accept':'application/json','User-Agent':'Mozilla/5.0','Origin':'https://www.davg25.com','Referer':'https://www.davg25.com/app/the-finals-leaderboard-tracker/'},body:JSON.stringify({meta:{id:lb[i].name,range:15552000,time:'Europe/Paris'},history:{name:true}})});
  if(res.ok){const d=await res.json();fs.writeFileSync(f,JSON.stringify({lbRank:i+1,rs:lb[i].rankScore,history:(d.history||[]).map(x=>[x.points,Date.parse(x.timestamp)])}));ok++}
  else{fail++;console.log('HTTP',res.status,i);if(res.status===429){await sleep(30000)}}}catch(e){fail++;console.log('err',i,e.message)}
 if((ok+fail)%25===0)console.log('progress',ok+fail,'/',idx.length);await sleep(1500)}console.log('done ok',ok,'fail',fail)})();
