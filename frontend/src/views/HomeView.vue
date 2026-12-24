<template>
  <div class="home">
    <div class="bg">
      <ParticleField :count="62" color="#c7ddff" link-color="#82b7ff" :link-distance="145" />
    </div>
    <div class="ambient-orb ambient-orb--one"></div>
    <div class="ambient-orb ambient-orb--two"></div>

    <!-- 首页保留原有顶部菜单 -->
    <header class="topbar">
      <nav class="nav">
        <span class="brand">我的网站</span>
        <router-link class="nav-link" to="/">首页</router-link>
        <router-link class="nav-link" to="/tools">工具</router-link>
        <router-link class="nav-link" to="/chat">AI 助手</router-link>
        <router-link class="nav-link" to="/agent-lab">Agent 实验室</router-link>
        <router-link class="nav-link" to="/notes">笔记</router-link>
        <router-link class="nav-link" to="/agent-lab">Agent 学习实验室</router-link>
        <span v-for="m in modules" :key="m" class="nav-link nav-link--soon" :title="m + ' · 即将上线'">{{ m }}</span>
      </nav>
      <div class="actions">
        <template v-if="userStore.isLoggedIn">
          <div class="home-account" @mouseenter="openAccount" @mouseleave="scheduleAccountClose">
            <button class="home-account-avatar" type="button" aria-label="账户菜单" :aria-expanded="accountOpen" @click="toggleAccount">
              <img v-if="userStore.avatarUrl" :src="userStore.avatarUrl" alt="头像" />
              <span v-else>{{ avatarLetter }}</span>
            </button>
            <div class="home-account-popover" :class="{ open: accountOpen }">
              <div class="home-account-name">{{ userStore.username }}</div>
              <router-link to="/profile" @click="accountOpen = false">个人中心</router-link>
              <button type="button" :disabled="loggingOut" @click="onLogout">{{ loggingOut ? '退出中…' : '退出登录' }}</button>
            </div>
          </div>
        </template>
        <button v-else class="btn btn-login" @click="goLogin">登录</button>
      </div>
    </header>


    <main class="home-main">
      <section class="hero">
        <div class="hero-copy">
          <span class="hero-kicker"><i></i> PERSONAL AI WORKSPACE</span>
          <h1>把想法<br /><em>变成行动</em></h1>
          <p>一个逐渐长成的个人工作台，连接工具、知识与 Agent 实验。</p>
          <div class="hero-actions">
            <router-link class="lab-cta" to="/agent-lab">
              <span>进入 Agent 学习实验室</span>
              <span aria-hidden="true">→</span>
            </router-link>
            <button class="scroll-link" type="button" @click="scrollToFeatures">
              <span class="scroll-link-icon">↓</span>探索工作台
            </button>
          </div>
        </div>

        <div class="hero-visual" aria-hidden="true">
          <div class="hero-ring hero-ring--outer"></div>
          <div class="hero-ring hero-ring--inner"></div>
          <div class="hero-core"><span>A</span></div>
          <div class="orbit-dot orbit-dot--one"></div>
          <div class="orbit-dot orbit-dot--two"></div>
          <div class="orbit-dot orbit-dot--three"></div>
        </div>

        <div class="hero-footer">
          <span>工具 · 对话 · 笔记 · 实验</span>
          <span>向下滚动探索 <b>⌄</b></span>
        </div>
      </section>

      <section ref="featureSection" class="feature-section" :class="{ visible: featureVisible }">
        <div class="section-heading">
          <div>
            <span class="section-kicker">A WORKSPACE THAT GROWS WITH YOU</span>
            <h2>从一个入口，进入你的工作流</h2>
          </div>
          <p>每个模块都可以独立使用，也可以组合成一条完整的 Agent 工作流。</p>
        </div>
        <div class="feature-grid">
          <router-link v-for="(feature, index) in features" :key="feature.title" class="feature-card" :to="feature.to" :style="{ '--delay': `${index * 90}ms` }">
            <span class="feature-index">0{{ index + 1 }}</span>
            <span class="feature-icon">{{ feature.icon }}</span>
            <h3>{{ feature.title }}</h3>
            <p>{{ feature.description }}</p>
            <span class="feature-link">进入模块 <b>↗</b></span>
          </router-link>
        </div>
        <div class="section-bottom-line"><span></span><small>继续构建你的第二大脑</small><span></span></div>
      </section>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { logout as logoutRequest } from '../api/auth'
