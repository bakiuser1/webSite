<template>
  <div class="notes-page">
    <ModuleBackdrop />
    <header class="topbar">
      <span class="page-title">笔记</span>
      <span class="notice" :class="{ error: noticeKind === 'error' }">{{ notice }}</span>
    </header>

    <div class="layout">
      <div v-if="!hasSession" class="auth-state">
        <div class="auth-state-icon">✦</div>
        <h1>登录后管理你的笔记</h1>
        <p>登录后可以创建、编辑、分组笔记，也能从 AI 对话中提炼知识。</p>
        <button class="auth-state-button" @click="goLogin">去登录</button>
      </div>

      <template v-else>
      <GroupSidebar
        class="col-side"
        :groups="groups"
        :selected="selected"
        :total-count="totalCount"
        :ungrouped-count="ungroupedCount"
        :error="groupError"
        @select="selectGroup"
        @create="createGroupAction"
        @rename="renameGroupAction"
        @remove="removeGroup"
        @drop="dropNote"
      />

      <NoteList
        class="col-list"
        :notes="notes"
        :groups="groups"
        :current-id="currentId"
        :heading="heading"
        :loading="notesLoading"
        @open="openNote"
        @create="createNew"
        @extract="showWizard = true"
        @move="moveNote"
        @remove="removeNote"
      />

      <NoteEditor
        v-if="hasOpen"
        v-model:title="form.title"
        v-model:content="form.content"
        v-model:group-id="form.groupId"
        class="col-editor"
        :groups="groups"
        :dirty="dirty"
        :saving="saving"
        @save="save"
      />
      <div v-else class="col-editor empty">
        <p class="empty-title">还没有打开笔记</p>
        <p class="empty-text">在左侧选一篇，或者点「新建笔记」「从对话生成」。</p>
      </div>
      </template>
    </div>

    <ExtractWizard
      v-if="showWizard"
      :groups="groups"
      :default-group="selectedGroupId"
      @close="showWizard = false"
      @created="onWizardCreated"
    />
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave, onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router'
import GroupSidebar from '../components/note/GroupSidebar.vue'
import ModuleBackdrop from '../components/ModuleBackdrop.vue'
import NoteList from '../components/note/NoteList.vue'
import NoteEditor from '../components/note/NoteEditor.vue'
import ExtractWizard from '../components/note/ExtractWizard.vue'
import {
  createGroup, createNote, deleteGroup, deleteNote, getNote, listGroups, listNotes,
  moveNotes, renameGroup, updateNote,
} from '../api/note'
import type { NoteDetailVO, NoteGroupVO, NoteVO } from '../api/note'

const route = useRoute()
const router = useRouter()

const ALL = 'all'
const UNGROUPED = 'ungrouped'

const groups = ref<NoteGroupVO[]>([])
const ungroupedCount = ref(0)
const notes = ref<NoteVO[]>([])
const notesLoading = ref(false)
const groupError = ref('')
const showWizard = ref(false)
const hasSession = ref(Boolean(localStorage.getItem('token')))

// 当前打开的笔记
const currentId = ref<number | null>(null)
const hasOpen = ref(false)
const saving = ref(false)
const form = reactive({ title: '', content: '', groupId: null as number | null })
// 最近一次保存（或打开）时的内容快照，用来判断有没有未保存的修改
const baseline = ref('')
const snapshot = computed(() => JSON.stringify([form.title, form.content, form.groupId]))
const dirty = computed(() => hasOpen.value && snapshot.value !== baseline.value)

function goLogin() {
  router.push({ name: 'login', query: { redirect: route.fullPath } })
}

const notice = ref('')
const noticeKind = ref<'ok' | 'error'>('ok')
let noticeTimer: ReturnType<typeof setTimeout> | undefined

// ===== 分组 =====

/** 当前选中的分组：'all' / 'ungrouped' / 分组 id */
const selected = computed(() => {
  const g = route.query.groupId
  return typeof g === 'string' && g ? g : ALL
})
const selectedGroupId = computed(() => {
  const n = Number(selected.value)
  return selected.value !== ALL && selected.value !== UNGROUPED && Number.isFinite(n) ? n : null
})
const heading = computed(() => {
  if (selected.value === ALL) return '全部笔记'
  if (selected.value === UNGROUPED) return '未分组'
  return groups.value.find((g) => String(g.id) === selected.value)?.name || '笔记'
})
const totalCount = computed(() => groups.value.reduce((sum, g) => sum + g.noteCount, 0) + ungroupedCount.value)

