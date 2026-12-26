/**
 * Lightweight FSRS-inspired spaced repetition scheduler & 9x7 readiness radar.
 */
const DAY_MS = 24 * 60 * 60 * 1000

const MAINLINE_UNITS = [1, 2, 3, 4, 5, 6, 8, 11, 12]
const ALL_TYPES = ['mcq', 'tf', 'fill', 'bug_hunt', 'code_trace', 'short_answer', 'coding']

function scheduleReview(prev, { correct, usedHint = false, selfRating = null }, now = Date.now()) {
  const attempts = (prev?.attempts || 0) + 1
  const correctCount = (prev?.correct_count || 0) + (correct ? 1 : 0)
  const wrongCount = (prev?.wrong_count || 0) + (correct ? 0 : 1)
  let box = prev?.box || 0
  let ease = prev?.ease || 2.5
  let intervalDays = prev?.interval_days || 0
  let status = 'learning'

  if (!correct || selfRating === 'again') {
    box = 0
    ease = Math.max(1.3, ease - 0.2)
    intervalDays = 0.04 // ~1 hour retry queue
    status = 'review'
  } else if (usedHint || selfRating === 'hard') {
    box = Math.max(1, box)
    ease = Math.max(1.3, ease - 0.08)
    intervalDays = 0.5 // ~12 hours reinforce
    status = 'review'
  } else {
    box += 1
    ease = Math.min(3.0, ease + 0.08)
    if (box === 1) intervalDays = 1
    else if (box === 2) intervalDays = 3
    else intervalDays = Math.round(intervalDays * ease * 10) / 10
    status = box >= 2 ? 'mastered' : 'learning'
  }

  return {
    attempts,
    correct_count: correctCount,
    wrong_count: wrongCount,
    last_correct: correct ? 1 : 0,
    used_hint: usedHint ? 1 : 0,
    box,
    ease,
    interval_days: intervalDays,
    next_review_at: now + Math.round(intervalDays * DAY_MS),
    status,
    updated_at: now,
  }
}

function computeRadar(allQuestions, progressMap, levelMap = new Map()) {
  const mandatory = allQuestions.filter(q => !q.isExtension)
  const matrix = {}

  for (const uid of MAINLINE_UNITS) {
    matrix[uid] = {}
    for (const tp of ALL_TYPES) {
      matrix[uid][tp] = { total: 0, attempted: 0, correct: 0, mastery: 0 }
    }
  }

  let totalM = 0
  let masteredM = 0
  let attemptedM = 0

  for (const q of mandatory) {
    const u = matrix[q.unitId]
    if (!u || !u[q.type]) continue
    const cell = u[q.type]
    cell.total += 1
    totalM += 1

    const p = progressMap.get(q.id)
    if (p && p.attempts > 0) {
      cell.attempted += 1
      attemptedM += 1
      const score = p.status === 'mastered' ? 1 : (p.last_correct ? (p.used_hint ? 0.65 : 0.85) : 0.15)
      cell.correct += score
      masteredM += score
    }
  }

  const unitSummary = MAINLINE_UNITS.map(uid => {
    let ut = 0, ua = 0, uc = 0
    for (const tp of ALL_TYPES) {
      const cell = matrix[uid][tp]
      cell.mastery = cell.total > 0 ? Math.round((cell.correct / cell.total) * 100) : null
      ut += cell.total
      ua += cell.attempted
      uc += cell.correct
    }
    return {
      unitId: uid,
      total: ut,
      attempted: ua,
      mastery: ut > 0 ? Math.round((uc / ut) * 100) : 0,
    }
  })

  const typeSummary = ALL_TYPES.map(tp => {
    let tt = 0, ta = 0, tc = 0
    for (const uid of MAINLINE_UNITS) {
      const cell = matrix[uid][tp]
      tt += cell.total
      ta += cell.attempted
      tc += cell.correct
    }
    return {
      type: tp,
      total: tt,
      attempted: ta,
      mastery: tt > 0 ? Math.round((tc / tt) * 100) : 0,
    }
  })

  let labsPassed = 0
  let arenasPassed = 0
  for (const lp of levelMap.values()) {
    if (lp.is_extension) continue
    if (lp.passed) {
      if (lp.kind === 'arena') arenasPassed += 1
      if (lp.kind === 'lab') labsPassed += 1
    }
  }

  return {
    overallReadiness: totalM > 0 ? Math.round((masteredM / totalM) * 100) : 0,
    mandatoryTotal: totalM,
    mandatoryAttempted: attemptedM,
    labsPassed,
    arenasPassed,
    units: unitSummary,
    types: typeSummary,
    matrix,
  }
}

module.exports = { scheduleReview, computeRadar, MAINLINE_UNITS, ALL_TYPES }
