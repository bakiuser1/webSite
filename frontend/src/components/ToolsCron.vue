<template>
  <div class="cron-tool">
    <!-- 模式切换 -->
    <div class="mode-switch">
      <button :class="{ active: mode === 'toText' }" @click="mode = 'toText'">表达式 → 描述</button>
      <button :class="{ active: mode === 'toCron' }" @click="mode = 'toCron'">配置 → 表达式</button>
    </div>

    <!-- 模式一：Cron → 可读描述 -->
    <section v-if="mode === 'toText'" class="panel">
      <label class="panel-label">Cron 表达式</label>
      <div class="row">
        <input v-model="exprInput" placeholder="例如：0 30 9 * * MON-FRI" @keyup.enter="parseCron" />
        <button class="btn-primary" @click="parseCron">转换</button>
      </div>
      <div class="examples">
        <span>示例：</span>
        <button v-for="e in examples" :key="e" @click="exprInput = e; parseCron()">{{ e }}</button>
      </div>

      <div v-if="descResult" class="result-box">
        <div class="result-title">可读描述</div>
        <div class="result-text">{{ descResult }}</div>
      </div>
      <p v-if="exprError" class="err">{{ exprError }}</p>
    </section>

    <!-- 模式二：配置 → Cron -->
    <section v-else class="panel">
      <div class="field">
        <label>执行频率</label>
        <select v-model="cfg.freq">
          <option v-for="(label, val) in freqOptions" :key="val" :value="val">{{ label }}</option>
        </select>
      </div>

      <div v-if="showTime" class="field">
        <label>执行时间</label>
        <div class="time-grid">
          <input v-model.number="cfg.hour" type="number" min="0" max="23" /> 时
          <input v-model.number="cfg.minute" type="number" min="0" max="59" /> 分
          <input v-model.number="cfg.second" type="number" min="0" max="59" /> 秒
        </div>
      </div>

      <div v-if="cfg.freq === 'week'" class="field">
        <label>星期</label>
        <div class="week-group">
          <button
            v-for="w in weekOptions"
            :key="w.value"
            type="button"
            :class="{ picked: cfg.weeks.includes(w.value) }"
            @click="toggleWeek(w.value)"
          >{{ w.label }}</button>
        </div>
      </div>

      <div v-if="cfg.freq === 'month'" class="field">
        <label>每月几号</label>
        <input v-model.number="cfg.day" type="number" min="1" max="31" class="narrow" />
      </div>

      <div class="row">
        <button class="btn-primary" @click="buildCronExpr">生成表达式</button>
      </div>

      <div v-if="cronResult" class="result-box">
        <div class="result-title">Cron 表达式</div>
        <div class="result-text mono">{{ cronResult }}</div>
        <button class="btn" @click="copyCron">复制</button>
      </div>
      <p v-if="buildError" class="err">{{ buildError }}</p>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'

// ===== Cron 工具函数 =====
const pad = (n: string | number) => String(n).padStart(2, '0')
const isNum = (x: string) => /^\d+$/.test(x)

const WEEK_CN: Record<string, string> = {
  MON: '一', TUE: '二', WED: '三', THU: '四', FRI: '五', SAT: '六', SUN: '日',
  '1': '日', '2': '一', '3': '二', '4': '三', '5': '四', '6': '五', '7': '六',
}

function weekCN(w: string): string {
  return WEEK_CN[w.toUpperCase()] ?? w
}

function weekDesc(w: string): string {
  if (w.includes('-')) {
    const [a, b] = w.split('-')
    return `周${weekCN(a)}至周${weekCN(b)}`
  }
  if (w.includes(',')) {
    return w.split(',').map((x) => `周${weekCN(x)}`).join('、')
  }
  return `周${weekCN(w)}`
}

function descField(x: string): string {
  if (x === '*' || x === '?') return '任意'
  if (x.startsWith('*/')) return `每 ${x.slice(2)} 次`
  if (x.includes('-')) return x.replace('-', ' 至 ')
  return x.replace(/,/g, '、')
}