function listFilter() {
  if (selected.value === UNGROUPED) return { ungrouped: true }
  if (selectedGroupId.value) return { groupId: selectedGroupId.value }
  return {}
}

async function loadGroups() {
  try {
    const [groupRes, ungroupedRes] = await Promise.all([listGroups(), listNotes({ ungrouped: true })])
    // 服务还没更新到带笔记接口的版本时，返回体里没有 data，这里按空处理而不是让页面崩掉
    groups.value = groupRes.data ?? []
    ungroupedCount.value = ungroupedRes.data?.length ?? 0
    groupError.value = ''
  } catch (e) {
    groupError.value = (e as Error).message
  }
}

async function loadNotes() {
  notesLoading.value = true
  try {
    const res = await listNotes(listFilter())
    notes.value = res.data ?? []
  } catch (e) {
    show((e as Error).message, 'error')
  } finally {
    notesLoading.value = false
  }
}

function selectGroup(key: string) {
  if (key === selected.value) return
  if (!mayLeave()) return
  goTo({ groupId: key === ALL ? undefined : key })
}

async function createGroupAction(name: string) {
  try {
    const res = await createGroup(name)
    groupError.value = ''
    await Promise.all([loadGroups()])
    goTo({ groupId: String(res.data.id) })
  } catch (e) {
    groupError.value = (e as Error).message
  }
}

async function renameGroupAction(id: number, name: string) {
  try {
    await renameGroup(id, name)
    groupError.value = ''
    await loadGroups()
  } catch (e) {
    groupError.value = (e as Error).message
  }
}

async function removeGroup(group: NoteGroupVO) {
  const tip = group.noteCount
    ? `删除分组「${group.name}」后，其中的 ${group.noteCount} 篇笔记会回到「未分组」，笔记本身不会被删除。确定删除？`
    : `确定删除分组「${group.name}」？`
  if (!window.confirm(tip)) return
  try {
    await deleteGroup(group.id)
    groupError.value = ''
    if (selected.value === String(group.id)) goTo({ groupId: undefined })
    else await loadGroups()
    // 当前打开的笔记如果在这个分组里，现在已是未分组
    if (hasOpen.value && form.groupId === group.id) {
      form.groupId = null
      baseline.value = JSON.stringify([form.title, form.content, null])
    }
  } catch (e) {
    groupError.value = (e as Error).message
  }
}

async function dropNote(noteId: number, target: string) {
  if (target === ALL) return
  await moveNote(noteId, target === UNGROUPED ? null : Number(target))
}

// ===== 笔记 =====

function fill(note: NoteDetailVO) {
  currentId.value = note.id
  form.title = note.title
  form.content = note.content
  form.groupId = note.groupId
  baseline.value = snapshot.value
  hasOpen.value = true
}

async function openNote(id: number) {
  if (id === currentId.value) return
  if (!mayLeave()) return
  try {
    const res = await getNote(id)
    fill(res.data)
    goTo({ id: String(id) })
  } catch (e) {
    show((e as Error).message, 'error')
  }
}

function createNew() {
  if (!mayLeave()) return
  currentId.value = null
  form.title = ''
  form.content = ''
  form.groupId = selectedGroupId.value
  baseline.value = snapshot.value
  hasOpen.value = true
  goTo({ id: 'new' })
}

async function save() {
  if (!dirty.value || saving.value) return
  const title = form.title.trim()
  if (!title) {
    show('请先填写标题', 'error')
    return
  }
  const payload = { groupId: form.groupId, title, content: form.content }
  saving.value = true
  try {
    const res = currentId.value === null ? await createNote(payload) : await updateNote(currentId.value, payload)
    fill(res.data)
    show('已保存')
    await Promise.all([loadGroups(), loadNotes()])
    if (route.query.id !== String(res.data.id)) goTo({ id: String(res.data.id) })
  } catch (e) {
    // 失败时正文不清空，未保存标记保留，可直接重试
    show((e as Error).message, 'error')
  } finally {
    saving.value = false
  }
}

