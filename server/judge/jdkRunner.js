const fs = require('node:fs')
const os = require('node:os')
const path = require('node:path')
const crypto = require('node:crypto')
const { spawn } = require('node:child_process')
const { translateError } = require('./errorTranslator')

const STUDIO_DIR = path.resolve(__dirname, '..', '..')
const DATA_DIR = path.join(STUDIO_DIR, 'data')
const TEMP_ROOT = process.env.JAVACOMBAT_TEMP_DIR || path.join(os.tmpdir(), 'javacombat-runs')
const ARENA_OUT = path.join(STUDIO_DIR, 'java-sdk', 'arena-sdk', 'out')
const HARNESS_OUT = path.join(STUDIO_DIR, 'java-sdk', 'judge-harness', 'out')
const H2_JAR = path.join(STUDIO_DIR, 'java-sdk', 'lib', 'h2.jar')
const DBUTILS_JAR = path.join(STUDIO_DIR, 'java-sdk', 'lib', 'commons-dbutils-1.7.jar')

function resolveJdkBin(exeName) {
  const candidates = []
  if (process.env.JAVACOMBAT_JDK_HOME) {
    candidates.push(path.join(process.env.JAVACOMBAT_JDK_HOME, 'bin', exeName))
  }
  candidates.push(path.resolve(STUDIO_DIR, '..', 'runtime', 'jdk', 'bin', exeName))
  candidates.push(path.join(STUDIO_DIR, 'runtime', 'jdk', 'bin', exeName))
  if (process.env.JAVA_HOME) {
    candidates.push(path.join(process.env.JAVA_HOME, 'bin', exeName))
  }
  candidates.push(`F:\\DEV\\JAVA\\bin\\${exeName}`)
  for (const c of candidates) {
    if (fs.existsSync(c)) return c
  }
  return exeName.replace(/\.exe$/i, '')
}

const JAVAC_BIN = resolveJdkBin('javac.exe')
const JAVA_BIN = resolveJdkBin('java.exe')

const JAVA_UTF8_FLAGS = [
  '-Xmx128m',
  '-Dfile.encoding=UTF-8',
  '-Dstdout.encoding=UTF-8',
  '-Dstderr.encoding=UTF-8',
  '-Dsun.stdout.encoding=UTF-8',
  '-Dsun.stderr.encoding=UTF-8',
]

function killTree(pid) {
  if (!pid) return
  try {
    if (process.platform === 'win32') {
      spawn('taskkill', ['/T', '/F', '/PID', String(pid)], { stdio: 'ignore', windowsHide: true })
    } else {
      process.kill(pid, 'SIGKILL')
    }
  } catch { /* ignore */ }
}

function runProc(bin, args, { cwd, stdin = '', timeoutMs = 4000 }) {
  return new Promise((resolve) => {
    const start = Date.now()
    let stdout = ''
    let stderr = ''
    let timedOut = false
    let done = false

    const child = spawn(bin, args, { cwd, shell: false, windowsHide: true })
    const timer = setTimeout(() => {
      timedOut = true
      killTree(child.pid)
    }, timeoutMs)

    if (stdin && child.stdin) {
      try {
        child.stdin.write(stdin, 'utf8')
        child.stdin.end()
      } catch { /* ignore */ }
    } else if (child.stdin) {
      try { child.stdin.end() } catch { /* ignore */ }
    }

    child.stdout.on('data', chunk => {
      if (stdout.length < 100000) stdout += chunk.toString('utf8')
    })
    child.stderr.on('data', chunk => {
      if (stderr.length < 100000) stderr += chunk.toString('utf8')
    })
    child.on('error', err => {
      if (done) return
      done = true
      clearTimeout(timer)
      resolve({ code: -1, stdout, stderr: err.message, timedOut, elapsedMs: Date.now() - start })
    })
    child.on('close', code => {
      if (done) return
      done = true
      clearTimeout(timer)
      resolve({ code, stdout, stderr, timedOut, elapsedMs: Date.now() - start })
    })
  })
}

function extractMarkedJson(text, startMark, endMark) {
  const s = text.indexOf(startMark)
  const e = text.indexOf(endMark)
  if (s === -1 || e === -1 || e <= s) return { json: null, cleaned: text }
  const rawJson = text.slice(s + startMark.length, e).trim()
  const cleaned = (text.slice(0, s) + text.slice(e + endMark.length)).trim()
  try {
    return { json: JSON.parse(rawJson), cleaned }
  } catch {
    return { json: null, cleaned }
  }
}