import { useUserStore } from '../stores/user'
import ParticleField from '../components/ParticleField.vue'

const router = useRouter()
const userStore = useUserStore()
const loggingOut = ref(false)
const accountOpen = ref(false)
const avatarLetter = computed(() => userStore.username?.slice(0, 1).toUpperCase() || 'A')
let accountCloseTimer: ReturnType<typeof setTimeout> | undefined
const featureSection = ref<HTMLElement | null>(null)
const featureVisible = ref(false)
let featureObserver: IntersectionObserver | undefined

// 其他模块入口占位；后续每上线一个模块，把这里的文字换成 router-link
const modules = ['关于']
const features = [
  { icon: '✦', title: 'Agent 学习实验室', description: '把规划、工具、观察、反思和交付拆开看懂。', to: '/agent-lab' },
  { icon: '⌘', title: 'AI 助手', description: '在真实对话里验证你的提示词与工作流。', to: '/chat' },
  { icon: '▤', title: '知识笔记', description: '把零散的对话和想法整理成可以复习的知识。', to: '/notes' },
]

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
    accountOpen.value = false
    loggingOut.value = false
    await router.replace('/')
  }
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

function scrollToFeatures() {
  featureSection.value?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

onMounted(() => {
  if (!featureSection.value) return
  featureObserver = new IntersectionObserver(
    ([entry]) => {
      if (entry.isIntersecting) {
        featureVisible.value = true
        featureObserver?.disconnect()
      }
    },
    { threshold: 0.18 },
  )
  featureObserver.observe(featureSection.value)
})

onBeforeUnmount(() => {
  featureObserver?.disconnect()
  if (accountCloseTimer) clearTimeout(accountCloseTimer)
})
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

.lab-cta {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  margin-top: 12px;
  padding: 11px 17px;
  border: 1px solid rgba(255, 255, 255, 0.42);
  border-radius: 999px;
  background: rgba(37, 99, 235, 0.82);
  color: #ffffff;
  font-size: 14px;
  text-decoration: none;
  transition: background 0.2s, transform 0.2s;
}

.lab-cta:hover {
  background: #2563eb;
  transform: translateY(-1px);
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

<style scoped>
.home {
  position: relative;
  min-height: 100vh;
  height: auto;
  overflow-x: hidden;
  overflow-y: auto;
  color: #ffffff;
  background: #07172d;
}

.bg {
  position: fixed;
  inset: 0;
  z-index: 0;
  overflow: hidden;
  background-image: url('/bg.jpg');
  background-size: cover;
  background-position: center;
  background-color: #0e2a47;
}

.bg::before {
  content: '';
  position: absolute;
  inset: 0;
  background:
    radial-gradient(circle at 72% 28%, rgba(83, 155, 255, 0.25), transparent 30%),
    radial-gradient(circle at 10% 72%, rgba(35, 211, 238, 0.15), transparent 24%),
    linear-gradient(120deg, rgba(3, 17, 39, 0.38), rgba(13, 46, 85, 0.08) 48%, rgba(3, 16, 35, 0.46));
  animation: backgroundShift 14s ease-in-out infinite alternate;
}

.bg::after {
  content: '';
  position: absolute;
  inset: 0;
  background:
    linear-gradient(180deg, rgba(5, 18, 38, 0.44) 0%, rgba(5, 18, 38, 0.04) 42%, rgba(3, 14, 32, 0.76) 100%),
    linear-gradient(90deg, rgba(2, 12, 28, 0.34), transparent 55%, rgba(3, 14, 32, 0.2));
}

.ambient-orb {
  position: fixed;
  z-index: 0;
  width: 340px;
  height: 340px;
  border-radius: 50%;
  filter: blur(2px);
  opacity: 0.4;
  pointer-events: none;
  mix-blend-mode: screen;
}

.ambient-orb--one {
  top: 18%;
  right: -120px;
  background: radial-gradient(circle at 35% 35%, rgba(104, 204, 255, 0.46), transparent 66%);
  animation: floatOrb 10s ease-in-out infinite;
}

.ambient-orb--two {
  bottom: -160px;
  left: 8%;
  background: radial-gradient(circle at 55% 35%, rgba(78, 112, 255, 0.38), transparent 67%);
  animation: floatOrb 13s ease-in-out -4s infinite reverse;
}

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
  border-bottom: 1px solid rgba(199, 221, 255, 0.18);
  background: rgba(5, 19, 42, 0.3);
  backdrop-filter: blur(15px) saturate(135%);
}

.topbar::after {
  content: '';
  position: absolute;
  right: 32px;
  bottom: -1px;
  left: 32px;
  height: 1px;
  background: linear-gradient(90deg, transparent, rgba(145, 194, 255, 0.72), transparent);
  opacity: 0.6;
}

.nav { display: flex; align-items: center; gap: 20px; flex-wrap: wrap; }
.brand { margin-right: 8px; color: #fff; font-size: 17px; font-weight: 650; letter-spacing: 1px; }
.nav-link { position: relative; color: rgba(255, 255, 255, 0.76); font-size: 14px; text-decoration: none; cursor: pointer; transition: color 0.2s; }
.nav-link::after { content: ''; position: absolute; right: 50%; bottom: -7px; left: 50%; height: 2px; border-radius: 3px; background: #8cc5ff; transition: left .2s, right .2s, opacity .2s; opacity: 0; }
.nav-link:hover { color: #fff; }
.nav-link:hover::after { right: 0; left: 0; opacity: 1; }
.nav-link--soon { color: rgba(255, 255, 255, 0.42); cursor: default; }
.nav-link--soon::after { display: none; }
.actions { display: flex; align-items: center; gap: 14px; }
.home-account { position: relative; }
.home-account::after { content: ''; position: absolute; top: 100%; right: 0; width: 148px; height: 10px; }
.home-account-avatar { width: 34px; height: 34px; display: inline-flex; align-items: center; justify-content: center; padding: 0; overflow: hidden; border: 2px solid rgba(255, 255, 255, .85); border-radius: 12px; background: linear-gradient(135deg, #8ab9ff, #7666d7); color: #fff; cursor: pointer; font-size: 13px; font-weight: 750; box-shadow: 0 6px 16px rgba(26, 72, 155, .28); transition: transform .2s ease, box-shadow .2s ease; }
.home-account-avatar:hover { transform: translateY(-1px); box-shadow: 0 9px 19px rgba(26, 72, 155, .36); }
.home-account-avatar img { width: 100%; height: 100%; object-fit: cover; }
.home-account-popover { position: absolute; top: calc(100% + 10px); right: 0; width: 148px; padding: 8px; border: 1px solid rgba(173, 204, 246, .62); border-radius: 12px; background: rgba(8, 29, 63, .94); box-shadow: 0 14px 30px rgba(3, 17, 44, .3); opacity: 0; pointer-events: none; transform: translateY(-5px) scale(.98); transform-origin: top right; transition: opacity .2s ease, transform .2s ease; backdrop-filter: blur(16px); }
.home-account:hover .home-account-popover, .home-account-popover.open { opacity: 1; pointer-events: auto; transform: translateY(0) scale(1); }
.home-account-name { overflow: hidden; padding: 6px 9px 8px; border-bottom: 1px solid rgba(180, 211, 255, .17); color: rgba(234, 245, 255, .78); font-size: 11px; font-weight: 700; text-overflow: ellipsis; white-space: nowrap; }
.home-account-popover a, .home-account-popover button { width: 100%; display: block; padding: 8px 9px; border: 0; border-radius: 8px; background: transparent; color: rgba(229, 242, 255, .82); cursor: pointer; font: inherit; font-size: 12px; text-align: left; text-decoration: none; }
.home-account-popover a:hover { background: rgba(129, 175, 255, .16); color: #fff; }
.home-account-popover button { color: #ffb6c0; }
.home-account-popover button:hover { background: rgba(255, 136, 153, .13); color: #ffd3d8; }
.avatar { width: 32px; height: 32px; border: 1px solid rgba(255, 255, 255, 0.6); border-radius: 50%; object-fit: cover; background: rgba(255, 255, 255, 0.2); }
.welcome { color: rgba(255, 255, 255, 0.84); font-size: 13px; }
.btn { padding: 6px 16px; border: 1px solid rgba(255, 255, 255, 0.38); border-radius: 8px; background: rgba(255, 255, 255, 0.1); color: #fff; font-size: 13px; cursor: pointer; transition: all .2s; }
.btn:hover { border-color: rgba(164, 210, 255, 0.8); background: rgba(255, 255, 255, 0.2); }
.btn-login { border-color: rgba(96, 165, 250, .8); background: linear-gradient(135deg, rgba(56, 132, 231, .92), rgba(82, 91, 218, .86)); box-shadow: 0 8px 22px rgba(28, 86, 191, .2); }
.btn-login:hover { border-color: #a2d1ff; background: linear-gradient(135deg, #3d8be8, #5864dc); }

.home-main { position: relative; z-index: 1; padding-top: 70px; }
.hero { position: relative; height: auto; min-height: calc(100vh - 70px); display: flex; align-items: center; justify-content: center; padding: 80px 8vw 110px; }
.hero-copy { position: relative; z-index: 2; width: min(620px, 54vw); margin-right: auto; text-shadow: 0 8px 30px rgba(1, 10, 28, 0.35); }
.hero-kicker, .section-kicker { display: inline-flex; align-items: center; gap: 8px; color: #a9d3ff; font-size: 10px; font-weight: 800; letter-spacing: .22em; }
.hero-kicker i { width: 7px; height: 7px; border: 2px solid #8dd0ff; border-radius: 50%; box-shadow: 0 0 12px #62baff; }
.hero h1 { margin: 18px 0 17px; color: #fff; font-size: clamp(45px, 6.4vw, 82px); font-weight: 690; letter-spacing: -.07em; line-height: 1.02; }
.hero h1 em { color: #a7d9ff; font-style: normal; background: linear-gradient(100deg, #d4edff 12%, #8ec5ff 44%, #b6a5ff 87%); -webkit-background-clip: text; background-clip: text; -webkit-text-fill-color: transparent; }
.hero-copy > p { max-width: 410px; color: rgba(233, 243, 255, .76); font-size: 16px; line-height: 1.75; }
.hero-actions { display: flex; align-items: center; gap: 18px; margin-top: 28px; }
.lab-cta { display: inline-flex; align-items: center; gap: 12px; padding: 12px 18px; border: 1px solid rgba(177, 220, 255, .5); border-radius: 999px; background: linear-gradient(120deg, rgba(54, 128, 237, .88), rgba(92, 87, 220, .82)); color: #fff; font-size: 13px; text-decoration: none; box-shadow: 0 12px 32px rgba(24, 78, 175, .28); transition: background .2s, transform .2s, box-shadow .2s; }
.lab-cta:hover { background: linear-gradient(120deg, #478fe8, #6c63e1); box-shadow: 0 16px 36px rgba(24, 78, 175, .4); transform: translateY(-2px); }
.scroll-link { display: inline-flex; align-items: center; gap: 7px; border: 0; background: transparent; color: rgba(231, 243, 255, .7); cursor: pointer; font: inherit; font-size: 12px; }
.scroll-link:hover { color: #fff; }
.scroll-link-icon { display: inline-flex; align-items: center; justify-content: center; width: 27px; height: 27px; border: 1px solid rgba(190, 222, 255, .42); border-radius: 50%; font-size: 15px; animation: scrollNudge 1.8s ease-in-out infinite; }
.hero-visual { position: absolute; top: 50%; right: 12vw; width: min(38vw, 440px); aspect-ratio: 1; transform: translateY(-48%); opacity: .92; }
.hero-ring { position: absolute; inset: 10%; border: 1px solid rgba(156, 206, 255, .26); border-radius: 50%; box-shadow: 0 0 80px rgba(91, 175, 255, .13), inset 0 0 65px rgba(96, 161, 255, .08); }
.hero-ring--outer { inset: 0; border-style: dashed; border-color: rgba(146, 205, 255, .18); animation: spin 26s linear infinite; }
.hero-ring--inner { inset: 19%; border-color: rgba(187, 172, 255, .34); animation: spinReverse 18s linear infinite; }
.hero-core { position: absolute; inset: 31%; display: flex; align-items: center; justify-content: center; border: 1px solid rgba(206, 234, 255, .65); border-radius: 50%; background: radial-gradient(circle at 34% 28%, rgba(255,255,255,.58), rgba(111, 178, 255, .38) 28%, rgba(62, 69, 161, .5) 72%, rgba(19, 36, 94, .4)); box-shadow: 0 0 36px rgba(105, 185, 255, .35), 0 0 110px rgba(91, 100, 240, .2); animation: corePulse 4.2s ease-in-out infinite; }
.hero-core::before, .hero-core::after { content: ''; position: absolute; border-radius: inherit; }
.hero-core::before { inset: -16px; border: 1px solid rgba(156, 206, 255, .16); }
.hero-core::after { inset: -30px; border: 1px solid rgba(156, 206, 255, .1); }
.hero-core span { color: #fff; font-size: clamp(36px, 5vw, 64px); font-weight: 700; letter-spacing: -.08em; text-shadow: 0 0 25px rgba(229, 247, 255, .75); }
.orbit-dot { position: absolute; width: 8px; height: 8px; border: 2px solid #d0ecff; border-radius: 50%; background: #5a9cff; box-shadow: 0 0 16px #8bc8ff; }
.orbit-dot--one { top: 13%; left: 72%; animation: dotFloat 4.5s ease-in-out infinite; }
.orbit-dot--two { bottom: 19%; left: 16%; animation: dotFloat 5.8s ease-in-out -2s infinite; }
.orbit-dot--three { top: 48%; right: 1%; width: 5px; height: 5px; animation: dotFloat 3.8s ease-in-out -1s infinite; }
.hero-footer { position: absolute; right: 8vw; bottom: 30px; left: 8vw; display: flex; justify-content: space-between; color: rgba(220, 237, 255, .54); font-size: 10px; letter-spacing: .14em; text-transform: uppercase; }
.hero-footer b { color: #a7d7ff; font-size: 15px; font-weight: 400; }

.feature-section { min-height: 68vh; padding: 105px 8vw 58px; border-top: 1px solid rgba(167, 213, 255, .13); background: linear-gradient(180deg, rgba(4, 19, 42, .86), rgba(5, 17, 37, .97)); }
.section-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 30px; max-width: 1120px; margin: 0 auto 32px; }
.section-heading h2 { margin-top: 10px; color: #f2f8ff; font-size: clamp(24px, 3vw, 36px); font-weight: 650; letter-spacing: -.045em; }
.section-heading p { max-width: 330px; color: rgba(203, 225, 248, .62); font-size: 12px; line-height: 1.7; }
.feature-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; max-width: 1120px; margin: 0 auto; }
.feature-card { position: relative; min-height: 224px; display: flex; flex-direction: column; padding: 24px 23px 20px; overflow: hidden; border: 1px solid rgba(165, 210, 255, .18); border-radius: 16px; background: linear-gradient(145deg, rgba(25, 63, 108, .56), rgba(12, 30, 65, .55)); color: #fff; text-decoration: none; opacity: 0; transform: translateY(24px); transition: opacity .65s var(--delay) ease, transform .65s var(--delay) ease, border-color .25s, background .25s; }
.feature-section.visible .feature-card { opacity: 1; transform: translateY(0); }
.feature-card::before { content: ''; position: absolute; top: -80px; right: -80px; width: 180px; height: 180px; border-radius: 50%; background: radial-gradient(circle, rgba(113, 193, 255, .2), transparent 68%); transition: transform .35s; }
.feature-card:hover { border-color: rgba(171, 221, 255, .58); background: linear-gradient(145deg, rgba(35, 83, 140, .7), rgba(15, 37, 78, .72)); transform: translateY(-6px); }
.feature-card:hover::before { transform: scale(1.35); }
.feature-index { color: rgba(181, 214, 246, .46); font-size: 10px; letter-spacing: .12em; }
.feature-icon { width: 40px; height: 40px; display: inline-flex; align-items: center; justify-content: center; margin: 18px 0 16px; border: 1px solid rgba(171, 219, 255, .26); border-radius: 12px; background: rgba(126, 189, 255, .12); color: #a7d7ff; font-size: 19px; }
.feature-card h3 { color: #f2f8ff; font-size: 16px; font-weight: 650; }
.feature-card p { max-width: 240px; margin-top: 8px; color: rgba(210, 230, 249, .64); font-size: 11px; line-height: 1.65; }
.feature-link { display: inline-flex; align-items: center; gap: 6px; margin-top: auto; color: #a6d6ff; font-size: 11px; }
.feature-link b { font-size: 15px; font-weight: 400; transition: transform .2s; }
.feature-card:hover .feature-link b { transform: translate(2px, -2px); }
.section-bottom-line { display: flex; align-items: center; gap: 12px; max-width: 1120px; margin: 54px auto 0; color: rgba(180, 212, 242, .42); font-size: 10px; letter-spacing: .16em; text-align: center; text-transform: uppercase; }
.section-bottom-line span { height: 1px; flex: 1; background: linear-gradient(90deg, transparent, rgba(150, 201, 255, .28)); }
.section-bottom-line span:last-child { background: linear-gradient(90deg, rgba(150, 201, 255, .28), transparent); }

@keyframes backgroundShift { from { transform: scale(1); } to { transform: scale(1.06); } }
@keyframes floatOrb { 0%, 100% { transform: translate3d(0, 0, 0); } 50% { transform: translate3d(16px, -22px, 0); } }
@keyframes corePulse { 0%, 100% { transform: scale(.98); } 50% { transform: scale(1.04); } }
@keyframes spin { to { transform: rotate(360deg); } }
@keyframes spinReverse { to { transform: rotate(-360deg); } }
@keyframes dotFloat { 0%, 100% { transform: translateY(0); } 50% { transform: translateY(-9px); } }
@keyframes scrollNudge { 0%, 100% { transform: translateY(0); } 50% { transform: translateY(4px); } }

@media (max-width: 980px) {
  .hero { padding-left: 7vw; padding-right: 7vw; }
  .hero-visual { right: 4vw; width: min(42vw, 390px); opacity: .64; }
  .hero-copy { width: min(600px, 64vw); }
  .hero-footer { right: 7vw; left: 7vw; }
}

@media (max-width: 720px) {
  .topbar { align-items: flex-start; padding: 12px 16px; }
  .topbar::after { right: 16px; left: 16px; }
  .nav { gap: 12px; }
  .brand { width: 100%; margin-right: 0; font-size: 15px; }
  .nav-link { font-size: 12px; }
  .actions { position: absolute; top: 11px; right: 16px; }
  .welcome, .actions .nav-link { display: none; }
  .home-main { padding-top: 104px; }
  .hero { min-height: calc(100vh - 104px); align-items: flex-start; padding: 78px 22px 94px; }
  .hero-copy { width: 100%; margin: 0; }
  .hero h1 { font-size: clamp(44px, 15vw, 64px); }
  .hero-copy > p { max-width: 275px; font-size: 14px; }
  .hero-actions { align-items: flex-start; flex-direction: column; gap: 16px; }
  .hero-visual { top: auto; right: -86px; bottom: 92px; width: 290px; opacity: .46; }
  .hero-footer { right: 22px; bottom: 25px; left: 22px; font-size: 8px; letter-spacing: .08em; }
  .hero-footer span:first-child { display: none; }
  .feature-section { padding: 80px 22px 45px; }
  .section-heading { display: block; }
  .section-heading h2 { font-size: 27px; }
  .section-heading p { margin-top: 12px; }
  .feature-grid { grid-template-columns: 1fr; gap: 12px; }
  .feature-card { min-height: 184px; }
  .section-bottom-line { margin-top: 35px; font-size: 8px; }
}

@media (prefers-reduced-motion: reduce) {
  .bg::before, .ambient-orb, .hero-ring, .hero-core, .orbit-dot, .scroll-link-icon { animation: none; }
  .feature-card { opacity: 1; transform: none; transition: border-color .25s, background .25s; }
}
</style>
