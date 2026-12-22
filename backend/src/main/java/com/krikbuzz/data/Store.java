package com.krikbuzz.data;

import com.krikbuzz.core.Ball;
import com.krikbuzz.core.OverId;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** All SQL lives here. Values are always passed as ? parameters. */
@Repository
public class Store {
    private final JdbcTemplate db;

    public Store(JdbcTemplate db) { this.db = db; }

    private static final RowMapper<User> USER = (r, n) ->
            new User(r.getLong("id"), r.getString("email"), r.getString("name"), r.getString("role"));

    private static final RowMapper<Ball> BALL = (r, n) -> new Ball(r.getLong("seq"), r.getInt("game_no"),
            r.getInt("innings"), r.getInt("over_no"), r.getInt("ball_no"), r.getInt("runs"), r.getString("extra"),
            r.getInt("extra_runs"), r.getBoolean("is_wicket"), r.getString("batter"), r.getString("non_striker"),
            r.getString("bowler"), r.getInt("total_runs"), r.getInt("total_wickets"), r.getInt("legal_balls"),
            r.getInt("target_runs"), r.getString("commentary"));

    // ---- users

    public long createUser(String email, String name, String hash, String role) {
        var keys = new GeneratedKeyHolder();
        db.update(c -> {
            PreparedStatement s = c.prepareStatement(
                    "INSERT INTO users(email, name, password_hash, role) VALUES (?,?,?,?)", new String[]{"id"});
            s.setString(1, email);
            s.setString(2, name);
            s.setString(3, hash);
            s.setString(4, role);
            return s;
        }, keys);
        return keys.getKey().longValue();
    }

    public void makeAdmin(String email, String hash) {
        db.update("UPDATE users SET role='admin', password_hash=? WHERE email=?", hash, email);
    }

    public Optional<User> userById(long id) {
        return db.query("SELECT * FROM users WHERE id=?", USER, id).stream().findFirst();
    }

    public Optional<User> userByEmail(String email) {
        return db.query("SELECT * FROM users WHERE email=?", USER, email).stream().findFirst();
    }

    public String passwordHash(long id) {
        return db.queryForObject("SELECT password_hash FROM users WHERE id=?", String.class, id);
    }

    // ---- balls

    public void saveBall(String match, Ball b) {
        db.update("INSERT INTO balls VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", match, b.seq(), b.game(),
                b.innings(), b.over(), b.ballNo(), b.runs(), b.extra(), b.extraRuns(), b.wicket(), b.batter(),
                b.nonStriker(), b.bowler(), b.totalRuns(), b.totalWickets(), b.legalBalls(), b.target(),
                b.commentary());
    }

    public void saveCommentary(String match, long seq, String text) {
        db.update("UPDATE balls SET commentary=? WHERE match_id=? AND seq=?", text, match, seq);
    }

    public List<Ball> ballsSince(String match, long seq) {
        return db.query("SELECT * FROM balls WHERE match_id=? AND seq>? ORDER BY seq", BALL, match, seq);
    }

    public List<Ball> gameBalls(String match, int game) {
        return db.query("SELECT * FROM balls WHERE match_id=? AND game_no=? ORDER BY seq", BALL, match, game);
    }

    public Optional<Ball> lastBall(String match) {
        return db.query("SELECT * FROM balls WHERE match_id=? ORDER BY seq DESC LIMIT 1", BALL, match)
                .stream().findFirst();
    }

    /** Keeps the demo match from filling the database. */
    public void deleteGamesUpTo(String match, int game) {
        db.update("DELETE FROM balls WHERE match_id=? AND game_no<=?", match, game);
    }

    // ---- predictions

    public void savePrediction(long userId, String match, OverId o, String bucket) {
        db.update("INSERT INTO predictions(user_id, match_id, game_no, innings, over_no, bucket) VALUES (?,?,?,?,?,?)",
                userId, match, o.game(), o.innings(), o.over(), bucket);
    }

    public List<Map<String, Object>> predictionsFor(String match, OverId o) {
        return db.queryForList("SELECT user_id, bucket FROM predictions "
                + "WHERE match_id=? AND game_no=? AND innings=? AND over_no=?", match, o.game(), o.innings(), o.over());
    }

    public void setPoints(long userId, String match, OverId o, int points) {
        db.update("UPDATE predictions SET points=? WHERE user_id=? AND match_id=? AND game_no=? AND innings=? AND over_no=?",
                points, userId, match, o.game(), o.innings(), o.over());
    }

    public List<Map<String, Object>> leaderboard(String match) {
        return db.query("SELECT u.id, u.name, COALESCE(SUM(p.points),0) AS points, COUNT(p.points) AS played "
                        + "FROM predictions p JOIN users u ON u.id=p.user_id WHERE p.match_id=? "
                        + "GROUP BY u.id, u.name ORDER BY points DESC, played ASC, u.id LIMIT 50",
                (r, n) -> Map.<String, Object>of("rank", n + 1, "userId", r.getLong("id"), "name", r.getString("name"),
                        "points", r.getInt("points"), "played", r.getInt("played")), match);
    }

    // ---- chat

    public void saveChat(String match, User user, String text) {
        db.update("INSERT INTO chat(match_id, user_id, name, body) VALUES (?,?,?,?)", match, user.id(), user.name(), text);
    }

    public List<Map<String, Object>> recentChat(String match) {
        var rows = db.query("SELECT name, body FROM chat WHERE match_id=? ORDER BY id DESC LIMIT 50",
                (r, n) -> Map.<String, Object>of("name", r.getString("name"), "text", r.getString("body")), match);
        return rows.reversed();
    }
}
