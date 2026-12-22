export function label(b) {
  if (b.wicket) return 'W';
  if (b.extra === 'wide') return 'Wd';
  if (b.extra === 'noball') return 'Nb';
  return String(b.runs);
}

export default function Scoreboard({ balls, status }) {
  const last = balls.at(-1);
  const thisOver = last
    ? balls.filter((b) => b.game === last.game && b.innings === last.innings && b.over === last.over)
    : [];

  return (
    <section className="board" aria-label="Scoreboard">
      <p className={`status ${status}`} role="status">
        {status === 'live' ? '● Live' : status === 'loading' ? 'Connecting…' : 'Offline, reconnecting…'}
      </p>
      {!last ? (
        <p>Waiting for the first ball…</p>
      ) : (
        <>
          <h2>{last.score.battingTeam}</h2>
          <p className="runs" aria-live="polite" aria-atomic="true">
            {last.score.runs}/{last.score.wickets} <small>({last.score.overs} ov)</small>
          </p>
          <p>
            Run rate {last.score.runRate}
            {last.score.target && ` · Target ${last.score.target}`}
          </p>
          <p>Last ball: {last.bowler} to {last.batter}</p>
          <ol className="over" aria-label="This over">
            {thisOver.map((b) => (
              <li key={b.seq} className={b.wicket ? 'w' : b.runs >= 4 ? 'big' : ''}>{label(b)}</li>
            ))}
          </ol>
        </>
      )}
    </section>
  );
}
