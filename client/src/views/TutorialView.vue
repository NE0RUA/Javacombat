<script setup lang="ts">
import { ref, computed, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import {
  GraduationCap, ChevronLeft, ChevronRight, Play, RotateCcw, Sparkles,
  CheckCircle2, XCircle, Rocket, Bug, Hand, ShieldAlert
} from 'lucide-vue-next'
import { useGameStore } from '../stores/gameStore'
import type { ArenaLevel, ErrorDiagnostic } from '../types'
import ArenaCanvas, { type ArenaAnimEvent } from '../components/ArenaCanvas.vue'
import ErrorDiagnosticPanel from '../components/ErrorDiagnosticPanel.vue'
import { sfx } from '../utils/sfx'

const store = useGameStore()
const router = useRouter()

const STEPS = [
  { id: 1, title: '编程是啥' },
  { id: 2, title: '逐词看代码' },
  { id: 3, title: '手把手通关' },
  { id: 4, title: '变量收纳盒' },
  { id: 5, title: '判断与循环' },
  { id: 6, title: '小测毕业！' },
]
const step = ref(1)

// Step 1: Zero-code warmup cards
const WARMUP_CARDS = [
  { id: 'say', cn: '“在屏幕上说一句：你好！”', java: 'System.out.println("你好！");', note: '就像给机器人递一张写着台词的纸条，引号里写什么它就说什么。', icon: '💬' },
  { id: 'move', cn: '“英雄向右走一步！”', java: 'hero.moveRight();', note: '谁（hero）+ 的（.）+ 动作（moveRight）+ 分号收尾（;）。', icon: '🏃' },
  { id: 'loop', cn: '“同样的动作重复做 3 次！”', java: 'for (int i = 0; i < 3; i++) { ... }', note: '不用傻傻抄写 3 遍，交给循环闹钟自动帮你重复。', icon: '🔁' },
]
const revealedWarmups = ref<Set<string>>(new Set(['say']))
function toggleWarmup(id: string) {
  sfx.click()
  const copy = new Set(revealedWarmups.value)
  if (copy.has(id)) copy.delete(id)
  else copy.add(id)
  revealedWarmups.value = copy
}

// Step 2: X-Ray Clickable Tokens + Intentional Error Demo
const TOKENS = [
  { text: 'public', desc: '“公开的”：允许电脑从外面访问这个文件。', color: 'text-sky-400' },
  { text: 'class', desc: '“类（房子图纸）”：Java 所有代码都必须住在 class 里面。', color: 'text-sky-400' },
  { text: 'HelloJava', desc: '“房子名字”：自己起的名字，public class 要求和文件名一致。', color: 'text-amber-300' },
  { text: '{', desc: '“房间左门”：表示类里面的内容从这里开始。', color: 'text-slate-300' },
  { text: 'static', desc: '“无需造房就能进”：程序刚启动还没对象，靠它直接跑 main。', color: 'text-purple-400' },
  { text: 'void', desc: '“干完活不返回结果”：只负责执行打印动作。', color: 'text-purple-400' },
  { text: 'main', desc: '“程序检票正门”：Java 永远从 main 里的第一行开始执行！', color: 'text-emerald-400' },
  { text: 'System.out.println', desc: '“系统.输出.打印并换行”：把括号里的字显示在屏幕上。', color: 'text-cyan-300' },
  { text: '()', desc: '“参数小口袋”：要打印的内容放进小括号里面。', color: 'text-amber-200' },
  { text: ';', desc: '“英文句号”：告诉电脑这句话说完了！漏写必报错。', color: 'text-rose-400' },
]
const selectedToken = ref(TOKENS[6])
const helloMsg = ref('你好，Java 世界！')
const helloRunning = ref(false)
const helloOutput = ref('')
const helloPassed = ref(false)
const helloDiag = ref<ErrorDiagnostic | null>(null)

async function runStep2(breakSemicolon = false) {
  if (helloRunning.value) return
  helloRunning.value = true
  helloOutput.value = ''
  helloDiag.value = null
  const semi = breakSemicolon ? '' : ';'
  const code = `public class HelloJava {\n    public static void main(String[] args) {\n        System.out.println("${helloMsg.value}")${semi}\n    }\n}`
  try {
    const res = await fetch('/api/judge', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ mode: 'console_oop', code }),
    }).then(r => r.json())
    if (res.passed) {
      helloOutput.value = res.stdout.trim()
      helloPassed.value = true
      sfx.victory()
    } else {
      helloDiag.value = res.diagnostic || { raw: res.stderr || 'Error', line: 3, title: '编译出错', explanation: '少了关键符号', fixHint: '补回英文分号 ;' }
      sfx.error()
    }
  } finally {
    helloRunning.value = false
  }
}

