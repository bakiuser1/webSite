<template>
  <div class="chat-page">
    <ModuleBackdrop />
    <!-- 移动端遮罩 -->
    <div v-if="sidebarOpen" class="backdrop" @click="sidebarOpen = false"></div>

    <!-- 侧边栏：会话列表 -->
    <aside class="sidebar" :class="{ open: sidebarOpen }">
      <div class="side-head">
        <span class="side-brand">AI 助手</span>
        <button class="side-close" @click="sidebarOpen = false">×</button>
      </div>
      <button class="new-btn" @click="newConversation">
        <svg viewBox="0 0 24 24" width="16" height="16"><path d="M12 5v14M5 12h14" stroke="currentColor" stroke-width="2" stroke-linecap="round" fill="none"/></svg>
        新对话
      </button>
      <div class="conv-list">
        <div
          v-for="c in conversations"
          :key="c.id"
          class="conv-item"
          :class="{ active: c.id === currentId }"
          @click="openConversation(c.id)"
        >
          <span class="conv-title">{{ c.title }}</span>
          <button class="conv-del" aria-label="删除" @click.stop="onDeleteConversation(c.id)">×</button>
        </div>
        <p v-if="!conversations.length" class="conv-empty">暂无对话</p>
      </div>
    </aside>

    <!-- 主区 -->
    <section class="main">
      <header class="topbar">
        <button class="hamburger" aria-label="菜单" @click="sidebarOpen = !sidebarOpen">
          <svg viewBox="0 0 24 24" width="20" height="20"><path d="M3 6h18M3 12h18M3 18h18" stroke="currentColor" stroke-width="2" stroke-linecap="round" fill="none"/></svg>
        </button>
        <span class="conv-title-top">{{ currentTitle || 'AI 助手' }}</span>
      </header>

      <!-- 消息区 -->
      <main class="messages" ref="msgBox">
        <div v-if="!messages.length && !streaming" class="empty">
          <div class="empty-logo">AI</div>
          <h2>有什么可以帮你？</h2>
          <p v-if="!models.length">先在个人中心「模型配置」添加一个 API Key</p>
          <p v-else>输入消息开始对话，右下角可切换模型</p>
        </div>

        <template v-else>
          <div v-for="(m, i) in messages" :key="i" class="msg-row" :class="m.role === 'USER' ? 'user' : 'assistant'">
            <div v-if="m.role === 'ASSISTANT'" class="avatar">AI</div>
            <div class="msg-col">
              <div class="bubble">{{ m.content }}</div>
              <div v-if="m.file" class="file-card" @click="download(m.file!)">
                <svg viewBox="0 0 24 24" width="18" height="18"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8zM14 2v6h6" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" fill="none"/></svg>
                <span class="file-name">{{ m.file.fileName }}</span>
                <span class="file-size">{{ (m.file.fileSize / 1024).toFixed(1) }} KB</span>
                <span class="file-dl">下载</span>
              </div>
            </div>
          </div>

          <div v-if="streaming" class="msg-row assistant">
            <div class="avatar">AI</div>
            <div class="msg-col">
              <div class="bubble">
                <span v-if="streamText">{{ streamText }}<span class="cursor">▍</span></span>
                <span v-else class="typing"><i></i><i></i><i></i></span>
              </div>
            </div>
          </div>
        </template>
      </main>

      <!-- 底部输入区 -->
      <footer class="composer">
        <!-- 生成文件面板（折叠） -->
        <div v-if="showGen" class="gen-panel">
          <input v-model="genFilename" placeholder="文件名，如 report.md" />
          <input v-model="genPrompt" placeholder="文件需求，如：写一篇技术总结" />
          <button class="gen-go" :disabled="!canGenerate" @click="onGenerateFile">生成</button>
        </div>

        <!-- 已选附件 -->
        <div v-if="picked.length" class="picked">
          <span v-for="a in picked" :key="a.id" class="chip">{{ a.fileName }}<button class="chip-x" @click="removePicked(a)">×</button></span>
        </div>

        <!-- 输入框 -->
        <div class="input-box">
          <textarea
            v-model="draft"
            rows="1"
            placeholder="给 AI 发送消息"
            @keydown.enter.exact.prevent="send"
          ></textarea>
          <button class="send-btn" :disabled="!canSend" title="发送" @click="send">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 19V5M5 12l7-7 7 7"/></svg>
          </button>
        </div>

        <!-- 控制栏：左侧附件+生成文件，右侧模型选择 -->
        <div class="controls">
          <div class="controls-left">
            <input ref="fileInput" type="file" multiple hidden @change="onPickFiles" />
            <button class="ctl-btn" title="添加附件" @click="fileInput?.click()">
              <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>
            </button>
            <button class="ctl-btn ctl-text" :class="{ on: showGen }" @click="showGen = !showGen">生成文件</button>
          </div>

          <div class="model-select">
            <svg class="model-icon" viewBox="0 0 24 24" width="14" height="14"><circle cx="12" cy="12" r="9" stroke="currentColor" stroke-width="2" fill="none"/><circle cx="12" cy="12" r="3" fill="currentColor"/></svg>
            <select v-model="modelId">
              <option :value="0" disabled>{{ models.length ? '选择模型' : '未配置模型' }}</option>
              <option v-for="m in models" :key="m.id" :value="m.id">{{ providerLabel(m.provider) }} · {{ m.modelName }}</option>
            </select>
            <svg class="caret" viewBox="0 0 24 24" width="14" height="14"><path d="M6 9l6 6 6-6" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" fill="none"/></svg>
          </div>
        </div>

        <p v-if="error" class="err">{{ error }}</p>
      </footer>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import {
  listModelConfigs, ModelConfigVO, listConversations, ConversationVO, createConversation,
  listMessages, deleteConversation, uploadAttachments, AttachmentVO, generateFile, streamChat,
} from '../api/ai'
import { API_BASE_URL, handleUnauthorized } from '../api/http'
import ModuleBackdrop from '../components/ModuleBackdrop.vue'

