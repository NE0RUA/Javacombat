const assert = require('node:assert/strict')
const fs = require('node:fs')
const os = require('node:os')
const path = require('node:path')
const { createApp } = require('../index')

async function run() {
  const tmpDb = path.join(os.tmpdir(), `javacombat-api-test-${Date.now()}.sqlite`)
  const { app, db } = createApp(tmpDb)
  const server = await new Promise(resolve => {
    const s = app.listen(0, () => resolve(s))
  })
  const port = server.address().port
  const base = `http://127.0.0.1:${port}`

  try {
    console.log('=== JAVACOMBAT API TESTS ===')

    // 1. Bootstrap & profile
    let r = await fetch(`${base}/api/bootstrap`).then(x => x.json())
    assert.equal(r.profile.level, 1)
    assert.ok(r.totalQuestions >= 641)
    console.log(`  [PASS] GET /api/bootstrap (questions=${r.totalQuestions})`)

    r = await fetch(`${base}/api/profile`, {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name: '测试勇士', theme: 'light', onboarded: true }),
    }).then(x => x.json())
    assert.equal(r.name, '测试勇士')
    assert.equal(r.theme, 'light')
    assert.equal(r.onboarded, 1)
    console.log('  [PASS] PATCH /api/profile')

    // 2. Curriculum & static assets
    r = await fetch(`${base}/api/curriculum`).then(x => x.json())
    assert.equal(r.mainline.length, 9)
    assert.equal(r.extensions.length, 3)
    console.log('  [PASS] GET /api/curriculum (9 mainline + 3 extensions)')

    const imgRes = await fetch(`${base}/mobile-art/characters/char_whale.png`)
    assert.equal(imgRes.status, 200)
    const bossRes = await fetch(`${base}/mobile-art/characters/boss_dragon.png`)
    assert.equal(bossRes.status, 200)
    const mediaRes = await fetch(`${base}/media/p4_image8.png`)
    assert.equal(mediaRes.status, 200)
    console.log('  [PASS] static /coco-assets and /media mounted')

    // 3. Questions & dedup
    const qsAll = await fetch(`${base}/api/questions?mode=all`).then(x => x.json())
    const qsCamp = await fetch(`${base}/api/questions?mode=campaign`).then(x => x.json())
    assert.ok(qsCamp.length < qsAll.length, 'campaign mode should deduplicate variant groups')
    console.log(`  [PASS] GET /api/questions dedup (all=${qsAll.length}, campaign=${qsCamp.length})`)

    // 4. Answer wrong -> enters Grimoire due queue
    const sampleMcq = qsCamp.find(q => q.type === 'mcq' && q.answer)
    const wrongLetter = sampleMcq.answer === 'A' ? 'B' : 'A'
    let ans = await fetch(`${base}/api/progress/answer`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ questionId: sampleMcq.id, answer: wrongLetter }),
    }).then(x => x.json())
    assert.equal(ans.correct, false)
    assert.equal(ans.progress.status, 'review')
    assert.ok(ans.explanation && ans.explanation.length > 10, 'wrong answer should include vivid explanation')
    assert.ok(ans.kpCard && ans.kpCard.title, 'wrong answer should include matched kpCard')

    const due = await fetch(`${base}/api/grimoire/due`).then(x => x.json())
    assert.ok(due.some(q => q.id === sampleMcq.id))
    console.log('  [PASS] POST /api/progress/answer wrong -> GET /api/grimoire/due')

    // 5. Papers & exam submit
    const papers = await fetch(`${base}/api/papers`).then(x => x.json())
    assert.equal(papers.length, 21)
    const ut1 = await fetch(`${base}/api/papers/unit-test-1`).then(x => x.json())
    assert.equal(ut1.questions.length, 15)
    const submitAnswers = {}
    for (const q of ut1.questions) submitAnswers[q.id] = q.answer
    const ex = await fetch(`${base}/api/exams/submit`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ paperId: 'unit-test-1', answers: submitAnswers, durationSec: 120 }),
    }).then(x => x.json())
    assert.equal(ex.score, 100)
    assert.equal(ex.correctCount, 15)
    console.log('  [PASS] GET /api/papers/unit-test-1 & POST /api/exams/submit (score=100)')

    // 6. Radar
    const radar = await fetch(`${base}/api/stats/radar`).then(x => x.json())
    assert.equal(radar.units.length, 9)
    assert.equal(radar.types.length, 7)
    assert.ok(radar.examHistory.length === 1)
    console.log(`  [PASS] GET /api/stats/radar (readiness=${radar.overallReadiness}%)`)

    // 7. Arena judge via HTTP
    const arena1 = await fetch(`${base}/api/arena-levels/arena-1-1`).then(x => x.json())
    const jr = await fetch(`${base}/api/judge`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ mode: 'arena', levelId: 'arena-1-1', code: arena1.solutionCode, tier: 2 }),
    }).then(x => x.json())
    assert.equal(jr.passed, true)
    assert.ok(jr.reward && jr.reward.gained > 0)
    console.log(`  [PASS] POST /api/judge arena-1-1 (stars=${jr.stars}, +${jr.reward.gained} XP)`)

    // 8. Micro-lesson card favorites toggle + list + persistence
    const favCard1 = 'u1-c2'
    let favRes = await fetch(`${base}/api/favorites/cards/toggle`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ cardId: favCard1, unitId: 1 }),
    }).then(x => x.json())
    assert.equal(favRes.favorited, true)
    assert.ok(favRes.favoriteCardIds.includes(favCard1))

    let favList = await fetch(`${base}/api/favorites/cards`).then(x => x.json())
    assert.equal(favList.items.length, 1)
    assert.equal(favList.items[0].cardId, favCard1)
    assert.ok(favList.items[0].card.plainExplain)

    // Toggle another then remove it
    await fetch(`${base}/api/favorites/cards/toggle`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ cardId: 'u2-c5', unitId: 2 }),
    })
    favRes = await fetch(`${base}/api/favorites/cards/toggle`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ cardId: 'u2-c5', unitId: 2 }),
    }).then(x => x.json())
    assert.equal(favRes.favorited, false)
    assert.deepEqual(favRes.favoriteCardIds, [favCard1])
    console.log('  [PASS] micro-lesson favorites toggle & list')

    // 9. Wrong Knowledge Points ranking (sorted DESC by wrong_count)
    const distinctKps = []
    for (const q of qsCamp) {
      if (q.type === 'mcq' && q.answer && q.kpId && q.kpId !== sampleMcq.kpId && !distinctKps.some(x => x.kpId === q.kpId)) {
        distinctKps.push(q)
        if (distinctKps.length >= 1) break
      }
    }
    const qHigh = distinctKps[0]
    assert.ok(qHigh && qHigh.kpId)
    const wrongHigh = qHigh.answer === 'A' ? 'B' : 'A'
    for (let i = 0; i < 2; i++) {
      await fetch(`${base}/api/progress/answer`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ questionId: qHigh.id, answer: wrongHigh }),
      })
    }
    const wkp = await fetch(`${base}/api/grimoire/wrong-kps`).then(x => x.json())
    assert.ok(wkp.items.length >= 2)
    assert.equal(wkp.items[0].kpId, qHigh.kpId)
    assert.ok(wkp.items[0].totalWrongCount >= 2)
    assert.ok(wkp.items[0].totalWrongCount >= wkp.items[1].totalWrongCount)
    assert.ok(wkp.items[0].card.plainExplain && Array.isArray(wkp.items[0].card.bullets))
    console.log(`  [PASS] GET /api/grimoire/wrong-kps ranking (${wkp.items[0].kpId}=${wkp.items[0].totalWrongCount} >= ${wkp.items[1].kpId}=${wkp.items[1].totalWrongCount})`)

    // 10. Clear Grimoire preserves XP & favorites
    const bootBefore = await fetch(`${base}/api/bootstrap`).then(x => x.json())
    const clearRes = await fetch(`${base}/api/grimoire/clear`, { method: 'POST' }).then(x => x.json())
    assert.equal(clearRes.ok, true)
    assert.equal(clearRes.dueCount, 0)
    const dueAfter = await fetch(`${base}/api/grimoire/due`).then(x => x.json())
    const wkpAfter = await fetch(`${base}/api/grimoire/wrong-kps`).then(x => x.json())
    const bootAfter = await fetch(`${base}/api/bootstrap`).then(x => x.json())
    assert.equal(dueAfter.length, 0)
    assert.equal(wkpAfter.items.length, 0)
    assert.equal(bootAfter.profile.xp, bootBefore.profile.xp)
    assert.deepEqual(bootAfter.favoriteCardIds, [favCard1])
    console.log('  [PASS] POST /api/grimoire/clear (clears due/wrong-kps, keeps XP & favorites)')

    console.log('ALL API TESTS PASSED!')
  } finally {
    server.close()
    try { db.close() } catch { /* ignore */ }
    try { fs.unlinkSync(tmpDb) } catch { /* ignore */ }
  }
}

run().catch(err => {
  console.error('API TEST FAILED:', err)
  process.exit(1)
})
