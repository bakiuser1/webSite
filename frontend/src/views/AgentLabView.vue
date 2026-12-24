<template>
  <div class="lab-page">
    <div class="lab-particles" aria-hidden="true">
      <ParticleField :count="42" color="#91aaff" link-color="#7e93e8" :link-distance="150" />
    </div>
    <div class="lab-gradient lab-gradient--one" aria-hidden="true"></div>
    <div class="lab-gradient lab-gradient--two" aria-hidden="true"></div>
    <div class="scroll-progress" :style="{ width: `${scrollProgress}%` }" aria-hidden="true"></div>
    <header class="lab-topbar">
      <div class="brand-wrap">
        <span class="brand-mark">A</span>
        <div>
          <div class="brand-title">Agent 学习实验室</div>
          <div class="brand-subtitle">把一次回答拆成可观察的行动循环</div>
        </div>
      </div>
      <div class="top-meta">
        <span class="mode-badge"><span class="mode-dot"></span>演示模式</span>
        <span class="top-hint">不调用 API · 适合先理解原理</span>
      </div>
    </header>

    <main class="lab-main">
      <section class="intro">
        <div>
          <p class="eyebrow">AGENT LOOP 101</p>
          <h1>让 Agent 的每一步都看得见</h1>
          <p class="intro-copy">
            输入一个真实目标，观察 Agent 如何规划任务、使用工具、检查结果并给出答案。
            先建立心智模型，再去写代码或配置模型。
          </p>
        </div>
        <div class="loop-pills" aria-label="Agent 循环步骤">
          <span v-for="(step, index) in loopSteps" :key="step.kind" class="loop-pill">
            <b>{{ index + 1 }}</b>{{ step.short }}
          </span>
        </div>
      </section>

      <div class="lab-grid">
        <aside class="lesson-panel">
          <div class="panel-heading">
            <div>
              <p class="panel-kicker">学习地图</p>
              <h2>Agent 的 5 个动作</h2>
            </div>
            <span class="lesson-count">{{ completedCount }}/5</span>
          </div>

          <button
            v-for="(step, index) in loopSteps"
            :key="step.kind"
            class="lesson-step"
            :class="{ selected: selectedLesson === step.kind, done: stepIsDone(index) }"
            @click="selectedLesson = step.kind"
          >
            <span class="step-number">{{ stepIsDone(index) ? '✓' : index + 1 }}</span>
            <span class="step-copy">
              <strong>{{ step.title }}</strong>
              <small>{{ step.description }}</small>
            </span>
            <span class="step-arrow">›</span>
          </button>

          <div class="lesson-note">
            <span class="note-icon">?</span>
            <div>
              <strong>学习提示</strong>
              <p>好的 Agent 不只是会生成文字，还会明确下一步行动，并验证行动结果。</p>
            </div>
          </div>
        </aside>

        <section class="workbench">
          <div class="workbench-head">
            <div>
              <p class="panel-kicker">任务实验</p>
              <h2>给 Agent 一个目标</h2>
            </div>
            <span class="run-label">{{ running ? '运行中…' : runCount ? `已运行 ${runCount} 次` : '准备就绪' }}</span>
          </div>

          <label class="field-label" for="goal">你想完成什么？</label>
          <textarea
            id="goal"
            v-model="goal"
            rows="3"
            maxlength="240"
            placeholder="例如：为团队整理一份 Vue 3 响应式原理的学习计划"
            :disabled="running"
          ></textarea>
          <div class="field-foot">
            <span>把目标写成“结果 + 约束”，Agent 更容易做对</span>
            <span>{{ goal.length }}/240</span>
          </div>

          <div class="examples">
            <span class="examples-label">试试：</span>
            <button v-for="example in examples" :key="example" :disabled="running" @click="goal = example">
              {{ example }}
            </button>
          </div>

          <div class="controls-row">
            <div class="control-group">
              <span class="control-title">允许 Agent 使用</span>
              <label v-for="tool in toolOptions" :key="tool.key" class="check-control">
                <input v-model="enabledTools" type="checkbox" :value="tool.key" :disabled="running" />
                <span>{{ tool.label }}</span>
              </label>
            </div>
            <label class="switch-control">
              <input v-model="reflectionEnabled" type="checkbox" :disabled="running" />
              <span class="switch-track"><i></i></span>
              <span>运行后反思</span>
            </label>
          </div>

          <button class="run-button" :disabled="running || !goal.trim()" @click="runAgent">
            <span class="play-icon">{{ running ? '…' : '▶' }}</span>
            {{ running ? '正在观察 Agent…' : '运行一次 Agent' }}
          </button>

          <div class="trace-head">
            <div>
              <p class="panel-kicker">可观察轨迹</p>
              <h2>{{ trace.length ? '这次运行发生了什么？' : '运行后查看 Agent 轨迹' }}</h2>
            </div>
            <span v-if="trace.length" class="trace-status">{{ isRunComplete ? '运行完成' : '逐步执行中' }}</span>
          </div>

          <div v-if="!trace.length" class="trace-empty">
            <div class="empty-orbit"><span></span><b>AI</b></div>
            <p>每一步都会显示目标、动作和结果</p>
          </div>

          <div v-else class="trace-list">
            <article
              v-for="(item, index) in trace"
              :key="item.kind"
              class="trace-item"
              :class="{ active: item.status === 'active', finished: item.status === 'done', skipped: item.status === 'skipped' }"
            >
              <div class="trace-rail">
                <span class="trace-icon">{{ item.status === 'done' ? '✓' : item.status === 'active' ? '…' : item.status === 'skipped' ? '–' : index + 1 }}</span>
                <i v-if="index < trace.length - 1"></i>
              </div>
              <div class="trace-card">
                <div class="trace-card-head">
                  <div>
                    <span class="trace-kind">{{ item.label }}</span>
                    <h3>{{ item.title }}</h3>
                  </div>
                  <span class="trace-state">{{ item.status === 'done' ? '已完成' : item.status === 'active' ? '执行中' : item.status === 'skipped' ? '已跳过' : '等待中' }}</span>
                </div>
                <p class="trace-summary">{{ item.summary }}</p>
                <div v-if="item.status === 'done' || item.status === 'active'" class="trace-detail">
                  <span class="detail-label">观察</span>
                  <p>{{ item.detail }}</p>
                </div>
                <div v-if="item.meta" class="trace-meta">
                  <span v-for="tag in item.meta" :key="tag">{{ tag }}</span>
                </div>
              </div>
            </article>
          </div>

          <div v-if="isRunComplete" class="practice-card">
            <div class="practice-icon">↗</div>
            <div class="practice-copy">
              <strong>把这次实验带到真实对话里</strong>
              <p>复制一份带有目标、工具和验收标准的提示词，在 AI 助手里继续练习。</p>
            </div>
            <button class="copy-button" @click="copyPracticePrompt">{{ copied ? '已复制' : '复制提示词' }}</button>
          </div>
        </section>

        <aside class="insight-panel">
          <div class="insight-card">
            <p class="panel-kicker">当前聚焦</p>
            <div class="insight-title-row">
              <span class="insight-number">{{ selectedLessonIndex + 1 }}</span>
              <h2>{{ selectedLessonInfo.title }}</h2>
            </div>
            <p class="insight-description">{{ selectedLessonInfo.longDescription }}</p>
            <div class="question-box">
              <span>问自己</span>
              <p>{{ selectedLessonInfo.question }}</p>
            </div>
          </div>

          <div class="principle-card">
            <p class="panel-kicker">一个判断标准</p>
            <h2>行动要能被验证</h2>
            <p>如果 Agent 说“我已经完成了”，你应该能指出它做了什么、看到了什么，以及凭什么得出结论。</p>
            <div class="principle-line"><span></span><span></span><span></span></div>
          </div>

          <div class="stats-card">
            <div><strong>{{ runCount }}</strong><span>运行次数</span></div>
            <div><strong>{{ completedCount }}</strong><span>已走步骤</span></div>
            <div><strong>{{ reflectionEnabled ? '开' : '关' }}</strong><span>反思模式</span></div>
          </div>
        </aside>
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import ParticleField from '../components/ParticleField.vue'

