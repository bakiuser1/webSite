<template>
  <div class="mask" @click.self="onCancel">
    <div class="dialog" role="dialog" aria-modal="true" aria-label="从对话生成笔记">
      <div class="head">
        <span class="head-title">从对话生成笔记</span>
        <span class="step">{{ step }} / 3</span>
        <button class="close" aria-label="关闭" @click="onCancel">×</button>
      </div>

      <!-- 第 1 步：选择对话 -->
      <section v-if="step === 1">
        <p class="hint">选择要提炼的对话，一次最多 5 个。只能选择你自己的对话。</p>
        <p v-if="loadingList" class="tip">加载中…</p>
        <p v-else-if="!conversations.length" class="tip">你还没有对话记录，先去「AI 助手」聊几句吧。</p>
        <ul v-else class="conv-list">
          <li v-for="c in conversations" :key="c.id">
            <label class="conv" :class="{ checked: chosen.includes(c.id) }">
              <input v-model="chosen" type="checkbox" :value="c.id" />
              <span class="conv-title" :title="c.title">{{ c.title }}</span>
              <span class="conv-time">{{ formatDate(c.updatedAt) }}</span>
            </label>
          </li>
        </ul>

        <div class="field">
          <span class="label">使用的模型</span>
          <p v-if="!models.length" class="warn">你没有可用的模型配置，将直接拼接对话原文。要提炼要点，请先到个人中心添加模型配置。</p>
          <select v-else v-model="modelConfigId">
            <option v-for="m in models" :key="m.id" :value="m.id">{{ m.modelName }}</option>
          </select>
        </div>

        <p v-if="error" class="warn">{{ error }}</p>
        <div class="foot">
          <span class="chosen-count">已选 {{ chosen.length }} / 5</span>
          <button class="btn primary" :disabled="!chosen.length" @click="doExtract">提取要点</button>
        </div>
      </section>

      <!-- 第 2 步：提炼中 -->
      <section v-else-if="step === 2" class="center">
        <div class="spinner" aria-hidden="true"></div>
        <p class="hint">正在提炼要点，通常需要十几秒…</p>
        <button class="btn" @click="onCancel">取消</button>
      </section>

      <!-- 第 3 步：预览并确认 -->
      <section v-else>
        <p v-if="result?.mode === 'CONCAT'" class="warn">
          这次没有用上模型，下面是对话原文的拼接。你仍然可以直接保存，或返回上一步重试。
        </p>
        <p v-else class="hint">草稿还没有保存。可以在这里修改标题和正文，确认后才会生成笔记。</p>

        <div class="field">
          <span class="label">标题</span>
          <input v-model="draftTitle" maxlength="100" />
        </div>
        <div class="field">
          <span class="label">正文（Markdown）</span>
          <textarea v-model="draftContent" rows="12"></textarea>
        </div>
        <div class="field">
          <span class="label">保存到分组</span>
          <select v-model="targetGroup">
            <option :value="null">未分组</option>
            <option v-for="g in groups" :key="g.id" :value="g.id">{{ g.name }}</option>
          </select>
        </div>

        <p v-if="error" class="warn">{{ error }}</p>
        <div class="foot">
          <button class="btn" @click="step = 1">返回修改</button>
          <button class="btn primary" :disabled="saving || !draftTitle.trim()" @click="confirm">
            {{ saving ? '正在保存…' : '确认生成' }}
          </button>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { listConversations, listModelConfigs } from '../../api/ai'
import type { ConversationVO, ModelConfigVO } from '../../api/ai'
import { createNote, extractNotes } from '../../api/note'
import type { NoteDetailVO, NoteGroupVO, NoteSource } from '../../api/note'

const props = defineProps<{
  groups: NoteGroupVO[]
  /** 当前选中的分组是数字 id 时，默认保存到这里 */
  defaultGroup: number | null
}>()

const emit = defineEmits<{
  (e: 'close'): void
  (e: 'created', note: NoteDetailVO): void
}>()

const step = ref<1 | 2 | 3>(1)
const loadingList = ref(true)
const conversations = ref<ConversationVO[]>([])
const models = ref<ModelConfigVO[]>([])
const modelConfigId = ref<number | null>(null)

const chosen = ref<number[]>([])
const result = ref<{ title: string; content: string; mode: 'EXTRACT' | 'CONCAT'; conversationIds: number[] } | null>(null)
const draftTitle = ref('')
const draftContent = ref('')
const targetGroup = ref<number | null>(props.defaultGroup)
const saving = ref(false)
const error = ref('')

