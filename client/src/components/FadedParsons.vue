<script setup lang="ts">
import { ref, watch } from 'vue'
import { ArrowUp, ArrowDown, Plus, Trash2, Sparkles, RotateCcw } from 'lucide-vue-next'
import type { ParsonsBlock, ParsonsData } from '../types'
import { sfx } from '../utils/sfx'

const props = defineProps<{ parsons: ParsonsData }>()
const emit = defineEmits<{ (e: 'run', code: string): void }>()

const pool = ref<ParsonsBlock[]>([])
const chosen = ref<(ParsonsBlock & { blankVal: string })[]>([])
const warnMsg = ref('')
const showBlankHint = ref(false)

function shuffle<T>(arr: T[]): T[] {
  const a = [...arr]
  for (let i = a.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1))
    ;[a[i], a[j]] = [a[j], a[i]]
  }
  return a
}

function resetPool() {
  const all = [...(props.parsons.blocks || []), ...(props.parsons.distractors || [])]
  pool.value = shuffle(all)
  chosen.value = []
  warnMsg.value = ''
}

watch(() => props.parsons, resetPool, { immediate: true })

function addBlock(b: ParsonsBlock) {
  sfx.click()
  if (b.distractor) {
    warnMsg.value = `⚠️ 干扰陷阱提醒：${b.reason || '这行代码存在语法或逻辑错误，不建议放入！'}`
  } else {
    warnMsg.value = ''
  }
  pool.value = pool.value.filter(x => x.id !== b.id)
  chosen.value.push({ ...b, blankVal: '' })
}

function removeBlock(idx: number) {
  sfx.click()
  const [item] = chosen.value.splice(idx, 1)
  pool.value.push(item)
}

function moveBlock(idx: number, dir: -1 | 1) {
  const target = idx + dir
  if (target < 0 || target >= chosen.value.length) return
  sfx.click()
  const copy = [...chosen.value]
  ;[copy[idx], copy[target]] = [copy[target], copy[idx]]
  chosen.value = copy
}

function assembleAndRun() {
  const lines = chosen.value.map(b => {
    const pad = '    '.repeat(Math.max(0, b.indent || 0))
    let line = b.display
    if (b.blankAnswer !== null && b.blankAnswer !== undefined) {
      line = line.replace('____', b.blankVal.trim() || '')
    }
    return pad + line
  })
  let full = lines.join('\n')
  if (props.parsons.wrapperPrefix) {
    full = `${props.parsons.wrapperPrefix}\n${full}\n${props.parsons.wrapperSuffix || ''}`
  }
  emit('run', full)
}

function splitBlank(display: string): [string, string] | null {
  const idx = display.indexOf('____')
  if (idx === -1) return null
  return [display.slice(0, idx), display.slice(idx + 4)]
}
</script>

<template>
  <div class="space-y-3 text-sm">
    <div class="flex items-center justify-between">
      <div class="text-xs font-bold text-amber-400 flex items-center gap-1">
        <Sparkles class="w-3.5 h-3.5" /> Lv.1 学徒模式 · Faded Parsons 半消退积木拼装（点击选块 + 填空）
      </div>
      <div class="flex items-center gap-3">
        <button class="text-xs text-sky-400 hover:underline" @click="showBlankHint = !showBlankHint; sfx.click()">
          {{ showBlankHint ? '隐藏填空提示' : '💡 填空小提示' }}
        </button>
        <button class="text-xs jc-muted hover:text-amber-400 flex items-center gap-1" @click="resetPool">
          <RotateCcw class="w-3.5 h-3.5" /> 重置打乱
        </button>
      </div>
    </div>

    <div v-if="warnMsg" class="px-3 py-2 rounded-lg bg-rose-500/15 border border-rose-500/40 text-xs text-rose-300 animate-shake">
      {{ warnMsg }}
    </div>

    <!-- Selected Program Assembly Area -->
    <div class="jc-card-subtle p-3 min-h-[150px] space-y-2 relative">
      <div class="text-[11px] jc-muted mb-1">📜 我的程序拼装区（自上而下依次执行）</div>
      <div v-if="!chosen.length" class="text-xs jc-muted py-6 text-center border border-dashed rounded-lg" style="border-color: var(--border-color);">
        点击下方「待选积木池」中的代码块加入此处
      </div>
      <TransitionGroup name="list-block" tag="div" class="space-y-2 relative">
        <div
          v-for="(b, idx) in chosen"
          :key="b.id"
          class="flex items-center gap-2 p-2 rounded-lg border font-mono text-xs"
          :class="b.distractor ? 'bg-rose-500/10 border-rose-500/40' : 'bg-slate-900/75 border-slate-700 text-slate-100'"
          :style="{ marginLeft: `${Math.min(3, Math.max(0, b.indent - 1)) * 14}px` }"
        >
          <span class="text-[10px] jc-muted w-4">{{ idx + 1 }}</span>
          <div class="flex-1 overflow-x-auto whitespace-pre">
            <template v-if="b.blankAnswer !== null && splitBlank(b.display)">
              <span>{{ splitBlank(b.display)![0] }}</span>
              <input
                v-model="b.blankVal"
                class="inline-block w-24 px-1.5 py-0.5 mx-0.5 rounded bg-amber-500/20 border border-amber-400 text-amber-200 focus:outline-none focus:ring-1 focus:ring-amber-300"
                :placeholder="showBlankHint && b.blankAnswer ? `提示: ${b.blankAnswer}` : '填入代码'"
              />
              <span>{{ splitBlank(b.display)![1] }}</span>
            </template>
            <template v-else>{{ b.display }}</template>
          </div>
          <button class="p-1 jc-muted hover:text-amber-400" title="上移" @click="moveBlock(idx, -1)"><ArrowUp class="w-3.5 h-3.5" /></button>
          <button class="p-1 jc-muted hover:text-amber-400" title="下移" @click="moveBlock(idx, 1)"><ArrowDown class="w-3.5 h-3.5" /></button>
          <button class="p-1 jc-muted hover:text-rose-400" title="移除" @click="removeBlock(idx)"><Trash2 class="w-3.5 h-3.5" /></button>
        </div>
      </TransitionGroup>
    </div>

    <!-- Pool -->
    <div class="jc-card-subtle p-3 space-y-1.5">
      <div class="text-[11px] jc-muted mb-1">🧩 待选积木池（注意避开干扰项）</div>
      <div class="flex flex-wrap gap-2">
        <button
          v-for="b in pool"
          :key="b.id"
          class="flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg border font-mono text-xs text-left transition-all hover:border-amber-400 hover:-translate-y-0.5"
          style="background-color: var(--bg-surface); border-color: var(--border-color);"
          @click="addBlock(b)"
        >
          <Plus class="w-3.5 h-3.5 text-emerald-400 shrink-0" />
          <span>{{ b.display }}</span>
        </button>
      </div>
    </div>

    <button class="w-full jc-btn-primary py-2.5 text-sm" :disabled="!chosen.length" @click="assembleAndRun">
      ▶ 拼装并交由本机 JDK 27 编译运行
    </button>
  </div>
</template>
