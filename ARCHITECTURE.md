# Architecture

```mermaid
flowchart LR
    Web[React app] -- REST --> API[Spring Boot API]
    Hub[WebSocket hub] -- balls, chat --> Web
    Sim[Simulator, every 2.5 s] --> DB[(MySQL / TiDB)]
    Sim --> Hub
    API --> DB
    Sim -. background .-> LLM[Groq LLM]
    API -. moderation, category .-> LLM
```

## One ball
1. `MatchState.next` creates the ball.
2. It is saved with the next `seq` and a template commentary line.
3. The in-memory state is updated and `Hub` queues the ball for every fan.
4. If an over ended, predictions are scored.
5. In the background the LLM writes a better line, sent as a `commentary` message.

Each ball stores the score after it, so clients never add up runs themselves.
After a restart the current innings is rebuilt by replaying its balls.

## How a reconnecting fan gets missed balls
The client remembers the last `seq` and sends it as `since`. The server registers the fan for live balls first, then reads `seq > since` from the database, sends those, then drains the queue and skips any `seq` already sent. Balls are saved before they are broadcast, so there is no gap.

## How the AI is stopped from inventing stats
- Ask: Java computes every answer from stored balls. The LLM can only choose a category from a fixed list. Anything else is refused.
- Commentary: the LLM receives only that ball's facts, and a line containing a number not in those facts is thrown away. This check covers digits only, not names or numbers written as words.
- Moderation: a word list, then the LLM. If the LLM is down, only the word list applies.

## What breaks first at 100,000 fans
1. The single server: connections, memory for queues and bandwidth (100,000 fans every 2.5 s is 40,000 messages per second before chat).
2. Chat: every message goes to every fan, so traffic grows with fans times messages.
3. Reconnect storms: each reconnect queries the database.
4. The leaderboard query adds up all predictions each over.

Fixes: run several WebSocket servers behind a load balancer with one separate simulator publishing through Redis pub/sub; cache recent balls in memory or Redis for replay; batch and sample chat; keep running point totals.

## Limits
- One instance only: state, rate limits and fan-out are in memory.
- Only the last 20 simulated games are kept, so `since=0` returns those.
- Free LLM quotas are smaller than one call per ball all day. When a call fails, the template line stays. No calls are made when nobody is connected.

## Data model

| Table | Key | Holds |
|---|---|---|
| `users` | `id`, unique `email` | name, password hash, role |
| `balls` | (`match_id`, `seq`) | the delivery, the score after it, commentary |
| `predictions` | (`user_id`, `match_id`, `game_no`, `innings`, `over_no`) | bucket, points |
| `chat` | `id` | user, name, message |

The primary keys enforce one ball per `seq` and one prediction per fan per over. `game_no` counts how many times the demo match has looped.

## Trade-offs

| Choice | Gain | Cost |
|---|---|---|
| Plain SQL with JdbcTemplate | Few layers, every query visible | SQL written by hand |
| Score stored on every ball | Clients never calculate totals | Some repeated data |
| Native WebSocket, one queue per fan | A slow phone does not delay others | Fan-out works on one server only |
| Template line first, AI line later | The feed never waits for the LLM | A line can change after it appears |
| Java computes Ask answers | No invented numbers | Only supported question types |
| Moderation falls back to a word list | Chat works if the LLM is down | Weaker filtering then |
| Free hosting | No cost | Small server that can restart or sleep |
