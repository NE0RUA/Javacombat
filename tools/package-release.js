const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const { execFileSync } = require('node:child_process')

const STUDIO_DIR = path.resolve(__dirname, '..')
const PKG_VERSION = JSON.parse(fs.readFileSync(path.join(STUDIO_DIR, 'package.json'), 'utf8')).version || '1.2.1'
const RELEASE_DIR = path.join(STUDIO_DIR, 'release')
const STAGING_DIR = path.join(RELEASE_DIR, '_staging')
const PAYLOAD_DIR = path.join(STAGING_DIR, 'payload')

const JDK_HOME = fs.existsSync('F:\\DEV\\JAVA\\bin\\jlink.exe')
  ? 'F:\\DEV\\JAVA'
  : (process.env.JAVA_HOME || '')
const JLINK_BIN = path.join(JDK_HOME, 'bin', 'jlink.exe')
const NODE_EXE = process.execPath
const CSC_BIN = 'C:\\Windows\\Microsoft.NET\\Framework64\\v4.0.30319\\csc.exe'
const COCO_SRC_ROOT = [
  path.resolve(STUDIO_DIR, '..', 'Codecombat', 'app', 'assets', 'images'),
  path.resolve(STUDIO_DIR, '..', 'app', 'assets', 'images'),
].find(p => fs.existsSync(p)) || path.resolve(STUDIO_DIR, '..', 'Codecombat', 'app', 'assets', 'images')

const REFERENCED_COCO_ASSETS = [
  'pages/play/duck_anya.png',
  'pages/play/duck_okar.png',
  'pages/play/duck_hattori.png',
  'pages/play/duck_ida.png',
  'pages/play/duck_amara.png',
  'pages/play/duck_arryn.png',
  'pages/play/duck_illia.png',
  'pages/play/duck_omarn.png',
  'pages/play/duck_pender.png',
  'pages/play/duck_ritic.png',
  'pages/play/duck_senick.png',
  'pages/play/duck_nalfar.png',
  'pages/courses/banners/arena-dueling-grounds.png',
]

const JLINK_MODULES = [
  'java.base',
  'java.compiler',
  'java.desktop',
  'java.instrument',
  'java.logging',
  'java.management',
  'java.naming',
  'java.net.http',
  'java.scripting',
  'java.sql',
  'java.sql.rowset',
  'java.transaction.xa',
  'java.xml',
  'jdk.charsets',
  'jdk.compiler',
  'jdk.net',
  'jdk.unsupported',
  'jdk.zipfs',
].join(',')

function log(msg) {
  console.log(`[package] ${msg}`)
}

function ensureCleanDir(dir) {
  fs.rmSync(dir, { recursive: true, force: true })
  fs.mkdirSync(dir, { recursive: true })
}

function copyDirFiltered(src, dst, filterFn = () => true) {
  fs.mkdirSync(dst, { recursive: true })
  for (const ent of fs.readdirSync(src, { withFileTypes: true })) {
    const s = path.join(src, ent.name)
    const d = path.join(dst, ent.name)
    if (!filterFn(s, ent)) continue
    if (ent.isDirectory()) {
      copyDirFiltered(s, d, filterFn)
    } else if (ent.isFile()) {
      fs.copyFileSync(s, d)
    }
  }
}

function writeCrlfUtf8(filePath, content) {
  const normalized = content.replace(/\r?\n/g, '\r\n')
  fs.mkdirSync(path.dirname(filePath), { recursive: true })
  fs.writeFileSync(filePath, normalized, 'utf8')
}

function runPowerShell(script) {
  execFileSync('powershell.exe', ['-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-Command', script], {
    stdio: 'inherit',
  })
}

function generateIcon(outIco) {
  const prebuiltIco = path.join(STUDIO_DIR, 'tools', 'desktop', 'javacombat.ico')
  if (fs.existsSync(prebuiltIco)) {
    fs.copyFileSync(prebuiltIco, outIco)
    log('Copied pre-rendered mobile launcher icon tools/desktop/javacombat.ico')
    return
  }
  log('Generating multi-resolution javacombat.ico from mobile launcher icon (app_icon.png) ...')
  const srcPng = fs.existsSync(path.join(STUDIO_DIR, 'assets', 'mobile-art', 'app_icon.png'))
    ? path.join(STUDIO_DIR, 'assets', 'mobile-art', 'app_icon.png')
    : path.join(COCO_SRC_ROOT, 'pages/play/duck_anya.png')
  if (!fs.existsSync(srcPng)) throw new Error(`Missing source icon PNG: ${srcPng}`)
  const py = `
from PIL import Image
img = Image.open(r"${srcPng}").convert("RGBA")
w, h = img.size
side = max(w, h)
canvas = Image.new("RGBA", (side, side), (15, 23, 42, 0))
canvas.paste(img, ((side - w) // 2, (side - h) // 2), img)
canvas.save(r"${outIco}", format="ICO", sizes=[(16,16),(32,32),(48,48),(64,64),(128,128),(256,256)])
`
  execFileSync('python', ['-c', py], { stdio: 'inherit' })
}