interface ChatMsg {
  role: 'USER' | 'ASSISTANT'
  content: string
  file?: AttachmentVO
}

const PROVIDERS: Record<string, string> = {
  deepseek: 'DeepSeek', kimi: 'Kimi', glm: 'GLM', custom: '自定义',
}

const models = ref<ModelConfigVO[]>([])
const conversations = ref<ConversationVO[]>([])
const currentId = ref<number | null>(null)
const currentTitle = ref('')
const modelId = ref<number>(0)
const messages = ref<ChatMsg[]>([])
const picked = ref<AttachmentVO[]>([])
const draft = ref('')
const streaming = ref(false)
const streamText = ref('')
const showGen = ref(false)
const genFilename = ref('')
const genPrompt = ref('')
const error = ref('')
const sidebarOpen = ref(false)
const msgBox = ref<HTMLElement>()
const fileInput = ref<HTMLInputElement>()

const canSend = computed(() => modelId.value > 0 && draft.value.trim() !== '' && !streaming.value)
const canGenerate = computed(() => !!currentId.value && modelId.value > 0 && genFilename.value.trim() !== '' && genPrompt.value.trim() !== '')

function providerLabel(p: string) {
  return PROVIDERS[p] ?? p
}

async function loadModels() {
  try {
    const res = await listModelConfigs()
    models.value = res.data
    if (models.value.length && modelId.value === 0) modelId.value = models.value[0].id
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function loadConversations() {
  try {
    const res = await listConversations()
    conversations.value = res.data
  } catch (e) {
    error.value = (e as Error).message
  }
}

/** 没有会话时自动创建一个 */
async function ensureConversation(title?: string): Promise<number | null> {
  if (currentId.value) return currentId.value
  if (modelId.value === 0) {
    error.value = '请先在右下角选择模型'
    return null
  }
  try {
    const res = await createConversation({ title: title || '新对话', modelConfigId: modelId.value })
    conversations.value.unshift(res.data)
    currentId.value = res.data.id
    currentTitle.value = res.data.title
    return res.data.id
  } catch (e) {
    error.value = (e as Error).message
    return null
  }
}

async function newConversation() {
  error.value = ''
  sidebarOpen.value = false
  try {
    const res = await createConversation({ title: '新对话', modelConfigId: modelId.value > 0 ? modelId.value : null })
    conversations.value.unshift(res.data)
    currentId.value = res.data.id
    currentTitle.value = res.data.title
    messages.value = []
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function openConversation(id: number) {
  currentId.value = id
  const c = conversations.value.find((x) => x.id === id)
  currentTitle.value = c?.title || ''
  messages.value = []
  sidebarOpen.value = false
  try {
    const res = await listMessages(id)
    messages.value = res.data.map((m) => ({ role: m.role === 'USER' ? 'USER' : 'ASSISTANT', content: m.content }))
  } catch (e) {
    error.value = (e as Error).message
  }
  scrollToBottom()
}

async function onDeleteConversation(id: number) {
  try {
    await deleteConversation(id)
    conversations.value = conversations.value.filter((c) => c.id !== id)
    if (currentId.value === id) {
      currentId.value = null
      currentTitle.value = ''
      messages.value = []
    }
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function onPickFiles(e: Event) {
  const input = e.target as HTMLInputElement
  const files = Array.from(input.files || [])
  if (!files.length) return
  error.value = ''
  const cid = await ensureConversation()
  if (!cid) return
  try {
    const res = await uploadAttachments(cid, files)
    picked.value.push(...res.data)
  } catch (err) {
    error.value = (err as Error).message
  } finally {
    input.value = ''
  }
}

function removePicked(a: AttachmentVO) {
  picked.value = picked.value.filter((x) => x.id !== a.id)
}

async function send() {
  if (!canSend.value) return
  const content = draft.value.trim()
  const cid = await ensureConversation(content.slice(0, 20))
  if (!cid) return
  const attachmentIds = picked.value.map((a) => a.id)
  messages.value.push({ role: 'USER', content })
  picked.value = []
  draft.value = ''
  streaming.value = true
  streamText.value = ''
  error.value = ''
  scrollToBottom()
  try {
    await streamChat({ conversationId: cid, modelConfigId: modelId.value, content, attachmentIds }, (chunk) => {
      streamText.value += chunk
      scrollToBottom()
    })
    messages.value.push({ role: 'ASSISTANT', content: streamText.value })
  } catch (e) {
    error.value = (e as Error).message
    messages.value.push({ role: 'ASSISTANT', content: streamText.value || '（请求失败）' })
  } finally {
    streaming.value = false
    streamText.value = ''
    scrollToBottom()
  }
}

async function onGenerateFile() {
  if (!canGenerate.value || !currentId.value) return
  error.value = ''
  try {
    const res = await generateFile({
      conversationId: currentId.value,
      modelConfigId: modelId.value,
      prompt: genPrompt.value.trim(),
      filename: genFilename.value.trim(),
    })
    messages.value.push({ role: 'ASSISTANT', content: '已生成文件，点击下载：', file: res.data })
    genPrompt.value = ''
    genFilename.value = ''
    scrollToBottom()
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function download(a: AttachmentVO) {
  const token = localStorage.getItem('token') || ''
  try {
    const resp = await fetch(`${API_BASE_URL}/ai/attachments/${a.id}/download`, {
      headers: { Authorization: `Bearer ${token}` },
    })
    if (resp.status === 401) {
      handleUnauthorized()
      throw new Error('登录已过期，请重新登录')
    }
    if (!resp.ok) throw new Error('下载失败')
    const blob = await resp.blob()
    const url = URL.createObjectURL(blob)
    const el = document.createElement('a')
    el.href = url
    el.download = a.fileName
    el.click()
    URL.revokeObjectURL(url)
  } catch (e) {
    error.value = (e as Error).message
  }
}

function scrollToBottom() {
  nextTick(() => {
    if (msgBox.value) msgBox.value.scrollTop = msgBox.value.scrollHeight
  })
}

onMounted(() => {
  loadModels()
  loadConversations()
})
</script>

<style scoped>
.chat-page {
  display: flex;
  height: 100vh;
  background: #f7f8fa;
  color: #1f2329;
}

/* ===== 侧边栏 ===== */
.sidebar {
  flex: 0 0 260px;
  display: flex;
  flex-direction: column;
  background: #fbfbfc;
  border-right: 1px solid #eceef1;
  padding: 16px 12px;
}
.side-head { display: flex; align-items: center; justify-content: space-between; padding: 4px 8px 14px; }
.side-brand { font-size: 17px; font-weight: 600; }
.side-close { display: none; border: none; background: transparent; font-size: 20px; color: #9aa1ab; cursor: pointer; }
.new-btn {
  display: flex; align-items: center; justify-content: center; gap: 8px;
  padding: 11px; border: none; border-radius: 10px;
  background: #3b82f6; color: #fff; font-size: 14px; font-weight: 500; cursor: pointer;
}
.new-btn:hover { background: #2563eb; }
.conv-list { margin-top: 16px; display: flex; flex-direction: column; gap: 4px; overflow-y: auto; }
.conv-item {
  display: flex; align-items: center; justify-content: space-between; gap: 8px;
  padding: 11px 12px; border-radius: 10px; font-size: 14px; color: #3c3f46; cursor: pointer;
}
.conv-item:hover { background: #f0f2f5; }
.conv-item.active { background: #e8f0fe; color: #2563eb; }
.conv-title { flex: 1; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.conv-del { border: none; background: transparent; color: #b0b5bd; cursor: pointer; font-size: 16px; opacity: 0; transition: opacity 0.12s; }
.conv-item:hover .conv-del { opacity: 1; }
.conv-del:hover { color: #d64545; }
.conv-empty { padding: 20px 8px; font-size: 13px; color: #9aa1ab; text-align: center; }

/* ===== 主区 ===== */
.main { flex: 1; min-width: 0; display: flex; flex-direction: column; }

.topbar {
  display: flex; align-items: center; gap: 12px;
  padding: 12px 20px;
  border-bottom: 1px solid #eceef1;
  background: #ffffff;
}
.hamburger { display: none; border: none; background: transparent; color: #4b5059; cursor: pointer; }
.conv-title-top { flex: 1; min-width: 0; font-size: 14px; color: #5c6370; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.top-back { flex: none; }

/* ===== 消息区 ===== */
.messages { flex: 1; overflow-y: auto; padding: 28px 20px; }

.empty { margin: auto; max-width: 480px; text-align: center; color: #8a929d; }
.empty-logo {
  width: 64px; height: 64px; margin: 0 auto 20px; border-radius: 20px;
  background: linear-gradient(135deg, #3b82f6, #7c5cf0);
  color: #fff; font-size: 24px; font-weight: 600;
  display: flex; align-items: center; justify-content: center;
}
.empty h2 { font-size: 22px; font-weight: 600; color: #1f2329; margin-bottom: 8px; }
.empty p { font-size: 14px; }

.msg-row { display: flex; gap: 12px; margin-bottom: 20px; animation: fadeIn 0.25s ease; max-width: 820px; margin-left: auto; margin-right: auto; }
.msg-row.user { justify-content: flex-end; }
.avatar {
  flex: none; width: 32px; height: 32px; border-radius: 50%;
  background: linear-gradient(135deg, #3b82f6, #7c5cf0);
  color: #fff; font-size: 13px; font-weight: 600;
  display: flex; align-items: center; justify-content: center;
}
.msg-col { max-width: 72%; display: flex; flex-direction: column; align-items: flex-start; }
.msg-row.user .msg-col { align-items: flex-end; }
.bubble {
  padding: 12px 16px; border-radius: 16px; font-size: 15px; line-height: 1.7;
  white-space: pre-wrap; word-break: break-word;
}
.msg-row.assistant .bubble { background: #ffffff; border: 1px solid #eceef1; border-top-left-radius: 6px; box-shadow: 0 1px 2px rgba(16,24,40,0.04); }
.msg-row.user .bubble { background: #3b82f6; color: #fff; border-top-right-radius: 6px; }

.cursor { display: inline-block; animation: blink 1s step-start infinite; color: #3b82f6; }
@keyframes blink { 50% { opacity: 0; } }
.typing { display: inline-flex; gap: 4px; padding: 4px 0; }
.typing i { width: 6px; height: 6px; border-radius: 50%; background: #b0b5bd; animation: bounce 1.2s infinite; }
.typing i:nth-child(2) { animation-delay: 0.2s; }
.typing i:nth-child(3) { animation-delay: 0.4s; }
@keyframes bounce { 0%,60%,100% { transform: translateY(0); } 30% { transform: translateY(-4px); } }

.file-card {
  display: flex; align-items: center; gap: 10px; margin-top: 8px;
  padding: 10px 14px; border: 1px solid #e2e6eb; border-radius: 10px; background: #fff; cursor: pointer;
}
.file-card:hover { border-color: #3b82f6; }
.file-card svg { color: #3b82f6; flex: none; }
.file-name { font-size: 14px; color: #2c3038; }
.file-size { font-size: 12px; color: #9aa1ab; }
.file-dl { margin-left: auto; font-size: 13px; color: #2563eb; }

/* ===== 底部输入区 ===== */
.composer {
  padding: 12px 20px 16px;
  background: #ffffff;
  border-top: 1px solid #eceef1;
  display: flex; flex-direction: column; align-items: center;
}

.gen-panel {
  width: 100%; max-width: 820px;
  display: flex; gap: 8px; margin-bottom: 10px;
}
.gen-panel input { flex: 1; min-width: 0; padding: 9px 12px; border: 1px solid #e2e6eb; border-radius: 10px; font-size: 13px; outline: none; }
.gen-panel input:focus { border-color: #3b82f6; }
.gen-go { padding: 9px 16px; border: none; border-radius: 10px; background: #3b82f6; color: #fff; font-size: 13px; cursor: pointer; }
.gen-go:disabled { background: #c3d7f7; cursor: not-allowed; }

.picked { width: 100%; max-width: 820px; display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 8px; }
.chip { display: inline-flex; align-items: center; gap: 6px; padding: 4px 12px; border-radius: 999px; background: #eef2f7; font-size: 13px; color: #4b5059; }
.chip-x { border: none; background: transparent; color: #9aa1ab; cursor: pointer; font-size: 14px; }

.input-box {
  width: 100%; max-width: 820px;
  display: flex; align-items: flex-end; gap: 8px;
  padding: 8px 8px 8px 16px;
  border: 1px solid #e2e6eb; border-radius: 18px;
  background: #ffffff;
  box-shadow: 0 2px 8px rgba(16,24,40,0.05);
  transition: border-color 0.15s, box-shadow 0.15s;
}
.input-box:focus-within { border-color: #3b82f6; box-shadow: 0 2px 12px rgba(59,130,246,0.12); }
.input-box textarea {
  flex: 1; border: none; outline: none; resize: none;
  min-height: 40px; max-height: 140px; padding: 8px 4px;
  font-size: 15px; font-family: inherit; color: #1f2329;
}
.send-btn {
  flex: none; display: flex; align-items: center; justify-content: center;
  width: 40px; height: 40px; border: none; border-radius: 50%;
  background: #3b82f6; color: #fff; cursor: pointer; transition: background 0.15s;
}
.send-btn:hover { background: #2563eb; }
.send-btn:disabled { background: #c3d7f7; cursor: not-allowed; }

.controls {
  width: 100%; max-width: 820px;
  display: flex; align-items: center; justify-content: space-between;
  margin-top: 10px;
}
.controls-left { display: flex; align-items: center; gap: 6px; }
.ctl-btn {
  display: flex; align-items: center; justify-content: center;
  width: 34px; height: 34px; border: 1px solid #e2e6eb; border-radius: 50%;
  background: #ffffff; color: #5c6370; cursor: pointer;
}
.ctl-btn:hover { background: #f0f2f5; }
.ctl-text { width: auto; padding: 0 14px; border-radius: 999px; font-size: 13px; }
.ctl-text.on { background: #e8f0fe; border-color: #3b82f6; color: #2563eb; }

.model-select {
  display: flex; align-items: center; gap: 6px;
  padding: 6px 12px; border: 1px solid #e2e6eb; border-radius: 999px; background: #fbfbfc;
}
.model-icon { color: #9aa1ab; }
.model-select select {
  border: none; background: transparent; font-size: 13px; color: #2c3038;
  outline: none; cursor: pointer; appearance: none; padding-right: 4px;
}
.caret { color: #9aa1ab; pointer-events: none; }

.err { width: 100%; max-width: 820px; margin-top: 8px; color: #d64545; font-size: 13px; }
.backdrop { display: none; }
@keyframes fadeIn { from { opacity: 0; transform: translateY(6px); } to { opacity: 1; transform: none; } }

/* ===== 响应式 ===== */
@media (max-width: 768px) {
  .sidebar { position: fixed; left: 0; top: 0; bottom: 0; width: 260px; z-index: 30; transform: translateX(-100%); transition: transform 0.2s ease; }
  .sidebar.open { transform: translateX(0); }
  .side-close { display: block; }
  .backdrop { display: block; position: fixed; inset: 0; background: rgba(0,0,0,0.3); z-index: 20; }
  .hamburger { display: flex; }
  .msg-col { max-width: 88%; }
  .gen-panel { flex-direction: column; }
}
</style>

<style scoped>
.chat-page { position: relative; isolation: isolate; background: transparent; }
.chat-page .sidebar, .chat-page .main { position: relative; z-index: 1; }
.chat-page .sidebar { border-right-color: rgba(186, 201, 229, .7); background: rgba(248, 250, 255, .76); backdrop-filter: blur(16px); }
.chat-page .side-brand { color: #293b62; }
.chat-page .new-btn, .chat-page .send-btn, .chat-page .gen-go { background: linear-gradient(135deg, #5d7bd7, #675dcb); box-shadow: 0 7px 16px rgba(80, 103, 193, .2); }
.chat-page .new-btn:hover, .chat-page .send-btn:hover { background: linear-gradient(135deg, #5270d0, #5d54bd); }
.chat-page .conv-item { color: #56647e; }
.chat-page .conv-item:hover { background: rgba(232, 238, 252, .8); }
.chat-page .conv-item.active { background: linear-gradient(110deg, rgba(228, 237, 255, .95), rgba(239, 235, 255, .85)); color: #5067b2; box-shadow: inset 3px 0 #657bd2; }
.chat-page .main { background: rgba(248, 250, 255, .34); }
.chat-page .topbar, .chat-page .composer { border-color: rgba(186, 201, 229, .68); background: rgba(255, 255, 255, .72); backdrop-filter: blur(15px); }
.chat-page .conv-title-top { color: #65728d; }
.chat-page .messages { background: transparent; }
.chat-page .empty-logo, .chat-page .avatar { background: linear-gradient(135deg, #607fdc, #695fce); box-shadow: 0 10px 24px rgba(74, 99, 185, .2); }
.chat-page .empty h2 { color: #2b3c62; }
.chat-page .msg-row.assistant .bubble { border-color: rgba(211, 220, 238, .85); background: rgba(255, 255, 255, .84); }
.chat-page .msg-row.user .bubble { background: linear-gradient(135deg, #5d7bd7, #675dcb); box-shadow: 0 8px 17px rgba(80, 103, 193, .16); }
.chat-page .input-box, .chat-page .file-card { border-color: rgba(204, 214, 234, .9); background: rgba(255, 255, 255, .88); }
.chat-page .input-box:focus-within { border-color: #7489da; box-shadow: 0 4px 16px rgba(94, 121, 211, .15); }
.chat-page .ctl-btn, .chat-page .model-select { border-color: #dbe3f1; background: rgba(255, 255, 255, .78); }
.chat-page .ctl-text.on { border-color: #8394dc; background: #edf1ff; color: #526abe; }
.chat-page .model-select select { color: #53617c; }
.chat-page .err { color: #c65d67; }
</style>
