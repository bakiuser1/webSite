<template>
  <ToolEditors
    v-model="source" title="JSON 格式化" description="实时校验语法，保留原始数值和字段顺序"
    :example="example" placeholder="在这里输入或粘贴 JSON…" success="JSON 格式正确"
    filename="result.json" :transform="text => formatJson(text, compact ? 0 : indent)"
  >
    <template #controls>
      <div class="tool-switch" role="group" aria-label="输出模式">
        <button :aria-pressed="!compact" @click="compact = false">
          <ToolIcon name="format" />格式化
        </button>
        <button :aria-pressed="compact" @click="compact = true">
          <ToolIcon name="compact" />压缩
        </button>
      </div>
      <select v-model="indent" class="tool-select" :disabled="compact" aria-label="JSON 缩进">
        <option :value="2">缩进 2 空格</option>
        <option :value="4">缩进 4 空格</option>
      </select>
    </template>
    <template #result="{ text }">
      <JsonPreview :text="text" />
    </template>
  </ToolEditors>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import JsonPreview from './tools/JsonPreview.vue'
import ToolEditors from './tools/ToolEditors.vue'
import ToolIcon from './tools/ToolIcon.vue'
import { formatJson } from '../utils/json'

const example = '{"code":200,"message":"获取成功","data":{"title":"周末计划","tags":["阅读","骑行"],"completed":false}}'
const source = ref(example)
const compact = ref(false)
const indent = ref<2 | 4>(2)
</script>

<style scoped>
@media (max-width: 680px) {
  .tool-switch svg { display: none; }
}
</style>
