const fs = require('node:fs')
const path = require('node:path')
const { execFileSync } = require('node:child_process')

const STUDIO_DIR = path.resolve(__dirname, '..')
const DESKTOP_DIR = path.join(STUDIO_DIR, 'tools', 'desktop')
const WV2_DIR = path.join(DESKTOP_DIR, 'webview2')
const ICO_PATH = path.join(DESKTOP_DIR, 'javacombat.ico')
const COCO_ICON_PNG = [
  path.join(STUDIO_DIR, 'assets', 'mobile-art', 'characters', 'char_whale.png'),
  path.resolve(STUDIO_DIR, '..', 'Codecombat', 'app', 'assets', 'images', 'pages', 'play', 'duck_anya.png'),
  path.resolve(STUDIO_DIR, '..', 'app', 'assets', 'images', 'pages', 'play', 'duck_anya.png'),
].find(p => fs.existsSync(p)) || path.join(STUDIO_DIR, 'assets', 'mobile-art', 'characters', 'char_whale.png')
const CSC_BIN = 'C:\\Windows\\Microsoft.NET\\Framework64\\v4.0.30319\\csc.exe'

const WV2_DLLS = [
  'Microsoft.Web.WebView2.Core.dll',
  'Microsoft.Web.WebView2.WinForms.dll',
  'WebView2Loader.dll',
]

function ensureIcon(outIco) {
  if (fs.existsSync(outIco)) return
  if (!fs.existsSync(COCO_ICON_PNG)) throw new Error(`Missing source icon PNG: ${COCO_ICON_PNG}`)
  console.log('[desktop] Generating javacombat.ico ...')
  const py = `
from PIL import Image
img = Image.open(r"${COCO_ICON_PNG}").convert("RGBA")
w, h = img.size
side = max(w, h)
canvas = Image.new("RGBA", (side, side), (15, 23, 42, 0))
canvas.paste(img, ((side - w) // 2, (side - h) // 2), img)
canvas.save(r"${outIco}", format="ICO", sizes=[(16,16),(32,32),(48,48),(64,64),(128,128),(256,256)])
`
  execFileSync('python', ['-c', py], { stdio: 'inherit' })
}

function main() {
  if (!fs.existsSync(CSC_BIN)) throw new Error(`csc.exe not found at ${CSC_BIN}`)

  // 1. Ensure WebView2 SDK DLLs exist
  execFileSync(process.execPath, [path.join(DESKTOP_DIR, 'fetch-webview2.js')], { stdio: 'inherit' })

  // 2. Ensure icon exists
  ensureIcon(ICO_PATH)

  // 3. Compile GameHost.cs -> JavaCombat.exe
  const outExe = path.join(STUDIO_DIR, 'JavaCombat.exe')
  const csPath = path.join(DESKTOP_DIR, 'GameHost.cs')
  console.log('[desktop] Compiling JavaCombat.exe (WinForms + WebView2, zero CMD window) ...')
  execFileSync(CSC_BIN, [
    '/nologo',
    '/target:winexe',
    '/platform:x64',
    '/optimize+',
    `/win32icon:${ICO_PATH}`,
    `/win32manifest:${path.join(DESKTOP_DIR, 'app.manifest')}`,
    `/out:${outExe}`,
    '/r:System.Windows.Forms.dll',
    '/r:System.Drawing.dll',
    '/r:System.Net.Http.dll',
    `/r:${path.join(WV2_DIR, 'Microsoft.Web.WebView2.Core.dll')}`,
    `/r:${path.join(WV2_DIR, 'Microsoft.Web.WebView2.WinForms.dll')}`,
    csPath,
  ], { stdio: 'inherit' })

  // 4. Copy WebView2 DLLs alongside JavaCombat.exe so workspace EXE runs standalone
  for (const dll of WV2_DLLS) {
    fs.copyFileSync(path.join(WV2_DIR, dll), path.join(STUDIO_DIR, dll))
  }

  const exeKb = (fs.statSync(outExe).size / 1024).toFixed(1)
  console.log(`[desktop] Built ${outExe} (${exeKb} KB) + 3 WebView2 DLLs`)
}

main()
