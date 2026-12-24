<template>
  <div class="app-shell" :class="{ 'module-mode': showSidebar }">
    <router-view />
  </div>
  <ModuleSidebar v-if="showSidebar" />
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import ModuleSidebar from './components/ModuleSidebar.vue'

const route = useRoute()
const showSidebar = computed(() => ['tools', 'chat', 'notes', 'profile', 'agent-lab'].includes(String(route.name)))
</script>

<style>
.app-shell.module-mode > .tools-page,
.app-shell.module-mode > .chat-page,
.app-shell.module-mode > .notes-page,
.app-shell.module-mode > .profile-page,
.app-shell.module-mode > .lab-page {
  padding-left: 92px;
}

.app-shell.module-mode > .chat-page,
.app-shell.module-mode > .notes-page,
.app-shell.module-mode > .profile-page,
.app-shell.module-mode > .lab-page {
  box-sizing: border-box;
}

@media (max-width: 700px) {
  .app-shell.module-mode > .tools-page,
  .app-shell.module-mode > .chat-page,
  .app-shell.module-mode > .notes-page,
  .app-shell.module-mode > .profile-page,
  .app-shell.module-mode > .lab-page {
    padding-left: 70px;
  }
}
</style>