async function removeNote(note: NoteVO) {
  if (!window.confirm(`确定删除笔记「${note.title}」？此操作不可恢复。`)) return
  try {
    await deleteNote(note.id)
    if (note.id === currentId.value) {
      currentId.value = null
      hasOpen.value = false
      goTo({ id: undefined })
    }
    await Promise.all([loadGroups(), loadNotes()])
    show('已删除')
  } catch (e) {
    show((e as Error).message, 'error')
  }
}

async function moveNote(id: number, groupId: number | null) {
  try {
    await moveNotes([id], groupId)
    if (id === currentId.value) {
      // 让表单与服务器一致，否则下一次保存会把笔记移回去
      form.groupId = groupId
      baseline.value = JSON.stringify([form.title, form.content, groupId])
    }
    await Promise.all([loadGroups(), loadNotes()])
  } catch (e) {
    show((e as Error).message, 'error')
  }
}

function onWizardCreated(note: NoteDetailVO) {
  fill(note)
  const groupId = note.groupId === null ? UNGROUPED : String(note.groupId)
  goTo({ groupId, id: String(note.id) })
  show('笔记已生成')
  Promise.all([loadGroups(), loadNotes()])
}

// ===== 路由与离开保护 =====

// 我们自己发起的跳转已经确认过，不需要再问一遍
let skipGuard = false

function goTo(patch: { groupId?: string; id?: string | undefined }) {
  const groupId = 'groupId' in patch ? patch.groupId : route.query.groupId
  const id = 'id' in patch ? patch.id : route.query.id
  skipGuard = true
  router
    .replace({ query: { ...(groupId ? { groupId } : {}), ...(id ? { id } : {}) } })
    .finally(() => {
      skipGuard = false
    })
}

function mayLeave() {
  if (!dirty.value) return true
  return window.confirm('当前笔记还有未保存的修改，切换后将丢失。确定切换？')
}

function guard() {
  if (!dirty.value || skipGuard) return true
  return window.confirm('当前笔记还有未保存的修改，离开后将丢失。确定离开？')
}

function onBeforeUnload(event: BeforeUnloadEvent) {
  if (dirty.value) {
    event.preventDefault()
  }
}

onBeforeRouteUpdate(guard)
onBeforeRouteLeave(guard)

// 地址栏决定当前分组：刷新、前进后退都能回到原位
watch(selected, loadNotes)

// 地址栏里的笔记 id：打开指定笔记，或进入新建状态
watch(
  () => route.query.id,
  (id) => {
    if (id === 'new') {
      if (!hasOpen.value || currentId.value !== null) createNew()
    } else if (typeof id === 'string' && id) {
      const n = Number(id)
      if (Number.isFinite(n) && n !== currentId.value) openNote(n)
    }
  },
)

onMounted(async () => {
  window.addEventListener('beforeunload', onBeforeUnload)
  if (!hasSession.value) return
  await loadGroups()
  // 带着笔记 id 进来（刷新或收藏的链接）时直接打开它，否则保持空状态
  const id = route.query.id
  if (id === 'new') {
    createNew()
  } else if (typeof id === 'string' && id) {
    const n = Number(id)
    if (Number.isFinite(n)) await openNote(n)
  }
  await loadNotes()
})

onBeforeUnmount(() => {
  window.removeEventListener('beforeunload', onBeforeUnload)
  if (noticeTimer) clearTimeout(noticeTimer)
})

function show(text: string, kind: 'ok' | 'error' = 'ok') {
  notice.value = text
  noticeKind.value = kind
  if (noticeTimer) clearTimeout(noticeTimer)
  noticeTimer = setTimeout(() => {
    notice.value = ''
  }, 2500)
}
</script>

<style scoped>
.notes-page {
  height: 100vh;
  display: flex;
  flex-direction: column;
  background: #f5f7fa;
  color: #1f2329;
}
.topbar {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 14px 24px;
}
.page-title {
  font-size: 17px;
  font-weight: 500;
}
.notice {
  font-size: 13px;
  color: #15803d;
  margin-left: auto;
}
.notice.error {
  color: #dc2626;
}
.layout {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: 190px 250px minmax(0, 1fr);
  gap: 12px;
  padding: 0 24px 20px;
}
.col-side,
.col-list,
.col-editor {
  min-height: 0;
}
.col-list,
.col-editor {
  height: 100%;
}
.empty {
  background: #ffffff;
  border-radius: 8px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
}
.empty-title {
  font-size: 15px;
  font-weight: 500;
  color: #4b5059;
}
.empty-text {
  font-size: 13px;
  color: #9aa1ab;
}
@media (max-width: 960px) {
  .notes-page {
    height: auto;
    min-height: 100vh;
  }
  .layout {
    grid-template-columns: minmax(0, 1fr);
    padding: 0 12px 16px;
  }
  .col-side {
    max-height: 150px;
  }
  .col-list {
    height: 360px;
  }
  .col-editor {
    height: 70vh;
  }
}
</style>

