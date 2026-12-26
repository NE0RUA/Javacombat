const fs = require('node:fs')
const os = require('node:os')
const path = require('node:path')
const http = require('node:http')
const { spawn, execFileSync } = require('node:child_process')

const STUDIO_DIR = path.resolve(__dirname, '..')
const SERVER_JS = path.join(STUDIO_DIR, 'server', 'index.js')
const OUT_DIR = path.join(STUDIO_DIR, 'docs', 'screenshots')
const PORT = 3095
const BASE_URL = `http://127.0.0.1:${PORT}`

const SHOTS = [
  { name: 'world-map.png', route: '/?nosplash=1', budget: 3500 },
  { name: 'tutorial.png', route: '/tutorial?nosplash=1', budget: 3000 },
  { name: 'arena.png', route: '/arena/arena-1-1?nosplash=1', budget: 3500 },
  { name: 'forge.png', route: '/forge/lab-1-1?nosplash=1', budget: 3500 },
  { name: 'grimoire.png', route: '/grimoire?nosplash=1', budget: 3000 },
  { name: 'exams.png', route: '/exams?nosplash=1', budget: 3000 },
]

function findBrowser() {
  const candidates = [
    'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
    'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe',
    'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
  ]
  for (const p of candidates) {
    if (fs.existsSync(p)) return p
  }
  throw new Error('No Edge or Chrome executable found.')
}

function checkHealth() {
  return new Promise((resolve) => {
    const req = http.get({ host: '127.0.0.1', port: PORT, path: '/api/health', timeout: 800 }, (res) => {
      let body = ''
      res.on('data', (c) => (body += c))
      res.on('end', () => {
        try { resolve(res.statusCode === 200 && JSON.parse(body).ok === true) }
        catch { resolve(false) }
      })
    })
    req.on('error', () => resolve(false))
    req.on('timeout', () => { req.destroy(); resolve(false) })
  })
}

async function waitForServer(timeoutMs = 10000) {
  const deadline = Date.now() + timeoutMs
  while (Date.now() < deadline) {
    if (await checkHealth()) return
    await new Promise((r) => setTimeout(r, 150))
  }
  throw new Error('Temp server did not start in time')
}

function markOnboarded() {
  return new Promise((resolve, reject) => {
    const payload = JSON.stringify({ onboarded: 1 })
    const req = http.request(
      {
        host: '127.0.0.1',
        port: PORT,
        path: '/api/profile',
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json', 'Content-Length': Buffer.byteLength(payload) },
      },
      (res) => {
        res.resume()
        res.on('end', () => (res.statusCode === 200 ? resolve() : reject(new Error(`PATCH /api/profile failed: ${res.statusCode}`))))
      },
    )
    req.on('error', reject)
    req.write(payload)
    req.end()
  })
}

async function main() {
  fs.mkdirSync(OUT_DIR, { recursive: true })
  const rand = Math.random().toString(36).slice(2, 10)
  const tmpDir = os.tmpdir()
  const tmpDb = path.join(tmpDir, `jc_shots_${rand}.sqlite`)
  const tmpProfile = path.join(tmpDir, `jc_shots_edge_${rand}`)
  let serverProc = null

  try {
    serverProc = spawn(process.execPath, [SERVER_JS], {
      cwd: STUDIO_DIR,
      env: { ...process.env, HOST: '127.0.0.1', PORT: String(PORT), JAVACOMBAT_DB_PATH: tmpDb },
      stdio: ['ignore', 'pipe', 'pipe'],
    })
    await waitForServer(10000)
    await markOnboarded()
    const browser = findBrowser()
    fs.mkdirSync(tmpProfile, { recursive: true })

    for (const shot of SHOTS) {
      const outFile = path.join(OUT_DIR, shot.name)
      console.log(`[shots] Capturing ${shot.name} (${shot.route}) ...`)
      execFileSync(
        browser,
        [
          '--headless=new',
          '--disable-gpu',
          '--no-proxy-server',
          '--window-size=1440,900',
          '--force-device-scale-factor=1',
          '--hide-scrollbars',
          `--virtual-time-budget=${shot.budget}`,
          `--user-data-dir=${tmpProfile}`,
          `--screenshot=${outFile}`,
          `${BASE_URL}${shot.route}`,
        ],
        { stdio: 'ignore', timeout: 30000 },
      )
      const kb = (fs.statSync(outFile).size / 1024).toFixed(1)
      console.log(`[shots]   Saved ${shot.name} (${kb} KB)`)
    }

    // Verify all screenshots are real rendered pages (not blank)
    const py = `
import os, sys
from PIL import Image, ImageStat
out_dir = r"${OUT_DIR}"
for name in sorted(os.listdir(out_dir)):
    if not name.endswith('.png'): continue
    p = os.path.join(out_dir, name)
    img = Image.open(p).convert('RGB')
    st = ImageStat.Stat(img)
    max_std = max(st.stddev)
    print(f"[shots] Verify {name}: {img.size[0]}x{img.size[1]}, max_std={max_std:.1f}")
    if max_std <= 12:
        print(f"[shots] ERROR: {name} looks blank!", file=sys.stderr)
        sys.exit(2)
`
    execFileSync('python', ['-c', py], { stdio: 'inherit' })
  } finally {
    if (serverProc && serverProc.exitCode === null) {
      try { serverProc.kill() } catch {}
    }
    for (const ext of ['', '-wal', '-shm']) {
      try { fs.rmSync(tmpDb + ext, { force: true }) } catch {}
    }
    try { fs.rmSync(tmpProfile, { recursive: true, force: true }) } catch {}
  }
}

main().catch((err) => {
  console.error('[shots] FAILED:', err)
  process.exit(1)
})
