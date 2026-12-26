const fs = require('node:fs')
const path = require('node:path')
const { execFileSync } = require('node:child_process')

const OUT_DIR = path.join(__dirname, 'webview2')
const VERSION = '1.0.4443.33'
const NUPKG_URL = `https://api.nuget.org/v3-flatcontainer/microsoft.web.webview2/${VERSION}/microsoft.web.webview2.${VERSION}.nupkg`
const REQUIRED_FILES = [
  'Microsoft.Web.WebView2.Core.dll',
  'Microsoft.Web.WebView2.WinForms.dll',
  'WebView2Loader.dll',
]

function allPresent() {
  return REQUIRED_FILES.every(f => fs.existsSync(path.join(OUT_DIR, f)))
}

function main() {
  if (allPresent()) {
    console.log('[webview2] SDK DLLs already present in', OUT_DIR)
    for (const f of REQUIRED_FILES) {
      const sz = fs.statSync(path.join(OUT_DIR, f)).size
      console.log(`  - ${f}: ${(sz / 1024).toFixed(1)} KB`)
    }
    return
  }

  fs.mkdirSync(OUT_DIR, { recursive: true })
  const tmpPkg = path.join(OUT_DIR, `webview2-${VERSION}.nupkg`)
  const outEsc = OUT_DIR.replace(/'/g, "''")
  const pkgEsc = tmpPkg.replace(/'/g, "''")

  const ps = `
$ErrorActionPreference = 'Stop'
$url = '${NUPKG_URL}'
$pkg = '${pkgEsc}'
try {
  Invoke-WebRequest -Uri $url -OutFile $pkg -TimeoutSec 30 -UseBasicParsing
} catch {
  Write-Host '[webview2] Direct download failed, retrying via proxy 127.0.0.1:7897...'
  Invoke-WebRequest -Uri $url -OutFile $pkg -Proxy 'http://127.0.0.1:7897' -TimeoutSec 30 -UseBasicParsing
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$z = [System.IO.Compression.ZipFile]::OpenRead($pkg)
try {
  function Extract-First([string[]]$candidates, [string]$destName) {
    foreach ($c in $candidates) {
      $entry = $z.Entries | Where-Object { $_.FullName.Replace('\\','/') -eq $c } | Select-Object -First 1
      if ($entry) {
        $dst = Join-Path '${outEsc}' $destName
        [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $dst, $true)
        Write-Host "[webview2] Extracted $c -> $destName ($([math]::Round($entry.Length/1KB,1)) KB)"
        return
      }
    }
    throw "Required entry not found for $destName (tried: $($candidates -join ', '))"
  }
  Extract-First @('lib/net462/Microsoft.Web.WebView2.Core.dll', 'lib/net45/Microsoft.Web.WebView2.Core.dll') 'Microsoft.Web.WebView2.Core.dll'
  Extract-First @('lib/net462/Microsoft.Web.WebView2.WinForms.dll', 'lib/net45/Microsoft.Web.WebView2.WinForms.dll') 'Microsoft.Web.WebView2.WinForms.dll'
  Extract-First @('runtimes/win-x64/native/WebView2Loader.dll') 'WebView2Loader.dll'
} finally {
  $z.Dispose()
}
Remove-Item -Force $pkg -ErrorAction SilentlyContinue
`
  execFileSync('powershell.exe', ['-NoProfile', '-NonInteractive', '-ExecutionPolicy', 'Bypass', '-Command', ps], {
    stdio: 'inherit',
  })

  if (!allPresent()) throw new Error('WebView2 SDK extraction incomplete!')
  console.log('[webview2] Ready!')
}

main()
