<script setup lang="ts">
import { ref, computed, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import {
  GraduationCap, ChevronLeft, ChevronRight, Play, RotateCcw, Sparkles,
  CheckCircle2, XCircle, Rocket, Bug, Hand, ShieldAlert, Keyboard,
  BookOpen, GitBranch, Repeat, SkipForward, Check
} from 'lucide-vue-next'
import { useGameStore } from '../stores/gameStore'
import type { ArenaLevel, ErrorDiagnostic } from '../types'
import {
  TUTORIAL_STEPS,
  WARMUP_CARDS,
  SYMBOL_CARDS,
  VOCAB_CATEGORIES,
  VOCAB_CARDS,
  HELLO_TOKENS,
  VAR_BOXES,
  FOR_PARTS,
  COMPARE_OPS,
  GRAD_QUIZ,
  type VocabCategory,
  type ForPartDef,
} from '../data/tutorialData'
import ArenaCanvas, { type ArenaAnimEvent } from '../components/ArenaCanvas.vue'
import ErrorDiagnosticPanel from '../components/ErrorDiagnosticPanel.vue'
import { sfx } from '../utils/sfx'

const store = useGameStore()
const router = useRouter()

const step = ref(1)
const TOTAL_STEPS = TUTORIAL_STEPS.length

function goStep(target: number) {
  const clamped = Math.max(1, Math.min(TOTAL_STEPS, target))
  if (clamped === step.value) return
  stopForTimer()
  stopWhileTimer()
  stopCtrlTimer()
  step.value = clamped
  sfx.pageTurn()
}

// ---------- Step 1: Zero-code warmup cards ----------
const revealedWarmups = ref<Set<string>>(new Set(['say']))
function toggleWarmup(id: string) {
  sfx.click()
  const copy = new Set(revealedWarmups.value)
  if (copy.has(id)) copy.delete(id)
  else copy.add(id)
  revealedWarmups.value = copy
}

// ---------- Step 2: Essential English vocabulary & keyboard symbols ----------
const step2Tab = ref<'vocab' | 'symbols'>('vocab')
const vocabCat = ref<'all' | VocabCategory>('all')
const masteredWords = ref<Set<string>>(new Set())

const filteredVocab = computed(() => {
  if (vocabCat.value === 'all') return VOCAB_CARDS
  return VOCAB_CARDS.filter(v => v.category === vocabCat.value)
})

function toggleMastered(id: string) {
  const copy = new Set(masteredWords.value)
  if (copy.has(id)) {
    copy.delete(id)
    sfx.tick()
  } else {
    copy.add(id)
    sfx.gem()
  }
  masteredWords.value = copy
}

// ---------- Step 3: X-Ray Clickable HelloJava + Intentional Errors ----------
const selectedToken = ref(HELLO_TOKENS[6])
const helloMsg = ref('你好，Java 世界！')
const helloRunning = ref(false)
const helloOutput = ref('')
const helloPassed = ref(false)
const helloDiag = ref<ErrorDiagnostic | null>(null)

async function runStep3(mode: 'ok' | 'missing' | 'chinese') {
  if (helloRunning.value) return
  helloRunning.value = true
  helloOutput.value = ''
  helloDiag.value = null
  helloPassed.value = false
  sfx.compileRun()
  const semi = mode === 'missing' ? '' : (mode === 'chinese' ? '；' : ';')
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
      helloDiag.value = res.diagnostic || {
        raw: res.stderr || 'Error',
        line: 3,
        title: mode === 'chinese' ? '误用了中文全角分号 ；' : '语句末尾少了英文分号 ;',
        explanation: mode === 'chinese' ? 'Java 只认识英文键盘打出来的半角分号 ;，中文输入法的 ； 会导致编译失败。' : 'Java 要求每条普通指令末尾都要用英文分号 ; 结尾。',
        fixHint: '请切换英文输入法，把第 3 行末尾改成英文分号 ;',
      }
      sfx.error()
    }
  } finally {
    helloRunning.value = false
  }
}

