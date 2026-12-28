const fs = require('node:fs')
const http = require('node:http')
const path = require('node:path')
const express = require('express')
const cors = require('cors')
const { openDb, awardXp } = require('./db')
const { explainWrongChoice } = require('./optionAnalyzer')
const APP_VERSION = (() => {
  try {
    return JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'package.json'), 'utf8')).version || '1.2.1'
  } catch {
    return '1.2.1'
  }
})()
const { scheduleReview, computeRadar } = require('./fsrs')
const { judgeCode } = require('./judge/jdkRunner')

const STUDIO_DIR = path.resolve(__dirname, '..')
const DATA_DIR = path.join(STUDIO_DIR, 'data')
const MEDIA_DIR = path.join(DATA_DIR, 'media')

function resolveAssetsDir() {
  if (process.env.JAVACOMBAT_ASSETS_DIR && fs.existsSync(process.env.JAVACOMBAT_ASSETS_DIR)) {
    return process.env.JAVACOMBAT_ASSETS_DIR
  }
  const bundled = path.join(STUDIO_DIR, 'assets', 'coco-assets')
  if (fs.existsSync(bundled)) return bundled
  const relocated = path.resolve(STUDIO_DIR, '..', 'Codecombat', 'app', 'assets', 'images')
  if (fs.existsSync(relocated)) return relocated
  return path.resolve(STUDIO_DIR, '..', 'app', 'assets', 'images')
}

const COCO_ASSETS_DIR = resolveAssetsDir()
const MOBILE_ART_DIR = path.join(STUDIO_DIR, 'assets', 'mobile-art')
const CLIENT_DIST = path.join(STUDIO_DIR, 'client', 'dist')

function loadJson(file) {
  return JSON.parse(fs.readFileSync(path.join(DATA_DIR, file), 'utf8'))
}

function normalizeAnswer(val) {
  return String(val ?? '')
    .trim()
    .replace(/！/g, '!')
    .replace(/；/g, ';')
    .replace(/：/g, ':')
    .replace(/，/g, ',')
    .replace(/（/g, '(')
    .replace(/）/g, ')')
    .replace(/\s+/g, ' ')
    .toLowerCase()
}

function gradeQuestion(q, userAnswer) {
  if (q.type === 'mcq' || q.type === 'bug_hunt') {
    return String(userAnswer || '').trim().toUpperCase() === String(q.answer || '').trim().toUpperCase()
  }
  if (q.type === 'tf') {
    const str = String(userAnswer).trim().toLowerCase()
    const userBool = (userAnswer === true || str === 'true' || str === 't' || str === '√' || str === '对' || str === '正确')
    const userFalse = (userAnswer === false || str === 'false' || str === 'f' || str === '×' || str === '错' || str === '错误')
    if (!userBool && !userFalse) return false
    return userBool === Boolean(q.answer)
  }
  if (q.type === 'fill' || q.type === 'code_trace') {
    const uNorm = normalizeAnswer(userAnswer)
    const uNoSpace = uNorm.replace(/\s+/g, '')
    const targets = [q.answer, ...(q.acceptedAnswers || [])].filter(Boolean)
    return targets.some(t => {
      const tn = normalizeAnswer(t)
      return uNorm === tn || uNoSpace === tn.replace(/\s+/g, '')
    })
  }
  if (q.type === 'short_answer') {
    const text = normalizeAnswer(userAnswer)
    const kws = (q.keywords || []).map(k => normalizeAnswer(k))
    if (!kws.length) return text.length >= 4
    const hits = kws.filter(k => text.includes(k)).length
    return hits >= Math.min(2, kws.length)
  }
  return Boolean(userAnswer)
}

