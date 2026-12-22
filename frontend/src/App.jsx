import { useEffect, useState } from 'react';
import { api } from './api.js';
import { useLive } from './useLive.js';
import Scoreboard from './Scoreboard.jsx';
import { Feed, Predict, Chat, Leaderboard, Ask, Login } from './Panels.jsx';

const TABS = ['Feed', 'Predict', 'Chat', 'Leaders', 'Ask'];

function savedSession() {
  try {
    const saved = JSON.parse(localStorage.getItem('session'));
    return saved?.token && saved?.user ? saved : null;
  } catch {
    return null;
  }
}

export default function App() {
  const live = useLive();
  const [tab, setTab] = useState('Feed');
  const [session, setSession] = useState(savedSession);
  const [showLogin, setShowLogin] = useState(false);

  useEffect(() => {
    try {
      if (session) localStorage.setItem('session', JSON.stringify(session));
      else localStorage.removeItem('session');
    } catch {
      /* private browsing: stay logged in for this tab only */
    }
  }, [session]);

  // An expired token logs the user out instead of failing forever.
  async function send(path, body) {
    try {
      return await api(path, { body, token: session.token });
    } catch (e) {
      if (e.status === 401) setSession(null);
      throw e;
    }
  }

  const needsLogin = !session && ['Predict', 'Chat', 'Ask'].includes(tab);

  return (
    <main>
      <header>
        <h1>Krikbuzz Live</h1>
        {session ? (
          <button className="link" onClick={() => setSession(null)}>Log out {session.user.name}</button>
        ) : (
          <button className="link" onClick={() => setShowLogin(true)}>Log in</button>
        )}
      </header>

      <Scoreboard balls={live.balls} status={live.status} />

      <nav aria-label="Sections">
        {TABS.map((t) => (
          <button key={t} aria-current={tab === t ? 'page' : undefined}
            onClick={() => { setTab(t); setShowLogin(false); }}>{t}</button>
        ))}
      </nav>

      {showLogin || needsLogin ? (
        !session && <Login onDone={(s) => { setSession(s); setShowLogin(false); }} />
      ) : (
        <>
          {tab === 'Feed' && <Feed balls={live.balls} status={live.status} />}
          {tab === 'Predict' && <Predict next={live.next} send={send} />}
          {tab === 'Chat' && <Chat messages={live.chat} send={send} />}
          {tab === 'Leaders' && <Leaderboard rows={live.leaderboard} setRows={live.setLeaderboard} />}
          {tab === 'Ask' && <Ask send={send} />}
        </>
      )}
    </main>
  );
}
