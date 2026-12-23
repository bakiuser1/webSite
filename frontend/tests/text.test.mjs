import test from 'node:test'
import assert from 'node:assert/strict'
import { tidyText } from '../src/utils/text.ts'

const initial = { trim: true, removeBlank: true, unique: true, order: 'original' }

test('统一换行符，先清理空白再按原序去重，区分大小写', () => {
  const text = '\r\n  项目 2\t\r项目 1\n　\n项目 2\nA\na\n'
  assert.equal(tidyText(text, initial), '项目 2\n项目 1\nA\na')
  assert.equal(tidyText('  \n\t', initial), '')
})

test('选项可独立使用，关闭所有清理时保留缩进、空行和重复行', () => {
  const text = '  A\nA\n   \nA\n'
  const options = { ...initial, trim: false, removeBlank: false, unique: false }
  assert.equal(tidyText(text, options), text)
  assert.equal(tidyText(text, { ...options, removeBlank: true }), '  A\nA\nA')
  assert.equal(tidyText(text, { ...options, unique: true }), '  A\nA\n   \n')
})

test('升序和降序都按数字大小排列', () => {
  const text = '项目 10\n项目 2\n项目 1'
  assert.equal(tidyText(text, { ...initial, order: 'asc' }), '项目 1\n项目 2\n项目 10')
  assert.equal(tidyText(text, { ...initial, order: 'desc' }), text)
})
