import http, { API_BASE_URL, ApiResult } from './http'

export interface AgentLabNode {
  id: string
  title: string
  subtitle: string
  type: string
  description: string
  springAiApi: string
  components: string[]
  prerequisites: string[]
  code: string
  exercises: string[]
}

export interface AgentLabLesson {
  id: string
  title: string
  level: string
  order: number
  objective: string
  springAiVersion: string
  nodes: AgentLabNode[]
}

export interface AgentLabRun {
  id: number
  lessonId: string
  goal: string
  mode: string
  modelConfigId: number | null
  temperature: number
  maxTokens: number
  maxIterations: number
  timeoutSeconds: number
  authEnabled: boolean
  memoryEnabled: boolean
  ragEnabled: boolean
  toolsEnabled: boolean
  reflectionEnabled: boolean
  streamingEnabled: boolean
  topK: number
  status: string
  cancelRequested: boolean
  createdAt: string
  startedAt: string | null
  completedAt: string | null
  updatedAt: string
}

export interface AgentLabEvent {
  id: number
  runId: number
  sequence: number
  type: string
  nodeId: string | null
  status: string
  payload: string
  createdAt: string
}

export interface AgentLabProgress {
  lessonId: string
  score: number
  completed: boolean
  lastAnswer: string
  updatedAt: string
}

export interface AgentLabRunRequest {
  lessonId: string
  goal: string
  mode: 'dry-run' | 'live-run'
  modelConfigId: number | null
  temperature: number
  maxTokens: number
  maxIterations: number
  timeoutSeconds: number
  authEnabled: boolean
  memoryEnabled: boolean
  ragEnabled: boolean
  toolsEnabled: boolean
  reflectionEnabled: boolean
  streamingEnabled: boolean
  topK: number
}

export function getAgentLabCatalog(): Promise<ApiResult<AgentLabLesson[]>> {
  return http.get('/ai/agent-lab/catalog') as unknown as Promise<ApiResult<AgentLabLesson[]>>
}

export function createAgentLabRun(payload: AgentLabRunRequest): Promise<ApiResult<AgentLabRun>> {
  return http.post('/ai/agent-lab/runs', payload) as unknown as Promise<ApiResult<AgentLabRun>>
}

export function getAgentLabRun(id: number): Promise<ApiResult<AgentLabRun>> {
  return http.get(`/ai/agent-lab/runs/${id}`) as unknown as Promise<ApiResult<AgentLabRun>>
}

export function listAgentLabHistory(): Promise<ApiResult<AgentLabRun[]>> {
  return http.get('/ai/agent-lab/runs/history') as unknown as Promise<ApiResult<AgentLabRun[]>>
}

export function listAgentLabProgress(): Promise<ApiResult<AgentLabProgress[]>> {
  return http.get('/ai/agent-lab/progress') as unknown as Promise<ApiResult<AgentLabProgress[]>>
}

export function submitAgentLabExercise(lessonId: string, payload: { nodeId: string; answer: string }): Promise<ApiResult<AgentLabProgress>> {
  return http.post(`/ai/agent-lab/lessons/${lessonId}/submit`, payload) as unknown as Promise<ApiResult<AgentLabProgress>>
}

export function listAgentLabEvents(id: number, after = 0): Promise<ApiResult<AgentLabEvent[]>> {
  return http.get(`/ai/agent-lab/runs/${id}/events`, { params: { after } }) as unknown as Promise<ApiResult<AgentLabEvent[]>>
}

export function cancelAgentLabRun(id: number): Promise<ApiResult<AgentLabRun>> {
  return http.post(`/ai/agent-lab/runs/${id}/cancel`) as unknown as Promise<ApiResult<AgentLabRun>>
}

export function agentLabEventsUrl(id: number, after = 0): string {
  return `${API_BASE_URL}/ai/agent-lab/runs/${id}/events/stream?after=${after}`
}

export function connectAgentLabEventStream(
  id: number,
  after: number,
  onEvent: (event: AgentLabEvent) => void,
  onError: (error: Error) => void,
): AbortController {
  const controller = new AbortController()
  const token = localStorage.getItem('token') || ''
  const url = agentLabEventsUrl(id, after)

  void fetch(url, {
    headers: { Authorization: `Bearer ${token}` },
    signal: controller.signal,
  }).then(async (response) => {
    if (!response.ok || !response.body) {
      throw new Error(`实验事件连接失败（${response.status}）`)
    }
    const reader = response.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''
    while (!controller.signal.aborted) {
      const { value, done } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      const records = buffer.split(/\r?\n\r?\n/)
      buffer = records.pop() || ''
      for (const record of records) {
        const data = record.split(/\r?\n/).find((line) => line.startsWith('data:'))
        if (!data) continue
        try {
          onEvent(JSON.parse(data.slice(5).trim()) as AgentLabEvent)
        } catch {
          // Ignore heartbeat and malformed non-data records. The next query can recover persisted events.
        }
      }
    }
  }).catch((error: unknown) => {
    if (!controller.signal.aborted) {
      onError(error instanceof Error ? error : new Error('实验事件连接中断'))
    }
  })

  return controller
}
