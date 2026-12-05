<template>
  <div class="model-panel">
    <h2 class="title">模型配置</h2>
    <p class="desc">为 DeepSeek / Kimi / GLM 等模型服务配置 API Key，配置后即可在聊天中切换使用。Key 将加密存储，只展示脱敏值。</p>

    <div class="form">
      <div class="row">
        <label>服务商</label>
        <select v-model="form.provider" @change="onProviderChange">
          <option value="deepseek">DeepSeek</option>
          <option value="kimi">Kimi（月之暗面）</option>
          <option value="glm">智谱 GLM</option>
          <option value="custom">自定义（OpenAI 兼容）</option>
        </select>
      </div>
      <div class="row">
        <label>模型名称</label>
        <input v-model="form.modelName" placeholder="如 deepseek-chat" />
      </div>
      <div class="row">
        <label>API Key</label>
        <input v-model="form.apiKey" type="password" placeholder="sk-..." autocomplete="off" />
      </div>
      <div v-if="form.provider === 'custom'" class="row">
        <label>Base URL</label>
        <input v-model="form.baseUrl" placeholder="https://api.example.com" />
      </div>
      <button class="btn-primary" :disabled="saving" @click="onAdd">{{ saving ? '保存中…' : '添加配置' }}</button>
      <p v-if="error" class="err">{{ error }}</p>
    </div>

    <div class="list">
      <p v-if="!configs.length" class="empty">暂无配置，请先添加</p>
      <div v-for="c in configs" :key="c.id" class="item">
        <div class="item-info">
          <span class="provider">{{ providerLabel(c.provider) }}</span>
          <span class="model">{{ c.modelName }}</span>
          <span class="key mono">{{ c.maskedKey }}</span>
        </div>
        <button class="btn-del" @click="onDelete(c.id)">删除</button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { listModelConfigs, createModelConfig, deleteModelConfig, ModelConfigVO } from '../api/ai'

const PRESETS: Record<string, { label: string; baseUrl: string; model: string }> = {
  deepseek: { label: 'DeepSeek', baseUrl: 'https://api.deepseek.com', model: 'deepseek-v4-flash' },
  kimi: { label: 'Kimi（月之暗面）', baseUrl: 'https://api.moonshot.cn/v1', model: 'moonshot-v1-8k' },
  glm: { label: '智谱 GLM', baseUrl: 'https://open.bigmodel.cn/api/paas/v4', model: 'glm-4-flash' },
  custom: { label: '自定义', baseUrl: '', model: '' },
}

const configs = ref<ModelConfigVO[]>([])
const form = reactive({ provider: 'deepseek', modelName: 'deepseek-v4-flash', apiKey: '', baseUrl: 'https://api.deepseek.com' })
const saving = ref(false)
const error = ref('')

function providerLabel(p: string) {
  return PRESETS[p]?.label ?? p
}

function onProviderChange() {
  const preset = PRESETS[form.provider]
  form.baseUrl = preset.baseUrl
  form.modelName = preset.model
}

async function load() {
  try {
    const res = await listModelConfigs()
    configs.value = res.data
  } catch (e) {
    error.value = (e as Error).message
  }
}

async function onAdd() {
  if (!form.modelName.trim()) { error.value = '请填写模型名称'; return }
  if (!form.apiKey.trim()) { error.value = '请填写 API Key'; return }
  if (form.provider === 'custom' && !form.baseUrl.trim()) { error.value = '请填写 Base URL'; return }
  saving.value = true
  error.value = ''
  try {
    await createModelConfig({ provider: form.provider, modelName: form.modelName.trim(), apiKey: form.apiKey.trim(), baseUrl: form.baseUrl.trim() })
    form.apiKey = ''
    await load()
  } catch (e) {
    error.value = (e as Error).message
  } finally {
    saving.value = false
  }
}

async function onDelete(id: number) {
  error.value = ''
  try {
    await deleteModelConfig(id)
    await load()
  } catch (e) {
    error.value = (e as Error).message
  }
}

onMounted(load)
</script>

<style scoped>
.model-panel { max-width: 560px; }
.title { font-size: 22px; font-weight: 500; color: #1f2329; margin-bottom: 8px; }
.desc { font-size: 13px; color: #8a929d; margin-bottom: 20px; }
.form { background: #f8fafc; border-radius: 12px; padding: 20px; margin-bottom: 20px; }
.row { display: flex; align-items: center; gap: 12px; margin-bottom: 14px; }
.row label { flex: 0 0 80px; font-size: 14px; color: #5c6370; }
.row input, .row select { flex: 1; padding: 9px 12px; border: 1px solid #d0d5dc; border-radius: 8px; font-size: 14px; outline: none; }
.row input:focus, .row select:focus { border-color: #3b82f6; }
.btn-primary { padding: 9px 20px; border: none; border-radius: 8px; background: #3b82f6; color: #fff; font-size: 14px; cursor: pointer; }
.btn-primary:disabled { background: #a8c4f2; cursor: not-allowed; }
.err { margin-top: 10px; color: #d64545; font-size: 14px; }
.list { display: flex; flex-direction: column; gap: 10px; }
.empty { color: #9aa1ab; font-size: 14px; }
.item { display: flex; align-items: center; justify-content: space-between; padding: 12px 16px; border: 1px solid #e6e9ee; border-radius: 10px; }
.item-info { display: flex; align-items: center; gap: 12px; }
.provider { font-size: 14px; font-weight: 500; color: #2c3038; }
.model { font-size: 13px; color: #5c6370; }
.key { font-size: 13px; color: #8a929d; }
.mono { font-family: 'SFMono-Regular', Consolas, monospace; }
.btn-del { padding: 5px 12px; border: 1px solid #f0c4c4; border-radius: 6px; background: #fdf2f2; color: #d64545; font-size: 13px; cursor: pointer; }
</style>