type StepKind = 'plan' | 'tool' | 'observe' | 'reflect' | 'answer'
type StepStatus = 'waiting' | 'active' | 'done' | 'skipped'

interface LessonStep {
  kind: StepKind
  short: string
  title: string
  description: string
  longDescription: string
  question: string
}

interface TraceStep {
  kind: StepKind
  label: string
  title: string
  summary: string
  detail: string
  status: StepStatus
  meta?: string[]
}

const loopSteps: LessonStep[] = [
  { kind: 'plan', short: '规划', title: '规划目标', description: '定义成功标准', longDescription: '先把模糊目标变成可执行的子任务，并明确什么结果算完成。', question: '这个目标可以拆成哪 2～3 个可检查的结果？' },
  { kind: 'tool', short: '行动', title: '选择工具', description: '决定如何获取信息', longDescription: 'Agent 根据任务选择搜索、计算、代码执行或知识库等工具，而不是盲目生成。', question: '当前缺少什么信息？哪种工具能最快补上它？' },
  { kind: 'observe', short: '观察', title: '读取结果', description: '把结果放回上下文', longDescription: '工具返回的内容只是观察值，Agent 需要理解它、提取证据，并记录不确定之处。', question: '工具结果真的支持原来的目标吗？' },
  { kind: 'reflect', short: '反思', title: '检查质量', description: '发现遗漏和风险', longDescription: '反思让 Agent 在交付前检查证据、约束和格式，减少“看起来完成了”的错误。', question: '如果答案错了，最可能错在哪一步？' },
  { kind: 'answer', short: '交付', title: '给出答案', description: '输出可执行结果', longDescription: '最终输出应该回到用户目标，给出清晰结论、下一步行动和必要的依据。', question: '用户拿到答案后，能马上做什么？' },
]