function createApp(dbPath) {
  const db = openDb(dbPath)
  const app = express()
  app.use(cors())
  app.use(express.json({ limit: '2mb' }))

  // Health check for single-instance launcher
  app.get('/api/health', (_req, res) => {
    res.json({ ok: true, app: 'JavaCombat', version: APP_VERSION })
  })

  // Static mounts
  app.use('/media', express.static(MEDIA_DIR))
  if (fs.existsSync(MOBILE_ART_DIR)) {
    app.use('/mobile-art', express.static(MOBILE_ART_DIR))
  }
  if (fs.existsSync(COCO_ASSETS_DIR)) {
    app.use('/coco-assets', express.static(COCO_ASSETS_DIR))
  }

  function getProgressMap() {
    const rows = db.prepare('SELECT * FROM question_progress').all()
    return new Map(rows.map(r => [r.question_id, r]))
  }
  function getLevelMap() {
    const rows = db.prepare('SELECT * FROM level_progress').all()
    return new Map(rows.map(r => [r.item_id, r]))
  }
  function getDueQuestions(now = Date.now()) {
    const allQ = loadJson('question-bank.json')
    const pMap = getProgressMap()
    const due = []
    for (const q of allQ) {
      const p = pMap.get(q.id)
      if (!p) continue
      const isDue = p.status === 'review' || (p.next_review_at > 0 && p.next_review_at <= now)
      if (isDue) due.push({ ...q, progress: p })
    }
    due.sort((a, b) => (a.progress.next_review_at || 0) - (b.progress.next_review_at || 0))
    return due
  }

  function buildCardIndex() {
    const cur = loadJson('curriculum.json')
    const byId = new Map()
    const firstByUnit = new Map()
    for (const unit of [...cur.mainline, ...cur.extensions]) {
      for (const card of (unit.cards || [])) {
        const entry = { card, unit }
        if (card.id) byId.set(card.id, entry)
        if (!firstByUnit.has(unit.id)) firstByUnit.set(unit.id, entry)
      }
    }
    return { byId, firstByUnit }
  }
  function getFavoriteCardIds() {
    return db.prepare('SELECT card_id FROM micro_favorites ORDER BY created_at DESC').all().map(r => r.card_id)
  }

  app.get('/api/bootstrap', (_req, res) => {
    const profile = db.prepare('SELECT * FROM profile WHERE id = 1').get()
    const allQ = loadJson('question-bank.json')
    const pMap = getProgressMap()
    const lMap = getLevelMap()
    const radar = computeRadar(allQ, pMap, lMap)
    const dueCount = getDueQuestions().length
    const examsCount = db.prepare('SELECT COUNT(*) as c FROM exam_attempts').get().c
    const favoriteCardIds = getFavoriteCardIds()
    res.json({
      profile,
      dueCount,
      examsCount,
      totalQuestions: allQ.length,
      readiness: radar.overallReadiness,
      labsPassed: radar.labsPassed,
      favoriteCardIds,
      arenasPassed: radar.arenasPassed,
    })
  })

  app.patch('/api/profile', (req, res) => {
    const { name, avatar, theme, sound, onboarded } = req.body || {}
    const cur = db.prepare('SELECT * FROM profile WHERE id = 1').get()
    const next = {
      name: typeof name === 'string' && name.trim() ? name.trim().slice(0, 24) : cur.name,
      avatar: typeof avatar === 'string' && /^[a-z0-9_.-]+\.(png|webp|svg)$/i.test(avatar) ? avatar : cur.avatar,
      theme: theme === 'light' || theme === 'dark' ? theme : cur.theme,
      sound: typeof sound === 'boolean' ? (sound ? 1 : 0) : (typeof sound === 'number' ? (sound ? 1 : 0) : cur.sound),
      onboarded: typeof onboarded === 'boolean' ? (onboarded ? 1 : 0) : (typeof onboarded === 'number' ? (onboarded ? 1 : 0) : cur.onboarded),
    }
    db.prepare('UPDATE profile SET name=?, avatar=?, theme=?, sound=?, onboarded=?, updated_at=? WHERE id = 1')
      .run(next.name, next.avatar, next.theme, next.sound, next.onboarded, Date.now())
    res.json(db.prepare('SELECT * FROM profile WHERE id = 1').get())
  })

  app.get('/api/curriculum', (_req, res) => {
    const curriculum = loadJson('curriculum.json')
    const allQ = loadJson('question-bank.json')
    const pMap = getProgressMap()
    const lMap = getLevelMap()
    const radar = computeRadar(allQ, pMap, lMap)
    const unitMastery = new Map(radar.units.map(u => [u.unitId, u.mastery]))

    const enrich = (u) => {
      const doneLabs = (u.labIds || []).filter(id => lMap.get(id)?.passed).length
      const doneArenas = (u.arenaIds || []).filter(id => lMap.get(id)?.passed).length
      const qIds = u.questionIds || []
      const doneQs = qIds.filter(id => (pMap.get(id)?.attempts || 0) > 0).length
      const mastery = unitMastery.has(u.id)
        ? unitMastery.get(u.id)
        : (qIds.length > 0 ? Math.round((qIds.filter(id => pMap.get(id)?.last_correct).length / qIds.length) * 100) : 0)
      return {
        ...u,
        mastery,
        doneQuestions: doneQs,
        doneLabs,
        doneArenas,
      }
    }

    res.json({
      mainline: curriculum.mainline.map(enrich),
      extensions: curriculum.extensions.map(enrich),
      overallReadiness: radar.overallReadiness,
    })
  })

  app.get('/api/questions', (req, res) => {
    const { unitId, type, mode = 'campaign', includeExtension = 'true' } = req.query
    let items = loadJson('question-bank.json')
    if (unitId !== undefined && unitId !== '') {
      const uid = Number(unitId)
      items = items.filter(q => q.unitId === uid)
    }
    if (type) items = items.filter(q => q.type === type)
    if (includeExtension === 'false') items = items.filter(q => !q.isExtension)

    if (mode === 'campaign') {
      const seen = new Set()
      items = items.filter(q => {
        if (!q.variantGroupId) return true
        if (seen.has(q.variantGroupId)) return false
        seen.add(q.variantGroupId)
        return true
      })
    }

    const pMap = getProgressMap()
    res.json(items.map(q => ({ ...q, progress: pMap.get(q.id) || null })))
  })

  app.get('/api/papers', (_req, res) => {
    const papers = loadJson('papers.json')
    const attempts = db.prepare('SELECT * FROM exam_attempts ORDER BY created_at DESC').all()
    const bestByPaper = new Map()
    for (const a of attempts) {
      const cur = bestByPaper.get(a.paper_id)
      if (!cur || a.score > cur.score) bestByPaper.set(a.paper_id, a)
    }
    res.json(papers.map(p => ({
      ...p,
      questionCount: p.questionIds.length,
      bestAttempt: bestByPaper.get(p.id) || null,
    })))
  })

  app.get('/api/papers/:id', (req, res) => {
    const papers = loadJson('papers.json')
    const paper = papers.find(p => p.id === req.params.id)
    if (!paper) return res.status(404).json({ error: 'Paper not found' })
    const qMap = new Map(loadJson('question-bank.json').map(q => [q.id, q]))
    const questions = paper.questionIds.map(id => qMap.get(id)).filter(Boolean)
    res.json({ ...paper, questions })
  })

  app.get('/api/labs', (req, res) => {
    const { unitId } = req.query
    let labs = loadJson('labs.json')
    if (unitId !== undefined && unitId !== '') labs = labs.filter(l => l.unitId === Number(unitId))
    const lMap = getLevelMap()
    res.json(labs.map(l => ({ ...l, progress: lMap.get(l.id) || null })))
  })

  app.get('/api/labs/:id', (req, res) => {
    const labs = loadJson('labs.json')
    const lab = labs.find(l => l.id === req.params.id)
    if (!lab) return res.status(404).json({ error: 'Lab not found' })
    const lMap = getLevelMap()
    res.json({ ...lab, progress: lMap.get(lab.id) || null })
  })

  app.get('/api/arena-levels', (req, res) => {
    const { unitId } = req.query
    let levels = loadJson('arena-levels.json')
    if (unitId !== undefined && unitId !== '') levels = levels.filter(l => l.unitId === Number(unitId))
    const lMap = getLevelMap()
    res.json(levels.map(l => ({ ...l, progress: lMap.get(l.id) || null })))
  })

  app.get('/api/arena-levels/:id', (req, res) => {
    const levels = loadJson('arena-levels.json')
    const level = levels.find(l => l.id === req.params.id)
    if (!level) return res.status(404).json({ error: 'Arena level not found' })
    const lMap = getLevelMap()
    res.json({ ...level, progress: lMap.get(level.id) || null })
  })

  app.post('/api/judge', async (req, res) => {
    try {
      const { mode, code, levelId, labId, stdin = '', tier = 2, launchDesktop = false } = req.body || {}
      const result = await judgeCode({ mode, code, levelId, labId, stdin, launchDesktop })
      let reward = null

      if (result.passed && !launchDesktop) {
        const itemId = levelId || labId
        if (itemId) {
          const prev = db.prepare('SELECT * FROM level_progress WHERE item_id = ?').get(itemId)
          const isArena = Boolean(levelId)
          const sourceItem = isArena
            ? loadJson('arena-levels.json').find(l => l.id === levelId)
            : loadJson('labs.json').find(l => l.id === labId)
          const unitId = sourceItem?.unitId || 1
          const isExt = sourceItem?.isExtension ? 1 : 0
          const newStars = Math.max(prev?.stars || 0, result.stars || (tier >= 3 ? 3 : (tier === 2 ? 2 : 1)))
          const bestTier = Math.max(prev?.best_tier || 0, Number(tier) || 1)
          const attempts = (prev?.attempts || 0) + 1
          const xpBase = sourceItem?.xp || 80
          const xpGain = prev?.passed ? 15 : Math.round(xpBase * (tier >= 3 ? 1.5 : (tier === 2 ? 1.0 : 0.75)))

          db.prepare(`
            INSERT INTO level_progress (item_id, kind, unit_id, is_extension, passed, stars, best_tier, attempts, last_code, updated_at)
            VALUES (?, ?, ?, ?, 1, ?, ?, ?, ?, ?)
            ON CONFLICT(item_id) DO UPDATE SET
              passed = 1,
              stars = excluded.stars,
              best_tier = excluded.best_tier,
              attempts = excluded.attempts,
              last_code = excluded.last_code,
              updated_at = excluded.updated_at
          `).run(itemId, isArena ? 'arena' : 'lab', unitId, isExt, newStars, bestTier, attempts, String(code || '').slice(0, 12000), Date.now())

          reward = awardXp(db, xpGain)
        }
      } else if ((levelId || labId) && !launchDesktop) {
        const itemId = levelId || labId
        const isArena = Boolean(levelId)
        const prev = db.prepare('SELECT * FROM level_progress WHERE item_id = ?').get(itemId)
        const sourceItem = isArena
          ? loadJson('arena-levels.json').find(l => l.id === levelId)
          : loadJson('labs.json').find(l => l.id === labId)
        db.prepare(`
          INSERT INTO level_progress (item_id, kind, unit_id, is_extension, passed, stars, best_tier, attempts, last_code, updated_at)
          VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
          ON CONFLICT(item_id) DO UPDATE SET attempts = excluded.attempts, last_code = excluded.last_code, updated_at = excluded.updated_at
        `).run(itemId, isArena ? 'arena' : 'lab', sourceItem?.unitId || 1, sourceItem?.isExtension ? 1 : 0, prev?.passed || 0, prev?.stars || 0, prev?.best_tier || 1, (prev?.attempts || 0) + 1, String(code || '').slice(0, 12000), Date.now())
      }

      res.json({ ...result, reward })
    } catch (err) {
      res.status(500).json({ ok: false, passed: false, error: err.message })
    }
  })

  app.post('/api/progress/answer', (req, res) => {
    const { questionId, answer, usedHint = false, selfRating = null, forceCorrect = null } = req.body || {}
    const allQ = loadJson('question-bank.json')
    const q = allQ.find(x => x.id === questionId)
    if (!q) return res.status(404).json({ error: 'Question not found' })

    const correct = typeof forceCorrect === 'boolean' ? forceCorrect : gradeQuestion(q, answer)
    const prev = db.prepare('SELECT * FROM question_progress WHERE question_id = ?').get(questionId)
    const next = scheduleReview(prev, { correct, usedHint, selfRating })

    db.prepare(`
      INSERT INTO question_progress (
        question_id, unit_id, question_type, is_extension,
        attempts, correct_count, wrong_count, last_correct, used_hint,
        box, ease, interval_days, next_review_at, status, updated_at
      ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
      ON CONFLICT(question_id) DO UPDATE SET
        attempts = excluded.attempts,
        correct_count = excluded.correct_count,
        wrong_count = excluded.wrong_count,
        last_correct = excluded.last_correct,
        used_hint = excluded.used_hint,
        box = excluded.box,
        ease = excluded.ease,
        interval_days = excluded.interval_days,
        next_review_at = excluded.next_review_at,
        status = excluded.status,
        updated_at = excluded.updated_at
    `).run(
      q.id, q.unitId, q.type, q.isExtension ? 1 : 0,
      next.attempts, next.correct_count, next.wrong_count, next.last_correct, next.used_hint,
      next.box, next.ease, next.interval_days, next.next_review_at, next.status, next.updated_at
    )

    const xpGain = correct ? (usedHint ? 8 : 20) : 4
    const reward = awardXp(db, xpGain)
    const { byId, firstByUnit } = buildCardIndex()
    const kpEntry = (q.kpId && byId.get(q.kpId)) || firstByUnit.get(q.unitId) || null
    const kpCard = kpEntry ? {
      id: kpEntry.card.id,
      unitId: kpEntry.unit.id,
      unitTitle: kpEntry.unit.title,
      title: kpEntry.card.title,
      examTag: kpEntry.card.examTag || '',
      plainExplain: kpEntry.card.plainExplain || '',
      trap: kpEntry.card.trap || '',
    } : null
    const wrongReason = correct ? '' : explainWrongChoice(q, answer)
    res.json({
      correct,
      expected: q.answer,
      selectedAnswer: answer,
      wrongReason,
      explanation: q.explanation,
      kpCard,
      keywords: q.keywords || [],
      progress: next,
      reward,
    })
  })

  app.get('/api/grimoire/due', (req, res) => {
    const { unitId, type } = req.query
    let due = getDueQuestions()
    if (unitId !== undefined && unitId !== '') due = due.filter(q => q.unitId === Number(unitId))
    if (type) due = due.filter(q => q.type === type)
    res.json(due)
  })

  app.post('/api/grimoire/clear', (_req, res) => {
    const now = Date.now()
    db.prepare(`
      DELETE FROM question_progress
      WHERE (wrong_count > 0 OR status = 'review' OR (next_review_at > 0 AND next_review_at <= ?))
        AND correct_count = 0
    `).run(now)
    db.prepare(`
      UPDATE question_progress
      SET wrong_count = 0, used_hint = 0, status = 'mastered', next_review_at = 0, updated_at = ?
      WHERE wrong_count > 0 OR status = 'review' OR (next_review_at > 0 AND next_review_at <= ?)
    `).run(now, now)
    res.json({ ok: true, dueCount: 0 })
  })

  app.get('/api/grimoire/wrong-kps', (_req, res) => {
    const allQ = loadJson('question-bank.json')
    const qMap = new Map(allQ.map(q => [q.id, q]))
    const { byId, firstByUnit } = buildCardIndex()
    const rows = db.prepare('SELECT * FROM question_progress WHERE wrong_count > 0').all()
    const groups = new Map()
    let totalWrongEvents = 0

    for (const row of rows) {
      const q = qMap.get(row.question_id)
      if (!q) continue
      const entry = (q.kpId && byId.get(q.kpId)) || firstByUnit.get(q.unitId)
      if (!entry) continue
      const kpId = entry.card.id || `u${entry.unit.id}-default`
      totalWrongEvents += row.wrong_count
      if (!groups.has(kpId)) {
        groups.set(kpId, {
          kpId,
          unitId: entry.unit.id,
          unitTitle: entry.unit.title,
          templeName: entry.unit.templeName,
          badgeColor: entry.unit.badgeColor,
          totalWrongCount: 0,
          wrongQuestionCount: 0,
          card: entry.card,
          questions: [],
        })
      }
      const g = groups.get(kpId)
      g.totalWrongCount += row.wrong_count
      g.wrongQuestionCount += 1
      g.questions.push({
        id: q.id,
        type: q.type,
        stem: q.stem,
        options: q.options || [],
        images: q.images || [],
        wrongCount: row.wrong_count,
        answer: q.answer,
        explanation: q.explanation,
      })
    }

    const items = Array.from(groups.values())
    for (const g of items) {
      g.questions.sort((a, b) => b.wrongCount - a.wrongCount)
    }
    items.sort((a, b) => (b.totalWrongCount - a.totalWrongCount) || (b.wrongQuestionCount - a.wrongQuestionCount))
    res.json({ totalWrongEvents, totalKps: items.length, items })
  })

  app.get('/api/favorites/cards', (_req, res) => {
    const { byId } = buildCardIndex()
    const rows = db.prepare('SELECT * FROM micro_favorites ORDER BY created_at DESC').all()
    const items = []
    for (const r of rows) {
      const entry = byId.get(r.card_id)
      if (!entry) continue
      items.push({
        cardId: r.card_id,
        unitId: entry.unit.id,
        unitTitle: entry.unit.title,
        templeName: entry.unit.templeName,
        badgeColor: entry.unit.badgeColor,
        card: entry.card,
        createdAt: r.created_at,
      })
    }
    res.json({ cardIds: rows.map(r => r.card_id), items })
  })

  app.post('/api/favorites/cards/toggle', (req, res) => {
    const { cardId, unitId } = req.body || {}
    if (!cardId || typeof cardId !== 'string') {
      return res.status(400).json({ error: 'cardId is required' })
    }
    const { byId } = buildCardIndex()
    const entry = byId.get(cardId)
    if (!entry) {
      return res.status(404).json({ error: 'Card not found' })
    }
    const existing = db.prepare('SELECT card_id FROM micro_favorites WHERE card_id = ?').get(cardId)
    let favorited = false
    if (existing) {
      db.prepare('DELETE FROM micro_favorites WHERE card_id = ?').run(cardId)
      favorited = false
    } else {
      db.prepare('INSERT INTO micro_favorites (card_id, unit_id, created_at) VALUES (?, ?, ?)')
        .run(cardId, Number(unitId ?? entry.unit.id), Date.now())
      favorited = true
    }
    res.json({ ok: true, favorited, cardId, favoriteCardIds: getFavoriteCardIds() })
  })

  app.post('/api/exams/submit', (req, res) => {
    const { paperId, answers = {}, durationSec = 0 } = req.body || {}
    const papers = loadJson('papers.json')
    const paper = papers.find(p => p.id === paperId)
    if (!paper) return res.status(404).json({ error: 'Paper not found' })
    const qMap = new Map(loadJson('question-bank.json').map(q => [q.id, q]))

    let correctCount = 0
    const details = []
    const wrongIds = []

    for (const qid of paper.questionIds) {
      const q = qMap.get(qid)
      if (!q) continue
      const ua = answers[qid]
      const isCoding = q.type === 'coding'
      const correct = isCoding ? Boolean(ua === 'done') : gradeQuestion(q, ua)
      if (correct) correctCount += 1
      else wrongIds.push(qid)

      // Automatically record result into Grimoire FSRS scheduler
      const prev = db.prepare('SELECT * FROM question_progress WHERE question_id = ?').get(qid)
      const next = scheduleReview(prev, { correct, usedHint: false })
      db.prepare(`
        INSERT INTO question_progress (
          question_id, unit_id, question_type, is_extension,
          attempts, correct_count, wrong_count, last_correct, used_hint,
          box, ease, interval_days, next_review_at, status, updated_at
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT(question_id) DO UPDATE SET
          attempts = excluded.attempts, correct_count = excluded.correct_count,
          wrong_count = excluded.wrong_count, last_correct = excluded.last_correct,
          box = excluded.box, ease = excluded.ease, interval_days = excluded.interval_days,
          next_review_at = excluded.next_review_at, status = excluded.status, updated_at = excluded.updated_at
      `).run(
        q.id, q.unitId, q.type, q.isExtension ? 1 : 0,
        next.attempts, next.correct_count, next.wrong_count, next.last_correct, next.used_hint,
        next.box, next.ease, next.interval_days, next.next_review_at, next.status, next.updated_at
      )

      details.push({
        id: q.id,
        type: q.type,
        unitId: q.unitId,
        stem: q.stem,
        userAnswer: ua ?? null,
        expected: q.answer,
        correct,
        explanation: q.explanation,
      })
    }

    const total = paper.questionIds.length
    const score = total > 0 ? Math.round((correctCount / total) * 100) : 0
    db.prepare(`
      INSERT INTO exam_attempts (paper_id, title, score, total_points, correct_count, total_questions, wrong_ids_json, duration_sec, created_at)
      VALUES (?, ?, ?, 100, ?, ?, ?, ?, ?)
    `).run(paper.id, paper.title, score, correctCount, total, JSON.stringify(wrongIds), Math.round(durationSec), Date.now())

    const reward = awardXp(db, 30 + correctCount * 5)
    res.json({ paperId: paper.id, title: paper.title, score, correctCount, totalQuestions: total, wrongIds, details, reward })
  })

  app.get('/api/stats/radar', (_req, res) => {
    const allQ = loadJson('question-bank.json')
    const pMap = getProgressMap()
    const lMap = getLevelMap()
    const radar = computeRadar(allQ, pMap, lMap)
    const examHistory = db.prepare('SELECT * FROM exam_attempts ORDER BY created_at DESC LIMIT 20').all()
    res.json({ ...radar, examHistory })
  })

  // Serve built Vue SPA if present
  if (fs.existsSync(CLIENT_DIST)) {
    app.use(express.static(CLIENT_DIST))
    app.use((req, res, next) => {
      if (req.method === 'GET' && !req.path.startsWith('/api/') && !req.path.startsWith('/media/') && !req.path.startsWith('/coco-assets/') && !req.path.startsWith('/mobile-art/')) {
        return res.sendFile(path.join(CLIENT_DIST, 'index.html'))
      }
      next()
    })
  }

  return { app, db }
}

