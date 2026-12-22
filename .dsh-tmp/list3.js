const fs = require('node:fs')
const path = require('node:path')
const base = process.env.DSH_INSTALL_DIR
const pkgDir = path.join(base, '..', 'dsh-llm-pi-ai')
console.log('dir:', pkgDir)
for (const e of fs.readdirSync(pkgDir)) console.log(' -', e)
const readme = path.join(pkgDir, 'README.zh.md')
if (fs.existsSync(readme)) {
  const t = fs.readFileSync(readme, 'utf8').split(/\r?\n/)
  console.log('=== README head ===')
  console.log(t.slice(0, 80).join('\n'))
}