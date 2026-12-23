import test from 'node:test'
import assert from 'node:assert/strict'
import { formatJson, tokenizeJson } from '../src/utils/json.ts'

test('按 2 或 4 空格排版，保留空容器，压缩时仅移除字符串外的空白', () => {
  const value = { '中 文': [null, true, 10, ['a  b', {}, []], { k: false }] }
  const source = JSON.stringify(value, null, '\t').replaceAll('\n', '\r\n')
  for (const indent of [0, 2, 4]) {
    assert.equal(formatJson(source, indent), JSON.stringify(value, null, indent))
  }
  for (const scalar of ['null', 'true', '-0', '"a  b"', '{}', '[]']) {
    assert.equal(formatJson(' ' + scalar + '\r\n', 4), scalar)
  }
})

test('大整数、指数、重复键、数字键顺序和字符串转义原样保留', () => {
  const source = String.raw`{"8":90071992547409931234,"2":1.230e+400,"8":-0,"s":"\" , : [ ] { } \\ \/ \u0041 \n"}`
  const pretty = formatJson(source, 2)
  assert.equal(formatJson(pretty, 0), source)
  assert.equal(formatJson(pretty, 2), pretty)
})

test('高亮保留所有字符，正确区分键、值和标点', () => {
  const source = ' {\r\n  "a" : ["true: 1", -1.23e-4, true, false, null, "字😀"]\r\n}'
  const parts = Array.from(tokenizeJson(source))
  assert.equal(parts.map(({ text }) => text).join(''), source)
  assert.deepEqual(parts.map(({ kind }) => kind).filter(kind => kind !== 'plain'),
    ['key', 'string', 'number', 'boolean', 'boolean', 'null', 'string'])
})

test('错误提示包含行列信息，不直接展示输入内容', () => {
  assert.throws(() => formatJson('  ', 2), /请输入/)
  assert.throws(() => formatJson('{\n "a": 3,\n}', 2), /第 3 行，第 1 列/)
  assert.throws(() => formatJson('[1,\r\n  ]', 2), /第 2 行，第 3 列/)
  assert.throws(() => formatJson('{"s": secret}', 0), error => !error.message.includes('secret'))
  assert.throws(() => formatJson('[1,', 2), /第 1 行，第 4 列/)
})

test('深层嵌套限制额外缩进，压缩模式仍可用', () => {
  const source = '['.repeat(3000) + 'null' + ']'.repeat(3000)
  assert.throws(() => formatJson(source, 4), /压缩/)
  assert.equal(formatJson(source, 0), source)
})

test('超长字符串不会触发正则回溯栈溢出', () => {
  const source = JSON.stringify('a'.repeat(8 * 1024 * 1024))
  assert.equal(formatJson(source, 2), source)
})
