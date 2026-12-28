<script setup lang="ts">
import { ref, computed, watch, nextTick, onMounted, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import { Map, BookOpen, Trophy, Swords, Volume2, VolumeX, Music, X, Code2, GraduationCap } from 'lucide-vue-next'
import { useGameStore } from '../stores/gameStore'
import { sfx, isBgmEnabled, setBgmEnabled } from '../utils/sfx'
import { HERO_PROFILES, heroAvatarUrl } from '../utils/avatars'

const store = useGameStore()
const route = useRoute()
const showAvatarPicker = ref(false)
const bgmOn = ref(isBgmEnabled())

const HEROES = HERO_PROFILES
const APP_ICON_URL = '/mobile-art/app_icon.png'

const xpPercent = computed(() => {
  const lvl = store.profile.level
  const curBase = (lvl - 1) * (lvl - 1) * 120
  const nextBase = lvl * lvl * 120
  return Math.min(100, Math.max(0, Math.round(((store.profile.xp - curBase) / (nextBase - curBase)) * 100)))
})

function toggleBgm() {
  const next = !bgmOn.value
  bgmOn.value = next
  setBgmEnabled(next)
  if (next && !store.profile.sound) {
    store.updateProfile({ sound: 1 })
  }
  if (next) sfx.gem()
  else sfx.tick()
}

function toggleSound() {
  const next = !store.profile.sound
  store.updateProfile({ sound: next ? 1 : 0 })
  if (next) sfx.click()
}

function pickAvatar(av: string) {
  sfx.gem()
  store.updateProfile({ avatar: av })
  showAvatarPicker.value = false
}

const navItems = [
  { to: '/', label: '大陆地图', icon: Map, match: ['map'] },
  { to: '/tutorial', label: '入门教程', icon: GraduationCap, match: ['tutorial'] },
  { to: '/arena/arena-1-1', label: '2D 战场', icon: Swords, match: ['arena'] },
  { to: '/forge/lab-1-1', label: '代码锻造', icon: Code2, match: ['forge'] },
  { to: '/grimoire', label: '封印魔典', icon: BookOpen, match: ['grimoire'], badge: true },
  { to: '/exams', label: '模考高塔', icon: Trophy, match: ['exams'] },
]

const navRef = ref<HTMLElement | null>(null)
const pillStyle = ref<{ transform: string; width: string; opacity: number }>({
  transform: 'translateX(0px)',
  width: '0px',
  opacity: 0,
})

function updateNavPill() {
  const nav = navRef.value
  if (!nav) return
  const activeEl = nav.querySelector('[data-active="true"]') as HTMLElement | null
  if (!activeEl) {
    pillStyle.value = { transform: 'translateX(0px)', width: '0px', opacity: 0 }
    return
  }
  pillStyle.value = {
    transform: `translateX(${activeEl.offsetLeft}px)`,
    width: `${activeEl.offsetWidth}px`,
    opacity: 1,
  }
}

watch([() => route.name, () => store.dueCount], () => nextTick(updateNavPill))
onMounted(() => {
  nextTick(updateNavPill)
  window.addEventListener('resize', updateNavPill)
})
onBeforeUnmount(() => window.removeEventListener('resize', updateNavPill))
</script>

<template>
  <header class="sticky top-0 z-40">
    <div class="jc-miuix-top-blur" aria-hidden="true" />
    <div class="max-w-[1440px] mx-auto px-4 h-[72px] flex items-center justify-between gap-3">
      <RouterLink to="/" class="flex items-center gap-2.5 shrink-0" @click="sfx.click()">
        <img
          :src="APP_ICON_URL"
          class="w-9 h-9 rounded-[10px] object-cover shadow-[0_6px_18px_-6px_rgba(23,106,242,0.7)]"
          alt="JavaCombat"
        />
        <div class="hidden sm:block leading-tight">
          <div class="font-bold text-sm tracking-tight text-white">JavaCombat</div>
          <div class="text-[11px] jc-muted">Java 闯关 · JDK 27</div>
        </div>
      </RouterLink>

      <nav ref="navRef" class="relative flex items-center gap-0.5 overflow-x-auto p-1 rounded-full bg-white/[0.06] border border-white/[0.09] shadow-[inset_0_0.5px_0_rgba(255,255,255,0.12),0_10px_28px_-14px_rgba(0,0,0,0.75)]">
        <span class="hie-nav-pill" :style="{ transform: pillStyle.transform, width: pillStyle.width, opacity: pillStyle.opacity }" aria-hidden="true" />
        <RouterLink
          v-for="item in navItems"
          :key="item.to"
          :to="item.to"
          @click="sfx.click()"
          class="relative flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs sm:text-sm font-medium whitespace-nowrap"
          style="transition: background-color 0.24s var(--ease-ios), color 0.22s var(--ease-ios), border-color 0.24s var(--ease-ios), box-shadow 0.24s var(--ease-ios);"
          :data-active="item.match.includes(String(route.name)) ? 'true' : 'false'"
          :class="item.match.includes(String(route.name))
            ? 'text-white z-10'
            : 'jc-muted hover:text-white z-10'"
        >
          <component :is="item.icon" class="w-4 h-4" />
          <span>{{ item.label }}</span>
          <span
            v-if="item.badge && store.dueCount > 0"
            class="ml-0.5 px-1.5 py-0.2 rounded-full bg-rose-500 text-white text-[11px] font-bold leading-4"
          >{{ store.dueCount }}</span>
        </RouterLink>
      </nav>

      <div class="flex items-center gap-2 shrink-0">
        <div class="flex items-center p-0.5 rounded-full bg-white/[0.06] border border-white/[0.10] shadow-[inset_0_0.5px_0_rgba(255,255,255,0.10)]">
          <button
            class="miuix-pill p-1.5"
            :class="bgmOn && store.profile.sound ? 'text-sky-400 bg-sky-500/15' : 'jc-muted hover:text-white'"
            :title="bgmOn ? '背景音乐：开（点击关闭）' : '背景音乐：关（点击开启）'"
            @click="toggleBgm"
          >
            <Music class="w-4 h-4" />
          </button>
          <button
            class="miuix-pill p-1.5"
            :class="store.profile.sound ? 'text-emerald-400 bg-emerald-500/15' : 'jc-muted hover:text-white'"
            :title="store.profile.sound ? '全部音效：开（点击静音）' : '全部音效：关（点击开启）'"
            @click="toggleSound"
          >
            <Volume2 v-if="store.profile.sound" class="w-4 h-4" />
            <VolumeX v-else class="w-4 h-4" />
          </button>
        </div>

        <button
          class="flex items-center gap-2 pl-1.5 pr-3 py-1 rounded-full jc-card-subtle hover:border-amber-400 transition-colors"
          @click="sfx.modalOpen(); showAvatarPicker = true"
        >
          <img
            :src="heroAvatarUrl(store.profile.avatar)"
            class="w-7 h-7 rounded-full object-cover object-top bg-slate-800 border border-amber-400/50"
            alt="hero"
          />
          <div class="hidden md:flex flex-col items-start leading-none">
            <span class="text-xs font-bold">Lv.{{ store.profile.level }} · {{ store.profile.xp }} XP</span>
            <div class="w-20 h-1.5 mt-1 rounded-full bg-slate-700/60 overflow-hidden">
              <div class="h-full bg-gradient-to-r from-amber-400 to-emerald-400 transition-all" :style="{ width: xpPercent + '%' }" />
            </div>
          </div>
        </button>
      </div>
    </div>
  </header>

  <Teleport to="body">
    <Transition name="modal-fade">
      <div v-if="showAvatarPicker" class="fixed inset-0 !m-0 z-[100] flex items-center justify-center bg-black/65 backdrop-blur-md p-4" @click.self="sfx.modalClose(); showAvatarPicker = false">
        <div class="jc-modal-body miuix-sheet max-w-md w-full p-5">
          <div class="flex items-center justify-between mb-4">
            <h3 class="font-bold text-lg">选择你的战纪英雄头像</h3>
            <button class="p-1 jc-muted hover:text-rose-400" @click="sfx.modalClose(); showAvatarPicker = false"><X class="w-5 h-5" /></button>
          </div>
          <div class="grid grid-cols-3 gap-3">
            <button
              v-for="hero in HEROES"
              :key="hero.file"
              class="p-2 rounded-2xl border-2 hover:scale-[1.03] flex flex-col items-center gap-1.5"
              style="transition: transform 0.24s var(--ease-ios-spring), border-color 0.2s var(--ease-ios), background-color 0.2s var(--ease-ios);"
              :class="store.profile.avatar === hero.file ? 'border-amber-400 bg-amber-500/15' : 'border-transparent jc-card-subtle'"
              @click="pickAvatar(hero.file)"
            >
              <img :src="heroAvatarUrl(hero.file)" class="w-full aspect-square object-cover object-top rounded-xl bg-slate-900/60" :alt="hero.name" />
              <div class="text-center leading-tight">
                <div class="text-xs font-bold text-white">{{ hero.name }}</div>
                <div class="text-[10px] jc-muted">{{ hero.title }}</div>
              </div>
            </button>
          </div>
        </div>
      </div>
    </Transition>
  </Teleport>
</template>
