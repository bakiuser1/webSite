export interface TextOptions {
  trim: boolean
  removeBlank: boolean
  unique: boolean
  order: 'original' | 'asc' | 'desc'
}

const collator = new Intl.Collator('zh-CN', { numeric: true })

export function tidyText(source: string, options: TextOptions): string {
  let lines = source.split(/\r\n?|\n/)
  if (options.trim) lines = lines.map(line => line.trim())
  if (options.removeBlank) lines = lines.filter(line => line.trim())
  if (options.unique) lines = [...new Set(lines)]
  if (options.order !== 'original') {
    const direction = options.order === 'asc' ? 1 : -1
    lines.sort((a, b) => direction * collator.compare(a, b))
  }
  return lines.join('\n')
}
