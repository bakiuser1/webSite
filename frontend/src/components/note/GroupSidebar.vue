<template>
  <div class="sidebar-card">
    <div class="head">
      <span class="head-title">分组</span>
      <button class="mini-btn" @click="startCreate">+ 新建</button>
    </div>

    <ul class="list">
      <li
        class="item"
        :class="{ active: selected === 'all' }"
        @click="$emit('select', 'all')"
      >
        <span class="name">全部笔记</span><span class="count">{{ totalCount }}</span>
      </li>
      <li
        class="item"
        :class="{ active: selected === 'ungrouped' }"
        @click="$emit('select', 'ungrouped')"
        @dragover.prevent
        @drop.prevent="onDrop($event, 'ungrouped')"
      >
        <span class="name">未分组</span><span class="count">{{ ungroupedCount }}</span>
      </li>

      <li
        v-for="g in groups"
        :key="g.id"
        class="item"
        :class="{ active: selected === String(g.id), dragging: dragOver === g.id }"
        @click="$emit('select', String(g.id))"
        @dragover.prevent="dragOver = g.id"
        @dragleave="dragOver = null"
        @drop.prevent="onDrop($event, String(g.id))"
      >
        <template v-if="editingId === g.id">
          <input
            ref="renameInputs"
            v-model="editingName"
            class="inline-input"
            maxlength="32"
            @keyup.enter="commitRename(g)"
            @keyup.esc="cancelEdit"
            @blur="commitRename(g)"
            @click.stop
          />
        </template>
        <template v-else>
          <span class="name" :title="g.name">{{ g.name }}</span>
          <span class="count">{{ g.noteCount }}</span>
          <span class="more" @click.stop="toggleMenu(g.id)">··</span>
        </template>

        <div v-if="menuId === g.id" class="menu" @click.stop>
          <button @click="startRename(g)">改名</button>
          <button class="danger" @click="remove(g)">删除</button>
        </div>
      </li>

      <li v-if="creating">
        <input
          ref="createInput"
          v-model="newName"
          class="inline-input wide"
          maxlength="32"
          placeholder="分组名，回车确认"
          @keyup.enter="commitCreate"
          @keyup.esc="creating = false"
          @blur="commitCreate"
        />
      </li>
    </ul>

    <p v-if="error" class="tip error">{{ error }}</p>
  </div>
</template>

<script setup lang="ts">
import { nextTick, ref } from 'vue'
import type { NoteGroupVO } from '../../api/note'

defineProps<{
  groups: NoteGroupVO[]
  selected: string
  totalCount: number
  ungroupedCount: number
  /** 操作失败时的提示，由父页面设置 */
  error: string
}>()

const emit = defineEmits<{
  (e: 'select', key: string): void
  (e: 'create', name: string): Promise<void>
  (e: 'rename', id: number, name: string): Promise<void>
  (e: 'remove', group: NoteGroupVO): void
  (e: 'drop', noteId: number, target: string): void
}>()

const creating = ref(false)
const newName = ref('')
const editingId = ref<number | null>(null)
const editingName = ref('')
const menuId = ref<number | null>(null)
const dragOver = ref<number | null>(null)
const createInput = ref<HTMLInputElement>()
const renameInputs = ref<HTMLInputElement[]>([])

function startCreate() {
  creating.value = true
  newName.value = ''
  nextTick(() => createInput.value?.focus())
}

function commitCreate() {
  if (!creating.value) return
  const name = newName.value.trim()
  creating.value = false
  // 请求结果由父页面处理，失败时的提示通过 error 属性显示回来
  if (name) emit('create', name)
}

function toggleMenu(id: number) {
  menuId.value = menuId.value === id ? null : id
}

function startRename(g: NoteGroupVO) {
  menuId.value = null
  editingId.value = g.id
  editingName.value = g.name
  nextTick(() => renameInputs.value[0]?.focus())
}

function cancelEdit() {
  editingId.value = null
  editingName.value = ''
}

function commitRename(g: NoteGroupVO) {
  if (editingId.value !== g.id) return
  const name = editingName.value.trim()
  editingId.value = null
  if (name && name !== g.name) emit('rename', g.id, name)
}

function remove(g: NoteGroupVO) {
  menuId.value = null
  emit('remove', g)
}

function onDrop(event: DragEvent, target: string) {
  dragOver.value = null
  const raw = event.dataTransfer?.getData('text/plain') || ''
  const id = Number(raw)
  if (raw && Number.isFinite(id)) emit('drop', id, target)
}
</script>

<style scoped>
.sidebar-card {
  background: #ffffff;
  border-radius: 8px;
  padding: 12px;
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}
.head-title {
  font-size: 14px;
  font-weight: 500;
  color: #1f2329;
}
.mini-btn {
  border: 1px solid #d8dde3;
  background: #ffffff;
  color: #2563eb;
  border-radius: 6px;
  font-size: 12px;
  padding: 2px 8px;
  cursor: pointer;
}
.mini-btn:hover {
  border-color: #3b82f6;
  background: #f5f9ff;
}
.list {
  list-style: none;
  overflow-y: auto;
}
.item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  border-radius: 6px;
  cursor: pointer;
  color: #4b5059;
  font-size: 14px;
}
.item:hover {
  background: #f5f7fa;
}
.item.active {
  background: #eaf2ff;
  color: #1f2329;
  font-weight: 500;
}
.item.dragging {
  outline: 1px dashed #3b82f6;
}
.name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.count {
  font-size: 12px;
  color: #9aa1ab;
}
.more {
  display: none;
  color: #9aa1ab;
  padding: 0 2px;
  cursor: pointer;
}
.item:hover .more {
  display: inline;
}
.menu {
  position: absolute;
  right: 4px;
  top: 30px;
  z-index: 5;
  background: #ffffff;
  border: 1px solid #d8dde3;
  border-radius: 6px;
  box-shadow: 0 4px 14px rgba(15, 23, 42, 0.12);
  display: flex;
  flex-direction: column;
  min-width: 84px;
  overflow: hidden;
}
.menu button {
  border: 0;
  background: #ffffff;
  text-align: left;
  padding: 7px 12px;
  font-size: 13px;
  cursor: pointer;
  color: #1f2329;
}
.menu button:hover {
  background: #f5f7fa;
}
.menu .danger {
  color: #dc2626;
}
.inline-input {
  width: 100%;
  border: 1px solid #3b82f6;
  border-radius: 4px;
  padding: 3px 6px;
  font-size: 13px;
  outline: none;
}
.inline-input.wide {
  border-color: #d8dde3;
}
.tip {
  font-size: 12px;
  margin: 8px 0 0;
}
.error {
  color: #dc2626;
}
</style>
