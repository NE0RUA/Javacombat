<script setup lang="ts">
import { ref, computed, watch, onBeforeUnmount } from 'vue'
import { Play, RotateCcw, StepForward, AlertTriangle, Check, Database, Lock, Unlock, Layers } from 'lucide-vue-next'
import type { MicroCard } from '../types'
import { sfx } from '../utils/sfx'

const props = defineProps<{
  card: MicroCard
  unitId: number
}>()

const labMode = computed(() => {
  const id = props.card.id || ''
  if (id === 'u2-c1' || id === 'u2-c2' || id === 'u2-c3' || id === 'u2-c6') return 'types_ops'
  if (id === 'u2-c4') return 'control_flow'
  if (id === 'e3-c2') return 'binary_search'
  return props.card.diagramType || 'jvm_flow'
})

// Auto-clear timers on unmount / card switch
let autoTimer: number | undefined
function stopAuto() {
  if (autoTimer) {
    window.clearInterval(autoTimer)
    autoTimer = undefined
  }
}
onBeforeUnmount(stopAuto)

// 1. JVM Flow (Unit 1)
const jvmStep = ref(0)
const jvmOs = ref<'Windows' | 'macOS' | 'Linux'>('Windows')
const jvmBadSuffix = ref(false)
const jvmStages = [
  { label: 'Hello.java', sub: '人写的源码', cmd: '编写源文件 Hello.java', out: 'class Hello { public static void main(String[] args) { ... } }' },
  { label: 'javac.exe', sub: '编译器翻译', cmd: 'javac Hello.java', out: '编译成功！生成跨平台字节码 Hello.class' },
  { label: 'Hello.class', sub: '通用字节码', cmd: '查看目录', out: '已生成 Hello.class（不是机器码，任何系统都能读懂）' },
  { label: 'java.exe / JVM', sub: '虚拟机执行', cmd: 'java Hello', out: '运行结果：Hello Java!' },
]
function jvmNext() {
  sfx.click()
  if (jvmStep.value < 3) jvmStep.value += 1
  else jvmStep.value = 0
}
function jvmAuto() {
  stopAuto()
  jvmStep.value = 0
  jvmBadSuffix.value = false
  sfx.click()
  autoTimer = window.setInterval(() => {
    if (jvmStep.value >= 3) { stopAuto(); sfx.victory(); return }
    jvmStep.value += 1
    sfx.click()
  }, 850)
}
function jvmReset() { stopAuto(); jvmStep.value = 0; jvmBadSuffix.value = false; sfx.click() }

// 2. Types & Ops (Unit 2 c1/c2/c3)
const typeTab = ref<'ident' | 'types' | 'ops'>('ident')
const IDENT_CHIPS = [
  { name: '_score', ok: true, reason: '下划线开头 + 字母，合法！' },
  { name: '$id', ok: true, reason: '美元符开头 + 字母，合法！' },
  { name: '2abc', ok: false, reason: '禁止以数字开头！' },
  { name: 'class', ok: false, reason: 'class 是 Java 关键字，不可作变量名！' },
  { name: 'my-var', ok: false, reason: '禁止包含减号 -（会被当成减法）！' },
  { name: 'TRUE', ok: true, reason: '大写 TRUE 不是关键字，语法合法（但不推荐）。' },
  { name: 'String', ok: true, reason: 'String 是类名不是关键字，语法合法（极易考）。' },
]
const selectedIdent = ref(IDENT_CHIPS[0])
const castVal = ref(3.9)
const floatTry = ref<'none' | 'bad' | 'good'>('none')
const incStep = ref(0)
const incI = ref(5)
const incA = ref<string>('?')
const incMode = ref<'post' | 'pre'>('post')
const concatLeft = ref(false)
function runIncStep() {
  sfx.click()
  if (incStep.value === 0) {
    incI.value = 5
    incA.value = '?'
    incStep.value = 1
  } else if (incStep.value === 1) {
    if (incMode.value === 'post') {
      incA.value = '5 (先取值!)'
      incStep.value = 2
    } else {
      incI.value = 6
      incStep.value = 2
    }
  } else if (incStep.value === 2) {
    if (incMode.value === 'post') {
      incI.value = 6
    } else {
      incA.value = '6 (后取值!)'
    }
    incStep.value = 3
  } else {
    incStep.value = 0
    incI.value = 5
    incA.value = '?'
  }
}

// 3. Control Flow (Unit 2 c4)
const cfTab = ref<'switch' | 'loop'>('switch')
const swNum = ref(9)
const swBreak = ref(false)
const swLine = ref(0)
const swLogs = ref<string[]>([])
function swReset() { swLine.value = 0; swLogs.value = []; sfx.click() }
function swStep() {
  sfx.click()
  if (swLine.value === 0) {
    if (swNum.value === 9) { swLine.value = 1; swLogs.value = ['命中 case 9 → 输出 "A"'] }
    else if (swNum.value === 10) { swLine.value = 2; swLogs.value = ['命中 case 10 → 输出 "B"'] }
    else { swLine.value = 3; swLogs.value = ['命中 default → 输出 "C"'] }
    return
  }
  if (swLine.value === 1) {
    if (swBreak.value) { swLine.value = 4; swLogs.value = [...swLogs.value, '遇到 break → 退出 switch！'] }
    else { swLine.value = 2; swLogs.value = [...swLogs.value, '⚠ 漏写 break！穿透进入 case 10 → 输出 "B"'] }
    return
  }
  if (swLine.value === 2) {
    if (swBreak.value) { swLine.value = 4; swLogs.value = [...swLogs.value, '遇到 break → 退出 switch！'] }
    else { swLine.value = 3; swLogs.value = [...swLogs.value, '⚠ 继续穿透进入 default → 输出 "C"'] }
    return
  }
  swReset()
}
const loopCondTrue = ref(false)

// 4. Array & Collections (Unit 2 c5 & Ext E1)
const arrGrid = ref([[1, 2, 3], [4, 5, 6]])
const arrSel = ref<{ r: number; c: number }>({ r: 0, c: 1 })
const arrErr = ref('')
function arrBump() {
  arrErr.value = ''
  arrGrid.value = arrGrid.value.map((row, ri) => row.map((v, ci) => (ri === arrSel.value.r && ci === arrSel.value.c ? v + 10 : v)))
  sfx.gem()
}
function arrOob() {
  arrErr.value = 'ArrayIndexOutOfBoundsException: Index 3 out of bounds for length 3'
  sfx.error()
}
function arrReset() {
  arrGrid.value = [[1, 2, 3], [4, 5, 6]]
  arrSel.value = { r: 0, c: 1 }
  arrErr.value = ''
  sfx.click()
}
const bagList = ref(['宝石', '药水'])
const powerMap = ref<Record<string, number>>({ '亚瑟': 95 })
function bagAdd() { bagList.value = [...bagList.value, ['剑', '盾', '符文', '金币'][bagList.value.length % 4]]; sfx.gem() }
function bagPop() { if (bagList.value.length) bagList.value = bagList.value.slice(0, -1); sfx.click() }
function mapInc() { powerMap.value = { ...powerMap.value, '亚瑟': (powerMap.value['亚瑟'] || 0) + 10 }; sfx.gem() }

