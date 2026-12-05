<template>
  <div class="profile-page">
    <!-- 左侧栏：左上角头像 + 可点击栏目菜单 -->
    <aside class="sidebar">
      <BackHomeButton />

      <div class="avatar-box" title="点击更换头像" @click="pickFile">
        <img v-if="avatarUrl" :src="avatarUrl" class="avatar" alt="头像" />
        <div v-else class="avatar avatar--empty">无头像</div>
        <div class="avatar-overlay">点击更换头像</div>
        <input ref="fileInput" type="file" accept="image/jpeg,image/png,image/gif,image/webp" hidden @change="onFileChange" />
      </div>

      <nav class="menu">
        <button
          class="menu-item"
          :class="{ active: active === 'profile' }"
          @click="active = 'profile'"
        >个人信息修改</button>
        <button
          class="menu-item"
          :class="{ active: active === 'password' }"
          @click="active = 'password'"
        >修改密码</button>
        <button
          class="menu-item"
          :class="{ active: active === 'model' }"
          @click="active = 'model'"
        >模型配置</button>
      </nav>
    </aside>

    <!-- 竖向分割线 -->
    <div class="divider-v" aria-hidden="true"></div>

    <!-- 右侧内容区：随选中栏目切换 -->
    <section class="content">
      <template v-if="active === 'profile'">
        <h2 class="title">个人信息修改</h2>

        <div class="field">
          <label>用户名</label>
          <span class="readonly">{{ profile?.username }}</span>
        </div>

        <div class="field">
          <label>昵称</label>
          <div class="control">
            <input v-model="nickname" type="text" maxlength="32" placeholder="请输入昵称" />
            <button class="btn btn-primary" :disabled="savingProfile" @click="onSaveProfile">
              {{ savingProfile ? '保存中…' : '保存' }}
            </button>
          </div>
        </div>
      </template>

      <template v-else-if="active === 'password'">
        <h2 class="title">修改密码</h2>

        <div class="field">
          <label>当前密码</label>
          <input v-model="pwd.oldPassword" type="password" autocomplete="current-password" placeholder="请输入当前密码" />
        </div>

        <div class="field">
          <label>新密码</label>
          <div class="control">
            <input v-model="pwd.newPassword" type="password" autocomplete="new-password" placeholder="至少 6 位" />
            <button class="btn btn-primary" :disabled="pwdLoading" @click="onChangePassword">
              {{ pwdLoading ? '提交中…' : '确认修改' }}
            </button>
          </div>
        </div>
      </template>

      <template v-else>
        <ModelConfigPanel />
      </template>

      <p v-if="msg" class="msg">{{ msg }}</p>
      <p v-if="error" class="err">{{ error }}</p>
    </section>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { getMe, changePassword, updateAvatar, updateProfile, uploadFile } from '../api/profile'
import type { UserVO } from '../api/auth'
import { useUserStore } from '../stores/user'
import ModelConfigPanel from '../components/ModelConfigPanel.vue'
import BackHomeButton from '../components/BackHomeButton.vue'

const userStore = useUserStore()

const active = ref<'profile' | 'password' | 'model'>('profile')
const fileInput = ref<HTMLInputElement>()
const avatarUrl = ref('')
const nickname = ref('')
const profile = ref<UserVO>()
const uploading = ref(false)
const pwdLoading = ref(false)
const savingProfile = ref(false)
const error = ref('')
const msg = ref('')
const pwd = reactive({ oldPassword: '', newPassword: '' })

onMounted(async () => {
  try {
    const res = await getMe()
    profile.value = res.data
    avatarUrl.value = res.data.avatarUrl || ''
    nickname.value = res.data.nickname || ''
  } catch (e) {
    error.value = (e as Error).message
  }
})

function pickFile() {
  fileInput.value?.click()
}

async function onSaveProfile() {
  savingProfile.value = true
  error.value = ''
  msg.value = ''
  try {
    const saved = await updateProfile({ nickname: nickname.value })
    profile.value = saved.data
    msg.value = '个人信息已保存'
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    savingProfile.value = false
  }
}

async function onFileChange(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  error.value = ''
  msg.value = ''
  uploading.value = true
  try {
    const up = await uploadFile(file)
    const url = up.data.url
    avatarUrl.value = url
    const saved = await updateAvatar({ avatarUrl: url })
    profile.value = saved.data
    userStore.setAvatar(url)
    msg.value = '头像已更新'
  } catch (err) {
    error.value = (err as Error).message
  } finally {
    uploading.value = false
    input.value = ''
  }
}

