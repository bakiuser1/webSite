<template>
  <aside
    class="module-sidebar"
    :class="{ expanded: isExpanded, pinned }"
    aria-label="模块菜单"
    @mouseenter="hovered = true"
    @mouseleave="hovered = false"
  >
    <div class="sidebar-head">
      <button class="menu-toggle" type="button" aria-label="固定或收起模块菜单" :aria-expanded="isExpanded" @click="togglePinned">
        <span></span><span></span><span></span>
      </button>
      <div class="sidebar-heading">
        <span class="sidebar-mark">A</span>
        <span class="sidebar-title">工作台</span>
      </div>
    </div>

    <nav class="sidebar-nav" aria-label="切换模块">
      <RouterLink
        v-for="item in items"
        :key="item.path"
        class="sidebar-link"
        :class="{ active: isActive(item.path) }"
        :to="item.path"
        :aria-current="isActive(item.path) ? 'page' : undefined"
      >
        <span class="sidebar-icon" aria-hidden="true">{{ item.icon }}</span>
        <span class="sidebar-label">{{ item.label }}</span>
        <span v-if="isActive(item.path)" class="active-mark" aria-hidden="true"></span>
      </RouterLink>
    </nav>

    <div class="sidebar-bottom">
      <div v-if="userStore.isLoggedIn" class="account-area" @mouseenter="openAccount" @mouseleave="scheduleAccountClose">
        <button class="account-avatar" type="button" aria-label="账户菜单" :aria-expanded="accountOpen" @click="toggleAccount">
          <img v-if="userStore.avatarUrl" :src="userStore.avatarUrl" alt="头像" />
          <span v-else>{{ avatarLetter }}</span>
        </button>
        <div class="account-popover" :class="{ open: accountOpen }">
          <div class="account-name">{{ userStore.username }}</div>
          <RouterLink to="/profile" @click="accountOpen = false">个人中心</RouterLink>
          <button type="button" :disabled="loggingOut" @click="onLogout">{{ loggingOut ? '退出中…' : '退出登录' }}</button>
        </div>
      </div>
      <RouterLink v-else class="account-avatar login-avatar" to="/login" aria-label="登录">↗</RouterLink>
      <span class="sidebar-hint">{{ isExpanded ? '移出后自动收起' : '移入展开菜单' }}</span>
    </div>
  </aside>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { logout as logoutRequest } from '../api/auth'
import { useUserStore } from '../stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const hovered = ref(false)
const pinned = ref(false)
const accountOpen = ref(false)
const loggingOut = ref(false)
let accountCloseTimer: ReturnType<typeof setTimeout> | undefined
const isExpanded = computed(() => hovered.value || pinned.value || accountOpen.value)
const avatarLetter = computed(() => userStore.username?.slice(0, 1).toUpperCase() || 'A')

const items = [
  { path: '/', label: '首页', icon: '⌂' },
  { path: '/tools', label: '工具箱', icon: '⌘' },
  { path: '/chat', label: 'AI 助手', icon: '✦' },
  { path: '/notes', label: '笔记', icon: '▤' },
  { path: '/agent-lab', label: 'Agent 实验室', icon: '◎' },
]

function isActive(path: string) {
  return route.path === path || (path !== '/' && route.path.startsWith(`${path}/`))
}

function togglePinned() {
  pinned.value = !pinned.value
}

function openAccount() {
  if (accountCloseTimer) clearTimeout(accountCloseTimer)
  accountOpen.value = true
}

function scheduleAccountClose() {
  if (accountCloseTimer) clearTimeout(accountCloseTimer)
  accountCloseTimer = setTimeout(() => { accountOpen.value = false }, 220)
}

function toggleAccount() {
  if (accountOpen.value) scheduleAccountClose()
  else openAccount()
}

async function onLogout() {
  if (loggingOut.value) return
  loggingOut.value = true
  try {
    await logoutRequest()
  } catch {
    // 服务端不可用时仍清除本地登录态。
  } finally {
    userStore.logout()
    accountOpen.value = false
    loggingOut.value = false
    await router.replace('/')
  }
}

onBeforeUnmount(() => {
  accountOpen.value = false
  if (accountCloseTimer) clearTimeout(accountCloseTimer)
})
</script>

<style scoped>
.module-sidebar {
  position: fixed;
  top: 0;
  bottom: 0;
  left: 0;
  z-index: 80;
  width: 62px;
  height: 100vh;
  display: flex;
  flex-direction: column;
  padding: 16px 9px;
  overflow: visible;
  border: 1px solid rgba(173, 195, 237, .74);
  border-radius: 0 19px 19px 0;
  background: rgba(255, 255, 255, .79);
  box-shadow: 0 16px 38px rgba(49, 69, 126, .14), 0 0 0 5px rgba(255, 255, 255, .2);
  backdrop-filter: blur(18px) saturate(135%);
  transition: width .3s cubic-bezier(.2, .75, .25, 1), box-shadow .3s ease, background .3s ease;
}

