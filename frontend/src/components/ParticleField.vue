<template>
  <canvas ref="canvas" class="particle-canvas" aria-hidden="true"></canvas>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'

const props = withDefaults(defineProps<{
  count?: number
  color?: string
  linkColor?: string
  linkDistance?: number
  interactive?: boolean
}>(), {
  count: 48,
  color: '#b8d5ff',
  linkColor: '#a9c8ff',
  linkDistance: 130,
  interactive: true,
})

interface Particle {
  x: number
  y: number
  vx: number
  vy: number
  radius: number
  alpha: number
}

const canvas = ref<HTMLCanvasElement | null>(null)
let context: CanvasRenderingContext2D | null = null
let width = 0
let height = 0
let dpr = 1
let frame = 0
let resizeObserver: ResizeObserver | null = null
let reducedMotion = false
let particles: Particle[] = []
const pointer = { x: -9999, y: -9999, active: false }

function randomParticle(): Particle {
  return {
    x: Math.random() * width,
    y: Math.random() * height,
    vx: (Math.random() - 0.5) * 0.18,
    vy: (Math.random() - 0.5) * 0.18,
    radius: 0.8 + Math.random() * 1.8,
    alpha: 0.2 + Math.random() * 0.58,
  }
}

function resize() {
  const el = canvas.value
  if (!el) return
  const rect = el.getBoundingClientRect()
  width = rect.width || window.innerWidth
  height = rect.height || window.innerHeight
  dpr = Math.min(window.devicePixelRatio || 1, 2)
  el.width = Math.round(width * dpr)
  el.height = Math.round(height * dpr)
  context = el.getContext('2d')
  context?.setTransform(dpr, 0, 0, dpr, 0, 0)
  particles = Array.from({ length: props.count }, randomParticle)
  if (reducedMotion) draw()
}

function onPointerMove(event: PointerEvent) {
  const el = canvas.value
  if (!el || !props.interactive) return
  const rect = el.getBoundingClientRect()
  pointer.x = event.clientX - rect.left
  pointer.y = event.clientY - rect.top
  pointer.active = pointer.x >= 0 && pointer.y >= 0 && pointer.x <= rect.width && pointer.y <= rect.height
}

function onPointerLeave() {
  pointer.active = false
}

function draw() {
  if (!context) return
  context.clearRect(0, 0, width, height)

  for (const particle of particles) {
    if (!reducedMotion) {
      particle.x += particle.vx
      particle.y += particle.vy
      if (particle.x < -10) particle.x = width + 10
      if (particle.x > width + 10) particle.x = -10
      if (particle.y < -10) particle.y = height + 10
      if (particle.y > height + 10) particle.y = -10

      if (pointer.active) {
        const dx = particle.x - pointer.x
        const dy = particle.y - pointer.y
        const distance = Math.hypot(dx, dy)
        if (distance < 105 && distance > 0) {
          const force = (105 - distance) / 1050
          particle.x += (dx / distance) * force
          particle.y += (dy / distance) * force
        }
      }
    }

    context.beginPath()
    context.arc(particle.x, particle.y, particle.radius, 0, Math.PI * 2)
    context.globalAlpha = particle.alpha
    context.fillStyle = props.color
    context.fill()
  }

  context.lineWidth = 0.7
  for (let i = 0; i < particles.length; i += 1) {
    for (let j = i + 1; j < particles.length; j += 1) {
      const a = particles[i]
      const b = particles[j]
      const distance = Math.hypot(a.x - b.x, a.y - b.y)
      if (distance > props.linkDistance) continue
      context.beginPath()
      context.moveTo(a.x, a.y)
      context.lineTo(b.x, b.y)
      context.globalAlpha = (1 - distance / props.linkDistance) * 0.18
      context.strokeStyle = props.linkColor
      context.stroke()
    }
  }
  context.globalAlpha = 1
}

function animate() {
  draw()
  if (!reducedMotion) frame = window.requestAnimationFrame(animate)
}

onMounted(() => {
  reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  resize()
  window.addEventListener('pointermove', onPointerMove, { passive: true })
  window.addEventListener('pointerleave', onPointerLeave)
  resizeObserver = new ResizeObserver(resize)
  if (canvas.value) resizeObserver.observe(canvas.value)
  animate()
})

onBeforeUnmount(() => {
  window.cancelAnimationFrame(frame)
  window.removeEventListener('pointermove', onPointerMove)
  window.removeEventListener('pointerleave', onPointerLeave)
  resizeObserver?.disconnect()
})
</script>

<style scoped>
.particle-canvas {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
}
</style>