function snapshotTree(rootDir, rel = '') {
  const res = []
  if (!fs.existsSync(rootDir)) return res
  for (const ent of fs.readdirSync(rootDir, { withFileTypes: true }).sort((a, b) => a.name.localeCompare(b.name))) {
    const full = path.join(rootDir, ent.name)
    const rpath = rel ? `${rel}/${ent.name}` : ent.name
    if (ent.isDirectory()) {
      res.push({ path: rpath, type: 'dir', size: 0 })
      res.push(...snapshotTree(full, rpath))
    } else {
      const st = fs.statSync(full)
      let preview = ''
      if (st.size <= 4000 && /\.(txt|java|md|csv)$/i.test(ent.name)) {
        try { preview = fs.readFileSync(full, 'utf8') } catch { /* ignore */ }
      }
      res.push({ path: rpath, type: 'file', size: st.size, preview })
    }
  }
  return res
}

function seedVirtualFs(vfsDir) {
  fs.mkdirSync(path.join(vfsDir, 'src_dir', 'sub'), { recursive: true })
  fs.mkdirSync(path.join(vfsDir, 'dest_dir'), { recursive: true })
  fs.writeFileSync(path.join(vfsDir, 'first.txt'), 'Hello Java IO!\n你好，Java 字符流世界！\n', 'utf8')
  fs.writeFileSync(path.join(vfsDir, 'a.txt'), 'Java', 'utf8')
  fs.writeFileSync(path.join(vfsDir, 'src_dir', 'Demo1.java'), 'public class Demo1 {}\n', 'utf8')
  fs.writeFileSync(path.join(vfsDir, 'src_dir', 'notes.txt'), 'ignore me\n', 'utf8')
  fs.writeFileSync(path.join(vfsDir, 'src_dir', 'sub', 'Demo2.java'), 'public class Demo2 {}\n', 'utf8')
}

