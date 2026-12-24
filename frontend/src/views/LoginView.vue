<template>
  <div class="login-page">
    <ModuleBackdrop />
    <div class="card">
      <h2>登录</h2>
      <form @submit.prevent="onSubmit">
        <input
          v-model="form.username"
          type="text"
          placeholder="用户名"
          autocomplete="username"
        />
        <input
          v-model="form.password"
          type="password"
          placeholder="密码"
          autocomplete="current-password"
        />
        <button type="submit" :disabled="loading">
          {{ loading ? '登录中…' : '登录' }}
        </button>
      </form>
      <p v-if="error" class="err">{{ error }}</p>
      <p v-if="redirectHint" class="redirect-hint">{{ redirectHint }}</p>
      <p class="tip">
        没有账号？<router-link to="/register">注册</router-link>
        · <router-link to="/">返回首页</router-link>
      </p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { login } from '../api/auth'
import { useUserStore } from '../stores/user'
import ModuleBackdrop from '../components/ModuleBackdrop.vue'

const router = useRouter()
const userStore = useUserStore()

const form = reactive({ username: '', password: '' })
const loading = ref(false)
const error = ref('')
const redirectHint = computed(() => {
  const redirect = router.currentRoute.value.query.redirect
  if (typeof redirect !== 'string') return ''
  if (redirect.startsWith('/notes')) return '登录后将返回笔记模块'
  if (redirect.startsWith('/chat')) return '登录后将返回 AI 助手'
  if (redirect.startsWith('/profile')) return '登录后将返回个人中心'
  return '登录后将返回刚才打开的页面'
})

async function onSubmit() {
  if (!form.username || !form.password) {
    error.value = '请输入用户名和密码'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const res = await login({ username: form.username, password: form.password })
    userStore.setLogin(res.data.token, res.data.user.username, res.data.user.avatarUrl)
    const redirect = router.currentRoute.value.query.redirect
    const target = typeof redirect === 'string' && redirect.startsWith('/') ? redirect : '/'
    router.replace(target)
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #eef2f7;
}

.card {
  width: 360px;
  padding: 36px 32px;
  background: #ffffff;
  border-radius: 12px;
  box-shadow: 0 8px 30px rgba(0, 0, 0, 0.08);
}

.card h2 {
  margin-bottom: 24px;
  font-weight: 500;
  text-align: center;
}

.card form {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.card input {
  padding: 12px 14px;
  border: 1px solid #d0d5dc;
  border-radius: 8px;
  font-size: 15px;
}

.card button {
  margin-top: 4px;
  padding: 12px;
  border: none;
  border-radius: 8px;
  background: #3b82f6;
  color: #ffffff;
  font-size: 15px;
  cursor: pointer;
}

.card button:disabled {
  background: #a8c4f2;
  cursor: not-allowed;
}

.err {
  margin-top: 12px;
  color: #d64545;
  font-size: 14px;
  text-align: center;
}

.tip {
  margin-top: 16px;
  font-size: 14px;
  color: #7a828f;
  text-align: center;
}

.tip a {
  color: #3b82f6;
  text-decoration: none;
}
</style>

<style scoped>
.login-page { position: relative; isolation: isolate; background: transparent; }
.login-page > .card { position: relative; z-index: 1; border: 1px solid rgba(186, 201, 229, .76); background: rgba(255, 255, 255, .78); box-shadow: 0 20px 55px rgba(45, 66, 119, .16), 0 0 0 8px rgba(255, 255, 255, .16); backdrop-filter: blur(17px); }
.login-page .card h2 { color: #2b3e68; font-weight: 680; letter-spacing: -.03em; }
.login-page .card input { border-color: #d5deef; background: rgba(255, 255, 255, .84); color: #334568; transition: border-color .2s, box-shadow .2s; }
.login-page .card input:focus { border-color: #7289dc; box-shadow: 0 0 0 3px rgba(114, 137, 220, .13); outline: none; }
.login-page .card button { background: linear-gradient(135deg, #5d7bd7, #675dcb); box-shadow: 0 9px 18px rgba(80, 103, 193, .2); }
.login-page .card button:hover:not(:disabled) { background: linear-gradient(135deg, #5270d0, #5d54bd); }
.login-page .tip { color: #7d8aa3; }
.login-page .tip a { color: #586fc4; }
.login-page .redirect-hint { margin-top: 12px; color: #5b70bd; font-size: 13px; text-align: center; }
</style>
