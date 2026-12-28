<script setup lang="ts">
import { ref, onMounted, watch, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Play, Pause, SkipForward, Lightbulb, BookOpen, Star, RotateCcw, Code2, Blocks, ChevronRight, GraduationCap } from 'lucide-vue-next'
import { useGameStore } from '../stores/gameStore'
import type { ArenaLevel, ErrorDiagnostic } from '../types'
import MonacoJavaEditor from '../components/MonacoJavaEditor.vue'
import FadedParsons from '../components/FadedParsons.vue'
import ArenaCanvas, { type ArenaAnimEvent } from '../components/ArenaCanvas.vue'
import ErrorDiagnosticPanel from '../components/ErrorDiagnosticPanel.vue'
import { sfx } from '../utils/sfx'

const store = useGameStore()
const route = useRoute()
const router = useRouter()

const editorRef = ref<InstanceType<typeof MonacoJavaEditor> | null>(null)
const levels = ref<ArenaLevel[]>([])
const level = ref<ArenaLevel | null>(null)
const code = ref('')
const tier = ref<1 | 2>(2)
const running = ref(false)
const stdout = ref('')
const diagnostic = ref<ErrorDiagnostic | null>(null)
const resultInfo = ref<any>(null)
const showHints = ref(false)
const showExplanation = ref(false)

// Playback state
const events = ref<any[]>([])
const playIdx = ref(0)
const playing = ref(false)
const speed = ref(1)
const heroPos = ref({ x: 1, y: 1 })
const collectedGems = ref(new Set<string>())
const openedDoors = ref(new Set<string>())
const defeatedEnemies = ref(new Set<string>())
const enemiesHp = ref<Record<string, number>>({})
const lastEvent = ref<ArenaAnimEvent | null>(null)
const passedNow = ref(false)
const speech = ref('')
const effectText = ref('')
const liveVars = ref<Record<string, string>>({})
let timer: number | null = null
let eventSeq = 0

const SNIPPETS = [
  { label: '→ 右移', code: 'hero.moveRight();\n        ' },
  { label: '↑ 上移', code: 'hero.moveUp();\n        ' },
  { label: '↓ 下移', code: 'hero.moveDown();\n        ' },
  { label: '💎 捡宝石', code: 'hero.collectGem();\n        ' },
  { label: '⚔️ 攻击', code: 'hero.attack("right");\n        ' },
  { label: '🔁 for 循环', code: 'for (int i = 0; i < 3; i++) {\n            hero.moveRight();\n            hero.collectGem();\n        }\n        ' },
  { label: '🔀 if 判断', code: 'if (hero.hasEnemyAhead()) {\n            hero.attack("right");\n        }\n        ' },
]

const nextLevel = computed(() => {
  if (!level.value) return null
  const idx = levels.value.findIndex(l => l.id === level.value!.id)
  return idx >= 0 && idx < levels.value.length - 1 ? levels.value[idx + 1] : null
})

function insertSnippet(snippet: string) {
  sfx.click()
  if (editorRef.value) {
    editorRef.value.insertSnippet(snippet)
  } else {
    code.value += '\n' + snippet
  }
}

function resetWorld() {
  if (timer) { window.clearInterval(timer); timer = null }
  playing.value = false
  playIdx.value = 0
  passedNow.value = false
  collectedGems.value = new Set()
  openedDoors.value = new Set()
  defeatedEnemies.value = new Set()
  speech.value = ''
  effectText.value = ''
  liveVars.value = {}
  lastEvent.value = null
  const hpMap: Record<string, number> = {}
  for (const e of (level.value?.enemies || [])) {
    hpMap[`${e.x},${e.y}`] = e.hp
  }
  enemiesHp.value = hpMap
  if (!level.value) return
  for (let y = 0; y < level.value.grid.length; y++) {
    const x = level.value.grid[y].indexOf('S')
    if (x >= 0) { heroPos.value = { x, y }; break }
  }
}

async function loadLevels() {
  levels.value = await fetch('/api/arena-levels').then(r => r.json())
  const id = String(route.params.levelId || 'arena-1-1')
  level.value = levels.value.find(l => l.id === id) || levels.value[0] || null
  if (level.value) {
    code.value = level.value.progress?.last_code || level.value.starterCode
    // Default absolute beginners on Level 1 to Lv.1 Faded Parsons blocks
    if (level.value.id === 'arena-1-1' && !level.value.progress?.passed) {
      tier.value = 1
    }
    resetWorld()
    events.value = []
    diagnostic.value = null
    resultInfo.value = null
    stdout.value = ''
  }
}

