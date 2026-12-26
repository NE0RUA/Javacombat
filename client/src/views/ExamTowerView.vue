<script setup lang="ts">
import { ref, computed, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Trophy, Clock, CheckCircle2, XCircle, ZoomIn, X } from 'lucide-vue-next'
import { useGameStore } from '../stores/gameStore'
import { TYPE_LABELS, type PaperSummary, type Question } from '../types'
import { sfx } from '../utils/sfx'

const store = useGameStore()
const route = useRoute()
const router = useRouter()

const papers = ref<PaperSummary[]>([])
const activePaper = ref<(PaperSummary & { questions: Question[] }) | null>(null)
const answers = ref<Record<string, any>>({})
const report = ref<any>(null)
const remainingSec = ref(0)
const zoomImg = ref<string | null>(null)
let timer: number | null = null

const examPapers = computed(() => papers.value.filter(p => p.kind === 'exam'))
const unitTests = computed(() => papers.value.filter(p => p.kind === 'unit_test'))

const formattedTime = computed(() => {
  const m = Math.floor(remainingSec.value / 60)
  const s = remainingSec.value % 60
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
})

async function loadList() {
  papers.value = await fetch('/api/papers').then(r => r.json())
}

async function openPaper(id: string) {
  if (timer) window.clearInterval(timer)
  report.value = null
  answers.value = {}
  activePaper.value = await fetch(`/api/papers/${id}`).then(r => r.json())
  remainingSec.value = (activePaper.value?.durationMinutes || 60) * 60
  timer = window.setInterval(() => {
    if (remainingSec.value > 0) remainingSec.value -= 1
  }, 1000)
}

async function submitExam() {
  if (!activePaper.value) return
  if (timer) { window.clearInterval(timer); timer = null }
  const totalSec = activePaper.value.durationMinutes * 60 - remainingSec.value
  const res = await fetch('/api/exams/submit', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ paperId: activePaper.value.id, answers: answers.value, durationSec: totalSec }),
  }).then(r => r.json())
  report.value = res
  if (res.reward) store.syncReward(res.reward)
  sfx.victory()
  await store.bootstrap()
  await loadList()
}

onMounted(async () => {
  await loadList()
  if (route.params.paperId) await openPaper(String(route.params.paperId))
})
watch(() => route.params.paperId, (id) => {
  if (id) openPaper(String(id))
  else {
    activePaper.value = null
    report.value = null
    if (timer) { window.clearInterval(timer); timer = null }
  }
})
onBeforeUnmount(() => { if (timer) window.clearInterval(timer) })
</script>

