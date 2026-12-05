<template>
  <div class="time-tool">
    <!-- 时间加减 -->
    <section class="panel">
      <h3>时间加减</h3>

      <div class="field">
        <label>基准时间</label>
        <div class="row">
          <input v-model="baseTime" placeholder="yyyy-MM-dd HH:mm:ss" />
          <button class="btn" @click="fillNow">现在</button>
        </div>
      </div>

      <div class="field">
        <label>偏移量</label>
        <div class="offset-row">
          <select v-model="sign">
            <option value="1">加</option>
            <option value="-1">减</option>
          </select>
          <input v-model.number="offH" type="number" min="0" /> 时
          <input v-model.number="offM" type="number" min="0" /> 分
          <input v-model.number="offS" type="number" min="0" /> 秒
        </div>
      </div>

      <div class="row">
        <button class="btn-primary" @click="calcOffset">计算</button>
      </div>

      <div v-if="offsetResult" class="result-box">
        <div class="result-title">结果时间</div>
        <div class="result-text mono">{{ offsetResult }}</div>
      </div>
      <p v-if="offsetError" class="err">{{ offsetError }}</p>
    </section>

    <!-- 时间戳互转 -->
    <section class="panel">
      <h3>时间戳互转</h3>

      <div class="field field-col">
        <label>时间 → 时间戳</label>
        <div class="row">
          <input v-model="tsInputTime" placeholder="yyyy-MM-dd HH:mm:ss" />
          <button class="btn-primary" @click="toTimestamp">转换</button>
        </div>
        <div v-if="tsResult" class="result-box">
          <div class="result-title">秒级（10 位）</div>
          <div class="result-text mono">{{ tsResult.sec }}</div>
          <div class="result-title">毫秒级（13 位）</div>
          <div class="result-text mono">{{ tsResult.ms }}</div>
        </div>
      </div>

      <div class="field field-col">
        <label>时间戳 → 时间</label>
        <div class="row">
          <input v-model="tsInput" placeholder="秒(10位)或毫秒(13位)" />
          <button class="btn-primary" @click="toDateTime">转换</button>
        </div>
        <div v-if="dtResult" class="result-box">
          <div class="result-title">时间</div>
          <div class="result-text mono">{{ dtResult }}</div>
        </div>
      </div>

      <p v-if="tsError" class="err">{{ tsError }}</p>
    </section>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'

const pad2 = (n: number) => String(n).padStart(2, '0')

function formatDateTime(d: Date): string {
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())} ${pad2(d.getHours())}:${pad2(d.getMinutes())}:${pad2(d.getSeconds())}`
}

function parseDateTime(s: string): Date | null {
  const m = /^(\d{4})-(\d{1,2})-(\d{1,2})[ T](\d{1,2}):(\d{1,2}):(\d{1,2})$/.exec(s.trim())
  if (!m) return null
  const d = new Date(+m[1], +m[2] - 1, +m[3], +m[4], +m[5], +m[6])
  return isNaN(d.getTime()) ? null : d
}

// 时间加减
const baseTime = ref('')
const sign = ref<'1' | '-1'>('1')
const offH = ref(0)
const offM = ref(0)
const offS = ref(0)
const offsetResult = ref('')
const offsetError = ref('')

function fillNow() {
  baseTime.value = formatDateTime(new Date())
}

function calcOffset() {
  offsetError.value = ''
  offsetResult.value = ''
  const base = parseDateTime(baseTime.value)
  if (!base) {
    offsetError.value = '请输入正确的时间，格式 yyyy-MM-dd HH:mm:ss'
    return
  }
  const d = new Date(base.getTime())
  const s = sign.value === '1' ? 1 : -1
  d.setHours(d.getHours() + s * (offH.value || 0))
  d.setMinutes(d.getMinutes() + s * (offM.value || 0))
  d.setSeconds(d.getSeconds() + s * (offS.value || 0))
  offsetResult.value = formatDateTime(d)
}

// 时间戳互转
const tsInputTime = ref('')
const tsResult = ref<{ sec: number; ms: number } | null>(null)
const tsInput = ref('')
const dtResult = ref('')
const tsError = ref('')

function toTimestamp() {
  tsError.value = ''
  tsResult.value = null
  const d = parseDateTime(tsInputTime.value)
  if (!d) {
    tsError.value = '请输入正确的时间，格式 yyyy-MM-dd HH:mm:ss'
    return
  }
  const ms = d.getTime()
  tsResult.value = { sec: Math.floor(ms / 1000), ms }
}

function toDateTime() {
  tsError.value = ''
  dtResult.value = ''
  const raw = tsInput.value.trim()
  if (!/^\d{10,13}$/.test(raw)) {
    tsError.value = '请输入 10 位（秒）或 13 位（毫秒）时间戳'
    return
  }
  const n = Number(raw)
  const d = new Date(raw.length === 10 ? n * 1000 : n)
  if (isNaN(d.getTime())) {
    tsError.value = '时间戳无效'
    return
  }
  dtResult.value = formatDateTime(d)
}
</script>

<style scoped>
.time-tool {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.panel {
  background: #ffffff;
  border-radius: 14px;
  padding: 24px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.04);
}

.panel h3 {
  font-size: 16px;
  font-weight: 500;
  color: #1f2329;
  margin-bottom: 18px;
}

.field {
  margin-bottom: 16px;
}

.field > label {
  display: block;
  font-size: 14px;
  color: #5c6370;
  margin-bottom: 8px;
}

.row {
  display: flex;
  gap: 10px;
}

.row input {
  flex: 1;
  min-width: 0;
  padding: 11px 14px;
  border: 1px solid #d0d5dc;
  border-radius: 8px;
  font-size: 14px;
  outline: none;
}

.row input:focus {
  border-color: #3b82f6;
}

.offset-row {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  color: #5c6370;
  flex-wrap: wrap;
}

.offset-row select {
  padding: 10px 12px;
  border: 1px solid #d0d5dc;
  border-radius: 8px;
  font-size: 14px;
  outline: none;
}

.offset-row input {
  width: 72px;
  padding: 9px 10px;
  border: 1px solid #d0d5dc;
  border-radius: 8px;
  font-size: 14px;
  text-align: center;
  outline: none;
}

.btn {
  padding: 10px 18px;
  border: 1px solid #c8cdd4;
  border-radius: 8px;
  background: #f5f7fa;
  color: #2f3540;
  font-size: 14px;
  cursor: pointer;
  white-space: nowrap;
}

.btn-primary {
  padding: 11px 24px;
  border: none;
  border-radius: 8px;
  background: #3b82f6;
  color: #ffffff;
  font-size: 15px;
  cursor: pointer;
}

.btn-primary:hover {
  background: #2563eb;
}

.result-box {
  margin-top: 16px;
  padding: 16px;
  background: #f0f7ff;
  border-radius: 10px;
}

.result-title {
  font-size: 13px;
  color: #5c6370;
  margin-bottom: 4px;
}

.result-text {
  font-size: 16px;
  color: #1f2329;
  margin-bottom: 8px;
}

.mono {
  font-family: 'SFMono-Regular', Consolas, monospace;
  word-break: break-all;
}

.err {
  margin-top: 12px;
  color: #d64545;
  font-size: 14px;
}

@media (max-width: 640px) {
  .row {
    flex-direction: column;
  }
}
</style>
