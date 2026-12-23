<template>
  <ToolEditors
    v-model="source" title="编码转换" :description="isBase64
      ? '在 UTF-8 文本和 Base64 之间转换'
      : '对单个 URL 参数值进行百分号编码或解码，空格编码为 %20'"
    :example="example" :placeholder="placeholder" :success="encode ? '编码完成' : '解码完成'"
    filename="result.txt" :transform="text => convertText(text, format, encode ? 'encode' : 'decode')"
  >
    <template #controls="{ output }">
      <select v-model="format" class="tool-select" aria-label="编码类型">
        <option value="base64">Base64</option>
        <option value="url">URL 参数</option>
      </select>
      <div class="tool-switch" role="group" aria-label="转换方向">
        <button :aria-pressed="encode" @click="encode = true">编码</button>
        <button :aria-pressed="!encode" @click="encode = false">解码</button>
      </div>
      <button
        class="tool-btn" :disabled="!output" aria-label="用结果反向转换"
        title="用结果反向转换" @click="source = output; encode = !encode"
      >
        <ToolIcon name="swap" />
      </button>
    </template>
  </ToolEditors>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import ToolEditors from './tools/ToolEditors.vue'
import ToolIcon from './tools/ToolIcon.vue'
import { convertText, type Encoding } from '../utils/encoding'

const source = ref('')
const format = ref<Encoding>('base64')
const encode = ref(true)
const isBase64 = computed(() => format.value === 'base64')
const example = computed(() => {
  const raw = isBase64.value ? '你好，世界！🌏' : '开发笔记 & Vue 3'
  return encode.value ? raw : convertText(raw, format.value, 'encode')
})
const placeholder = computed(() => {
  if (encode.value) return '在这里输入或粘贴要编码的文本…'
  return isBase64.value ? '粘贴 Base64 字符串…' : '粘贴经过编码的 URL 参数值…'
})
</script>
