CREATE TABLE IF NOT EXISTS users (
  id               SERIAL PRIMARY KEY,
  name             TEXT NOT NULL,
  email            TEXT NOT NULL UNIQUE,
  password_hash    TEXT NOT NULL,
  telegram_chat_id TEXT,
  created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Uma "conexão" da Pluggy (um banco ligado via Meu Pluggy)
CREATE TABLE IF NOT EXISTS items (
  id            TEXT PRIMARY KEY,
  user_id       INT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  label         TEXT,
  last_sync_at  TIMESTAMPTZ,
  last_error    TEXT,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS accounts (
  id            TEXT PRIMARY KEY,
  item_id       TEXT NOT NULL REFERENCES items(id) ON DELETE CASCADE,
  user_id       INT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  name          TEXT NOT NULL,
  type          TEXT NOT NULL,          -- BANK | CREDIT
  subtype       TEXT,
  number        TEXT,
  balance       NUMERIC(14,2) NOT NULL DEFAULT 0,
  credit_limit  NUMERIC(14,2),
  available_credit NUMERIC(14,2),
  updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- amount é sempre com sinal: negativo = saída, positivo = entrada
CREATE TABLE IF NOT EXISTS transactions (
  id               TEXT PRIMARY KEY,
  user_id          INT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  account_id       TEXT NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
  date             DATE NOT NULL,
  description      TEXT NOT NULL,
  amount           NUMERIC(14,2) NOT NULL,
  merchant         TEXT,
  pluggy_category  TEXT,
  category         TEXT,
  category_source  TEXT,               -- user | rule | ai | pluggy
  status           TEXT,
  created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS transactions_user_date ON transactions (user_id, date DESC);

-- Quando você corrige uma categoria, o app lembra para as próximas
CREATE TABLE IF NOT EXISTS rules (
  user_id   INT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  key       TEXT NOT NULL,
  category  TEXT NOT NULL,
  PRIMARY KEY (user_id, key)
);

CREATE TABLE IF NOT EXISTS alerts (
  id          SERIAL PRIMARY KEY,
  user_id     INT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  key         TEXT NOT NULL,
  kind        TEXT NOT NULL,
  title       TEXT NOT NULL,
  body        TEXT NOT NULL,
  read        BOOLEAN NOT NULL DEFAULT false,
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (user_id, key)
);
