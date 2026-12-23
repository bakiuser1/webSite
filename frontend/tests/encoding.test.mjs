import assert from 'node:assert/strict'
import test from 'node:test'
import { convertText } from '../src/utils/encoding.ts'

test('Base64 按 UTF-8 编码，保留开头的 BOM 和空白字符', () => {
  for (const source of ['', '中文🌍', '\uFEFF  早上好\r\n', '🌿a'.repeat(50000)]) {
    const encoded = convertText(source, 'base64', 'encode')
    assert.equal(encoded, Buffer.from(source).toString('base64'))
    assert.equal(convertText(encoded, 'base64', 'decode'), source)
  }
})

test('Base64 解码允许空白和省略填充符', () => {
  assert.equal(convertText(' Zg==\r\n', 'base64', 'decode'), 'f')
  assert.equal(convertText('Z g', 'base64', 'decode'), 'f')
  assert.equal(convertText('Z\tm8', 'base64', 'decode'), 'fo')
})

test('分别提示 Base64 格式错误和非 UTF-8 内容', () => {
  for (const invalid of ['a', 'Zg=', 'Z=g=', 'Zg==!', '#']) {
    assert.throws(() => convertText(invalid, 'base64', 'decode'), /Base64/)
  }
  assert.throws(() => convertText('/w==', 'base64', 'decode'), /UTF-8/)
  assert.throws(() => convertText('\ud800', 'base64', 'encode'), /无效字符/)
})

test('URL 参数编码保留原文中的空格、加号、分隔符和中文', () => {
  const source = '你好 +/&?=%'
  const encoded = '%E4%BD%A0%E5%A5%BD%20%2B%2F%26%3F%3D%25'
  assert.equal(convertText(source, 'url', 'encode'), encoded)
  assert.equal(convertText(encoded, 'url', 'decode'), source)
  assert.equal(convertText('a+b', 'url', 'decode'), 'a+b')
  assert.throws(() => convertText('%xy', 'url', 'decode'), /URL/)
  assert.throws(() => convertText('%FF', 'url', 'decode'), /URL/)
})
