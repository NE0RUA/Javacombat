const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const { judgeCode } = require('../judge/jdkRunner')

const DATA_DIR = path.resolve(__dirname, '..', '..', 'data')
const loadJson = (f) => JSON.parse(fs.readFileSync(path.join(DATA_DIR, f), 'utf8'))

async function run() {
  console.log('=== JAVACOMBAT JUDGE TESTS (JDK 27) ===')

  // 1. ALL 11 arena reference solutions MUST pass!
  const levels = loadJson('arena-levels.json')
  for (const lvl of levels) {
    const res = await judgeCode({ mode: 'arena', code: lvl.solutionCode, levelId: lvl.id })
    assert.equal(res.passed, true, `Arena ${lvl.id} failed: ${JSON.stringify(res)}`)
    assert.ok(res.stars >= 2, `Arena ${lvl.id} expected >=2 stars, got ${res.stars}`)
    console.log(`  [PASS] arena ${lvl.id} -> stars=${res.stars}, events=${res.arena.events.length}, ${res.elapsedMs}ms`)
  }

  // 2. Console & OOP check (lab-1-1 & lab-4-1)
  const labs = loadJson('labs.json')
  for (const id of ['lab-1-1', 'lab-3-1', 'lab-4-1', 'lab-5-1', 'ext-lab-1', 'ext-lab-2']) {
    const lab = labs.find(l => l.id === id)
    assert.ok(lab, `Missing lab ${id}`)
    const res = await judgeCode({ mode: lab.mode, code: lab.solutionCode, labId: id })
    assert.equal(res.passed, true, `Lab ${id} failed: ${JSON.stringify(res)}`)
    console.log(`  [PASS] console_oop ${id} -> checks=${res.checks.length}, ${res.elapsedMs}ms`)
  }

  // 3. Friendly error translator (Chinese semicolon + cannot find symbol)
  const badSemi = await judgeCode({
    mode: 'console_oop',
    code: 'public class BadSemi { public static void main(String[] args) { int x = 1； System.out.println(x); } }',
  })
  assert.equal(badSemi.passed, false)
  assert.equal(badSemi.stage, 'compile')
  assert.ok(badSemi.diagnostic.title.includes('中文'), `Unexpected title: ${badSemi.diagnostic.title}`)
  console.log(`  [PASS] errorTranslator Chinese semicolon -> ${badSemi.diagnostic.title}`)

  const badSym = await judgeCode({
    mode: 'console_oop',
    code: 'public class BadSym { public static void main(String[] args) { system.out.println("hi"); } }',
  })
  assert.equal(badSym.passed, false)
  assert.ok(badSym.diagnostic.title.includes('system') || badSym.diagnostic.title.includes('找不到'), `Unexpected title: ${badSym.diagnostic.title}`)
  console.log(`  [PASS] errorTranslator lowercase system -> ${badSym.diagnostic.title}`)

  const badVar = await judgeCode({
    mode: 'console_oop',
    code: 'public class BadVar { public static void main(String[] args) { System.out.println(noSuchVar); } }',
  })
  assert.equal(badVar.passed, false)
  assert.ok(badVar.diagnostic.title.includes('找不到符号'), `Unexpected title: ${badVar.diagnostic.title}`)
  console.log(`  [PASS] errorTranslator cannot find symbol -> ${badVar.diagnostic.title}`)

  // 4. Infinite loop timeout guard
  const loopRes = await judgeCode({
    mode: 'console_oop',
    code: 'public class SpinLoop { public static void main(String[] args) { while (true) {} } }',
  })
  assert.equal(loopRes.passed, false)
  assert.equal(loopRes.stage, 'timeout')
  console.log(`  [PASS] timeout guard -> stage=${loopRes.stage}, ${loopRes.elapsedMs}ms`)

  // 5. IO Sandbox
  const ioLab = labs.find(l => l.id === 'lab-8-1')
  const ioRes = await judgeCode({ mode: 'io_sandbox', code: ioLab.solutionCode, labId: 'lab-8-1' })
  assert.equal(ioRes.passed, true, `IO failed: ${JSON.stringify(ioRes)}`)
  assert.ok(ioRes.createdOrModified.some(p => p.includes('dest_dir/Demo1.java')), `Missing copied file: ${ioRes.createdOrModified}`)
  console.log(`  [PASS] io_sandbox lab-8-1 -> created=${ioRes.createdOrModified.length} files, ${ioRes.elapsedMs}ms`)

  // 5b. Path traversal guard
  const travRes = await judgeCode({
    mode: 'io_sandbox',
    code: 'import java.io.*; public class Hack { public static void main(String[] args) { new File("../secret.txt"); } }',
  })
  assert.equal(travRes.passed, false)
  assert.equal(travRes.stage, 'security')
  console.log(`  [PASS] io_sandbox path traversal blocked`)

  // 6. JDBC Sandbox (H2 MySQL mode)
  const jdbcLab = labs.find(l => l.id === 'lab-11-1')
  const jdbcRes = await judgeCode({ mode: 'jdbc_sandbox', code: jdbcLab.solutionCode, labId: 'lab-11-1' })
  assert.equal(jdbcRes.passed, true, `JDBC failed: ${JSON.stringify(jdbcRes)}`)
  assert.equal(jdbcRes.jdbc.beforeRows.length, 3)
  assert.equal(jdbcRes.jdbc.afterRows.length, 3) // +1 inserted, -1 deleted
  assert.ok(jdbcRes.jdbc.afterRows.some(r => r.id === 4 && r.name.includes('Java核心技术')))
  assert.ok(jdbcRes.jdbc.afterRows.some(r => r.id === 3 && Number(r.price) === 69))
  console.log(`  [PASS] jdbc_sandbox lab-11-1 -> before=${jdbcRes.jdbc.beforeRows.length}, after=${jdbcRes.jdbc.afterRows.length}, ${jdbcRes.elapsedMs}ms`)

  // 7. Swing Sandbox (headless inspection)
  const swingLab = labs.find(l => l.id === 'lab-12-1')
  const swingRes = await judgeCode({ mode: 'swing_sandbox', code: swingLab.solutionCode, labId: 'lab-12-1' })
  assert.equal(swingRes.passed, true, `Swing failed: ${JSON.stringify(swingRes)}`)
  assert.ok(swingRes.swing && swingRes.swing.components.length >= 1)
  console.log(`  [PASS] swing_sandbox lab-12-1 -> components=${swingRes.swing.components.length}, ${swingRes.elapsedMs}ms`)

  console.log('ALL JUDGE TESTS PASSED!')
}

run().catch(err => {
  console.error('JUDGE TEST FAILED:', err)
  process.exit(1)
})