// 5. Binary Search (Ext E3-c2)
const BS_ARR = [7, 15, 23, 31, 42, 56, 88]
const bsTarget = ref(42)
const bsL = ref(0)
const bsR = ref(BS_ARR.length - 1)
const bsMid = ref<number | null>(null)
const bsDone = ref('')
function bsReset() { bsL.value = 0; bsR.value = BS_ARR.length - 1; bsMid.value = null; bsDone.value = ''; sfx.click() }
function bsStep() {
  if (bsDone.value) { bsReset(); return }
  if (bsL.value > bsR.value) { bsDone.value = `未找到 ${bsTarget.value}（返回 -1）`; sfx.error(); return }
  const m = bsL.value + Math.floor((bsR.value - bsL.value) / 2)
  bsMid.value = m
  if (BS_ARR[m] === bsTarget.value) {
    bsDone.value = `找到 ${bsTarget.value}！下标 mid = ${m}`
    sfx.victory()
  } else if (BS_ARR[m] < bsTarget.value) {
    bsL.value = m + 1
    sfx.click()
  } else {
    bsR.value = m - 1
    sfx.click()
  }
}

// 6. Memory Stack & Heap (Unit 3)
interface HeapObj { addr: string; name: string; hp: number; color: string }
const memStep = ref(0)
const memStaticTotal = ref(0)
const memH1 = ref<string | null>(null)
const memH2 = ref<string | null>(null)
const memHeap = ref<HeapObj[]>([])
const memLog = ref('点击下方代码按钮，逐步观察栈、堆、静态区的实时变化！')
function memReset() {
  memStep.value = 0; memStaticTotal.value = 0; memH1.value = null; memH2.value = null; memHeap.value = []
  memLog.value = '已清空内存，准备开始演示。'
  sfx.click()
}
function memRun(step: number) {
  sfx.click()
  if (step === 1) {
    memHeap.value = [{ addr: '@0x1A4', name: '亚瑟', hp: 100, color: '#38bdf8' }]
    memH1.value = '@0x1A4'
    memStaticTotal.value = 1
    memStep.value = 1
    memLog.value = '在堆中创建 Hero(@0x1A4)，栈变量 h1 存放地址 @0x1A4！'
  } else if (step === 2 && memH1.value) {
    memH2.value = memH1.value
    memStep.value = 2
    memLog.value = 'h2 = h1 只是复制了地址！h1 和 h2 指向堆里同一个对象 @0x1A4！'
  } else if (step === 3 && memH2.value) {
    memHeap.value = memHeap.value.map(o => (o.addr === memH2.value ? { ...o, hp: 50 } : o))
    memStep.value = 3
    memLog.value = '通过 h2 改 hp=50，因为指向同一块堆内存，h1.hp 也跟着变成 50！'
  } else if (step === 4) {
    if (!memHeap.value.some(o => o.addr === '@0x2B8')) {
      memHeap.value = [...memHeap.value, { addr: '@0x2B8', name: '安琪拉', hp: 80, color: '#10b981' }]
      memStaticTotal.value += 1
    }
    memH2.value = '@0x2B8'
    memStep.value = 4
    memLog.value = 'h2 指向了新对象 @0x2B8，原本的 @0x1A4（亚瑟）不受影响！'
  } else if (step === 5) {
    memStaticTotal.value += 1
    sfx.gem()
    memLog.value = `static 变量 Hero.total 属于整个类（全局共享），当前为 ${memStaticTotal.value}！`
  }
}

// 7. OOP Polymorphism (Unit 4)
type PetKind = 'Dog' | 'Cat' | 'Bird'
const polyKind = ref<PetKind>('Dog')
const polyPhase = ref<'idle' | 'compile' | 'run'>('idle')
const polyErr = ref('')
const PET_INFO: Record<PetKind, { speak: string; tag: string; emoji: string }> = {
  Dog: { speak: '汪汪！（执行 Dog.speak）', tag: '我是 Dog 子类', emoji: '🐶' },
  Cat: { speak: '喵呜！（执行 Cat.speak）', tag: '我是 Cat 子类', emoji: '🐱' },
  Bird: { speak: '叽喳！（执行 Bird.speak）', tag: '我是 Bird 子类', emoji: '🐦' },
}
function polySet(k: PetKind) { polyKind.value = k; polyPhase.value = 'idle'; polyErr.value = ''; sfx.click() }
function polyCall() {
  polyErr.value = ''
  polyPhase.value = 'compile'
  sfx.click()
  window.setTimeout(() => {
    polyPhase.value = 'run'
    sfx.gem()
  }, 550)
}
function polyTrap() {
  polyErr.value = '编译报错：Animal 是抽象类，不能用 new 直接实例化！'
  sfx.error()
}

// 8. Exception Flow (Unit 5)
const exScenario = ref<'normal' | 'divzero' | 'ret'>('divzero')
const exStep = ref(0)
const exLogs = ref<string[]>([])
const exSequence = computed(() => {
  if (exScenario.value === 'normal') return [
    { line: 1, text: 'try: int x = 10 / 2; → x = 5（无异常）' },
    { line: 2, text: 'try: 继续执行下一行 ✓' },
    { line: 4, text: 'finally: 一定会执行！（释放资源）' },
  ]
  if (exScenario.value === 'divzero') return [
    { line: 1, text: 'try: int x = 10 / 0; → 💥 抛出 ArithmeticException!' },
    { line: 3, text: 'catch: 跳进 catch 接住异常（跳过 try 剩余行）！' },
    { line: 4, text: 'finally: 一定会执行！（释放资源）' },
  ]
  return [
    { line: 1, text: 'try: 准备执行 return 1（暂存返回值 1）' },
    { line: 4, text: 'finally: 哪怕有 return，也要先执行我！' },
    { line: 5, text: '方法最终返回 1！' },
  ]
})
function exReset() { exStep.value = 0; exLogs.value = []; sfx.click() }
function exNext() {
  if (exStep.value >= exSequence.value.length) { exReset(); return }
  const item = exSequence.value[exStep.value]
  exLogs.value = [...exLogs.value, item.text]
  exStep.value += 1
  if (item.line === 3) sfx.shieldBreak()
  else if (item.line === 4) sfx.gem()
  else sfx.click()
}
const exActiveLine = computed(() => exStep.value > 0 ? exSequence.value[exStep.value - 1].line : 0)

// 9. String Pool & substring (Unit 6)
const spS1 = ref(false)
const spS2 = ref(false)
const spS3 = ref(false)
const subStart = ref(0)
const subEnd = ref(2)
const SUB_WORD = 'Hello'
function spReset() { spS1.value = false; spS2.value = false; spS3.value = false; sfx.click() }
const subResult = computed(() => SUB_WORD.slice(subStart.value, Math.max(subStart.value, subEnd.value)))

