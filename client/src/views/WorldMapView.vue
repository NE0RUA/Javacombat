<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { BookOpen, Swords, Code2, Sparkles, Trophy, Flame, Rocket, ChevronRight } from 'lucide-vue-next'
import { useGameStore } from '../stores/gameStore'
import type { CurriculumUnit } from '../types'
import MicroBriefing from '../components/MicroBriefing.vue'
import { sfx } from '../utils/sfx'
import { heroAvatarUrl, ARENA_BANNER_URL } from '../utils/avatars'

const store = useGameStore()
const router = useRouter()
const briefingUnit = ref<CurriculumUnit | null>(null)
const showOnboarding = ref(false)

onMounted(async () => {
  await store.fetchCurriculum()
  if (store.loaded && !store.profile.onboarded) {
    showOnboarding.value = true
  }
})

function dismissOnboarding(target: 'map' | 'tutorial' | 'arena' = 'map') {
  sfx.gem()
  store.updateProfile({ onboarded: 1 })
  showOnboarding.value = false
  if (target === 'tutorial') router.push('/tutorial')
  else if (target === 'arena') router.push('/arena/arena-1-1')
}

function openBriefing(u: CurriculumUnit) {
  sfx.click()
  briefingUnit.value = u
}
</script>

<template>
  <div class="space-y-6">
    <!-- Hero Status Banner -->
    <section
      class="relative overflow-hidden rounded-[28px] border border-white/[0.10] p-6 sm:p-7 shadow-[inset_0_1px_0_rgba(255,255,255,0.14),0_26px_64px_-24px_rgba(0,0,0,0.78)]"
      style="background: radial-gradient(60% 100% at 15% 0%, rgba(10,132,255,0.16), transparent 62%), radial-gradient(50% 90% at 88% 12%, rgba(94,92,230,0.18), transparent 60%), linear-gradient(135deg, rgba(16,19,31,0.96) 0%, rgba(13,15,24,0.95) 58%, rgba(24,18,34,0.94) 100%);"
    >
      <img
        :src="ARENA_BANNER_URL"
        class="pointer-events-none absolute right-0 top-0 h-full w-[48%] object-cover opacity-30 hidden md:block"
        style="mask-image: linear-gradient(to left, rgba(0,0,0,0.72), transparent 92%); -webkit-mask-image: linear-gradient(to left, rgba(0,0,0,0.72), transparent 92%);"
        alt=""
      />
      <div class="relative z-10 flex flex-col md:flex-row md:items-center justify-between gap-6">
        <div>
          <div class="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-amber-500/15 border border-amber-400/25 text-amber-300 text-xs font-semibold mb-3">
            <Flame class="w-3.5 h-3.5" /> 双轨混合 Java 闯关 · 对齐《Java程序设计任务驱动教程》
          </div>
          <h1 class="text-2xl md:text-[34px] font-black text-white tracking-tight leading-tight">
            Java 大陆 · 编译器圣殿
          </h1>
          <p class="text-slate-300/90 text-sm mt-2 max-w-xl leading-relaxed">
            已熔炼全部 <strong>9 大必考单元、12 套真题卷、9 份单元测试、38 个实训编程与 11 关 2D 网格代码战场</strong>，直连本机 JDK 27 实时编译判题。
          </p>
        </div>

        <div class="flex flex-wrap gap-3 shrink-0">
          <div class="px-4 py-3 rounded-2xl bg-white/[0.045] border border-white/[0.08] shadow-[inset_0_1px_0_rgba(255,255,255,0.08)] text-center min-w-[98px]">
            <div class="text-xl font-black text-emerald-400 tabular-nums">{{ store.readiness }}%</div>
            <div class="text-[11px] jc-muted mt-0.5">必考准备度</div>
          </div>
          <div class="px-4 py-3 rounded-2xl bg-white/[0.045] border border-white/[0.08] shadow-[inset_0_1px_0_rgba(255,255,255,0.08)] text-center min-w-[98px]">
            <div class="text-xl font-black text-amber-400 tabular-nums">{{ store.arenasPassed }}/11</div>
            <div class="text-[11px] jc-muted mt-0.5">2D 战场通关</div>
          </div>
          <div class="px-4 py-3 rounded-2xl bg-white/[0.045] border border-white/[0.08] shadow-[inset_0_1px_0_rgba(255,255,255,0.08)] text-center min-w-[98px]">
            <div class="text-xl font-black text-sky-400 tabular-nums">{{ store.labsPassed }}</div>
            <div class="text-[11px] jc-muted mt-0.5">实训已攻克</div>
          </div>
        </div>
      </div>

      <!-- Action Callouts -->
      <div class="relative z-10 mt-6 flex flex-wrap items-center gap-2.5">
        <button class="jc-btn-primary px-5 py-2.5 text-sm flex items-center gap-2" @click="sfx.click(); router.push('/tutorial')">
          <Rocket class="w-4 h-4" /> 新手零基础 8 步互动教程
        </button>
        <button class="jc-btn-secondary px-4 py-2.5 text-sm flex items-center gap-1.5 text-slate-100" @click="sfx.click(); router.push('/arena/arena-1-1')">
          <Swords class="w-4 h-4 text-emerald-400" /> 进入第一关 2D 战场
        </button>
        <button
          v-if="store.dueCount > 0"
          class="miuix-pill px-4 py-2.5 bg-rose-500/18 border border-rose-400/35 text-rose-200 text-sm font-semibold hover:bg-rose-500/28 flex items-center gap-2"
          @click="sfx.click(); router.push('/grimoire')"
        >
          今日待净化破绽 <strong>{{ store.dueCount }}</strong> 题（去复习）
        </button>
        <button class="jc-btn-secondary px-4 py-2.5 text-sm flex items-center gap-1.5 text-slate-100" @click="sfx.click(); router.push('/exams')">
          <Trophy class="w-4 h-4 text-amber-400" /> 12 套全真模考高塔
        </button>
      </div>
    </section>

    <!-- 9 Mainline Temples -->
    <section>
      <div class="flex items-center justify-between mb-3.5 px-0.5">
        <h2 class="text-lg font-extrabold flex items-center gap-2 text-white">
          <Swords class="w-5 h-5 text-amber-400" /> 主线远征 · 九大必考圣殿
        </h2>
        <span class="text-xs jc-muted">按顺序攻略：60s微课 → 2D战场 → 代码锻造 → 真题Boss</span>
      </div>

      <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
        <div
          v-for="(u, ui) in store.mainline"
          :key="u.id"
          class="jc-card jc-card-interactive p-5 flex flex-col justify-between group animate-card-enter"
          :style="{ animationDelay: `${ui * 36}ms` }"
        >
          <div>
            <div class="flex items-start justify-between gap-3">
              <div class="flex items-center gap-3">
                <img
                  :src="u.icon"
                  class="w-12 h-12 rounded-[16px] object-cover bg-slate-900 border-2 shadow-lg"
                  :style="{ borderColor: u.badgeColor }"
                  alt=""
                />
                <div>
                  <div class="text-[11px] font-bold tracking-wide" :style="{ color: u.badgeColor }">{{ u.templeName }}</div>
                  <h3 class="font-bold text-base leading-snug text-white">{{ u.title }}</h3>
                </div>
              </div>
              <div class="text-right shrink-0">
                <div class="text-sm font-black tabular-nums" :class="u.mastery >= 80 ? 'text-emerald-400' : (u.mastery > 0 ? 'text-amber-400' : 'jc-muted')">
                  {{ u.mastery }}%
                </div>
                <div class="text-[10px] jc-muted tabular-nums">{{ u.doneQuestions }}/{{ u.questionCount }} 题</div>
              </div>
            </div>

            <p class="text-xs jc-muted mt-3 line-clamp-2 leading-relaxed">{{ u.summary }}</p>

            <div class="w-full h-1.5 rounded-full bg-white/[0.08] mt-3.5 overflow-hidden">
              <div
                class="h-full rounded-full"
                :style="{ width: u.mastery + '%', backgroundColor: u.badgeColor, transition: 'width 480ms var(--ease-ios)' }"
              />
            </div>
          </div>

          <div class="mt-4 pt-3.5 border-t flex flex-wrap gap-1.5" style="border-color: var(--border-color);">
            <button class="jc-btn-secondary px-2.5 py-1.5 text-xs flex items-center gap-1" @click="openBriefing(u)">
              <BookOpen class="w-3.5 h-3.5 text-amber-400" /> 微课
            </button>
            <button
              v-if="u.arenaIds.length"
              class="jc-btn-secondary px-2.5 py-1.5 text-xs flex items-center gap-1"
              @click="sfx.click(); router.push(`/arena/${u.arenaIds[0]}`)"
            >
              <Swords class="w-3.5 h-3.5 text-emerald-400" /> 2D战场({{ u.doneArenas }}/{{ u.arenaIds.length }})
            </button>
            <button
              v-if="u.labIds.length"
              class="jc-btn-secondary px-2.5 py-1.5 text-xs flex items-center gap-1"
              @click="sfx.click(); router.push(`/forge/${u.labIds[0]}`)"
            >
              <Code2 class="w-3.5 h-3.5 text-sky-400" /> 锻造({{ u.doneLabs }}/{{ u.labIds.length }})
            </button>
            <button
              class="miuix-pill ml-auto px-3 py-1.5 text-xs font-bold bg-amber-500/18 border border-amber-400/25 text-amber-300 hover:bg-amber-400 hover:text-slate-950 flex items-center gap-0.5"
              @click="sfx.click(); router.push(`/battle/${u.id}`)"
            >
              试炼 <ChevronRight class="w-3.5 h-3.5" />
            </button>
          </div>
        </div>
      </div>
    </section>

    <!-- 3 Secret Extension Realms -->
    <section>
      <div class="flex items-center justify-between mb-3.5 px-0.5">
        <h2 class="text-lg font-extrabold flex items-center gap-2 text-white">
          <Sparkles class="w-5 h-5 text-emerald-400" /> 隐藏秘境 · +15% 现代 Java 实战拓展
        </h2>
        <span class="px-2.5 py-0.5 rounded-full bg-emerald-500/12 text-emerald-300 border border-emerald-500/28 text-xs font-semibold">
          [拓展·非必考] 不计入期末通关率
        </span>
      </div>

      <div class="grid grid-cols-1 md:grid-cols-3 gap-4">
        <div
          v-for="e in store.extensions"
          :key="e.id"
          class="jc-card p-5 border-dashed border-emerald-500/25 hover:border-emerald-400/55"
        >
          <div class="flex items-center gap-3 mb-2.5">
            <img :src="e.icon" class="w-10 h-10 rounded-[14px] bg-slate-900 border border-emerald-400/45 object-cover object-top" />
            <div>
              <span class="text-[10px] font-bold px-1.5 py-0.5 rounded-full bg-emerald-500/15 text-emerald-300">拓展·非必考</span>
              <h3 class="font-bold text-sm mt-0.5 text-white">{{ e.templeName }}</h3>
            </div>
          </div>
          <p class="text-xs jc-muted mb-3.5 leading-relaxed">{{ e.summary }}</p>
          <div class="flex flex-wrap gap-1.5">
            <button class="jc-btn-secondary px-2.5 py-1 text-xs" @click="openBriefing(e)">微课</button>
            <button v-if="e.arenaIds.length" class="jc-btn-secondary px-2.5 py-1 text-xs" @click="sfx.click(); router.push(`/arena/${e.arenaIds[0]}`)">2D战场</button>
            <button v-if="e.labIds.length" class="jc-btn-secondary px-2.5 py-1 text-xs" @click="sfx.click(); router.push(`/forge/${e.labIds[0]}`)">实战</button>
            <button class="miuix-pill ml-auto px-3 py-1 text-xs font-bold bg-emerald-500/18 border border-emerald-400/25 text-emerald-300 hover:bg-emerald-400 hover:text-slate-950" @click="sfx.click(); router.push(`/battle/${e.id}`)">挑战</button>
          </div>
        </div>
      </div>
    </section>

    <!-- Micro Briefing Modal (always mounted for smooth iOS exit transition) -->
    <MicroBriefing
      :unit="briefingUnit"
      @close="briefingUnit = null"
      @start-battle="if (briefingUnit) { router.push(`/battle/${briefingUnit.id}`); briefingUnit = null }"
      @start-arena="if (briefingUnit) { router.push(`/arena/${briefingUnit.arenaIds[0]}`); briefingUnit = null }"
      @start-forge="if (briefingUnit) { router.push(`/forge/${briefingUnit.labIds[0]}`); briefingUnit = null }"
    />

    <!-- Onboarding Modal -->
    <Teleport to="body">
      <Transition name="modal-fade">
        <div v-if="showOnboarding" class="fixed inset-0 !m-0 z-[100] flex items-center justify-center bg-black/75 backdrop-blur-md p-4">
          <div class="jc-modal-body miuix-sheet max-w-lg w-full p-6 text-center">
            <img :src="heroAvatarUrl(store.profile.avatar)" class="w-16 h-16 mx-auto rounded-2xl border-2 border-amber-400 mb-3 bg-slate-900 shadow-lg" />
            <h2 class="text-xl font-black mb-2 text-white">欢迎来到 JavaCombat！</h2>
            <p class="text-sm jc-muted leading-relaxed mb-5">
              零基础也能轻松上手：先在 <strong>8 步启蒙学院</strong>认熟英文词、符号、if/else 与循环，再去 <strong>2D 战场</strong>用积木或真 Java 闯关，最后冲刺 <strong>RPG 试炼</strong>与 <strong>模考高塔</strong>拿高分！
            </p>
            <div class="grid grid-cols-3 gap-2.5 text-xs mb-6">
              <div class="miuix-inset p-2.5"><strong>11 关 2D 战场</strong><div class="jc-muted mt-1">所写即所见</div></div>
              <div class="miuix-inset p-2.5"><strong>641 道题库</strong><div class="jc-muted mt-1">含 180 张原图</div></div>
              <div class="miuix-inset p-2.5"><strong>JDK 27 判题</strong><div class="jc-muted mt-1">人话报错翻译</div></div>
            </div>
            <div class="flex gap-3 justify-center">
              <button class="jc-btn-secondary px-4 py-2 text-sm" @click="dismissOnboarding('map')">先逛地图</button>
              <button class="jc-btn-primary px-5 py-2 text-sm" @click="dismissOnboarding('tutorial')">开始零基础 8 步教程</button>
            </div>
          </div>
        </div>
      </Transition>
    </Teleport>
  </div>
</template>
