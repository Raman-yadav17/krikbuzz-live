CREATE TABLE IF NOT EXISTS users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(190) NOT NULL UNIQUE,
  name VARCHAR(60) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  role VARCHAR(10) NOT NULL
);
CREATE TABLE IF NOT EXISTS balls (
  match_id VARCHAR(20) NOT NULL,
  seq BIGINT NOT NULL,
  game_no INT NOT NULL,
  innings INT NOT NULL,
  over_no INT NOT NULL,
  ball_no INT NOT NULL,
  runs INT NOT NULL,
  extra VARCHAR(10),
  extra_runs INT NOT NULL,
  is_wicket BOOLEAN NOT NULL,
  batter VARCHAR(40) NOT NULL,
  non_striker VARCHAR(40) NOT NULL,
  bowler VARCHAR(40) NOT NULL,
  total_runs INT NOT NULL,
  total_wickets INT NOT NULL,
  legal_balls INT NOT NULL,
  target_runs INT NOT NULL,
  commentary VARCHAR(250),
  PRIMARY KEY (match_id, seq)
);
CREATE TABLE IF NOT EXISTS predictions (
  user_id BIGINT NOT NULL,
  match_id VARCHAR(20) NOT NULL,
  game_no INT NOT NULL,
  innings INT NOT NULL,
  over_no INT NOT NULL,
  bucket VARCHAR(5) NOT NULL,
  points INT,
  PRIMARY KEY (user_id, match_id, game_no, innings, over_no)
);
CREATE TABLE IF NOT EXISTS chat (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  match_id VARCHAR(20) NOT NULL,
  user_id BIGINT NOT NULL,
  name VARCHAR(60) NOT NULL,
  body VARCHAR(300) NOT NULL
);
