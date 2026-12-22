const fs = require('node:fs')
const path = require('node:path')
const base = process.env.DSH_INSTALL_DIR
const docs = path.join(base, 'docs', 'user')
function walk(dir, depth) {
  if (depth > 3) return
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    if (e.isDirectory()) walk(path.join(dir, e.name), depth + 1)
    else console.log(path.relative(docs, path.join(dir, e.name)))
  }
}
walk(docs, 0)