// Step 3: Hand-held 2D Stage with Smart Next-Step Coach
const miniLevel: ArenaLevel = {
  id: 'tut-mini-3',
  unitId: 1,
  order: 0,
  title: '手把手 2D 实验台',
  subtitle: '跟着金色发光按钮点就过关',
  difficulty: 1,
  xp: 0,
  optimalLines: 6,
  goal: '捡宝石、击败史莱姆、踏入金色传送门！',
  grid: ['#######', '#S.*EG#', '#######'],
  doors: [],
  enemies: [{ x: 4, y: 1, name: '小史莱姆', hp: 1, kind: 'slime' }],
  hints: [],
  starterCode: '',
  solutionCode: '',
  parsons: { blocks: [], distractors: [] },
  isExtension: false,
}
const s3Pos = ref({ x: 1, y: 1 })
const s3Gems = ref(new Set<string>())
const s3Dead = ref(new Set<string>())
const s3Hp = ref<Record<string, number>>({ '4,1': 1 })
const s3Event = ref<ArenaAnimEvent | null>(null)
const s3Passed = ref(false)
const s3Log = ref<string[]>([])
let s3Seq = 0

const s3Coach = computed<{ cmd: 'right' | 'gem' | 'attack' | 'done'; text: string }>(() => {
  if (s3Passed.value) return { cmd: 'done', text: '🎉 恭喜通关！你刚才亲手写出了 7 行真正的 Java 指令！' }
  if (s3Pos.value.x < 3) return { cmd: 'right', text: '👉 点金色发光的 hero.moveRight(); 向右跳去捡宝石！' }
  if (s3Pos.value.x === 3 && !s3Gems.value.has('3,1')) return { cmd: 'gem', text: '👉 脚下有闪烁宝石！点 hero.collectGem(); 拾取它！' }
  if (s3Pos.value.x === 3 && !s3Dead.value.has('4,1')) return { cmd: 'attack', text: '👉 右边有史莱姆挡路！点 hero.attack("right"); 挥剑击败它！' }
  return { cmd: 'right', text: '👉 道路已清空！继续点 hero.moveRight(); 踏入金色传送门！' }
})

function s3Reset() {
  s3Pos.value = { x: 1, y: 1 }
  s3Gems.value = new Set()
  s3Dead.value = new Set()
  s3Hp.value = { '4,1': 1 }
  s3Passed.value = false
  s3Log.value = []
  s3Seq += 1
  s3Event.value = { seq: s3Seq, type: 'spawn', x: 1, y: 1, detail: '' }
}

function s3Cmd(cmd: 'right' | 'gem' | 'attack') {
  if (s3Passed.value) return
  s3Seq += 1
  if (cmd === 'right') {
    const nx = s3Pos.value.x + 1
    if (miniLevel.grid[1][nx] === '#' || (nx === 4 && !s3Dead.value.has('4,1'))) {
      s3Event.value = { seq: s3Seq, type: 'blocked', x: nx, y: 1, detail: '前面有怪挡路' }
      s3Log.value.push('// 砰！前面有史莱姆挡路，先用 attack("right") 攻击它！')
      sfx.error()
      return
    }
    s3Pos.value = { x: nx, y: 1 }
    s3Event.value = { seq: s3Seq, type: 'move', x: nx, y: 1, detail: 'right' }
    s3Log.value.push('hero.moveRight();')
    sfx.click()
    if (nx === 5) {
      s3Passed.value = true
      sfx.victory()
    }
  } else if (cmd === 'gem') {
    const k = `${s3Pos.value.x},${s3Pos.value.y}`
    s3Log.value.push('hero.collectGem();')
    if (miniLevel.grid[1][s3Pos.value.x] === '*' && !s3Gems.value.has(k)) {
      s3Gems.value = new Set([...s3Gems.value, k])
      s3Event.value = { seq: s3Seq, type: 'gem', x: s3Pos.value.x, y: 1, detail: '+1' }
      sfx.gem()
    } else {
      s3Event.value = { seq: s3Seq, type: 'say', x: s3Pos.value.x, y: 1, detail: '脚下没宝石' }
      sfx.click()
    }
  } else {
    s3Log.value.push('hero.attack("right");')
    const tx = s3Pos.value.x + 1
    if (tx === 4 && !s3Dead.value.has('4,1')) {
      s3Dead.value = new Set(['4,1'])
      s3Hp.value = { '4,1': 0 }
      s3Event.value = { seq: s3Seq, type: 'kill', x: 4, y: 1, detail: '击败史莱姆!' }
      sfx.crit()
    } else {
      s3Event.value = { seq: s3Seq, type: 'attack', x: tx, y: 1, detail: '挥空' }
      sfx.attack()
    }
  }
}