function checkExistingJavaCombat(host, port) {
  return new Promise((resolve) => {
    const req = http.get({ host, port, path: '/api/health', timeout: 800 }, (res) => {
      let body = ''
      res.on('data', chunk => { body += chunk })
      res.on('end', () => {
        try {
          const data = JSON.parse(body)
          resolve(Boolean(res.statusCode === 200 && data?.ok && data?.app === 'JavaCombat'))
        } catch {
          resolve(false)
        }
      })
    })
    req.on('error', () => resolve(false))
    req.on('timeout', () => {
      req.destroy()
      resolve(false)
    })
  })
}

function writeUrlFile(url) {
  const urlFile = process.env.JAVACOMBAT_URL_FILE
  if (!urlFile) return
  try {
    fs.mkdirSync(path.dirname(urlFile), { recursive: true })
    fs.writeFileSync(urlFile, url, 'utf8')
  } catch { /* ignore */ }
}

if (require.main === module) {
  const host = process.env.HOST || '127.0.0.1'
  const basePort = Number(process.env.PORT || 3000)
  const maxPort = basePort + 20
  const { app } = createApp()

  function tryListen(port) {
    const server = app.listen(port, host, () => {
      const url = `http://${host}:${port}`
      writeUrlFile(url)
      console.log(`JavaCombat Studio server running at ${url}`)
    })
    server.on('error', async (err) => {
      if (err && err.code === 'EADDRINUSE') {
        const alive = await checkExistingJavaCombat(host, port)
        if (alive) {
          const url = `http://${host}:${port}`
          writeUrlFile(url)
          console.log(`JavaCombat is already running at ${url}`)
          process.exit(0)
        }
        if (port < maxPort) {
          tryListen(port + 1)
          return
        }
      }
      console.error('Failed to start server:', err)
      process.exit(1)
    })
  }

  tryListen(basePort)
}

module.exports = { createApp }