// 10. IO Streams (Unit 8)
const ioMode = ref<'byte' | 'char'>('byte')
const ioIdx = ref(0)
const ioChunks = computed(() => ioMode.value === 'byte'
  ? ['0x48 (H)', '0x69 (i)', '0xE4 0xBD 0xA0 (你)', '-1 (EOF 结束)']
  : ['"Hi 你好"', '"Java IO"', 'null (读到末尾)'])
const ioClosed = ref(false)
function ioReset() { ioIdx.value = 0; ioClosed.value = false; sfx.click() }
function ioNext() {
  if (ioIdx.value < ioChunks.value.length) {
    ioIdx.value += 1
    sfx.click()
  } else if (!ioClosed.value) {
    ioClosed.value = true
    sfx.victory()
  } else {
    ioReset()
  }
}

// 11. JDBC Transaction & Cursor (Unit 11)
const jdbcAuto = ref(true)
const jdbcCommitted = ref<[number, number]>([1000, 1000])
const jdbcPending = ref<[number, number]>([1000, 1000])
const jdbcStatus = ref('当前处于默认状态（autoCommit = true）。先点击「关闭自动提交」开启事务！')
const rsRow = ref(0)
function jdbcBegin() { jdbcAuto.value = false; jdbcPending.value = [...jdbcCommitted.value] as [number, number]; jdbcStatus.value = '已执行 setAutoCommit(false)，进入事务保护！'; sfx.click() }
function jdbcTransfer() {
  if (jdbcAuto.value) {
    jdbcCommitted.value = [jdbcCommitted.value[0] - 200, jdbcCommitted.value[1] + 200]
    jdbcPending.value = [...jdbcCommitted.value] as [number, number]
    jdbcStatus.value = '自动提交模式下已直接落盘（中途出错将无法撤销！）。'
  } else {
    jdbcPending.value = [jdbcPending.value[0] - 200, jdbcPending.value[1] + 200]
    jdbcStatus.value = '转账已暂存内存（数据库未落盘），可选择 commit() 或 rollback()！'
  }
  sfx.gem()
}
function jdbcCommit() { jdbcCommitted.value = [...jdbcPending.value] as [number, number]; jdbcAuto.value = true; jdbcStatus.value = 'commit() 成功！新余额已永久写入数据库。'; sfx.victory() }
function jdbcRollback() { jdbcPending.value = [...jdbcCommitted.value] as [number, number]; jdbcAuto.value = true; jdbcStatus.value = 'rollback() 触发！数据瞬间回滚到转账前状态！'; sfx.shieldBreak() }
function rsNext() { rsRow.value = rsRow.value >= 3 ? 0 : rsRow.value + 1; sfx.click() }

// 12. Swing Layouts & Event (Unit 12)
const swingLayout = ref<'BorderLayout' | 'FlowLayout' | 'GridLayout'>('BorderLayout')
const swingCols = ref(8)
const swingText = ref('Hello')
const swingLogs = ref<string[]>([])
function swingFire() {
  sfx.gem()
  swingLogs.value = [`ActionEvent: 点击按钮，读取 JTextField = "${swingText.value}"`, ...swingLogs.value].slice(0, 3)
}

watch(() => props.card.id, (id) => {
  stopAuto()
  if (id === 'u2-c1') typeTab.value = 'ident'
  else if (id === 'u2-c2') typeTab.value = 'types'
  else if (id === 'u2-c3' || id === 'u2-c6') typeTab.value = 'ops'
}, { immediate: true })
</script>

