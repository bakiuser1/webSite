<template>
  <div class="home">
    <!-- 全屏背景图（替换为提供的图片，public/bg.jpg） -->
    <div class="bg"></div>

    <!-- 顶部菜单栏 -->
    <header class="topbar">
      <nav class="nav">
        <span class="brand">我的网站</span>
        <router-link class="nav-link" to="/">首页</router-link>
        <router-link class="nav-link" to="/tools">工具</router-link>
        <router-link class="nav-link" to="/chat">AI 助手</router-link>
        <router-link class="nav-link" to="/agent-lab">Agent 实验室</router-link>
        <router-link class="nav-link" to="/notes">笔记</router-link>

        <!-- 其他模块入口（占位）：后续每个业务模块上线后，把 span 换成 router-link -->
        <span
          v-for="m in modules"
          :key="m"
          class="nav-link nav-link--soon"
          :title="m + ' · 即将上线'"
        >{{ m }}</span>
      </nav>

      <div class="actions">
        <template v-if="userStore.isLoggedIn">
          <img v-if="userStore.avatarUrl" :src="userStore.avatarUrl" class="avatar" alt="头像" />
          <span class="welcome">你好，{{ userStore.username }}</span>
          <router-link class="nav-link" to="/profile">个人中心</router-link>
          <button class="btn btn-login" :disabled="loggingOut" @click="onLogout">
            {{ loggingOut ? '退出中…' : '退出' }}
          </button>
        </template>
        <button v-else class="btn btn-login" @click="goLogin">登录</button>
      </div>
    </header>

    <main class="hero">
      <h1>欢迎来到我的网站</h1>
      <p>第一阶段 · 门户入口（网关 + 登录已就绪）</p>
    </main>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { logout as logoutRequest } from '../api/auth'
import { useUserStore } from '../stores/user'

const router = useRouter()
const userStore = useUserStore()
const loggingOut = ref(false)

// 其他模块入口占位；后续每上线一个模块，把这里的文字换成 router-link
const modules = ['关于']

function goLogin() {
  router.push('/login')
}

async function onLogout() {
  if (loggingOut.value) return
  loggingOut.value = true
  try {
    await logoutRequest()
  } catch {
    // 即使服务端暂时不可用，也要清除当前浏览器的登录态。
  } finally {
    userStore.logout()
    loggingOut.value = false
    await router.replace('/')
  }
}
</script>

<style scoped>
.home {
  position: relative;
  width: 100%;
  height: 100%;
  overflow: hidden;
  color: #ffffff;
}

/* 背景：铺满整页 */
.bg {
  position: absolute;
  inset: 0;
  background-image: url('/bg.jpg');
  background-size: cover;
  background-position: center;
  background-color: #0e2a47; /* 图片缺失时的兜底色 */
}

/* 半透明遮罩：只做很轻的加深，保证白字可读即可，尽量保留图片亮度 */
.bg::after {
  content: '';
  position: absolute;
  inset: 0;
  background: linear-gradient(
    180deg,
    rgba(8, 24, 48, 0.16) 0%,
    rgba(8, 24, 48, 0.04) 45%,
    rgba(8, 24, 48, 0.28) 100%
  );
}

/* 顶部菜单栏 */
.topbar {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 32px;
  background: rgba(8, 24, 48, 0.16);
  backdrop-filter: blur(6px);
}

/* 半透明水平分隔线：菜单栏下缘，用于视觉分隔 */
.topbar::after {
  content: '';
  position: absolute;
  left: 32px;
  right: 32px;
  bottom: 0;
  height: 1px;
  background: rgba(255, 255, 255, 0.28);
}

.nav {
  display: flex;
  align-items: center;
  gap: 20px;
  flex-wrap: wrap;
}

.brand {
  font-size: 17px;
  font-weight: 500;
  letter-spacing: 1px;
  margin-right: 8px;
}

.nav-link {
  color: rgba(255, 255, 255, 0.88);
  font-size: 15px;
  text-decoration: none;
  cursor: pointer;
  transition: color 0.2s;
}

.nav-link:hover {
  color: #ffffff;
}

.nav-link--soon {
  color: rgba(255, 255, 255, 0.55);
  cursor: default;
}

.actions {
  display: flex;
  align-items: center;
  gap: 14px;
}

.avatar {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  object-fit: cover;
  border: 1px solid rgba(255, 255, 255, 0.6);
  background: rgba(255, 255, 255, 0.2);
}

.welcome {
  font-size: 14px;
  color: rgba(255, 255, 255, 0.92);
}

/* 按钮：缩小版，保持文字可读（14px） */
.btn {
  padding: 5px 16px;
  border: 1px solid rgba(255, 255, 255, 0.6);
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.15);
  color: #ffffff;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.2s;
}

.btn:hover {
  background: rgba(255, 255, 255, 0.28);
}

.btn-login {
  background: rgba(59, 130, 246, 0.85);
  border-color: rgba(59, 130, 246, 0.9);
}

.btn-login:hover {
  background: #2563eb;
  border-color: #2563eb;
}

.hero {
  position: relative;
  z-index: 1;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  text-shadow: 0 2px 12px rgba(0, 0, 0, 0.35);
}

.hero h1 {
  font-size: 40px;
  font-weight: 500;
}

.hero p {
  font-size: 16px;
  color: rgba(255, 255, 255, 0.85);
}

/* 响应式：窄屏收紧间距 */
@media (max-width: 720px) {
  .topbar {
    padding: 12px 16px;
  }
  .topbar::after {
    left: 16px;
    right: 16px;
  }
  .nav {
    gap: 14px;
  }
  .brand {
    font-size: 15px;
  }
  .nav-link {
    font-size: 14px;
  }
  .hero h1 {
    font-size: 30px;
  }
}
</style>