const examples = [
  '为团队整理一份 Vue 3 响应式原理的学习计划',
  '比较两个 API 方案并给出选型建议',
  '把一篇长文章提炼成可复习的知识卡片',
]
const toolOptions = [
  { key: 'search', label: '搜索资料' },
  { key: 'notes', label: '读取笔记' },
  { key: 'calculator', label: '计算器' },
]

const goal = ref('')
const enabledTools = ref<string[]>(['search', 'notes'])
const reflectionEnabled = ref(true)
const selectedLesson = ref<StepKind>('plan')
const trace = ref<TraceStep[]>([])
const running = ref(false)
const runCount = ref(0)
const copied = ref(false)
const scrollProgress = ref(0)

const selectedLessonIndex = computed(() => loopSteps.findIndex((step) => step.kind === selectedLesson.value))
const selectedLessonInfo = computed(() => loopSteps[selectedLessonIndex.value] || loopSteps[0])
const completedCount = computed(() => trace.value.filter((item) => item.status === 'done').length)
const isRunComplete = computed(() => trace.value.length === 5 && trace.value.every((item) => item.status === 'done' || item.status === 'skipped'))

function updateScrollProgress() {
  const maxScroll = Math.max(document.documentElement.scrollHeight - window.innerHeight, 1)
  scrollProgress.value = Math.min(100, Math.max(0, (window.scrollY / maxScroll) * 100))
}

onMounted(() => {
  updateScrollProgress()
  window.addEventListener('scroll', updateScrollProgress, { passive: true })
})

onBeforeUnmount(() => window.removeEventListener('scroll', updateScrollProgress))

function stepIsDone(index: number) {
  return trace.value[index]?.status === 'done'
}

