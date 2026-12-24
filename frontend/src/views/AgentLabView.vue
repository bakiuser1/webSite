<template>
  <div class="lab lab-page">
    <ModuleBackdrop />
    <header class="top">
      <div><span class="eyebrow">LEARNING SANDBOX</span><h1>Agent 实验室</h1></div>
      <span class="badge">● 模拟实验 · 不调用真实模型</span>
    </header>
    <main class="layout">
      <aside class="panel config">
        <div class="panel-head"><div><h2>实验配置</h2><p>调整选项，观察 Agent 流程和指标的模拟变化</p></div><button class="text-btn" @click="reset">重置</button></div>
        <label>模型<select v-model="cfg.model"><option value="fast">快速模型</option><option value="balanced">平衡模型</option><option value="reasoning">推理模型</option></select></label>
        <div class="grid2">
          <label>温度 <b>{{ cfg.temperature.toFixed(1) }}</b><input v-model.number="cfg.temperature" type="range" min="0" max="1" step="0.1"></label>
          <label>最大 Token <b>{{ cfg.maxTokens }}</b><input v-model.number="cfg.maxTokens" type="range" min="256" max="4096" step="256"></label>
        </div>
        <label>系统提示词<select v-model="cfg.prompt"><option value="precise">精确回答 v2</option><option value="concise">简洁回答 v1</option><option value="reasoning">分步推理 v3</option></select></label>
        <h3>能力开关</h3>
        <label v-for="item in toggleItems" :key="item.key" class="toggle"><span><strong>{{ item.label }}</strong><small>{{ item.help }}</small></span><input v-model="cfg[item.key]" type="checkbox"><i></i></label>
        <label>单次成本预算<div class="budget"><input v-model.number="cfg.budget" type="number" min="0.01" max="10" step="0.01"><span>USD</span></div></label>
        <button class="run" :disabled="running" @click="run">{{ running ? '模拟运行中…' : '▶ 执行模拟实验' }}</button>
        <small class="hint">本页面只用前端规则生成结果，不会发起 API 请求。</small>
      </aside>
      <section class="results">
        <div class="result-head"><div><span class="eyebrow">RUN #{{ runCount }}</span><h2>流程观测</h2></div><span v-if="ran" class="done">✓ 已完成</span></div>
        <div class="metrics"><div v-for="m in metrics" :key="m.label" class="metric"><span>{{ m.label }}</span><strong>{{ m.value }}</strong><small>{{ m.note }}</small></div></div>
        <div class="panel timeline-card">
          <div class="timeline-head"><h3>Agent 执行时间线</h3><span>{{ ran ? '本次模拟' : '等待执行' }}</span></div>
          <div v-if="!ran" class="empty"><div>⌁</div><p>调整左侧参数后点击执行</p><small>你会看到分类、检索、权限、工具、生成和评估流程</small></div>
          <ol v-else class="timeline"><li v-for="step in steps" :key="step.name"><span class="dot">✓</span><div><b>{{ step.name }} <em>{{ step.duration }}ms</em></b><p>{{ step.detail }}</p></div></li></ol>
        </div>
        <div v-if="ran" class="insight"><b>✦ 实验观察</b><span>{{ insight }}</span></div>
      </section>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import ModuleBackdrop from '../components/ModuleBackdrop.vue'