function buildPayloadScripts(payloadDir) {
  const startBat = `@echo off
chcp 65001 >nul
setlocal
title JavaCombat 运行中 — 请保持此窗口开启，关闭即退出

set "ROOT=%~dp0"
set "NODE_EXE=%ROOT%runtime\\node\\node.exe"
set "JAVACOMBAT_JDK_HOME=%ROOT%runtime\\jdk"
set "JAVACOMBAT_DB_PATH=%ROOT%user-data\\progress.sqlite"
set "JAVACOMBAT_URL_FILE=%TEMP%\\javacombat_url_%RANDOM%_%RANDOM%.txt"

if not exist "%NODE_EXE%" (
  echo [错误] 未找到内置运行环境：%NODE_EXE%
  pause
  exit /b 1
)
if not exist "%JAVACOMBAT_JDK_HOME%\\bin\\javac.exe" (
  echo [错误] 未找到内置 JDK：%JAVACOMBAT_JDK_HOME%
  pause
  exit /b 1
)
if not exist "%ROOT%user-data" mkdir "%ROOT%user-data"

"%NODE_EXE%" -e "const http=require('http');const req=http.get({host:'127.0.0.1',port:3000,path:'/api/health',timeout:700},r=>{let b='';r.on('data',c=>b+=c);r.on('end',()=>{try{const d=JSON.parse(b);process.exit(r.statusCode===200&&d.ok&&d.app==='JavaCombat'?0:1)}catch{process.exit(1)}})});req.on('error',()=>process.exit(1));req.on('timeout',()=>{req.destroy();process.exit(1)});"
if %errorlevel%==0 (
  echo [JavaCombat] 检测到服务已在运行，正在为你打开浏览器...
  start "" "http://127.0.0.1:3000"
  timeout /t 2 /nobreak >nul
  exit /b 0
)

echo ================================================================
echo   JavaCombat v${PKG_VERSION} 正在启动...
echo   已内置 Node.js + JDK 27 精简判题环境，无需额外配置
echo   浏览器将自动打开；学习期间请保持此窗口开启，关闭窗口即退出。
echo ================================================================

if exist "%JAVACOMBAT_URL_FILE%" del /f /q "%JAVACOMBAT_URL_FILE%" >nul 2>nul
start "" /b "%NODE_EXE%" "%ROOT%app\\server\\open-browser.js" "%JAVACOMBAT_URL_FILE%"

"%NODE_EXE%" "%ROOT%app\\server\\index.js"
set "EXIT_CODE=%errorlevel%"
if exist "%JAVACOMBAT_URL_FILE%" del /f /q "%JAVACOMBAT_URL_FILE%" >nul 2>nul
if not "%EXIT_CODE%"=="0" (
  echo.
  echo [提示] 服务异常退出（错误码 %EXIT_CODE%），请查看上方信息。
  pause
)
`

  const uninstallBat = `@echo off
chcp 65001 >nul
setlocal
title 卸载 JavaCombat

set "INSTALL_DIR=%~dp0"
if "%INSTALL_DIR:~-1%"=="\\" set "INSTALL_DIR=%INSTALL_DIR:~0,-1%"

echo ================================================================
echo   即将卸载 JavaCombat
echo   目录：%INSTALL_DIR%
echo ================================================================
choice /C YN /M "确定要卸载吗？(Y=继续, N=取消)"
if errorlevel 2 exit /b 0

choice /C YN /M "是否同时删除你的学习进度与错题记录 (user-data)？(Y=删除, N=保留)"
set "DEL_DATA=0"
if errorlevel 1 if not errorlevel 2 set "DEL_DATA=1"

  del /f /q "%USERPROFILE%\\Desktop\\JavaCombat.lnk" >nul 2>nul
rd /s /q "%APPDATA%\\Microsoft\\Windows\\Start Menu\\Programs\\JavaCombat" >nul 2>nul
reg delete "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\JavaCombat" /f >nul 2>nul
taskkill /IM JavaCombat.exe /F >nul 2>nul

echo 正在清理安装文件...
if "%DEL_DATA%"=="1" (
  start "" /min cmd.exe /c "ping 127.0.0.1 -n 3 >nul & rd /s /q ""%INSTALL_DIR%"""
) else (
  start "" /min cmd.exe /c "ping 127.0.0.1 -n 3 >nul & rd /s /q ""%INSTALL_DIR%\\app"" & rd /s /q ""%INSTALL_DIR%\\runtime"" & del /f /q ""%INSTALL_DIR%\\JavaCombat.exe"" ""%INSTALL_DIR%\\Microsoft.Web.WebView2.Core.dll"" ""%INSTALL_DIR%\\Microsoft.Web.WebView2.WinForms.dll"" ""%INSTALL_DIR%\\WebView2Loader.dll"" ""%INSTALL_DIR%\\javacombat.ico"" ""%INSTALL_DIR%\\启动JavaCombat_调试模式.bat"" ""%INSTALL_DIR%\\卸载JavaCombat.bat"""
  echo 已保留你的学习进度目录：%INSTALL_DIR%\\user-data
)

echo 卸载完成！此窗口即将关闭。
timeout /t 2 /nobreak >nul
exit /b 0
`

  writeCrlfUtf8(path.join(payloadDir, '启动JavaCombat_调试模式.bat'), startBat)
  writeCrlfUtf8(path.join(payloadDir, '卸载JavaCombat.bat'), uninstallBat)
}

