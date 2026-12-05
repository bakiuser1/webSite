<template>
  <router-link to="/" class="back-home" aria-label="返回首页" title="返回首页">
    <svg class="icon" viewBox="0 0 24 24" width="16" height="16" aria-hidden="true">
      <path d="M3 11.5 12 4.5l9 7" />
      <path d="M5.5 10v9.5h13V10" />
      <path d="M10 19.5v-5h4v5" />
    </svg>
    <span class="label">返回首页</span>
  </router-link>
</template>

<script setup lang="ts">
// 全站共用的「返回首页」入口。项目没有 UI 组件库，这里用内联图标，不引入新依赖
</script>

<style scoped>
.back-home {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 14px 7px 12px;
  border: 1px solid #d8dde3;
  border-radius: 999px;
  background: #ffffff;
  color: #4b5059;
  font-size: 14px;
  line-height: 1;
  text-decoration: none;
  white-space: nowrap;
  cursor: pointer;
  transition: border-color 0.15s, color 0.15s, background 0.15s;
}
.icon {
  flex: none;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
  transition: transform 0.15s;
}
.back-home:hover {
  border-color: #3b82f6;
  color: #2563eb;
  background: #f5f9ff;
}
.back-home:hover .icon {
  transform: translateX(-2px);
}
.back-home:focus-visible {
  outline: 2px solid #3b82f6;
  outline-offset: 2px;
}
/* 窄屏只留图标，避免顶栏被挤 */
@media (max-width: 520px) {
  .back-home {
    padding: 7px 9px;
  }
  .back-home .label {
    display: none;
  }
}
</style>