type ToggleKey = 'rag' | 'rerank' | 'tools' | 'auth' | 'cache'
const toggleItems: { key: ToggleKey; label: string; help: string }[] = [
  { key: 'rag', label: 'RAG 检索', help: '注入相关知识片段' }, { key: 'rerank', label: '重排检索结果', help: '提高片段相关性' },
  { key: 'tools', label: '工具调用', help: '允许 Agent 规划工具步骤' }, { key: 'auth', label: '权限检查', help: '按用户身份过滤数据' },
  { key: 'cache', label: '语义缓存', help: '复用相似请求结果' },
]
const defaults = { model: 'balanced', temperature: 0.3, maxTokens: 1024, prompt: 'precise', rag: true, rerank: false, tools: true, auth: true, cache: false, budget: 0.25 }
const cfg = reactive({ ...defaults })
const ran = ref(false); const running = ref(false); const runCount = ref(0)
const steps = ref<{ name: string; duration: number; detail: string }[]>([])
const metrics = computed(() => {
  const modelBias = cfg.model === 'reasoning' ? 18 : cfg.model === 'fast' ? -12 : 0
  const latency = 820 + modelBias + (cfg.rag ? 180 : 0) + (cfg.rerank ? 120 : 0) + (cfg.tools ? 140 : 0) - (cfg.cache ? 360 : 0)
  const tokens = Math.min(cfg.maxTokens, 420 + (cfg.rag ? 260 : 0) + (cfg.tools ? 120 : 0))
  const cost = ((tokens / 1000) * (cfg.model === 'reasoning' ? 0.012 : 0.004)).toFixed(3)
  const quality = Math.min(99, 72 + (cfg.rag ? 12 : 0) + (cfg.rerank ? 6 : 0) + (cfg.auth ? 3 : 0) + (cfg.prompt === 'reasoning' ? 4 : 0))
  return [{ label: '模拟质量', value: quality + '%', note: '答案相关性' }, { label: '预计延迟', value: latency + 'ms', note: '端到端' }, { label: 'Token 用量', value: String(tokens), note: '输入 + 输出' }, { label: '估算成本', value: '$' + cost, note: '预算 $' + cfg.budget.toFixed(2) }]
})
const insight = computed(() => cfg.cache ? '开启缓存后延迟明显下降，适合重复问题，但首次请求仍需完整执行。' : cfg.rerank ? '重排增加处理时间，但模拟质量提升，适合对准确率要求更高的知识问答。' : '可以打开 RAG 或重排，对比质量与延迟的变化。')
function reset() { Object.assign(cfg, defaults); ran.value = false; steps.value = [] }
function run() {
  if (running.value) return
  running.value = true; runCount.value++
  const retrieval = cfg.rag ? '召回 ' + (cfg.rerank ? '8 个并重排为 4 个' : '5 个') + '知识片段' : '跳过检索，使用对话上下文'
  steps.value = [
    { name: '请求分类', duration: 42, detail: '识别为知识问答 · 置信度 0.94' },
    { name: '知识检索', duration: cfg.rag ? 180 : 4, detail: retrieval },
    { name: '权限检查', duration: cfg.auth ? 36 : 0, detail: cfg.auth ? '通过 · tenant:user-001 可访问全部片段' : '已关闭（实验模式）' },
    { name: '工具规划', duration: cfg.tools ? 140 : 2, detail: cfg.tools ? '选择 read_project_context · 参数校验通过' : '无需工具调用' },
    { name: '生成回答', duration: cfg.model === 'reasoning' ? 410 : 280, detail: '使用模型 · 温度 ' + cfg.temperature.toFixed(1) },
    { name: '结果评估', duration: 56, detail: '引用完整 · 安全策略通过 · 预算未超出' },
  ]
  window.setTimeout(() => { ran.value = true; running.value = false }, 350)
}
</script>

