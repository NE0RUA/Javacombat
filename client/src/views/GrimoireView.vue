<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import {
  BookOpen, Swords, Flame, AlertTriangle, Trash2, Star,
  ChevronDown, ChevronUp, Lightbulb, Code2, Target, X, ZoomIn,
} from 'lucide-vue-next'
import { TYPE_LABELS, type Question, type FavoriteCardItem, type WrongKpItem } from '../types'
import { useGameStore } from '../stores/gameStore'
import { renderRichText } from '../utils/richText'
import { sfx } from '../utils/sfx'

const store = useGameStore()
const router = useRouter()

const due = ref<Question[]>([])
const radar = ref<any>(null)
const favorites = ref<FavoriteCardItem[]>([])
const wrongKps = ref<WrongKpItem[]>([])
const totalWrongEvents = ref(0)
const loading = ref(true)
const clearing = ref(false)
const showClearConfirm = ref(false)
const expandedKps = ref<Set<string>>(new Set())
const expandedDueIds = ref<Set<string>>(new Set())
const zoomImg = ref<string | null>(null)

const PITFALLS = [
  'javac.exe 是编译器，java.exe 是解释执行器；编译生成 .class 字节码，运行不加 .class 后缀。',
  '一个 .java 源文件可以有多个类，但至多有一个 public class 且须与文件名同名。',
  '小数 3.14 默认 double（加 f/F 才是 float）；char 固定 2 字节且用单引号 \'a\'。',
  'int[] a, b[]; 表示 a 是一维数组、b 是二维数组；数组用 .length 属性，String 用 .length() 方法，ArrayList 用 .size() 方法。',
  '构造方法无返回类型（连 void 也不能写）；手写有参构造后，默认无参构造消失。',
  'final 类不能继承、final 方法不能重写、final 变量值不可改；abstract 方法不能用 final/private/static 修饰。',
  'String 不可变，== 比地址，equals() 比内容；StringBuffer/Builder 可变。',
  'new JTextField(8) 中 8 表示列宽；BorderLayout 分东南西北中五区；FlowLayout 是流式布局。',
]

async function fetchAll() {
  loading.value = true
  const [d, r, fav, wkp] = await Promise.all([
    fetch('/api/grimoire/due').then(x => x.json()),
    fetch('/api/stats/radar').then(x => x.json()),
    fetch('/api/favorites/cards').then(x => x.json()),
    fetch('/api/grimoire/wrong-kps').then(x => x.json()),
  ])
  due.value = d
  radar.value = r
  favorites.value = fav.items || []
  wrongKps.value = wkp.items || []
  totalWrongEvents.value = wkp.totalWrongEvents || 0
  loading.value = false
}

onMounted(fetchAll)

async function confirmClearGrimoire() {
  if (clearing.value) return
  clearing.value = true
  try {
    const res = await fetch('/api/grimoire/clear', { method: 'POST' }).then(r => r.json())
    if (res.ok) {
      sfx.clear()
      showClearConfirm.value = false
      store.showToast('封印魔典已清空！', 'ok')
      await Promise.all([fetchAll(), store.bootstrap()])
    }
  } finally {
    clearing.value = false
  }
}

async function toggleFav(cardId: string, unitId: number) {
  sfx.gem()
  await store.toggleFavoriteCard(cardId, unitId)
  const fav = await fetch('/api/favorites/cards').then(x => x.json())
  favorites.value = fav.items || []
}

function toggleDueExpand(qid: string) {
  sfx.click()
  const copy = new Set(expandedDueIds.value)
  if (copy.has(qid)) copy.delete(qid)
  else copy.add(qid)
  expandedDueIds.value = copy
}

function formatAnswer(ans: any, options?: { key: string; text: string }[]): string {
  if (typeof ans === 'boolean') return ans ? '正确 (√)' : '错误 (×)'
  if (options?.length) {
    const m = options.find(o => o.key.toUpperCase() === String(ans || '').toUpperCase())
    if (m) return `${m.key} · ${m.text}`
  }
  return String(ans ?? '')
}

function isCorrectOption(optKey: string, ans: any): boolean {
  return String(optKey || '').trim().toUpperCase() === String(ans ?? '').trim().toUpperCase()
}

