// Historiques davg25 des N premiers du classement : node fetch_top.js <dossier contenant board.json> <N> -> <dossier>/h/<place>.json
const fs = require('fs'); const dir = process.argv[2]; const n = +process.argv[3];
const lb = JSON.parse(fs.readFileSync(dir + '/board.json', 'utf8'));
const sleep = ms => new Promise(r => setTimeout(r, ms));
(async () => {
  let ok = 0, fail = 0;
  for (let i = 0; i < n; i++) {
    const f = dir + '/h/' + (i + 1) + '.json';
    if (fs.existsSync(f)) { ok++; continue }
    try {
      const res = await fetch('https://www.davg25.com/app/the-finals-leaderboard-tracker/api/vaiiya/player-overview/?history=true&timestamps=true', {
        method: 'POST', headers: { 'Content-Type': 'application/json', 'Accept': 'application/json', 'User-Agent': 'Mozilla/5.0', 'Origin': 'https://www.davg25.com', 'Referer': 'https://www.davg25.com/app/the-finals-leaderboard-tracker/' },
        body: JSON.stringify({ meta: { id: lb[i].id, range: 15552000, time: 'Europe/Paris' }, history: { name: true } })
      });
      if (res.ok) { const d = await res.json(); fs.writeFileSync(f, JSON.stringify({ place: i + 1, rs: lb[i].points, history: (d.history || []).map(x => [x.points, Date.parse(x.timestamp)]) })); ok++ }
      else { fail++; console.log('HTTP', res.status, i + 1); if (res.status === 429) await sleep(30000) }
    } catch (e) { fail++; console.log('err', i + 1, e.message) }
    if ((ok + fail) % 25 === 0) console.log('progress', ok + fail, '/', n);
    await sleep(1500);
  }
  console.log('done ok', ok, 'fail', fail);
})();
