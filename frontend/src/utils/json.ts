const maxWhitespace = 8 * 1024 * 1024

function* scanJson(source: string) {
  const tokens = /"|-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?|true|false|null|[{}[\],:]|[ \t\r\n]+|([\s\S])/g
  let match
  while ((match = tokens.exec(source))) {
    const index = match.index
    let invalid = !!match[1]
    if (match[0] === '"') {
      // 直接扫描到未转义的引号，避免用正则匹配超长字符串时耗尽回溯栈。
      let end = index + 1
      while (end < source.length && source[end] !== '"') {
        end += source[end] === '\\' ? 2 : 1
      }
      invalid = end >= source.length
      tokens.lastIndex = end + 1
    }
    yield { text: source.slice(index, tokens.lastIndex), index, invalid }
  }
}

function errorLocation(source: string, message: string): string {
  const location = /line (\d+) column (\d+)\)?(?: of the JSON data)?$/.exec(message)
  if (location) return `第 ${location[1]} 行，第 ${location[2]} 列`

  const position = /at position (\d+)$/.exec(message)
  let offset = position ? Number(position[1]) : undefined
  if (/^Unexpected end/.test(message)) offset = source.length
  if (offset === undefined) {
    let previous = ''
    for (const { text, index, invalid } of scanJson(source)) {
      if (invalid || (previous === ',' && (text === ']' || text === '}'))) {
        offset = index
        break
      }
      if (!/^\s/.test(text)) previous = text
    }
  }
  if (offset === undefined) return 'JSON 格式错误'
  const lines = source.slice(0, offset).split(/\r\n?|\n/)
  return `第 ${lines.length} 行，第 ${lines[lines.length - 1].length + 1} 列`
}

export function formatJson(source: string, indent: 0 | 2 | 4): string {
  if (!source.trim()) throw new Error('请输入 JSON 内容')
  try {
    // 仅用解析器校验。直接排版原文以保留长整数、重复键、键顺序与转义。
    JSON.parse(source)
  } catch (error) {
    const message = error instanceof SyntaxError ? error.message : ''
    const hint = /^Unexpected end/.test(message)
      ? '内容不完整，请检查括号和引号是否闭合'
      : '请检查双引号、逗号和括号'
    throw new Error(`${errorLocation(source, message)}，${hint}`)
  }

  let output = ''
  let previous = ''
  let depth = 0
  let whitespace = 0
  for (const { text } of scanJson(source)) {
    if (/^\s/.test(text)) continue
    const afterOpen = previous === '{' || previous === '['
    const beforeClose = text === '}' || text === ']'
    if (beforeClose) depth--
    if (indent && previous === ':') {
      output += ' '
      whitespace++
    } else if (indent && (previous === ',' || afterOpen !== beforeClose)) {
      // 空对象与空数组的两个括号相邻时不换行。限制深层嵌套产生的额外缩进。
      whitespace += 1 + depth * indent
      if (whitespace > maxWhitespace) throw new Error('缩进后内容过长，请使用压缩模式')
      output += '\n' + ' '.repeat(depth * indent)
    }
    output += text
    if (text === '{' || text === '[') depth++
    previous = text
  }
  return output
}

type TokenKind = 'key' | 'string' | 'number' | 'boolean' | 'null' | 'plain'

export function* tokenizeJson(source: string) {
  for (const { text, index } of scanJson(source)) {
    let kind: TokenKind = 'plain'
    if (text[0] === '"') {
      kind = /^\s*:/.test(source.slice(index + text.length)) ? 'key' : 'string'
    } else if (/^[-\d]/.test(text)) kind = 'number'
    else if (text === 'true' || text === 'false') kind = 'boolean'
    else if (text === 'null') kind = 'null'
    yield { text, kind }
  }
}
