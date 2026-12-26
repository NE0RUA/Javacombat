<script setup lang="ts">
import { ref, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import {
  X, ChevronLeft, ChevronRight, Sparkles, AlertTriangle,
  Star, Lightbulb, Code2, ListTree, PlayCircle, BookOpen,
} from 'lucide-vue-next'
import type { CurriculumUnit } from '../types'
import { useGameStore } from '../stores/gameStore'
import { renderRichText } from '../utils/richText'
import { sfx } from '../utils/sfx'
import InteractiveMicroLab from './InteractiveMicroLab.vue'

const props = defineProps<{ unit: CurriculumUnit | null }>()
const emit = defineEmits<{ (e: 'close'): void; (e: 'startBattle'): void; (e: 'startArena'): void; (e: 'startForge'): void }>()

const store = useGameStore()
const displayUnit = ref<CurriculumUnit | null>(props.unit)
const cardIdx = ref(0)
const subPage = ref<0 | 1>(0) // 0 = 互动演示页, 1 = 考点精讲页
const slideDir = ref<'slide-next' | 'slide-prev'>('slide-next')
const sidebarOpen = ref(false)

watch(() => props.unit, (u, prev) => {
  if (u) {
    const changed = displayUnit.value?.id !== u.id
    displayUnit.value = u
    if (changed) {
      cardIdx.value = 0
      subPage.value = 0
      sidebarOpen.value = false
    }
    if (!prev) sfx.modalOpen()
  } else if (prev) {
    sfx.modalClose()
  }
}, { immediate: true })

const curCard = computed(() => displayUnit.value?.cards[cardIdx.value] || null)
const totalPages = computed(() => (displayUnit.value?.cards.length || 0) * 2)
const flatPage = computed(() => cardIdx.value * 2 + subPage.value)
const progressPct = computed(() => Math.round(((flatPage.value + 1) / Math.max(1, totalPages.value)) * 100))
const isFirstPage = computed(() => flatPage.value <= 0)
const isLastPage = computed(() => flatPage.value >= totalPages.value - 1)
const isFav = computed(() => store.isCardFavorited(curCard.value?.id))

const nextButtonLabel = computed(() => {
  if (subPage.value === 0) return '下一页 · 看考点精讲'
  if (cardIdx.value < (displayUnit.value?.cards.length || 0) - 1) return '下一个知识点'
  return '开启真题 Boss 战 ⚔️'
})

function goNext() {
  if (!displayUnit.value) return
  sfx.pageTurn()
  if (subPage.value === 0) {
    slideDir.value = 'slide-next'
    subPage.value = 1
  } else if (cardIdx.value < displayUnit.value.cards.length - 1) {
    slideDir.value = 'slide-next'
    cardIdx.value += 1
    subPage.value = 0
  } else {
    emit('startBattle')
  }
}

function goPrev() {
  if (isFirstPage.value) return
  sfx.pageTurn()
  slideDir.value = 'slide-prev'
  if (subPage.value === 1) {
    subPage.value = 0
  } else if (cardIdx.value > 0) {
    cardIdx.value -= 1
    subPage.value = 1
  }
}

function jumpTo(targetCardIdx: number, targetSubPage: 0 | 1 = 0) {
  const targetFlat = targetCardIdx * 2 + targetSubPage
  slideDir.value = targetFlat >= flatPage.value ? 'slide-next' : 'slide-prev'
  cardIdx.value = targetCardIdx
  subPage.value = targetSubPage
  sidebarOpen.value = false
  sfx.pageTurn()
}

async function onToggleFav() {
  if (!curCard.value?.id || !displayUnit.value) return
  sfx.gem()
  await store.toggleFavoriteCard(curCard.value.id, displayUnit.value.id)
}

function onKeydown(e: KeyboardEvent) {
  if (!props.unit) return
  if (e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement) return
  if (e.key === 'Escape') {
    if (sidebarOpen.value) sidebarOpen.value = false
    else emit('close')
  } else if (e.key === 'ArrowRight' && !isLastPage.value) {
    goNext()
  } else if (e.key === 'ArrowLeft' && !isFirstPage.value) {
    goPrev()
  }
}

onMounted(() => window.addEventListener('keydown', onKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<template>
  <Teleport to="body">
    <Transition name="modal-fade">
      <div v-if="unit && displayUnit" class="fixed inset-0 !m-0 z-[100] flex items-center justify-center bg-black/75 backdrop-blur-md p-3 sm:p-5" @click.self="emit('close')">
        <div class="jc-modal-body miuix-sheet relative max-w-3xl w-full max-h-[92vh] flex flex-col overflow-hidden">
      <!-- Miuix Header -->
      <header class="px-5 pt-4 pb-3 flex items-start justify-between gap-3 shrink-0">
        <div class="flex items-start gap-2.5 min-w-0">
          <!-- Corner TOC Sidebar Trigger -->
          <button
            class="miuix-pill shrink-0 mt-0.5 px-3 py-1.5 border text-xs font-bold flex items-center gap-1.5 jc-btn-secondary hover:border-amber-400"
            title="打开本章节全知识点目录"
            @click="sfx.modalOpen(); sidebarOpen = true"
          >
            <ListTree class="w-3.5 h-3.5 text-amber-400" />
            <span>目录</span>
            <span class="font-mono text-[10px] opacity-70">{{ cardIdx + 1 }}/{{ displayUnit.cards.length }}</span>
          </button>

          <div class="min-w-0">
            <div class="text-[11px] font-semibold text-amber-400 flex flex-wrap items-center gap-1.5">
              <Sparkles class="w-3 h-3 shrink-0" />
              <span>{{ displayUnit.templeName }}</span>
              <span
                v-if="curCard?.examTag"
                class="px-2 py-0.5 rounded-full text-[10px] font-bold bg-rose-500/15 border border-rose-500/35 text-rose-300"
              >{{ curCard.examTag }}</span>
              <span class="px-2 py-0.5 rounded-full text-[10px] font-bold bg-sky-500/15 border border-sky-500/30 text-sky-300">
                {{ subPage === 0 ? '第 1 页 · 互动示范' : '第 2 页 · 考点精讲' }}
              </span>
            </div>
            <h2 class="text-lg font-extrabold leading-snug mt-0.5">{{ curCard?.title }}</h2>
          </div>
        </div>

        <div class="flex items-center gap-2 shrink-0">
          <button
            class="miuix-pill px-3 py-1.5 text-xs font-bold border flex items-center gap-1.5"
            :class="isFav
              ? 'bg-amber-500/20 border-amber-400 text-amber-300 shadow-[0_0_12px_rgba(245,158,11,0.22)]'
              : 'jc-btn-secondary hover:border-amber-400'"
            @click="onToggleFav"
          >
            <Star class="w-3.5 h-3.5" :class="isFav ? 'fill-amber-400 text-amber-400' : ''" />
            <span>{{ isFav ? '已收藏' : '收藏' }}</span>
          </button>
          <button
            class="miuix-pill w-8 h-8 flex items-center justify-center jc-btn-secondary hover:text-rose-400"
            title="关闭微课 (Esc)"
            @click="emit('close')"
          >
            <X class="w-4 h-4" />
          </button>
        </div>
      </header>

      <!-- Sleek Miuix Hairline Progress Bar -->
      <div class="h-1 w-full bg-slate-500/15 shrink-0">
        <div
          class="h-full bg-gradient-to-r from-amber-400 via-sky-400 to-emerald-400"
          :style="{ width: progressPct + '%', transition: 'width 360ms var(--ease-ios)' }"
        />
      </div>

      <!-- Focused Single-Page Body -->
      <div class="flex-1 overflow-y-auto overflow-x-hidden px-5 py-4">
        <Transition :name="slideDir" mode="out-in">
          <!-- Page 1: Beginner Explanation + Interactive Demonstration -->
          <div v-if="curCard && subPage === 0" :key="`${curCard.id}-p0`" class="space-y-4">
            <div v-if="curCard.plainExplain" class="miuix-inset p-4 flex items-start gap-3 text-sm leading-relaxed border border-sky-500/25 bg-sky-500/10">
              <div class="w-8 h-8 rounded-2xl bg-sky-500/20 flex items-center justify-center shrink-0">
                <Lightbulb class="w-4 h-4 text-sky-400" />
              </div>
              <div>
                <div class="text-[11px] font-bold text-sky-400 mb-0.5">大白话秒懂</div>
                <div>{{ curCard.plainExplain }}</div>
              </div>
            </div>

            <InteractiveMicroLab :card="curCard" :unitId="displayUnit.id" />
          </div>

          <!-- Page 2: 4-Color Highlights + Code Example + Trap -->
          <div v-else-if="curCard && subPage === 1" :key="`${curCard.id}-p1`" class="space-y-4">
            <div class="miuix-inset p-4 space-y-3">
              <div class="flex flex-wrap items-center justify-between gap-2 text-[11px]">
                <span class="font-bold text-sm flex items-center gap-1.5">
                  <BookOpen class="w-4 h-4 text-amber-400" /> 本考点全覆盖精讲
                </span>
                <div class="flex flex-wrap items-center gap-1.5">
                  <span class="jc-hl-amber">必考重点</span>
                  <span class="jc-hl-code">语法/代码</span>
                  <span class="jc-hl-emerald">正确结论</span>
                  <span class="jc-hl-rose">易错警示</span>
                </div>
              </div>
              <ul class="space-y-2.5 text-sm leading-relaxed">
                <li v-for="(b, bi) in curCard.bullets" :key="bi" class="flex items-start gap-2.5">
                  <span class="w-5 h-5 rounded-full bg-amber-500/15 text-amber-400 text-[11px] font-bold flex items-center justify-center shrink-0 mt-0.5">{{ bi + 1 }}</span>
                  <span v-html="renderRichText(b)"></span>
                </li>
              </ul>
            </div>

            <div v-if="curCard.codeExample" class="rounded-[18px] border border-emerald-500/30 bg-slate-950/90 p-4 overflow-x-auto">
              <div class="text-[11px] font-bold text-emerald-400 mb-2 flex items-center gap-1.5">
                <Code2 class="w-3.5 h-3.5" /> 标准代码示例
              </div>
              <pre class="text-xs font-mono text-slate-200 leading-relaxed m-0"><code>{{ curCard.codeExample }}</code></pre>
            </div>

            <div class="rounded-[18px] p-3.5 bg-rose-500/10 border border-rose-500/35 text-sm flex items-start gap-2.5">
              <AlertTriangle class="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
              <span v-html="renderRichText(curCard.trap)"></span>
            </div>
          </div>
        </Transition>
      </div>

      <!-- Miuix Footer Pagination Bar -->
      <footer class="px-5 py-3.5 border-t flex items-center justify-between gap-3 shrink-0" style="border-color: var(--border-color);">
        <button
          class="miuix-pill jc-btn-secondary px-4 py-2 text-xs font-bold flex items-center gap-1 disabled:opacity-35"
          :disabled="isFirstPage"
          @click="goPrev"
        >
          <ChevronLeft class="w-4 h-4" /> 上一页
        </button>

        <div class="flex flex-col items-center gap-1">
          <div class="flex items-center gap-1.5">
            <button
              class="h-2 rounded-full transition-all"
              :class="subPage === 0 ? 'w-5 bg-amber-400' : 'w-2 bg-slate-500/40'"
              title="第 1 页：互动示范"
              @click="jumpTo(cardIdx, 0)"
            />
            <button
              class="h-2 rounded-full transition-all"
              :class="subPage === 1 ? 'w-5 bg-sky-400' : 'w-2 bg-slate-500/40'"
              title="第 2 页：考点精讲"
              @click="jumpTo(cardIdx, 1)"
            />
          </div>
          <span class="text-[11px] jc-muted font-mono">第 {{ flatPage + 1 }} / {{ totalPages }} 页</span>
        </div>

        <button
          class="miuix-pill jc-btn-primary px-5 py-2 text-xs font-bold flex items-center gap-1"
          @click="goNext"
        >
          <span>{{ nextButtonLabel }}</span>
          <ChevronRight v-if="!isLastPage" class="w-4 h-4" />
        </button>
      </footer>

      <!-- In-Modal Slide-Over Chapter TOC Sidebar (Miuix Style) -->
      <Transition name="drawer-left">
        <div
          v-if="sidebarOpen"
          class="absolute inset-0 z-20 flex bg-black/50 backdrop-blur-sm"
          @click.self="sfx.modalClose(); sidebarOpen = false"
        >
          <aside class="jc-drawer-left-panel w-80 max-w-[86vw] h-full flex flex-col border-r shadow-2xl" style="background-color: var(--bg-surface); border-color: var(--border-color);">
            <div class="p-4 border-b flex items-center justify-between gap-2 shrink-0" style="border-color: var(--border-color);">
              <div class="flex items-center gap-2.5 min-w-0">
                <img :src="displayUnit.icon" class="w-9 h-9 rounded-xl bg-slate-800 border border-slate-600 object-cover shrink-0" />
                <div class="min-w-0">
                  <div class="font-extrabold text-sm truncate">{{ displayUnit.title }}</div>
                  <div class="text-[11px] jc-muted">共 {{ displayUnit.cards.length }} 个知识点 · {{ totalPages }} 页</div>
                </div>
              </div>
              <button class="miuix-pill w-7 h-7 flex items-center justify-center jc-btn-secondary shrink-0" @click="sfx.modalClose(); sidebarOpen = false">
                <X class="w-4 h-4" />
              </button>
            </div>

            <div class="flex-1 overflow-y-auto p-3 space-y-2">
              <div
                v-for="(c, ci) in displayUnit.cards"
                :key="c.id || ci"
                class="miuix-inset p-3 space-y-2 transition-all border"
                :class="ci === cardIdx ? 'border-amber-400/70 bg-amber-500/10' : 'border-transparent hover:border-slate-500/40'"
              >
                <div class="flex items-start gap-2">
                  <span
                    class="w-6 h-6 rounded-lg font-mono text-[11px] font-black flex items-center justify-center shrink-0 mt-0.5"
                    :class="ci === cardIdx ? 'bg-amber-400 text-slate-950' : 'bg-slate-500/20 jc-muted'"
                  >{{ String(ci + 1).padStart(2, '0') }}</span>
                  <div class="min-w-0 flex-1">
                    <div class="text-xs font-bold leading-snug break-words">{{ c.title }}</div>
                    <div class="flex flex-wrap items-center gap-1 mt-1">
                      <span v-if="c.examTag" class="px-1.5 py-0.5 rounded-full text-[9px] font-bold bg-rose-500/15 text-rose-300">{{ c.examTag }}</span>
                      <span v-if="store.isCardFavorited(c.id)" class="inline-flex items-center gap-0.5 text-[10px] text-amber-400 font-bold">
                        <Star class="w-3 h-3 fill-amber-400" /> 已收藏
                      </span>
                    </div>
                  </div>
                </div>
                <div class="flex gap-1.5 pl-8">
                  <button
                    class="miuix-pill px-2.5 py-1 text-[10px] font-bold border flex items-center gap-1"
                    :class="ci === cardIdx && subPage === 0 ? 'bg-amber-500 text-slate-950 border-amber-400' : 'jc-card-subtle jc-muted hover:border-amber-400/50'"
                    @click="jumpTo(ci, 0)"
                  ><PlayCircle class="w-3 h-3" /> 互动演示</button>
                  <button
                    class="miuix-pill px-2.5 py-1 text-[10px] font-bold border flex items-center gap-1"
                    :class="ci === cardIdx && subPage === 1 ? 'bg-sky-500 text-slate-950 border-sky-400' : 'jc-card-subtle jc-muted hover:border-sky-400/50'"
                    @click="jumpTo(ci, 1)"
                  ><BookOpen class="w-3 h-3" /> 考点精讲</button>
                </div>
              </div>
            </div>

            <div class="p-3 border-t space-y-2 shrink-0" style="border-color: var(--border-color);">
              <div class="flex gap-1.5">
                <button v-if="displayUnit.arenaIds.length" class="miuix-pill flex-1 jc-btn-secondary py-1.5 text-[11px] font-bold" @click="emit('startArena')">2D 战场</button>
                <button v-if="displayUnit.labIds.length" class="miuix-pill flex-1 jc-btn-secondary py-1.5 text-[11px] font-bold" @click="emit('startForge')">代码锻造</button>
              </div>
              <button class="miuix-pill w-full jc-btn-primary py-2 text-xs font-bold" @click="emit('startBattle')">开启真题 Boss 战 ⚔️</button>
            </div>
          </aside>
        </div>
      </Transition>
    </div>
    </div>
    </Transition>
  </Teleport>
</template>
