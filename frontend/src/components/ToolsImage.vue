<template>
  <div
    class="image-tool" :class="{ dragging }"
    @dragover.prevent="dragging = !!$event.dataTransfer?.types.includes('Files')" @dragleave="dragging = false"
    @drop.prevent="dragging = false; choose($event.dataTransfer?.files[0])"
  >
    <div class="tool-heading">
      <div>
        <h2>图片压缩</h2>
        <p>调整画质和尺寸，对比压缩前后的清晰度和文件大小</p>
      </div>
    </div>
    <input ref="picker" hidden type="file" accept="image/jpeg,image/png,image/webp,.webp" @change="pickFile" />
    <button v-if="!original" class="drop-zone" type="button" aria-label="选择图片" @click="picker?.click()">
      <svg width="94" height="74" viewBox="0 0 94 74" fill="none" aria-hidden="true">
        <g stroke-linecap="round" stroke-linejoin="round" stroke-width="2">
          <path d="M12 33H4m10-6-5-4m69-10 4-7m1 13 7-2" stroke="#93b9ff" />
          <rect x="28" y="8" width="51" height="42" rx="6" transform="rotate(12 28 8)" fill="#dbeafe" stroke="#76a8fa" />
          <g transform="rotate(-8 44 40)" stroke="#3978ed">
            <rect x="16" y="18" width="56" height="44" rx="6" fill="white" />
            <circle cx="31" cy="31" r="4" fill="#bfdbfe" />
            <path d="M16 51 29 40q2-2 4 0l7 7 14-15q2-2 4 0l14 15v9q0 6-6 6H22q-6 0-6-6Z" fill="#bfdbfe" />
          </g>
          <circle cx="70" cy="54" r="13" fill="#2563eb" stroke="white" stroke-width="3" />
          <path d="M65 54h10m-5-5v10" stroke="white" />
        </g>
      </svg>
      <strong>{{ file ? '正在读取图片…' : '拖入图片，或直接粘贴' }}</strong>
      <span>支持 JPG、PNG 和 WebP，动图仅保留首帧</span>
      <span class="tool-btn primary">选择图片</span>
    </button>

    <template v-else-if="file">
      <div class="previews">
        <figure>
          <img :src="original.src" alt="原图预览" />
          <figcaption>
            <strong>原图</strong>
            {{ size(file.size) }} · {{ original.naturalWidth }} × {{ original.naturalHeight }}
          </figcaption>
        </figure>
        <figure aria-live="polite">
          <img v-if="result" :src="result.url" alt="压缩效果预览" />
          <div v-else class="pending">{{ error ? '无法生成预览' : '正在压缩…' }}</div>
          <figcaption>
            <strong>压缩后</strong>
            <template v-if="result">
              {{ size(result.size) }} · {{ result.width }} × {{ result.height }}
              <span v-if="saving" :class="saving > 0 ? 'saved' : 'larger'">
                {{ saving > 0 ? '减少' : '增大' }} {{ Math.abs(saving) }}%
              </span>
              <span v-else>大小相近</span>
            </template>
          </figcaption>
        </figure>
      </div>
      <div class="settings">
        <label>输出格式
          <select v-model="format" class="tool-select">
            <option value="image/webp">WebP</option>
            <option value="image/jpeg">JPEG（白底）</option>
          </select>
        </label>
        <label>最长边
          <select v-model="maxSide" class="tool-select">
            <option :value="0">保持原尺寸</option>
            <option v-for="n in [4096, 2560, 1920, 1280, 960, 640]" :key="n" :value="n">{{ n }} px</option>
          </select>
        </label>
        <label class="quality">
          <span>画质 <b>{{ quality }}%</b></span>
          <input v-model.number="quality" type="range" min="1" max="100" />
        </label>
      </div>
      <div class="actions">
        <button class="tool-btn" type="button" @click="picker?.click()">更换图片</button>
        <button class="tool-btn ghost" type="button" @click="file = undefined; fileError = ''">移除</button>
        <a v-if="result" class="tool-btn primary" :href="result.url" :download="downloadName">
          <ToolIcon name="download" />
          下载图片
        </a>
        <button v-else class="tool-btn primary" type="button" disabled>下载图片</button>
      </div>
    </template>
    <p v-if="fileError || error" class="tool-error" role="alert">{{ fileError || error }}</p>
  </div>
</template>

<script setup lang="ts">
import { computed, onActivated, onDeactivated, ref, shallowRef, watch } from 'vue'
import ToolIcon from './tools/ToolIcon.vue'

const picker = ref<HTMLInputElement>()
const dragging = ref(false)
const file = shallowRef<File>()
const original = shallowRef<HTMLImageElement>()
const result = shallowRef<{ url: string; size: number; width: number; height: number }>()
const fileError = ref('')
const error = ref('')
const quality = ref(80)
const maxSide = ref(0)
const format = ref('image/webp')
const downloadName = computed(() => {
  const name = file.value?.name.replace(/\.[^.]+$/, '') || 'image'
  return `${name}-compressed.${format.value === 'image/webp' ? 'webp' : 'jpg'}`
})
const saving = computed(() => file.value && result.value
  ? Math.round((1 - result.value.size / file.value.size) * 1000) / 10 : 0)