<template>
  <div class="space-y-5">
    <!-- Paper List -->
    <template v-if="!activePaper">
      <div class="jc-card p-5">
        <h1 class="text-xl font-black flex items-center gap-2">
          <Trophy class="w-5 h-5 text-amber-400" /> 终焉高塔 · 12 套全真模拟卷 & 9 份单元测试
        </h1>
        <p class="text-xs jc-muted mt-1">1:1 保留原卷题序与截图；交卷后自动批改，所有错题一键同步进入「封印魔典」。</p>
      </div>

      <section class="space-y-3">
        <h2 class="font-bold text-base">综合模拟真题卷（12 套）</h2>
        <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          <div v-for="p in examPapers" :key="p.id" class="jc-card p-4 flex flex-col justify-between hover:border-amber-400 transition-all">
            <div>
              <div class="flex items-center justify-between text-xs mb-1">
                <span class="font-bold text-amber-400">{{ p.source }}</span>
                <span v-if="p.hasImages" class="px-1.5 py-0.5 rounded bg-sky-500/20 text-sky-300 text-[10px]">含原卷截图</span>
              </div>
              <h3 class="font-bold text-sm">{{ p.title }}</h3>
              <div class="text-xs jc-muted mt-1">{{ p.questionCount }} 题 · 限时 {{ p.durationMinutes }} 分钟</div>
            </div>
            <div class="mt-4 flex items-center justify-between">
              <span v-if="p.bestAttempt" class="text-xs font-bold text-emerald-400">最高分：{{ p.bestAttempt.score }}%</span>
              <span v-else class="text-xs jc-muted">未挑战</span>
              <button class="jc-btn-primary px-4 py-1.5 text-xs" @click="sfx.click(); router.push(`/exams/${p.id}`)">开始模考</button>
            </div>
          </div>
        </div>
      </section>

      <section class="space-y-3">
        <h2 class="font-bold text-base">教材单元测试卷（9 份 · 共 135 题）</h2>
        <div class="grid grid-cols-1 md:grid-cols-3 gap-4">
          <div v-for="p in unitTests" :key="p.id" class="jc-card p-4 flex items-center justify-between gap-2 hover:border-emerald-400 transition-all">
            <div>
              <div class="font-bold text-sm">{{ p.title }}</div>
              <div class="text-xs jc-muted mt-0.5">{{ p.questionCount }} 题 · {{ p.durationMinutes }} 分钟 <span v-if="p.bestAttempt" class="text-emerald-400 ml-1">({{ p.bestAttempt.score }}%)</span></div>
            </div>
            <button class="jc-btn-secondary px-3 py-1.5 text-xs font-bold" @click="sfx.click(); router.push(`/exams/${p.id}`)">刷卷</button>
          </div>
        </div>
      </section>
    </template>

    <!-- Active Exam Mode -->
    <template v-else>
      <div class="sticky top-16 z-30 jc-card p-3.5 flex flex-wrap items-center justify-between gap-3">
        <div class="flex items-center gap-3">
          <button class="jc-btn-secondary px-3 py-1.5 text-xs" @click="sfx.click(); router.push('/exams')">← 退出考场</button>
          <h2 class="font-extrabold text-sm">{{ activePaper.title }}</h2>
        </div>
        <div class="flex items-center gap-3">
          <div class="px-3 py-1 rounded-lg bg-slate-900/70 border border-slate-700 font-mono text-sm flex items-center gap-1.5" :class="remainingSec < 300 ? 'text-rose-400' : 'text-amber-400'">
            <Clock class="w-4 h-4" /> {{ formattedTime }}
          </div>
          <button v-if="!report" class="jc-btn-primary px-5 py-1.5 text-sm" @click="submitExam">交卷自动批改</button>
        </div>
      </div>

      <!-- Score Report -->
      <div v-if="report" class="jc-card p-5 space-y-4 animate-pop">
        <div class="flex flex-wrap items-center justify-between gap-3">
          <div>
            <div class="text-xs text-amber-400 font-bold">批改完成！错题已自动导入「封印魔典」</div>
            <h3 class="text-2xl font-black mt-0.5">得分：{{ report.score }}%（对 {{ report.correctCount }} / {{ report.totalQuestions }} 题）</h3>
          </div>
          <div class="flex gap-2">
            <button class="jc-btn-secondary px-4 py-2 text-xs" @click="router.push('/grimoire')">去错题本复习</button>
            <button class="jc-btn-primary px-4 py-2 text-xs" @click="router.push('/exams')">返回高塔</button>
          </div>
        </div>
        <div class="space-y-2 max-h-96 overflow-y-auto">
          <div
            v-for="(d, idx) in report.details"
            :key="d.id"
            class="p-3 rounded-xl border text-xs flex items-start gap-2.5"
            :class="d.correct ? 'bg-emerald-500/10 border-emerald-500/30' : 'bg-rose-500/10 border-rose-500/30'"
          >
            <CheckCircle2 v-if="d.correct" class="w-4 h-4 text-emerald-400 shrink-0 mt-0.5" />
            <XCircle v-else class="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
            <div class="flex-1">
              <div class="font-bold">#{{ idx + 1 }} [{{ TYPE_LABELS[d.type as keyof typeof TYPE_LABELS] }}] {{ d.stem.slice(0, 80) }}</div>
              <div v-if="!d.correct" class="mt-1 opacity-90">
                你的作答：<span class="text-rose-300 font-mono">{{ String(d.userAnswer ?? '未作答') }}</span> ·
                正确答案：<span class="text-emerald-300 font-mono">{{ String(d.expected) }}</span>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- Questions -->
      <div v-else class="space-y-4">
        <div v-for="(q, qi) in activePaper.questions" :key="q.id" class="jc-card p-4 space-y-3">
          <div class="flex items-start justify-between gap-2">
            <div class="text-sm font-medium whitespace-pre-line"><strong class="text-amber-400 mr-1.5">{{ qi + 1 }}.</strong>{{ q.stem }}</div>
            <span class="px-2 py-0.5 rounded bg-slate-500/20 text-[10px] font-bold shrink-0">{{ TYPE_LABELS[q.type] }}</span>
          </div>

          <div v-if="q.images?.length" class="flex flex-wrap gap-2">
            <button v-for="img in q.images" :key="img" class="relative rounded-lg border border-slate-600 bg-white p-1" @click="zoomImg = img">
              <img :src="img" class="max-h-56 object-contain" />
              <ZoomIn class="w-3.5 h-3.5 text-slate-900 absolute bottom-1 right-1" />
            </button>
          </div>

          <div v-if="q.type === 'mcq' || q.type === 'bug_hunt'" class="grid grid-cols-1 md:grid-cols-2 gap-2 text-xs">
            <button
              v-for="opt in q.options"
              :key="opt.key"
              class="text-left p-2.5 rounded-lg border transition-all"
              :class="answers[q.id] === opt.key ? 'border-amber-400 bg-amber-500/20 font-bold' : 'jc-card-subtle hover:border-amber-400/50'"
              @click="answers[q.id] = opt.key; sfx.click()"
            >
              <strong>{{ opt.key }}.</strong> {{ opt.text }}
            </button>
          </div>

          <div v-else-if="q.type === 'tf'" class="flex gap-3 text-xs">
            <button class="px-4 py-2 rounded-lg border" :class="answers[q.id] === true ? 'border-emerald-400 bg-emerald-500/20 font-bold' : 'jc-card-subtle'" @click="answers[q.id] = true">√ 正确</button>
            <button class="px-4 py-2 rounded-lg border" :class="answers[q.id] === false ? 'border-rose-400 bg-rose-500/20 font-bold' : 'jc-card-subtle'" @click="answers[q.id] = false">× 错误</button>
          </div>

          <div v-else-if="q.type === 'fill' || q.type === 'code_trace'">
            <input v-model="answers[q.id]" class="w-full max-w-md px-3 py-2 rounded-lg jc-card-subtle font-mono text-xs focus:outline-none focus:border-amber-400" placeholder="填写答案..." />
          </div>

          <div v-else-if="q.type === 'short_answer'">
            <textarea v-model="answers[q.id]" rows="2" class="w-full px-3 py-2 rounded-lg jc-card-subtle text-xs focus:outline-none focus:border-amber-400" placeholder="写出核心关键词即可自动得分..." />
          </div>

          <div v-else-if="q.type === 'coding'" class="flex items-center gap-3 text-xs">
            <button class="jc-btn-secondary px-3 py-1.5" @click="router.push('/forge/exam-lab-' + q.id)">打开代码锻造坊练习</button>
            <label class="flex items-center gap-1.5 cursor-pointer">
              <input type="checkbox" :checked="answers[q.id] === 'done'" @change="answers[q.id] = ($event.target as HTMLInputElement).checked ? 'done' : ''" />
              已独立完成此编程题
            </label>
          </div>
        </div>
      </div>
    </template>

    <Teleport to="body">
      <Transition name="modal-fade">
        <div v-if="zoomImg" class="fixed inset-0 !m-0 z-[100] flex items-center justify-center bg-black/85 backdrop-blur-md p-6" @click="zoomImg = null">
          <img :src="zoomImg" class="jc-modal-body max-w-full max-h-[90vh] bg-white p-2 rounded-2xl shadow-2xl" />
          <button class="fixed top-5 right-5 p-2 rounded-full bg-white/15 border border-white/15 text-white hover:bg-white/25" @click="zoomImg = null"><X class="w-5 h-5" /></button>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>
