const fs = require('node:fs')
const os = require('node:os')
const path = require('node:path')
const http = require('node:http')
const { spawn, execFileSync } = require('node:child_process')

const STUDIO_DIR = path.resolve(__dirname, '..')
const SERVER_JS = path.join(STUDIO_DIR, 'server', 'index.js')
const OUT_JPG = path.join(STUDIO_DIR, 'client', 'public', 'splash-bg.jpg')
const PORT = 3097
const BASE_URL = `http://127.0.0.1:${PORT}`

function findBrowser() {
  const candidates = [
    'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
    'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe',
    'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
  ]
  for (const p of candidates) {
    if (fs.existsSync(p)) return p
  }
  throw new Error('No Edge or Chrome executable found for headless screenshot.')
}

function checkHealth() {
  return new Promise((resolve) => {
    const req = http.get(
      { host: '127.0.0.1', port: PORT, path: '/api/health', timeout: 800 },
      (res) => {
        let body = ''
        res.on('data', (c) => (body += c))
        res.on('end', () => {
          try {
            const d = JSON.parse(body)
            resolve(res.statusCode === 200 && d.ok === true)
          } catch {
            resolve(false)
          }
        })
      },
    )
    req.on('error', () => resolve(false))
    req.on('timeout', () => {
      req.destroy()
      resolve(false)
    })
  })
}

async function waitForServer(timeoutMs = 10000) {
  const deadline = Date.now() + timeoutMs
  while (Date.now() < deadline) {
    if (await checkHealth()) return
    await new Promise((r) => setTimeout(r, 150))
  }
  throw new Error(`Temp server failed to respond at ${BASE_URL}/api/health within ${timeoutMs}ms`)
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
  if (!fs.existsSync(path.join(STUDIO_DIR, 'client', 'dist', 'index.html'))) {
    throw new Error('client/dist/index.html missing. Run `npm run build:client` first.')
  }

  const rand = Math.random().toString(36).slice(2, 10)
  const tmpDir = os.tmpdir()
  const tmpDb = path.join(tmpDir, `jc_splash_gen_${rand}.sqlite`)
  const tmpPng = path.join(tmpDir, `jc_splash_raw_${rand}.png`)
  const tmpProfile = path.join(tmpDir, `jc_splash_edge_${rand}`)

  let serverProc = null
  try {
    console.log(`[splash-bg] Starting temp server on ${BASE_URL} ...`)
    serverProc = spawn(process.execPath, [SERVER_JS], {
      cwd: STUDIO_DIR,
      env: {
        ...process.env,
        HOST: '127.0.0.1',
        PORT: String(PORT),
        JAVACOMBAT_DB_PATH: tmpDb,
      },
      stdio: ['ignore', 'pipe', 'pipe'],
    })

    let stderr = ''
    serverProc.stderr.on('data', (c) => {
      if (stderr.length < 2000) stderr += c.toString()
    })

    await waitForServer(10000)
    await markOnboarded()
    if (serverProc.exitCode !== null) {
      throw new Error(`Temp server exited early (${serverProc.exitCode}): ${stderr}`)
    }

    const browser = findBrowser()
    console.log(`[splash-bg] Capturing 1600x900 screenshot via ${path.basename(browser)} ...`)
    fs.mkdirSync(tmpProfile, { recursive: true })
    execFileSync(
      browser,
      [
        '--headless=new',
        '--disable-gpu',
        '--no-proxy-server',
        '--window-size=1600,900',
        '--force-device-scale-factor=1',
        '--hide-scrollbars',
        '--virtual-time-budget=3500',
        `--user-data-dir=${tmpProfile}`,
        `--screenshot=${tmpPng}`,
        `${BASE_URL}/?nosplash=1`,
      ],
      { stdio: 'inherit', timeout: 30000 },
    )

    if (!fs.existsSync(tmpPng)) {
      throw new Error(`Screenshot was not written to ${tmpPng}`)
    }
    const rawBytes = fs.statSync(tmpPng).size
    console.log(`[splash-bg] Raw PNG size: ${(rawBytes / 1024).toFixed(1)} KB`)
    if (rawBytes < 20 * 1024) {
      throw new Error(`Raw PNG too small (${rawBytes} bytes) — likely blank page`)
    }

    fs.mkdirSync(path.dirname(OUT_JPG), { recursive: true })
    const py = `
import sys
from PIL import Image, ImageFilter, ImageStat

src = r"${tmpPng}"
dst = r"${OUT_JPG}"

img = Image.open(src).convert("RGB")
stat = ImageStat.Stat(img)
mean_vals = [round(v, 1) for v in stat.mean]
std_vals = [round(v, 1) for v in stat.stddev]
max_std = max(stat.stddev)
print(f"[splash-bg] Raw image: {img.size[0]}x{img.size[1]}, mean={mean_vals}, std={std_vals}")
if max_std <= 12:
    print("[splash-bg] ERROR: captured image looks blank/flat (max std <= 12)", file=sys.stderr)
    sys.exit(2)

blurred = img.filter(ImageFilter.GaussianBlur(radius=28))
scrim = Image.new("RGB", blurred.size, (7, 8, 13))
final = Image.blend(blurred, scrim, 0.18)
final.save(dst, format="JPEG", quality=86, optimize=True, progressive=True)

import os
fstat = ImageStat.Stat(final)
print(f"[splash-bg] Saved: {dst} ({os.path.getsize(dst)/1024:.1f} KB)")
print(f"[splash-bg] Blurred mean={[round(v,1) for v in fstat.mean]}, std={[round(v,1) for v in fstat.stddev]}")
`
    execFileSync('python', ['-c', py], { stdio: 'inherit' })
  } finally {
    if (serverProc && serverProc.exitCode === null) {
      try { serverProc.kill() } catch { /* ignore */ }
    }
    for (const ext of ['', '-wal', '-shm']) {
      try { fs.rmSync(tmpDb + ext, { force: true }) } catch { /* ignore */ }
    }
    try { fs.rmSync(tmpPng, { force: true }) } catch { /* ignore */ }
    try { fs.rmSync(tmpProfile, { recursive: true, force: true }) } catch { /* ignore */ }
  }
}

main().catch((err) => {
  console.error('[splash-bg] FAILED:', err)
  process.exit(1)
})