async function onChangePassword() {
  if (!pwd.oldPassword || !pwd.newPassword) {
    error.value = '请输入当前密码和新密码'
    return
  }
  error.value = ''
  msg.value = ''
  pwdLoading.value = true
  try {
    await changePassword({ oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
    msg.value = '密码修改成功'
    pwd.oldPassword = ''
    pwd.newPassword = ''
  } catch (err) {
    error.value = (err as Error).message
  } finally {
    pwdLoading.value = false
  }
}
</script>

<style scoped>
.profile-page {
  display: flex;
  min-height: 100vh;
  width: 100%;
  background: #f5f7fa;
}

/* 左侧栏 */
.sidebar {
  flex: 0 0 240px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 32px;
  padding: 36px 20px;
  background: #ffffff;
}

.avatar-box {
  position: relative;
  width: 96px;
  height: 96px;
  border-radius: 50%;
  overflow: hidden;
  cursor: pointer;
  flex: none;
}

.avatar {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
  background: #e3e8ef;
}

.avatar--empty {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  color: #9aa1ab;
  background: #e3e8ef;
}

.avatar-overlay {
  position: absolute;
  inset: 0;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(0, 0, 0, 0.45);
  color: #ffffff;
  font-size: 13px;
  opacity: 0;
  transition: opacity 0.15s;
}

.avatar-box:hover .avatar-overlay {
  opacity: 1;
}

.menu {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.menu-item {
  width: 100%;
  padding: 13px 16px;
  border: none;
  border-radius: 8px;
  background: transparent;
  text-align: left;
  font-size: 15px;
  color: #4b5059;
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
}

.menu-item:hover {
  background: #f0f4f9;
}

.menu-item.active {
  background: #e8f0fe;
  color: #2563eb;
  font-weight: 500;
}

/* 竖向分割线 */
.divider-v {
  width: 1px;
  background: #e6e9ee;
}

/* 右侧内容区 */
.content {
  flex: 1;
  min-width: 0;
  max-width: 720px;
  padding: 40px 48px;
}

.title {
  font-size: 22px;
  font-weight: 500;
  color: #1f2329;
  margin-bottom: 28px;
}

.field {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 22px;
}

.field > label {
  flex: 0 0 80px;
  font-size: 14px;
  color: #5c6370;
  text-align: right;
}

.control {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 12px;
}

.field input {
  flex: 1;
  min-width: 0;
  padding: 11px 14px;
  border: 1px solid #d0d5dc;
  border-radius: 8px;
  font-size: 14px;
  outline: none;
}

.field input:focus {
  border-color: #3b82f6;
}

.readonly {
  font-size: 15px;
  color: #2c3038;
}

.hint {
  font-size: 12px;
  color: #9aa1ab;
  white-space: nowrap;
}

.btn {
  padding: 9px 20px;
  border: 1px solid #c8cdd4;
  border-radius: 8px;
  background: #f5f7fa;
  color: #2f3540;
  font-size: 14px;
  cursor: pointer;
  white-space: nowrap;
}

.btn:hover {
  background: #eef1f5;
}

.btn-primary {
  background: #3b82f6;
  border-color: #3b82f6;
  color: #ffffff;
}

.btn-primary:hover {
  background: #2563eb;
}

.btn:disabled {
  background: #a8c4f2;
  border-color: #a8c4f2;
  cursor: not-allowed;
}

.msg {
  color: #1d9e75;
  font-size: 14px;
}

.err {
  color: #d64545;
  font-size: 14px;
}

/* 移动端：侧边栏变顶部横条 */
@media (max-width: 640px) {
  .profile-page {
    flex-direction: column;
  }

  .sidebar {
    flex: none;
    flex-direction: row;
    align-items: center;
    gap: 20px;
    padding: 16px 20px;
    flex-wrap: wrap;
  }

  .avatar-box {
    width: 56px;
    height: 56px;
  }

  .menu {
    flex-direction: row;
    gap: 8px;
  }

  .menu-item {
    width: auto;
  }

  .divider-v {
    width: 100%;
    height: 1px;
  }

  .content {
    padding: 24px 20px;
  }

  .field {
    flex-direction: column;
    align-items: stretch;
    gap: 8px;
  }

  .field > label {
    flex: none;
    text-align: left;
  }

  .hint {
    white-space: normal;
  }
}
</style>