// ---------- Step 4: Guided 2D Object Stage ----------
const miniLevel: ArenaLevel = {
  id: 'tut-mini-4',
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
const s4Pos = ref({ x: 1, y: 1 })
const s4Gems = ref(new Set<string>())
const s4Dead = ref(new Set<string>())
const s4Hp = ref<Record<string, number>>({ '4,1': 1 })
const s4Event = ref<ArenaAnimEvent | null>(null)
const s4Passed = ref(false)
const s4Log = ref<string[]>([])
let s4Seq = 0

const s4Coach = computed<{ cmd: 'right' | 'gem' | 'attack' | 'done'; text: string }>(() => {
  if (s4Passed.value) return { cmd: 'done', text: '恭喜通关！你刚才亲手写出了真正的 Java 指令！' }
  if (s4Pos.value.x < 3) return { cmd: 'right', text: '点金色发光的 hero.moveRight(); 向右跳去捡宝石' }
  if (s4Pos.value.x === 3 && !s4Gems.value.has('3,1')) return { cmd: 'gem', text: '脚下有闪烁宝石！点 hero.collectGem(); 拾取它' }
  if (s4Pos.value.x === 3 && !s4Dead.value.has('4,1')) return { cmd: 'attack', text: '右边有史莱姆挡路！点 hero.attack("right"); 挥剑击败它' }
  return { cmd: 'right', text: '道路已清空！继续点 hero.moveRight(); 踏入金色传送门' }
})

function s4Reset() {
  sfx.tick()
  s4Pos.value = { x: 1, y: 1 }
  s4Gems.value = new Set()
  s4Dead.value = new Set()
  s4Hp.value = { '4,1': 1 }
  s4Passed.value = false
  s4Log.value = []
  s4Seq += 1
  s4Event.value = { seq: s4Seq, type: 'spawn', x: 1, y: 1, detail: '' }
}

function s4Cmd(cmd: 'right' | 'gem' | 'attack') {
  if (s4Passed.value) return
  s4Seq += 1
  if (cmd === 'right') {
    const nx = s4Pos.value.x + 1
    if (miniLevel.grid[1][nx] === '#' || (nx === 4 && !s4Dead.value.has('4,1'))) {
      s4Event.value = { seq: s4Seq, type: 'blocked', x: nx, y: 1, detail: '前面有怪挡路' }
      s4Log.value.push('// 砰！前面有史莱姆挡路，先用 attack("right")！')
      sfx.error()
      return
    }
    s4Pos.value = { x: nx, y: 1 }
    s4Event.value = { seq: s4Seq, type: 'move', x: nx, y: 1, detail: 'right' }
    s4Log.value.push('hero.moveRight();')
    sfx.step()
    if (nx === 5) {
      s4Passed.value = true
      sfx.victory()
    }
  } else if (cmd === 'gem') {
    const k = `${s4Pos.value.x},${s4Pos.value.y}`
    s4Log.value.push('hero.collectGem();')
    if (miniLevel.grid[1][s4Pos.value.x] === '*' && !s4Gems.value.has(k)) {
      s4Gems.value = new Set([...s4Gems.value, k])
      s4Event.value = { seq: s4Seq, type: 'gem', x: s4Pos.value.x, y: 1, detail: '+1' }
      sfx.gem()
    } else {
      s4Event.value = { seq: s4Seq, type: 'say', x: s4Pos.value.x, y: 1, detail: '脚下没宝石' }
      sfx.tick()
    }
  } else {
    s4Log.value.push('hero.attack("right");')
    const tx = s4Pos.value.x + 1
    if (tx === 4 && !s4Dead.value.has('4,1')) {
      s4Dead.value = new Set(['4,1'])
      s4Hp.value = { '4,1': 0 }
      s4Event.value = { seq: s4Seq, type: 'kill', x: 4, y: 1, detail: '击败史莱姆!' }
      sfx.crit()
    } else {
      s4Event.value = { seq: s4Seq, type: 'attack', x: tx, y: 1, detail: '挥空' }
      sfx.attack()
    }
  }
}

// ---------- Step 5: 5-Type Variable Box Lab ----------
const activeBox = ref<string>('int')
const boxValues = ref<Record<string, string>>(
  Object.fromEntries(VAR_BOXES.map(b => [b.id, b.initValue])),
)
const boxFeedback = ref<{ ok: boolean; msg: string } | null>(null)
const boxShake = ref(false)
const boxFlash = ref('')

function testPut(val: string, target: string, ok: boolean, msg: string) {
  activeBox.value = target
  boxFeedback.value = { ok, msg }
  if (ok) {
    boxValues.value = { ...boxValues.value, [target]: val }
    boxFlash.value = target
    sfx.gem()
    window.setTimeout(() => { boxFlash.value = '' }, 500)
  } else {
    sfx.error()
    boxShake.value = true
    window.setTimeout(() => { boxShake.value = false }, 420)
  }
}

// ---------- Step 6: Interactive if / else if / else + Logic Gate Lab ----------
const heroHp = ref(65)
const hpBranch = computed<'high' | 'mid' | 'low'>(() => {
  if (heroHp.value >= 80) return 'high'
  if (heroHp.value >= 30) return 'mid'
  return 'low'
})

const hasKey = ref(true)
const hpEnough = ref(false)
const logicOp = ref<'&&' | '||'>('&&')
const invertKey = ref(false)
const effectiveKey = computed(() => (invertKey.value ? !hasKey.value : hasKey.value))
const chestOpen = computed(() =>
  logicOp.value === '&&'
    ? effectiveKey.value && hpEnough.value
    : effectiveKey.value || hpEnough.value,
)
const logicCode = computed(() => {
  const kExpr = invertKey.value ? '!hasKey' : 'hasKey'
  return `if (${kExpr} ${logicOp.value} hpEnough)`
})

// ---------- Step 7: for 3-part X-Ray + 2D Runner + while + break/continue ----------
const activeForPart = ref<ForPartDef['id']>('init')
const selectedForPart = computed(() => FOR_PARTS.find(p => p.id === activeForPart.value) || FOR_PARTS[0])
const loopN = ref(4)
const loopRunning = ref(false)
const loopI = ref<number | null>(null)
const loopPhase = ref<'idle' | 'init' | 'cond' | 'body' | 'step' | 'done'>('idle')
const loopExplain = ref('点击「单步看执行顺序」或「一键自动连跳」，亲眼看看电脑是怎么数圈的！')
const s7Pos = ref({ x: 1, y: 1 })
const s7Gems = ref(new Set<string>())
const s7Event = ref<ArenaAnimEvent | null>(null)
const s7Passed = ref(false)
let s7Timer: number | null = null
let s7Seq = 0
let s7ManualI = 0
let s7ManualSub = 0

const s7Level: ArenaLevel = {
  id: 'tut-loop-7',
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

function stopForTimer() {
  if (s7Timer) {
    window.clearInterval(s7Timer)
    s7Timer = null
  }
  loopRunning.value = false
}

function resetForDemo() {
  stopForTimer()
  s7Pos.value = { x: 1, y: 1 }
  s7Gems.value = new Set()
  s7Passed.value = false
  loopI.value = null
  loopPhase.value = 'idle'
  s7ManualI = 0
  s7ManualSub = 0
  loopExplain.value = '已回到起点，点「单步看执行顺序」或「一键自动连跳」再试一次。'
  s7Seq += 1
  s7Event.value = { seq: s7Seq, type: 'spawn', x: 1, y: 1, detail: '' }
}

function stepForDemo() {
  if (loopRunning.value) return
  if (loopPhase.value === 'done') {
    resetForDemo()
    return
  }
  if (loopPhase.value === 'idle') {
    loopPhase.value = 'init'
    activeForPart.value = 'init'
    s7ManualI = 0
    s7ManualSub = 0
    loopI.value = 0
    loopExplain.value = '① 初始化：准备计圈器 i = 0（只做这一次）。'
    sfx.tick()
    return
  }
  if (s7ManualSub === 0) {
    activeForPart.value = 'cond'
    const ok = s7ManualI < loopN.value
    loopPhase.value = ok ? 'cond' : 'done'
    if (ok) {
      loopExplain.value = `② 检查门票：${s7ManualI} < ${loopN.value} 是 true（成立）！放行进入大括号。`
      s7ManualSub = 1
      sfx.tick()
    } else {
      loopExplain.value = `② 检查门票：${s7ManualI} < ${loopN.value} 是 false（不成立）！循环结束，总共执行了 ${loopN.value} 次！`
      s7Passed.value = true
      sfx.victory()
    }
    return
  }
  if (s7ManualSub === 1) {
    loopPhase.value = 'body'
    s7Seq += 1
    const nx = Math.min(6, s7Pos.value.x + 1)
    s7Pos.value = { x: nx, y: 1 }
    s7Gems.value = new Set([...s7Gems.value, `${nx},1`])
    s7Event.value = { seq: s7Seq, type: 'gem', x: nx, y: 1, detail: `第 ${s7ManualI + 1} 颗` }
    loopExplain.value = `执行房间里的动作：第 ${s7ManualI + 1} 圈 → 向右跳并捡起宝石！`
    s7ManualSub = 2
    sfx.gem()
    return
  }
  activeForPart.value = 'step'
  loopPhase.value = 'step'
  s7ManualI += 1
  loopI.value = s7ManualI
  s7ManualSub = 0
  loopExplain.value = `③ 打卡加一：i++ 让 i 变成 ${s7ManualI}，下一步回到 ② 重新检查门票！`
  sfx.step()
}

function runForAuto() {
  resetForDemo()
  loopRunning.value = true
  loopPhase.value = 'init'
  activeForPart.value = 'init'
  loopI.value = 0
  let cur = 0
  let sub = 0

  s7Timer = window.setInterval(() => {
    if (cur >= loopN.value) {
      stopForTimer()
      loopPhase.value = 'done'
      activeForPart.value = 'cond'
      loopI.value = cur
      s7Passed.value = true
      loopExplain.value = `跑完啦！当 i = ${cur} 时，${cur} < ${loopN.value} 为 false，循环自动停止（共执行 ${loopN.value} 圈）。`
      sfx.victory()
      return
    }
    s7Seq += 1
    if (sub === 0) {
      loopI.value = cur
      loopPhase.value = 'body'
      activeForPart.value = 'cond'
      const nx = Math.min(6, s7Pos.value.x + 1)
      s7Pos.value = { x: nx, y: 1 }
      s7Event.value = { seq: s7Seq, type: 'move', x: nx, y: 1, detail: 'right' }
      loopExplain.value = `第 ${cur + 1} 圈 (i=${cur})：${cur} < ${loopN.value} 为 true → 向右跳！`
      sfx.step()
      sub = 1
    } else {
      s7Gems.value = new Set([...s7Gems.value, `${s7Pos.value.x},1`])
      s7Event.value = { seq: s7Seq, type: 'gem', x: s7Pos.value.x, y: 1, detail: '+1' }
      activeForPart.value = 'step'
      loopExplain.value = `捡起第 ${cur + 1} 颗宝石 → i++ 准备下一圈！`
      sfx.gem()
      cur += 1
      sub = 0
    }
  }, 360)
}

// Part B: while potion loop
const whileHp = ref(30)
const whileSips = ref(0)
const whileRunning = ref(false)
let whileTimer: number | null = null

function stopWhileTimer() {
  if (whileTimer) {
    window.clearInterval(whileTimer)
    whileTimer = null
  }
  whileRunning.value = false
}

function resetWhile() {
  stopWhileTimer()
  whileHp.value = 30
  whileSips.value = 0
  sfx.tick()
}

function sipOnce() {
  if (whileHp.value >= 100) {
    sfx.victory()
    return
  }
  whileHp.value = Math.min(100, whileHp.value + 25)
  whileSips.value += 1
  if (whileHp.value >= 100) sfx.victory()
  else sfx.gem()
}

function runWhileAuto() {
  if (whileHp.value >= 100) resetWhile()
  stopWhileTimer()
  whileRunning.value = true
  whileTimer = window.setInterval(() => {
    if (whileHp.value >= 100) {
      stopWhileTimer()
      sfx.victory()
      return
    }
    whileHp.value = Math.min(100, whileHp.value + 25)
    whileSips.value += 1
    sfx.gem()
  }, 460)
}

// Part C: break vs continue 5-tile corridor
const ctrlMode = ref<'continue' | 'break'>('continue')
const ctrlTiles = ['💎', '💎', '💣', '💎', '💎']
const ctrlIdx = ref<number | null>(null)
const ctrlState = ref<('idle' | 'got' | 'skip' | 'stop')[]>(['idle', 'idle', 'idle', 'idle', 'idle'])
let ctrlTimer: number | null = null

function stopCtrlTimer() {
  if (ctrlTimer) {
    window.clearInterval(ctrlTimer)
    ctrlTimer = null
  }
}

function runCtrlDemo(mode: 'continue' | 'break') {
  stopCtrlTimer()
  ctrlMode.value = mode
  ctrlState.value = ['idle', 'idle', 'idle', 'idle', 'idle']
  ctrlIdx.value = null
  let i = 0
  sfx.click()

  ctrlTimer = window.setInterval(() => {
    if (i >= 5) {
      stopCtrlTimer()
      ctrlIdx.value = null
      sfx.victory()
      return
    }
    ctrlIdx.value = i
    const next = [...ctrlState.value]
    if (i === 2) {
      if (mode === 'continue') {
        next[i] = 'skip'
        ctrlState.value = next
        sfx.step()
      } else {
        next[i] = 'stop'
        ctrlState.value = next
        stopCtrlTimer()
        sfx.error()
        return
      }
    } else {
      next[i] = 'got'
      ctrlState.value = next
      sfx.gem()
    }
    i += 1
  }, 420)
}

// ---------- Step 8: 4-question confidence graduation quiz ----------
const quizChoices = ref<Record<number, number>>({})
const quizCorrectCount = computed(() =>
  GRAD_QUIZ.filter(q => {
    const idx = quizChoices.value[q.id]
    return idx !== undefined && q.options[idx]?.ok
  }).length,
)
const allQuizDone = computed(() => quizCorrectCount.value === GRAD_QUIZ.length)

function pickQuizOption(qid: number, optIdx: number, ok: boolean) {
  quizChoices.value = { ...quizChoices.value, [qid]: optIdx }
  if (ok) {
    if (quizCorrectCount.value === GRAD_QUIZ.length) sfx.levelUp()
    else sfx.crit()
  } else {
    sfx.hurt()
  }
}

function finishTutorial() {
  sfx.levelUp()
  store.updateProfile({ onboarded: 1 })
  store.showToast('启蒙学院毕业！已为你开启第一关积木模式', 'xp')
  router.push('/arena/arena-1-1')
}

onBeforeUnmount(() => {
  stopForTimer()
  stopWhileTimer()
  stopCtrlTimer()
})
</script>

<template>
  <div class="max-w-5xl mx-auto space-y-5 animate-card-enter">
    <!-- Header & 8-Step Progress -->
    <div class="jc-card p-5 space-y-4">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div class="flex items-center gap-3">
          <div class="w-11 h-11 rounded-2xl bg-gradient-to-br from-amber-400 to-orange-500 text-slate-950 flex items-center justify-center shadow-lg">
            <GraduationCap class="w-6 h-6" />
          </div>
          <div>
            <h1 class="text-xl font-black text-white">绝对零基础 · 8 步互动启蒙学院</h1>
            <p class="text-xs jc-muted">哪怕你从未用电脑写过一行代码、不认识任何英文单词，也能像玩游戏一样轻松看懂 Java！</p>
          </div>
        </div>
        <button class="jc-btn-secondary px-3 py-1.5 text-xs" @click="sfx.click(); router.push('/')">跳过回地图</button>
      </div>

      <div class="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-8 gap-2">
        <button
          v-for="s in TUTORIAL_STEPS"
          :key="s.id"
          class="p-2 rounded-xl border text-center text-xs"
          style="transition: background-color 0.22s var(--ease-ios), border-color 0.22s var(--ease-ios), transform 0.22s var(--ease-ios-spring);"
          :class="step === s.id
            ? 'bg-amber-500/20 border-amber-400 text-amber-300 font-bold shadow'
            : (step > s.id ? 'bg-emerald-500/14 border-emerald-500/40 text-emerald-300' : 'jc-card-subtle jc-muted hover:border-white/20')"
          @click="goStep(s.id)"
        >
          <div class="font-mono text-[10px]">{{ step > s.id ? '✓ 完成' : 'STEP ' + s.id }}</div>
          <div class="truncate mt-0.5">{{ s.title }}</div>
        </button>
      </div>
    </div>

    <Transition name="slide-card" mode="out-in">
      <!-- Step 1: What is programming + English Keyboard Golden Rule -->
      <section v-if="step === 1" key="s1" class="jc-card p-6 space-y-5">
        <div>
          <h2 class="text-lg font-extrabold flex items-center gap-2 text-white">
            <Sparkles class="w-5 h-5 text-amber-400" /> 第 1 步：编程到底是什么？（完全零门槛热身）
          </h2>
          <p class="text-sm jc-muted mt-1 leading-relaxed">
            写代码不是背天书，其实就是<strong>用一套严谨的“英语短口令”，给超级听话但很死板的电脑写步骤清单</strong>。点击下方卡片对比看看：
          </p>
        </div>

        <div class="grid grid-cols-1 md:grid-cols-3 gap-4">
          <button
            v-for="c in WARMUP_CARDS"
            :key="c.id"
            class="jc-card-subtle p-4 text-left space-y-3 border-2 hover:-translate-y-1"
            style="transition: transform 0.26s var(--ease-ios), border-color 0.22s var(--ease-ios);"
            :class="revealedWarmups.has(c.id) ? 'border-amber-400/70' : 'border-transparent'"
            @click="toggleWarmup(c.id)"
          >
            <div class="text-3xl">{{ c.icon }}</div>
            <div class="text-sm font-bold text-white">{{ c.cn }}</div>
            <Transition name="modal-fade">
              <div v-if="revealedWarmups.has(c.id)" class="space-y-2 pt-2 border-t" style="border-color: var(--border-color);">
                <pre class="font-mono text-xs text-emerald-300 bg-slate-950/75 px-2.5 py-2 rounded-lg overflow-x-auto">{{ c.java }}</pre>
                <p class="text-xs jc-muted leading-relaxed">{{ c.note }}</p>
              </div>
              <div v-else class="text-xs text-amber-400 font-semibold">点击翻看 Java 写法 →</div>
            </Transition>
          </button>
        </div>

        <!-- Golden Rule for First-Time Computer Developers -->
        <div class="rounded-2xl border border-sky-500/35 bg-sky-500/10 p-4 flex flex-col sm:flex-row sm:items-center gap-4">
          <div class="w-11 h-11 rounded-2xl bg-sky-500/20 text-sky-300 flex items-center justify-center shrink-0">
            <Keyboard class="w-5 h-5" />
          </div>
          <div class="space-y-1 text-xs leading-relaxed">
            <div class="font-extrabold text-sm text-sky-300">新手第一条铁律：写代码前先按键盘 Shift 切换到「英文输入法」！</div>
            <p class="text-slate-200/90">
              平时打字用的中文标点，电脑完全看不懂！例如：
              <span class="px-1.5 py-0.5 rounded bg-emerald-500/20 text-emerald-300 font-mono font-bold mx-1">英文 ;</span> 正确，
              <span class="px-1.5 py-0.5 rounded bg-rose-500/20 text-rose-300 font-mono font-bold mx-1">中文 ；</span> 报错！
              同理双引号要用 <code class="text-emerald-300">" "</code>，括号要用 <code class="text-emerald-300">( )</code>。
            </p>
          </div>
        </div>
      </section>

      <!-- Step 2: 16 Essential English Words & 10 Keyboard Symbols -->
      <section v-else-if="step === 2" key="s2" class="jc-card p-6 space-y-5">
        <div class="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h2 class="text-lg font-extrabold flex items-center gap-2 text-white">
              <BookOpen class="w-5 h-5 text-amber-400" /> 第 2 步：不认识英文？先认熟这 16 个高频词和 10 个符号！
            </h2>
            <p class="text-xs jc-muted mt-1">不需要背整本英语词典，Java 里天天见面的核心词其实就这么几个，点卡片就能标记「我记住啦」。</p>
          </div>

          <div class="flex p-1 rounded-full bg-white/[0.06] border border-white/[0.09] shrink-0">
            <button
              class="miuix-pill px-3.5 py-1.5 text-xs font-bold"
              :class="step2Tab === 'vocab' ? 'bg-amber-400 text-slate-950' : 'jc-muted hover:text-white'"
              @click="step2Tab = 'vocab'; sfx.click()"
            >必认单词 (16)</button>
            <button
              class="miuix-pill px-3.5 py-1.5 text-xs font-bold"
              :class="step2Tab === 'symbols' ? 'bg-sky-400 text-slate-950' : 'jc-muted hover:text-white'"
              @click="step2Tab = 'symbols'; sfx.click()"
            >符号避坑 (10)</button>
          </div>
        </div>

        <template v-if="step2Tab === 'vocab'">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <div class="flex flex-wrap gap-1.5">
              <button
                v-for="cat in VOCAB_CATEGORIES"
                :key="cat.id"
                class="miuix-pill px-3 py-1 text-xs font-semibold border"
                :class="vocabCat === cat.id ? 'bg-white/[0.15] border-white/25 text-white' : 'jc-card-subtle jc-muted hover:text-white'"
                @click="vocabCat = cat.id; sfx.tick()"
              >{{ cat.label }}</button>
            </div>
            <span class="text-xs font-bold text-emerald-400">已点亮 {{ masteredWords.size }} / {{ VOCAB_CARDS.length }}</span>
          </div>

          <div class="grid grid-cols-1 sm:grid-cols-2 gap-3 max-h-[480px] overflow-y-auto pr-1">
            <button
              v-for="v in filteredVocab"
              :key="v.id"
              class="jc-card-subtle p-4 text-left space-y-2 border-2 relative"
              style="transition: border-color 0.22s var(--ease-ios), background-color 0.22s var(--ease-ios);"
              :class="masteredWords.has(v.id) ? 'border-emerald-400/60 bg-emerald-500/[0.06]' : 'border-transparent hover:border-white/20'"
              @click="toggleMastered(v.id)"
            >
              <div class="flex items-start justify-between gap-2">
                <div class="flex flex-wrap items-center gap-2">
                  <code class="px-2 py-0.5 rounded-lg bg-slate-950 font-mono text-sm font-black" :style="{ color: v.accent }">{{ v.word }}</code>
                  <span class="text-[11px] jc-muted">{{ v.phonetic }}</span>
                </div>
                <span
                  class="px-2 py-0.5 rounded-full text-[10px] font-bold shrink-0 flex items-center gap-0.5"
                  :class="masteredWords.has(v.id) ? 'bg-emerald-500/20 text-emerald-300' : 'bg-white/[0.07] jc-muted'"
                >
                  <Check v-if="masteredWords.has(v.id)" class="w-3 h-3" />
                  {{ masteredWords.has(v.id) ? '已记住' : '点我标记' }}
                </span>
              </div>
              <div class="text-sm font-bold text-white">原意：{{ v.meaning }}</div>
              <p class="text-xs jc-muted leading-relaxed">💡 {{ v.metaphor }}</p>
              <div class="rounded-lg bg-slate-950/75 px-2.5 py-1.5 space-y-0.5">
                <div class="font-mono text-xs text-sky-300">{{ v.code }}</div>
                <div class="text-[11px] text-slate-400">→ {{ v.explain }}</div>
              </div>
            </button>
          </div>
        </template>

        <template v-else>
          <div class="grid grid-cols-1 md:grid-cols-2 gap-3 max-h-[480px] overflow-y-auto pr-1">
            <div v-for="sym in SYMBOL_CARDS" :key="sym.name" class="jc-card-subtle p-3.5 space-y-2">
              <div class="flex items-center justify-between gap-2">
                <span class="text-sm font-bold text-white">{{ sym.name }}</span>
                <div class="flex items-center gap-1.5 font-mono text-xs">
                  <span class="px-2 py-0.5 rounded bg-emerald-500/20 border border-emerald-500/35 text-emerald-300 font-bold">✓ {{ sym.good }}</span>
                  <span class="px-2 py-0.5 rounded bg-rose-500/20 border border-rose-500/35 text-rose-300 line-through">✗ {{ sym.bad }}</span>
                </div>
              </div>
              <div class="text-xs text-amber-300 font-semibold">比喻：{{ sym.analog }}</div>
              <p class="text-xs jc-muted leading-relaxed">{{ sym.tip }}</p>
              <code class="block font-mono text-xs text-sky-300 bg-slate-950/70 px-2.5 py-1 rounded">{{ sym.example }}</code>
            </div>
          </div>
        </template>
      </section>

      <!-- Step 3: X-Ray Clickable HelloJava + Intentional Errors -->
      <section v-else-if="step === 3" key="s3" class="jc-card p-6 space-y-5">
        <div>
          <h2 class="text-lg font-extrabold flex items-center gap-2 text-white">
            <Hand class="w-5 h-5 text-amber-400" /> 第 3 步：X 光逐词拆解第一句真代码
          </h2>
          <p class="text-sm jc-muted mt-1">点一点下面的发光词片看人话翻译，还可以亲手运行本机 JDK 27，甚至故意制造一次报错！</p>
        </div>

        <div class="flex flex-wrap gap-2">
          <button
            v-for="tk in HELLO_TOKENS"
            :key="tk.text"
            class="px-2.5 py-1.5 rounded-lg border font-mono text-xs font-bold"
            style="transition: transform 0.2s var(--ease-ios-spring), border-color 0.2s var(--ease-ios);"
            :class="selectedToken.text === tk.text
              ? 'bg-amber-500/20 border-amber-400 scale-105 shadow'
              : 'jc-card-subtle hover:border-amber-400/50'"
            @click="selectedToken = tk; sfx.tick()"
          >
            <span :class="tk.color">{{ tk.text }}</span>
          </button>
        </div>

        <div class="p-4 rounded-xl border border-amber-500/40 bg-amber-500/10 text-sm flex items-start gap-3 animate-pop">
          <code class="px-2.5 py-1 rounded-lg bg-slate-950 font-mono text-amber-300 font-bold shrink-0">{{ selectedToken.text }}</code>
          <span class="leading-relaxed">{{ selectedToken.desc }}</span>
        </div>

        <div class="jc-card-subtle p-4 space-y-2.5 font-mono text-sm">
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

        <div class="flex flex-wrap items-center gap-2.5">
          <button class="jc-btn-primary px-5 py-2.5 text-sm flex items-center gap-2 disabled:opacity-50" :disabled="helloRunning" @click="runStep3('ok')">
            <Play class="w-4 h-4" /> {{ helloRunning ? 'JDK 27 运行中...' : '正常编译运行' }}
          </button>
          <button class="jc-btn-secondary px-4 py-2.5 text-sm flex items-center gap-1.5 text-rose-300 border-rose-500/40" :disabled="helloRunning" @click="runStep3('missing')">
            <Bug class="w-4 h-4" /> 故意删掉分号 ;
          </button>
          <button class="jc-btn-secondary px-4 py-2.5 text-sm flex items-center gap-1.5 text-amber-300 border-amber-500/40" :disabled="helloRunning" @click="runStep3('chinese')">
            <Keyboard class="w-4 h-4" /> 故意打中文分号 ；
          </button>
        </div>

        <div v-if="helloOutput" class="relative overflow-hidden jc-card-subtle p-4 font-mono">
          <div class="text-[11px] jc-muted mb-1">本机 JDK 27 真实输出：</div>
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

      <!-- Step 4: Guided 2D Object Stage -->
      <section v-else-if="step === 4" key="s4" class="jc-card p-6 space-y-4">
        <div class="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 class="text-lg font-extrabold text-white">第 4 步：手把手迷你 2D 舞台（跟着发光按钮点！）</h2>
            <p class="text-xs jc-muted mt-0.5">记住万能公式：<strong>hero（英雄） .（的） 动作名 ( ) ;（结束）</strong></p>
          </div>
          <div class="px-3 py-1.5 rounded-full bg-amber-500/15 border border-amber-400/50 text-xs font-bold text-amber-300">
            {{ s4Coach.text }}
          </div>
        </div>

        <div class="grid grid-cols-1 lg:grid-cols-12 gap-4 items-start">
          <div class="lg:col-span-5 space-y-2.5">
            <button
              class="w-full jc-btn-secondary p-3.5 text-left flex items-center justify-between"
              :class="s4Coach.cmd === 'right' ? 'border-amber-400 animate-guide-pulse bg-amber-500/10' : ''"
              @click="s4Cmd('right')"
            >
              <span class="font-mono text-sm text-sky-300 font-bold">hero.moveRight();</span>
              <span class="text-xs jc-muted">向右跳 1 格</span>
            </button>
            <button
              class="w-full jc-btn-secondary p-3.5 text-left flex items-center justify-between"
              :class="s4Coach.cmd === 'gem' ? 'border-amber-400 animate-guide-pulse bg-amber-500/10' : ''"
              @click="s4Cmd('gem')"
            >
              <span class="font-mono text-sm text-cyan-300 font-bold">hero.collectGem();</span>
              <span class="text-xs jc-muted">捡起宝石</span>
            </button>
            <button
              class="w-full jc-btn-secondary p-3.5 text-left flex items-center justify-between"
              :class="s4Coach.cmd === 'attack' ? 'border-amber-400 animate-guide-pulse bg-amber-500/10' : ''"
              @click="s4Cmd('attack')"
            >
              <span class="font-mono text-sm text-rose-300 font-bold">hero.attack("right");</span>
              <span class="text-xs jc-muted">击败右侧怪</span>
            </button>

            <button class="jc-btn-secondary px-3 py-1.5 text-xs flex items-center gap-1" @click="s4Reset">
              <RotateCcw class="w-3.5 h-3.5" /> 重置舞台
            </button>

            <div class="jc-card-subtle p-3">
              <div class="text-[11px] jc-muted mb-1">自动生成的 Java 代码清单：</div>
              <pre class="font-mono text-xs text-emerald-300 max-h-36 overflow-y-auto">{{ s4Log.length ? s4Log.join('\n') : '// 跟着金色发光按钮点点看！' }}</pre>
            </div>
          </div>

          <div class="lg:col-span-7">
            <ArenaCanvas
              :level="miniLevel"
              :hero-avatar="store.profile.avatar"
              :hero-pos="s4Pos"
              :collected-gems="s4Gems"
              :opened-doors="new Set()"
              :defeated-enemies="s4Dead"
              :enemies-hp="s4Hp"
              :last-event="s4Event"
              :passed="s4Passed"
              :speech="s4Passed ? '学会点号调用啦!' : ''"
            />
          </div>
        </div>
      </section>

      <!-- Step 5: 5-Type Variable Box Lab + = vs == -->
      <section v-else-if="step === 5" key="s5" class="jc-card p-6 space-y-5">
        <div>
          <h2 class="text-lg font-extrabold text-white">第 5 步：变量收纳盒（5 种最常用盒子 + 高频报错体验）</h2>
          <p class="text-sm jc-muted mt-1">变量就是贴着标签的收纳盒，<strong>什么类型的盒子只能装对应的东西</strong>，装错编译器立刻弹回报错！</p>
        </div>

        <div class="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3" :class="boxShake ? 'animate-shake' : ''">
          <div
            v-for="b in VAR_BOXES"
            :key="b.id"
            class="jc-card-subtle p-3.5 border-2"
            style="transition: border-color 0.24s var(--ease-ios), box-shadow 0.28s var(--ease-ios);"
            :style="{
              borderColor: activeBox === b.id ? b.color : 'var(--border-color)',
              boxShadow: boxFlash === b.id ? `0 0 22px ${b.color}` : 'none',
            }"
          >
            <div class="text-xs font-extrabold" :style="{ color: b.color }">{{ b.label }}</div>
            <div class="my-2.5 py-2 rounded-lg bg-slate-950/80 text-center font-mono text-sm font-black text-white border border-white/10">
              {{ boxValues[b.id] }}
            </div>
            <p class="text-[11px] jc-muted leading-snug">{{ b.desc }}</p>
          </div>
        </div>

        <div class="flex flex-wrap gap-2">
          <button class="jc-btn-secondary px-3 py-2 text-xs font-mono" @click="testPut('999', 'int', true, '装入成功！999 是整数，稳稳放进 int 盒子。')">int hp = 999;</button>
          <button class="jc-btn-secondary px-3 py-2 text-xs font-mono" @click="testPut('false', 'boolean', true, '装入成功！开关盒 boolean 专门存 true / false。')">boolean hasKey = false;</button>
          <button class="jc-btn-secondary px-3 py-2 text-xs font-mono" @click="testPut('2', 'int', true, '装入成功！两个整数相除 5 / 2 = 2（小数直接舍去），期末高频考点！')">int r = 5 / 2;</button>
          <button class="jc-btn-secondary px-3 py-2 text-xs font-mono text-rose-200" @click="testPut('3.14', 'double', false, '弹回报错！小数默认是 double，放进 float 必须加 f：3.14f！')">float pi = 3.14;</button>
          <button class="jc-btn-secondary px-3 py-2 text-xs font-mono text-rose-200" @click="testPut('a', 'char', false, '弹回报错！双引号 &quot;a&quot; 是 String，char 必须用单引号 \'a\'！')">char ch = "a";</button>
          <button class="jc-btn-secondary px-3 py-2 text-xs font-mono text-rose-200" @click="testPut('100', 'int', false, '弹回报错！加了双引号的 &quot;100&quot; 是文字而不是数字，不能装进 int 盒子！')">int x = "100";</button>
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

        <!-- = vs == quick contrast -->
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
          <div class="rounded-xl p-3.5 border border-sky-500/30 bg-sky-500/10 space-y-1">
            <div class="font-bold text-sky-300 font-mono">单等号 = （装进去）</div>
            <p class="jc-muted leading-relaxed"><code>int hp = 100;</code> 意思是“把 100 放进名叫 hp 的盒子里”。</p>
          </div>
          <div class="rounded-xl p-3.5 border border-amber-500/30 bg-amber-500/10 space-y-1">
            <div class="font-bold text-amber-300 font-mono">双等号 == （问一样吗）</div>
            <p class="jc-muted leading-relaxed"><code>hp == 100</code> 是在问“盒子里的数字是不是 100？”答案只有 true / false。</p>
          </div>
        </div>
      </section>

      <!-- Step 6: Interactive if / else if / else + Logic Gates -->
      <section v-else-if="step === 6" key="s6" class="jc-card p-6 space-y-5">
        <div>
          <h2 class="text-lg font-extrabold flex items-center gap-2 text-white">
            <GitBranch class="w-5 h-5 text-amber-400" /> 第 6 步：if / else 判断（让电脑学会看情况做决定）
          </h2>
          <p class="text-sm jc-muted mt-1 leading-relaxed">
            <strong>if</strong> = 如果，<strong>else if</strong> = 否则如果，<strong>else</strong> = 否则（以上都不满足就走这条兜底路）。拖动下面血量滑块，亲眼看电脑选哪条路！
          </p>
        </div>

        <!-- HP Decision Workbench -->
        <div class="grid grid-cols-1 lg:grid-cols-12 gap-4">
          <div class="lg:col-span-5 jc-card-subtle p-4 space-y-4">
            <div class="flex items-center justify-between">
              <span class="text-sm font-bold text-white">拖动英雄当前血量</span>
              <span
                class="font-mono text-2xl font-black tabular-nums"
                :class="hpBranch === 'high' ? 'text-emerald-400' : (hpBranch === 'mid' ? 'text-amber-400' : 'text-rose-400')"
              >{{ heroHp }} HP</span>
            </div>
            <input v-model.number="heroHp" type="range" min="0" max="100" class="w-full accent-amber-400" />
            <div class="h-3 rounded-full bg-white/10 overflow-hidden">
              <div
                class="h-full rounded-full"
                :style="{
                  width: heroHp + '%',
                  backgroundColor: hpBranch === 'high' ? '#30d158' : (hpBranch === 'mid' ? '#ff9f0a' : '#ff453a'),
                  transition: 'width 200ms var(--ease-ios), background-color 240ms var(--ease-ios)',
                }"
              />
            </div>

            <div class="rounded-xl p-3 bg-slate-950/75 text-center space-y-1">
              <div class="text-[11px] jc-muted">英雄最终决定</div>
              <div class="text-base font-black" :class="hpBranch === 'high' ? 'text-emerald-300' : (hpBranch === 'mid' ? 'text-amber-300' : 'text-rose-300')">
                {{ hpBranch === 'high' ? '满血冲锋！attack()' : (hpBranch === 'mid' ? '喝瓶红药！drinkPotion()' : '赶紧撤退！retreat()') }}
              </div>
            </div>
          </div>

          <div class="lg:col-span-7 jc-card-subtle p-4 font-mono text-xs sm:text-sm space-y-2">
            <div
              class="p-3 rounded-xl border-l-4 flex flex-wrap items-center justify-between gap-2"
              style="transition: background-color 0.22s var(--ease-ios), opacity 0.22s var(--ease-ios);"
              :class="hpBranch === 'high' ? 'bg-emerald-500/18 border-emerald-400 text-emerald-100' : 'bg-white/[0.03] border-white/15 opacity-55'"
            >
              <span><strong class="text-amber-300">if</strong> (hp &gt;= 80) { hero.attack(); }</span>
              <span class="text-[11px] font-bold">{{ heroHp >= 80 ? 'true ✓ 走这条' : 'false ✗ 跳过' }}</span>
            </div>

            <div
              class="p-3 rounded-xl border-l-4 flex flex-wrap items-center justify-between gap-2"
              style="transition: background-color 0.22s var(--ease-ios), opacity 0.22s var(--ease-ios);"
              :class="hpBranch === 'mid' ? 'bg-amber-500/18 border-amber-400 text-amber-100' : 'bg-white/[0.03] border-white/15 opacity-55'"
            >
              <span><strong class="text-amber-300">else if</strong> (hp &gt;= 30) { hero.drinkPotion(); }</span>
              <span class="text-[11px] font-bold">
                {{ hpBranch === 'high' ? '跳过（前面已命中）' : (heroHp >= 30 ? 'true ✓ 走这条' : 'false ✗ 跳过') }}
              </span>
            </div>

            <div
              class="p-3 rounded-xl border-l-4 flex flex-wrap items-center justify-between gap-2"
              style="transition: background-color 0.22s var(--ease-ios), opacity 0.22s var(--ease-ios);"
              :class="hpBranch === 'low' ? 'bg-rose-500/18 border-rose-400 text-rose-100' : 'bg-white/[0.03] border-white/15 opacity-55'"
            >
              <span><strong class="text-amber-300">else</strong> { hero.retreat(); }</span>
              <span class="text-[11px] font-bold">{{ hpBranch === 'low' ? '前面全 false ✓ 兜底走这条' : '跳过' }}</span>
            </div>

            <div class="pt-2 flex flex-wrap gap-1.5 text-[11px]">
              <span v-for="op in COMPARE_OPS" :key="op.op" class="px-2 py-1 rounded-lg bg-slate-950/80 border border-white/10">
                <code class="text-sky-300 font-bold">{{ op.op }}</code> <span class="jc-muted">{{ op.label }}</span>
              </span>
            </div>
          </div>
        </div>

        <!-- Combined Conditions: && / || / ! -->
        <div class="jc-card-subtle p-4 space-y-3">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <h3 class="text-sm font-extrabold text-white">组合条件小实验：&&（并且）/ ||（或者）/ !（取反）</h3>
            <code class="px-2.5 py-1 rounded-lg bg-slate-950 text-sky-300 font-mono text-xs">{{ logicCode }}</code>
          </div>
          <div class="flex flex-wrap items-center gap-2">
            <button
              class="miuix-pill px-3 py-1.5 text-xs font-bold border"
              :class="hasKey ? 'bg-emerald-500/20 border-emerald-400 text-emerald-300' : 'bg-white/5 border-white/15 jc-muted'"
              @click="hasKey = !hasKey; sfx.tick()"
            >有钥匙 hasKey = {{ hasKey }}</button>
            <button
              class="miuix-pill px-3 py-1.5 text-xs font-bold border"
              :class="invertKey ? 'bg-purple-500/20 border-purple-400 text-purple-200' : 'bg-white/5 border-white/15 jc-muted'"
              @click="invertKey = !invertKey; sfx.tick()"
            >{{ invertKey ? '已加 ! 取反' : '加 ! 取反' }}</button>
            <button
              class="miuix-pill px-3 py-1.5 text-xs font-bold border border-amber-400/50 bg-amber-500/15 text-amber-300 font-mono"
              @click="logicOp = logicOp === '&&' ? '||' : '&&'; sfx.click()"
            >{{ logicOp === '&&' ? '&&（两个都要 true）' : '||（满足一个就 true）' }}</button>
            <button
              class="miuix-pill px-3 py-1.5 text-xs font-bold border"
              :class="hpEnough ? 'bg-emerald-500/20 border-emerald-400 text-emerald-300' : 'bg-white/5 border-white/15 jc-muted'"
              @click="hpEnough = !hpEnough; sfx.tick()"
            >血量够 hpEnough = {{ hpEnough }}</button>

            <span
              class="ml-auto px-3.5 py-1.5 rounded-full text-xs font-black"
              :class="chestOpen ? 'bg-emerald-500/20 text-emerald-300 border border-emerald-400/40' : 'bg-rose-500/20 text-rose-300 border border-rose-400/40'"
            >
              {{ chestOpen ? '结果 true → 宝箱开启' : '结果 false → 暂时打不开' }}
            </span>
          </div>
        </div>
      </section>

      <!-- Step 7: for 3-Part X-Ray + while Potion + break/continue -->
      <section v-else-if="step === 7" key="s7" class="jc-card p-6 space-y-5">
        <div>
          <h2 class="text-lg font-extrabold flex items-center gap-2 text-white">
            <Repeat class="w-5 h-5 text-amber-400" /> 第 7 步：循环（for / while / break / continue）
          </h2>
          <p class="text-xs jc-muted mt-1">
            一句话区分：<strong>提前知道要重复几圈 → 用 <code>for</code></strong>；<strong>只知道什么时候停下 → 用 <code>while</code></strong>。
          </p>
        </div>

        <!-- Part A: for 3-part anatomy -->
        <div class="jc-card-subtle p-4 space-y-3">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <div class="font-mono text-sm sm:text-base flex flex-wrap items-center gap-1.5">
              <span class="text-purple-300 font-bold">for (</span>
              <button
                v-for="part in FOR_PARTS"
                :key="part.id"
                class="px-2.5 py-1 rounded-lg border-2 font-bold"
                style="transition: transform 0.2s var(--ease-ios-spring), border-color 0.2s var(--ease-ios);"
                :style="{
                  borderColor: activeForPart === part.id ? part.color : 'rgba(255,255,255,0.12)',
                  color: part.color,
                  backgroundColor: activeForPart === part.id ? 'rgba(255,255,255,0.08)' : 'rgba(6,7,12,0.55)',
                }"
                @click="activeForPart = part.id; sfx.tick()"
              >{{ part.id === 'cond' ? `i < ${loopN}` : part.code }}</button>
              <span class="text-purple-300 font-bold">) { hero.moveRight(); }</span>
            </div>

            <div class="flex items-center gap-2 text-xs font-bold">
              <span>N =</span>
              <input v-model.number="loopN" type="range" min="1" max="5" class="w-24 accent-amber-400" @change="resetForDemo" />
              <span class="font-mono text-amber-300 text-base">{{ loopN }}</span>
            </div>
          </div>

          <div class="rounded-xl p-3 bg-slate-950/75 border border-white/10 text-xs flex flex-wrap items-center justify-between gap-2">
            <div>
              <strong :style="{ color: selectedForPart.color }">{{ selectedForPart.badge }} · {{ selectedForPart.meaning }}</strong>
              <div class="jc-muted mt-0.5">{{ selectedForPart.detail }}</div>
            </div>
            <span class="px-2.5 py-1 rounded-full bg-white/[0.06] text-[11px] text-slate-200 shrink-0">{{ selectedForPart.freq }}</span>
          </div>

          <div class="flex flex-wrap items-center gap-2">
            <button class="jc-btn-secondary px-4 py-1.5 text-xs font-bold flex items-center gap-1" :disabled="loopRunning" @click="stepForDemo">
              <SkipForward class="w-3.5 h-3.5 text-sky-400" /> {{ loopPhase === 'done' ? '重新单步' : '单步看执行顺序' }}
            </button>
            <button class="jc-btn-primary px-4 py-1.5 text-xs flex items-center gap-1" :disabled="loopRunning" @click="runForAuto">
              <Play class="w-3.5 h-3.5" /> {{ loopRunning ? '奔跑中...' : '一键自动连跳' }}
            </button>
            <button class="jc-btn-secondary px-3 py-1.5 text-xs flex items-center gap-1" @click="resetForDemo">
              <RotateCcw class="w-3.5 h-3.5" /> 重置
            </button>
            <span class="text-xs text-amber-300 ml-auto">{{ loopExplain }}</span>
          </div>

          <ArenaCanvas
            :level="s7Level"
            :hero-avatar="store.profile.avatar"
            :hero-pos="s7Pos"
            :collected-gems="s7Gems"
            :opened-doors="new Set()"
            :defeated-enemies="new Set()"
            :last-event="s7Event"
            :passed="s7Passed"
            :speech="loopI !== null ? `i = ${loopI}` : ''"
          />
        </div>

        <!-- Part B: while potion loop & Part C: break/continue -->
        <div class="grid grid-cols-1 lg:grid-cols-2 gap-4">
          <div class="jc-card-subtle p-4 space-y-3">
            <div class="flex items-center justify-between">
              <h3 class="text-sm font-extrabold text-white">while（只要条件成立就一直喝药）</h3>
              <span class="font-mono text-xs text-emerald-300">HP: {{ whileHp }}/100 · 已喝 {{ whileSips }} 口</span>
            </div>
            <pre class="font-mono text-xs bg-slate-950/75 rounded-lg p-2.5 text-slate-200"><span class="text-emerald-300">while</span> (hp &lt; 100) { hp += 25; } <span class="text-slate-400">// {{ whileHp < 100 ? 'true 继续喝!' : 'false 满血停!' }}</span></pre>
            <div class="h-2.5 rounded-full bg-white/10 overflow-hidden">
              <div class="h-full bg-gradient-to-r from-rose-400 via-amber-400 to-emerald-400 rounded-full" :style="{ width: whileHp + '%', transition: 'width 260ms var(--ease-ios)' }" />
            </div>
            <div class="flex flex-wrap gap-2">
              <button class="jc-btn-secondary px-3 py-1.5 text-xs" :disabled="whileRunning" @click="sipOnce">喝一口 (+25)</button>
              <button class="jc-btn-primary px-3.5 py-1.5 text-xs" :disabled="whileRunning" @click="runWhileAuto">自动循环喝满</button>
              <button class="jc-btn-secondary px-3 py-1.5 text-xs" @click="resetWhile">重置 (30 HP)</button>
            </div>
          </div>

          <div class="jc-card-subtle p-4 space-y-3">
            <div class="flex items-center justify-between gap-2">
              <h3 class="text-sm font-extrabold text-white">break vs continue 走廊演示</h3>
              <span class="text-[11px] jc-muted">遇到第 3 格炸弹时：</span>
            </div>
            <div class="grid grid-cols-5 gap-2">
              <div
                v-for="(tile, ti) in ctrlTiles"
                :key="ti"
                class="rounded-xl py-2.5 text-center border text-lg relative"
                style="transition: transform 0.22s var(--ease-ios-spring), border-color 0.22s var(--ease-ios), background-color 0.22s var(--ease-ios);"
                :class="[
                  ctrlIdx === ti ? 'scale-105 border-amber-400 bg-amber-500/20' : 'border-white/10 bg-slate-950/60',
                  ctrlState[ti] === 'got' ? 'border-emerald-400/60 bg-emerald-500/15' : '',
                  ctrlState[ti] === 'skip' ? 'opacity-45 border-sky-400/60' : '',
                  ctrlState[ti] === 'stop' ? 'border-rose-400 bg-rose-500/25' : '',
                ]"
              >
                <div>{{ tile }}</div>
                <div class="text-[10px] font-mono jc-muted mt-0.5">
                  {{ ctrlState[ti] === 'got' ? '已捡' : (ctrlState[ti] === 'skip' ? '跳过' : (ctrlState[ti] === 'stop' ? '停止!' : `#${ti + 1}`)) }}
                </div>
              </div>
            </div>
            <div class="flex flex-wrap gap-2">
              <button class="jc-btn-secondary px-3.5 py-1.5 text-xs font-bold text-sky-300 border-sky-500/40" @click="runCtrlDemo('continue')">演 continue（跳过炸弹继续捡）</button>
              <button class="jc-btn-secondary px-3.5 py-1.5 text-xs font-bold text-rose-300 border-rose-500/40" @click="runCtrlDemo('break')">演 break（遇炸弹立刻停止）</button>
            </div>
          </div>
        </div>
      </section>

      <!-- Step 8: 4-question confidence check + Graduation -->
      <section v-else key="s8" class="jc-card p-6 space-y-5">
        <div class="text-center space-y-2">
          <img :src="'/coco-assets/pages/play/' + store.profile.avatar" class="w-16 h-16 mx-auto rounded-2xl border-2 border-amber-400 animate-float-idle" />
          <h2 class="text-2xl font-black text-amber-400">毕业前 4 道信心小测（已答对 {{ quizCorrectCount }} / {{ GRAD_QUIZ.length }}）</h2>
          <p class="text-xs jc-muted">全部用刚才亲手玩过的内容出题，答完直接进入第一关「Lv.1 积木模式」！</p>
        </div>

        <div class="grid grid-cols-1 md:grid-cols-2 gap-4 text-sm">
          <div v-for="q in GRAD_QUIZ" :key="q.id" class="jc-card-subtle p-4 space-y-3">
            <div class="font-bold text-white">{{ q.id }}. {{ q.question }}</div>
            <pre v-if="q.code" class="font-mono text-xs bg-slate-950/80 text-sky-200 px-3 py-2 rounded-lg overflow-x-auto">{{ q.code }}</pre>
            <div class="flex flex-wrap gap-2">
              <button
                v-for="(opt, oi) in q.options"
                :key="oi"
                class="flex-1 min-w-[110px] jc-btn-secondary py-2 px-2.5 text-xs font-mono"
                :class="quizChoices[q.id] === oi
                  ? (opt.ok ? 'border-emerald-400 bg-emerald-500/20 text-emerald-300' : 'border-rose-400 bg-rose-500/20 text-rose-300')
                  : ''"
                @click="pickQuizOption(q.id, oi, opt.ok)"
              >{{ opt.label }}</button>
            </div>
            <div
              v-if="quizChoices[q.id] !== undefined && !q.options[quizChoices[q.id]]?.ok"
              class="text-xs text-rose-300 flex items-start gap-1.5"
            >
              <ShieldAlert class="w-3.5 h-3.5 shrink-0 mt-0.5" />
              <span>{{ q.options[quizChoices[q.id]].hint }}</span>
            </div>
            <div
              v-if="quizChoices[q.id] !== undefined && q.options[quizChoices[q.id]]?.ok"
              class="text-xs text-emerald-300 font-semibold flex items-center gap-1"
            >
              <CheckCircle2 class="w-3.5 h-3.5 shrink-0" />
              <span>{{ q.okMsg }}</span>
            </div>
          </div>
        </div>

        <div class="text-center pt-2">
          <button class="jc-btn-primary px-8 py-3 text-base inline-flex items-center gap-2 shadow-xl" @click="finishTutorial">
            <Rocket class="w-5 h-5" /> {{ allQuizDone ? '满级毕业！进入第一关 2D 战场' : '进入第一关 2D 战场（积木模式）' }}
          </button>
        </div>
      </section>
    </Transition>

    <!-- Bottom Stepper -->
    <div class="flex items-center justify-between">
      <button class="jc-btn-secondary px-4 py-2 text-sm flex items-center gap-1 disabled:opacity-35" :disabled="step === 1" @click="goStep(step - 1)">
        <ChevronLeft class="w-4 h-4" /> 上一步
      </button>
      <span class="text-xs jc-muted">第 {{ step }} / {{ TOTAL_STEPS }} 步</span>
      <button v-if="step < TOTAL_STEPS" class="jc-btn-primary px-5 py-2 text-sm flex items-center gap-1" @click="goStep(step + 1)">
        下一步 <ChevronRight class="w-4 h-4" />
      </button>
      <button v-else class="jc-btn-primary px-5 py-2 text-sm flex items-center gap-1" @click="finishTutorial">
        去闯第一关 <Rocket class="w-4 h-4" />
      </button>
    </div>
  </div>
</template>
