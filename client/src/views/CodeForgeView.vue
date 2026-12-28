<script setup lang="ts">
import { ref, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { CheckCircle2, XCircle, Monitor, FolderTree, Database, Terminal, Blocks, Code2, FileCode, Lightbulb, BookOpen } from 'lucide-vue-next'
import { useGameStore } from '../stores/gameStore'
import type { LabItem, ErrorDiagnostic } from '../types'
import MonacoJavaEditor from '../components/MonacoJavaEditor.vue'
import FadedParsons from '../components/FadedParsons.vue'
import ErrorDiagnosticPanel from '../components/ErrorDiagnosticPanel.vue'
import { sfx } from '../utils/sfx'

const store = useGameStore()
const route = useRoute()
const router = useRouter()

const labs = ref<LabItem[]>([])
const lab = ref<LabItem | null>(null)
const tier = ref<1 | 2 | 3>(2)
const code = ref('')
const stdin = ref('')
const running = ref(false)
const result = ref<any>(null)
const diagnostic = ref<ErrorDiagnostic | null>(null)
const showHints = ref(false)
const showExplanation = ref(false)

async function loadLabs() {
  labs.value = await fetch('/api/labs').then(r => r.json())
  const id = String(route.params.labId || 'lab-1-1')
  lab.value = labs.value.find(l => l.id === id) || labs.value[0] || null
  if (lab.value) {
    stdin.value = lab.value.stdin || ''
    applyTier(tier.value)
    result.value = null
    diagnostic.value = null
    showHints.value = false
    showExplanation.value = false
  }
}

function applyTier(t: 1 | 2 | 3) {
  tier.value = t
  if (!lab.value) return
  if (t === 2) code.value = lab.value.progress?.last_code || lab.value.skeletonCode || lab.value.solutionCode
  if (t === 3) code.value = `public class ${lab.value.mainClass} {\n    public static void main(String[] args) {\n        // 考场白板模式：请独立写出完整代码\n    }\n}\n`
}

onMounted(loadLabs)
watch(() => route.params.labId, loadLabs)

async function runCode(customCode?: string, launchDesktop = false) {
  if (!lab.value || running.value) return
  running.value = true
  diagnostic.value = null
  sfx.compileRun()
  const submitCode = customCode ?? code.value
  if (customCode) code.value = customCode

  try {
    const res = await fetch('/api/judge', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        mode: lab.value.mode,
        labId: lab.value.id,
        code: submitCode,
        stdin: stdin.value,
        tier: tier.value,
        launchDesktop,
      }),
    }).then(r => r.json())
    result.value = res
    diagnostic.value = res.diagnostic || null
    if (res.reward) store.syncReward(res.reward)
    if (res.passed) {
      sfx.victory()
      await store.fetchCurriculum()
    } else if (res.diagnostic) {
      sfx.error()
    }
  } finally {
    running.value = false
  }
}
</script>