<template>
  <div class="miuix-inset p-4 space-y-3.5">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <div class="text-xs font-extrabold text-amber-400 flex items-center gap-1.5">
        <span>🎮 交互教学示范</span>
        <span class="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-amber-500/15 border border-amber-500/30">动手点一点，眼见为实</span>
      </div>
    </div>

    <!-- 1. JVM FLOW -->
    <div v-if="labMode === 'jvm_flow'" class="space-y-3">
      <div class="flex flex-wrap items-center gap-2 text-xs">
        <span class="jc-muted">目标系统：</span>
        <button
          v-for="os in (['Windows', 'macOS', 'Linux'] as const)"
          :key="os"
          class="miuix-pill px-2.5 py-1 border font-bold"
          :class="jvmOs === os ? 'bg-purple-500/25 border-purple-400 text-purple-200' : 'jc-card-subtle jc-muted'"
          @click="jvmOs = os; sfx.click()"
        >{{ os }}</button>
        <button
          class="miuix-pill ml-auto px-2.5 py-1 border font-bold text-[11px]"
          :class="jvmBadSuffix ? 'bg-rose-500/20 border-rose-400 text-rose-300' : 'jc-card-subtle text-rose-300/80'"
          @click="jvmBadSuffix = !jvmBadSuffix; jvmStep = 3; sfx.error()"
        >{{ jvmBadSuffix ? '恢复正确命令' : '🧪 故意写 java Hello.class' }}</button>
      </div>

      <div class="grid grid-cols-2 sm:grid-cols-4 gap-2">
        <div
          v-for="(st, i) in jvmStages"
          :key="st.label"
          class="rounded-2xl p-3 border text-center transition-all duration-300"
          :class="jvmStep === i
            ? (jvmBadSuffix && i === 3 ? 'border-rose-400 bg-rose-500/15 scale-[1.03] animate-shake' : 'border-amber-400 bg-amber-500/15 scale-[1.03] shadow-[0_0_16px_rgba(245,158,11,0.22)]')
            : (jvmStep > i ? 'border-emerald-500/40 bg-emerald-500/10' : 'jc-card-subtle opacity-65')"
        >
          <div class="font-mono font-black text-xs">{{ st.label }}</div>
          <div class="text-[10px] jc-muted mt-0.5">{{ i === 3 ? `${jvmOs} 上的 JVM` : st.sub }}</div>
        </div>
      </div>

      <div class="rounded-2xl bg-slate-950 border border-slate-700/80 p-3 font-mono text-xs space-y-1">
        <div class="text-sky-400">$ {{ jvmBadSuffix && jvmStep === 3 ? 'java Hello.class' : jvmStages[jvmStep].cmd }}</div>
        <div :class="jvmBadSuffix && jvmStep === 3 ? 'text-rose-400' : 'text-emerald-300'">
          {{ jvmBadSuffix && jvmStep === 3
            ? '错误：找不到或无法加载主类 Hello.class（运行时千万不能加 .class 后缀！）'
            : jvmStages[jvmStep].out }}
        </div>
      </div>

      <div class="flex flex-wrap gap-2">
        <button class="miuix-pill jc-btn-primary px-4 py-1.5 text-xs flex items-center gap-1" @click="jvmNext"><StepForward class="w-3.5 h-3.5" /> {{ jvmStep < 3 ? '下一步' : '重新演示' }}</button>
        <button class="miuix-pill jc-btn-secondary px-3.5 py-1.5 text-xs flex items-center gap-1" @click="jvmAuto"><Play class="w-3.5 h-3.5" /> 自动播放</button>
        <button class="miuix-pill jc-btn-secondary px-3 py-1.5 text-xs" @click="jvmReset"><RotateCcw class="w-3.5 h-3.5" /></button>
      </div>
    </div>

    <!-- 2. TYPES & OPS (Unit 2 c1/c2/c3) -->
    <div v-else-if="labMode === 'types_ops'" class="space-y-3">
      <div class="inline-flex p-1 rounded-full bg-slate-900/40 border border-slate-700/50 gap-1">
        <button
          v-for="t in ([['ident', '标识符检测'], ['types', '类型与强转'], ['ops', '运算与拼接']] as const)"
          :key="t[0]"
          class="miuix-pill px-3 py-1 text-xs font-bold"
          :class="typeTab === t[0] ? 'bg-amber-500 text-slate-950' : 'jc-muted hover:text-amber-300'"
          @click="typeTab = t[0]; sfx.click()"
        >{{ t[1] }}</button>
      </div>

      <div v-if="typeTab === 'ident'" class="space-y-2.5">
        <div class="flex flex-wrap gap-1.5">
          <button
            v-for="c in IDENT_CHIPS"
            :key="c.name"
            class="miuix-pill px-3 py-1.5 font-mono text-xs font-bold border"
            :class="selectedIdent.name === c.name
              ? (c.ok ? 'bg-emerald-500/20 border-emerald-400 text-emerald-300' : 'bg-rose-500/20 border-rose-400 text-rose-300 animate-shake')
              : 'jc-card-subtle'"
            @click="selectedIdent = c; c.ok ? sfx.gem() : sfx.error()"
          >{{ c.name }}</button>
        </div>
        <div class="p-3 rounded-2xl border text-xs flex items-center gap-2" :class="selectedIdent.ok ? 'bg-emerald-500/10 border-emerald-500/35 text-emerald-300' : 'bg-rose-500/10 border-rose-500/35 text-rose-300'">
          <Check v-if="selectedIdent.ok" class="w-4 h-4 shrink-0" />
          <AlertTriangle v-else class="w-4 h-4 shrink-0" />
          <span><code class="font-mono font-bold">{{ selectedIdent.name }}</code>：{{ selectedIdent.reason }}</span>
        </div>
      </div>

      <div v-else-if="typeTab === 'types'" class="space-y-3 text-xs">
        <div class="p-3 rounded-2xl jc-card-subtle space-y-2">
          <div class="flex items-center justify-between">
            <span>拖动小数体验强制类型转换：</span>
            <span class="font-mono font-bold text-amber-400">double x = {{ castVal.toFixed(1) }}</span>
          </div>
          <input v-model.number="castVal" type="range" min="1" max="9.9" step="0.1" class="w-full accent-amber-400" />
          <div class="flex items-center justify-center gap-3 font-mono text-sm">
            <span class="px-3 py-1 rounded-xl bg-sky-500/15 text-sky-300 border border-sky-500/30">(int) {{ castVal.toFixed(1) }}</span>
            <span>→</span>
            <span class="px-3 py-1 rounded-xl bg-emerald-500/20 text-emerald-300 border border-emerald-500/40 font-black">{{ Math.trunc(castVal) }}</span>
            <span class="text-[11px] jc-muted">（直接砍掉小数，不四舍五入！）</span>
          </div>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <button class="miuix-pill px-3 py-1.5 font-mono border border-rose-500/40 bg-rose-500/10 text-rose-300" @click="floatTry = 'bad'; sfx.error()">float pi = 3.14;</button>
          <button class="miuix-pill px-3 py-1.5 font-mono border border-emerald-500/40 bg-emerald-500/10 text-emerald-300" @click="floatTry = 'good'; sfx.gem()">float pi = 3.14f;</button>
          <span v-if="floatTry === 'bad'" class="text-rose-300 animate-shake">✖ 报错：默认 double 不能塞进 float！</span>
          <span v-else-if="floatTry === 'good'" class="text-emerald-300">✔ 通过：加了 f 后才是 float！</span>
        </div>
      </div>

      <div v-else class="space-y-2.5 text-xs">
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
          <div class="p-3 rounded-2xl jc-card-subtle space-y-2">
            <div class="flex items-center justify-between">
              <div class="flex gap-1">
                <button class="miuix-pill px-2 py-0.5 text-[11px] font-bold border" :class="incMode === 'post' ? 'bg-amber-500 text-slate-950 border-amber-400' : 'jc-muted'" @click="incMode = 'post'; incStep = 0; incI = 5; incA = '?'">i++</button>
                <button class="miuix-pill px-2 py-0.5 text-[11px] font-bold border" :class="incMode === 'pre' ? 'bg-amber-500 text-slate-950 border-amber-400' : 'jc-muted'" @click="incMode = 'pre'; incStep = 0; incI = 5; incA = '?'">++i</button>
              </div>
              <button class="miuix-pill jc-btn-primary px-2.5 py-0.5 text-[11px]" @click="runIncStep">单步 ▶</button>
            </div>
            <div class="font-mono text-slate-200 bg-slate-950 p-2 rounded-xl">int i = 5; int a = {{ incMode === 'post' ? 'i++' : '++i' }};</div>
            <div class="flex gap-3 font-mono"><span>i = <strong class="text-sky-400">{{ incI }}</strong></span><span>a = <strong class="text-amber-400">{{ incA }}</strong></span></div>
          </div>

          <div class="p-3 rounded-2xl jc-card-subtle space-y-2">
            <div class="flex items-center justify-between">
              <span class="font-bold">字符串拼接顺序</span>
              <button class="miuix-pill jc-btn-secondary px-2.5 py-0.5 text-[11px]" @click="concatLeft = !concatLeft; sfx.click()">切换顺序</button>
            </div>
            <div class="font-mono bg-slate-950 p-2 rounded-xl text-center">
              <span class="text-sky-300">{{ concatLeft ? '1 + 2 + "a"' : '"a=" + 1 + 2' }}</span>
              <span class="mx-2 text-slate-400">→</span>
              <strong class="text-emerald-300">{{ concatLeft ? '"3a"' : '"a=12"' }}</strong>
            </div>
            <div class="text-[11px] jc-muted">{{ concatLeft ? '先做数字 1+2=3，再拼 "a"！' : '先变字符串 "a=1"，再拼 2 变成 "a=12"！' }}</div>
          </div>
        </div>
      </div>
    </div>

    <!-- 3. CONTROL FLOW (Unit 2 c4) -->
    <div v-else-if="labMode === 'control_flow'" class="space-y-3 text-xs">
      <div class="inline-flex p-1 rounded-full bg-slate-900/40 border border-slate-700/50 gap-1">
        <button class="miuix-pill px-3 py-1 font-bold" :class="cfTab === 'switch' ? 'bg-amber-500 text-slate-950' : 'jc-muted'" @click="cfTab = 'switch'; sfx.click()">switch 穿透实验</button>
        <button class="miuix-pill px-3 py-1 font-bold" :class="cfTab === 'loop' ? 'bg-amber-500 text-slate-950' : 'jc-muted'" @click="cfTab = 'loop'; sfx.click()">while vs do-while</button>
      </div>

      <div v-if="cfTab === 'switch'" class="space-y-2.5">
        <div class="flex flex-wrap items-center gap-2">
          <span class="jc-muted">number =</span>
          <button v-for="n in [9, 10, 11]" :key="n" class="miuix-pill px-2.5 py-1 font-mono font-bold border" :class="swNum === n ? 'bg-sky-500/20 border-sky-400 text-sky-300' : 'jc-card-subtle'" @click="swNum = n; swReset()">{{ n }}</button>
          <button class="miuix-pill px-3 py-1 font-bold border ml-auto" :class="swBreak ? 'bg-emerald-500/20 border-emerald-400 text-emerald-300' : 'bg-rose-500/20 border-rose-400 text-rose-300'" @click="swBreak = !swBreak; swReset()">
            {{ swBreak ? '✓ 已保留 break' : '⚠ 已删掉 break（穿透模式）' }}
          </button>
        </div>
        <div class="rounded-2xl bg-slate-950 border border-slate-700/80 p-3 font-mono space-y-1">
          <div class="px-2 py-0.5 rounded" :class="swLine === 1 ? 'bg-amber-500/25 text-amber-300' : 'text-slate-300'">case 9: print("A"); <span v-if="swBreak" class="text-emerald-400">break;</span></div>
          <div class="px-2 py-0.5 rounded" :class="swLine === 2 ? 'bg-amber-500/25 text-amber-300' : 'text-slate-300'">case 10: print("B"); <span v-if="swBreak" class="text-emerald-400">break;</span></div>
          <div class="px-2 py-0.5 rounded" :class="swLine === 3 ? 'bg-amber-500/25 text-amber-300' : 'text-slate-300'">default: print("C");</div>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <button class="miuix-pill jc-btn-primary px-4 py-1.5" @click="swStep">▶ 单步执行</button>
          <button class="miuix-pill jc-btn-secondary px-3 py-1.5" @click="swReset">重置</button>
          <span v-if="swLogs.length" class="text-amber-300 font-medium">{{ swLogs[swLogs.length - 1] }}</span>
        </div>
      </div>

      <div v-else class="space-y-2.5">
        <div class="flex items-center gap-2">
          <span>条件 <code class="jc-hl-code">x &lt; 0</code> 当前为：</span>
          <button class="miuix-pill px-3 py-1 font-bold border" :class="loopCondTrue ? 'bg-emerald-500/20 border-emerald-400 text-emerald-300' : 'bg-rose-500/20 border-rose-400 text-rose-300'" @click="loopCondTrue = !loopCondTrue; sfx.click()">
            {{ loopCondTrue ? 'true（成立）' : 'false（不成立）' }}
          </button>
        </div>
        <div class="grid grid-cols-2 gap-2.5">
          <div class="p-3 rounded-2xl jc-card-subtle text-center">
            <div class="font-mono font-bold text-sky-400">while (条件)</div>
            <div class="text-lg font-black mt-1">{{ loopCondTrue ? '执行循环体' : '0 次' }}</div>
            <div class="text-[10px] jc-muted">先判断，假就直接跳过</div>
          </div>
          <div class="p-3 rounded-2xl jc-card-subtle text-center border border-amber-500/35">
            <div class="font-mono font-bold text-amber-400">do { ... } while (条件);</div>
            <div class="text-lg font-black mt-1 text-emerald-300">{{ loopCondTrue ? '执行循环体' : '至少 1 次！' }}</div>
            <div class="text-[10px] jc-muted">先执行一次再判断（末尾有分号）</div>
          </div>
        </div>
      </div>
    </div>

    <!-- 4. ARRAY & EXT COLLECTIONS -->
    <div v-else-if="labMode === 'array_dims'" class="space-y-3 text-xs">
      <div v-if="unitId === 101" class="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
        <div class="p-3 rounded-2xl jc-card-subtle space-y-2">
          <div class="flex justify-between items-center font-mono font-bold text-emerald-400">
            <span>ArrayList&lt;String&gt;</span>
            <span>size() = {{ bagList.length }}</span>
          </div>
          <div class="flex flex-wrap gap-1.5 min-h-[28px]">
            <span v-for="(it, idx) in bagList" :key="idx" class="px-2 py-0.5 rounded-lg bg-emerald-500/20 text-emerald-300">{{ idx }}:{{ it }}</span>
          </div>
          <div class="flex gap-1.5">
            <button class="miuix-pill jc-btn-primary px-3 py-1" @click="bagAdd">bag.add()</button>
            <button class="miuix-pill jc-btn-secondary px-3 py-1" @click="bagPop">remove</button>
          </div>
        </div>
        <div class="p-3 rounded-2xl jc-card-subtle space-y-2">
          <div class="font-mono font-bold text-sky-400">HashMap&lt;String, Integer&gt;</div>
          <div class="font-mono text-sm">power.get("亚瑟") = <strong class="text-amber-400">{{ powerMap['亚瑟'] }}</strong></div>
          <button class="miuix-pill jc-btn-secondary px-3 py-1" @click="mapInc">put("亚瑟", +10) O(1) 更新</button>
        </div>
      </div>

      <div v-else class="space-y-2.5">
        <div class="flex flex-wrap items-center justify-between gap-2 font-mono">
          <span>t.length = <strong class="text-amber-400">2 行</strong> · t[0].length = <strong class="text-sky-400">3 列</strong></span>
          <span class="text-emerald-300 font-bold">当前选中：t[{{ arrSel.r }}][{{ arrSel.c }}] = {{ arrGrid[arrSel.r][arrSel.c] }}</span>
        </div>
        <div class="grid grid-cols-3 gap-2 max-w-xs mx-auto" :class="arrErr ? 'animate-shake' : ''">
          <template v-for="(row, r) in arrGrid" :key="r">
            <button
              v-for="(val, c) in row"
              :key="`${r}-${c}`"
              class="rounded-2xl py-3 border-2 font-mono transition-all"
              :class="arrSel.r === r && arrSel.c === c ? 'border-amber-400 bg-amber-500/20 scale-105' : 'jc-card-subtle hover:border-sky-400'"
              @click="arrSel = { r, c }; arrErr = ''; sfx.click()"
            >
              <div class="text-[10px] jc-muted">[{{ r }}][{{ c }}]</div>
              <div class="text-base font-black">{{ val }}</div>
            </button>
          </template>
        </div>
        <div class="flex flex-wrap justify-center gap-2">
          <button class="miuix-pill jc-btn-primary px-3.5 py-1.5" @click="arrBump">当前格 +10</button>
          <button class="miuix-pill jc-btn-secondary px-3 py-1.5 text-rose-300 border-rose-500/40" @click="arrOob">💥 越界访问 t[0][3]</button>
          <button class="miuix-pill jc-btn-secondary px-3 py-1.5" @click="arrReset">重置</button>
        </div>
        <div v-if="arrErr" class="p-2.5 rounded-xl bg-rose-500/15 border border-rose-500/40 text-rose-300 font-mono text-[11px] animate-shake">
          {{ arrErr }}
        </div>
      </div>
    </div>

    <!-- 5. BINARY SEARCH -->
    <div v-else-if="labMode === 'binary_search'" class="space-y-3 text-xs">
      <div class="flex flex-wrap items-center gap-2">
        <span class="jc-muted">查找目标：</span>
        <button v-for="t in [15, 42, 88, 50]" :key="t" class="miuix-pill px-2.5 py-1 font-mono font-bold border" :class="bsTarget === t ? 'bg-amber-500 text-slate-950 border-amber-400' : 'jc-card-subtle'" @click="bsTarget = t; bsReset()">{{ t }}</button>
      </div>
      <div class="grid grid-cols-7 gap-1.5">
        <div
          v-for="(v, i) in BS_ARR"
          :key="i"
          class="rounded-xl py-2.5 text-center border font-mono transition-all"
          :class="bsMid === i && BS_ARR[i] === bsTarget ? 'bg-emerald-500/25 border-emerald-400 scale-105'
            : bsMid === i ? 'bg-amber-500/25 border-amber-400 scale-105'
            : (i < bsL || i > bsR) ? 'opacity-25 jc-card-subtle' : 'jc-card-subtle border-sky-500/40'"
        >
          <div class="text-[9px] jc-muted">{{ i }}</div>
          <div class="font-black">{{ v }}</div>
          <div class="text-[9px] text-amber-400 font-bold h-3">
            {{ bsMid === i ? 'M' : (bsL === i ? 'L' : (bsR === i ? 'R' : '')) }}
          </div>
        </div>
      </div>
      <div class="flex flex-wrap items-center gap-2">
        <button class="miuix-pill jc-btn-primary px-4 py-1.5" @click="bsStep">{{ bsDone ? '重新开始' : '▶ 折半一步' }}</button>
        <span v-if="bsDone" class="font-bold text-emerald-300">{{ bsDone }}</span>
        <span v-else class="jc-muted font-mono">区间 [{{ bsL }}, {{ bsR }}]</span>
      </div>
    </div>

    <!-- 6. MEMORY STACK / HEAP / STATIC (Unit 3) -->
    <div v-else-if="labMode === 'memory_stack_heap'" class="space-y-3 text-xs">
      <div class="grid grid-cols-3 gap-2.5">
        <div class="p-3 rounded-2xl jc-card-subtle space-y-1.5 border border-sky-500/30">
          <div class="font-bold text-sky-400 text-[11px]">栈 Stack（存地址）</div>
          <div v-if="memH1" class="font-mono px-2 py-1 rounded-lg bg-slate-900/70">h1 → <strong class="text-sky-300">{{ memH1 }}</strong></div>
          <div v-if="memH2" class="font-mono px-2 py-1 rounded-lg bg-slate-900/70">h2 → <strong class="text-emerald-300">{{ memH2 }}</strong></div>
          <div v-if="!memH1" class="jc-muted italic">（空）</div>
        </div>
        <div class="p-3 rounded-2xl jc-card-subtle space-y-1.5 border border-emerald-500/30">
          <div class="font-bold text-emerald-400 text-[11px]">堆 Heap（真对象）</div>
          <div v-for="o in memHeap" :key="o.addr" class="font-mono px-2 py-1 rounded-lg bg-slate-900/70 border" :style="{ borderColor: o.color }">
            <div class="text-[10px]" :style="{ color: o.color }">{{ o.addr }}</div>
            <div>{{ o.name }} · hp=<strong class="text-amber-300">{{ o.hp }}</strong></div>
          </div>
          <div v-if="!memHeap.length" class="jc-muted italic">（空）</div>
        </div>
        <div class="p-3 rounded-2xl jc-card-subtle space-y-1.5 border border-amber-500/30">
          <div class="font-bold text-amber-400 text-[11px]">静态区（全局共享）</div>
          <div class="font-mono px-2 py-1 rounded-lg bg-slate-900/70">Hero.total = <strong class="text-amber-300">{{ memStaticTotal }}</strong></div>
        </div>
      </div>
      <div class="flex flex-wrap gap-1.5">
        <button class="miuix-pill px-2.5 py-1 font-mono border" :class="memStep >= 1 ? 'border-emerald-500/40 bg-emerald-500/10' : 'jc-btn-primary'" @click="memRun(1)">① h1 = new 亚瑟</button>
        <button class="miuix-pill px-2.5 py-1 font-mono border jc-btn-secondary disabled:opacity-40" :disabled="!memH1" @click="memRun(2)">② h2 = h1</button>
        <button class="miuix-pill px-2.5 py-1 font-mono border jc-btn-secondary disabled:opacity-40" :disabled="!memH2" @click="memRun(3)">③ h2.hp = 50</button>
        <button class="miuix-pill px-2.5 py-1 font-mono border jc-btn-secondary" @click="memRun(4)">④ h2 = new 安琪拉</button>
        <button class="miuix-pill px-2.5 py-1 font-mono border jc-btn-secondary" @click="memRun(5)">⑤ Hero.total++</button>
        <button class="miuix-pill px-2.5 py-1 jc-btn-secondary" @click="memReset">重置</button>
      </div>
      <div class="text-amber-300 font-medium">{{ memLog }}</div>
    </div>

    <!-- 7. OOP POLYMORPHISM (Unit 4) -->
    <div v-else-if="labMode === 'oop_polymorphism'" class="space-y-3 text-xs">
      <div class="flex flex-wrap items-center gap-2 font-mono">
        <span class="px-2.5 py-1 rounded-xl bg-pink-500/15 border border-pink-500/40 text-pink-300 font-bold">Animal a =</span>
        <button v-for="k in (['Dog', 'Cat', 'Bird'] as PetKind[])" :key="k" class="miuix-pill px-3 py-1 border font-bold" :class="polyKind === k ? 'bg-amber-500 text-slate-950 border-amber-400' : 'jc-card-subtle'" @click="polySet(k)">
          {{ PET_INFO[k].emoji }} new {{ k }}()
        </button>
        <button class="miuix-pill px-2.5 py-1 border border-rose-500/40 text-rose-300" @click="polyTrap">new Animal()</button>
      </div>
      <div v-if="polyErr" class="p-2.5 rounded-xl bg-rose-500/15 border border-rose-500/40 text-rose-300 animate-shake">✖ {{ polyErr }}</div>
      <div class="flex flex-wrap items-center gap-2">
        <button class="miuix-pill jc-btn-primary px-4 py-1.5" @click="polyCall">▶ 调用 a.speak()</button>
        <span class="px-2 py-0.5 rounded-full bg-slate-500/20 font-mono">a instanceof Dog → <strong>{{ polyKind === 'Dog' }}</strong></span>
        <span class="px-2 py-0.5 rounded-full bg-slate-500/20 font-mono">a instanceof Animal → <strong class="text-emerald-300">true</strong></span>
      </div>
      <div class="grid grid-cols-2 gap-2">
        <div class="p-2.5 rounded-2xl border transition-all" :class="polyPhase === 'compile' ? 'border-sky-400 bg-sky-500/15' : 'jc-card-subtle'">
          <div class="font-bold text-sky-400">① 编译期（看左边）</div>
          <div>检查 <code>Animal</code> 是否有 <code>speak()</code> {{ polyPhase !== 'idle' ? '✓' : '' }}</div>
        </div>
        <div class="p-2.5 rounded-2xl border transition-all" :class="polyPhase === 'run' ? 'border-emerald-400 bg-emerald-500/15' : 'jc-card-subtle'">
          <div class="font-bold text-emerald-400">② 运行期（看右边）</div>
          <div>{{ polyPhase === 'run' ? PET_INFO[polyKind].speak : '等待调用...' }}</div>
        </div>
      </div>
    </div>

    <!-- 8. EXCEPTION FLOW (Unit 5) -->
    <div v-else-if="labMode === 'exception_flow'" class="space-y-3 text-xs">
      <div class="flex flex-wrap gap-1.5">
        <button v-for="s in ([['normal', '正常 10/2'], ['divzero', '除零 10/0'], ['ret', 'try 中 return']] as const)" :key="s[0]" class="miuix-pill px-3 py-1 font-bold border" :class="exScenario === s[0] ? 'bg-amber-500 text-slate-950 border-amber-400' : 'jc-card-subtle'" @click="exScenario = s[0]; exReset()">{{ s[1] }}</button>
      </div>
      <div class="rounded-2xl bg-slate-950 border border-slate-700/80 p-3 font-mono space-y-1">
        <div class="px-2 py-0.5 rounded" :class="exActiveLine === 1 ? 'bg-sky-500/25 text-sky-200' : 'text-slate-300'">try { {{ exScenario === 'normal' ? 'int x = 10 / 2;' : (exScenario === 'divzero' ? 'int x = 10 / 0;' : 'return 1;') }}</div>
        <div class="px-2 py-0.5 rounded pl-6" :class="exActiveLine === 2 ? 'bg-sky-500/25 text-sky-200' : 'text-slate-400'">System.out.println("继续"); }</div>
        <div class="px-2 py-0.5 rounded" :class="exActiveLine === 3 ? 'bg-rose-500/25 text-rose-300' : 'text-slate-400'">catch (ArithmeticException e) { print("接住"); }</div>
        <div class="px-2 py-0.5 rounded" :class="exActiveLine === 4 ? 'bg-emerald-500/25 text-emerald-300' : 'text-slate-400'">finally { System.out.println("必执行!"); }</div>
      </div>
      <div class="flex flex-wrap items-center gap-2">
        <button class="miuix-pill jc-btn-primary px-4 py-1.5" @click="exNext">{{ exStep >= exSequence.length ? '重置再看' : '▶ 逐步执行' }}</button>
        <span v-if="exLogs.length" class="text-emerald-300 font-medium">{{ exLogs[exLogs.length - 1] }}</span>
      </div>
    </div>

    <!-- 9. STRING POOL & SUBSTRING (Unit 6) -->
    <div v-else-if="labMode === 'string_pool'" class="space-y-3 text-xs">
      <div class="grid grid-cols-2 gap-2.5">
        <div class="p-3 rounded-2xl jc-card-subtle border border-sky-500/30 space-y-1.5">
          <div class="font-bold text-sky-400">常量池（复用同一份）</div>
          <div v-if="spS1 || spS2" class="font-mono px-2 py-1 rounded-lg bg-slate-900/70">
            @P1: "Java" ← <span v-if="spS1">s1 </span><span v-if="spS2">s2</span>
          </div>
          <div v-else class="jc-muted italic">（空）</div>
        </div>
        <div class="p-3 rounded-2xl jc-card-subtle border border-rose-500/30 space-y-1.5">
          <div class="font-bold text-rose-400">堆内存（new 必开新空间）</div>
          <div v-if="spS3" class="font-mono px-2 py-1 rounded-lg bg-slate-900/70">@H9: "Java" ← s3</div>
          <div v-else class="jc-muted italic">（空）</div>
        </div>
      </div>
      <div class="flex flex-wrap gap-1.5">
        <button class="miuix-pill jc-btn-secondary px-2.5 py-1 font-mono" @click="spS1 = true; sfx.click()">s1 = "Java"</button>
        <button class="miuix-pill jc-btn-secondary px-2.5 py-1 font-mono" @click="spS1 = true; spS2 = true; sfx.gem()">s2 = "Java"</button>
        <button class="miuix-pill jc-btn-secondary px-2.5 py-1 font-mono" @click="spS1 = true; spS3 = true; sfx.shieldBreak()">s3 = new String("Java")</button>
        <button class="miuix-pill jc-btn-secondary px-2 py-1" @click="spReset">重置</button>
      </div>
      <div v-if="spS1 && (spS2 || spS3)" class="flex flex-wrap gap-3 font-mono">
        <span v-if="spS2">s1 == s2 → <strong class="text-emerald-300">true</strong></span>
        <span v-if="spS3">s1 == s3 → <strong class="text-rose-300">false</strong> · s1.equals(s3) → <strong class="text-emerald-300">true</strong></span>
      </div>
      <div class="p-3 rounded-2xl jc-card-subtle space-y-2">
        <div class="flex flex-wrap items-center justify-between gap-2 font-mono">
          <span>"Hello".substring({{ subStart }}, {{ subEnd }}) = <strong class="text-amber-400">"{{ subResult }}"</strong></span>
          <span class="text-[10px] jc-muted">左闭右开 [{{ subStart }}, {{ subEnd }})</span>
        </div>
        <div class="flex gap-1.5 justify-center">
          <div v-for="(ch, i) in SUB_WORD.split('')" :key="i" class="w-10 py-1.5 rounded-xl text-center font-mono border" :class="i >= subStart && i < subEnd ? 'bg-amber-500/25 border-amber-400 text-amber-200 font-black' : 'opacity-40 jc-card-subtle'">
            <div class="text-[9px]">{{ i }}</div>
            <div>{{ ch }}</div>
          </div>
        </div>
        <div class="flex items-center gap-3 text-[11px]">
          <label class="flex items-center gap-1 flex-1">start={{ subStart }} <input v-model.number="subStart" type="range" min="0" max="4" class="flex-1 accent-amber-400" /></label>
          <label class="flex items-center gap-1 flex-1">end={{ subEnd }} <input v-model.number="subEnd" type="range" :min="subStart" max="5" class="flex-1 accent-sky-400" /></label>
        </div>
      </div>
    </div>

    <!-- 10. IO STREAMS (Unit 8) -->
    <div v-else-if="labMode === 'io_streams'" class="space-y-3 text-xs">
      <div class="inline-flex p-1 rounded-full bg-slate-900/40 border border-slate-700/50 gap-1">
        <button class="miuix-pill px-3 py-1 font-bold" :class="ioMode === 'byte' ? 'bg-amber-500 text-slate-950' : 'jc-muted'" @click="ioMode = 'byte'; ioReset()">字节流 (8-bit)</button>
        <button class="miuix-pill px-3 py-1 font-bold" :class="ioMode === 'char' ? 'bg-amber-500 text-slate-950' : 'jc-muted'" @click="ioMode = 'char'; ioReset()">BufferedReader (读行)</button>
      </div>
      <div class="grid grid-cols-3 gap-2 items-center">
        <div class="p-3 rounded-2xl jc-card-subtle text-center font-mono">源文件 a.txt</div>
        <div class="p-3 rounded-2xl border border-sky-500/40 bg-sky-500/10 text-center font-mono">
          {{ ioIdx > 0 ? ioChunks[ioIdx - 1] : '管道就绪' }}
        </div>
        <div class="p-3 rounded-2xl jc-card-subtle text-center flex items-center justify-center gap-1 font-mono">
          <Lock v-if="ioClosed" class="w-3.5 h-3.5 text-emerald-400" />
          <Unlock v-else class="w-3.5 h-3.5 text-amber-400" />
          <span>{{ ioClosed ? '已 close()' : `已读 ${ioIdx} 块` }}</span>
        </div>
      </div>
      <div class="flex gap-2">
        <button class="miuix-pill jc-btn-primary px-4 py-1.5" @click="ioNext">
          {{ ioIdx < ioChunks.length ? '▶ 读取下一块' : (!ioClosed ? '调用 close() 关流' : '重置') }}
        </button>
      </div>
    </div>

    <!-- 11. JDBC TRANSACTION & CURSOR (Unit 11) -->
    <div v-else-if="labMode === 'jdbc_pipeline'" class="space-y-3 text-xs">
      <div class="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
        <div class="p-3 rounded-2xl jc-card-subtle space-y-1.5">
          <div class="font-bold text-indigo-300 flex items-center gap-1"><Database class="w-3.5 h-3.5" /> account 表（库中已落盘）</div>
          <div class="font-mono flex justify-between px-2 py-1 rounded-lg bg-slate-900/60" :class="rsRow === 1 ? 'ring-2 ring-amber-400' : ''">
            <span>1. 张三</span><span class="text-emerald-300">{{ jdbcCommitted[0] }} 元</span>
          </div>
          <div class="font-mono flex justify-between px-2 py-1 rounded-lg bg-slate-900/60" :class="rsRow === 2 ? 'ring-2 ring-amber-400' : ''">
            <span>2. 李四</span><span class="text-emerald-300">{{ jdbcCommitted[1] }} 元</span>
          </div>
        </div>
        <div class="p-3 rounded-2xl jc-card-subtle space-y-1.5">
          <div class="font-bold text-amber-300">事务暂存区 & ResultSet 游标</div>
          <div class="font-mono">暂存：张三 {{ jdbcPending[0] }} / 李四 {{ jdbcPending[1] }}</div>
          <div class="font-mono text-sky-300">
            rs 指针：{{ rsRow === 0 ? '表头前' : (rsRow === 1 ? '第 1 行 (rs.getString(1)="张三")' : (rsRow === 2 ? '第 2 行 (rs.getString(1)="李四")' : 'false（已结束）')) }}
          </div>
        </div>
      </div>
      <div class="flex flex-wrap gap-1.5">
        <button class="miuix-pill jc-btn-secondary px-2.5 py-1" @click="jdbcBegin">① setAutoCommit(false)</button>
        <button class="miuix-pill jc-btn-primary px-2.5 py-1" @click="jdbcTransfer">② 转账 200</button>
        <button class="miuix-pill px-2.5 py-1 border border-emerald-500/40 bg-emerald-500/15 text-emerald-300 disabled:opacity-40" :disabled="jdbcAuto" @click="jdbcCommit">③ commit()</button>
        <button class="miuix-pill px-2.5 py-1 border border-rose-500/40 bg-rose-500/15 text-rose-300 disabled:opacity-40" :disabled="jdbcAuto" @click="jdbcRollback">③ rollback()</button>
        <button class="miuix-pill jc-btn-secondary px-2.5 py-1 ml-auto" @click="rsNext">rs.next() →</button>
      </div>
      <div class="text-amber-300 font-medium">{{ jdbcStatus }}</div>
    </div>

    <!-- 12. SWING LAYOUTS & EVENT (Unit 12) -->
    <div v-else class="space-y-3 text-xs">
      <div class="flex flex-wrap items-center gap-1.5">
        <Layers class="w-3.5 h-3.5 text-orange-400" />
        <button v-for="ly in (['BorderLayout', 'FlowLayout', 'GridLayout'] as const)" :key="ly" class="miuix-pill px-3 py-1 font-mono font-bold border" :class="swingLayout === ly ? 'bg-amber-500 text-slate-950 border-amber-400' : 'jc-card-subtle'" @click="swingLayout = ly; sfx.click()">{{ ly }}</button>
      </div>

      <div class="rounded-2xl border border-slate-600 overflow-hidden bg-slate-900">
        <div class="px-3 py-1.5 bg-slate-800 border-b border-slate-700 text-[11px] font-mono flex items-center justify-between">
          <span>JFrame — {{ swingLayout }}</span>
          <span class="flex gap-1"><i class="w-2.5 h-2.5 rounded-full bg-amber-400/80 inline-block" /><i class="w-2.5 h-2.5 rounded-full bg-rose-400/80 inline-block" /></span>
        </div>
        <div v-if="swingLayout === 'BorderLayout'" class="p-2 grid grid-cols-3 gap-1.5 text-center font-mono text-[11px]">
          <div class="col-span-3 py-1.5 rounded-lg bg-sky-500/20 border border-sky-500/40">NORTH</div>
          <div class="py-4 rounded-lg bg-purple-500/20 border border-purple-500/40">WEST</div>
          <div class="py-4 rounded-lg bg-amber-500/25 border border-amber-400/60 font-bold">CENTER</div>
          <div class="py-4 rounded-lg bg-emerald-500/20 border border-emerald-500/40">EAST</div>
          <div class="col-span-3 py-1.5 rounded-lg bg-rose-500/20 border border-rose-500/40">SOUTH</div>
        </div>
        <div v-else-if="swingLayout === 'FlowLayout'" class="p-3 flex flex-wrap gap-2 justify-center">
          <span v-for="i in 6" :key="i" class="px-3 py-1.5 rounded-lg bg-sky-500/20 border border-sky-400/50 font-mono text-[11px]">按钮 {{ i }}</span>
        </div>
        <div v-else class="p-2 grid grid-cols-3 gap-1.5 text-center font-mono text-[11px]">
          <span v-for="i in 6" :key="i" class="py-3 rounded-lg bg-emerald-500/20 border border-emerald-400/50">格 {{ i }}</span>
        </div>
      </div>

      <div class="flex flex-wrap items-center gap-2">
        <label class="flex items-center gap-1.5 font-mono text-[11px]">JTextField({{ swingCols }}) <input v-model.number="swingCols" type="range" min="4" max="16" class="w-20 accent-amber-400" /></label>
        <input v-model="swingText" :size="swingCols" class="px-2.5 py-1 rounded-lg jc-card-subtle font-mono text-xs border border-slate-600 w-auto max-w-full" />
        <button class="miuix-pill jc-btn-primary px-3 py-1" @click="swingFire">JButton 触发事件</button>
      </div>
      <div v-if="swingLogs.length" class="font-mono text-[11px] text-emerald-300 bg-slate-950/80 px-2.5 py-1.5 rounded-xl">{{ swingLogs[0] }}</div>
    </div>
  </div>
</template>
