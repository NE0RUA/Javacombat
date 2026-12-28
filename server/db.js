const fs = require('node:fs')
const path = require('node:path')
const { DatabaseSync } = require('node:sqlite')

const DEFAULT_DB_PATH = path.resolve(__dirname, '..', 'data', 'progress.sqlite')

function openDb(dbPath = process.env.JAVACOMBAT_DB_PATH || DEFAULT_DB_PATH) {
  fs.mkdirSync(path.dirname(dbPath), { recursive: true })
  const db = new DatabaseSync(dbPath)
  db.exec(`
    CREATE TABLE IF NOT EXISTS profile (
      id INTEGER PRIMARY KEY CHECK (id = 1),
      name TEXT NOT NULL DEFAULT '见习魔导士',
      avatar TEXT NOT NULL DEFAULT 'char_whale.png',
      level INTEGER NOT NULL DEFAULT 1,
      xp INTEGER NOT NULL DEFAULT 0,
      theme TEXT NOT NULL DEFAULT 'dark',
      sound INTEGER NOT NULL DEFAULT 1,
      onboarded INTEGER NOT NULL DEFAULT 0,
      updated_at INTEGER NOT NULL DEFAULT 0
    );

    CREATE TABLE IF NOT EXISTS question_progress (
      question_id TEXT PRIMARY KEY,
      unit_id INTEGER NOT NULL,
      question_type TEXT NOT NULL,
      is_extension INTEGER NOT NULL DEFAULT 0,
      attempts INTEGER NOT NULL DEFAULT 0,
      correct_count INTEGER NOT NULL DEFAULT 0,
      wrong_count INTEGER NOT NULL DEFAULT 0,
      last_correct INTEGER NOT NULL DEFAULT 0,
      used_hint INTEGER NOT NULL DEFAULT 0,
      box INTEGER NOT NULL DEFAULT 0,
      ease REAL NOT NULL DEFAULT 2.5,
      interval_days REAL NOT NULL DEFAULT 0,
      next_review_at INTEGER NOT NULL DEFAULT 0,
      status TEXT NOT NULL DEFAULT 'new',
      updated_at INTEGER NOT NULL DEFAULT 0
    );

    CREATE TABLE IF NOT EXISTS level_progress (
      item_id TEXT PRIMARY KEY,
      kind TEXT NOT NULL,
      unit_id INTEGER NOT NULL,
      is_extension INTEGER NOT NULL DEFAULT 0,
      passed INTEGER NOT NULL DEFAULT 0,
      stars INTEGER NOT NULL DEFAULT 0,
      best_tier INTEGER NOT NULL DEFAULT 1,
      attempts INTEGER NOT NULL DEFAULT 0,
      last_code TEXT NOT NULL DEFAULT '',
      updated_at INTEGER NOT NULL DEFAULT 0
    );

    CREATE TABLE IF NOT EXISTS exam_attempts (
      id INTEGER PRIMARY KEY AUTOINCREMENT,
      paper_id TEXT NOT NULL,
      title TEXT NOT NULL,
      score REAL NOT NULL,
      total_points REAL NOT NULL,
      correct_count INTEGER NOT NULL,
      total_questions INTEGER NOT NULL,
      wrong_ids_json TEXT NOT NULL DEFAULT '[]',
      duration_sec INTEGER NOT NULL DEFAULT 0,
      created_at INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS micro_favorites (
      card_id TEXT PRIMARY KEY,
      unit_id INTEGER NOT NULL,
      created_at INTEGER NOT NULL
    );
  `)

  const existing = db.prepare('SELECT id, avatar FROM profile WHERE id = 1').get()
  if (!existing) {
    db.prepare('INSERT INTO profile (id, updated_at) VALUES (1, ?)').run(Date.now())
  } else if (!existing.avatar || /^duck_|^boss_dragon\.png$/i.test(existing.avatar)) {
    db.prepare("UPDATE profile SET avatar = 'char_whale.png', updated_at = ? WHERE id = 1").run(Date.now())
  }
  return db
}

function levelFromXp(xp) {
  return Math.max(1, Math.floor(Math.sqrt(Math.max(0, xp) / 120)) + 1)
}

function awardXp(db, amount) {
  const row = db.prepare('SELECT xp, level FROM profile WHERE id = 1').get()
  const newXp = (row?.xp || 0) + Math.max(0, Math.round(amount))
  const newLevel = levelFromXp(newXp)
  db.prepare('UPDATE profile SET xp = ?, level = ?, updated_at = ? WHERE id = 1').run(newXp, newLevel, Date.now())
  return { xp: newXp, level: newLevel, leveledUp: newLevel > (row?.level || 1), gained: amount }
}

module.exports = { openDb, awardXp, levelFromXp }
