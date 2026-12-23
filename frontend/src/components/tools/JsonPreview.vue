<template>
  <span v-if="lines" class="json-code">
    <span v-for="(line, i) in lines" :key="i" class="line">
      <span v-for="(token, j) in line" :key="j" :class="token.kind">{{ token.text }}</span>
    </span>
  </span>
  <template v-else>{{ text }}</template>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { tokenizeJson } from '../../utils/json'

const props = defineProps<{ text: string }>()
const lines = computed(() => {
  // 短小但密集的数组也可能产生大量 DOM 节点，超过预算时直接展示完整原文。
  if (props.text.length > 32768) return
  const rows = []
  let remaining = 3000
  for (const line of props.text.split('\n')) {
    const row = []
    for (const token of tokenizeJson(line)) {
      if (--remaining < 0) return
      row.push(token)
    }
    rows.push(row)
  }
  return rows
})
</script>

<style scoped>
.json-code { counter-reset: line; }
.line { display: block; position: relative; padding-left: 3em; }
.line::before {
  content: counter(line);
  counter-increment: line;
  user-select: none;
  position: absolute;
  right: calc(100% - 1.9em);
  color: #94a3b8;
  font-size: 13px;
  line-height: 24px;
}
.key { color: #1b56c4; }
.string { color: #07825f; }
.number { color: #c35314; }
.boolean, .null { color: #8640c7; }
@media (max-width: 680px) {
  .line { padding-left: 2.5em; }
}
</style>
