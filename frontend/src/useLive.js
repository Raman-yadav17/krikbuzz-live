import { useEffect, useState } from 'react';
import { api } from './api.js';

const KEEP = 150;

/** Loads recent balls, then streams over WebSocket. Reconnects with the last seq it saw. */
export function useLive() {
  const [balls, setBalls] = useState([]);
  const [next, setNext] = useState(null);
  const [chat, setChat] = useState([]);
  const [leaderboard, setLeaderboard] = useState(null);
  const [status, setStatus] = useState('loading');

  useEffect(() => {
    let socket, timer, lastSeq = 0, stopped = false, delay = 500, loaded = false;

    async function start() {
      try {
        const match = await api('/matches/demo');
        const recent = await api(`/matches/demo/balls?since=${Math.max(0, match.lastSeq - KEEP)}`);
        const history = await api('/matches/demo/chat');
        if (stopped) return;
        setBalls(recent.balls);
        setNext(match.next);
        setChat(history.messages);
        lastSeq = recent.balls.at(-1)?.seq ?? 0;
        loaded = true;
        connect();
      } catch {
        retry();
      }
    }

    function connect() {
      const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
      socket = new WebSocket(`${scheme}://${location.host}/ws?matchId=demo&since=${lastSeq}`);
      socket.onopen = () => {
        delay = 500;
        setStatus('live');
      };
      socket.onmessage = (event) => {
        const msg = JSON.parse(event.data);
        if (msg.type === 'ball') {
          if (msg.seq <= lastSeq) return;
          lastSeq = msg.seq;
          setBalls((list) => [...list, msg].slice(-KEEP));
          if (msg.next) setNext(msg.next);
        } else if (msg.type === 'commentary') {
          setBalls((list) => list.map((b) => (b.seq === msg.seq ? { ...b, commentary: msg.text } : b)));
        } else if (msg.type === 'chat') {
          setChat((list) => [...list, { name: msg.name, text: msg.text }].slice(-100));
        } else if (msg.type === 'leaderboard') {
          setLeaderboard(msg.leaderboard);
        }
      };
      socket.onclose = retry;
    }

    function retry() {
      if (stopped) return;
      setStatus('offline');
      clearTimeout(timer);
      // Random jitter so 100,000 phones do not all reconnect in the same instant.
      timer = setTimeout(loaded ? connect : start, delay + Math.random() * 500);
      delay = Math.min(delay * 2, 10_000);
    }

    start();
    return () => {
      stopped = true;
      clearTimeout(timer);
      socket?.close();
    };
  }, []);

  return { balls, next, chat, leaderboard, setLeaderboard, status };
}
