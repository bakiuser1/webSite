<template>
  <div class="module-backdrop" aria-hidden="true">
    <div class="backdrop-blob backdrop-blob--one"></div>
    <div class="backdrop-blob backdrop-blob--two"></div>
    <ParticleField :count="34" color="#8fb6ff" link-color="#7c9be3" :link-distance="150" />
  </div>
</template>

<script setup lang="ts">
import ParticleField from './ParticleField.vue'
</script>

<style scoped>
.module-backdrop {
  position: fixed;
  inset: 0;
  z-index: 0;
  overflow: hidden;
  pointer-events: none;
  background:
    linear-gradient(135deg, rgba(247, 249, 255, .74) 0%, rgba(239, 243, 251, .68) 50%, rgba(248, 251, 255, .76) 100%),
    url('/bg.jpg') center / cover no-repeat;
  background-attachment: fixed;
}

.module-backdrop::before {
  content: '';
  position: absolute;
  inset: 0;
  opacity: .35;
  background-image: linear-gradient(rgba(116, 145, 205, .08) 1px, transparent 1px), linear-gradient(90deg, rgba(116, 145, 205, .08) 1px, transparent 1px);
  background-size: 56px 56px;
  mask-image: linear-gradient(to bottom, black, transparent 78%);
}

.backdrop-blob {
  position: absolute;
  width: 360px;
  height: 360px;
  border-radius: 50%;
  filter: blur(8px);
  opacity: .46;
  animation: blobFloat 15s ease-in-out infinite;
}

.backdrop-blob--one {
  top: -190px;
  right: -70px;
  background: radial-gradient(circle, rgba(136, 158, 255, .4), transparent 68%);
}

.backdrop-blob--two {
  bottom: -210px;
  left: 10%;
  background: radial-gradient(circle, rgba(104, 213, 210, .22), transparent 68%);
  animation-delay: -6s;
  animation-direction: reverse;
}

@keyframes blobFloat {
  0%, 100% { transform: translate3d(0, 0, 0); }
  50% { transform: translate3d(18px, -20px, 0); }
}

@media (prefers-reduced-motion: reduce) {
  .backdrop-blob { animation: none; }
}
</style>