.module-sidebar.expanded { width: 224px; background: rgba(255, 255, 255, .91); box-shadow: 0 20px 48px rgba(49, 69, 126, .2), 0 0 0 5px rgba(255, 255, 255, .24); }
.sidebar-head { display: flex; align-items: center; min-height: 43px; gap: 9px; }
.menu-toggle { width: 42px; height: 40px; flex: none; display: flex; align-items: center; justify-content: center; flex-direction: column; gap: 4px; border: 0; border-radius: 11px; background: transparent; cursor: pointer; }
.menu-toggle:hover { background: #eef2ff; }
.menu-toggle span { display: block; width: 19px; height: 2px; border-radius: 2px; background: #6577ad; transition: transform .25s ease, width .25s ease, background .25s ease; }
.module-sidebar.expanded .menu-toggle span:first-child { width: 14px; transform: translateX(-2px); }
.module-sidebar.expanded .menu-toggle span:last-child { width: 14px; transform: translateX(2px); }
.sidebar-heading { display: flex; align-items: center; gap: 9px; overflow: hidden; }
.sidebar-mark { width: 36px; height: 36px; flex: none; display: inline-flex; align-items: center; justify-content: center; border-radius: 11px; background: linear-gradient(135deg, #607fdc, #695fce); color: #fff; font-size: 16px; font-weight: 750; box-shadow: 0 7px 15px rgba(82, 101, 191, .22); opacity: 0; transform: translateX(-8px); transition: opacity .2s .04s, transform .25s ease; }
.module-sidebar.expanded .sidebar-mark { opacity: 1; transform: translateX(0); }
.sidebar-title { overflow: hidden; color: #32446d; font-size: 13px; font-weight: 750; white-space: nowrap; opacity: 0; transform: translateX(-8px); transition: opacity .2s .08s, transform .25s ease; }
.module-sidebar.expanded .sidebar-title { opacity: 1; transform: translateX(0); }
.sidebar-nav { display: flex; flex-direction: column; gap: 5px; margin-top: 19px; }
.module-sidebar:not(.expanded) .sidebar-nav { visibility: hidden; opacity: 0; }
.module-sidebar.expanded .sidebar-nav { visibility: visible; opacity: 1; transition: opacity .18s ease .04s; }
.sidebar-link { position: relative; min-height: 42px; display: flex; align-items: center; gap: 10px; padding: 4px; border-radius: 12px; color: #6a7895; text-decoration: none; transition: background .2s ease, color .2s ease, transform .2s ease; }
.sidebar-link:hover { background: #f0f3ff; color: #5269bc; transform: translateX(2px); }
.sidebar-link.active { background: linear-gradient(110deg, #edf1ff, #f3efff); color: #5269bc; font-weight: 700; }
.sidebar-icon { width: 42px; height: 34px; flex: none; display: inline-flex; align-items: center; justify-content: center; border-radius: 10px; color: currentColor; font-size: 18px; }
.sidebar-label { overflow: hidden; flex: 1; color: inherit; font-size: 12px; white-space: nowrap; opacity: 0; transform: translateX(-7px); transition: opacity .18s .04s, transform .25s ease; }
.module-sidebar.expanded .sidebar-label { opacity: 1; transform: translateX(0); }
.active-mark { width: 5px; height: 5px; margin-right: 6px; border-radius: 50%; background: #687ed3; box-shadow: 0 0 9px rgba(104, 126, 211, .65); opacity: 0; transition: opacity .2s .08s; }
.module-sidebar.expanded .active-mark { opacity: 1; }
.sidebar-bottom { position: relative; display: flex; align-items: center; gap: 10px; margin-top: auto; padding-top: 11px; border-top: 1px solid rgba(188, 202, 232, .52); }
.account-area { position: relative; flex: none; }
.account-area::after { content: ''; position: absolute; top: -8px; left: 100%; width: 13px; height: 62px; }
.account-avatar { width: 42px; height: 42px; display: inline-flex; align-items: center; justify-content: center; padding: 0; overflow: hidden; border: 2px solid rgba(255, 255, 255, .92); border-radius: 13px; background: linear-gradient(135deg, #cbd9ff, #a89fe9); color: #fff; cursor: pointer; font-size: 15px; font-weight: 750; box-shadow: 0 7px 16px rgba(74, 99, 185, .2); }
.account-avatar img { width: 100%; height: 100%; object-fit: cover; }
.login-avatar { color: #5269bc; text-decoration: none; }
.account-popover { position: absolute; bottom: -4px; left: calc(100% + 12px); width: 164px; padding: 8px; border: 1px solid rgba(174, 195, 232, .72); border-radius: 13px; background: rgba(255, 255, 255, .95); box-shadow: 0 14px 30px rgba(46, 67, 128, .18); opacity: 0; pointer-events: none; transform: translateX(-6px) scale(.98); transform-origin: left bottom; transition: opacity .2s ease, transform .2s ease; backdrop-filter: blur(16px); }
.account-area:hover .account-popover, .account-popover.open { opacity: 1; pointer-events: auto; transform: translateX(0) scale(1); }
.account-name { overflow: hidden; padding: 7px 9px 8px; border-bottom: 1px solid #edf0f7; color: #52617d; font-size: 11px; font-weight: 700; text-overflow: ellipsis; white-space: nowrap; }
.account-popover a, .account-popover button { width: 100%; display: block; padding: 8px 9px; border: 0; border-radius: 8px; background: transparent; color: #61708d; cursor: pointer; font: inherit; font-size: 12px; text-align: left; text-decoration: none; }
.account-popover a:hover, .account-popover button:hover { background: #f0f3ff; color: #5269bc; }
.account-popover button { color: #b15768; }
.sidebar-hint { overflow: hidden; flex: 1; color: #99a4b8; font-size: 9px; line-height: 1.4; white-space: nowrap; opacity: 0; transition: opacity .18s .1s; }
.module-sidebar.expanded .sidebar-hint { opacity: 1; }

@media (max-width: 700px) {
  .module-sidebar { left: 0; width: 54px; height: 100vh; padding: 12px 6px; border-radius: 0 15px 15px 0; }
  .module-sidebar.expanded { width: 204px; }
  .sidebar-icon { width: 38px; }
  .sidebar-link { min-height: 39px; }
  .account-popover { left: calc(100% + 8px); }
}

@media (prefers-reduced-motion: reduce) {
  .module-sidebar, .menu-toggle span, .sidebar-mark, .sidebar-title, .sidebar-label, .active-mark, .account-popover { transition: none; }
}
</style>
