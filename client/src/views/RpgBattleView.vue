<script setup lang="ts">
import { ref, computed, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Shield, Flame, Eye, BookOpen, RotateCcw, ZoomIn, X, ChevronRight, Code2, Check, X as XIcon, Star, Lightbulb, AlertTriangle } from 'lucide-vue-next'
import { useGameStore } from '../stores/gameStore'
import { TYPE_LABELS, type Question } from '../types'
import { renderRichText } from '../utils/richText'
import { sfx } from '../utils/sfx'
import { heroAvatarUrl, BOSS_AVATAR_URL, BOSS_NAME } from '../utils/avatars'

const store = useGameStore()
const route = useRoute()
const router = useRouter()

const questions = ref<Question[]>([])
const qIdx = ref(0)
const loading = ref(true)
const heroHp = ref(100)
const combo = ref(0)
const bossMaxHp = computed(() => Math.max(1, questions.value.length * 100))
const bossHp = ref(100)
const finished = ref(false)

type SpellId = 'lens' | 'book' | 'rewind'
const SPELL_LABELS: Record<SpellId, string> = {
  lens: '排错透镜',
  book: '语法圣典',
  rewind: '时光回溯',
}

// Per-question state
const selectedKey = ref('')
const textInput = ref('')
const feedback = ref<any>(null)
const usedHint = ref(false)
const eliminatedKey = ref('')
const itemUsedThisQ = ref<'' | SpellId>('')
const shakingSpell = ref<'' | SpellId>('')
const shakingOptions = ref(false)
const spellNotice = ref<{ key: number; text: string } | null>(null)
const spellLens = ref(3)
const spellBook = ref(2)
const spellRewind = ref(2)
const zoomImg = ref<string | null>(null)
const showMiniCard = ref(false)
const selectedKeywords = ref<Set<string>>(new Set())
const shieldBroken = ref(false)
const filterType = ref('')

const curQ = computed(() => questions.value[qIdx.value] || null)
const comboMult = computed(() => Math.min(2.0, 1 + combo.value * 0.2).toFixed(1))

const curUnitMeta = computed(() => {
  const uid = Number(route.params.unitId)
  return [...store.mainline, ...store.extensions].find(u => u.id === uid) || null
})

const bookUnitMeta = computed(() => {
  const uid = curQ.value?.unitId ?? Number(route.params.unitId)
  return [...store.mainline, ...store.extensions].find(u => u.id === uid) || null
})

const lensApplicable = computed(() => {
  const q = curQ.value
  if (!q || feedback.value) return false
  if ((q.type === 'mcq' || q.type === 'bug_hunt') && (q.options?.length || 0) >= 3 && q.options.some(o => o.key !== q.answer)) {
    return true
  }
  if ((q.type === 'fill' || q.type === 'code_trace') && Boolean(q.answer)) {
    return true
  }
  return false
})

const bookApplicable = computed(() => {
  const q = curQ.value
  return Boolean(q && !feedback.value && q.type !== 'coding' && bookUnitMeta.value?.cards?.length)
})

const rewindApplicable = computed(() => Boolean(curQ.value && feedback.value && !feedback.value.correct))

// Dynamic duel animation states
const heroAnim = ref('')
const bossAnim = ref('')
const projectileActive = ref(false)
const bossShockKey = ref(0)
const bossPopup = ref<{ key: number; text: string; color: string } | null>(null)
const heroPopup = ref<{ key: number; text: string } | null>(null)
let fxSeq = 0

const bossAvatar = computed(() => BOSS_AVATAR_URL)

function triggerHeroStrike(dmg: number, isCrit: boolean) {
  fxSeq += 1
  const k = fxSeq
  heroAnim.value = 'animate-lunge-right'
  projectileActive.value = true
  setTimeout(() => {
    bossAnim.value = 'animate-hit-flash'
    bossShockKey.value = k
    bossPopup.value = { key: k, text: isCrit ? `🔥 暴击 -${dmg}!` : `⚔️ -${dmg}`, color: isCrit ? '#fde047' : '#fb923c' }
  }, 240)
  setTimeout(() => { heroAnim.value = ''; projectileActive.value = false }, 460)
  setTimeout(() => { bossAnim.value = '' }, 720)
  setTimeout(() => { if (bossPopup.value?.key === k) bossPopup.value = null }, 1150)
}

function triggerBossStrike() {
  fxSeq += 1
  const k = fxSeq
  bossAnim.value = 'animate-lunge-left'
  setTimeout(() => {
    heroAnim.value = 'animate-hit-flash'
    heroPopup.value = { key: k, text: '-12 HP' }
  }, 210)
  setTimeout(() => { bossAnim.value = '' }, 460)
  setTimeout(() => { heroAnim.value = '' }, 680)
  setTimeout(() => { if (heroPopup.value?.key === k) heroPopup.value = null }, 1100)
}

