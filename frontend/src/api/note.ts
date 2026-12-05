import http, { ApiResult } from './http'

export interface NoteGroupVO {
  id: number
  name: string
  noteCount: number
}

/** 笔记来源：手动输入 / 对话提炼 / 原文拼接 */
export type NoteSource = 'MANUAL' | 'EXTRACT' | 'CONCAT'

export interface NoteVO {
  id: number
  groupId: number | null
  title: string
  sourceType: NoteSource
  sourceConversationIds: number[]
  createdAt: string
  updatedAt: string
}

export interface NoteDetailVO extends NoteVO {
  content: string
}

/** 新建或整篇保存；来源字段只在新建时生效 */
export interface NoteSavePayload {
  groupId: number | null
  title: string
  content: string
  sourceType?: NoteSource
  sourceConversationIds?: number[]
}

export interface ExtractRequest {
  conversationIds: number[]
  modelConfigId: number | null
}

export interface ExtractResult {
  title: string
  content: string
  /** CONCAT 表示没用上模型，内容是对话原文拼接 */
  mode: 'EXTRACT' | 'CONCAT'
  conversationIds: number[]
}

export interface NoteListFilter {
  groupId?: number
  ungrouped?: boolean
}

// ===== 分组 =====
export function listGroups(): Promise<ApiResult<NoteGroupVO[]>> {
  return http.get('/ai/note-groups') as unknown as Promise<ApiResult<NoteGroupVO[]>>
}
export function createGroup(name: string): Promise<ApiResult<NoteGroupVO>> {
  return http.post('/ai/note-groups', { name }) as unknown as Promise<ApiResult<NoteGroupVO>>
}
export function renameGroup(id: number, name: string): Promise<ApiResult<NoteGroupVO>> {
  return http.put(`/ai/note-groups/${id}`, { name }) as unknown as Promise<ApiResult<NoteGroupVO>>
}
export function deleteGroup(id: number): Promise<ApiResult<null>> {
  return http.delete(`/ai/note-groups/${id}`) as unknown as Promise<ApiResult<null>>
}

// ===== 笔记 =====
export function listNotes(filter: NoteListFilter = {}): Promise<ApiResult<NoteVO[]>> {
  const params: Record<string, string> = {}
  if (filter.groupId) params.groupId = String(filter.groupId)
  if (filter.ungrouped) params.ungrouped = 'true'
  return http.get('/ai/notes', { params }) as unknown as Promise<ApiResult<NoteVO[]>>
}
export function getNote(id: number): Promise<ApiResult<NoteDetailVO>> {
  return http.get(`/ai/notes/${id}`) as unknown as Promise<ApiResult<NoteDetailVO>>
}
export function createNote(p: NoteSavePayload): Promise<ApiResult<NoteDetailVO>> {
  return http.post('/ai/notes', p) as unknown as Promise<ApiResult<NoteDetailVO>>
}
export function updateNote(id: number, p: NoteSavePayload): Promise<ApiResult<NoteDetailVO>> {
  return http.put(`/ai/notes/${id}`, p) as unknown as Promise<ApiResult<NoteDetailVO>>
}
export function deleteNote(id: number): Promise<ApiResult<null>> {
  return http.delete(`/ai/notes/${id}`) as unknown as Promise<ApiResult<null>>
}
export function moveNotes(ids: number[], groupId: number | null): Promise<ApiResult<number>> {
  return http.post('/ai/notes/move', { ids, groupId }) as unknown as Promise<ApiResult<number>>
}

// ===== 从对话提炼 =====
// 要等模型返回，比默认的 10 秒长得多
export function extractNotes(p: ExtractRequest): Promise<ApiResult<ExtractResult>> {
  return http.post('/ai/notes/extract', p, { timeout: 120000 }) as unknown as Promise<ApiResult<ExtractResult>>
}