function zipDirectory(sourceDir, outZip) {
  fs.rmSync(outZip, { force: true })
  const srcEsc = sourceDir.replace(/'/g, "''")
  const dstEsc = outZip.replace(/'/g, "''")
  runPowerShell(
    `Add-Type -AssemblyName System.IO.Compression.FileSystem; [System.IO.Compression.ZipFile]::CreateFromDirectory('${srcEsc}', '${dstEsc}', [System.IO.Compression.CompressionLevel]::Optimal, $false)`
  )
}

function appendPayloadWithFooter(stubExe, payloadZip, outExe) {
  fs.rmSync(outExe, { force: true })
  const stubStat = fs.statSync(stubExe)
  const payloadStat = fs.statSync(payloadZip)
  const outFd = fs.openSync(outExe, 'w')

  const copyInto = (srcPath) => {
    const fd = fs.openSync(srcPath, 'r')
    const buf = Buffer.allocUnsafe(4 * 1024 * 1024)
    try {
      while (true) {
        const bytesRead = fs.readSync(fd, buf, 0, buf.length, null)
        if (bytesRead <= 0) break
        fs.writeSync(outFd, buf, 0, bytesRead)
      }
    } finally {
      fs.closeSync(fd)
    }
  }

  try {
    copyInto(stubExe)
    copyInto(payloadZip)
    const footer = Buffer.alloc(24)
    footer.writeBigInt64LE(BigInt(stubStat.size), 0)
    footer.writeBigInt64LE(BigInt(payloadStat.size), 8)
    footer.write('JCPKG001', 16, 'ascii')
    fs.writeSync(outFd, footer, 0, 24)
  } finally {
    fs.closeSync(outFd)
  }
}

function sha256File(filePath) {
  const hash = crypto.createHash('sha256')
  const fd = fs.openSync(filePath, 'r')
  const buf = Buffer.allocUnsafe(4 * 1024 * 1024)
  try {
    while (true) {
      const n = fs.readSync(fd, buf, 0, buf.length, null)
      if (n <= 0) break
      hash.update(buf.subarray(0, n))
    }
  } finally {
    fs.closeSync(fd)
  }
  return hash.digest('hex').toUpperCase()
}

function dirSize(dir) {
  let total = 0
  for (const ent of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, ent.name)
    if (ent.isDirectory()) total += dirSize(p)
    else total += fs.statSync(p).size
  }
  return total
}

function fmtMB(bytes) {
  return `${(bytes / 1024 / 1024).toFixed(2)} MB`
}

function main() {
  if (!fs.existsSync(JLINK_BIN)) throw new Error(`jlink.exe not found at ${JLINK_BIN}`)
  if (!fs.existsSync(CSC_BIN)) throw new Error(`csc.exe not found at ${CSC_BIN}`)
  if (!fs.existsSync(path.join(STUDIO_DIR, 'client', 'dist', 'index.html'))) {
    throw new Error('client/dist missing. Run `npm run build:client` first.')
  }
  if (!fs.existsSync(path.join(STUDIO_DIR, 'client', 'dist', 'splash-bg.jpg'))) {
    throw new Error('client/dist/splash-bg.jpg missing. Run `node tools/generate-splash-bg.js` and `npm run build:client` first.')
  }

  fs.mkdirSync(RELEASE_DIR, { recursive: true })
  ensureCleanDir(STAGING_DIR)
  fs.mkdirSync(PAYLOAD_DIR, { recursive: true })

  // 1. Generate icon
  const icoPath = path.join(STAGING_DIR, 'javacombat.ico')
  generateIcon(icoPath)
  fs.copyFileSync(icoPath, path.join(PAYLOAD_DIR, 'javacombat.ico'))

  // 2. Build trimmed JDK 27 via jlink
  const runtimeJdkDir = path.join(PAYLOAD_DIR, 'runtime', 'jdk')
  log(`Running jlink with modules: ${JLINK_MODULES}`)
  execFileSync(JLINK_BIN, [
    '--module-path', path.join(JDK_HOME, 'jmods'),
    '--add-modules', JLINK_MODULES,
    '--strip-debug',
    '--no-header-files',
    '--no-man-pages',
    '--compress=zip-6',
    '--output', runtimeJdkDir,
  ], { stdio: 'inherit' })
  log(`Trimmed JDK 27 size: ${fmtMB(dirSize(runtimeJdkDir))}`)

  // 3. Copy standalone Node.js binary
  const runtimeNodeDir = path.join(PAYLOAD_DIR, 'runtime', 'node')
  fs.mkdirSync(runtimeNodeDir, { recursive: true })
  fs.copyFileSync(NODE_EXE, path.join(runtimeNodeDir, 'node.exe'))
  log(`Bundled Node.js size: ${fmtMB(fs.statSync(path.join(runtimeNodeDir, 'node.exe')).size)}`)

  // 4. Copy application files
  const appDir = path.join(PAYLOAD_DIR, 'app')
  fs.mkdirSync(appDir, { recursive: true })
  fs.copyFileSync(path.join(STUDIO_DIR, 'package.json'), path.join(appDir, 'package.json'))

  copyDirFiltered(path.join(STUDIO_DIR, 'server'), path.join(appDir, 'server'), (s) => {
    const rel = path.relative(path.join(STUDIO_DIR, 'server'), s).replace(/\\/g, '/')
    return !(rel === 'tests' || rel.startsWith('tests/'))
  })
  copyDirFiltered(path.join(STUDIO_DIR, 'node_modules'), path.join(appDir, 'node_modules'))
  copyDirFiltered(path.join(STUDIO_DIR, 'client', 'dist'), path.join(appDir, 'client', 'dist'))
  copyDirFiltered(path.join(STUDIO_DIR, 'data'), path.join(appDir, 'data'), (_s, ent) => {
    if (ent.isDirectory() && ent.name === 'webview2-cache') return false
    return !/\.sqlite(-wal|-shm)?$/i.test(ent.name)
  })
  copyDirFiltered(path.join(STUDIO_DIR, 'java-sdk', 'arena-sdk', 'out'), path.join(appDir, 'java-sdk', 'arena-sdk', 'out'))
  copyDirFiltered(path.join(STUDIO_DIR, 'java-sdk', 'judge-harness', 'out'), path.join(appDir, 'java-sdk', 'judge-harness', 'out'))
  fs.mkdirSync(path.join(appDir, 'java-sdk', 'lib'), { recursive: true })
  for (const jar of ['h2.jar', 'commons-dbutils-1.7.jar']) {
    fs.copyFileSync(path.join(STUDIO_DIR, 'java-sdk', 'lib', jar), path.join(appDir, 'java-sdk', 'lib', jar))
  }

  // Copy bundled mobile-art character, boss, enemy, and banner PNG assets
  const mobileArtSrc = path.join(STUDIO_DIR, 'assets', 'mobile-art')
  if (!fs.existsSync(mobileArtSrc)) throw new Error(`Missing mobile-art directory: ${mobileArtSrc}`)
  copyDirFiltered(mobileArtSrc, path.join(appDir, 'assets', 'mobile-art'))

  // Optionally copy legacy CodeCombat PNG assets if present locally
  if (fs.existsSync(COCO_SRC_ROOT)) {
    const assetsDst = path.join(appDir, 'assets', 'coco-assets')
    for (const rel of REFERENCED_COCO_ASSETS) {
      const src = path.join(COCO_SRC_ROOT, rel)
      if (!fs.existsSync(src)) continue
      const dst = path.join(assetsDst, rel)
      fs.mkdirSync(path.dirname(dst), { recursive: true })
      fs.copyFileSync(src, dst)
    }
  }

  // 5. Build native desktop client (JavaCombat.exe + WebView2 DLLs) & copy into payload
  log('Building native desktop client JavaCombat.exe ...')
  execFileSync(NODE_EXE, [path.join(STUDIO_DIR, 'tools', 'build-desktop.js')], { stdio: 'inherit' })
  for (const f of ['JavaCombat.exe', 'Microsoft.Web.WebView2.Core.dll', 'Microsoft.Web.WebView2.WinForms.dll', 'WebView2Loader.dll']) {
    fs.copyFileSync(path.join(STUDIO_DIR, f), path.join(PAYLOAD_DIR, f))
  }

  // 6. Optional debug fallback launcher & uninstaller scripts
  buildPayloadScripts(PAYLOAD_DIR)
  log(`Uncompressed payload total size: ${fmtMB(dirSize(PAYLOAD_DIR))}`)

  // 6. Compress payload.zip
  const payloadZip = path.join(STAGING_DIR, 'payload.zip')
  log('Compressing payload.zip (Optimal) ...')
  zipDirectory(PAYLOAD_DIR, payloadZip)
  log(`payload.zip size: ${fmtMB(fs.statSync(payloadZip).size)}`)

  // 7. Compile Installer.cs -> InstallerStub.exe
  const installerCs = path.join(STUDIO_DIR, 'tools', 'packager', 'Installer.cs')
  const stubExe = path.join(STAGING_DIR, 'InstallerStub.exe')
  log('Compiling C# WinForms InstallerStub.exe ...')
  execFileSync(CSC_BIN, [
    '/nologo',
    '/target:winexe',
    '/optimize+',
    '/platform:x64',
    `/win32icon:${icoPath}`,
    `/win32manifest:${path.join(STUDIO_DIR, 'tools', 'desktop', 'app.manifest')}`,
    `/out:${stubExe}`,
    '/r:System.Windows.Forms.dll',
    '/r:System.Drawing.dll',
    '/r:System.IO.Compression.dll',
    '/r:System.IO.Compression.FileSystem.dll',
    installerCs,
  ], { stdio: 'inherit' })

  // 8. Concatenate stub + payload.zip + 24-byte footer -> final Setup EXE
  const setupExe = path.join(RELEASE_DIR, `JavaCombat-Setup-v${PKG_VERSION}-Win64.exe`)
  log('Assembling single-file installer EXE ...')
  appendPayloadWithFooter(stubExe, payloadZip, setupExe)

  // 9. Ensure legacy release artifacts are removed (single latest EXE only)
  for (const oldFile of ['JavaCombat-v1.0-Win64-绿色版.zip', 'JavaCombat-Setup-v1.0-Win64.exe', 'JavaCombat-Setup-v1.1-Win64.exe', 'JavaCombat-Setup-v1.2.0-Win64.exe']) {
    const oldPath = path.join(RELEASE_DIR, oldFile)
    if (fs.existsSync(oldPath)) {
      fs.rmSync(oldPath, { force: true })
      log(`Removed legacy release artifact: ${oldPath}`)
    }
  }

  // 10. Clean staging
  fs.rmSync(STAGING_DIR, { recursive: true, force: true })

  log('==========================================================')
  log(`Setup EXE:     ${setupExe}`)
  log(`  Size:        ${fmtMB(fs.statSync(setupExe).size)}`)
  const exeSha = sha256File(setupExe)
  fs.writeFileSync(path.join(RELEASE_DIR, 'SHA256SUMS.txt'), `${exeSha}  ${path.basename(setupExe)}\n`, 'utf8')
  log(`  SHA-256:     ${exeSha}`)
  log('==========================================================')
}

main()