function cronToText(expr: string): string {
  const parts = expr.trim().split(/\s+/)
  if (parts.length !== 5 && parts.length !== 6) {
    throw new Error('表达式应为 5 段（分 时 日 月 周）或 6 段（秒 分 时 日 月 周）')
  }
  const f = parts.length === 6 ? parts : ['0', ...parts]
  const [sec, min, hour, day, month, week] = f
  if (!f.every((x) => /^[0-9A-Za-z*,?/\-]+$/.test(x))) {
    throw new Error('表达式包含非法字符')
  }
  const t = () => `${pad(hour)}:${pad(min)}:${pad(sec)}`

  if (sec === '*' && min === '*' && hour === '*') return '每秒执行'
  if (sec.startsWith('*/')) return `每 ${sec.slice(2)} 秒执行`
  if (min.startsWith('*/') && hour === '*') return `每 ${min.slice(2)} 分钟执行`
  if (hour.startsWith('*/') && min === '0') return `每 ${hour.slice(2)} 小时执行`
  if (min === '*' && hour === '*' && (sec === '0' || sec === '*')) return '每分钟执行'
  if (hour === '*' && min === '0' && sec === '0') return '每小时执行'

  const dayWild = day === '*' || day === '?'
  const weekWild = week === '*' || week === '?'

  if (dayWild && weekWild && isNum(hour) && isNum(min)) {
    return `每天 ${t()} 执行`
  }
  if (dayWild && !weekWild) {
    return `${weekDesc(week)} ${t()} 执行`
  }
  if (!dayWild && weekWild) {
    if (isNum(month)) {
      return `每年 ${Number(month)} 月 ${day === 'L' ? '最后一天' : `${Number(day)} 号`} ${t()} 执行`
    }
    if (day === 'L') return `每月最后一天 ${t()} 执行`
    if (isNum(day)) return `每月 ${Number(day)} 号 ${t()} 执行`
  }

  return [
    `秒 ${descField(sec)}`, `分 ${descField(min)}`, `时 ${descField(hour)}`,
    `日 ${descField(day)}`, `月 ${descField(month)}`, `周 ${week === '?' ? '不限' : descField(week)}`,
  ].join('，') + ' 执行'
}

interface CronConfig {
  freq: string
  hour: number
  minute: number
  second: number
  weeks: string[]
  day: number
}

function buildCron(cfg: CronConfig): string {
  switch (cfg.freq) {
    case 'second': return '* * * * * ?'
    case 'minute': return '0 * * * * ?'
    case 'hour': return '0 0 * * * ?'
    case 'day': return `${cfg.second} ${cfg.minute} ${cfg.hour} * * ?`
    case 'week': return `${cfg.second} ${cfg.minute} ${cfg.hour} ? * ${cfg.weeks.join(',')}`
    case 'month': return `${cfg.second} ${cfg.minute} ${cfg.hour} ${cfg.day} * ?`
    default: throw new Error('未知频率')
  }
}

// ===== 组件状态 =====
const mode = ref<'toText' | 'toCron'>('toText')
const exprInput = ref('')
const exprError = ref('')
const descResult = ref('')
const examples = ['0 30 9 * * MON-FRI', '0 0 12 * * ?', '*/5 * * * * ?', '0 0 0 1 * ?']

const freqOptions: Record<string, string> = {
  second: '每秒', minute: '每分钟', hour: '每小时', day: '每天', week: '每周', month: '每月',
}
const weekOptions = [
  { value: 'MON', label: '周一' }, { value: 'TUE', label: '周二' }, { value: 'WED', label: '周三' },
  { value: 'THU', label: '周四' }, { value: 'FRI', label: '周五' }, { value: 'SAT', label: '周六' },
  { value: 'SUN', label: '周日' },
]
const cfg = reactive<CronConfig>({ freq: 'day', hour: 12, minute: 0, second: 0, weeks: ['MON', 'TUE', 'WED', 'THU', 'FRI'], day: 1 })
const cronResult = ref('')
const buildError = ref('')

