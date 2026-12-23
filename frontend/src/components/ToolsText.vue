<template>
  <ToolEditors
    v-model="source" title="文本整理" description="按行清理和排序，去重时保留首次出现的内容"
    placeholder="粘贴名单、链接或其他多行文本…" :example="example"
    success="整理完成" filename="整理结果.txt" :transform="text => tidyText(text, options)"
  >
    <template #controls>
      <label><input v-model="options.trim" type="checkbox" />去首尾空格</label>
      <label><input v-model="options.removeBlank" type="checkbox" />去空行</label>
      <label><input v-model="options.unique" type="checkbox" />行去重</label>
      <select v-model="options.order" class="tool-select" aria-label="排序方式">
        <option value="original">保持原序</option>
        <option value="asc">升序排列</option>
        <option value="desc">降序排列</option>
      </select>
    </template>
    <template #summary>
      <span>汉字 {{ hanCount }} 个</span>
    </template>
  </ToolEditors>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import ToolEditors from './tools/ToolEditors.vue'
import { tidyText, type TextOptions } from '../utils/text'

const example = '  笔记 3\n笔记 1\n\n笔记 3\n  笔记 10  \n笔记 1\n笔记 2'
const source = ref('')
const options = reactive<TextOptions>({ trim: true, removeBlank: true, unique: true, order: 'original' })
const hanCount = computed(() => source.value.match(/\p{Script=Han}/gu)?.length ?? 0)
</script>

<style scoped>
label {
  display: inline-flex;
  align-items: center;
  cursor: pointer;
  gap: 5px;
  min-height: 32px;
  color: #3e506a;
}
input { accent-color: #2563eb; width: 15px; height: 15px; }
</style>