<style scoped>
.notes-page { position: relative; isolation: isolate; background: transparent; }
.notes-page > .topbar, .notes-page > .layout { position: relative; z-index: 1; }
.notes-page > .topbar { border-bottom: 1px solid rgba(186, 201, 229, .58); background: rgba(255, 255, 255, .5); backdrop-filter: blur(14px); }
.notes-page .page-title { color: #293b62; font-weight: 650; }
.notes-page .notice { color: #4f9a74; }
.notes-page :deep(.sidebar-card), .notes-page :deep(.list-card), .notes-page :deep(.editor-card), .notes-page .empty { border: 1px solid rgba(190, 204, 231, .72); border-radius: 15px; background: rgba(255, 255, 255, .77); box-shadow: 0 12px 28px rgba(56, 78, 125, .065); backdrop-filter: blur(14px); }
.notes-page :deep(.head-title), .notes-page :deep(.title-input) { color: #2f4066; }
.notes-page :deep(.item) { transition: background .2s, transform .2s, border-color .2s; }
.notes-page :deep(.item:hover) { background: rgba(239, 244, 255, .85); transform: translateX(2px); }
.notes-page :deep(.sidebar-card .item.active) { background: linear-gradient(110deg, #edf2ff, #f2efff); color: #536abd; }
.notes-page :deep(.list-card .item.active) { border-color: #9baee8; background: linear-gradient(110deg, #eef3ff, #f6f2ff); box-shadow: 0 5px 14px rgba(92, 117, 197, .09); }
.notes-page :deep(.mini-btn.primary), .notes-page :deep(.save) { border-color: transparent; background: linear-gradient(135deg, #5d7bd7, #675dcb); box-shadow: 0 6px 14px rgba(80, 103, 193, .17); }
.notes-page :deep(.mini-btn:hover), .notes-page :deep(.mode:hover) { border-color: #98a9e2; background: #f0f3ff; }
.notes-page :deep(.mode.active) { background: #edf1ff; color: #546bc0; }
.notes-page :deep(.group-pick select) { border-color: #d5deef; background: rgba(255, 255, 255, .9); }
.notes-page :deep(.empty-title) { color: #53617d; }
.notes-page :deep(.empty-text), .notes-page :deep(.tip) { color: #929db1; }
.notes-page .auth-state { grid-column: 1 / -1; min-height: 430px; display: flex; align-items: center; justify-content: center; flex-direction: column; gap: 10px; border: 1px solid rgba(190, 204, 231, .72); border-radius: 18px; background: rgba(255, 255, 255, .78); box-shadow: 0 14px 32px rgba(56, 78, 125, .07); backdrop-filter: blur(14px); text-align: center; }
.notes-page .auth-state-icon { width: 54px; height: 54px; display: inline-flex; align-items: center; justify-content: center; border-radius: 17px; background: linear-gradient(135deg, #607fdc, #695fce); color: #fff; font-size: 24px; box-shadow: 0 10px 24px rgba(74, 99, 185, .2); }
.notes-page .auth-state h1 { margin: 4px 0 0; color: #2e4068; font-size: 20px; font-weight: 650; }
.notes-page .auth-state p { max-width: 360px; margin: 0; color: #7e8aa3; font-size: 13px; line-height: 1.7; }
.notes-page .auth-state-button { margin-top: 8px; padding: 10px 24px; border: 0; border-radius: 999px; background: linear-gradient(135deg, #5d7bd7, #675dcb); color: #fff; cursor: pointer; font: inherit; font-size: 13px; box-shadow: 0 7px 16px rgba(80, 103, 193, .2); }
.notes-page .auth-state-button:hover { background: linear-gradient(135deg, #5270d0, #5d54bd); }
@media (max-width: 960px) { .notes-page > .topbar { padding: 12px 16px; } }
</style>
