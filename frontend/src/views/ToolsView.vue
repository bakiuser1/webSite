<template>
  <div class="tools-page">
    <div class="tools-layout">
      <header>
        <h1>
          <svg class="toolbox" viewBox="0 0 60 56" fill="none" aria-hidden="true">
            <defs>
              <linearGradient id="lid" x1="0" y1="0" x2=".9" y2="1">
                <stop stop-color="#60a5ff" /><stop offset="1" stop-color="#2563eb" />
              </linearGradient>
            </defs>
            <path d="M19 25V12a4 4 0 0 1 4-4h14a4 4 0 0 1 4 4v13" stroke="#1e3f8c" stroke-width="5" />
            <rect x="4" y="18" width="52" height="33" rx="7" fill="#154bcc" />
            <path d="M4 32h52v9a7 7 0 0 1-7 7H11a7 7 0 0 1-7-7Z" fill="#2765f2" />
            <rect x="2" y="16" width="56" height="17" rx="5" fill="url(#lid)" />
            <path d="M6 33h48" stroke="#154bcc" stroke-width="2" />
            <rect v-for="x in [13, 40]" :key="x" :x="x" y="28" width="7" height="11" rx="2" fill="white" />
          </svg>
          工具箱
        </h1>
        <span class="privacy">
          <ToolIcon name="shield" :size="18" />
          <span>本地处理<span class="privacy-detail">，内容不上传</span></span>
        </span>
        <BackHomeButton />
      </header>

      <nav aria-label="选择工具">
        <RouterLink
          v-for="item in tools" :key="item.id"
          :to="{ name: 'tools', query: { tool: item.id } }"
          :class="{ selected: active === item }"
          :aria-current-value="active === item ? 'page' : 'false'"
        >
          <ToolIcon :name="item.id" :size="20" />{{ item.label }}
        </RouterLink>
      </nav>

      <main class="tools-content">
        <KeepAlive>
          <component :is="active.component" />
        </KeepAlive>
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import BackHomeButton from '../components/BackHomeButton.vue'
import ToolIcon from '../components/tools/ToolIcon.vue'
import ToolsJson from '../components/ToolsJson.vue'
import ToolsEncoding from '../components/ToolsEncoding.vue'
import ToolsText from '../components/ToolsText.vue'
import ToolsImage from '../components/ToolsImage.vue'
import ToolsCron from '../components/ToolsCron.vue'
import ToolsTime from '../components/ToolsTime.vue'
import './tools.css'

const route = useRoute()
const tools = [
  { id: 'json', label: 'JSON 格式化', component: ToolsJson },
  { id: 'encoding', label: '编码转换', component: ToolsEncoding },
  { id: 'text', label: '文本整理', component: ToolsText },
  { id: 'image', label: '图片压缩', component: ToolsImage },
  { id: 'cron', label: 'Cron 转换', component: ToolsCron },
  { id: 'time', label: '时间计算器', component: ToolsTime },
] as const

const active = computed(() => tools.find(tool => tool.id === route.query.tool) ?? tools[0])
</script>

<style scoped>
.tools-page {
  min-height: 100vh;
  padding: 34px 32px 56px;
  background: linear-gradient(#edf3ff, #f5f7fb 420px);
  color: #18243b;
}

.tools-layout {
  max-width: 1120px;
  margin: auto;
}

header, h1, .privacy, nav a {
  display: flex;
  align-items: center;
}
header { gap: 24px; margin: 0 2px 26px; }
h1 { margin-right: auto; font-size: 28px; gap: 12px; white-space: nowrap; }
.toolbox { width: 48px; }
.privacy { font-size: 13px; color: #56657d; gap: 6px; }
.privacy svg { color: #119671; }

nav, .tools-content {
  border-radius: 16px;
  border: 1px solid #dfe6f1;
  box-shadow: 0 4px 16px rgb(25 50 100 / 4%);
  background: #fff;
}

nav {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 6px;
  padding: 7px;
  margin-bottom: 20px;
}

nav a {
  justify-content: center;
  gap: 9px;
  color: #516079;
  text-decoration: none;
  font-size: 15px;
  font-weight: 500;
  border-radius: 10px;
  min-height: 46px;
  transition: background 0.15s, color 0.15s;
}

nav a:hover { background: #f0f5ff; color: #2563eb; }
nav a.selected { background: #2563eb; color: white; box-shadow: 0 2px 5px #2563eb33; }
.tools-content { padding: 28px; }

@media (min-width: 901px) and (max-height: 790px) {
  .tools-page { padding-block: 18px; }
  header, nav { margin-bottom: 15px; }
  .tools-content { padding-block: 20px; }
}

@media (max-width: 900px) {
  .tools-page { padding: 24px 18px 40px; }
  .tools-content { padding: 20px; }
  nav a { flex-direction: column; gap: 5px; padding: 9px 2px; font-size: 14px; }
}

@media (max-width: 680px) {
  .tools-page { padding: 18px 12px 32px; }
  header { margin-bottom: 16px; gap: 12px; }
  h1 { font-size: 22px; gap: 7px; }
  .toolbox { width: 37px; }
  .privacy { font-size: 12px; gap: 4px; }
  nav { grid-template-columns: repeat(3, 1fr); gap: 4px; padding: 5px; margin-bottom: 14px; }
  nav a { flex-direction: row; font-size: 13px; min-height: 42px; }
  nav a svg { width: 17px; }
  .tools-content { padding: 18px 14px; }
}

@media (max-width: 370px) {
  nav a { flex-direction: column; }
  .privacy-detail { display: none; }
}
</style>
