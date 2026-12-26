const fs = require('node:fs')
const path = require('node:path')
const { execFileSync } = require('node:child_process')

const STUDIO = path.resolve(__dirname, '..')
const JAVAC = fs.existsSync('F:\\DEV\\JAVA\\bin\\javac.exe') ? 'F:\\DEV\\JAVA\\bin\\javac.exe' : 'javac'
const H2_JAR = path.join(STUDIO, 'java-sdk', 'lib', 'h2.jar')
const DBUTILS_JAR = path.join(STUDIO, 'java-sdk', 'lib', 'commons-dbutils-1.7.jar')

function walkJava(dir) {
  const out = []
  for (const ent of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, ent.name)
    if (ent.isDirectory()) out.push(...walkJava(full))
    else if (ent.name.endsWith('.java')) out.push(full)
  }
  return out
}

function compileModule(name, srcDir, outDir, cp) {
  fs.rmSync(outDir, { recursive: true, force: true })
  fs.mkdirSync(outDir, { recursive: true })
  const files = walkJava(srcDir)
  const args = ['-encoding', 'UTF-8', '-d', outDir]
  if (cp) args.push('-cp', cp)
  args.push(...files)
  execFileSync(JAVAC, args, { stdio: 'inherit' })
  console.log(`[build-sdk] OK ${name} (${files.length} files -> ${outDir})`)
}

const cp = [H2_JAR, DBUTILS_JAR].filter(p => fs.existsSync(p)).join(path.delimiter)
compileModule(
  'arena-sdk',
  path.join(STUDIO, 'java-sdk', 'arena-sdk', 'src'),
  path.join(STUDIO, 'java-sdk', 'arena-sdk', 'out'),
  ''
)
compileModule(
  'judge-harness',
  path.join(STUDIO, 'java-sdk', 'judge-harness', 'src'),
  path.join(STUDIO, 'java-sdk', 'judge-harness', 'out'),
  cp
)