function detectMainClass(code, fallback = 'Main') {
  const pub = code.match(/public\s+class\s+([A-Za-z_]\w*)/)
  if (pub) return pub[1]
  const anyMain = code.match(/class\s+([A-Za-z_]\w*)[^{]*\{[\s\S]*?public\s+static\s+void\s+main/)
  if (anyMain) return anyMain[1]
  return fallback
}

function countNonEmptyLines(code) {
  return code.split(/\r?\n/).filter(l => {
    const t = l.trim()
    return t && !t.startsWith('//')
  }).length
}

function loadJson(file) {
  return JSON.parse(fs.readFileSync(path.join(DATA_DIR, file), 'utf8'))
}

async function judgeCode({ mode = 'console_oop', code = '', levelId = null, labId = null, stdin = '', launchDesktop = false }) {
  fs.mkdirSync(TEMP_ROOT, { recursive: true })
  const runId = crypto.randomUUID()
  const runDir = path.join(TEMP_ROOT, runId)
  fs.mkdirSync(runDir, { recursive: true })

  try {
    let arenaLevel = null
    let lab = null
    if (levelId) {
      const levels = loadJson('arena-levels.json')
      arenaLevel = levels.find(l => l.id === levelId) || null
    }
    if (labId) {
      const labs = loadJson('labs.json')
      lab = labs.find(l => l.id === labId) || null
    }

    const effectiveMode = mode || (arenaLevel ? 'arena' : (lab ? lab.mode : 'console_oop'))
    const effectiveStdin = stdin !== '' ? stdin : (lab?.stdin || '')

    let sourceCode = String(code || '').replace(/^\uFEFF/, '')
    // Guard against obvious path traversal outside virtual_fs in IO mode
    if (effectiveMode === 'io_sandbox' && /\.\.[\\/]/.test(sourceCode)) {
      return {
        ok: false,
        passed: false,
        stage: 'security',
        diagnostic: {
          raw: 'Blocked path traversal (..)',
          line: null,
          title: '沙箱禁止访问上级目录',
          explanation: 'IO 沙箱只允许读写当前虚拟目录内的相对路径文件（如 first.txt、src_dir、dest_dir）。',
          fixHint: '请不要使用 ../ 或绝对磁盘路径。',
        },
      }
    }

    let lineOffset = 0
    if (effectiveMode === 'arena' && !/import\s+javacombat\.arena\./.test(sourceCode)) {
      sourceCode = 'import javacombat.arena.*;\n' + sourceCode
      lineOffset = 1
    }

    const mainClass = effectiveMode === 'arena'
      ? 'HeroAction'
      : detectMainClass(sourceCode, lab?.mainClass || 'Main')

    const javaFile = path.join(runDir, `${mainClass}.java`)
    fs.writeFileSync(javaFile, sourceCode, 'utf8')

    // Build classpath
    const cpParts = [runDir]
    if (effectiveMode === 'arena') cpParts.push(ARENA_OUT)
    if (['jdbc_sandbox', 'swing_sandbox', 'console_oop', 'io_sandbox'].includes(effectiveMode)) {
      cpParts.push(HARNESS_OUT)
      if (fs.existsSync(H2_JAR)) cpParts.push(H2_JAR)
      if (fs.existsSync(DBUTILS_JAR)) cpParts.push(DBUTILS_JAR)
    }
    const cp = cpParts.join(path.delimiter)

    // 1. Compile (force English + UTF-8 diagnostics so errorTranslator & learners see crisp messages)
    const compileRes = await runProc(JAVAC_BIN, [
      '-J-Duser.language=en',
      '-J-Duser.country=US',
      '-J-Dfile.encoding=UTF-8',
      '-J-Dstdout.encoding=UTF-8',
      '-J-Dstderr.encoding=UTF-8',
      '-encoding', 'UTF-8',
      '-cp', cp,
      `${mainClass}.java`,
    ], {
      cwd: runDir,
      timeoutMs: 4500,
    })

    if (compileRes.timedOut || compileRes.code !== 0) {
      const raw = compileRes.timedOut ? 'Compilation timed out (>4.5s)' : (compileRes.stderr || compileRes.stdout)
      return {
        ok: false,
        passed: false,
        stage: 'compile',
        elapsedMs: compileRes.elapsedMs,
        stdout: '',
        stderr: raw,
        diagnostic: translateError(raw, lineOffset),
      }
    }

    // 2. Run by mode
    if (effectiveMode === 'arena') {
      if (!arenaLevel) {
        return { ok: false, passed: false, stage: 'config', diagnostic: { raw: `Unknown levelId: ${levelId}`, line: null, title: '关卡不存在', explanation: '未找到指定关卡配置。', fixHint: '返回地图重新进入关卡。' } }
      }
      const specLines = []
      for (const row of arenaLevel.grid) specLines.push(`ROW:${row}`)
      for (const d of (arenaLevel.doors || [])) specLines.push(`DOOR:${d.x},${d.y},${d.code}`)
      for (const e of (arenaLevel.enemies || [])) specLines.push(`ENEMY:${e.x},${e.y},${e.name},${e.hp},${e.kind || 'slime'}`)
      specLines.push(`OPTIMAL_LINES:${arenaLevel.optimalLines || 15}`)
      specLines.push(`STUDENT_LINES:${countNonEmptyLines(code)}`)
      const specPath = path.join(runDir, 'level.spec')
      fs.writeFileSync(specPath, specLines.join('\n'), 'utf8')

      const runRes = await runProc(
        JAVA_BIN,
        [...JAVA_UTF8_FLAGS, '-cp', cp, 'javacombat.arena.ArenaRunner', specPath],
        { cwd: runDir, timeoutMs: 4000 }
      )
      if (runRes.timedOut) {
        return {
          ok: false,
          passed: false,
          stage: 'timeout',
          elapsedMs: runRes.elapsedMs,
          diagnostic: { raw: 'Execution timed out (>4s)', line: null, title: '程序运行超时（疑似死循环）', explanation: '你的代码超过 4 秒仍未结束，已由沙箱安全中止。', fixHint: '检查 while/for 循环条件与计数器更新。' },
        }
      }
      const { json: arena, cleaned } = extractMarkedJson(runRes.stdout, '<<<ARENA_JSON_START>>>', '<<<ARENA_JSON_END>>>')
      const runtimeErr = arena?.error || (runRes.code !== 0 ? (runRes.stderr || 'Runtime error') : null)
      return {
        ok: true,
        passed: Boolean(arena?.passed),
        stage: 'run',
        elapsedMs: runRes.elapsedMs,
        stdout: cleaned,
        stderr: runRes.stderr,
        arena,
        stars: arena?.stars || 0,
        diagnostic: runtimeErr ? translateError(runtimeErr, lineOffset) : null,
      }
    }

    if (effectiveMode === 'io_sandbox') {
      const vfs = path.join(runDir, 'virtual_fs')
      seedVirtualFs(vfs)
      const beforeTree = snapshotTree(vfs)
      const runRes = await runProc(
        JAVA_BIN,
        [...JAVA_UTF8_FLAGS, '-cp', cp, mainClass],
        { cwd: vfs, stdin: effectiveStdin, timeoutMs: 4000 }
      )
      const afterTree = snapshotTree(vfs)
      const beforePaths = new Set(beforeTree.map(x => `${x.path}:${x.size}`))
      const createdOrModified = afterTree.filter(x => x.type === 'file' && !beforePaths.has(`${x.path}:${x.size}`)).map(x => x.path)
      if (runRes.timedOut) {
        return {
          ok: false, passed: false, stage: 'timeout', elapsedMs: runRes.elapsedMs,
          beforeTree, afterTree, createdOrModified,
          diagnostic: { raw: 'Execution timed out (>4s)', line: null, title: '运行超时（疑似死循环）', explanation: 'IO 沙箱程序超过 4 秒未退出。', fixHint: '确认是否正确判断了 read() == -1 或 readLine() == null。' },
        }
      }
      const runtimeErr = runRes.code !== 0 ? (runRes.stderr || runRes.stdout) : null
      const expected = lab?.expectedContains || []
      const checks = expected.map(token => ({ label: `输出包含 "${token}"`, passed: runRes.stdout.includes(token) }))
      if (createdOrModified.length > 0 || (lab?.id === 'lab-8-1' || lab?.id === 'lab-8-2')) {
        checks.push({ label: '虚拟目录产生新文件或输出变化', passed: createdOrModified.length > 0 || runRes.stdout.trim().length > 0 })
      }
      const passed = !runtimeErr && checks.every(c => c.passed)
      return {
        ok: true, passed, stage: 'run', elapsedMs: runRes.elapsedMs,
        stdout: runRes.stdout, stderr: runRes.stderr,
        beforeTree, afterTree, createdOrModified, checks,
        diagnostic: runtimeErr ? translateError(runtimeErr, lineOffset) : null,
      }
    }

    if (effectiveMode === 'jdbc_sandbox') {
      const runRes = await runProc(
        JAVA_BIN,
        [...JAVA_UTF8_FLAGS, '-cp', cp, 'javacombat.judge.JdbcHarness', mainClass],
        { cwd: runDir, stdin: effectiveStdin, timeoutMs: 6000 }
      )
      if (runRes.timedOut) {
        return {
          ok: false, passed: false, stage: 'timeout', elapsedMs: runRes.elapsedMs,
          diagnostic: { raw: 'Execution timed out (>6s)', line: null, title: 'JDBC 执行超时', explanation: '数据库查询未在 6 秒内结束。', fixHint: '检查 while(rs.next()) 内部是否存在死循环。' },
        }
      }
      const { json: jdbc, cleaned } = extractMarkedJson(runRes.stdout, '<<<JDBC_JSON_START>>>', '<<<JDBC_JSON_END>>>')
      const runtimeErr = jdbc?.error || (runRes.code !== 0 ? (runRes.stderr || 'JDBC error') : null)
      const checks = (lab?.expectedContains || []).map(tk => ({ label: `输出包含 "${tk}"`, passed: cleaned.includes(tk) }))
      if (jdbc?.beforeRows && jdbc?.afterRows) {
        checks.push({ label: 'SQL 语句成功执行并读取/变更数据表', passed: jdbc.ok && (cleaned.trim().length > 0 || JSON.stringify(jdbc.beforeRows) !== JSON.stringify(jdbc.afterRows)) })
      }
      const passed = Boolean(jdbc?.ok) && !runtimeErr && checks.every(c => c.passed)
      return {
        ok: true, passed, stage: 'run', elapsedMs: runRes.elapsedMs,
        stdout: cleaned, stderr: runRes.stderr,
        jdbc, checks,
        diagnostic: runtimeErr ? translateError(runtimeErr, lineOffset) : null,
      }
    }

    if (effectiveMode === 'swing_sandbox') {
      if (launchDesktop) {
        // Detach short-lived preview window (auto exits in 20s)
        const child = spawn(
          JAVA_BIN,
          ['-Xmx128m', '-Dfile.encoding=UTF-8', '-cp', cp, 'javacombat.judge.SwingHarness', mainClass, '--desktop'],
          { cwd: runDir, detached: true, stdio: 'ignore', shell: false }
        )
        child.unref()
        // Wait briefly before cleaning up? Skip cleanup for desktop preview temp folder
        return {
          ok: true, passed: true, stage: 'desktop',
          stdout: `已在 Windows 桌面弹出 ${mainClass} 窗口（约 20 秒后自动关闭）。`,
          stderr: '',
          skipCleanup: true,
        }
      }
      const runRes = await runProc(
        JAVA_BIN,
        [...JAVA_UTF8_FLAGS, '-cp', cp, 'javacombat.judge.SwingHarness', mainClass],
        { cwd: runDir, timeoutMs: 5000 }
      )
      const { json: swing, cleaned } = extractMarkedJson(runRes.stdout, '<<<SWING_JSON_START>>>', '<<<SWING_JSON_END>>>')
      const runtimeErr = swing?.error || (runRes.code !== 0 ? (runRes.stderr || 'Swing error') : null)
      const passed = Boolean(swing?.ok) && !runtimeErr
      return {
        ok: true, passed, stage: 'run', elapsedMs: runRes.elapsedMs,
        stdout: cleaned, stderr: runRes.stderr,
        swing,
        checks: [
          { label: 'Swing 窗口类编译通过', passed: true },
          { label: '无运行时异常且成功初始化组件树', passed },
        ],
        diagnostic: runtimeErr ? translateError(runtimeErr, lineOffset) : null,
      }
    }

    // Default: console_oop
    const runRes = await runProc(
      JAVA_BIN,
      [...JAVA_UTF8_FLAGS, '-cp', cp, mainClass],
      { cwd: runDir, stdin: effectiveStdin, timeoutMs: 4000 }
    )
    if (runRes.timedOut) {
      return {
        ok: false, passed: false, stage: 'timeout', elapsedMs: runRes.elapsedMs,
        stdout: runRes.stdout, stderr: 'Execution timed out (>4s)',
        diagnostic: { raw: 'Execution timed out (>4s)', line: null, title: '程序运行超时（疑似死循环）', explanation: '程序运行超过 4 秒未结束，已安全强制终止。', fixHint: '检查循环退出条件或是否缺少测试输入 stdin。' },
      }
    }

    const checks = []
    if (lab?.oopChecks?.length) {
      const oopSpec = path.join(runDir, 'oop.spec')
      fs.writeFileSync(oopSpec, lab.oopChecks.map(c => `${c.kind}|${c.name}|${c.parent || ''}`).join('\n'), 'utf8')
      const oopRes = await runProc(
        JAVA_BIN,
        [...JAVA_UTF8_FLAGS, '-cp', cp, 'javacombat.judge.OopAssert', oopSpec],
        { cwd: runDir, timeoutMs: 4000 }
      )
      const { json: oopJson } = extractMarkedJson(oopRes.stdout, '<<<OOP_JSON_START>>>', '<<<OOP_JSON_END>>>')
      if (Array.isArray(oopJson)) checks.push(...oopJson)
    }

    for (const tk of (lab?.expectedContains || [])) {
      checks.push({ label: `控制台输出包含 "${tk}"`, passed: runRes.stdout.includes(tk) })
    }
    const runtimeErr = runRes.code !== 0 ? (runRes.stderr || 'Runtime error') : null
    if (!checks.length) {
      checks.push({ label: '程序正常编译运行且无异常退出', passed: !runtimeErr })
    }
    const passed = !runtimeErr && checks.every(c => c.passed)
    return {
      ok: true,
      passed,
      stage: 'run',
      elapsedMs: runRes.elapsedMs,
      stdout: runRes.stdout,
      stderr: runRes.stderr,
      checks,
      diagnostic: runtimeErr ? translateError(runtimeErr, lineOffset) : null,
    }
  } finally {
    // Cleanup temp folder unless desktop Swing preview needs the classes alive briefly
    if (!(mode === 'swing_sandbox' && launchDesktop)) {
      try { fs.rmSync(runDir, { recursive: true, force: true }) } catch { /* ignore */ }
    }
  }
}

module.exports = { judgeCode, JAVAC_BIN, JAVA_BIN }