function toggleKpExpand(kpId: string) {
  sfx.click()
  const copy = new Set(expandedKps.value)
  if (copy.has(kpId)) copy.delete(kpId)
  else copy.add(kpId)
  expandedKps.value = copy
}

function rankBadgeClass(idx: number) {
  if (idx === 0) return 'bg-rose-500 text-white shadow-[0_0_12px_rgba(244,63,94,0.4)]'
  if (idx === 1) return 'bg-orange-500 text-slate-950'
  if (idx === 2) return 'bg-amber-400 text-slate-950'
  return 'bg-slate-600/40 text-slate-200'
}

function cellColor(val: number | null) {
  if (val === null) return 'bg-slate-800/30 jc-muted'
  if (val >= 80) return 'bg-emerald-500/30 text-emerald-300'
  if (val >= 40) return 'bg-amber-500/25 text-amber-300'
  if (val > 0) return 'bg-rose-500/25 text-rose-300'
  return 'bg-slate-500/15 jc-muted'
}
</script>

<template>
  <div class="space-y-6">
    <!-- Top Header -->
    <div class="jc-card p-5 flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-xl font-black flex items-center gap-2">
          <BookOpen class="w-5 h-5 text-amber-400" /> 封印魔典 · FSRS 智能错题与备考雷达
        </h1>
        <p class="text-xs jc-muted mt-1">答错、用提示卡或自评“模糊”的题目会自动封入此处，按记忆曲线优先追击。</p>
      </div>
      <div class="flex flex-wrap items-center gap-2.5">
        <button
          class="jc-btn-secondary px-4 py-2.5 text-sm flex items-center gap-1.5 border-rose-500/40 text-rose-300 hover:bg-rose-500/15 disabled:opacity-40"
          :disabled="!due.length && !wrongKps.length"
          @click="sfx.modalOpen(); showClearConfirm = true"
        >
          <Trash2 class="w-4 h-4" /> 一键清空
        </button>
        <button
          class="jc-btn-primary px-5 py-2.5 text-sm flex items-center gap-2 disabled:opacity-40"
          :disabled="!due.length"
          @click="router.push('/battle/due')"
        >
          <Swords class="w-4 h-4" /> 开启错题突击战 ({{ due.length }} 题)
        </button>
      </div>
    </div>

    <!-- 9x7 Readiness Heatmap -->
    <section v-if="radar" class="jc-card p-5 space-y-3 overflow-x-auto">
      <div class="flex items-center justify-between">
        <h2 class="font-bold text-base flex items-center gap-2">
          <Flame class="w-4 h-4 text-emerald-400" /> 9 大必考单元 × 7 大题型 掌握度热力矩阵
        </h2>
        <span class="text-sm font-black text-emerald-400">总备考准备度：{{ radar.overallReadiness }}%</span>
      </div>
      <table class="w-full text-xs text-center border-separate border-spacing-1">
        <thead>
          <tr class="jc-muted">
            <th class="text-left p-1.5">单元</th>
            <th v-for="tp in radar.types" :key="tp.type" class="p-1.5">{{ TYPE_LABELS[tp.type as keyof typeof TYPE_LABELS] }}</th>
            <th class="p-1.5 text-amber-400">均分</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="u in radar.units" :key="u.unitId">
            <td class="text-left font-bold p-1.5 whitespace-nowrap">单元 {{ u.unitId }}</td>
            <td
              v-for="tp in radar.types"
              :key="tp.type"
              class="rounded-lg p-2 font-mono text-[11px]"
              :class="cellColor(radar.matrix[u.unitId][tp.type].mastery)"
            >
              <template v-if="radar.matrix[u.unitId][tp.type].total > 0">
                {{ radar.matrix[u.unitId][tp.type].mastery }}%
                <span class="opacity-60 text-[9px] block">{{ radar.matrix[u.unitId][tp.type].total }}题</span>
              </template>
              <span v-else class="opacity-30">-</span>
            </td>
            <td class="font-black text-amber-400 p-1.5">{{ u.mastery }}%</td>
          </tr>
        </tbody>
      </table>
    </section>

    <!-- Due Review Queue -->
    <section class="jc-card p-5 space-y-3">
      <h2 class="font-bold text-base">待净化破绽列表（{{ due.length }}）</h2>
      <div v-if="loading" class="text-xs jc-muted">加载中...</div>
      <div v-else-if="!due.length" class="text-sm jc-muted py-6 text-center">太棒了！目前没有待复习错题，去挑战更多圣殿或模考卷吧！</div>
      <div v-else class="space-y-2 max-h-[30rem] overflow-y-auto pr-1">
        <div v-for="q in due" :key="q.id" class="jc-card-subtle p-3 space-y-2 text-xs">
          <button class="w-full flex items-center justify-between gap-3 text-left" @click="toggleDueExpand(q.id)">
            <div class="min-w-0 flex-1">
              <span class="px-1.5 py-0.5 rounded bg-rose-500/20 text-rose-300 font-bold mr-2">{{ TYPE_LABELS[q.type] }}</span>
              <span class="jc-muted mr-2">单元 {{ q.unitId }}</span>
              <span>{{ expandedDueIds.has(q.id) ? q.stem : (q.stem.slice(0, 80) + (q.stem.length > 80 ? '…' : '')) }}</span>
            </div>
            <div class="flex items-center gap-2 shrink-0">
              <span class="text-amber-400 font-mono">错 {{ q.progress?.wrong_count || 0 }} 次</span>
              <span class="text-sky-400 text-[11px] flex items-center gap-0.5">
                <ChevronUp v-if="expandedDueIds.has(q.id)" class="w-3.5 h-3.5" />
                <ChevronDown v-else class="w-3.5 h-3.5" />
                {{ expandedDueIds.has(q.id) ? '收起' : '看解析' }}
              </span>
            </div>
          </button>
          <div v-if="expandedDueIds.has(q.id)" class="pt-2 border-t border-white/10 space-y-2">
            <div v-if="q.images?.length" class="flex flex-wrap gap-2">
              <div
                v-for="img in q.images"
                :key="img"
                class="relative inline-block rounded-lg overflow-hidden border border-slate-600 bg-white p-1 cursor-zoom-in"
                @click="zoomImg = img"
              >
                <img :src="img" class="max-h-40 object-contain" alt="原卷代码截图" />
                <span class="absolute bottom-1 right-1 px-1.5 py-0.5 rounded bg-black/70 text-white text-[10px] flex items-center gap-0.5">
                  <ZoomIn class="w-3 h-3" /> 放大
                </span>
              </div>
            </div>
            <div v-if="q.options?.length" class="grid grid-cols-1 md:grid-cols-2 gap-1.5">
              <div
                v-for="opt in q.options"
                :key="opt.key"
                class="flex items-start gap-2 px-2.5 py-2 rounded-lg border text-xs leading-relaxed"
                :class="isCorrectOption(opt.key, q.answer)
                  ? 'border-emerald-400/70 bg-emerald-500/15 text-emerald-100 font-semibold'
                  : 'border-slate-700/70 bg-slate-900/40 jc-muted'"
              >
                <span
                  class="w-5 h-5 rounded flex items-center justify-center font-bold text-[11px] shrink-0"
                  :class="isCorrectOption(opt.key, q.answer)
                    ? 'bg-emerald-500 text-slate-950'
                    : 'bg-slate-800 border border-slate-600 text-slate-300'"
                >{{ opt.key }}</span>
                <span class="flex-1">{{ opt.text }}</span>
                <span v-if="isCorrectOption(opt.key, q.answer)" class="px-1.5 py-0.5 rounded bg-emerald-500/25 text-emerald-300 text-[10px] font-bold shrink-0">✓ 正确</span>
              </div>
            </div>
            <div class="flex flex-wrap items-center gap-2">
              <span class="px-2 py-0.5 rounded bg-emerald-500/20 text-emerald-300 font-bold">正确答案：{{ formatAnswer(q.answer, q.options) }}</span>
              <span v-if="q.kpTitle" class="px-2 py-0.5 rounded bg-sky-500/15 text-sky-300">考点：{{ q.kpTitle }}</span>
            </div>
            <div class="p-2.5 rounded-lg bg-amber-500/10 border border-amber-400/25 flex items-start gap-2 leading-relaxed">
              <Lightbulb class="w-3.5 h-3.5 text-amber-400 shrink-0 mt-0.5" />
              <div>
                <strong class="text-amber-300">本题解析：</strong>
                <span v-html="renderRichText(q.explanation)" />
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- Pitfall Cheat Sheet -->
    <section class="jc-card p-5 space-y-3">
      <h2 class="font-bold text-base flex items-center gap-2 text-rose-400">
        <AlertTriangle class="w-4 h-4" /> 考前 1 分钟高频易错速查清单
      </h2>
      <div class="grid grid-cols-1 md:grid-cols-2 gap-2.5 text-xs leading-relaxed">
        <div v-for="(pf, i) in PITFALLS" :key="i" class="jc-card-subtle p-3 flex gap-2">
          <span class="text-amber-400 font-black">{{ i + 1 }}.</span>
          <span>{{ pf }}</span>
        </div>
      </div>
    </section>

    <!-- Favorited Micro-Lesson Cards -->
    <section class="jc-card p-5 space-y-3">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <h2 class="font-bold text-base flex items-center gap-2 text-amber-400">
          <Star class="w-4 h-4 fill-amber-400" /> 收藏的易混知识点（{{ favorites.length }}）
        </h2>
        <span class="text-[11px] jc-muted">在任意单元「微课」或「语法圣典」中点击 ⭐ 收藏即可汇总到这里</span>
      </div>
      <div v-if="!favorites.length" class="jc-card-subtle p-6 text-center text-xs jc-muted">
        还没有收藏知识点哦！看到不好记或容易混淆的微课卡片，点一下右上角「⭐ 收藏」按钮就能收进来随时复习。
      </div>
      <div v-else class="grid grid-cols-1 lg:grid-cols-2 gap-3">
        <div v-for="item in favorites" :key="item.cardId" class="jc-card-subtle p-4 space-y-2.5 text-xs">
          <div class="flex items-start justify-between gap-2">
            <div class="space-y-1">
              <div class="flex flex-wrap items-center gap-1.5">
                <span class="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-500/20">{{ item.unitTitle.split('·')[0].trim() }}</span>
                <span v-if="item.card.examTag" class="px-2 py-0.5 rounded-full text-[10px] font-bold bg-rose-500/15 text-rose-300">{{ item.card.examTag }}</span>
              </div>
              <div class="font-extrabold text-sm">{{ item.card.title }}</div>
            </div>
            <div class="flex items-center gap-1.5 shrink-0">
              <button class="jc-btn-secondary px-2 py-1 text-[11px]" @click="router.push(`/battle/${item.unitId}`)">去刷单元</button>
              <button
                class="px-2 py-1 rounded-lg border border-amber-400/50 bg-amber-500/15 text-amber-300 text-[11px] font-bold hover:bg-rose-500/15 hover:border-rose-400 hover:text-rose-300 transition-colors"
                @click="toggleFav(item.cardId, item.unitId)"
              >取消收藏</button>
            </div>
          </div>
          <div v-if="item.card.plainExplain" class="p-2.5 rounded-lg bg-sky-500/10 border border-sky-500/25 flex items-start gap-2 leading-relaxed">
            <Lightbulb class="w-3.5 h-3.5 text-sky-400 shrink-0 mt-0.5" />
            <span>{{ item.card.plainExplain }}</span>
          </div>
          <ul class="space-y-1 leading-relaxed">
            <li v-for="(b, bi) in item.card.bullets" :key="bi" class="flex items-start gap-1.5">
              <span class="text-amber-400 shrink-0">▸</span>
              <span v-html="renderRichText(b)"></span>
            </li>
          </ul>
          <div class="p-2 rounded-lg bg-rose-500/10 border border-rose-500/25 flex items-start gap-1.5">
            <AlertTriangle class="w-3.5 h-3.5 text-rose-400 shrink-0 mt-0.5" />
            <span v-html="renderRichText(item.card.trap)"></span>
          </div>
        </div>
      </div>
    </section>

    <!-- Wrong Knowledge Points (Sorted DESC by wrong count, 4-color highlights) -->
    <section class="jc-card p-5 space-y-4">
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 class="font-bold text-lg flex items-center gap-2 text-rose-400">
            <Target class="w-5 h-5" /> 错题知识点
            <span v-if="wrongKps.length" class="text-xs font-bold px-2.5 py-0.5 rounded-full bg-rose-500/20 text-rose-300 border border-rose-500/35">
              累计出错 {{ totalWrongEvents }} 次 · 覆盖 {{ wrongKps.length }} 个考点
            </span>
          </h2>
          <p class="text-xs jc-muted mt-1">自动汇总你所有错题背后的核心知识点，按<strong>错误次数从高到低</strong>排序，帮你精准攻克最薄弱考点。</p>
        </div>
        <div class="flex flex-wrap items-center gap-1.5 text-[11px]">
          <span class="jc-hl-amber">必考重点</span>
          <span class="jc-hl-code">语法/代码</span>
          <span class="jc-hl-emerald">正确规则</span>
          <span class="jc-hl-rose">易错陷阱</span>
        </div>
      </div>

      <div v-if="loading" class="text-xs jc-muted py-4 text-center">正在分析你的错题知识点...</div>
      <div v-else-if="!wrongKps.length" class="jc-card-subtle p-8 text-center space-y-2">
        <div class="text-3xl">🎉</div>
        <div class="text-sm font-bold">目前还没有错题知识点！</div>
        <p class="text-xs jc-muted">去圣殿刷题或到「模考高塔」做一套真题，这里会自动把你的错题按知识点汇总并标红排序。</p>
      </div>

      <div v-else class="space-y-4">
        <div
          v-for="(kp, idx) in wrongKps"
          :key="kp.kpId"
          class="jc-card-subtle p-4 space-y-3 border-l-4"
          :style="{ borderLeftColor: idx === 0 ? '#f43f5e' : (idx === 1 ? '#f97316' : (idx === 2 ? '#f59e0b' : kp.badgeColor)) }"
        >
          <!-- Card Top Row -->
          <div class="flex flex-wrap items-start justify-between gap-3">
            <div class="space-y-1 min-w-0">
              <div class="flex flex-wrap items-center gap-2">
                <span class="px-2 py-0.5 rounded-md text-[11px] font-black" :class="rankBadgeClass(idx)">TOP {{ idx + 1 }}</span>
                <span class="px-2 py-0.5 rounded-full text-[10px] font-bold bg-slate-500/20">{{ kp.unitTitle }}</span>
                <span v-if="kp.card.examTag" class="px-2 py-0.5 rounded-full text-[10px] font-bold bg-amber-500/15 text-amber-300 border border-amber-500/30">{{ kp.card.examTag }}</span>
                <span class="px-2 py-0.5 rounded-full text-[11px] font-black bg-rose-500/20 text-rose-300 border border-rose-500/40">
                  累计错 {{ kp.totalWrongCount }} 次 · {{ kp.wrongQuestionCount }} 道错题
                </span>
              </div>
              <h3 class="text-base font-extrabold">{{ kp.card.title }}</h3>
            </div>

            <div class="flex items-center gap-2 shrink-0">
              <button
                class="px-3 py-1.5 rounded-lg border text-xs font-bold flex items-center gap-1 transition-all"
                :class="store.isCardFavorited(kp.card.id)
                  ? 'bg-amber-500/20 border-amber-400 text-amber-300'
                  : 'jc-btn-secondary hover:border-amber-400'"
                @click="toggleFav(kp.card.id, kp.unitId)"
              >
                <Star class="w-3.5 h-3.5" :class="store.isCardFavorited(kp.card.id) ? 'fill-amber-400 text-amber-400' : ''" />
                {{ store.isCardFavorited(kp.card.id) ? '已收藏' : '收藏' }}
              </button>
              <button class="jc-btn-primary px-3 py-1.5 text-xs" @click="router.push(`/battle/${kp.unitId}`)">专项刷本单元</button>
            </div>
          </div>

          <!-- Plain Explanation -->
          <div v-if="kp.card.plainExplain" class="p-3 rounded-xl bg-sky-500/10 border border-sky-500/25 flex items-start gap-2 text-xs leading-relaxed">
            <Lightbulb class="w-4 h-4 text-sky-400 shrink-0 mt-0.5" />
            <div><strong class="text-sky-400">易懂解释：</strong>{{ kp.card.plainExplain }}</div>
          </div>

          <!-- Color-highlighted bullets -->
          <ul class="space-y-1.5 text-xs leading-relaxed">
            <li v-for="(b, bi) in kp.card.bullets" :key="bi" class="flex items-start gap-2">
              <span class="text-amber-400 shrink-0 mt-0.5">▸</span>
              <span v-html="renderRichText(b)"></span>
            </li>
          </ul>

          <!-- Code example -->
          <div v-if="kp.card.codeExample" class="rounded-xl border border-emerald-500/30 bg-slate-950/90 p-3 overflow-x-auto">
            <div class="text-[10px] font-bold text-emerald-400 mb-1 flex items-center gap-1">
              <Code2 class="w-3 h-3" /> 正确代码对照
            </div>
            <pre class="text-xs font-mono text-slate-200 leading-relaxed m-0"><code>{{ kp.card.codeExample }}</code></pre>
          </div>

          <!-- Trap -->
          <div class="p-2.5 rounded-xl bg-rose-500/10 border border-rose-500/30 text-xs flex items-start gap-2">
            <AlertTriangle class="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
            <span v-html="renderRichText(kp.card.trap)"></span>
          </div>

          <!-- Expandable related wrong questions -->
          <div>
            <button
              class="text-xs font-bold text-sky-400 hover:text-sky-300 flex items-center gap-1"
              @click="toggleKpExpand(kp.kpId)"
            >
              <ChevronUp v-if="expandedKps.has(kp.kpId)" class="w-3.5 h-3.5" />
              <ChevronDown v-else class="w-3.5 h-3.5" />
              {{ expandedKps.has(kp.kpId) ? '收起涉及的错题' : `展开涉及的 ${kp.wrongQuestionCount} 道错题` }}
            </button>
            <div v-if="expandedKps.has(kp.kpId)" class="mt-2 space-y-2">
              <div v-for="q in kp.questions" :key="q.id" class="p-3 rounded-xl bg-slate-900/60 border border-slate-700/70 space-y-2 text-xs">
                <div class="flex items-start justify-between gap-3">
                  <div class="min-w-0 flex-1 leading-relaxed">
                    <span class="px-1.5 py-0.5 rounded bg-rose-500/20 text-rose-300 font-bold mr-2">{{ TYPE_LABELS[q.type] }}</span>
                    <span class="whitespace-pre-line">{{ q.stem }}</span>
                  </div>
                  <span class="text-rose-400 font-mono font-bold shrink-0">错 {{ q.wrongCount }} 次</span>
                </div>
                <div v-if="q.images?.length" class="flex flex-wrap gap-2">
                  <div
                    v-for="img in q.images"
                    :key="img"
                    class="relative inline-block rounded-lg overflow-hidden border border-slate-600 bg-white p-1 cursor-zoom-in"
                    @click="zoomImg = img"
                  >
                    <img :src="img" class="max-h-40 object-contain" alt="原卷代码截图" />
                    <span class="absolute bottom-1 right-1 px-1.5 py-0.5 rounded bg-black/70 text-white text-[10px] flex items-center gap-0.5">
                      <ZoomIn class="w-3 h-3" /> 放大
                    </span>
                  </div>
                </div>
                <div v-if="q.options?.length" class="grid grid-cols-1 md:grid-cols-2 gap-1.5">
                  <div
                    v-for="opt in q.options"
                    :key="opt.key"
                    class="flex items-start gap-2 px-2.5 py-2 rounded-lg border text-xs leading-relaxed"
                    :class="isCorrectOption(opt.key, q.answer)
                      ? 'border-emerald-400/70 bg-emerald-500/15 text-emerald-100 font-semibold'
                      : 'border-slate-700/70 bg-slate-900/40 jc-muted'"
                  >
                    <span
                      class="w-5 h-5 rounded flex items-center justify-center font-bold text-[11px] shrink-0"
                      :class="isCorrectOption(opt.key, q.answer)
                        ? 'bg-emerald-500 text-slate-950'
                        : 'bg-slate-800 border border-slate-600 text-slate-300'"
                    >{{ opt.key }}</span>
                    <span class="flex-1">{{ opt.text }}</span>
                    <span v-if="isCorrectOption(opt.key, q.answer)" class="px-1.5 py-0.5 rounded bg-emerald-500/25 text-emerald-300 text-[10px] font-bold shrink-0">✓ 正确</span>
                  </div>
                </div>
                <div class="flex flex-wrap items-center gap-2">
                  <span class="px-2 py-0.5 rounded bg-emerald-500/20 text-emerald-300 font-bold">
                    正确答案：{{ formatAnswer(q.answer, q.options) }}
                  </span>
                </div>
                <div class="p-2.5 rounded-lg bg-amber-500/10 border border-amber-400/25 flex items-start gap-2 leading-relaxed">
                  <Lightbulb class="w-3.5 h-3.5 text-amber-400 shrink-0 mt-0.5" />
                  <div>
                    <strong class="text-amber-300">本题解析：</strong>
                    <span v-html="renderRichText(q.explanation)" />
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- Clear Confirmation Modal -->
    <Teleport to="body">
      <Transition name="modal-fade">
        <div v-if="showClearConfirm" class="fixed inset-0 !m-0 z-[100] flex items-center justify-center bg-black/75 backdrop-blur-md p-4" @click.self="sfx.modalClose(); showClearConfirm = false">
          <div class="jc-modal-body miuix-sheet max-w-md w-full p-6 space-y-4 border-rose-500/35">
            <div class="flex items-start justify-between gap-3">
              <div class="flex items-center gap-2.5 text-rose-400">
                <div class="w-10 h-10 rounded-xl bg-rose-500/15 border border-rose-500/40 flex items-center justify-center">
                  <Trash2 class="w-5 h-5" />
                </div>
                <div>
                  <h3 class="font-extrabold text-base">确认一键清空封印魔典？</h3>
                  <p class="text-[11px] jc-muted">此操作不可撤销，请先确认范围</p>
                </div>
              </div>
              <button class="jc-muted hover:text-rose-400" @click="sfx.modalClose(); showClearConfirm = false"><X class="w-5 h-5" /></button>
            </div>

            <div class="text-xs leading-relaxed space-y-2">
              <div class="p-3 rounded-xl bg-rose-500/10 border border-rose-500/30">
                <strong class="text-rose-300">将会清空：</strong>
                <span>{{ due.length }} 道待复习错题，以及 {{ wrongKps.length }} 个「错题知识点」的错误次数统计。</span>
              </div>
              <div class="p-3 rounded-xl bg-emerald-500/10 border border-emerald-500/30">
                <strong class="text-emerald-300">将会保留：</strong>
                <span>你的英雄等级与 XP、2D 战场与代码锻造进度、以及已收藏的 {{ favorites.length }} 个易混知识点。</span>
              </div>
            </div>

            <div class="flex justify-end gap-2 pt-1">
              <button class="jc-btn-secondary px-4 py-2 text-xs font-bold" :disabled="clearing" @click="sfx.modalClose(); showClearConfirm = false">取消</button>
              <button
                class="px-5 py-2 rounded-xl text-xs font-bold bg-rose-500 hover:bg-rose-400 text-white transition-colors disabled:opacity-50"
                :disabled="clearing"
                @click="confirmClearGrimoire"
              >{{ clearing ? '清空中...' : '确认清空' }}</button>
            </div>
          </div>
        </div>
      </Transition>
    </Teleport>
    <!-- Zoom Image Modal -->
    <Teleport to="body">
      <Transition name="modal-fade">
        <div v-if="zoomImg" class="fixed inset-0 !m-0 z-[100] flex items-center justify-center bg-black/85 backdrop-blur-md p-6" @click="sfx.modalClose(); zoomImg = null">
          <img :src="zoomImg" class="jc-modal-body max-w-full max-h-[90vh] bg-white p-2 rounded-2xl shadow-2xl" />
          <button class="fixed top-5 right-5 p-2 rounded-full bg-white/15 border border-white/15 text-white hover:bg-white/25" @click.stop="sfx.modalClose(); zoomImg = null"><X class="w-5 h-5" /></button>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>