const showTime = computed(() => ['day', 'week', 'month'].includes(cfg.freq))

function parseCron() {
  exprError.value = ''
  descResult.value = ''
  if (!exprInput.value.trim()) {
    exprError.value = '请输入 Cron 表达式'
    return
  }
  try {
    descResult.value = cronToText(exprInput.value)
  } catch (e) {
    exprError.value = (e as Error).message
  }
}

function toggleWeek(v: string) {
  const i = cfg.weeks.indexOf(v)
  if (i >= 0) cfg.weeks.splice(i, 1)
  else cfg.weeks.push(v)
}

function buildCronExpr() {
  buildError.value = ''
  cronResult.value = ''
  try {
    if (cfg.freq === 'week' && cfg.weeks.length === 0) throw new Error('请至少选择一个星期')
    if (cfg.freq === 'month' && (cfg.day < 1 || cfg.day > 31)) throw new Error('日期需在 1-31 之间')
    cronResult.value = buildCron(cfg)
  } catch (e) {
    buildError.value = (e as Error).message
  }
}

async function copyCron() {
  try {
    await navigator.clipboard.writeText(cronResult.value)
  } catch {
    /* 忽略剪贴板失败 */
  }
}
</script>

<style scoped>
.cron-tool {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.mode-switch {
  display: flex;
  gap: 8px;
}

.mode-switch button {
  flex: 1;
  padding: 10px;
  border: 1px solid #d0d5dc;
  border-radius: 8px;
  background: #ffffff;
  font-size: 14px;
  color: #5c6370;
  cursor: pointer;
}

.mode-switch button.active {
  background: #2563eb;
  border-color: #2563eb;
  color: #ffffff;
}

.panel {
  background: #ffffff;
  border-radius: 14px;
  padding: 24px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.04);
}

.panel-label {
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

.examples {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 12px;
  font-size: 13px;
  color: #8a929d;
}

.examples button {
  border: none;
  background: #f0f4f9;
  color: #4b5059;
  padding: 4px 10px;
  border-radius: 6px;
  font-size: 13px;
  cursor: pointer;
}

.examples button:hover {
  background: #e2e8f0;
}

.field {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 16px;
}

.field > label {
  flex: 0 0 76px;
  font-size: 14px;
  color: #5c6370;
}

.field select,
.field input.narrow {
  padding: 10px 12px;
  border: 1px solid #d0d5dc;
  border-radius: 8px;
  font-size: 14px;
  outline: none;
}

.field input.narrow {
  width: 100px;
}

.time-grid {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  color: #5c6370;
}

.time-grid input {
  width: 60px;
  padding: 9px 10px;
  border: 1px solid #d0d5dc;
  border-radius: 8px;
  font-size: 14px;
  text-align: center;
  outline: none;
}

.week-group {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.week-group button {
  padding: 7px 14px;
  border: 1px solid #d0d5dc;
  border-radius: 8px;
  background: #ffffff;
  font-size: 14px;
  color: #4b5059;
  cursor: pointer;
}

.week-group button.picked {
  background: #2563eb;
  border-color: #2563eb;
  color: #ffffff;
}

.btn {
  padding: 9px 18px;
  border: 1px solid #c8cdd4;
  border-radius: 8px;
  background: #f5f7fa;
  color: #2f3540;
  font-size: 14px;
  cursor: pointer;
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
  margin-top: 18px;
  padding: 16px;
  background: #f0f7ff;
  border-radius: 10px;
}

.result-title {
  font-size: 13px;
  color: #5c6370;
  margin-bottom: 6px;
}

.result-text {
  font-size: 16px;
  color: #1f2329;
  line-height: 1.5;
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
  .field {
    flex-direction: column;
    align-items: stretch;
    gap: 8px;
  }
  .field > label {
    flex: none;
  }
  .row {
    flex-direction: column;
  }
}
</style>