function makeTrace(): TraceStep[] {
  const cleanGoal = goal.value.trim()
  const toolNames = enabledTools.value.map((key) => toolOptions.find((tool) => tool.key === key)?.label).filter(Boolean)
  const toolSummary = toolNames.length ? `可用工具：${toolNames.join('、')}` : '当前没有启用工具'
  return [
    {
      kind: 'plan', label: 'STEP 01 · PLAN', title: '先定义完成标准',
      summary: `把「${cleanGoal}」拆成信息、判断和交付三个小目标。`,
      detail: '完成标准：内容有结构、结论有依据、下一步可以直接执行。', status: 'waiting', meta: ['目标拆解', '验收标准'],
    },
    {
      kind: 'tool', label: 'STEP 02 · ACT', title: enabledTools.value.length ? '选择最小必要工具集' : '判断是否需要工具',
      summary: enabledTools.value.length ? `${toolSummary}，先补充目标所需的外部信息。` : '工具没有开启，先基于已有上下文完成推理。',
      detail: enabledTools.value.length ? `模拟调用：${toolNames[0] || '工具'} → 返回 3 条与目标相关的线索。` : '没有外部检索，答案需要明确标注假设和不确定性。',
      status: 'waiting', meta: enabledTools.value.length ? ['工具调用', '最小权限'] : ['无工具'],
    },
    {
      kind: 'observe', label: 'STEP 03 · OBSERVE', title: '读取结果并提取证据',
      summary: '把工具返回的线索放回任务上下文，区分事实、假设和待确认项。',
      detail: '观察到：已有信息足够支撑初稿；仍需在交付中注明来源范围和可能遗漏。', status: 'waiting', meta: ['上下文更新', '证据检查'],
    },
    {
      kind: 'reflect', label: 'STEP 04 · REFLECT', title: reflectionEnabled.value ? '交付前做一次质量检查' : '跳过反思环节',
      summary: reflectionEnabled.value ? '检查目标、证据和格式是否一致，再修正一次输出。' : '你关闭了反思，Agent 会更快结束，但遗漏风险也更高。',
      detail: reflectionEnabled.value ? '检查结果：没有发现目标偏移；补充“适用范围”和“下一步行动”两个部分。' : '建议在真实任务中重新打开反思，尤其是涉及事实、代码或决策时。',
      status: reflectionEnabled.value ? 'waiting' : 'skipped', meta: reflectionEnabled.value ? ['自检', '修正'] : ['速度优先'],
    },
    {
      kind: 'answer', label: 'STEP 05 · DELIVER', title: '交付可执行的最终结果',
      summary: '输出结构化答案，并把关键依据、限制和下一步写清楚。',
      detail: `最终交付围绕「${cleanGoal}」展开：先给结论，再给过程，最后给行动建议。`, status: 'waiting', meta: ['结论', '行动建议'],
    },
  ]
}

function wait(ms: number) {
  return new Promise((resolve) => window.setTimeout(resolve, ms))
}

async function runAgent() {
  if (!goal.value.trim() || running.value) return
  running.value = true
  copied.value = false
  runCount.value += 1
  trace.value = makeTrace()
  for (let index = 0; index < trace.value.length; index += 1) {
    const item = trace.value[index]
    if (item.status === 'skipped') continue
    item.status = 'active'
    selectedLesson.value = item.kind
    await wait(650)
    item.status = 'done'
  }
  running.value = false
}

async function copyPracticePrompt() {
  const prompt = `你是一个可观察的 Agent。请完成这个目标：${goal.value.trim()}\n\n要求：\n1. 先列出计划和完成标准。\n2. 说明你要使用的工具，以及每次工具调用得到的观察。\n3. 交付前做一次反思，指出遗漏或不确定性。\n4. 最后给出结构化、可执行的答案。`
  try {
    await navigator.clipboard.writeText(prompt)
    copied.value = true
    window.setTimeout(() => { copied.value = false }, 1800)
  } catch {
    copied.value = false
  }
}
</script>