async function loadQuestions() {
  loading.value = true
  finished.value = false
  qIdx.value = 0
  heroHp.value = 100
  combo.value = 0
  spellLens.value = 3
  spellBook.value = 2
  spellRewind.value = 2
  resetTurn()

  const uid = String(route.params.unitId)
  let url = uid === 'due'
    ? '/api/grimoire/due'
    : `/api/questions?unitId=${uid}&mode=campaign`
  if (filterType.value && uid !== 'due') url += `&type=${filterType.value}`
  questions.value = await fetch(url).then(r => r.json())
  bossHp.value = Math.max(1, questions.value.length * 100)
  loading.value = false
}

function resetTurn() {
  selectedKey.value = ''
  textInput.value = ''
  feedback.value = null
  usedHint.value = false
  eliminatedKey.value = ''
  itemUsedThisQ.value = ''
  showMiniCard.value = false
  shakingSpell.value = ''
  shakingOptions.value = false
  spellNotice.value = null
  selectedKeywords.value = new Set()
  shieldBroken.value = false
}

async function submitAnswer(ans: any, selfRating?: string, forceCorrect?: boolean) {
  if (!curQ.value || feedback.value) return
  const res = await fetch('/api/progress/answer', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      questionId: curQ.value.id,
      answer: ans,
      usedHint: usedHint.value,
      selfRating,
      forceCorrect,
    }),
  }).then(r => r.json())

  feedback.value = res
  if (res.reward) store.syncReward(res.reward)

  if (res.correct) {
    combo.value += 1
    const dmg = Math.round(100 * (1 + Math.min(1, combo.value * 0.15)))
    bossHp.value = Math.max(0, bossHp.value - dmg)
    const isCrit = combo.value >= 3
    triggerHeroStrike(dmg, isCrit)
    if (isCrit) sfx.crit()
    else sfx.attack()
  } else {
    combo.value = 0
    heroHp.value = Math.max(10, heroHp.value - 12)
    triggerBossStrike()
    sfx.hurt()
  }
}

function formatExpectedAnswer(expected: any, q: Question | null): string {
  if (typeof expected === 'boolean') return expected ? '正确 (√)' : '错误 (×)'
  if (q && (q.type === 'mcq' || q.type === 'bug_hunt') && q.options?.length) {
    const matched = q.options.find(o => o.key.toUpperCase() === String(expected || '').toUpperCase())
    if (matched) return `${matched.key} · ${matched.text}`
  }
  return String(expected ?? '')
}

function nextQuestion() {
  sfx.click()
  if (qIdx.value >= questions.value.length - 1) {
    finished.value = true
    sfx.victory()
    store.bootstrap()
    store.fetchCurriculum()
    return
  }
  qIdx.value += 1
  resetTurn()
}

let shakeTimer: number | undefined
function rejectSpell(spell: SpellId, msg: string, shakeOpts = false) {
  sfx.error()
  if (shakeTimer) window.clearTimeout(shakeTimer)
  shakingSpell.value = ''
  if (shakeOpts) shakingOptions.value = false
  requestAnimationFrame(() => {
    shakingSpell.value = spell
    if (shakeOpts) shakingOptions.value = true
  })
  shakeTimer = window.setTimeout(() => {
    shakingSpell.value = ''
    shakingOptions.value = false
  }, 420)
  const k = ++fxSeq
  spellNotice.value = { key: k, text: msg }
  store.showToast(msg, 'info')
  window.setTimeout(() => {
    if (spellNotice.value?.key === k) spellNotice.value = null
  }, 2800)
}

function useLensSpell() {
  if (!curQ.value) return
  if (itemUsedThisQ.value) {
    rejectSpell('lens', `每道题只能使用 1 个道具且仅限 1 次（本题已用「${SPELL_LABELS[itemUsedThisQ.value]}」），未消耗次数`)
    return
  }
  if (spellLens.value <= 0) {
    rejectSpell('lens', '「排错透镜」本轮剩余次数已用完')
    return
  }
  if (feedback.value) {
    rejectSpell('lens', '本题已作答，「排错透镜」仅在作答前可用（未消耗次数）')
    return
  }
  if (!lensApplicable.value) {
    rejectSpell('lens', `当前「${TYPE_LABELS[curQ.value.type]}」不适用「排错透镜」（仅适用于选择/挑错/填空/读程题），未消耗次数`, true)
    return
  }
  if ((curQ.value.type === 'mcq' || curQ.value.type === 'bug_hunt') && (curQ.value.options?.length || 0) >= 3) {
    const wrong = curQ.value.options.find(o => o.key !== curQ.value!.answer && o.key !== eliminatedKey.value)
    if (!wrong) {
      rejectSpell('lens', '本题没有可排除的干扰项（未消耗次数）', true)
      return
    }
    eliminatedKey.value = wrong.key
    spellLens.value -= 1
    itemUsedThisQ.value = 'lens'
    usedHint.value = true
    sfx.spell()
    store.showToast(`排错透镜已排除干扰项 ${wrong.key}`, 'info')
  } else if ((curQ.value.type === 'fill' || curQ.value.type === 'code_trace') && curQ.value.answer) {
    const ans = String(curQ.value.answer)
    spellLens.value -= 1
    itemUsedThisQ.value = 'lens'
    usedHint.value = true
    sfx.spell()
    store.showToast(`提示：答案首字符是 "${ans[0]}"，共 ${ans.length} 个字符`, 'info')
  }
}