// Step 4: Variable Box Lab
const activeBox = ref<string>('int')
const boxValues = ref<Record<string, string>>({ int: '100', double: '3.14', char: "'A'", String: '"亚瑟"' })
const boxFeedback = ref<{ ok: boolean; msg: string } | null>(null)
const boxShake = ref(false)
const boxFlash = ref('')

const BOXES = [
  { id: 'int', label: 'int（整数盒）', desc: '只装整数。整数相除 5 / 2 = 2！', color: '#38bdf8' },
  { id: 'double', label: 'double（小数盒）', desc: '小数默认 double；float 须加 f（3.14f）。', color: '#f59e0b' },
  { id: 'char', label: 'char（单字符盒）', desc: '固定 2 字节，单引号 \' \' 装 1 个字。', color: '#10b981' },
  { id: 'String', label: 'String（文字盒）', desc: '双引号 " " 装任意长短文字。', color: '#a855f7' },
]

function testPut(val: string, target: string, ok: boolean, msg: string) {
  activeBox.value = target
  boxFeedback.value = { ok, msg }
  if (ok) {
    boxValues.value = { ...boxValues.value, [target]: val }
    boxFlash.value = target
    sfx.gem()
    setTimeout(() => { boxFlash.value = '' }, 500)
  } else {
    sfx.error()
    boxShake.value = true
    setTimeout(() => { boxShake.value = false }, 420)
  }
}

// Step 5: if/else switch + for loop slider
const hasEnemySwitch = ref(true)
const loopN = ref(4)
const loopRunning = ref(false)
const loopI = ref<number | null>(null)
const s5Pos = ref({ x: 1, y: 1 })
const s5Gems = ref(new Set<string>())
const s5Event = ref<ArenaAnimEvent | null>(null)
const s5Passed = ref(false)
let s5Timer: number | null = null
let s5Seq = 0

const s5Level: ArenaLevel = {
  id: 'tut-loop-5',
  unitId: 2,
  order: 0,
  title: 'for 循环长廊',
  subtitle: '自动重复奔跑',
  difficulty: 1,
  xp: 0,
  optimalLines: 6,
  goal: '拖动滑块体验循环次数 N',
  grid: ['########', '#S*****G', '########'],
  doors: [],
  enemies: [],
  hints: [],
  starterCode: '',
  solutionCode: '',
  parsons: { blocks: [], distractors: [] },
  isExtension: false,
}

function runLoopDemo() {
  if (s5Timer) { window.clearInterval(s5Timer); s5Timer = null }
  s5Pos.value = { x: 1, y: 1 }
  s5Gems.value = new Set()
  s5Passed.value = false
  loopI.value = 0
  loopRunning.value = true
  let cur = 0
  let phase = 0

  s5Timer = window.setInterval(() => {
    if (cur >= loopN.value) {
      if (s5Timer) { window.clearInterval(s5Timer); s5Timer = null }
      loopRunning.value = false
      loopI.value = null
      s5Passed.value = true
      sfx.victory()
      return
    }
    s5Seq += 1
    if (phase === 0) {
      loopI.value = cur
      const nx = Math.min(6, s5Pos.value.x + 1)
      s5Pos.value = { x: nx, y: 1 }
      s5Event.value = { seq: s5Seq, type: 'move', x: nx, y: 1, detail: 'right' }
      sfx.click()
      phase = 1
    } else {
      s5Gems.value = new Set([...s5Gems.value, `${s5Pos.value.x},1`])
      s5Event.value = { seq: s5Seq, type: 'gem', x: s5Pos.value.x, y: 1, detail: '+1' }
      sfx.gem()
      cur += 1
      phase = 0
    }
  }, 340)
}