onMounted(loadLevels)
watch(() => route.params.levelId, loadLevels)

function applyEvent(ev: any) {
  if (!ev) return
  if (ev.vars) liveVars.value = { ...ev.vars }
  eventSeq += 1
  lastEvent.value = { seq: eventSeq, type: ev.type, x: ev.x, y: ev.y, detail: ev.detail || '' }

  if (ev.type === 'spawn' || ev.type === 'move') {
    heroPos.value = { x: ev.x, y: ev.y }
    if (ev.type === 'move') sfx.step()
  } else if (ev.type === 'gem') {
    collectedGems.value = new Set([...collectedGems.value, `${ev.x},${ev.y}`])
    effectText.value = '💎 +1 宝石!'
    sfx.gem()
  } else if (ev.type === 'kill') {
    const k = `${ev.x},${ev.y}`
    defeatedEnemies.value = new Set([...defeatedEnemies.value, k])
    enemiesHp.value = { ...enemiesHp.value, [k]: 0 }
    effectText.value = `⚔️ ${ev.detail}`
    sfx.crit()
  } else if (ev.type === 'attack') {
    const k = `${ev.x},${ev.y}`
    if (k in enemiesHp.value) {
      enemiesHp.value = { ...enemiesHp.value, [k]: Math.max(0, enemiesHp.value[k] - 1) }
    }
    effectText.value = `⚔️ ${ev.detail}`
    sfx.attack()
  } else if (ev.type === 'unlock') {
    openedDoors.value = new Set([...openedDoors.value, `${ev.x},${ev.y}`])
    effectText.value = `🔓 ${ev.detail}`
    sfx.shieldBreak()
  } else if (ev.type === 'say') {
    speech.value = ev.detail
  } else if (ev.type === 'summon') {
    speech.value = `召唤 ${ev.detail.split(':')[0]}!`
    sfx.spell()
  } else if (ev.type === 'blocked' || ev.type === 'error') {
    effectText.value = `⚠️ ${ev.detail}`
    sfx.error()
  }
}

function stepForward() {
  if (playIdx.value >= events.value.length) {
    playing.value = false
    if (timer) { window.clearInterval(timer); timer = null }
    if (resultInfo.value?.passed) {
      passedNow.value = true
      sfx.victory()
    }
    return
  }
  applyEvent(events.value[playIdx.value])
  playIdx.value += 1
}

function startPlayback() {
  if (timer) window.clearInterval(timer)
  playing.value = true
  timer = window.setInterval(stepForward, Math.round(420 / speed.value))
}

function togglePlay() {
  if (playing.value) {
    playing.value = false
    if (timer) { window.clearInterval(timer); timer = null }
  } else {
    if (playIdx.value >= events.value.length) resetWorld()
    startPlayback()
  }
}

async function runJudge(customCode?: string) {
  if (!level.value || running.value) return
  const submitCode = customCode ?? code.value
  if (customCode) code.value = customCode
  running.value = true
  diagnostic.value = null
  stdout.value = ''
  resultInfo.value = null
  resetWorld()
  sfx.compileRun()

  try {
    const res = await fetch('/api/judge', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ mode: 'arena', levelId: level.value.id, code: submitCode, tier: tier.value }),
    }).then(r => r.json())
    resultInfo.value = res
    stdout.value = res.stdout || ''
    diagnostic.value = res.diagnostic || null
    if (res.reward) store.syncReward(res.reward)
    if (res.arena?.events) {
      events.value = res.arena.events
      startPlayback()
    } else if (res.diagnostic) {
      sfx.error()
    }
    if (res.passed) await store.fetchCurriculum()
  } finally {
    running.value = false
  }
}
</script>

