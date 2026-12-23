<template>
  <div>
    <div class="tool-heading">
      <div>
        <h2>{{ title }}</h2>
        <p>{{ description }}</p>
      </div>
      <div class="tool-controls">
        <slot name="controls" :output="result.text" />
      </div>
    </div>

    <div class="editors">
      <section class="editor input">
        <div class="bar">
          <label for="tool-input">输入内容</label>
          <button class="tool-btn ghost" @click="source = example">
            <ToolIcon name="example" />示例
          </button>
          <button class="tool-btn ghost" :disabled="!source" @click="clear">
            <ToolIcon name="clear" />清空
          </button>
        </div>
        <textarea
          id="tool-input" ref="input" v-model="source" class="body"
          :placeholder="placeholder" spellcheck="false" autocapitalize="off" autocomplete="off"
          :aria-invalid="!!result.error" @focus.once="selectExample"
        />
        <div class="stats">
          <span>{{ sourceStats }}</span>
          <slot name="summary" />
        </div>
      </section>

      <section class="editor">
        <div class="bar">
          <h3>输出结果</h3>
          <button class="tool-btn ghost" :disabled="!result.text" @click="download">
            <ToolIcon name="download" />下载
          </button>
          <button class="tool-btn primary" :disabled="!result.text" @click="copy">
            <ToolIcon :name="copied ? 'check' : 'copy'" />{{ copied ? '已复制' : '复制' }}
          </button>
        </div>
        <div v-if="result.error" class="body tool-error" role="alert">{{ result.error }}</div>
        <pre v-else-if="result.text" ref="preview" class="body" tabindex="0" aria-label="输出结果"><slot name="result" :text="result.text">{{ result.text }}</slot></pre>
        <div v-else class="body muted">{{ source ? '处理后内容为空' : '结果将在这里显示' }}</div>
        <div class="stats">
          <span role="status" :class="{ warning: manualCopy }">
            <template v-if="manualCopy">请手动复制结果</template>
            <template v-else-if="result.text">
              <ToolIcon name="check" :size="15" />{{ copied ? '已复制' : success }}
            </template>
          </span>
          <span>{{ resultStats }}</span>
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onUnmounted, ref, watch } from 'vue'
import ToolIcon from './ToolIcon.vue'

const source = defineModel<string>({ required: true })
const props = defineProps<{
  title: string
  description: string
  placeholder: string
  example: string
  success: string
  filename: string
  transform: (source: string) => string
}>()

const result = computed(() => {
  try {
    return { text: source.value ? props.transform(source.value) : '', error: '' }
  } catch (error) {
    return { text: '', error: (error as Error).message }
  }
})
const input = ref<HTMLTextAreaElement>()
const preview = ref<HTMLElement>()
const manualCopy = ref(false)
const copied = ref(false)
let timer: number
const sourceStats = computed(() => stats(source.value))
const resultStats = computed(() => stats(result.value.text))

function stats(text: string) {
  let lines = text ? 1 : 0
  let chars = 0
  let previous = ''
  for (const char of text) {
    if (char === '\r' || (char === '\n' && previous !== '\r')) lines++
    previous = char
    chars++
  }
  return lines.toLocaleString() + ' 行  ·  ' + chars.toLocaleString() + ' 字符'
}

function selectExample() {
  if (source.value === props.example) input.value?.select()
}

function clear() {
  source.value = ''
  input.value?.focus()
}

watch(result, () => {
  manualCopy.value = copied.value = false
  if (preview.value) preview.value.scrollTop = 0
})
onUnmounted(() => clearTimeout(timer))

async function copy() {
  const text = result.value.text
  try {
    await navigator.clipboard.writeText(text)
    if (result.value.text !== text) return
    manualCopy.value = false
    copied.value = true
    clearTimeout(timer)
    timer = window.setTimeout(() => { copied.value = false }, 1600)
  } catch {
    if (!preview.value || result.value.text !== text) return
    window.getSelection()?.selectAllChildren(preview.value)
    manualCopy.value = true
  }
}

function download() {
  const link = document.createElement('a')
  const mime = props.filename.endsWith('.json') ? 'application/json' : 'text/plain'
  link.href = URL.createObjectURL(new Blob([result.value.text], { type: mime + ';charset=utf-8' }))
  link.download = props.filename
  link.click()
  setTimeout(() => URL.revokeObjectURL(link.href), 1000)
}
</script>

<style scoped>
.editors {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}
.editor {
  display: flex;
  flex-direction: column;
  border-radius: 12px;
  overflow: hidden;
  border: 1px solid #d9e1ec;
}
.input:focus-within {
  border-color: #74a4fa;
  box-shadow: 0 0 0 3px #2563eb12;
}
.bar, .stats {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 10px 14px 10px 18px;
}
.bar { background: #f7f9fc; border-bottom: 1px solid #e3e9f1; }
.bar label, h3 { margin-right: auto; font-size: 15px; font-weight: 600; }
.bar .tool-btn { height: 32px; font-size: 13px; border-radius: 7px; }
.bar .ghost { padding: 0 8px; color: #52647e; }
.body {
  display: block;
  resize: none;
  border: 0;
  height: clamp(324px, 42vh, 540px);
  padding: 16px 18px;
  font: 14px/1.72 'SFMono-Regular', Consolas, 'Microsoft YaHei', monospace;
  color: #2e3c50;
  overflow: auto;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  tab-size: 4;
}
.body:focus-visible { outline-offset: -2px; }
textarea.body:focus-visible { outline: none; }
.body.tool-error { color: #c13232; }
textarea::placeholder, .muted { color: #8493a9; }
.stats {
  justify-content: space-between;
  flex-wrap: wrap;
  min-height: 40px;
  padding: 10px 18px;
  border-top: 1px solid #edf1f7;
  font-size: 12px;
  color: #64748b;
  font-variant-numeric: tabular-nums;
}
.stats [role=status] { display: inline-flex; gap: 5px; align-items: center; color: #07835e; }
.stats .warning { color: #a65100; }

@media (max-width: 760px) {
  .editors { grid-template-columns: minmax(0, 1fr); gap: 12px; }
  .body { padding: 12px; height: 224px; }
  .input .body { height: 158px; }
  .stats, .bar { padding: 7px 10px; gap: 2px; }
  .stats { min-height: 34px; }
  .bar .tool-btn { padding: 0 7px; gap: 4px; }
  .bar label, h3 { font-size: 14px; }
}
</style>
