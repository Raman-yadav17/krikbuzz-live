# Krikbuzz Live

A real-time cricket match centre: live scoreboard, ball-by-ball feed, predictions, leaderboard, fan chat and "Ask the match".

Stack: React (Vite), Java 21 with Spring Boot, MySQL, native WebSockets, Groq LLM.

## Run on your computer

You need JDK 21, Maven, Node 22 and MySQL.

Terminal 1 (backend). On Windows PowerShell:

    cd backend
    $env:DB_PASSWORD="your-mysql-password"
    $env:ADMIN_EMAIL="admin@example.com"
    $env:ADMIN_PASSWORD="choose-a-strong-one"
    $env:LLM_API_KEY="your-groq-key"     # optional
    mvn spring-boot:run

On Mac or Linux use `export NAME=value` instead. The database and tables are created automatically.

Terminal 2 (frontend):

    cd frontend
    npm install
    npm run dev

Open http://localhost:5173

## Tests

    cd backend
    mvn test

Uses an in-memory H2 database, so MySQL is not needed.

## Deploy

Deploy the `Dockerfile` to any host that runs a long-lived container (not serverless, because the simulator and WebSockets must stay on).

Set: `DB_URL`, `DB_USER`, `DB_PASSWORD`, `TOKEN_SECRET`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `LLM_API_KEY`.

For TiDB Cloud: `DB_URL=jdbc:mysql://HOST:4000/DATABASE?sslMode=VERIFY_IDENTITY`

If the host sleeps when idle, ping `/api/health` every few minutes with an uptime monitor.

## Settings

| Variable | Default |
|---|---|
| `TICK_MS` | 2500 |
| `LLM_URL` | Groq's OpenAI-compatible endpoint |
| `LLM_MODEL` | `openai/gpt-oss-20b` |

## API

| Method and path | Login | Notes |
|---|---|---|
| GET /api/health | no | |
| POST /api/auth/signup, /api/auth/login | no | returns `token`, `user` |
| GET /api/matches, /api/matches/demo | no | |
| GET /api/matches/demo/balls?since= | no | |
| WS /ws?matchId=demo&since= | no | `ball`, `commentary`, `chat`, `leaderboard` messages |
| POST /api/matches/demo/predictions | yes | `over` is 1-based; 409 if locked or repeated |
| GET /api/matches/demo/leaderboard | no | |
| GET, POST /api/matches/demo/chat | POST only | 429 rate limit, 422 moderation |
| POST /api/matches/demo/ask | yes | `{question}` to `{answer}` |
| POST /api/matches/demo/simulate | admin | bowls one ball immediately |

## Not built yet

Redis scale-out, AI innings summary, push notifications, offline PWA, voice.
