<script setup lang="ts">
import { ref, onMounted, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useGameStore } from './stores/gameStore'
import { setBgmMood, tryStartAudioOnBoot } from './utils/sfx'
import { consumeHieOrigin, originToTransformOrigin } from './utils/hieMotion'
import TopHud from './components/TopHud.vue'
import BeginnerGuideWidget from './components/BeginnerGuideWidget.vue'
import LaunchSplash from './components/LaunchSplash.vue'

const store = useGameStore()
const route = useRoute()
const appReady = ref(false)
const noSplash = typeof window !== 'undefined' && new URLSearchParams(window.location.search).has('nosplash')
const showSplash = ref(!noSplash && !sessionStorage.getItem('jc_splash_done'))
const revealed = ref(!showSplash.value)

const pageOrigin = ref('50% 42%')

watch(() => route.path, () => {
  pageOrigin.value = originToTransformOrigin(consumeHieOrigin())
})

watch(() => route.name, (name) => {
  setBgmMood(['arena', 'battle', 'exams'].includes(String(name)) ? 'battle' : 'explore')
}, { immediate: true })

function onDissolveStart() {
  revealed.value = true
  tryStartAudioOnBoot()
}

function onSplashDone() {
  showSplash.value = false
  revealed.value = true
  try { sessionStorage.setItem('jc_splash_done', '1') } catch { /* ignore */ }
}

onMounted(async () => {
  if (!showSplash.value) tryStartAudioOnBoot()
  await Promise.all([store.bootstrap(), store.fetchCurriculum()])
  appReady.value = true
})
</script>

<template>
  <div class="min-h-screen flex flex-col relative">
    <div class="jc-aurora" aria-hidden="true" />
    <div
      class="relative z-10 flex-1 flex flex-col origin-center"
      style="transition: opacity 720ms var(--ease-ios), transform 720ms var(--ease-ios);"
      :class="revealed ? 'opacity-100 scale-100' : 'opacity-90 scale-[0.985]'"
    >
      <TopHud />
      <main class="flex-1 max-w-[1440px] w-full mx-auto px-4 pt-4 pb-20">
        <RouterView v-slot="{ Component, route }">
          <Transition name="page" mode="out-in">
            <component :is="Component" :key="route.path" :style="{ transformOrigin: pageOrigin }" />
          </Transition>
        </RouterView>
      </main>
    </div>

    <div class="jc-miuix-bottom-blur" aria-hidden="true" />

    <BeginnerGuideWidget />

    <Transition name="toast-pop">
      <div
        v-if="store.toast"
        class="fixed bottom-6 right-6 z-50 px-4 py-2.5 rounded-full font-semibold text-sm shadow-2xl border backdrop-blur-xl"
        :class="store.toast.kind === 'xp'
          ? 'bg-amber-400/92 text-slate-950 border-amber-200/60'
          : 'bg-zinc-900/85 text-white border-white/15'"
      >
        {{ store.toast.text }}
      </div>
    </Transition>

    <LaunchSplash
      v-if="showSplash"
      :ready="appReady"
      @dissolve-start="onDissolveStart"
      @done="onSplashDone"
    />
  </div>
</template>
