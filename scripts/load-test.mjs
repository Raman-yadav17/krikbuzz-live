// 50 fans on one match. Usage: node scripts/load-test.mjs [url]   (needs Node 22)
const base = process.argv[2] ?? 'https://krikbuzz-live-dv2m.onrender.com';
const FANS = 50, SECONDS = 60;

const { matches } = await (await fetch(`${base}/api/matches`)).json();
const since = matches[0].lastSeq;
const arrivals = new Map(); // seq -> times each fan received it
let failed = 0;

const sockets = Array.from({ length: FANS }, () => {
  const ws = new WebSocket(`${base.replace(/^http/, 'ws')}/ws?matchId=demo&since=${since}`);
  ws.onmessage = (event) => {
    const msg = JSON.parse(event.data);
    if (msg.type !== 'ball') return;
    if (!arrivals.has(msg.seq)) arrivals.set(msg.seq, []);
    arrivals.get(msg.seq).push(performance.now());
  };
  ws.onerror = () => failed++;
  return ws;
});

setTimeout(() => {
  sockets.forEach((ws) => ws.close());
  // The first and last few balls are skipped: fans were still connecting or closing.
  const seqs = [...arrivals.keys()].sort((a, b) => a - b).slice(3, -2);
  const missed = seqs.filter((s) => arrivals.get(s).length < FANS).length;
  const spread = Math.max(0, ...seqs.map((s) => Math.max(...arrivals.get(s)) - Math.min(...arrivals.get(s))));
  console.log(`balls checked: ${seqs.length}`);
  console.log(`connection errors: ${failed}`);
  console.log(`balls not received by all ${FANS} fans: ${missed}`);
  console.log(`worst gap between first and last fan: ${Math.round(spread)} ms`);
  const pass = seqs.length > 0 && failed === 0 && missed === 0 && spread < 1000;
  console.log(pass ? 'PASS' : 'FAIL');
  process.exit(pass ? 0 : 1);
}, SECONDS * 1000);
