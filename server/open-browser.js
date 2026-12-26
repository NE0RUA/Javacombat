const fs = require('node:fs')
const { spawn } = require('node:child_process')

const urlFile = process.argv[2]
if (!urlFile) process.exit(0)

const deadline = Date.now() + 15000

function openUrl(url) {
  try {
    if (process.platform === 'win32') {
      spawn('cmd.exe', ['/c', 'start', '', url], { detached: true, stdio: 'ignore', windowsHide: true }).unref()
    } else if (process.platform === 'darwin') {
      spawn('open', [url], { detached: true, stdio: 'ignore' }).unref()
    } else {
      spawn('xdg-open', [url], { detached: true, stdio: 'ignore' }).unref()
    }
  } catch { /* ignore */ }
}

function poll() {
  if (fs.existsSync(urlFile)) {
    const url = fs.readFileSync(urlFile, 'utf8').trim()
    if (/^https?:\/\//.test(url)) {
      openUrl(url)
      try { fs.rmSync(urlFile, { force: true }) } catch { /* ignore */ }
      process.exit(0)
    }
  }
  if (Date.now() > deadline) {
    process.exit(0)
  }
  setTimeout(poll, 250)
}

poll()
