<template>
  <!-- Ctrl+S 在整个卡片上拦截（含标题输入框），不再交给编辑器内部处理，避免触发两次保存 -->
  <div class="editor-card" @keydown.capture="onKeydown">
    <div class="head">
      <input
        class="title-input"
        :value="title"
        maxlength="100"
        placeholder="笔记标题"
        aria-label="笔记标题"
        @input="$emit('update:title', ($event.target as HTMLInputElement).value)"
      />
      <div class="modes" role="tablist" aria-label="显示方式">
        <button
          v-for="m in MODES"
          :key="m.key"
          class="mode"
          :class="{ active: mode === m.key }"
          role="tab"
          :aria-selected="mode === m.key"
          @click="mode = m.key"
        >{{ m.label }}</button>
      </div>
    </div>

    <div class="body">
      <MdEditor
        v-if="mode !== 'preview'"
        :model-value="content"
        :preview="mode === 'split'"
        :toolbars="TOOLBARS"
        no-mermaid
        no-katex
        no-echarts
        placeholder="用 Markdown 写下笔记…"
        :style="{ height: '100%' }"
        @update:model-value="$emit('update:content', $event)"
        @on-upload-img="onUploadImg"
      />
      <MdPreview v-else :model-value="content" />
    </div>

    <div class="foot">
      <span class="state" :class="{ dirty }">{{ dirty ? '未保存' : '已保存' }}</span>
      <span class="key-hint">Ctrl+S 保存</span>
      <label class="group-pick">
        分组
        <select :value="groupId ?? ''" aria-label="所属分组" @change="onGroupChange">
          <option value="">未分组</option>
          <option v-for="g in groups" :key="g.id" :value="g.id">{{ g.name }}</option>
        </select>
      </label>
      <button class="save" :disabled="!dirty || saving" @click="$emit('save')">
        {{ saving ? '保存中…' : '保存' }}
      </button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { MdEditor, MdPreview } from 'md-editor-v3'
import 'md-editor-v3/lib/style.css'
import 'md-editor-v3/lib/preview.css'
import { uploadFile } from '../../api/profile'
import type { NoteGroupVO } from '../../api/note'

defineProps<{
  title: string
  content: string
  groupId: number | null
  groups: NoteGroupVO[]
  dirty: boolean
  saving: boolean
}>()

const emit = defineEmits<{
  (e: 'update:title', v: string): void
  (e: 'update:content', v: string): void
  (e: 'update:groupId', v: number | null): void
  (e: 'save'): void
}>()

type ViewMode = 'edit' | 'preview' | 'split'
const MODES: { key: ViewMode; label: string }[] = [
  { key: 'edit', label: '编辑' },
  { key: 'preview', label: '预览' },
  { key: 'split', label: '分栏' },
]
const mode = ref<ViewMode>('edit')

type ToolbarName =
  | 'bold' | 'underline' | 'italic' | 'strikeThrough' | 'title' | 'quote'
  | 'unorderedList' | 'orderedList' | 'task' | 'codeRow' | 'code' | 'link'
  | 'image' | 'table' | 'revoke' | 'next' | 'fullscreen'

// 不放内部自带的预览开关：显示方式统一由上面的三个标签控制
const TOOLBARS: ToolbarName[] = [
  'bold', 'underline', 'italic', 'strikeThrough', 'title', 'quote', 'unorderedList', 'orderedList',
  'task', 'codeRow', 'code', 'link', 'image', 'table', 'revoke', 'next', 'fullscreen',
]

function onKeydown(event: KeyboardEvent) {
  if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 's') {
    event.preventDefault()
    event.stopPropagation()
    emit('save')
  }
}

function onGroupChange(event: Event) {
  const raw = (event.target as HTMLSelectElement).value
  const id = Number(raw)
  emit('update:groupId', raw === '' || !Number.isFinite(id) ? null : id)
}

// 图片走项目已有的图床接口，不把 base64 塞进正文
async function onUploadImg(files: File[], callback: (urls: string[]) => void) {
  try {
    const results = await Promise.all(files.map((f) => uploadFile(f)))
    callback(results.map((r) => r.data.url))
  } catch {
    callback([])
  }
}
</script>

<style scoped>
.editor-card {
  background: #ffffff;
  border-radius: 8px;
  padding: 12px;
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 8px;
}
.title-input {
  flex: 1;
  border: 1px solid transparent;
  border-radius: 6px;
  padding: 6px 8px;
  font-size: 17px;
  font-weight: 500;
  color: #1f2329;
  background: #ffffff;
  outline: none;
}
.title-input:hover {
  border-color: #e3e8ef;
}
.title-input:focus {
  border-color: #3b82f6;
  background: #ffffff;
}
.modes {
  display: flex;
  border: 1px solid #d8dde3;
  border-radius: 6px;
  overflow: hidden;
}
.mode {
  border: 0;
  background: #ffffff;
  color: #6b7280;
  font-size: 13px;
  padding: 5px 12px;
  cursor: pointer;
}
.mode + .mode {
  border-left: 1px solid #d8dde3;
}
.mode.active {
  background: #eaf2ff;
  color: #1f2329;
  font-weight: 500;
}
.body {
  flex: 1;
  min-height: 0;
}
.foot {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 10px;
  font-size: 13px;
  color: #9aa1ab;
}
.state {
  font-weight: 500;
}
.state.dirty {
  color: #b45309;
}
.key-hint {
  flex: 1;
}
.group-pick {
  display: flex;
  align-items: center;
  gap: 6px;
  color: #6b7280;
}
.group-pick select {
  border: 1px solid #d8dde3;
  border-radius: 6px;
  padding: 4px 6px;
  font-size: 13px;
  color: #1f2329;
  background: #ffffff;
  max-width: 160px;
}
.save {
  border: 1px solid #3b82f6;
  background: #3b82f6;
  color: #ffffff;
  border-radius: 6px;
  font-size: 13px;
  padding: 5px 18px;
  cursor: pointer;
}
.save:hover {
  background: #2563eb;
}
.save:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
</style>