function size(bytes: number) {
  if (bytes < 1024) return `${bytes} B`
  return bytes < 1048576 ? `${(bytes / 1024).toFixed(1)} KB` : `${(bytes / 1048576).toFixed(2)} MB`
}

function pickFile(event: Event) {
  const input = event.target as HTMLInputElement
  choose(input.files?.[0])
  input.value = ''
}

function choose(next?: File) {
  if (!next) return
  const supported = next.type
    ? ['image/jpeg', 'image/png', 'image/webp'].includes(next.type)
    : /\.(jpe?g|png|webp)$/i.test(next.name)
  if (!supported) {
    fileError.value = '请选择 JPG、PNG 或 WebP 图片。'
    return
  }
  fileError.value = ''
  file.value = next
}

function paste(event: ClipboardEvent) {
  const image = Array.from(event.clipboardData?.files ?? []).find(f => f.type.startsWith('image/'))
  if (image) choose(image)
}

onActivated(() => window.addEventListener('paste', paste))
onDeactivated(() => {
  window.removeEventListener('paste', paste)
  dragging.value = false
})

watch(file, async (selected, _, onCleanup) => {
  original.value = undefined
  if (!selected) return
  const image = new Image()
  image.src = URL.createObjectURL(selected)
  onCleanup(() => URL.revokeObjectURL(image.src))
  try {
    await image.decode()
    if (file.value === selected) original.value = image
  } catch {
    if (file.value !== selected) return
    file.value = undefined
    fileError.value = '图片读取失败，请检查文件是否完整。'
  }
})

// 拖动画质滑块时只编码最后一次设置，并丢弃已经开始但过期的编码结果。
watch([original, format, quality, maxSide], ([image, mime, percent, limit], _, onCleanup) => {
  result.value = undefined
  error.value = ''
  if (!image) return
  let cancelled = false
  const timer = window.setTimeout(() => {
    const scale = limit ? Math.min(1, limit / Math.max(image.naturalWidth, image.naturalHeight)) : 1
    const canvas = document.createElement('canvas')
    canvas.width = Math.max(1, Math.round(image.naturalWidth * scale))
    canvas.height = Math.max(1, Math.round(image.naturalHeight * scale))
    const { width, height } = canvas
    const failure = '压缩失败，请调小最长边或更换图片。'
    try {
      const context = canvas.getContext('2d')
      if (!context) throw new Error(failure)
      if (mime === 'image/jpeg') {
        context.fillStyle = '#fff'
        context.fillRect(0, 0, width, height)
      }
      context.imageSmoothingQuality = 'high'
      context.drawImage(image, 0, 0, width, height)
      canvas.toBlob(blob => {
        if (cancelled) return
        if (!blob) error.value = failure
        else if (blob.type !== mime) error.value = '浏览器不支持此格式，请改用其他输出格式。'
        else result.value = { url: URL.createObjectURL(blob), size: blob.size, width, height }
      }, mime, percent / 100)
    } catch {
      error.value = failure
    }
  }, 180)
  onCleanup(() => {
    clearTimeout(timer)
    cancelled = true
    if (result.value) URL.revokeObjectURL(result.value.url)
  })
})
</script>

<style scoped>
.image-tool { position: relative; color: #18243b; font-size: 14px; }
.dragging > * { pointer-events: none; }
.dragging::after {
  content: '松开即可放入图片';
  position: absolute;
  inset: 0;
  pointer-events: none;
  display: grid;
  place-items: center;
  color: #2563eb;
  background: #eff6fff2;
  border: 2px dashed #60a5fa;
  border-radius: 12px;
}
.drop-zone {
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 44px 12px;
  border-radius: 12px;
  border: 1.5px dashed #adc8f6;
  background: #f7faff;
  color: #64748b;
  font: inherit;
  font-size: 13px;
  cursor: pointer;
}
.drop-zone:hover { border-color: #508dfa; background: #f0f6ff; }
.drop-zone strong { margin-top: 8px; font-size: 16px; font-weight: 600; color: #18243b; }
.drop-zone .tool-btn { margin-top: 12px; padding-inline: 24px; }
.previews, .settings { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; }
figure { border: 1px solid #dce3ed; border-radius: 8px; overflow: hidden; }
figure img, .pending {
  display: grid;
  place-items: center;
  width: 100%;
  height: clamp(150px, 21vw, 248px);
  object-fit: contain;
  background: #f5f7fa;
  color: #64748b;
}
figcaption, .actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
figcaption { padding: 12px; font-size: 13px; color: #64748b; }
figcaption strong { font-weight: 600; color: #18243b; }
.saved { color: #047857; }
.larger { color: #b45309; }
.settings { margin: 20px 0; grid-template-columns: 1fr 1fr 2fr; }
label { display: grid; grid-template-rows: auto 36px; gap: 6px; min-width: 0; }
select, input { width: 100%; min-width: 0; accent-color: #2563eb; }
.quality span { display: flex; justify-content: space-between; }
.quality b { color: #2563eb; }
.actions .primary { margin-left: auto; text-decoration: none; }
.tool-error { margin-top: 12px; }
@media (max-width: 680px) {
  .previews { grid-template-columns: 1fr; gap: 10px; }
  .settings { grid-template-columns: 1fr 1fr; gap: 10px; margin: 14px 0; }
  .quality { grid-column: 1 / -1; }
}
@media (max-width: 390px) {
  .actions .primary { width: 100%; }
}
</style>