// 一次最多选 5 个，超出的勾选会被丢掉
watch(chosen, (v) => {
  if (v.length > 5) chosen.value = v.slice(0, 5)
})

onMounted(async () => {
  try {
    const [convRes, modelRes] = await Promise.all([listConversations(), listModelConfigs()])
    conversations.value = convRes.data
    models.value = modelRes.data
    if (models.value.length) modelConfigId.value = models.value[0].id
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loadingList.value = false
  }
})

function formatDate(iso: string) {
  return iso ? iso.slice(0, 16).replace('T', ' ') : ''
}

async function doExtract() {
  if (!chosen.value.length) return
  step.value = 2
  error.value = ''
  try {
    const res = await extractNotes({ conversationIds: chosen.value, modelConfigId: modelConfigId.value })
    result.value = res.data
    draftTitle.value = res.data.title
    draftContent.value = res.data.content
    step.value = 3
  } catch (e) {
    error.value = (e as Error).message
    step.value = 1
  }
}

async function confirm() {
  if (!result.value) return
  saving.value = true
  error.value = ''
  try {
    const res = await createNote({
      groupId: targetGroup.value,
      title: draftTitle.value.trim(),
      content: draftContent.value,
      sourceType: result.value.mode as NoteSource,
      sourceConversationIds: result.value.conversationIds,
    })
    emit('created', res.data)
    emit('close')
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    saving.value = false
  }
}

function onCancel() {
  // 任何一步取消都不产生数据
  emit('close')
}
</script>

<style scoped>
.mask {
  position: fixed;
  inset: 0;
  z-index: 50;
  background: rgba(15, 23, 42, 0.45);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
}
.dialog {
  width: 640px;
  max-width: 100%;
  max-height: 90vh;
  overflow-y: auto;
  background: #ffffff;
  border-radius: 10px;
  padding: 16px 20px 20px;
}
.head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}
.head-title {
  font-size: 15px;
  font-weight: 500;
  color: #1f2329;
  flex: 1;
}
.step {
  font-size: 12px;
  color: #9aa1ab;
}
.close {
  border: 0;
  background: transparent;
  font-size: 20px;
  line-height: 1;
  color: #9aa1ab;
  cursor: pointer;
}
.hint,
.tip,
.warn {
  font-size: 13px;
  margin: 0 0 10px;
  line-height: 1.6;
}
.hint {
  color: #6b7280;
}
.tip {
  color: #9aa1ab;
  padding: 8px 0;
}
.warn {
  color: #b45309;
  background: #fff7e6;
  border-radius: 6px;
  padding: 8px 10px;
}
.conv-list {
  list-style: none;
  max-height: 260px;
  overflow-y: auto;
  border: 1px solid #e3e8ef;
  border-radius: 6px;
  margin-bottom: 12px;
}
.conv-list li + li {
  border-top: 1px solid #eef1f5;
}
.conv {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  cursor: pointer;
}
.conv:hover {
  background: #f5f7fa;
}
.conv.checked {
  background: #f5f9ff;
}
.conv-title {
  flex: 1;
  font-size: 14px;
  color: #1f2329;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.conv-time {
  font-size: 12px;
  color: #9aa1ab;
}
.field {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin-bottom: 12px;
}
.label {
  font-size: 12px;
  color: #6b7280;
}
input[type='text'],
input:not([type]),
select,
textarea {
  border: 1px solid #d8dde3;
  border-radius: 6px;
  padding: 6px 8px;
  font-size: 13px;
  font-family: inherit;
}
textarea {
  font-family: 'Cascadia Code', Consolas, monospace;
  resize: vertical;
  line-height: 1.6;
}
.foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 8px;
}
.chosen-count {
  font-size: 12px;
  color: #9aa1ab;
  flex: 1;
}
.btn {
  border: 1px solid #d8dde3;
  background: #ffffff;
  color: #4b5059;
  border-radius: 6px;
  font-size: 13px;
  padding: 6px 14px;
  cursor: pointer;
}
.btn:hover {
  border-color: #3b82f6;
  background: #f5f9ff;
}
.btn.primary {
  background: #3b82f6;
  border-color: #3b82f6;
  color: #ffffff;
}
.btn.primary:hover {
  background: #2563eb;
}
.btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
.center {
  text-align: center;
  padding: 24px 0;
}
.spinner {
  width: 28px;
  height: 28px;
  margin: 0 auto 14px;
  border: 3px solid #e3e8ef;
  border-top-color: #3b82f6;
  border-radius: 50%;
  animation: spin 0.9s linear infinite;
}
@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}
</style>