<style scoped>
.lab-page {
  min-height: 100vh;
  background: #f5f7fb;
  color: #192234;
}
.lab-topbar {
  height: 70px;
  padding: 0 42px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: rgba(255, 255, 255, 0.92);
  border-bottom: 1px solid #e6eaf0;
}
.brand-wrap { display: flex; align-items: center; gap: 12px; }
.brand-mark {
  width: 32px; height: 32px; display: inline-flex; align-items: center; justify-content: center;
  border-radius: 10px; background: #243b72; color: #fff; font-size: 17px; font-weight: 700;
}
.brand-title { font-size: 15px; font-weight: 700; letter-spacing: .01em; }
.brand-subtitle { margin-top: 3px; color: #8791a2; font-size: 11px; }
.top-meta { display: flex; align-items: center; gap: 18px; color: #8a94a6; font-size: 12px; }
.mode-badge { display: inline-flex; align-items: center; gap: 7px; padding: 6px 10px; color: #426148; background: #eff8f0; border-radius: 99px; font-weight: 600; }
.mode-dot { width: 6px; height: 6px; border-radius: 50%; background: #52a46c; }
.lab-main { width: min(1280px, calc(100% - 64px)); margin: 0 auto; padding: 46px 0 60px; }
.intro { display: flex; align-items: flex-end; justify-content: space-between; gap: 42px; margin-bottom: 34px; }
.eyebrow, .panel-kicker { margin: 0 0 8px; color: #6e7da1; font-size: 10px; font-weight: 800; letter-spacing: .16em; text-transform: uppercase; }
.intro h1 { margin: 0; color: #17213a; font-size: clamp(27px, 3vw, 38px); font-weight: 750; letter-spacing: -.04em; }
.intro-copy { max-width: 620px; margin: 12px 0 0; color: #6e7788; font-size: 14px; line-height: 1.75; }
.loop-pills { display: flex; flex-wrap: wrap; justify-content: flex-end; gap: 7px; max-width: 420px; }
.loop-pill { display: inline-flex; align-items: center; gap: 6px; padding: 7px 10px; border: 1px solid #e0e5ed; border-radius: 999px; background: #fff; color: #69758a; font-size: 11px; }
.loop-pill b { display: inline-flex; align-items: center; justify-content: center; width: 17px; height: 17px; border-radius: 50%; background: #eef1f7; color: #4e5d7b; font-size: 10px; }
.lab-grid { display: grid; grid-template-columns: 235px minmax(0, 1fr) 270px; align-items: start; gap: 18px; }
.lesson-panel, .workbench, .insight-card, .principle-card, .stats-card { border: 1px solid #e3e8f0; background: #fff; border-radius: 16px; box-shadow: 0 8px 24px rgba(33, 50, 80, .035); }
.lesson-panel { padding: 20px 14px 14px; }
.panel-heading, .workbench-head, .trace-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; }
.panel-heading { padding: 0 7px 16px; }
.panel-heading h2, .workbench h2, .insight-card h2, .principle-card h2 { margin: 0; color: #202b43; font-size: 16px; letter-spacing: -.02em; }
.lesson-count, .run-label, .trace-status { color: #74819a; font-size: 11px; font-weight: 600; }
.lesson-count { padding-top: 4px; }
.lesson-step { width: 100%; display: flex; align-items: center; gap: 10px; padding: 11px 8px; border: 0; border-radius: 11px; background: transparent; color: inherit; text-align: left; cursor: pointer; }
.lesson-step:hover { background: #f7f9fc; }
.lesson-step.selected { background: #f0f4ff; }
.step-number { width: 24px; height: 24px; flex: none; display: inline-flex; align-items: center; justify-content: center; border: 1px solid #d8dfeb; border-radius: 8px; color: #8490a2; font-size: 11px; font-weight: 700; }
.lesson-step.selected .step-number { border-color: #667fd7; background: #667fd7; color: #fff; }
.lesson-step.done .step-number { border-color: #6bb485; background: #eaf7ed; color: #32804d; }
.step-copy { min-width: 0; display: flex; flex: 1; flex-direction: column; gap: 3px; }
.step-copy strong { color: #33405a; font-size: 12px; font-weight: 700; }
.step-copy small { color: #9aa3b2; font-size: 10px; }
.step-arrow { color: #b4bdca; font-size: 17px; }
.lesson-note { display: flex; gap: 9px; margin: 18px 5px 2px; padding: 12px 10px; border-radius: 11px; background: #fff9eb; }
.note-icon { width: 18px; height: 18px; flex: none; display: inline-flex; align-items: center; justify-content: center; border-radius: 50%; background: #f4d48c; color: #845f20; font-size: 11px; font-weight: 800; }
.lesson-note strong { color: #876328; font-size: 11px; }
.lesson-note p { margin: 4px 0 0; color: #a28149; font-size: 10px; line-height: 1.55; }
.workbench { padding: 24px 26px 26px; }
.workbench-head { margin-bottom: 22px; }
.field-label { display: block; margin-bottom: 8px; color: #39445b; font-size: 12px; font-weight: 700; }
textarea { width: 100%; resize: vertical; min-height: 82px; padding: 13px 14px; border: 1px solid #dce2eb; border-radius: 11px; outline: none; color: #27334b; background: #fbfcfe; font: inherit; font-size: 13px; line-height: 1.6; transition: border-color .2s, box-shadow .2s; }
textarea:focus { border-color: #7088de; box-shadow: 0 0 0 3px rgba(112, 136, 222, .12); background: #fff; }
textarea:disabled { opacity: .75; }
.field-foot { display: flex; justify-content: space-between; margin-top: 6px; color: #a0a8b7; font-size: 10px; }
.examples { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; margin: 15px 0 21px; }
.examples-label { color: #8a94a5; font-size: 11px; }
.examples button { padding: 6px 9px; border: 1px solid #e1e6ef; border-radius: 7px; background: #fff; color: #6e7a91; cursor: pointer; font: inherit; font-size: 10px; }
.examples button:hover:not(:disabled) { border-color: #aab8e5; color: #4c61a5; background: #f7f8ff; }
.examples button:disabled { cursor: default; opacity: .6; }
.controls-row { display: flex; align-items: center; justify-content: space-between; gap: 15px; margin-bottom: 18px; padding: 13px 14px; border: 1px solid #edf0f4; border-radius: 11px; background: #fafbfc; }
.control-group { display: flex; align-items: center; flex-wrap: wrap; gap: 13px; }
.control-title { color: #7e899b; font-size: 11px; }
.check-control { display: inline-flex; align-items: center; gap: 5px; color: #536078; font-size: 11px; cursor: pointer; }
.check-control input { accent-color: #6078cd; }
.switch-control { display: inline-flex; align-items: center; gap: 7px; color: #536078; font-size: 11px; cursor: pointer; white-space: nowrap; }
.switch-control input { position: absolute; opacity: 0; pointer-events: none; }
.switch-track { width: 29px; height: 17px; padding: 2px; border-radius: 99px; background: #d6dce6; transition: background .2s; }
.switch-track i { display: block; width: 13px; height: 13px; border-radius: 50%; background: #fff; box-shadow: 0 1px 3px rgba(0,0,0,.16); transition: transform .2s; }
.switch-control input:checked + .switch-track { background: #7188d5; }
.switch-control input:checked + .switch-track i { transform: translateX(12px); }
.run-button { width: 100%; display: flex; align-items: center; justify-content: center; gap: 8px; padding: 12px; border: 0; border-radius: 10px; background: #263d78; color: #fff; cursor: pointer; font: inherit; font-size: 13px; font-weight: 700; box-shadow: 0 6px 14px rgba(38, 61, 120, .16); transition: transform .15s, background .15s; }
.run-button:hover:not(:disabled) { background: #1e3266; transform: translateY(-1px); }
.run-button:disabled { background: #b5bfd3; cursor: not-allowed; box-shadow: none; }
.play-icon { width: 18px; font-size: 11px; }
.trace-head { margin: 30px 0 15px; padding-top: 23px; border-top: 1px solid #edf0f4; }
.trace-status { padding: 5px 8px; border-radius: 6px; color: #428154; background: #eff8f0; }
.trace-empty { display: flex; align-items: center; flex-direction: column; padding: 29px 0 23px; color: #a1a9b7; font-size: 11px; }
.empty-orbit { width: 48px; height: 48px; position: relative; display: flex; align-items: center; justify-content: center; margin-bottom: 10px; border: 1px dashed #cbd3e1; border-radius: 50%; color: #8693b0; font-size: 13px; }
.empty-orbit span { position: absolute; width: 8px; height: 8px; right: 0; top: 6px; border-radius: 50%; background: #a8b8e7; }
.trace-list { display: flex; flex-direction: column; }
.trace-item { display: flex; gap: 12px; min-height: 104px; }
.trace-rail { display: flex; align-items: center; flex-direction: column; width: 25px; flex: none; }
.trace-icon { width: 24px; height: 24px; display: inline-flex; align-items: center; justify-content: center; border: 1px solid #d9e0eb; border-radius: 8px; background: #fff; color: #9aa5b7; font-size: 10px; font-weight: 800; z-index: 1; }
.trace-rail i { width: 1px; flex: 1; margin: 4px 0; background: #e6eaf0; }
.trace-item.active .trace-icon { border-color: #7188d5; color: #526abe; box-shadow: 0 0 0 4px rgba(113,136,213,.12); }
.trace-item.finished .trace-icon { border-color: #75b58a; background: #ebf8ef; color: #348350; }
.trace-item.skipped .trace-icon { background: #f4f5f7; color: #a4aab5; }
.trace-card { flex: 1; min-width: 0; margin-bottom: 12px; padding: 12px 14px; border: 1px solid #e6eaf0; border-radius: 11px; background: #fbfcfe; }
.trace-item.active .trace-card { border-color: #bac6eb; background: #f9faff; }
.trace-item.finished .trace-card { background: #fff; }
.trace-card-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 10px; }
.trace-kind { color: #8994a8; font-size: 9px; font-weight: 800; letter-spacing: .08em; }
.trace-card h3 { margin: 4px 0 0; color: #34415c; font-size: 13px; }
.trace-state { color: #a2aab8; font-size: 10px; white-space: nowrap; }
.finished .trace-state { color: #4f9568; }
.active .trace-state { color: #5d72c1; }
.trace-summary { margin: 7px 0 0; color: #6e798c; font-size: 11px; line-height: 1.55; }
.trace-detail { display: flex; gap: 8px; margin-top: 10px; padding-top: 9px; border-top: 1px solid #edf0f4; }
.detail-label { color: #7186cc; font-size: 10px; font-weight: 700; }
.trace-detail p { flex: 1; margin: 0; color: #5b687f; font-size: 10px; line-height: 1.55; }
.trace-meta { display: flex; flex-wrap: wrap; gap: 5px; margin-top: 9px; }
.trace-meta span { padding: 3px 6px; border-radius: 5px; background: #eef1f7; color: #8490a3; font-size: 9px; }
.practice-card { display: flex; align-items: center; gap: 11px; margin-top: 15px; padding: 13px; border: 1px solid #dfe6f7; border-radius: 11px; background: #f7f9ff; }
.practice-icon { width: 28px; height: 28px; flex: none; display: inline-flex; align-items: center; justify-content: center; border-radius: 8px; background: #e4eaff; color: #596fc5; font-size: 16px; }
.practice-copy { flex: 1; }
.practice-copy strong { color: #40538d; font-size: 11px; }
.practice-copy p { margin: 3px 0 0; color: #8290b5; font-size: 10px; line-height: 1.5; }
.copy-button { flex: none; padding: 7px 10px; border: 1px solid #c9d3f1; border-radius: 7px; background: #fff; color: #526ab4; cursor: pointer; font: inherit; font-size: 10px; font-weight: 700; }
.copy-button:hover { background: #eef2ff; }
.insight-panel { display: flex; flex-direction: column; gap: 14px; }
.insight-card, .principle-card { padding: 20px; }
.insight-title-row { display: flex; align-items: center; gap: 9px; }
.insight-number { width: 26px; height: 26px; display: inline-flex; align-items: center; justify-content: center; border-radius: 8px; background: #eef1ff; color: #5b70c2; font-size: 12px; font-weight: 800; }
.insight-card h2 { font-size: 15px; }
.insight-description { margin: 13px 0 16px; color: #6e798d; font-size: 11px; line-height: 1.7; }
.question-box { padding: 12px; border-radius: 10px; background: #f8f9fc; }
.question-box span { color: #8a96a8; font-size: 10px; font-weight: 700; }
.question-box p { margin: 5px 0 0; color: #4f5d76; font-size: 11px; line-height: 1.55; }
.principle-card { background: #243b72; border-color: #243b72; color: #fff; }
.principle-card .panel-kicker { color: #a9b8eb; }
.principle-card h2 { color: #fff; }
.principle-card p:not(.panel-kicker) { margin: 11px 0 17px; color: #ced8f5; font-size: 11px; line-height: 1.7; }
.principle-line { display: flex; gap: 5px; }
.principle-line span { height: 3px; flex: 1; border-radius: 3px; background: #94a7e5; }
.principle-line span:nth-child(2) { opacity: .65; }
.principle-line span:nth-child(3) { opacity: .35; }
.stats-card { display: grid; grid-template-columns: repeat(3, 1fr); padding: 14px 6px; }
.stats-card div { display: flex; align-items: center; flex-direction: column; gap: 4px; border-right: 1px solid #edf0f4; }
.stats-card div:last-child { border-right: 0; }
.stats-card strong { color: #34415d; font-size: 16px; }
.stats-card span { color: #9aa4b4; font-size: 9px; }
@media (max-width: 1080px) {
  .lab-grid { grid-template-columns: 215px minmax(0, 1fr); }
  .insight-panel { grid-column: 1 / -1; display: grid; grid-template-columns: 1fr 1fr 1fr; align-items: stretch; }
}
@media (max-width: 760px) {
  .lab-topbar { height: auto; min-height: 64px; padding: 12px 16px; }
  .top-hint { display: none; }
  .lab-main { width: min(100% - 28px, 620px); padding-top: 28px; }
  .intro { display: block; margin-bottom: 24px; }
  .loop-pills { justify-content: flex-start; margin-top: 18px; }
  .lab-grid { grid-template-columns: 1fr; }
  .lesson-panel { order: 2; }
  .workbench { order: 1; padding: 18px 15px; }
  .insight-panel { order: 3; display: flex; }
  .controls-row { align-items: flex-start; flex-direction: column; }
  .trace-card { padding: 11px; }
}
</style>

<style scoped>
.lab-page {
  position: relative;
  overflow-x: hidden;
  background:
    radial-gradient(circle at 50% -15%, rgba(102, 128, 211, .18), transparent 36%),
    #f5f7fb;
}

.lab-page::after {
  content: '';
  position: fixed;
  inset: 0;
  z-index: 0;
  pointer-events: none;
  background: linear-gradient(125deg, rgba(255, 255, 255, .32), transparent 35%, rgba(205, 216, 255, .2));
}

.lab-particles {
  position: fixed;
  inset: 0;
  z-index: 0;
  opacity: .4;
  pointer-events: none;
}

.lab-gradient {
  position: fixed;
  z-index: 0;
  width: 400px;
  height: 400px;
  border-radius: 50%;
  filter: blur(4px);
  opacity: .42;
  pointer-events: none;
}

.lab-gradient--one {
  top: -170px;
  right: -60px;
  background: radial-gradient(circle, rgba(142, 170, 255, .3), transparent 68%);
  animation: labFloat 13s ease-in-out infinite;
}

.lab-gradient--two {
  bottom: -220px;
  left: -80px;
  background: radial-gradient(circle, rgba(93, 211, 212, .18), transparent 68%);
  animation: labFloat 15s ease-in-out -5s infinite reverse;
}

.scroll-progress {
  position: fixed;
  top: 0;
  left: 0;
  z-index: 40;
  height: 3px;
  background: linear-gradient(90deg, #6079d1, #73c8d7, #9d8de8);
  box-shadow: 0 0 13px rgba(100, 136, 220, .55);
  transition: width .12s linear;
}

.lab-topbar {
  position: sticky;
  top: 0;
  z-index: 20;
  background: rgba(255, 255, 255, .76);
  backdrop-filter: blur(16px) saturate(130%);
  box-shadow: 0 7px 22px rgba(39, 54, 86, .035);
}

.lab-main { position: relative; z-index: 1; }
.lesson-panel, .insight-panel { position: sticky; top: 91px; align-self: start; }
.workbench { box-shadow: 0 14px 34px rgba(33, 50, 80, .055); }
.feature-card, .lesson-panel, .workbench, .insight-card, .principle-card, .stats-card { will-change: transform; }
.lesson-step { transition: background .2s, transform .2s, box-shadow .2s; }
.lesson-step:hover { transform: translateX(3px); box-shadow: 0 5px 13px rgba(65, 89, 147, .06); }
.workbench-head, .trace-head { position: relative; }
.run-button { position: relative; overflow: hidden; }
.run-button::after { content: ''; position: absolute; inset: 0; background: linear-gradient(110deg, transparent 25%, rgba(255,255,255,.2) 47%, transparent 68%); transform: translateX(-120%); transition: transform .7s; }
.run-button:hover:not(:disabled)::after { transform: translateX(120%); }
.trace-item.active .trace-icon { animation: tracePulse 1.25s ease-in-out infinite; }

@keyframes labFloat { 0%, 100% { transform: translate3d(0, 0, 0); } 50% { transform: translate3d(18px, -18px, 0); } }
@keyframes tracePulse { 0%, 100% { box-shadow: 0 0 0 3px rgba(113,136,213,.1); } 50% { box-shadow: 0 0 0 7px rgba(113,136,213,.04); } }

@media (max-width: 1080px) {
  .lesson-panel, .insight-panel { position: static; }
}

@media (max-width: 760px) {
  .lab-particles { opacity: .23; }
  .lab-gradient { width: 260px; height: 260px; }
  .scroll-progress { height: 2px; }
}

@media (prefers-reduced-motion: reduce) {
  .lab-gradient--one, .lab-gradient--two, .trace-item.active .trace-icon { animation: none; }
  .run-button::after { display: none; }
}
</style>
