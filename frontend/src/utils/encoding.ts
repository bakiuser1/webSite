export type Encoding = 'base64' | 'url'

function encodeBase64(source: string): string {
  // TextEncoder 默认会静默替换未配对的代理项。
  if (/[\uD800-\uDFFF]/u.test(source)) {
    throw new Error('文本包含无效字符，无法进行 Base64 编码。')
  }
  const bytes = new TextEncoder().encode(source)
  // 分块传参，避免长文本超出 String.fromCharCode 的参数数量限制。
  const chunkSize = 16384
  let binary = ''
  for (let i = 0; i < bytes.length; i += chunkSize) {
    binary += String.fromCharCode(...bytes.subarray(i, i + chunkSize))
  }
  return btoa(binary)
}

function decodeBase64(source: string): string {
  let binary: string
  try {
    binary = atob(source.replace(/\s+/g, ''))
  } catch {
    throw new Error('Base64 格式有误，请检查字符和末尾的填充符。')
  }

  const bytes = new Uint8Array(binary.length)
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i)
  }
  try {
    return new TextDecoder('utf-8', { fatal: true, ignoreBOM: true }).decode(bytes)
  } catch {
    throw new Error('解码结果不是有效的 UTF-8 文本。')
  }
}

export function convertText(source: string, format: Encoding, direction: 'encode' | 'decode'): string {
  if (format === 'base64') {
    return direction === 'encode' ? encodeBase64(source) : decodeBase64(source)
  }

  try {
    return direction === 'encode' ? encodeURIComponent(source) : decodeURIComponent(source)
  } catch {
    throw new Error(direction === 'encode'
      ? '文本包含无效字符，无法进行 URL 编码。'
      : 'URL 编码有误，请检查百分号后的两位十六进制数字和 UTF-8 编码。')
  }
}