<template>
  <div v-if="level" class="space-y-4 animate-card-enter">
    <!-- Gentle beginner guide strip on Level 1 -->
    <div v-if="level.id === 'arena-1-1'" class="rounded-xl border border-amber-500/40 bg-amber-500/10 px-4 py-2.5 flex flex-wrap items-center justify-between gap-2 text-xs">
      <div class="flex items-center gap-2 text-amber-200">
        <GraduationCap class="w-4 h-4 text-amber-400 shrink-0" />
        <span><strong>零基础小贴士：</strong>第一次写 Java 没关系！可以先点右侧的「零基础 8 步互动教程」，或直接切换到「Lv.1 积木拼装」体验。</span>
      </div>
      <div class="flex gap-2">
        <button class="jc-btn-secondary px-2.5 py-1 text-xs" @click="tier = 1; sfx.click()">切到积木拼装</button>
        <button class="jc-btn-primary px-3 py-1 text-xs" @click="sfx.click(); router.push('/tutorial')">打开入门教程 🎓</button>
      </div>
    </div>

    <!-- Top Level Bar -->
    <div class="jc-card p-3.5 flex flex-wrap items-center justify-between gap-3">
      <div class="flex items-center gap-3 overflow-x-auto">
        <span class="px-2 py-0.5 rounded bg-amber-500/20 text-amber-400 text-xs font-bold whitespace-nowrap">
          {{ level.isExtension ? '拓展秘境' : `单元 ${level.unitId}` }}
        </span>
        <div>
          <h1 class="font-extrabold text-base leading-tight">{{ level.title }}</h1>
          <div class="text-xs jc-muted">{{ level.subtitle }} · 目标：{{ level.goal }}</div>
        </div>
      </div>

      <div class="flex items-center gap-2">
        <select
          class="jc-btn-secondary px-2.5 py-1.5 text-xs bg-transparent"
          :value="level.id"
          @change="router.push(`/arena/${($event.target as HTMLSelectElement).value}`)"
        >
          <option v-for="l in levels" :key="l.id" :value="l.id" class="bg-slate-900 text-slate-100">
            {{ l.progress?.passed ? '✅' : '⚔️' }} {{ l.title }}
          </option>
        </select>
        <button class="jc-btn-secondary px-2.5 py-1.5 text-xs flex items-center gap-1" @click="showHints = !showHints">
          <Lightbulb class="w-3.5 h-3.5 text-amber-400" /> {{ showHints ? '收起引导' : '解题引导' }}
        </button>
        <button v-if="level.explanation" class="jc-btn-secondary px-2.5 py-1.5 text-xs flex items-center gap-1" @click="showExplanation = !showExplanation">
          <BookOpen class="w-3.5 h-3.5 text-sky-400" /> {{ showExplanation ? '收起解析' : '做题解析' }}
        </button>
      </div>
    </div>

    <div v-if="showHints" class="jc-card-subtle p-3 text-xs space-y-1 border-amber-500/40 animate-pop">
      <div v-for="(h, i) in level.hints" :key="i" class="text-amber-300">💡 引导 {{ i + 1 }}：{{ h }}</div>
    </div>
    <div v-if="showExplanation && level.explanation" class="jc-card-subtle p-3 text-xs space-y-1 border-sky-500/40 animate-pop">
      <div class="font-bold text-sky-400">📘 做题解析</div>
      <div class="leading-relaxed">{{ level.explanation }}</div>
    </div>

    <!-- Split Workspace -->
    <div class="grid grid-cols-1 lg:grid-cols-12 gap-4">
      <!-- Left: Editor / Faded Parsons -->
      <div class="lg:col-span-6 jc-card p-4 flex flex-col gap-3">
        <div class="flex items-center justify-between">
          <div class="flex gap-1.5">
            <button
              class="px-3 py-1 rounded-lg text-xs font-bold flex items-center gap-1"
              :class="tier === 1 ? 'bg-amber-500 text-slate-950' : 'jc-btn-secondary'"
              @click="tier = 1; sfx.click()"
            ><Blocks class="w-3.5 h-3.5" /> Lv.1 积木拼装</button>
            <button
              class="px-3 py-1 rounded-lg text-xs font-bold flex items-center gap-1"
              :class="tier === 2 ? 'bg-amber-500 text-slate-950' : 'jc-btn-secondary'"
              @click="tier = 2; sfx.click()"
            ><Code2 class="w-3.5 h-3.5" /> 真 Java 编辑器</button>
          </div>
          <div class="flex gap-1.5">
            <button class="jc-btn-secondary px-2.5 py-1 text-xs" title="重置代码" @click="code = level.starterCode"><RotateCcw class="w-3.5 h-3.5" /></button>
            <button class="jc-btn-secondary px-2.5 py-1 text-xs text-sky-400" @click="code = level.solutionCode; tier = 2">查看参考答案</button>
          </div>
        </div>

        <FadedParsons v-if="tier === 1" :parsons="level.parsons" @run="runJudge" />
        <template v-else>
          <!-- Beginner Quick Snippet Bar -->
          <div class="flex flex-wrap gap-1.5 items-center">
            <span class="text-[11px] jc-muted mr-1">快捷插入:</span>
            <button
              v-for="s in SNIPPETS"
              :key="s.label"
              class="px-2 py-1 rounded-md text-[11px] font-mono border jc-card-subtle hover:border-amber-400 hover:text-amber-300 transition-colors"
              @click="insertSnippet(s.code)"
            >{{ s.label }}</button>
          </div>

          <div class="h-[340px]">
            <MonacoJavaEditor ref="editorRef" v-model="code" :error-line="diagnostic?.line" @run="runJudge()" />
          </div>
          <div class="flex flex-wrap items-center justify-between gap-2">
            <span class="text-[11px] jc-muted font-mono">Ctrl + Enter 运行 · 3★ 最佳行数 ≤ {{ level.optimalLines }}</span>
            <button class="jc-btn-primary px-5 py-2 text-sm disabled:opacity-50" :disabled="running" @click="runJudge()">
              {{ running ? 'JDK 27 编译运行中...' : '▶ 运行并出招' }}
            </button>
          </div>
        </template>
      </div>

      <!-- Right: 2D Canvas + Controls + Diagnostics -->
      <div class="lg:col-span-6 space-y-3">
        <div class="jc-card p-4 space-y-3">
          <ArenaCanvas
            :level="level"
            :hero-avatar="store.profile.avatar"
            :hero-pos="heroPos"
            :collected-gems="collectedGems"
            :opened-doors="openedDoors"
            :defeated-enemies="defeatedEnemies"
            :enemies-hp="enemiesHp"
            :last-event="lastEvent"
            :passed="passedNow"
            :speech="speech"
            :effect-text="effectText"
          />

          <div class="flex flex-wrap items-center justify-between gap-2">
            <div class="flex items-center gap-1.5">
              <button class="jc-btn-secondary px-3 py-1.5 text-xs flex items-center gap-1" @click="togglePlay">
                <Pause v-if="playing" class="w-3.5 h-3.5" /><Play v-else class="w-3.5 h-3.5" /> {{ playing ? '暂停' : '回放' }}
              </button>
              <button class="jc-btn-secondary px-2.5 py-1.5 text-xs flex items-center gap-1" @click="stepForward">
                <SkipForward class="w-3.5 h-3.5" /> 单步 ({{ playIdx }}/{{ events.length }})
              </button>
              <select v-model.number="speed" class="jc-btn-secondary px-2 py-1.5 text-xs bg-transparent">
                <option :value="0.5" class="bg-slate-900">0.5x</option>
                <option :value="1" class="bg-slate-900">1x</option>
                <option :value="2" class="bg-slate-900">2x</option>
              </select>
            </div>

            <div class="flex items-center gap-2 text-xs">
              <span v-for="(v, k) in liveVars" :key="k" class="px-2 py-0.5 rounded bg-sky-500/20 text-sky-300 font-mono animate-pop">
                {{ k }}={{ v }}
              </span>
            </div>
          </div>
        </div>

        <ErrorDiagnosticPanel v-if="diagnostic" :diagnostic="diagnostic" />

        <div v-if="resultInfo?.arena" class="jc-card p-4 flex flex-wrap items-center justify-between gap-3 animate-pop">
          <div>
            <div class="font-extrabold text-sm flex items-center gap-2" :class="resultInfo.passed ? 'text-emerald-400' : 'text-amber-400'">
              <span>{{ resultInfo.passed ? '🎉 通关成功！' : '还没抵达传送门，再调整一下~' }}</span>
              <span v-if="resultInfo.passed" class="flex items-center gap-0.5 text-amber-400">
                <Star v-for="s in 3" :key="s" class="w-4 h-4" :fill="s <= resultInfo.stars ? '#f59e0b' : 'none'" />
              </span>
            </div>
            <div class="text-xs jc-muted mt-1">
              宝石 {{ resultInfo.arena.gemsCollected }}/{{ resultInfo.arena.totalGems }} ·
              敌人全清 {{ resultInfo.arena.allEnemiesDefeated ? '✅' : '❌' }} ·
              耗时 {{ resultInfo.elapsedMs }}ms
            </div>
          </div>
          <button
            v-if="resultInfo.passed && nextLevel"
            class="jc-btn-primary px-4 py-2 text-xs flex items-center gap-1"
            @click="router.push(`/arena/${nextLevel.id}`)"
          >下一关：{{ nextLevel.title }} <ChevronRight class="w-4 h-4" /></button>
        </div>

        <div v-if="stdout" class="jc-card-subtle p-3">
          <div class="text-[11px] jc-muted mb-1">控制台输出 (stdout)</div>
          <pre class="font-mono text-xs text-emerald-300 whitespace-pre-wrap">{{ stdout }}</pre>
        </div>
      </div>
    </div>
  </div>
</template>