function useBookSpell() {
  if (!curQ.value) return
  if (itemUsedThisQ.value) {
    rejectSpell('book', `每道题只能使用 1 个道具且仅限 1 次（本题已用「${SPELL_LABELS[itemUsedThisQ.value]}」），未消耗次数`)
    return
  }
  if (spellBook.value <= 0) {
    rejectSpell('book', '「语法圣典」本轮剩余次数已用完')
    return
  }
  if (feedback.value) {
    rejectSpell('book', '本题已作答并显示解析，无需使用「语法圣典」（未消耗次数）')
    return
  }
  if (curQ.value.type === 'coding') {
    rejectSpell('book', '编程大题请前往代码锻造坊作答，本题不适用「语法圣典」（未消耗次数）', true)
    return
  }
  if (!bookUnitMeta.value?.cards?.length) {
    rejectSpell('book', '本题暂无对应的「语法圣典」速记卡，未消耗次数', true)
    return
  }
  spellBook.value -= 1
  itemUsedThisQ.value = 'book'
  usedHint.value = true
  showMiniCard.value = true
  sfx.spell()
}

function useRewindSpell() {
  if (!curQ.value) return
  if (itemUsedThisQ.value) {
    rejectSpell('rewind', `每道题只能使用 1 个道具且仅限 1 次（本题已用「${SPELL_LABELS[itemUsedThisQ.value]}」），未消耗次数`)
    return
  }
  if (spellRewind.value <= 0) {
    rejectSpell('rewind', '「时光回溯」本轮剩余次数已用完')
    return
  }
  if (!feedback.value) {
    rejectSpell('rewind', '「时光回溯」仅在答错后可用，未消耗次数', true)
    return
  }
  if (feedback.value.correct) {
    rejectSpell('rewind', '本题已答对，无需使用「时光回溯」（未消耗次数）')
    return
  }
  spellRewind.value -= 1
  itemUsedThisQ.value = 'rewind'
  usedHint.value = true
  heroHp.value = Math.min(100, heroHp.value + 12)
  feedback.value = null
  selectedKey.value = ''
  textInput.value = ''
  sfx.spell()
  store.showToast('时光已回溯！已恢复 HP，请重新作答本题', 'info')
}

function toggleKeyword(kw: string) {
  sfx.click()
  const copy = new Set(selectedKeywords.value)
  if (copy.has(kw)) copy.delete(kw)
  else copy.add(kw)
  selectedKeywords.value = copy
}

function breakShortShield() {
  shieldBroken.value = true
  sfx.shieldBreak()
}

function onKey(e: KeyboardEvent) {
  if (!curQ.value || e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement) return
  if (feedback.value && e.key === 'Enter') {
    nextQuestion()
    return
  }
  if (!feedback.value && (curQ.value.type === 'mcq' || curQ.value.type === 'bug_hunt')) {
    const map: Record<string, string> = { '1': 'A', '2': 'B', '3': 'C', '4': 'D' }
    const target = map[e.key]
    if (target && eliminatedKey.value !== target && curQ.value.options?.some(o => o.key === target)) {
      selectedKey.value = target
      submitAnswer(target)
    }
  } else if (!feedback.value && curQ.value.type === 'tf') {
    if (e.key === '1' || e.key === 'ArrowLeft') submitAnswer(true)
    if (e.key === '2' || e.key === 'ArrowRight') submitAnswer(false)
  }
}

onMounted(() => {
  if (!store.mainline.length) store.fetchCurriculum()
  loadQuestions()
  window.addEventListener('keydown', onKey)
})
onBeforeUnmount(() => window.removeEventListener('keydown', onKey))
watch(() => [route.params.unitId, filterType.value], loadQuestions)
</script>

