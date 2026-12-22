import { useEffect, useState } from 'react';
import { api } from './api.js';
import { label } from './Scoreboard.jsx';

export function Feed({ balls, status }) {
  if (!balls.length) return <p className="note">{status === 'offline' ? 'Cannot reach the match.' : 'No balls yet.'}</p>;
  return (
    <ol className="list" aria-label="Ball by ball, newest first">
      {[...balls].reverse().map((b) => (
        <li key={b.seq}>
          <span className="tag">{b.over - 1}.{b.ball}</span>
          <strong className="result">{label(b)}</strong>
          <span>{b.commentary}</span>
        </li>
      ))}
    </ol>
  );
}

/** Runs one request at a time and keeps its error or success message. */
function useAction() {
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  async function run(action) {
    setBusy(true);
    setMessage('');
    try {
      setMessage((await action()) ?? '');
    } catch (e) {
      setMessage(e.message);
    } finally {
      setBusy(false);
    }
  }
  return { busy, message, run };
}

export function Predict({ next, send }) {
  const { busy, message, run } = useAction();
  if (!next) return <p className="note">Loading the next over…</p>;
  const predict = (bucket) => run(async () => {
    await send('/matches/demo/predictions', { innings: next.innings, over: next.over, bucket });
    return `Saved ${bucket} for innings ${next.innings}, over ${next.over}.`;
  });
  return (
    <section>
      <h2>Runs in over {next.over} (innings {next.innings})?</h2>
      <p className="note">Locks when the over starts. 10 points if right, 3 if one bucket away.</p>
      <div className="row">
        {['0-5', '6-10', '11+'].map((b) => (
          <button key={b} disabled={busy} onClick={() => predict(b)}>{b}</button>
        ))}
      </div>
      <p role="status">{message}</p>
    </section>
  );
}

export function Chat({ messages, send }) {
  const { busy, message, run } = useAction();
  const [text, setText] = useState('');
  const submit = (e) => {
    e.preventDefault();
    run(async () => {
      await send('/matches/demo/chat', { text });
      setText('');
    });
  };
  return (
    <section>
      {messages.length === 0 && <p className="note">No messages yet. Say something!</p>}
      <ul className="list" aria-label="Fan chat, newest first">
        {[...messages].reverse().map((m, i) => (
          <li key={messages.length - i}><strong>{m.name}</strong> <span>{m.text}</span></li>
        ))}
      </ul>
      <p role="alert">{message}</p>
      <form onSubmit={submit} className="row sticky">
        <label className="sr" htmlFor="chat">Message</label>
        <input id="chat" value={text} maxLength={300} onChange={(e) => setText(e.target.value)}
          placeholder="Say something" required />
        <button disabled={busy}>Send</button>
      </form>
    </section>
  );
}

export function Leaderboard({ rows, setRows }) {
  const [error, setError] = useState('');
  useEffect(() => {
    api('/matches/demo/leaderboard').then((d) => setRows(d.leaderboard)).catch((e) => setError(e.message));
  }, [setRows]);
  if (error && !rows) return <p className="note" role="alert">{error}</p>;
  if (!rows) return <p className="note">Loading…</p>;
  if (!rows.length) return <p className="note">No predictions yet. Be the first.</p>;
  return (
    <table>
      <thead><tr><th>#</th><th>Fan</th><th>Points</th></tr></thead>
      <tbody>
        {rows.map((r) => <tr key={r.userId}><td>{r.rank}</td><td>{r.name}</td><td>{r.points}</td></tr>)}
      </tbody>
    </table>
  );
}

export function Ask({ send }) {
  const { busy, message, run } = useAction();
  const [question, setQuestion] = useState('');
  const submit = (e) => {
    e.preventDefault();
    run(async () => (await send('/matches/demo/ask', { question })).answer);
  };
  return (
    <section>
      <h2>Ask the match</h2>
      <form onSubmit={submit} className="row">
        <label className="sr" htmlFor="question">Question</label>
        <input id="question" value={question} maxLength={200} onChange={(e) => setQuestion(e.target.value)}
          placeholder="Who is the top scorer?" required />
        <button disabled={busy}>{busy ? 'Thinking…' : 'Ask'}</button>
      </form>
      <p role="status" className="answer">{message}</p>
    </section>
  );
}

export function Login({ onDone }) {
  const [signup, setSignup] = useState(false);
  const [form, setForm] = useState({ name: '', email: '', password: '' });
  const { busy, message, run } = useAction();
  const field = (key, text, type) => (
    <label>
      {text}
      <input type={type} value={form[key]} required minLength={type === 'password' ? 6 : undefined}
        onChange={(e) => setForm({ ...form, [key]: e.target.value })} />
    </label>
  );
  const submit = (e) => {
    e.preventDefault();
    run(async () => onDone(await api(`/auth/${signup ? 'signup' : 'login'}`, { body: form })));
  };
  return (
    <form onSubmit={submit} className="login">
      <h2>{signup ? 'Create account' : 'Log in to play'}</h2>
      {signup && field('name', 'Name', 'text')}
      {field('email', 'Email', 'email')}
      {field('password', 'Password', 'password')}
      <button disabled={busy}>{signup ? 'Sign up' : 'Log in'}</button>
      <p role="alert">{message}</p>
      <button type="button" className="link" onClick={() => setSignup(!signup)}>
        {signup ? 'I already have an account' : 'New here? Sign up'}
      </button>
    </form>
  );
}