// Step 6: 2-question 10s confidence quiz
const q1Ans = ref<boolean | null>(null)
const q2Ans = ref<boolean | null>(null)
const allQuizDone = computed(() => q1Ans.value === true && q2Ans.value === true)

function answerMiniQuiz(q: 1 | 2, ok: boolean) {
  if (q === 1) q1Ans.value = ok
  else q2Ans.value = ok
  if (ok) {
    if (allQuizDone.value) sfx.levelUp()
    else sfx.crit()
  } else {
    sfx.hurt()
  }
}

function finishTutorial() {
  sfx.levelUp()
  store.updateProfile({ onboarded: 1 })
  store.showToast('🎓 启蒙学院毕业！为你开启第一关积木模式', 'xp')
  router.push('/arena/arena-1-1')
}

onBeforeUnmount(() => { if (s5Timer) window.clearInterval(s5Timer) })
</script>

<template>
  <div class="max-w-5xl mx-auto space-y-5 animate-card-enter">
    <!-- Header & 6-Step Progress -->
    <div class="jc-card p-5 space-y-4">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div class="flex items-center gap-3">
          <div class="w-11 h-11 rounded-2xl bg-gradient-to-br from-amber-400 to-orange-500 text-slate-950 flex items-center justify-center shadow-lg">
            <GraduationCap class="w-6 h-6" />
          </div>
          <div>
            <h1 class="text-xl font-black">绝对零基础 · 6 步互动启蒙学院</h1>
            <p class="text-xs jc-muted">不默认任何编程知识，逐词拆解、故意犯错、手把手带你写出人生第一段真 Java！</p>
          </div>
        </div>
        <button class="jc-btn-secondary px-3 py-1.5 text-xs" @click="router.push('/')">跳过回地图</button>
      </div>

      <div class="grid grid-cols-3 sm:grid-cols-6 gap-2">
        <button
          v-for="s in STEPS"
          :key="s.id"
          class="p-2 rounded-xl border text-center transition-all text-xs"
          :class="step === s.id
            ? 'bg-amber-500/20 border-amber-400 text-amber-300 font-bold shadow'
            : (step > s.id ? 'bg-emerald-500/15 border-emerald-500/40 text-emerald-300' : 'jc-card-subtle jc-muted')"
          @click="sfx.click(); step = s.id"
        >
          <div class="font-mono text-[10px]">{{ step > s.id ? '✅' : 'STEP ' + s.id }}</div>
          <div class="truncate mt-0.5">{{ s.title }}</div>
        </button>
      </div>
    </div>

    <Transition name="slide-card" mode="out-in">
      <!-- Step 1: What is programming? -->
      <section v-if="step === 1" key="s1" class="jc-card p-6 space-y-5">
        <div>
          <h2 class="text-lg font-extrabold flex items-center gap-2"><Sparkles class="w-5 h-5 text-amber-400" /> 第 1 步：编程到底是什么？（完全零门槛热身）</h2>
          <p class="text-sm jc-muted mt-1">编程其实一点都不神秘——就是<strong>用更严谨的“英语口令”，给超级听话的电脑写操作清单</strong>。点击下方卡片对比看看：</p>
        </div>
        <div class="grid grid-cols-1 md:grid-cols-3 gap-4">
          <button
            v-for="c in WARMUP_CARDS"
            :key="c.id"
            class="jc-card-subtle p-4 text-left space-y-3 border-2 transition-all hover:-translate-y-1"
            :class="revealedWarmups.has(c.id) ? 'border-amber-400/70' : 'border-transparent'"
            @click="toggleWarmup(c.id)"
          >
            <div class="text-3xl">{{ c.icon }}</div>
            <div class="text-sm font-bold">{{ c.cn }}</div>
            <Transition name="modal-fade">
              <div v-if="revealedWarmups.has(c.id)" class="space-y-2 pt-2 border-t" style="border-color: var(--border-color);">
                <pre class="font-mono text-xs text-emerald-300 bg-slate-950/70 px-2.5 py-1.5 rounded-lg overflow-x-auto">{{ c.java }}</pre>
                <p class="text-xs jc-muted leading-relaxed">{{ c.note }}</p>
              </div>
              <div v-else class="text-xs text-amber-400 font-semibold">点击翻看 Java 写法 →</div>
            </Transition>
          </button>
        </div>
      </section>

      <!-- Step 2: X-Ray Clickable HelloJava + Intentional Error -->
      <section v-else-if="step === 2" key="s2" class="jc-card p-6 space-y-5">
        <div>
          <h2 class="text-lg font-extrabold flex items-center gap-2"><Hand class="w-5 h-5 text-amber-400" /> 第 2 步：X 光逐词拆解第一句真代码（点哪个词就翻译哪个！）</h2>
          <p class="text-sm jc-muted mt-1">别被一长串英文吓到，<strong>点一点下面的发光词片</strong>，看看每个词的人话意思：</p>
        </div>

        <div class="flex flex-wrap gap-2">
          <button
            v-for="tk in TOKENS"
            :key="tk.text"
            class="px-2.5 py-1.5 rounded-lg border font-mono text-xs font-bold transition-all"
            :class="selectedToken.text === tk.text
              ? 'bg-amber-500/20 border-amber-400 scale-105 shadow'
              : 'jc-card-subtle hover:border-amber-400/50'"
            @click="selectedToken = tk; sfx.click()"
          >
            <span :class="tk.color">{{ tk.text }}</span>
          </button>
        </div>

        <div class="p-4 rounded-xl border border-amber-500/40 bg-amber-500/10 text-sm flex items-start gap-3 animate-pop">
          <code class="px-2.5 py-1 rounded-lg bg-slate-950 font-mono text-amber-300 font-bold shrink-0">{{ selectedToken.text }}</code>
          <span class="leading-relaxed">{{ selectedToken.desc }}</span>
        </div>

        <div class="jc-card-subtle p-4 space-y-3 font-mono text-sm">
          <div><span class="text-sky-400">public class</span> <span class="text-amber-300">HelloJava</span> {</div>
          <div class="ml-4"><span class="text-purple-400">public static void</span> <span class="text-emerald-400">main</span>(String[] args) {</div>
          <div class="ml-8 flex flex-wrap items-center gap-1">
            <span class="text-cyan-300">System.out.println</span>("
            <input v-model="helloMsg" class="px-2 py-0.5 rounded bg-slate-950 border border-amber-400 text-amber-200 w-44 focus:outline-none" />
            ")<span class="text-rose-400 font-bold">;</span>
          </div>
          <div class="ml-4">}</div>
          <div>}</div>
        </div>

        <div class="flex flex-wrap items-center gap-3">
          <button class="jc-btn-primary px-5 py-2.5 text-sm flex items-center gap-2 disabled:opacity-50" :disabled="helloRunning" @click="runStep2(false)">
            <Play class="w-4 h-4" /> {{ helloRunning ? 'JDK 27 运行中...' : '正常编译运行' }}
          </button>
          <button class="jc-btn-secondary px-4 py-2.5 text-sm flex items-center gap-1.5 text-rose-300 border-rose-500/40" :disabled="helloRunning" @click="runStep2(true)">
            <Bug class="w-4 h-4" /> 🧪 故意删掉分号试试！
          </button>
        </div>

        <div v-if="helloOutput" class="relative overflow-hidden jc-card-subtle p-4 font-mono">
          <div class="text-[11px] jc-muted mb-1">✅ 本机 JDK 27 真实输出：</div>
          <div class="text-emerald-300 text-lg font-bold">{{ helloOutput }}</div>
          <div v-if="helloPassed" class="pointer-events-none absolute inset-0 overflow-hidden">
            <span
              v-for="n in 16" :key="n"
              class="absolute top-0 w-2 h-2 rounded-sm animate-confetti"
              :style="{ left: (n * 6) + '%', backgroundColor: ['#fbbf24','#38bdf8','#10b981','#f472b6'][n % 4], animationDelay: (n * 0.035) + 's' }"
            />
          </div>
        </div>

        <ErrorDiagnosticPanel v-if="helloDiag" :diagnostic="helloDiag" />
      </section>

      <!-- Step 3: Guided 2D Object Stage -->
      <section v-else-if="step === 3" key="s3" class="jc-card p-6 space-y-4">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 class="text-lg font-extrabold">第 3 步：手把手迷你 2D 舞台（跟着发光按钮点！）</h2>
            <p class="text-xs jc-muted mt-0.5">记住这个万能公式：<strong>hero（英雄） . 动作名 ( ) ;</strong></p>
          </div>
          <div class="px-3 py-1.5 rounded-xl bg-amber-500/15 border border-amber-400/50 text-xs font-bold text-amber-300">
            {{ s3Coach.text }}
          </div>
        </div>

        <div class="grid grid-cols-1 lg:grid-cols-12 gap-4 items-start">
          <div class="lg:col-span-5 space-y-2.5">
            <button
              class="w-full jc-btn-secondary p-3.5 text-left flex items-center justify-between"
              :class="s3Coach.cmd === 'right' ? 'border-amber-400 animate-guide-pulse bg-amber-500/10' : ''"
              @click="s3Cmd('right')"
            >
              <span class="font-mono text-sm text-sky-300 font-bold">hero.moveRight();</span>
              <span class="text-xs jc-muted">向右跳 1 格 →</span>
            </button>
            <button
              class="w-full jc-btn-secondary p-3.5 text-left flex items-center justify-between"
              :class="s3Coach.cmd === 'gem' ? 'border-amber-400 animate-guide-pulse bg-amber-500/10' : ''"
              @click="s3Cmd('gem')"
            >
              <span class="font-mono text-sm text-cyan-300 font-bold">hero.collectGem();</span>
              <span class="text-xs jc-muted">捡起宝石 💎</span>
            </button>
            <button
              class="w-full jc-btn-secondary p-3.5 text-left flex items-center justify-between"
              :class="s3Coach.cmd === 'attack' ? 'border-amber-400 animate-guide-pulse bg-amber-500/10' : ''"
              @click="s3Cmd('attack')"
            >
              <span class="font-mono text-sm text-rose-300 font-bold">hero.attack("right");</span>
              <span class="text-xs jc-muted">击败右侧怪 ⚔️</span>
            </button>

            <button class="jc-btn-secondary px-3 py-1.5 text-xs flex items-center gap-1" @click="s3Reset">
              <RotateCcw class="w-3.5 h-3.5" /> 重置舞台
            </button>

            <div class="jc-card-subtle p-3">
              <div class="text-[11px] jc-muted mb-1">📜 自动生成的 Java 代码清单：</div>
              <pre class="font-mono text-xs text-emerald-300 max-h-36 overflow-y-auto">{{ s3Log.length ? s3Log.join('\n') : '// 跟着金色发光按钮点点看！' }}</pre>
            </div>
          </div>

          <div class="lg:col-span-7">
            <ArenaCanvas
              :level="miniLevel"
              :hero-avatar="store.profile.avatar"
              :hero-pos="s3Pos"
              :collected-gems="s3Gems"
              :opened-doors="new Set()"
              :defeated-enemies="s3Dead"
              :enemies-hp="s3Hp"
              :last-event="s3Event"
              :passed="s3Passed"
              :speech="s3Passed ? '学会点号调用啦!' : ''"
            />
          </div>
        </div>
      </section>

      <!-- Step 4: Variable Boxes -->
      <section v-else-if="step === 4" key="s4" class="jc-card p-6 space-y-5">
        <div>
          <h2 class="text-lg font-extrabold">第 4 步：变量盒子实验室（期末高频判断陷阱可视化）</h2>
          <p class="text-sm jc-muted mt-1">不同盒子只能装对应类型的数据，装错编译器立刻亮红灯！试试把下面 4 个值放进盒子里：</p>
        </div>

        <div class="grid grid-cols-2 md:grid-cols-4 gap-3" :class="boxShake ? 'animate-shake' : ''">
          <div
            v-for="b in BOXES"
            :key="b.id"
            class="jc-card-subtle p-4 border-2 transition-all"
            :style="{
              borderColor: activeBox === b.id ? b.color : 'var(--border-color)',
              boxShadow: boxFlash === b.id ? `0 0 22px ${b.color}` : 'none',
            }"
          >
            <div class="text-xs font-extrabold" :style="{ color: b.color }">{{ b.label }}</div>
            <div class="my-3 py-2 rounded-lg bg-slate-950/80 text-center font-mono text-base font-black text-white border border-slate-700">
              {{ boxValues[b.id] }}
            </div>
            <p class="text-[11px] jc-muted leading-snug">{{ b.desc }}</p>
          </div>
        </div>

        <div class="flex flex-wrap gap-2">
          <button class="jc-btn-secondary px-3 py-2 text-xs font-mono" @click="testPut('999', 'int', true, '✅ 装入成功！999 是整数，稳稳放进 int 盒子。')">int hp = 999;</button>
          <button class="jc-btn-secondary px-3 py-2 text-xs font-mono" @click="testPut('3.14', 'double', false, '❌ 弹回报错！3.14 默认是 double，放进 float 必须加 f：3.14f！')">float pi = 3.14;</button>
          <button class="jc-btn-secondary px-3 py-2 text-xs font-mono" @click="testPut('a', 'char', false, '❌ 弹回报错！双引号 &quot;a&quot; 是 String，char 必须用单引号 \'a\'！')">char ch = "a";</button>
          <button class="jc-btn-secondary px-3 py-2 text-xs font-mono" @click="testPut('2', 'int', true, '✅ 装入成功！两个整数相除 5 / 2 = 2（小数直接舍去），期末必考！')">int r = 5 / 2;</button>
        </div>

        <div
          v-if="boxFeedback"
          class="p-3.5 rounded-xl border text-sm font-semibold animate-pop flex items-center gap-2"
          :class="boxFeedback.ok ? 'bg-emerald-500/15 border-emerald-500/40 text-emerald-300' : 'bg-rose-500/15 border-rose-500/40 text-rose-300'"
        >
          <CheckCircle2 v-if="boxFeedback.ok" class="w-4 h-4 shrink-0" />
          <XCircle v-else class="w-4 h-4 shrink-0" />
          <span>{{ boxFeedback.msg }}</span>
        </div>
      </section>

      <!-- Step 5: if/else switch + for loop slider -->
      <section v-else-if="step === 5" key="s5" class="jc-card p-6 space-y-5">
        <div class="grid grid-cols-1 lg:grid-cols-2 gap-4">
          <div class="jc-card-subtle p-4 space-y-3">
            <div class="flex items-center justify-between">
              <h3 class="font-extrabold text-sm">🔀 if / else 岔路口开关</h3>
              <button
                class="px-3 py-1 rounded-full text-xs font-bold border transition-all"
                :class="hasEnemySwitch ? 'bg-rose-500/20 border-rose-400 text-rose-300' : 'bg-emerald-500/20 border-emerald-400 text-emerald-300'"
                @click="hasEnemySwitch = !hasEnemySwitch; sfx.click()"
              >
                前方有怪？ {{ hasEnemySwitch ? 'true (有怪)' : 'false (安全)' }}
              </button>
            </div>
            <div class="font-mono text-xs space-y-1">
              <div class="px-2.5 py-1.5 rounded transition-all" :class="hasEnemySwitch ? 'bg-rose-500/20 border-l-4 border-rose-400 text-rose-200 font-bold' : 'opacity-45'">
                if (hasEnemy) { hero.attack(); } // 走这条路！
              </div>
              <div class="px-2.5 py-1.5 rounded transition-all" :class="!hasEnemySwitch ? 'bg-emerald-500/20 border-l-4 border-emerald-400 text-emerald-200 font-bold' : 'opacity-45'">
                else { hero.moveRight(); } // 走这条路！
              </div>
            </div>
          </div>

          <div class="jc-card-subtle p-4 space-y-3">
            <div class="flex items-center justify-between text-xs font-bold">
              <span>🔁 for 循环滑块：重复 N 次</span>
              <span class="text-amber-400 font-mono text-base">{{ loopN }} 次</span>
            </div>
            <input v-model.number="loopN" type="range" min="1" max="5" class="w-full accent-amber-400" />
            <div class="flex items-center justify-between">
              <code class="text-xs font-mono text-sky-300">for (int i = 0; i &lt; {{ loopN }}; i++)</code>
              <button class="jc-btn-primary px-4 py-1.5 text-xs flex items-center gap-1" :disabled="loopRunning" @click="runLoopDemo">
                <Play class="w-3.5 h-3.5" /> {{ loopRunning ? '奔跑中...' : '演示循环连跳' }}
              </button>
            </div>
          </div>
        </div>

        <ArenaCanvas
          :level="s5Level"
          :hero-avatar="store.profile.avatar"
          :hero-pos="s5Pos"
          :collected-gems="s5Gems"
          :opened-doors="new Set()"
          :defeated-enemies="new Set()"
          :last-event="s5Event"
          :passed="s5Passed"
          :speech="loopI !== null ? `第 ${loopI + 1} 轮 (i=${loopI})` : ''"
        />
      </section>

      <!-- Step 6: 2-question confidence check + Graduation -->
      <section v-else key="s6" class="jc-card p-6 space-y-5">
        <div class="text-center space-y-2">
          <img :src="'/coco-assets/pages/play/' + store.profile.avatar" class="w-16 h-16 mx-auto rounded-2xl border-2 border-amber-400 animate-float-idle" />
          <h2 class="text-2xl font-black text-amber-400">毕业前 10 秒信心小测（2 道超简单！）</h2>
          <p class="text-xs jc-muted">答完直接开启第一关「Lv.1 积木模式」，轻松边玩边学。</p>
        </div>

        <div class="grid grid-cols-1 md:grid-cols-2 gap-4 text-sm">
          <div class="jc-card-subtle p-4 space-y-3">
            <div class="font-bold">1. Java 中每条普通语句末尾必须加什么符号？</div>
            <div class="flex gap-2">
              <button class="flex-1 jc-btn-secondary py-2 font-mono" :class="q1Ans === true ? 'border-emerald-400 bg-emerald-500/20 text-emerald-300' : ''" @click="answerMiniQuiz(1, true)">英文分号 ;</button>
              <button class="flex-1 jc-btn-secondary py-2" @click="answerMiniQuiz(1, false)">中文句号 。</button>
            </div>
            <div v-if="q1Ans === false" class="text-xs text-rose-300 flex items-center gap-1"><ShieldAlert class="w-3.5 h-3.5" /> 记得切到英文输入法用分号 ; 哦~</div>
            <div v-if="q1Ans === true" class="text-xs text-emerald-300">✅ 完全正确！</div>
          </div>

          <div class="jc-card-subtle p-4 space-y-3">
            <div class="font-bold">2. 下面哪个写法可以正确定义一个 char 字符变量？</div>
            <div class="flex gap-2">
              <button class="flex-1 jc-btn-secondary py-2 font-mono text-xs" @click="answerMiniQuiz(2, false)">char c = "A";</button>
              <button class="flex-1 jc-btn-secondary py-2 font-mono text-xs" :class="q2Ans === true ? 'border-emerald-400 bg-emerald-500/20 text-emerald-300' : ''" @click="answerMiniQuiz(2, true)">char c = 'A';</button>
            </div>
            <div v-if="q2Ans === false" class="text-xs text-rose-300 flex items-center gap-1"><ShieldAlert class="w-3.5 h-3.5" /> 双引号是 String，char 必须用单引号 'A'！</div>
            <div v-if="q2Ans === true" class="text-xs text-emerald-300">✅ 满分直觉！</div>
          </div>
        </div>

        <div class="text-center pt-2">
          <button class="jc-btn-primary px-8 py-3 text-base inline-flex items-center gap-2 shadow-xl" @click="finishTutorial">
            <Rocket class="w-5 h-5" /> {{ allQuizDone ? '🎉 满级毕业！进入第一关 2D 战场' : '进入第一关 2D 战场（积木模式）' }}
          </button>
        </div>
      </section>
    </Transition>

    <!-- Bottom Stepper -->
    <div class="flex items-center justify-between">
      <button class="jc-btn-secondary px-4 py-2 text-sm flex items-center gap-1 disabled:opacity-35" :disabled="step === 1" @click="sfx.click(); step--">
        <ChevronLeft class="w-4 h-4" /> 上一步
      </button>
      <span class="text-xs jc-muted">第 {{ step }} / 6 步</span>
      <button v-if="step < 6" class="jc-btn-primary px-5 py-2 text-sm flex items-center gap-1" @click="sfx.click(); step++">
        下一步 <ChevronRight class="w-4 h-4" />
      </button>
      <button v-else class="jc-btn-primary px-5 py-2 text-sm" @click="finishTutorial">去闯第一关 🚀</button>
    </div>
  </div>
</template>
