<script setup lang="ts">
import { ref } from 'vue'
import { AlertCircle, Lightbulb, ChevronDown, ChevronUp } from 'lucide-vue-next'
import type { ErrorDiagnostic } from '../types'

defineProps<{ diagnostic: ErrorDiagnostic }>()
const showRaw = ref(false)
</script>

<template>
  <div class="rounded-xl border border-rose-500/40 bg-rose-500/10 p-3.5 text-sm space-y-2 animate-shake">
    <div class="flex items-start justify-between gap-2">
      <div class="flex items-center gap-2 font-bold text-rose-400">
        <AlertCircle class="w-4 h-4 shrink-0" />
        <span>{{ diagnostic.title }}</span>
        <span v-if="diagnostic.line" class="px-1.5 py-0.5 rounded bg-rose-500/20 text-[11px] font-mono">第 {{ diagnostic.line }} 行</span>
      </div>
      <button
        class="text-xs jc-muted hover:text-amber-400 flex items-center gap-0.5 shrink-0"
        @click="showRaw = !showRaw"
      >
        原版英文 <ChevronUp v-if="showRaw" class="w-3.5 h-3.5" /><ChevronDown v-else class="w-3.5 h-3.5" />
      </button>
    </div>

    <p class="text-xs leading-relaxed opacity-90">{{ diagnostic.explanation }}</p>

    <div class="flex items-start gap-1.5 text-xs text-amber-300 bg-amber-500/10 border border-amber-500/25 rounded-lg p-2">
      <Lightbulb class="w-3.5 h-3.5 shrink-0 mt-0.5" />
      <span><strong>修复建议：</strong>{{ diagnostic.fixHint }}</span>
    </div>

    <pre v-if="showRaw" class="mt-2 p-2.5 rounded-lg bg-slate-950 text-rose-200 text-[11px] font-mono overflow-x-auto whitespace-pre-wrap">{{ diagnostic.raw }}</pre>
  </div>
</template>