<template>
  <div v-if="lab" class="space-y-4">
    <div class="jc-card p-4 flex flex-wrap items-center justify-between gap-3">
      <div>
        <div class="flex items-center gap-2">
          <span class="px-2 py-0.5 rounded bg-sky-500/20 text-sky-400 text-xs font-bold">
            {{ lab.isExtension ? '拓展实训' : `单元 ${lab.unitId}` }}
          </span>
          <span class="text-xs jc-muted">{{ lab.mode === 'io_sandbox' ? '虚拟文件系统沙箱' : lab.mode === 'jdbc_sandbox' ? 'H2-MySQL 内嵌库' : lab.mode === 'swing_sandbox' ? 'Swing 界面检验器' : 'JDK 27 控制台/OOP' }}</span>
        </div>
        <h1 class="font-extrabold text-lg mt-0.5">{{ lab.title }}</h1>
      </div>

      <select
        class="jc-btn-secondary px-3 py-1.5 text-xs bg-transparent max-w-xs"
        :value="lab.id"
        @change="router.push(`/forge/${($event.target as HTMLSelectElement).value}`)"
      >
        <option v-for="item in labs" :key="item.id" :value="item.id" class="bg-slate-900 text-slate-100">
          {{ item.progress?.passed ? '✅' : '🔨' }} {{ item.title }}
        </option>
      </select>
    </div>

    <div class="grid grid-cols-1 lg:grid-cols-12 gap-4">
      <!-- Left: Prompt + 3-Tier Editor -->
      <div class="lg:col-span-7 space-y-3">
        <div class="jc-card p-4 text-sm leading-relaxed space-y-2.5">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <div class="font-bold text-amber-400 text-xs">📜 实训任务要求</div>
            <div class="flex items-center gap-1.5">
              <button
                v-if="lab.hints?.length"
                class="jc-btn-secondary px-2.5 py-1 text-xs flex items-center gap-1 text-amber-400"
                @click="showHints = !showHints"
              >
                <Lightbulb class="w-3.5 h-3.5" /> {{ showHints ? '收起引导' : '解题引导' }}
              </button>
              <button
                v-if="lab.explanation"
                class="jc-btn-secondary px-2.5 py-1 text-xs flex items-center gap-1 text-sky-400"
                @click="showExplanation = !showExplanation"
              >
                <BookOpen class="w-3.5 h-3.5" /> {{ showExplanation ? '收起解析' : '做题解析' }}
              </button>
            </div>
          </div>
          <p class="whitespace-pre-line">{{ lab.prompt }}</p>
          <div v-if="showHints && lab.hints?.length" class="jc-card-subtle p-3 text-xs space-y-1.5 border border-amber-500/30 rounded-xl">
            <div class="font-bold text-amber-400">💡 解题引导</div>
            <div v-for="(h, i) in lab.hints" :key="i" class="text-amber-300/95 leading-relaxed">{{ i + 1 }}. {{ h }}</div>
          </div>
          <div v-if="showExplanation && lab.explanation" class="jc-card-subtle p-3 text-xs space-y-1 border border-sky-500/30 rounded-xl">
            <div class="font-bold text-sky-400">📘 做题解析</div>
            <p class="leading-relaxed whitespace-pre-line">{{ lab.explanation }}</p>
          </div>
        </div>

        <div class="jc-card p-4 space-y-3">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <div class="flex gap-1.5">
              <button class="px-2.5 py-1 rounded-lg text-xs font-bold flex items-center gap-1" :class="tier === 1 ? 'bg-amber-500 text-slate-950' : 'jc-btn-secondary'" @click="applyTier(1)">
                <Blocks class="w-3.5 h-3.5" /> Lv.1 学徒积木
              </button>
              <button class="px-2.5 py-1 rounded-lg text-xs font-bold flex items-center gap-1" :class="tier === 2 ? 'bg-amber-500 text-slate-950' : 'jc-btn-secondary'" @click="applyTier(2)">
                <Code2 class="w-3.5 h-3.5" /> Lv.2 骑士骨架
              </button>
              <button class="px-2.5 py-1 rounded-lg text-xs font-bold flex items-center gap-1" :class="tier === 3 ? 'bg-amber-500 text-slate-950' : 'jc-btn-secondary'" @click="applyTier(3)">
                <FileCode class="w-3.5 h-3.5" /> Lv.3 白板手写(1.5x XP)
              </button>
            </div>
            <button class="text-xs text-sky-400 hover:underline" @click="tier = 2; code = lab.solutionCode">载入参考源码</button>
          </div>

          <FadedParsons v-if="tier === 1" :parsons="lab.parsons" @run="(c) => runCode(c)" />
          <template v-else>
            <div class="h-[380px]">
              <MonacoJavaEditor v-model="code" :error-line="diagnostic?.line" @run="runCode()" />
            </div>

            <div class="flex flex-wrap items-center justify-between gap-2">
              <div class="flex items-center gap-2 text-xs flex-1 min-w-[200px]">
                <span class="jc-muted shrink-0">输入 stdin:</span>
                <input v-model="stdin" class="flex-1 px-2.5 py-1 rounded-lg jc-card-subtle font-mono text-xs focus:outline-none focus:border-amber-400" placeholder="可选：如 1221" />
              </div>
              <div class="flex items-center gap-2">
                <button
                  v-if="lab.mode === 'swing_sandbox'"
                  class="jc-btn-secondary px-3 py-2 text-xs flex items-center gap-1 text-amber-400"
                  @click="runCode(undefined, true)"
                >
                  <Monitor class="w-4 h-4" /> 在桌面弹出真实窗口
                </button>
                <button class="jc-btn-primary px-5 py-2 text-sm disabled:opacity-50" :disabled="running" @click="runCode()">
                  {{ running ? 'JDK 27 运行中...' : '▶ 编译运行判题' }}
                </button>
              </div>
            </div>
          </template>
        </div>
      </div>

      <!-- Right: Multi-Modal Results -->
      <div class="lg:col-span-5 space-y-3">
        <ErrorDiagnosticPanel v-if="diagnostic" :diagnostic="diagnostic" />

        <div class="jc-card p-4 space-y-3">
          <div class="font-bold text-sm flex items-center gap-2">
            <Terminal class="w-4 h-4 text-emerald-400" /> 执行与判题结果
            <span v-if="result?.elapsedMs" class="text-xs jc-muted font-normal ml-auto">{{ result.elapsedMs }} ms</span>
          </div>

          <div v-if="!result" class="text-xs jc-muted py-6 text-center">点击左侧「编译运行判题」，将调用本机 JDK 27 真实执行并检查。</div>

          <template v-else>
            <div v-if="result.checks?.length" class="space-y-1.5">
              <div
                v-for="(chk, ci) in result.checks"
                :key="ci"
                class="flex items-center gap-2 px-3 py-2 rounded-lg text-xs border"
                :class="chk.passed ? 'bg-emerald-500/10 border-emerald-500/30 text-emerald-300' : 'bg-rose-500/10 border-rose-500/30 text-rose-300'"
              >
                <CheckCircle2 v-if="chk.passed" class="w-4 h-4 shrink-0" />
                <XCircle v-else class="w-4 h-4 shrink-0" />
                <span>{{ chk.label }}</span>
              </div>
            </div>

            <div class="jc-card-subtle p-3">
              <div class="text-[11px] jc-muted mb-1">控制台输出 (stdout)</div>
              <pre class="font-mono text-xs text-emerald-300 whitespace-pre-wrap min-h-[40px]">{{ result.stdout || '(无输出)' }}</pre>
            </div>

            <!-- Unit 8 Virtual FS Diff -->
            <div v-if="result.afterTree" class="jc-card-subtle p-3 space-y-2">
              <div class="text-xs font-bold text-cyan-400 flex items-center gap-1.5">
                <FolderTree class="w-4 h-4" /> 虚拟文件系统快照（运行后）
              </div>
              <div class="space-y-1 max-h-48 overflow-y-auto font-mono text-[11px]">
                <div
                  v-for="node in result.afterTree"
                  :key="node.path"
                  class="flex items-center justify-between px-2 py-1 rounded"
                  :class="result.createdOrModified?.includes(node.path) ? 'bg-emerald-500/20 text-emerald-300 font-bold' : 'jc-muted'"
                >
                  <span>{{ node.type === 'dir' ? '📁' : '📄' }} {{ node.path }}</span>
                  <span v-if="node.type === 'file'">{{ node.size }}B {{ result.createdOrModified?.includes(node.path) ? 'NEW' : '' }}</span>
                </div>
              </div>
            </div>

            <!-- Unit 11 H2-MySQL Live Table -->
            <div v-if="result.jdbc?.afterRows" class="jc-card-subtle p-3 space-y-2">
              <div class="text-xs font-bold text-indigo-400 flex items-center gap-1.5">
                <Database class="w-4 h-4" /> ebook.book 实时数据表（运行后 {{ result.jdbc.afterRows.length }} 行）
              </div>
              <div class="overflow-x-auto">
                <table class="w-full text-[11px] font-mono">
                  <thead>
                    <tr class="text-left jc-muted border-b" style="border-color: var(--border-color);">
                      <th class="p-1">id</th><th class="p-1">name</th><th class="p-1">price</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="row in result.jdbc.afterRows" :key="row.id" class="border-b border-slate-700/40">
                      <td class="p-1">{{ row.id }}</td>
                      <td class="p-1">{{ row.name }}</td>
                      <td class="p-1 text-amber-400">¥{{ row.price }}</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </div>

            <!-- Unit 12 Swing Component Inspector -->
            <div v-if="result.swing?.components?.length" class="jc-card-subtle p-3 space-y-2">
              <div class="text-xs font-bold text-orange-400 flex items-center gap-1.5">
                <Monitor class="w-4 h-4" /> Swing 组件树检验（{{ result.swing.title || lab.mainClass }} · {{ result.swing.layout }}）
              </div>
              <div class="flex flex-wrap gap-1.5">
                <span
                  v-for="(cp, idx) in result.swing.components"
                  :key="idx"
                  class="px-2 py-1 rounded bg-slate-900/70 border border-slate-700 font-mono text-[11px]"
                >
                  {{ cp.kind }} <span v-if="cp.label" class="text-amber-300">[{{ cp.label }}]</span>
                  <span v-if="cp.listeners" class="text-emerald-400"> ⚡{{ cp.listeners }}</span>
                </span>
              </div>
            </div>
          </template>
        </div>
      </div>
    </div>
  </div>
</template>