<style scoped>
.lab{min-height:100vh;background:#f4f7fb;color:#172033;padding:28px 5vw 48px}.top{display:flex;align-items:center;gap:18px;max-width:1220px;margin:0 auto 28px}.top h1{font-size:27px}.top .badge{margin-left:auto;background:#e8f7ef;color:#198754;padding:8px 13px;border-radius:18px;font-size:13px}.layout{max-width:1220px;margin:auto;display:grid;grid-template-columns:370px 1fr;gap:22px}.panel,.metric,.insight{background:#fff;border:1px solid #e4eaf2;border-radius:16px;box-shadow:0 8px 28px #1f3a5d08}.config{padding:24px}.panel-head,.result-head,.timeline-head{display:flex;justify-content:space-between;align-items:start}.panel-head h2,.result-head h2{font-size:20px}.panel-head p{font-size:13px;color:#8190a7;margin-top:5px}.text-btn{border:0;background:none;color:#5b7fc1;cursor:pointer}.config label{display:block;font-size:13px;color:#53627a;margin:18px 0}.config select,.budget input{width:100%;padding:10px;border:1px solid #dce3ee;border-radius:8px;background:#fff;margin-top:7px}.grid2{display:grid;grid-template-columns:1fr 1fr;gap:14px}.grid2 b{float:right;color:#5b7fc1}.grid2 input{width:100%;accent-color:#5b7fc1}.config h3{font-size:12px;color:#94a0b2;border-top:1px solid #edf0f5;padding-top:18px}.toggle{display:flex!important;justify-content:space-between;align-items:center;margin:13px 0!important}.toggle strong,.toggle small{display:block}.toggle strong{color:#344158;font-size:14px}.toggle small{font-size:12px;color:#95a0b1;margin-top:3px}.toggle input{display:none}.toggle i{width:38px;height:21px;border-radius:20px;background:#dbe2ec;position:relative}.toggle i:after{content:'';position:absolute;width:17px;height:17px;background:#fff;border-radius:50%;top:2px;left:2px;transition:.2s}.toggle input:checked+i{background:#5b7fc1}.toggle input:checked+i:after{left:19px}.budget{display:flex;gap:8px}.budget input{margin:0}.budget span{padding:10px;background:#f1f4f8;border-radius:8px}.run{width:100%;padding:12px;border:0;border-radius:9px;background:#426db3;color:#fff;font-weight:600;cursor:pointer}.run:disabled{opacity:.6}.hint{display:block;font-size:11px;color:#9aa6b8;text-align:center;margin-top:12px}.results{min-width:0}.done{color:#198754;font-size:13px}.metrics{display:grid;grid-template-columns:repeat(4,1fr);gap:12px;margin:18px 0}.metric{padding:15px}.metric span,.metric small{display:block;color:#8491a5;font-size:12px}.metric strong{display:block;font-size:23px;margin:7px 0 4px;color:#284c85}.timeline-card{padding:22px;min-height:370px}.timeline-head{border-bottom:1px solid #edf0f5;padding-bottom:15px}.timeline-head h3{font-size:16px}.timeline-head span{font-size:12px;color:#99a5b5}.empty{text-align:center;padding:78px 20px;color:#8d9aae}.empty div{font-size:38px;color:#afc2df;margin-bottom:12px}.empty p{font-weight:600;color:#65748a}.empty small{font-size:12px}.timeline{list-style:none;padding:20px 6px}.timeline li{display:flex;gap:14px;position:relative;padding-bottom:22px}.timeline li:not(:last-child):before{content:'';position:absolute;left:10px;top:22px;bottom:0;border-left:1px dashed #cbd7e8}.dot{z-index:1;width:21px;height:21px;border-radius:50%;background:#dff4e8;color:#26965b;text-align:center;font-size:13px;line-height:21px}.timeline b{font-size:14px}.timeline em{font-style:normal;color:#9aa6b8;font-size:11px;margin-left:8px}.timeline p{font-size:12px;color:#77869a;margin-top:4px}.insight{margin-top:16px;padding:16px;background:#f1f6ff;border-color:#dbe8fb;color:#526b90}.insight b{font-size:13px;margin-right:10px}.insight span{font-size:12px}@media(max-width:850px){.layout{grid-template-columns:1fr}.metrics{grid-template-columns:repeat(2,1fr)}.top{align-items:flex-start;gap:12px;flex-wrap:wrap}.top .badge{margin-left:0}}
</style>

<style scoped>
.lab-page { position: relative; isolation: isolate; background: transparent; color: #25385f; }
.lab-page > .top, .lab-page > .layout { position: relative; z-index: 1; }
.lab-page > .top { padding: 16px 20px; border: 1px solid rgba(177, 199, 235, .72); border-radius: 16px; background: rgba(255, 255, 255, .72); box-shadow: 0 12px 30px rgba(56, 78, 125, .08); backdrop-filter: blur(14px); }
.lab-page > .top h1, .lab-page .panel-head h2, .lab-page .result-head h2 { color: #2c4068; }
.lab-page .panel, .lab-page .metric, .lab-page .insight { border-color: rgba(190, 204, 231, .72); background: rgba(255, 255, 255, .78); box-shadow: 0 12px 28px rgba(56, 78, 125, .07); backdrop-filter: blur(14px); }
.lab-page .config select, .lab-page .budget input { border-color: #d5deef; background: rgba(255, 255, 255, .88); }
.lab-page .run { background: linear-gradient(135deg, #5d7bd7, #675dcb); box-shadow: 0 7px 16px rgba(80, 103, 193, .18); }
.lab-page .run:hover:not(:disabled) { background: linear-gradient(135deg, #5270d0, #5d54bd); }
.lab-page .metric strong { color: #5269b9; }
.lab-page .insight { background: rgba(239, 244, 255, .82); }
</style>
