<template>
  <div class="tools-page">
    <div class="page-bar">
      <BackHomeButton />
    </div>

    <header class="tools-head">
      <h1>工具箱</h1>
      <p class="subtitle">常用小工具，随取随用</p>
    </header>

    <div class="tabs">
      <button :class="{ active: tab === 'cron' }" @click="tab = 'cron'">Cron 转换工具</button>
      <button :class="{ active: tab === 'time' }" @click="tab = 'time'">时间计算器</button>
    </div>

    <main class="tools-body">
      <ToolsCron v-if="tab === 'cron'" />
      <ToolsTime v-else />
    </main>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import BackHomeButton from '../components/BackHomeButton.vue'
import ToolsCron from '../components/ToolsCron.vue'
import ToolsTime from '../components/ToolsTime.vue'

const tab = ref<'cron' | 'time'>('cron')
</script>

<style scoped>
.tools-page {
  width: 100%;
  min-height: 100vh;
  background: #f5f7fa;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 40px 16px 60px;
}

.page-bar {
  width: 100%;
  max-width: 720px;
  margin-bottom: 6px;
}

.tools-head {
  text-align: center;
  margin-bottom: 24px;
}

.tools-head h1 {
  font-size: 26px;
  font-weight: 500;
  color: #1f2329;
}

.subtitle {
  margin-top: 8px;
  font-size: 14px;
  color: #8a929d;
}

.tabs {
  display: flex;
  gap: 4px;
  padding: 4px;
  background: #e9edf2;
  border-radius: 10px;
  margin-bottom: 24px;
}

.tabs button {
  padding: 10px 22px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-size: 15px;
  color: #5c6370;
  cursor: pointer;
  transition: all 0.15s;
}

.tabs button.active {
  background: #ffffff;
  color: #2563eb;
  font-weight: 500;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.08);
}

.tools-body {
  width: 100%;
  max-width: 720px;
}

@media (max-width: 640px) {
  .tabs button {
    padding: 9px 14px;
    font-size: 14px;
  }
}
</style>