<template>
  <div class="max-w-4xl mx-auto space-y-4">
    <!-- Filter / Back bar -->
    <div class="flex flex-wrap items-center justify-between gap-2">
      <div class="flex items-center gap-2">
        <button class="jc-btn-secondary px-3 py-1.5 text-xs" @click="router.push('/')">← 返回地图</button>
        <h1 class="font-extrabold text-base">
          {{ route.params.unitId === 'due' ? '📖 封印魔典 · 错题突击战' : (curUnitMeta?.templeName || `单元 ${route.params.unitId} 试炼`) }}
        </h1>
      </div>
      <div v-if="route.params.unitId !== 'due'" class="flex items-center gap-1.5 text-xs">
        <select v-model="filterType" class="jc-btn-secondary px-2.5 py-1.5 bg-transparent">
          <option value="" class="bg-slate-900">全部题型</option>
          <option v-for="(label, key) in TYPE_LABELS" :key="key" :value="key" class="bg-slate-900">{{ label }}</option>
        </select>
      </div>
    </div>

    <div v-if="loading" class="jc-card p-12 text-center jc-muted">正在召唤题目 Boss...</div>
    <div v-else-if="!questions.length" class="jc-card p-12 text-center space-y-3">
      <div class="text-4xl">✨</div>
      <div class="font-bold">当前筛选下没有待挑战题目！</div>
      <button class="jc-btn-primary px-5 py-2 text-sm" @click="filterType = ''; router.push('/')">返回大陆地图</button>
    </div>

    <div v-else-if="finished" class="jc-card p-10 text-center space-y-4 animate-pop">
      <img :src="heroAvatarUrl(store.profile.avatar)" class="w-20 h-20 mx-auto rounded-2xl object-cover object-top border-2 border-amber-400 bg-slate-900" />
      <h2 class="text-2xl font-black text-amber-400">试炼通关！</h2>
      <p class="text-sm jc-muted">已完成本轮 {{ questions.length }} 道真题交锋，错题与使用提示的题已自动封入「封印魔典」供考前追击。</p>
      <div class="flex justify-center gap-3 pt-2">
        <button class="jc-btn-secondary px-4 py-2 text-sm" @click="router.push('/grimoire')">查看封印魔典</button>
        <button class="jc-btn-primary px-5 py-2 text-sm" @click="router.push('/')">返回大陆地图</button>
      </div>
    </div>

    <template v-else-if="curQ">
      <!-- Dynamic RPG Hero vs Boss Duel Stage -->
      <div class="jc-card p-5 relative overflow-hidden" style="background: linear-gradient(120deg, rgba(15,23,42,0.96) 0%, rgba(30,41,59,0.92) 50%, rgba(45,24,42,0.92) 100%);">
        <div class="grid grid-cols-1 md:grid-cols-12 gap-4 items-center">
          <!-- Hero Side -->
          <div class="md:col-span-4 flex items-center gap-3 relative">
            <div class="relative shrink-0" :class="heroAnim || 'animate-float-idle'">
              <img :src="heroAvatarUrl(store.profile.avatar)" class="w-16 h-16 rounded-2xl object-cover object-top border-2 border-emerald-400 shadow-lg bg-slate-900" alt="Hero" />
              <div v-if="heroPopup" :key="heroPopup.key" class="pointer-events-none absolute left-1/2 -top-2 font-black text-base text-rose-400 whitespace-nowrap animate-dmg-float drop-shadow">
                {{ heroPopup.text }}
              </div>
            </div>
            <div class="flex-1 min-w-0">
              <div class="flex items-center justify-between text-xs mb-1">
                <span class="font-bold text-emerald-300 flex items-center gap-1"><Shield class="w-3.5 h-3.5" /> {{ store.profile.name }}</span>
                <span class="font-mono text-slate-300">{{ heroHp }}/100</span>
              </div>
              <div class="relative w-full h-3 rounded-full bg-slate-800 overflow-hidden border border-slate-700">
                <div class="absolute inset-y-0 left-0 bg-white/50 transition-all duration-700" :style="{ width: heroHp + '%' }" />
                <div class="absolute inset-y-0 left-0 bg-gradient-to-r from-emerald-500 to-lime-400 transition-all duration-200" :style="{ width: heroHp + '%' }" />
              </div>
            </div>
          </div>

          <!-- Center Duel Lane + Projectile + Combo -->
          <div class="md:col-span-4 relative flex flex-col items-center justify-center py-2">
            <div v-if="projectileActive" class="pointer-events-none absolute inset-x-0 top-1/2 h-4 overflow-visible">
              <div class="w-6 h-6 rounded-full bg-gradient-to-r from-amber-300 via-orange-400 to-rose-500 shadow-[0_0_18px_#fbbf24] animate-projectile-fly" />
            </div>
            <div
              class="inline-flex items-center gap-1.5 px-3.5 py-1 rounded-full bg-amber-500/20 border border-amber-400/50 text-amber-300 font-black text-sm"
              :class="combo >= 2 ? 'animate-combo-pulse' : ''"
            >
              <Flame class="w-4 h-4" /> Combo x{{ combo }} ({{ comboMult }}x)
            </div>
            <div class="text-[11px] text-slate-400 mt-1.5">第 {{ qIdx + 1 }} / {{ questions.length }} 回合 · {{ curQ.source }}</div>
          </div>

          <!-- Boss Side -->
          <div class="md:col-span-4 flex items-center gap-3 flex-row-reverse relative">
            <div class="relative shrink-0" :class="bossAnim || 'animate-float-idle'" style="animation-delay: 0.4s">
              <div v-if="bossShockKey" :key="'ring-'+bossShockKey" class="pointer-events-none absolute left-1/2 top-1/2 w-16 h-16 rounded-full border-2 border-amber-400 animate-shock-ring" />
              <img :src="bossAvatar" class="w-16 h-16 rounded-2xl object-cover object-top border-2 border-rose-500 shadow-lg bg-slate-900 relative z-10" alt="Boss" />
              <div v-if="bossPopup" :key="bossPopup.key" class="pointer-events-none absolute left-1/2 -top-2 z-20 font-black text-lg whitespace-nowrap animate-dmg-float drop-shadow" :style="{ color: bossPopup.color }">
                {{ bossPopup.text }}
              </div>
            </div>
            <div class="flex-1 min-w-0">
              <div class="flex items-center justify-between text-xs mb-1">
                <span class="font-mono text-slate-300">{{ Math.round((bossHp / bossMaxHp) * 100) }}%</span>
                <span class="font-bold text-rose-400">{{ BOSS_NAME }}</span>
              </div>
              <div class="relative w-full h-3 rounded-full bg-slate-800 overflow-hidden border border-slate-700">
                <div class="absolute inset-y-0 right-0 bg-white/50 transition-all duration-700" :style="{ width: Math.round((bossHp / bossMaxHp) * 100) + '%' }" />
                <div class="absolute inset-y-0 right-0 bg-gradient-to-l from-rose-500 to-orange-500 transition-all duration-200" :style="{ width: Math.round((bossHp / bossMaxHp) * 100) + '%' }" />
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 3 Spell Cards -->
      <div class="space-y-2">
        <div class="flex flex-wrap items-center gap-2">
          <button
            class="jc-btn-secondary px-3 py-1.5 text-xs flex items-center gap-1 transition-all"
            :class="[
              shakingSpell === 'lens' ? 'animate-shake border-rose-400 text-rose-300 bg-rose-500/15' :
              itemUsedThisQ === 'lens' ? 'border-emerald-400/60 bg-emerald-500/15 text-emerald-300' :
              (itemUsedThisQ || spellLens <= 0 || !lensApplicable) ? 'opacity-50 border-dashed' : ''
            ]"
            @click="useLensSpell"
          >
            <Eye class="w-3.5 h-3.5 text-sky-400" /> 排错透镜 ({{ spellLens }})
            <span v-if="itemUsedThisQ === 'lens'" class="ml-1 px-1 rounded bg-emerald-500/30 text-[10px]">已用</span>
          </button>
          <button
            class="jc-btn-secondary px-3 py-1.5 text-xs flex items-center gap-1 transition-all"
            :class="[
              shakingSpell === 'book' ? 'animate-shake border-rose-400 text-rose-300 bg-rose-500/15' :
              itemUsedThisQ === 'book' ? 'border-emerald-400/60 bg-emerald-500/15 text-emerald-300' :
              (itemUsedThisQ || spellBook <= 0 || !bookApplicable) ? 'opacity-50 border-dashed' : ''
            ]"
            @click="useBookSpell"
          >
            <BookOpen class="w-3.5 h-3.5 text-amber-400" /> 语法圣典 ({{ spellBook }})
            <span v-if="itemUsedThisQ === 'book'" class="ml-1 px-1 rounded bg-emerald-500/30 text-[10px]">已用</span>
          </button>
          <button
            class="jc-btn-secondary px-3 py-1.5 text-xs flex items-center gap-1 transition-all"
            :class="[
              shakingSpell === 'rewind' ? 'animate-shake border-rose-400 text-rose-300 bg-rose-500/15' :
              itemUsedThisQ === 'rewind' ? 'border-emerald-400/60 bg-emerald-500/15 text-emerald-300' :
              (itemUsedThisQ || spellRewind <= 0 || !rewindApplicable) ? 'opacity-50 border-dashed' : ''
            ]"
            @click="useRewindSpell"
          >
            <RotateCcw class="w-3.5 h-3.5 text-emerald-400" /> 时光回溯 ({{ spellRewind }})
            <span v-if="itemUsedThisQ === 'rewind'" class="ml-1 px-1 rounded bg-emerald-500/30 text-[10px]">已用</span>
          </button>
          <span
            class="px-2.5 py-1 rounded-full text-[11px] font-bold border"
            :class="itemUsedThisQ ? 'bg-emerald-500/15 border-emerald-500/40 text-emerald-300' : 'bg-amber-500/10 border-amber-500/30 text-amber-300'"
          >{{ itemUsedThisQ ? `本题已用：${SPELL_LABELS[itemUsedThisQ]}` : '每题限用 1 个道具' }}</span>
          <span class="ml-auto px-2.5 py-1 rounded-full bg-slate-500/20 text-xs font-bold">{{ TYPE_LABELS[curQ.type] }}</span>
        </div>
        <div
          v-if="spellNotice"
          :key="spellNotice.key"
          class="animate-shake text-xs text-amber-300 bg-amber-500/10 border border-amber-500/35 rounded-lg px-3 py-1.5"
        >
          ⚠ {{ spellNotice.text }}
        </div>
      </div>

      <!-- Question Arena Card -->
      <Transition name="slide-card" mode="out-in">
      <div :key="curQ.id" class="jc-card p-5 space-y-4">
        <div class="whitespace-pre-line text-base font-medium leading-relaxed">{{ curQ.stem }}</div>

        <!-- Embedded Code Screenshots (4-9.docx) -->
        <div v-if="curQ.images?.length" class="space-y-2">
          <div
            v-for="img in curQ.images"
            :key="img"
            class="relative inline-block rounded-xl overflow-hidden border border-slate-600 bg-white p-1.5 cursor-zoom-in group"
            @click="zoomImg = img"
          >
            <img :src="img" class="max-h-72 object-contain" alt="原卷代码截图" />
            <div class="absolute bottom-2 right-2 px-2 py-1 rounded bg-black/70 text-white text-[11px] flex items-center gap-1 opacity-80 group-hover:opacity-100">
              <ZoomIn class="w-3.5 h-3.5" /> 点击放大
            </div>
          </div>
        </div>

        <!-- MCQ & Bug Hunt -->
        <div v-if="curQ.type === 'mcq' || curQ.type === 'bug_hunt'" class="grid grid-cols-1 md:grid-cols-2 gap-2.5" :class="shakingOptions ? 'animate-shake' : ''">
          <button
            v-for="(opt, oi) in curQ.options"
            :key="opt.key"
            :disabled="Boolean(feedback) || eliminatedKey === opt.key"
            class="text-left p-3.5 rounded-xl border-2 transition-all flex items-start gap-2.5 text-sm"
            :class="[
              eliminatedKey === opt.key ? 'opacity-30 line-through border-slate-700' :
              feedback && opt.key === curQ.answer ? 'border-emerald-400 bg-emerald-500/15 text-emerald-200' :
              feedback && selectedKey === opt.key && !feedback.correct ? 'border-rose-400 bg-rose-500/15 text-rose-200 animate-shake' :
              'border-slate-700 jc-card-subtle hover:border-amber-400'
            ]"
            @click="selectedKey = opt.key; submitAnswer(opt.key)"
          >
            <span class="w-6 h-6 rounded-md bg-slate-800 border border-slate-600 flex items-center justify-center font-bold text-xs shrink-0">{{ opt.key }}</span>
            <span class="flex-1">{{ opt.text }}</span>
            <span class="text-[10px] jc-muted">{{ oi + 1 }}</span>
          </button>
        </div>

        <!-- True / False -->
        <div v-else-if="curQ.type === 'tf'" class="grid grid-cols-2 gap-4" :class="shakingOptions ? 'animate-shake' : ''">
          <button
            :disabled="Boolean(feedback)"
            class="py-4 rounded-xl border-2 font-black text-base transition-all"
            :class="feedback && curQ.answer === true ? 'border-emerald-400 bg-emerald-500/20 text-emerald-300' : 'border-slate-700 jc-card-subtle hover:border-emerald-400'"
            @click="submitAnswer(true)"
          >🛡️ 正确 (√)</button>
          <button
            :disabled="Boolean(feedback)"
            class="py-4 rounded-xl border-2 font-black text-base transition-all"
            :class="feedback && curQ.answer === false ? 'border-emerald-400 bg-emerald-500/20 text-emerald-300' : 'border-slate-700 jc-card-subtle hover:border-rose-400'"
            @click="submitAnswer(false)"
          >⚔️ 错误 (×)</button>
        </div>

        <!-- Fill / Code Trace -->
        <div v-else-if="curQ.type === 'fill' || curQ.type === 'code_trace'" class="flex flex-wrap gap-2" :class="shakingOptions ? 'animate-shake' : ''">
          <input
            v-model="textInput"
            :disabled="Boolean(feedback)"
            class="flex-1 min-w-[220px] px-4 py-2.5 rounded-xl jc-card-subtle font-mono text-sm focus:outline-none focus:border-amber-400"
            :placeholder="curQ.type === 'code_trace' ? '输入程序运行输出结果（如 5:15）...' : '输入填空答案...'"
            @keydown.enter="submitAnswer(textInput)"
          />
          <button class="jc-btn-primary px-6 py-2.5 text-sm" :disabled="Boolean(feedback)" @click="submitAnswer(textInput)">
            出招验证
          </button>
        </div>

        <!-- Short Answer: Two-step Keyword Shield Break -->
        <div v-else-if="curQ.type === 'short_answer'" class="space-y-3" :class="shakingOptions ? 'animate-shake' : ''">
          <div class="text-xs jc-muted">两步奥义破盾：① 点选或回忆核心采分关键词 → ② 展开满分模板自评掌握度</div>
          <div class="flex flex-wrap gap-2">
            <button
              v-for="kw in (curQ.keywords || [])"
              :key="kw"
              class="px-3 py-1.5 rounded-full text-xs font-bold border transition-all"
              :class="selectedKeywords.has(kw) ? 'bg-amber-500 text-slate-950 border-amber-400' : 'jc-card-subtle hover:border-amber-400'"
              @click="toggleKeyword(kw)"
            >✦ {{ kw }}</button>
          </div>
          <button v-if="!shieldBroken" class="jc-btn-primary px-5 py-2 text-sm" @click="breakShortShield">
            💥 击碎护盾，查看满分背诵模板
          </button>
          <div v-else-if="!feedback" class="jc-card-subtle p-4 space-y-3">
            <div class="text-sm leading-relaxed whitespace-pre-line">{{ curQ.answer }}</div>
            <div class="flex gap-2">
              <button class="px-4 py-1.5 rounded-lg text-xs font-bold bg-rose-500/20 text-rose-300 border border-rose-500/40" @click="submitAnswer('', 'again', false)">重来</button>
              <button class="px-4 py-1.5 rounded-lg text-xs font-bold bg-amber-500/20 text-amber-300 border border-amber-500/40" @click="submitAnswer('', 'hard', true)">模糊(明天复习)</button>
              <button class="px-4 py-1.5 rounded-lg text-xs font-bold bg-emerald-500/20 text-emerald-300 border border-emerald-500/40" @click="submitAnswer('', 'good', true)">已掌握!</button>
            </div>
          </div>
        </div>

        <!-- Coding jump -->
        <div v-else-if="curQ.type === 'coding'" class="p-4 rounded-xl jc-card-subtle flex flex-wrap items-center justify-between gap-3" :class="shakingOptions ? 'animate-shake' : ''">
          <div class="text-xs jc-muted">这是一道完整编程大题，前往「代码锻造坊」使用三阶积木/白板与真实 JDK 27 判题！</div>
          <button class="jc-btn-primary px-4 py-2 text-sm flex items-center gap-1.5" @click="router.push('/forge/exam-lab-' + curQ.id)">
            <Code2 class="w-4 h-4" /> 前往代码锻造坊
          </button>
        </div>

        <!-- Feedback panel -->
        <div
          v-if="feedback"
          class="p-4 rounded-xl border space-y-3 animate-pop"
          :class="feedback.correct ? 'bg-emerald-500/10 border-emerald-500/40' : 'bg-rose-500/10 border-rose-500/40'"
        >
          <div class="font-bold text-sm flex items-start gap-2" :class="feedback.correct ? 'text-emerald-400' : 'text-rose-400'">
            <Check v-if="feedback.correct" class="w-5 h-5 shrink-0 mt-0.5" />
            <XIcon v-else class="w-5 h-5 shrink-0 mt-0.5" />
            <span>{{ feedback.correct ? '漂亮命中！' : `回答有误，正确答案：${formatExpectedAnswer(feedback.expected, curQ)}` }}</span>
          </div>

          <!-- Specific Wrong-Option Diagnosis -->
          <div
            v-if="!feedback.correct && feedback.wrongReason"
            class="p-3 rounded-xl border border-rose-400/35 bg-rose-500/12 text-xs leading-relaxed flex items-start gap-2 text-rose-100 hie-diag-enter"
          >
            <AlertTriangle class="w-4 h-4 shrink-0 mt-0.5 text-rose-400" />
            <div class="space-y-0.5">
              <div class="font-extrabold text-rose-300">错选诊断 · 为什么你的答案不对</div>
              <div v-html="renderRichText(feedback.wrongReason)" />
            </div>
          </div>

          <!-- Instant Question-Specific Vivid Explanation -->
          <div
            class="p-3 rounded-xl border text-xs leading-relaxed flex items-start gap-2"
            :class="feedback.correct ? 'bg-emerald-500/10 border-emerald-500/25 text-emerald-100' : 'bg-amber-500/10 border-amber-400/35 text-amber-50'"
          >
            <Lightbulb class="w-4 h-4 shrink-0 mt-0.5" :class="feedback.correct ? 'text-emerald-400' : 'text-amber-400'" />
            <div class="space-y-0.5">
              <div class="font-extrabold" :class="feedback.correct ? 'text-emerald-300' : 'text-amber-300'">
                {{ feedback.correct ? '本题速记解析' : '本题通俗解析（已自动收录至封印魔典）' }}
              </div>
              <div v-html="renderRichText(feedback.explanation)" />
            </div>
          </div>

          <!-- Matched Knowledge Point Card shown immediately on wrong answer -->
          <div
            v-if="!feedback.correct && feedback.kpCard"
            class="p-3 rounded-xl bg-sky-500/10 border border-sky-400/30 text-xs space-y-2"
          >
            <div class="flex flex-wrap items-center justify-between gap-2">
              <div class="font-bold text-sky-300 flex items-center gap-1.5">
                <BookOpen class="w-3.5 h-3.5" />
                <span>关联考点：{{ feedback.kpCard.title }}</span>
                <span v-if="feedback.kpCard.examTag" class="px-1.5 py-0.5 rounded bg-rose-500/20 text-rose-300 text-[10px]">{{ feedback.kpCard.examTag }}</span>
              </div>
              <button
                v-if="feedback.kpCard.id"
                class="px-2 py-0.5 rounded-lg border text-[11px] font-bold flex items-center gap-1 transition-all"
                :class="store.isCardFavorited(feedback.kpCard.id) ? 'bg-amber-500/20 border-amber-400 text-amber-300' : 'jc-btn-secondary'"
                @click="sfx.gem(); store.toggleFavoriteCard(feedback.kpCard.id, feedback.kpCard.unitId)"
              >
                <Star class="w-3 h-3" :class="store.isCardFavorited(feedback.kpCard.id) ? 'fill-amber-400 text-amber-400' : ''" />
                {{ store.isCardFavorited(feedback.kpCard.id) ? '已收藏考点' : '收藏考点' }}
              </button>
            </div>
            <div v-if="feedback.kpCard.plainExplain" class="text-sky-100/90 leading-relaxed">
              {{ feedback.kpCard.plainExplain }}
            </div>
            <div v-if="feedback.kpCard.trap" class="px-2.5 py-1.5 rounded-lg bg-rose-500/10 border border-rose-500/25 flex items-start gap-1.5">
              <AlertTriangle class="w-3.5 h-3.5 text-rose-400 shrink-0 mt-0.5" />
              <span v-html="renderRichText(feedback.kpCard.trap)" />
            </div>
          </div>

          <div class="flex justify-end pt-1">
            <button class="jc-btn-primary px-5 py-2 text-sm flex items-center gap-1" @click="nextQuestion">
              {{ qIdx >= questions.length - 1 ? '结算战利品 🏆' : '下一回合 (Enter)' }} <ChevronRight class="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>
      </Transition>
    </template>

    <!-- Zoom Image Modal -->
    <Teleport to="body">
      <Transition name="modal-fade">
        <div v-if="zoomImg" class="fixed inset-0 !m-0 z-[100] flex items-center justify-center bg-black/85 backdrop-blur-md p-6" @click="sfx.modalClose(); zoomImg = null">
          <img :src="zoomImg" class="jc-modal-body max-w-full max-h-[90vh] bg-white p-2 rounded-2xl shadow-2xl" />
          <button class="fixed top-5 right-5 p-2 rounded-full bg-white/15 border border-white/15 text-white hover:bg-white/25" @click.stop="sfx.modalClose(); zoomImg = null"><X class="w-5 h-5" /></button>
        </div>
      </Transition>
    </Teleport>

    <!-- Mini card hint modal -->
    <Teleport to="body">
      <Transition name="modal-fade">
        <div v-if="showMiniCard && bookUnitMeta" class="fixed inset-0 !m-0 z-[100] flex items-center justify-center bg-black/75 backdrop-blur-md p-4" @click.self="sfx.modalClose(); showMiniCard = false">
          <div class="jc-modal-body miuix-sheet max-w-2xl w-full max-h-[85vh] flex flex-col overflow-hidden">
          <div class="p-4 border-b flex justify-between items-center shrink-0" style="border-color: var(--border-color);">
            <h3 class="font-bold text-amber-400">语法圣典 · {{ bookUnitMeta.title }}</h3>
            <button @click="sfx.modalClose(); showMiniCard = false"><X class="w-4 h-4" /></button>
          </div>
          <div class="p-4 space-y-3 overflow-y-auto">
            <div v-for="(c, i) in bookUnitMeta.cards" :key="c.id || i" class="jc-card-subtle p-3.5 text-xs space-y-2">
              <div class="flex items-center justify-between gap-2">
                <div class="font-bold text-sm flex items-center gap-2">
                  <span>{{ c.title }}</span>
                  <span v-if="c.examTag" class="px-1.5 py-0.5 rounded bg-rose-500/15 text-rose-300 text-[10px]">{{ c.examTag }}</span>
                </div>
                <button
                  class="px-2 py-1 rounded-lg border text-[11px] font-bold flex items-center gap-1 shrink-0 transition-all"
                  :class="store.isCardFavorited(c.id) ? 'bg-amber-500/20 border-amber-400 text-amber-300' : 'jc-btn-secondary'"
                  @click="sfx.gem(); store.toggleFavoriteCard(c.id, bookUnitMeta!.id)"
                >
                  <Star class="w-3 h-3" :class="store.isCardFavorited(c.id) ? 'fill-amber-400 text-amber-400' : ''" />
                  {{ store.isCardFavorited(c.id) ? '已收藏' : '收藏' }}
                </button>
              </div>
              <div v-if="c.plainExplain" class="px-2.5 py-1.5 rounded-lg bg-sky-500/10 border border-sky-500/25 text-sky-200 leading-relaxed">
                💡 {{ c.plainExplain }}
              </div>
              <div v-for="(b, bi) in c.bullets" :key="bi" class="leading-relaxed">• <span v-html="renderRichText(b)"></span></div>
              <div class="px-2.5 py-1.5 rounded-lg bg-rose-500/10 border border-rose-500/25" v-html="renderRichText(c.trap)"></div>
            </div>
          </div>
        </div>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>
