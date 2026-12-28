<script setup lang="ts">
import { ref, computed, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import {
  GraduationCap, ChevronLeft, ChevronRight, Play, RotateCcw, Sparkles,
  CheckCircle2, XCircle, Rocket, Bug, Hand, ShieldAlert, Keyboard,
  BookOpen, GitBranch, Repeat, SkipForward, Check, Eye, AlertTriangle, Wand2
} from 'lucide-vue-next'
import { useGameStore } from '../stores/gameStore'
import type { ArenaLevel, ErrorDiagnostic } from '../types'
import {
  TUTORIAL_STEPS,
  WARMUP_CARDS,
  SYMBOL_CARDS,
  VOCAB_CATEGORIES,
  VOCAB_CARDS,
  HELLO_CHIPS,
  HELLO_SLOTS,
  VAR_BOXES,
  VAR_DRAG_ITEMS,
  explainVarDropError,
  FOR_PARTS,
  COMPARE_OPS,
  GRAD_QUIZ,
  type VocabCategory,
  type HelloChip,
  type VarBoxId,
  type ForPartDef,
} from '../data/tutorialData'
import ArenaCanvas, { type ArenaAnimEvent } from '../components/ArenaCanvas.vue'
import ErrorDiagnosticPanel from '../components/ErrorDiagnosticPanel.vue'
import { sfx } from '../utils/sfx'
import { heroAvatarUrl } from '../utils/avatars'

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
  activeTipChipId.value = null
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

// ---------- Step 2: Interactive Active-Recall Flashcards & Symbol Spotter ----------
const step2Tab = ref<'vocab' | 'symbols'>('vocab')
const vocabCat = ref<'all' | VocabCategory>('all')
const masteredWords = ref<Set<string>>(new Set())
const vocabIdx = ref(0)
const vocabSlideDir = ref<'slide-next' | 'slide-prev'>('slide-next')
const vocabRevealed = ref(false)
const vocabWrongIdx = ref<number | null>(null)
const vocabWrongHint = ref('')
const vocabShake = ref(false)
const vocabShowJumper = ref(false)

const filteredVocab = computed(() => {
  if (vocabCat.value === 'all') return VOCAB_CARDS
  return VOCAB_CARDS.filter(v => v.category === vocabCat.value)
})

const curVocab = computed(() => {
  const list = filteredVocab.value
  return list[Math.min(vocabIdx.value, Math.max(0, list.length - 1))] || list[0]
})

const vocabPct = computed(() => Math.round((masteredWords.value.size / VOCAB_CARDS.length) * 100))

const vocabOptions = computed(() => {
  const v = curVocab.value
  if (!v) return []
  const raw = [
    { label: v.meaning, ok: true },
    { label: v.distractors[0], ok: false },
    { label: v.distractors[1], ok: false },
  ]
  // Deterministic rotation by card id length & char code so options vary yet never jump
  const shift = (v.id.charCodeAt(0) + v.id.length) % 3
  return [raw[shift], raw[(shift + 1) % 3], raw[(shift + 2) % 3]]
})

function setVocabCategory(cat: 'all' | VocabCategory) {
  vocabCat.value = cat
  vocabIdx.value = 0
  vocabRevealed.value = false
  vocabWrongIdx.value = null
  vocabWrongHint.value = ''
  sfx.tick()
}

function goVocab(target: number) {
  const list = filteredVocab.value
  if (!list.length) return
  const clamped = (target + list.length) % list.length
  vocabSlideDir.value = target >= vocabIdx.value ? 'slide-next' : 'slide-prev'
  vocabIdx.value = clamped
  vocabRevealed.value = masteredWords.value.has(list[clamped].id)
  vocabWrongIdx.value = null
  vocabWrongHint.value = ''
  sfx.pageTurn()
}

function markWordMastered(id: string) {
  if (!masteredWords.value.has(id)) {
    masteredWords.value = new Set([...masteredWords.value, id])
  }
}

function guessVocab(optIdx: number, ok: boolean) {
  if (!curVocab.value) return
  if (ok) {
    vocabRevealed.value = true
    vocabWrongIdx.value = null
    vocabWrongHint.value = ''
    markWordMastered(curVocab.value.id)
    sfx.gem()
  } else {
    vocabWrongIdx.value = optIdx
    vocabWrongHint.value = `再想想~ 读音线索：${curVocab.value.phonetic}（或点右侧「直接翻看详解」）`
    vocabShake.value = true
    sfx.error()
    window.setTimeout(() => { vocabShake.value = false }, 400)
  }
}

function revealVocabCard() {
  if (!curVocab.value) return
  vocabRevealed.value = true
  vocabWrongIdx.value = null
  vocabWrongHint.value = ''
  markWordMastered(curVocab.value.id)
  sfx.click()
}

// Mode B: Symbol Spotter (10 interactive rounds)
const symIdx = ref(0)
const symSlideDir = ref<'slide-next' | 'slide-prev'>('slide-next')
const symSolved = ref<Set<number>>(new Set())
const symPicked = ref<'good' | 'bad' | null>(null)
const symShake = ref(false)
const symShowCheat = ref(false)

const curSym = computed(() => SYMBOL_CARDS[symIdx.value] || SYMBOL_CARDS[0])
const symChoices = computed(() => {
  const s = curSym.value
  const goodItem = { kind: 'good' as const, text: s.good, tag: '候选 A' }
  const badItem = { kind: 'bad' as const, text: s.bad, tag: '候选 B' }
  return s.goodFirst
    ? [goodItem, { ...badItem, tag: '候选 B' }]
    : [{ ...badItem, tag: '候选 A' }, { ...goodItem, tag: '候选 B' }]
})

function goSym(target: number) {
  const len = SYMBOL_CARDS.length
  const next = (target + len) % len
  symSlideDir.value = target >= symIdx.value ? 'slide-next' : 'slide-prev'
  symIdx.value = next
  symPicked.value = symSolved.value.has(next) ? 'good' : null
  sfx.pageTurn()
}

function pickSym(kind: 'good' | 'bad') {
  symPicked.value = kind
  if (kind === 'good') {
    symSolved.value = new Set([...symSolved.value, symIdx.value])
    sfx.crit()
  } else {
    symShake.value = true
    sfx.error()
    window.setTimeout(() => { symShake.value = false }, 420)
  }
}

// ---------- Step 3: Apprentice Drag-and-Drop / Click-to-Place HelloJava Builder ----------
const placedSlots = ref<(string | null)[]>(HELLO_SLOTS.map(() => null))
const activeSlotIdx = ref<number>(0)
const dragOverSlot = ref<number | null>(null)
const draggingChipId = ref<string | null>(null)
const shakingSlot = ref<number | null>(null)
const activeTipChipId = ref<string | null>(null)
const s3Hint = ref('')

const helloMsg = ref('你好，Java 世界！')
const helloRunning = ref(false)
const helloOutput = ref('')
const helloPassed = ref(false)
const helloDiag = ref<ErrorDiagnostic | null>(null)

function getChip(id: string | null | undefined): HelloChip | undefined {
  if (!id) return undefined
  return HELLO_CHIPS.find(c => c.id === id)
}

function toggleChipTip(chipId: string) {
  activeTipChipId.value = activeTipChipId.value === chipId ? null : chipId
  sfx.tick()
}

function closeChipTip() {
  activeTipChipId.value = null
}

const usedChipIds = computed(() => new Set(placedSlots.value.filter(Boolean) as string[]))
const availableChips = computed(() => HELLO_CHIPS.filter(c => !usedChipIds.value.has(c.id)))
const s3Assembled = computed(() => placedSlots.value.every(Boolean))
const nextExpectedChipId = computed(() => {
  const idx = placedSlots.value.findIndex(v => !v)
  return idx >= 0 ? HELLO_SLOTS[idx].expectedId : null
})

const s3CoachText = computed(() => {
  if (s3Assembled.value) return '全部 6 个词片已拼好！点下方「正常编译运行」亲眼运行你的第一段真 Java！'
  const idx = placedSlots.value.findIndex(v => !v)
  if (idx < 0) return ''
  return HELLO_SLOTS[idx].hint
})

function syncNextActiveSlot() {
  const next = placedSlots.value.findIndex(v => !v)
  activeSlotIdx.value = next >= 0 ? next : -1
}

function tryPlaceChip(chipId: string, targetSlotIdx: number) {
  if (targetSlotIdx < 0 || targetSlotIdx >= HELLO_SLOTS.length) return
  if (placedSlots.value[targetSlotIdx]) {
    const nextEmpty = placedSlots.value.findIndex(v => !v)
    if (nextEmpty < 0) return
    targetSlotIdx = nextEmpty
  }
  const expected = HELLO_SLOTS[targetSlotIdx].expectedId
  if (chipId === expected) {
    const copy = [...placedSlots.value]
    copy[targetSlotIdx] = chipId
    placedSlots.value = copy
    s3Hint.value = ''
    activeTipChipId.value = null
    helloOutput.value = ''
    helloDiag.value = null
    syncNextActiveSlot()
    if (copy.every(Boolean)) sfx.crit()
    else sfx.gem()
  } else {
    shakingSlot.value = targetSlotIdx
    activeSlotIdx.value = targetSlotIdx
    s3Hint.value = `位置不对哦~ ${HELLO_SLOTS[targetSlotIdx].hint}`
    sfx.error()
    window.setTimeout(() => {
      if (shakingSlot.value === targetSlotIdx) shakingSlot.value = null
    }, 450)
  }
}

function onChipDragStart(e: DragEvent, chipId: string) {
  draggingChipId.value = chipId
  activeTipChipId.value = null
  e.dataTransfer?.setData('text/plain', chipId)
  if (e.dataTransfer) e.dataTransfer.effectAllowed = 'move'
  sfx.tick()
}

function onChipDragEnd() {
  draggingChipId.value = null
  dragOverSlot.value = null
}

function onSlotDrop(e: DragEvent, slotIdx: number) {
  const chipId = e.dataTransfer?.getData('text/plain') || draggingChipId.value
  dragOverSlot.value = null
  draggingChipId.value = null
  if (!chipId) return
  tryPlaceChip(chipId, slotIdx)
}

function removePlacedSlot(slotIdx: number) {
  if (!placedSlots.value[slotIdx]) return
  const copy = [...placedSlots.value]
  copy[slotIdx] = null
  placedSlots.value = copy
  activeSlotIdx.value = slotIdx
  s3Hint.value = ''
  helloOutput.value = ''
  helloDiag.value = null
  helloPassed.value = false
  sfx.tick()
}

function resetStep3Builder() {
  placedSlots.value = HELLO_SLOTS.map(() => null)
  activeSlotIdx.value = 0
  s3Hint.value = ''
  helloOutput.value = ''
  helloDiag.value = null
  helloPassed.value = false
  activeTipChipId.value = null
  sfx.tick()
}

function autoFillStep3Builder() {
  placedSlots.value = HELLO_SLOTS.map(s => s.expectedId)
  activeSlotIdx.value = -1
  s3Hint.value = ''
  activeTipChipId.value = null
  sfx.spell()
}

async function runStep3(mode: 'ok' | 'missing' | 'chinese') {
  if (helloRunning.value || !s3Assembled.value) return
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
// ---------- Step 5: 5-Type Variable Box Drag-and-Drop Lab ----------
const activeBox = ref<VarBoxId>('int')
const boxValues = ref<Record<string, string>>(
  Object.fromEntries(VAR_BOXES.map(b => [b.id, b.initValue])),
)
const boxFeedback = ref<{ ok: boolean; msg: string } | null>(null)
const boxFlash = ref('')
const s5SortedIds = ref<string[]>([])
const s5PlacedByBox = ref<Record<string, string[]>>({
  int: [],
  double: [],
  char: [],
  String: [],
  boolean: [],
})
const s5DraggingId = ref<string | null>(null)
const s5DragOverBox = ref<VarBoxId | null>(null)
const s5ShakingBox = ref<VarBoxId | null>(null)

const s5RemainingItems = computed(() =>
  VAR_DRAG_ITEMS.filter(item => !s5SortedIds.value.includes(item.id)),
)
const s5AllSorted = computed(() => s5SortedIds.value.length === VAR_DRAG_ITEMS.length)

function onVarDragStart(e: DragEvent, itemId: string) {
  s5DraggingId.value = itemId
  e.dataTransfer?.setData('text/plain', itemId)
  if (e.dataTransfer) e.dataTransfer.effectAllowed = 'move'
  sfx.tick()
}

function onVarDragEnd() {
  s5DraggingId.value = null
  s5DragOverBox.value = null
}

function tryDropVarItem(itemId: string, boxId: VarBoxId) {
  const item = VAR_DRAG_ITEMS.find(v => v.id === itemId)
  if (!item || s5SortedIds.value.includes(item.id)) return
  activeBox.value = boxId
  if (item.target === boxId) {
    s5SortedIds.value = [...s5SortedIds.value, item.id]
    const shown = item.displayVal || item.code
    s5PlacedByBox.value = {
      ...s5PlacedByBox.value,
      [boxId]: [...(s5PlacedByBox.value[boxId] || []), shown],
    }
    boxValues.value = { ...boxValues.value, [boxId]: shown }
    boxFeedback.value = { ok: true, msg: item.okMsg }
    boxFlash.value = boxId
    if (s5SortedIds.value.length === VAR_DRAG_ITEMS.length) sfx.victory()
    else sfx.gem()
    window.setTimeout(() => {
      if (boxFlash.value === boxId) boxFlash.value = ''
    }, 520)
  } else {
    boxFeedback.value = { ok: false, msg: explainVarDropError(item, boxId) }
    s5ShakingBox.value = boxId
    sfx.error()
    window.setTimeout(() => {
      if (s5ShakingBox.value === boxId) s5ShakingBox.value = null
    }, 450)
  }
}

function onVarBoxDrop(e: DragEvent, boxId: VarBoxId) {
  const itemId = e.dataTransfer?.getData('text/plain') || s5DraggingId.value
  s5DragOverBox.value = null
  s5DraggingId.value = null
  if (!itemId) return
  tryDropVarItem(itemId, boxId)
}

function resetStep5Lab() {
  s5SortedIds.value = []
  s5PlacedByBox.value = { int: [], double: [], char: [], String: [], boolean: [] }
  boxValues.value = Object.fromEntries(VAR_BOXES.map(b => [b.id, b.initValue]))
  boxFeedback.value = null
  s5DraggingId.value = null
  s5DragOverBox.value = null
  s5ShakingBox.value = null
  boxFlash.value = ''
  sfx.tick()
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

      <!-- Step 2: Focused Active-Recall Flashcard Trainer & Symbol Spotter -->
      <section v-else-if="step === 2" key="s2" class="jc-card p-6 space-y-5">
        <div class="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h2 class="text-lg font-extrabold flex items-center gap-2 text-white">
              <BookOpen class="w-5 h-5 text-amber-400" /> 第 2 步：主动回忆记单词 & 符号找茬闯关
            </h2>
            <p class="text-xs jc-muted mt-1">每次只专注一张卡，先猜再翻记忆牢 3 倍！全认熟后再进下一步拼代码。</p>
          </div>

          <div class="flex p-1 rounded-full bg-white/[0.06] border border-white/[0.09] shrink-0">
            <button
              class="miuix-pill px-3.5 py-1.5 text-xs font-bold"
              :class="step2Tab === 'vocab' ? 'bg-amber-400 text-slate-950' : 'jc-muted hover:text-white'"
              @click="step2Tab = 'vocab'; sfx.click()"
            >闪卡速记 ({{ masteredWords.size }}/16)</button>
            <button
              class="miuix-pill px-3.5 py-1.5 text-xs font-bold"
              :class="step2Tab === 'symbols' ? 'bg-sky-400 text-slate-950' : 'jc-muted hover:text-white'"
              @click="step2Tab = 'symbols'; sfx.click()"
            >符号找茬 ({{ symSolved.size }}/10)</button>
          </div>
        </div>

        <!-- Mode A: Single-Card Active-Recall Vocab Trainer -->
        <template v-if="step2Tab === 'vocab' && curVocab">
          <div class="space-y-2.5">
            <div class="flex flex-wrap items-center justify-between gap-2">
              <div class="flex flex-wrap gap-1.5">
                <button
                  v-for="cat in VOCAB_CATEGORIES"
                  :key="cat.id"
                  class="miuix-pill px-3 py-1 text-xs font-semibold border"
                  :class="vocabCat === cat.id ? 'bg-white/[0.15] border-white/25 text-white' : 'jc-card-subtle jc-muted hover:text-white'"
                  @click="setVocabCategory(cat.id)"
                >{{ cat.label }}</button>
              </div>
              <button
                class="text-xs text-sky-400 hover:underline font-semibold"
                @click="vocabShowJumper = !vocabShowJumper; sfx.tick()"
              >{{ vocabShowJumper ? '收起词表' : '速览全部词' }}</button>
            </div>

            <div class="h-1.5 rounded-full bg-white/[0.08] overflow-hidden">
              <div
                class="h-full rounded-full bg-gradient-to-r from-amber-400 via-sky-400 to-emerald-400"
                :style="{ width: vocabPct + '%', transition: 'width 380ms var(--ease-ios)' }"
              />
            </div>

            <div v-if="vocabShowJumper" class="flex flex-wrap gap-1.5 pt-1">
              <button
                v-for="(v, vi) in filteredVocab"
                :key="v.id"
                class="px-2.5 py-1 rounded-full font-mono text-[11px] border"
                :class="vi === vocabIdx
                  ? 'border-amber-400 bg-amber-500/20 text-amber-200 font-bold'
                  : (masteredWords.has(v.id) ? 'border-emerald-500/40 bg-emerald-500/12 text-emerald-300' : 'border-white/10 bg-white/[0.04] jc-muted')"
                @click="goVocab(vi)"
              >{{ masteredWords.has(v.id) ? '✓ ' : '' }}{{ v.word }}</button>
            </div>
          </div>

          <Transition :name="vocabSlideDir" mode="out-in">
            <div
              :key="curVocab.id"
              class="jc-card-subtle p-6 max-w-2xl mx-auto w-full space-y-5 border-2"
              :class="vocabShake ? 'animate-shake' : ''"
              :style="{ borderColor: vocabRevealed ? 'rgba(48, 209, 88, 0.45)' : 'rgba(255, 255, 255, 0.1)' }"
            >
              <!-- Word Hero -->
              <div class="flex items-start justify-between gap-3">
                <span class="px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-white/[0.07] text-slate-200">{{ curVocab.catLabel }}</span>
                <span class="text-xs font-mono jc-muted">第 {{ vocabIdx + 1 }} / {{ filteredVocab.length }} 张</span>
              </div>

              <div class="text-center py-2 space-y-2">
                <code
                  class="inline-block px-5 py-2 rounded-2xl bg-slate-950/90 font-mono text-2xl sm:text-3xl font-black border border-white/10 shadow-xl"
                  :style="{ color: curVocab.accent }"
                >{{ curVocab.word }}</code>
                <div class="text-xs jc-muted">{{ curVocab.phonetic }}</div>
              </div>

              <!-- Before Reveal: 3-Option Active Recall -->
              <div v-if="!vocabRevealed" class="space-y-3">
                <div class="text-xs font-bold text-center text-amber-300">猜猜它在 Java 里是什么意思？</div>
                <div class="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
                  <button
                    v-for="(opt, oi) in vocabOptions"
                    :key="oi"
                    class="p-3 rounded-xl border text-xs font-bold text-center"
                    style="transition: transform 0.2s var(--ease-ios-spring), border-color 0.2s var(--ease-ios), background-color 0.2s var(--ease-ios);"
                    :class="vocabWrongIdx === oi
                      ? 'border-rose-400 bg-rose-500/20 text-rose-200'
                      : 'bg-white/[0.045] border-white/10 text-slate-100 hover:border-amber-400/70 hover:bg-amber-500/10 hover:-translate-y-0.5'"
                    @click="guessVocab(oi, opt.ok)"
                  >{{ opt.label }}</button>
                </div>
                <div v-if="vocabWrongHint" class="text-xs text-rose-300 text-center">{{ vocabWrongHint }}</div>
                <div class="text-center pt-1">
                  <button class="text-xs text-sky-400 hover:underline inline-flex items-center gap-1" @click="revealVocabCard">
                    <Eye class="w-3.5 h-3.5" /> 直接翻看详解
                  </button>
                </div>
              </div>

              <!-- After Reveal: Meaning + Vivid Metaphor + Code -->
              <div v-else class="space-y-3 animate-pop">
                <div class="rounded-xl p-3.5 bg-emerald-500/12 border border-emerald-500/35 flex items-center gap-2 text-sm font-extrabold text-emerald-300">
                  <CheckCircle2 class="w-4 h-4 shrink-0" />
                  <span>原意：{{ curVocab.meaning }}</span>
                </div>
                <div class="rounded-xl p-3.5 bg-white/[0.04] border border-white/10 text-sm leading-relaxed text-slate-200">
                  💡 <strong>形象记忆：</strong>{{ curVocab.metaphor }}
                </div>
                <div class="rounded-xl p-3.5 bg-slate-950/85 border border-white/10 space-y-1">
                  <div class="font-mono text-sm text-sky-300 font-bold">{{ curVocab.code }}</div>
                  <div class="text-xs text-slate-400">→ {{ curVocab.explain }}</div>
                </div>
              </div>
            </div>
          </Transition>

          <div class="max-w-2xl mx-auto w-full flex items-center justify-between gap-3">
            <button class="jc-btn-secondary px-4 py-2 text-xs font-bold flex items-center gap-1" @click="goVocab(vocabIdx - 1)">
              <ChevronLeft class="w-4 h-4" /> 上一张
            </button>
            <button
              v-if="vocabRevealed && vocabIdx === filteredVocab.length - 1 && masteredWords.size < VOCAB_CARDS.length"
              class="jc-btn-primary px-5 py-2 text-xs font-bold"
              @click="step2Tab = 'symbols'; sfx.pageTurn()"
            >进入符号找茬挑战 →</button>
            <button
              v-else
              class="jc-btn-primary px-5 py-2 text-xs font-bold flex items-center gap-1"
              @click="goVocab(vocabIdx + 1)"
            >
              <span>{{ vocabIdx < filteredVocab.length - 1 ? '下一张' : '回到第 1 张' }}</span>
              <ChevronRight class="w-4 h-4" />
            </button>
          </div>
        </template>

        <!-- Mode B: Interactive Symbol Spotter (10 Rounds) -->
        <template v-else-if="step2Tab === 'symbols' && curSym">
          <div class="max-w-2xl mx-auto w-full space-y-4">
            <div class="flex flex-wrap items-center justify-between gap-2">
              <div class="flex flex-wrap items-center gap-1.5">
                <button
                  v-for="(s, si) in SYMBOL_CARDS"
                  :key="s.name"
                  class="w-7 h-7 rounded-full text-xs font-mono font-bold border"
                  style="transition: transform 0.18s var(--ease-ios-spring), background-color 0.2s var(--ease-ios);"
                  :class="si === symIdx
                    ? 'bg-sky-400 text-slate-950 border-sky-300 scale-110'
                    : (symSolved.has(si) ? 'bg-emerald-500/20 border-emerald-400/50 text-emerald-300' : 'bg-white/[0.05] border-white/10 jc-muted')"
                  @click="goSym(si)"
                >{{ si + 1 }}</button>
              </div>
              <button class="text-xs text-sky-400 hover:underline font-semibold" @click="symShowCheat = !symShowCheat; sfx.tick()">
                {{ symShowCheat ? '收起速查表' : '看全部对照速查' }}
              </button>
            </div>

            <Transition :name="symSlideDir" mode="out-in">
              <div
                :key="symIdx"
                class="jc-card-subtle p-6 space-y-5 border-2"
                :class="symShake ? 'animate-shake' : ''"
                :style="{ borderColor: symPicked === 'good' ? 'rgba(48, 209, 88, 0.45)' : 'rgba(255, 255, 255, 0.1)' }"
              >
                <div class="flex items-center justify-between gap-2 text-xs">
                  <span class="font-bold text-amber-300">第 {{ symIdx + 1 }} / 10 关 · 哪一个是 Java 真正认识的符号？</span>
                  <span class="jc-muted">{{ curSym.name }}</span>
                </div>

                <!-- Code Snippet with glowing [ ? ] slot -->
                <div class="rounded-2xl bg-slate-950/90 border border-white/10 p-4 text-center font-mono text-base sm:text-lg text-slate-200 overflow-x-auto">
                  <span>{{ curSym.snippetPrefix }}</span>
                  <span
                    class="inline-block mx-1 px-2.5 py-0.5 rounded-lg font-black border"
                    :class="symPicked === 'good'
                      ? 'bg-emerald-500/20 border-emerald-400 text-emerald-300'
                      : 'bg-amber-500/20 border-amber-400 text-amber-300 animate-guide-pulse'"
                  >{{ symPicked === 'good' ? curSym.good : '?' }}</span>
                  <span>{{ curSym.snippetSuffix }}</span>
                </div>

                <div class="grid grid-cols-2 gap-4">
                  <button
                    v-for="ch in symChoices"
                    :key="ch.tag"
                    class="py-5 px-4 rounded-2xl border-2 text-center space-y-1"
                    style="transition: transform 0.2s var(--ease-ios-spring), border-color 0.2s var(--ease-ios), background-color 0.2s var(--ease-ios);"
                    :class="symPicked === ch.kind
                      ? (ch.kind === 'good' ? 'border-emerald-400 bg-emerald-500/20 text-emerald-200' : 'border-rose-400 bg-rose-500/20 text-rose-200')
                      : 'bg-white/[0.045] border-white/15 hover:border-sky-400/70 hover:-translate-y-0.5'"
                    @click="pickSym(ch.kind)"
                  >
                    <div class="font-mono text-3xl font-black">{{ ch.text }}</div>
                    <div class="text-[11px] jc-muted">{{ ch.tag }}</div>
                  </button>
                </div>

                <div v-if="symPicked === 'bad'" class="rounded-xl p-3 bg-rose-500/15 border border-rose-500/35 text-xs text-rose-200 flex items-start gap-2 animate-pop">
                  <XCircle class="w-4 h-4 shrink-0 mt-0.5" />
                  <span>{{ curSym.tip }}</span>
                </div>
                <div v-if="symPicked === 'good'" class="rounded-xl p-3.5 bg-emerald-500/12 border border-emerald-500/35 text-xs text-emerald-200 space-y-1 animate-pop">
                  <div class="font-bold flex items-center gap-1.5"><CheckCircle2 class="w-4 h-4" /> 找对了！比喻：{{ curSym.analog }}</div>
                  <div class="text-slate-300">{{ curSym.tip }}</div>
                </div>
              </div>
            </Transition>

            <div class="flex items-center justify-between gap-3">
              <button class="jc-btn-secondary px-4 py-2 text-xs font-bold flex items-center gap-1" @click="goSym(symIdx - 1)">
                <ChevronLeft class="w-4 h-4" /> 上一关
              </button>
              <button class="jc-btn-primary px-5 py-2 text-xs font-bold flex items-center gap-1" @click="goSym(symIdx + 1)">
                <span>{{ symIdx < SYMBOL_CARDS.length - 1 ? '下一关' : '回到第 1 关' }}</span>
                <ChevronRight class="w-4 h-4" />
              </button>
            </div>

            <div v-if="symShowCheat" class="grid grid-cols-2 sm:grid-cols-5 gap-2 pt-1">
              <div v-for="s in SYMBOL_CARDS" :key="s.name" class="p-2 rounded-xl bg-white/[0.04] border border-white/10 text-center text-xs space-y-0.5">
                <div class="font-mono"><span class="text-emerald-300 font-bold">{{ s.good }}</span> <span class="text-rose-400 line-through ml-1">{{ s.bad }}</span></div>
                <div class="text-[10px] jc-muted truncate">{{ s.name }}</div>
              </div>
            </div>
          </div>
        </template>
      </section>

      <!-- Step 3: Apprentice Drag-and-Drop / Click-to-Place HelloJava Builder -->
      <section v-else-if="step === 3" key="s3" class="jc-card p-6 space-y-4 overflow-visible" @click="closeChipTip">
        <div class="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h2 class="text-lg font-extrabold flex items-center gap-2 text-white">
              <Hand class="w-5 h-5 text-amber-400" /> 第 3 步：像学徒积木一样，亲手拼出第一段真 Java！
            </h2>
            <p class="text-xs jc-muted mt-1">先不偷看答案——<strong>点击词片</strong>在上方弹出它的介绍 / 作用 / 用法；看懂后<strong>按住拖进下方空位</strong>，进位缩进与标点先由系统帮你补好。</p>
          </div>
          <div class="flex gap-2 shrink-0">
            <button class="jc-btn-secondary px-3 py-1.5 text-xs flex items-center gap-1" @click="resetStep3Builder">
              <RotateCcw class="w-3.5 h-3.5" /> 重置重拼
            </button>
            <button v-if="!s3Assembled" class="jc-btn-secondary px-3 py-1.5 text-xs text-sky-300 border-sky-500/35 flex items-center gap-1" @click="autoFillStep3Builder">
              <Wand2 class="w-3.5 h-3.5" /> 演示填好
            </button>
          </div>
        </div>

        <!-- Coach Banner -->
        <div
          class="px-4 py-2.5 rounded-xl border text-xs font-bold flex items-center justify-between gap-2"
          :class="s3Assembled
            ? 'bg-emerald-500/15 border-emerald-400/45 text-emerald-300'
            : (s3Hint ? 'bg-rose-500/15 border-rose-400/45 text-rose-200' : 'bg-amber-500/12 border-amber-400/40 text-amber-200')"
        >
          <span>{{ s3Hint || s3CoachText }}</span>
          <span class="font-mono text-[11px] opacity-80 shrink-0">{{ placedSlots.filter(Boolean).length }} / 6</span>
        </div>

        <!-- Top Draggable Glowing Token Tray -->
        <div class="jc-card-subtle relative overflow-visible p-4 space-y-2.5">
          <div class="text-[11px] jc-muted flex flex-wrap items-center justify-between gap-2">
            <span>发光词片池（点击词片查看小 Tips，按住拖拽到下方槽位完成拼装）</span>
            <span class="text-sky-300/90">不会放？点一下词片看「介绍 · 作用 · 用法」</span>
          </div>

          <div v-if="availableChips.length" class="flex flex-wrap gap-2.5 pt-1">
            <div
              v-for="chip in availableChips"
              :key="chip.id"
              class="relative inline-flex"
            >
              <!-- Popover Tips directly ABOVE the clicked chip -->
              <Transition name="pop-tip">
                <div
                  v-if="activeTipChipId === chip.id"
                  class="absolute bottom-full left-1/2 -translate-x-1/2 mb-3 z-40 w-64 sm:w-72 rounded-2xl border border-sky-400/55 bg-[#0d1220]/98 p-3.5 shadow-[0_14px_38px_rgba(0,0,0,0.7)] backdrop-blur-xl text-left"
                  @click.stop
                >
                  <div class="flex items-start justify-between gap-2 pb-2 mb-2 border-b border-white/10">
                    <div class="flex flex-wrap items-center gap-1.5 min-w-0">
                      <span class="font-mono text-xs font-black" :class="chip.color">{{ chip.text }}</span>
                      <span class="px-1.5 py-0.5 rounded-full text-[10px] font-bold bg-sky-500/15 text-sky-300 border border-sky-500/30">{{ chip.cnTag }}</span>
                    </div>
                    <button
                      class="w-5 h-5 rounded-full bg-white/10 hover:bg-white/20 text-slate-300 text-xs flex items-center justify-center shrink-0"
                      title="关闭提示"
                      @click.stop="closeChipTip"
                    >×</button>
                  </div>
                  <div class="space-y-1.5 text-[11px] leading-relaxed text-slate-200">
                    <div><span class="font-bold text-amber-300">📌 介绍：</span>{{ chip.intro }}</div>
                    <div><span class="font-bold text-emerald-300">⚡ 作用：</span>{{ chip.role }}</div>
                    <div><span class="font-bold text-sky-300">✍️ 用法：</span>{{ chip.usage }}</div>
                  </div>
                  <div class="mt-2 pt-1.5 border-t border-white/10 text-[10px] text-amber-200/85">
                    按住下方词片拖入对应槽位即可放置
                  </div>
                  <!-- Caret arrow -->
                  <span class="absolute top-full left-1/2 -translate-x-1/2 -mt-1.5 w-3 h-3 rotate-45 bg-[#0d1220] border-r border-b border-sky-400/55" />
                </div>
              </Transition>

              <button
                draggable="true"
                class="px-3.5 py-2 rounded-xl border-2 bg-slate-950/90 text-left cursor-grab active:cursor-grabbing"
                style="transition: transform 0.2s var(--ease-ios-spring), border-color 0.2s var(--ease-ios), box-shadow 0.2s var(--ease-ios);"
                :class="[
                  activeTipChipId === chip.id
                    ? 'border-sky-400 shadow-[0_0_20px_rgba(56,189,248,0.35)] -translate-y-0.5'
                    : (nextExpectedChipId === chip.id
                      ? 'border-amber-400 animate-guide-pulse shadow-[0_0_18px_rgba(255,159,10,0.28)]'
                      : 'border-white/15 hover:border-sky-400/60 hover:-translate-y-0.5'),
                ]"
                @dragstart="onChipDragStart($event, chip.id)"
                @dragend="onChipDragEnd"
                @click.stop="toggleChipTip(chip.id)"
              >
                <div class="font-mono text-xs sm:text-sm font-black" :class="chip.color">{{ chip.text }}</div>
                <div class="text-[10px] jc-muted mt-0.5">{{ chip.cnTag }}</div>
              </button>
            </div>
          </div>
          <div v-else class="text-xs text-emerald-300 font-bold py-1">
            所有词片都放好啦！点击已放好的词片可以取回修改。
          </div>
        </div>

        <!-- Bottom Guided Code Assembly Workbench (Auto-Indent + Auto-Punctuation) -->
        <div class="rounded-2xl bg-[#090b12] border border-white/12 p-4 sm:p-5 font-mono text-xs sm:text-sm space-y-2.5 overflow-x-auto">
          <!-- Line 1: [0] [1] [2] { -->
          <div class="flex items-center gap-2 min-w-max">
            <span class="w-5 text-right text-[11px] text-slate-600 select-none">1</span>
            <button
              v-for="si in [0, 1, 2]"
              :key="si"
              class="px-2.5 py-1.5 rounded-lg border-2 min-w-[92px] text-center"
              style="transition: border-color 0.2s var(--ease-ios), background-color 0.2s var(--ease-ios);"
              :class="[
                shakingSlot === si ? 'animate-shake border-rose-400 bg-rose-500/20' : '',
                placedSlots[si]
                  ? 'border-emerald-400/50 bg-emerald-500/10'
                  : (dragOverSlot === si
                    ? 'border-sky-400 bg-sky-500/25 scale-105'
                    : (activeSlotIdx === si ? 'border-amber-400 border-dashed bg-amber-500/12' : 'border-white/20 border-dashed bg-white/[0.03]')),
              ]"
              @dragover.prevent="dragOverSlot = si"
              @dragleave="dragOverSlot === si && (dragOverSlot = null)"
              @drop.prevent="onSlotDrop($event, si)"
              @click="placedSlots[si] ? removePlacedSlot(si) : (activeSlotIdx = si, sfx.tick())"
            >
              <span v-if="placedSlots[si]" :class="getChip(placedSlots[si])?.color" class="font-bold">{{ getChip(placedSlots[si])?.text }}</span>
              <span v-else class="text-[11px] text-slate-500">{{ HELLO_SLOTS[si].placeholder }}</span>
            </button>
            <span class="text-slate-300 font-bold text-base">{</span>
            <span class="px-1.5 py-0.5 rounded bg-sky-500/15 text-sky-300 font-sans text-[10px]">自动补左门</span>
          </div>

          <!-- Line 2: ···· [3] [4] (String[] args) { -->
          <div class="flex items-center gap-2 min-w-max">
            <span class="w-5 text-right text-[11px] text-slate-600 select-none">2</span>
            <span class="text-slate-600 select-none tracking-widest" title="自动进位 4 格">····</span>
            <button
              v-for="si in [3, 4]"
              :key="si"
              class="px-2.5 py-1.5 rounded-lg border-2 min-w-[110px] text-center"
              style="transition: border-color 0.2s var(--ease-ios), background-color 0.2s var(--ease-ios);"
              :class="[
                shakingSlot === si ? 'animate-shake border-rose-400 bg-rose-500/20' : '',
                placedSlots[si]
                  ? 'border-emerald-400/50 bg-emerald-500/10'
                  : (dragOverSlot === si
                    ? 'border-sky-400 bg-sky-500/25 scale-105'
                    : (activeSlotIdx === si ? 'border-amber-400 border-dashed bg-amber-500/12' : 'border-white/20 border-dashed bg-white/[0.03]')),
              ]"
              @dragover.prevent="dragOverSlot = si"
              @dragleave="dragOverSlot === si && (dragOverSlot = null)"
              @drop.prevent="onSlotDrop($event, si)"
              @click="placedSlots[si] ? removePlacedSlot(si) : (activeSlotIdx = si, sfx.tick())"
            >
              <span v-if="placedSlots[si]" :class="getChip(placedSlots[si])?.color" class="font-bold">{{ getChip(placedSlots[si])?.text }}</span>
              <span v-else class="text-[11px] text-slate-500">{{ HELLO_SLOTS[si].placeholder }}</span>
            </button>
            <span class="text-slate-300">(String[] args) {</span>
            <span class="px-1.5 py-0.5 rounded bg-sky-500/15 text-sky-300 font-sans text-[10px]">自动进位 + 补参数括号</span>
          </div>

          <!-- Line 3: ········ [5] (" [helloMsg] "); -->
          <div class="flex items-center gap-2 min-w-max">
            <span class="w-5 text-right text-[11px] text-slate-600 select-none">3</span>
            <span class="text-slate-600 select-none tracking-widest" title="自动进位 8 格">········</span>
            <button
              class="px-2.5 py-1.5 rounded-lg border-2 min-w-[148px] text-center"
              style="transition: border-color 0.2s var(--ease-ios), background-color 0.2s var(--ease-ios);"
              :class="[
                shakingSlot === 5 ? 'animate-shake border-rose-400 bg-rose-500/20' : '',
                placedSlots[5]
                  ? 'border-emerald-400/50 bg-emerald-500/10'
                  : (dragOverSlot === 5
                    ? 'border-sky-400 bg-sky-500/25 scale-105'
                    : (activeSlotIdx === 5 ? 'border-amber-400 border-dashed bg-amber-500/12' : 'border-white/20 border-dashed bg-white/[0.03]')),
              ]"
              @dragover.prevent="dragOverSlot = 5"
              @dragleave="dragOverSlot === 5 && (dragOverSlot = null)"
              @drop.prevent="onSlotDrop($event, 5)"
              @click="placedSlots[5] ? removePlacedSlot(5) : (activeSlotIdx = 5, sfx.tick())"
            >
              <span v-if="placedSlots[5]" :class="getChip(placedSlots[5])?.color" class="font-bold">{{ getChip(placedSlots[5])?.text }}</span>
              <span v-else class="text-[11px] text-slate-500">{{ HELLO_SLOTS[5].placeholder }}</span>
            </button>
            <span class="text-amber-200">("</span>
            <input
              v-model="helloMsg"
              class="px-2 py-0.5 rounded bg-slate-900 border border-amber-400/70 text-amber-200 w-40 focus:outline-none focus:border-amber-300"
            />
            <span class="text-amber-200">")</span><span class="text-rose-400 font-black">;</span>
            <span class="px-1.5 py-0.5 rounded bg-amber-500/15 text-amber-300 font-sans text-[10px]">自动补引号与英文分号</span>
          </div>

          <!-- Line 4 & 5: Auto-closing braces -->
          <div class="flex items-center gap-2 text-slate-300">
            <span class="w-5 text-right text-[11px] text-slate-600 select-none">4</span>
            <span class="text-slate-600 select-none tracking-widest">····</span>
            <span class="font-bold">}</span>
            <span class="text-[10px] font-sans text-slate-500">// 自动关上 main 房间门</span>
          </div>
          <div class="flex items-center gap-2 text-slate-300">
            <span class="w-5 text-right text-[11px] text-slate-600 select-none">5</span>
            <span class="font-bold">}</span>
            <span class="text-[10px] font-sans text-slate-500">// 自动关上 class 房子门</span>
          </div>
        </div>

        <!-- Explicit Self-Writing Reminder Box -->
        <div class="rounded-xl border border-amber-500/35 bg-amber-500/10 p-3.5 text-xs flex items-start gap-2.5">
          <AlertTriangle class="w-4 h-4 text-amber-400 shrink-0 mt-0.5" />
          <div class="space-y-1 leading-relaxed text-slate-200/95">
            <div class="font-extrabold text-amber-300">以后自己手写代码时要注意（本关系统帮你自动补上了）：</div>
            <div>
              ① <strong>缩进进位</strong>：大括号里面的代码按一下 <code class="px-1 rounded bg-slate-950 text-sky-300">Tab</code> 往右缩进对齐，看起来更清楚；
              ② <strong>成对括号</strong>：开了 <code class="text-sky-300">{</code> 和 <code class="text-sky-300">(</code> 一定要记得关上 <code class="text-sky-300">}</code> 和 <code class="text-sky-300">)</code>；
              ③ <strong>英文标点</strong>：写双引号 <code class="text-emerald-300">" "</code> 和句尾分号 <code class="text-rose-300">;</code> 前务必切换英文输入法！
            </div>
          </div>
        </div>

        <!-- Real JDK 27 Compile & Run Bar -->
        <div class="flex flex-wrap items-center gap-2.5">
          <button
            class="jc-btn-primary px-5 py-2.5 text-sm flex items-center gap-2 disabled:opacity-40"
            :disabled="helloRunning || !s3Assembled"
            @click="runStep3('ok')"
          >
            <Play class="w-4 h-4" /> {{ !s3Assembled ? '先拼完 6 个词片即可运行' : (helloRunning ? 'JDK 27 运行中...' : '正常编译运行') }}
          </button>
          <button
            class="jc-btn-secondary px-4 py-2.5 text-sm flex items-center gap-1.5 text-rose-300 border-rose-500/40 disabled:opacity-40"
            :disabled="helloRunning || !s3Assembled"
            @click="runStep3('missing')"
          >
            <Bug class="w-4 h-4" /> 故意删掉分号 ;
          </button>
          <button
            class="jc-btn-secondary px-4 py-2.5 text-sm flex items-center gap-1.5 text-amber-300 border-amber-500/40 disabled:opacity-40"
            :disabled="helloRunning || !s3Assembled"
            @click="runStep3('chinese')"
          >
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

      <!-- Step 5: 5-Type Variable Box Drag-and-Drop Lab + = vs == -->
      <section v-else-if="step === 5" key="s5" class="jc-card p-6 space-y-5">
        <div class="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h2 class="text-lg font-extrabold text-white">第 5 步：变量收纳盒（亲手拖入分类 + 高频报错体验）</h2>
            <p class="text-sm jc-muted mt-1">变量就是贴着标签的收纳盒。把下方<strong>待收纳数据卡片拖进上方正确的盒子</strong>，装错会当场弹回并告诉你原因！</p>
          </div>
          <div class="flex items-center gap-2 shrink-0">
            <span class="px-2.5 py-1 rounded-full text-xs font-mono font-bold bg-sky-500/15 border border-sky-500/35 text-sky-300">
              已收纳 {{ s5SortedIds.length }} / {{ VAR_DRAG_ITEMS.length }}
            </span>
            <button class="jc-btn-secondary px-3 py-1.5 text-xs flex items-center gap-1" @click="resetStep5Lab">
              <RotateCcw class="w-3.5 h-3.5" /> 重置重练
            </button>
          </div>
        </div>

        <!-- 5 Drop-Target Variable Boxes -->
        <div class="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-3">
          <div
            v-for="b in VAR_BOXES"
            :key="b.id"
            class="jc-card-subtle p-3.5 border-2 flex flex-col justify-between min-h-[146px]"
            style="transition: transform 0.2s var(--ease-ios-spring), border-color 0.24s var(--ease-ios), box-shadow 0.28s var(--ease-ios), background-color 0.2s var(--ease-ios);"
            :class="[
              s5ShakingBox === b.id ? 'animate-shake' : '',
              s5DragOverBox === b.id ? 'scale-[1.04] border-dashed bg-sky-500/10' : '',
            ]"
            :style="{
              borderColor: s5ShakingBox === b.id
                ? '#fb7185'
                : (s5DragOverBox === b.id || activeBox === b.id ? b.color : 'var(--border-color)'),
              boxShadow: boxFlash === b.id
                ? `0 0 24px ${b.color}`
                : (s5DragOverBox === b.id ? `0 0 18px ${b.color}55` : 'none'),
            }"
            @dragover.prevent="s5DragOverBox = b.id"
            @dragleave="s5DragOverBox === b.id && (s5DragOverBox = null)"
            @drop.prevent="onVarBoxDrop($event, b.id)"
          >
            <div>
              <div class="text-xs font-extrabold" :style="{ color: b.color }">{{ b.label }}</div>
              <div class="my-2 py-2 rounded-lg bg-slate-950/80 text-center font-mono text-sm font-black text-white border border-white/10">
                {{ boxValues[b.id] }}
              </div>
              <div v-if="s5PlacedByBox[b.id]?.length" class="flex flex-wrap gap-1 mb-1.5">
                <span
                  v-for="(pv, pi) in s5PlacedByBox[b.id]"
                  :key="pi"
                  class="px-1.5 py-0.5 rounded text-[10px] font-mono font-bold bg-emerald-500/15 text-emerald-300 border border-emerald-500/30"
                >✓ {{ pv }}</span>
              </div>
            </div>
            <p class="text-[11px] jc-muted leading-snug">{{ b.desc }}</p>
          </div>
        </div>

        <!-- Bottom Draggable Options Tray -->
        <div class="jc-card-subtle p-4 space-y-2.5">
          <div class="text-[11px] jc-muted flex flex-wrap items-center justify-between gap-2">
            <span>待收纳的数据卡片 — 按住拖入上方对应盒子</span>
          </div>

          <div v-if="!s5AllSorted" class="flex flex-wrap gap-2.5">
            <button
              v-for="item in s5RemainingItems"
              :key="item.id"
              draggable="true"
              class="px-3.5 py-2.5 rounded-xl border-2 bg-slate-950/90 text-left cursor-grab active:cursor-grabbing border-white/15 hover:border-sky-400/60 hover:-translate-y-0.5"
              style="transition: transform 0.2s var(--ease-ios-spring), border-color 0.2s var(--ease-ios), box-shadow 0.2s var(--ease-ios);"
              @dragstart="onVarDragStart($event, item.id)"
              @dragend="onVarDragEnd"
            >
              <div class="font-mono text-sm font-black text-white">{{ item.code }}</div>
              <div class="text-[10px] jc-muted mt-0.5">{{ item.hintTag }}</div>
            </button>
          </div>
          <div v-else class="py-2 text-sm font-extrabold text-emerald-300 flex items-center gap-2">
            <CheckCircle2 class="w-4 h-4" />
            <span>全部 8 张数据卡片都分类收纳正确！你已经避开了 Java 期末最高频的类型陷阱！</span>
          </div>
        </div>

        <div
          v-if="boxFeedback"
          class="p-3.5 rounded-xl border text-sm font-semibold animate-pop flex items-start gap-2"
          :class="boxFeedback.ok ? 'bg-emerald-500/15 border-emerald-500/40 text-emerald-300' : 'bg-rose-500/15 border-rose-500/40 text-rose-300'"
        >
          <CheckCircle2 v-if="boxFeedback.ok" class="w-4 h-4 shrink-0 mt-0.5" />
          <XCircle v-else class="w-4 h-4 shrink-0 mt-0.5" />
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
          <img :src="heroAvatarUrl(store.profile.avatar)" class="w-16 h-16 mx-auto rounded-2xl border-2 border-amber-400 animate-float-idle" />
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

<style scoped>
.pop-tip-enter-active {
  transition: opacity 0.2s var(--ease-ios), transform 0.26s var(--ease-ios-spring);
}
.pop-tip-leave-active {
  transition: opacity 0.16s var(--ease-ios), transform 0.16s var(--ease-ios);
}
.pop-tip-enter-from,
.pop-tip-leave-to {
  opacity: 0;
  transform: translate(-50%, 6px) scale(0.92);
}
.pop-tip-enter-to,
.pop-tip-leave-from {
  opacity: 1;
  transform: translate(-50%, 0) scale(1);
}
</style>
