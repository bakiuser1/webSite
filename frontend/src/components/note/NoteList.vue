<template>
  <div class="list-card">
    <div class="head">
      <span class="head-title" :title="heading">{{ heading }}</span>
      <div class="actions">
        <button class="mini-btn" @click="$emit('extract')">从对话生成</button>
        <button class="mini-btn primary" @click="$emit('create')">新建笔记</button>
      </div>
    </div>

    <p v-if="loading" class="tip">加载中…</p>
    <p v-else-if="!notes.length" class="tip">这里还没有笔记</p>

    <ul v-else class="list">
      <li
        v-for="n in notes"
        :key="n.id"
        class="item"
        :class="{ active: n.id === currentId }"
        draggable="true"
        @dragstart="onDragStart($event, n.id)"
        @click="$emit('open', n.id)"
      >
        <div class="row">
          <span class="title" :title="n.title">{{ n.title }}</span>
          <span class="more" @click.stop="toggleMenu(n.id)">··</span>
        </div>
        <div class="meta">
          <span class="source" :class="n.sourceType.toLowerCase()">{{ sourceLabel(n.sourceType) }}</span>
          <span>{{ formatDate(n.updatedAt) }}</span>
        </div>

        <div v-if="menuId === n.id" class="menu" @click.stop>
          <div class="menu-sub-title">移动到</div>
          <button @click="move(n, null)">未分组</button>
          <button v-for="g in groups" :key="g.id" @click="move(n, g.id)">{{ g.name }}</button>
          <div class="menu-divider"></div>
          <button class="danger" @click="remove(n)">删除</button>
        </div>
      </li>
    </ul>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import type { NoteGroupVO, NoteSource, NoteVO } from '../../api/note'

defineProps<{
  notes: NoteVO[]
  groups: NoteGroupVO[]
  currentId: number | null
  heading: string
  loading: boolean
}>()

const emit = defineEmits<{
  (e: 'open', id: number): void
  (e: 'create'): void
  (e: 'extract'): void
  (e: 'move', id: number, groupId: number | null): void
  (e: 'remove', note: NoteVO): void
}>()

const menuId = ref<number | null>(null)

const SOURCE_LABELS: Record<NoteSource, string> = {
  MANUAL: '手动',
  EXTRACT: '对话提炼',
  CONCAT: '原文拼接',
}

function sourceLabel(type: NoteSource) {
  return SOURCE_LABELS[type] || type
}

function formatDate(iso: string) {
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return ''
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

function toggleMenu(id: number) {
  menuId.value = menuId.value === id ? null : id
}

function move(n: NoteVO, groupId: number | null) {
  menuId.value = null
  if (groupId === n.groupId) return
  emit('move', n.id, groupId)
}

function remove(n: NoteVO) {
  menuId.value = null
  emit('remove', n)
}

function onDragStart(event: DragEvent, id: number) {
  event.dataTransfer?.setData('text/plain', String(id))
  event.dataTransfer && (event.dataTransfer.effectAllowed = 'move')
}
</script>

<style scoped>
.list-card {
  background: #ffffff;
  border-radius: 8px;
  padding: 12px;
  display: flex;
  flex-direction: column;
  min-height: 0;
}
.head {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 8px;
}
.head-title {
  font-size: 14px;
  font-weight: 500;
  color: #1f2329;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.actions {
  display: flex;
  gap: 6px;
}
.mini-btn {
  flex: 1;
  border: 1px solid #d8dde3;
  background: #ffffff;
  color: #4b5059;
  border-radius: 6px;
  font-size: 12px;
  padding: 5px 6px;
  cursor: pointer;
  white-space: nowrap;
}
.mini-btn:hover {
  border-color: #3b82f6;
  background: #f5f9ff;
}
.mini-btn.primary {
  background: #3b82f6;
  border-color: #3b82f6;
  color: #ffffff;
}
.mini-btn.primary:hover {
  background: #2563eb;
}
.tip {
  font-size: 13px;
  color: #9aa1ab;
  padding: 16px 4px;
}
.list {
  list-style: none;
  overflow-y: auto;
}
.item {
  position: relative;
  border: 1px solid transparent;
  border-radius: 6px;
  padding: 8px;
  margin-bottom: 4px;
  cursor: pointer;
}
.item:hover {
  background: #f5f7fa;
}
.item.active {
  border-color: #3b82f6;
  background: #f5f9ff;
}
.row {
  display: flex;
  align-items: center;
  gap: 4px;
}
.title {
  flex: 1;
  font-size: 14px;
  color: #1f2329;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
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
.meta {
  display: flex;
  gap: 8px;
  margin-top: 4px;
  font-size: 12px;
  color: #9aa1ab;
}
.source {
  border-radius: 4px;
  padding: 0 5px;
  background: #eef1f5;
}
.source.extract {
  background: #e8f6ef;
  color: #15803d;
}
.source.concat {
  background: #fff4e0;
  color: #b45309;
}
.menu {
  position: absolute;
  right: 4px;
  top: 34px;
  z-index: 5;
  background: #ffffff;
  border: 1px solid #d8dde3;
  border-radius: 6px;
  box-shadow: 0 4px 14px rgba(15, 23, 42, 0.12);
  display: flex;
  flex-direction: column;
  min-width: 120px;
  max-height: 260px;
  overflow-y: auto;
}
.menu button {
  border: 0;
  background: #ffffff;
  text-align: left;
  padding: 7px 12px;
  font-size: 13px;
  cursor: pointer;
  color: #1f2329;
  white-space: nowrap;
}
.menu button:hover {
  background: #f5f7fa;
}
.menu .danger {
  color: #dc2626;
}
.menu-sub-title {
  font-size: 12px;
  color: #9aa1ab;
  padding: 6px 12px 2px;
}
.menu-divider {
  height: 1px;
  background: #eef1f5;
  margin: 4px 0;
}
</style>
