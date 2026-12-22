import http, { API_BASE_URL, ApiResult, handleUnauthorized } from './http'

export interface ModelConfigVO {
  id: number
  provider: string
  modelName: string
  maskedKey: string
  baseUrl: string
  enabled: boolean
}

export interface ModelConfigRequest {
  provider: string
  modelName: string
  apiKey: string
  baseUrl: string
}

export interface ConversationVO {
  id: number
  title: string
  modelConfigId: number | null
  updatedAt: string
}

export interface MessageVO {
  role: string
  content: string
  createdAt: string
}

export interface AttachmentVO {
  id: number
  fileName: string
  fileUrl: string
  fileSize: number
  contentType: string
  kind: string
}

// ===== 模型配置 =====
export function listModelConfigs(): Promise<ApiResult<ModelConfigVO[]>> {
  return http.get('/ai/model-configs') as unknown as Promise<ApiResult<ModelConfigVO[]>>
}
export function createModelConfig(p: ModelConfigRequest): Promise<ApiResult<ModelConfigVO>> {
  return http.post('/ai/model-configs', p) as unknown as Promise<ApiResult<ModelConfigVO>>
}
export function updateModelConfig(id: number, p: ModelConfigRequest): Promise<ApiResult<ModelConfigVO>> {
  return http.put(`/ai/model-configs/${id}`, p) as unknown as Promise<ApiResult<ModelConfigVO>>
}
export function deleteModelConfig(id: number): Promise<ApiResult<null>> {
  return http.delete(`/ai/model-configs/${id}`) as unknown as Promise<ApiResult<null>>
}

// ===== 会话 =====
export function listConversations(): Promise<ApiResult<ConversationVO[]>> {
  return http.get('/ai/conversations') as unknown as Promise<ApiResult<ConversationVO[]>>
}
export function createConversation(p: { title: string; modelConfigId: number | null }): Promise<ApiResult<ConversationVO>> {
  return http.post('/ai/conversations', p) as unknown as Promise<ApiResult<ConversationVO>>
}
export function listMessages(conversationId: number): Promise<ApiResult<MessageVO[]>> {
  return http.get(`/ai/conversations/${conversationId}/messages`) as unknown as Promise<ApiResult<MessageVO[]>>
}
export function deleteConversation(id: number): Promise<ApiResult<null>> {
  return http.delete(`/ai/conversations/${id}`) as unknown as Promise<ApiResult<null>>
}

// ===== 附件 =====
export function uploadAttachments(conversationId: number, files: File[]): Promise<ApiResult<AttachmentVO[]>> {
  const fd = new FormData()
  fd.append('conversationId', String(conversationId))
  files.forEach((f) => fd.append('files', f))
  return http.post('/ai/attachments', fd) as unknown as Promise<ApiResult<AttachmentVO[]>>
}

// ===== 生成文件 =====
export function generateFile(p: {
  conversationId: number
  modelConfigId: number
  prompt: string
  filename: string
}): Promise<ApiResult<AttachmentVO>> {
  return http.post('/ai/generate-file', p) as unknown as Promise<ApiResult<AttachmentVO>>
}

// ===== 流式聊天（fetch 读 SSE 流）=====
export async function streamChat(
  p: { conversationId: number; modelConfigId: number; content: string; attachmentIds: number[] },
  onChunk: (text: string) => void,
): Promise<void> {
  const token = localStorage.getItem('token') || ''
  const resp = await fetch(`${API_BASE_URL}/ai/chat/stream`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
    body: JSON.stringify(p),
  })
  // 凭证缺失或过期：与 axios 拦截器保持一致，清登录态回登录页
  if (resp.status === 401) {
    handleUnauthorized()
    throw new Error('登录已过期，请重新登录')
  }
  if (!resp.ok || !resp.body) {
    let msg = '请求失败'
    try {
      const t = await resp.text()
      const j = JSON.parse(t)
      if (j && j.message) msg = j.message
    } catch {
      /* ignore */
    }
    throw new Error(msg)
  }

  const reader = resp.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  // 按 \n\n 切事件，事件内多行 data 用 \n 拼接
  const handleEvent = (raw: string) => {
    const lines = raw.split('\n').filter((l) => l.startsWith('data:'))
    if (!lines.length) return
    const text = lines.map((l) => l.slice(5).replace(/^ /, '')).join('\n')
    if (text) onChunk(text)
  }
  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    let idx: number
    while ((idx = buffer.indexOf('\n\n')) >= 0) {
      handleEvent(buffer.slice(0, idx))
      buffer = buffer.slice(idx + 2)
    }
  }
  if (buffer.trim()) handleEvent(buffer)
}
