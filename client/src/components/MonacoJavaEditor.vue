<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import * as monaco from 'monaco-editor'
import EditorWorker from 'monaco-editor/esm/vs/editor/editor.worker?worker'
import { useGameStore } from '../stores/gameStore'

if (typeof self !== 'undefined' && !(self as any).MonacoEnvironment) {
  (self as any).MonacoEnvironment = {
    getWorker: () => new EditorWorker(),
  }
}

const props = defineProps<{
  modelValue: string
  errorLine?: number | null
  readonly?: boolean
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', v: string): void
  (e: 'run'): void
}>()

const store = useGameStore()
const el = ref<HTMLElement | null>(null)
let editor: monaco.editor.IStandaloneCodeEditor | null = null
let decos: monaco.editor.IEditorDecorationsCollection | null = null
let syncing = false

function resolveMonacoTheme(): string {
  return store.profile.theme === 'light' ? 'vs' : 'vs-dark'
}

onMounted(() => {
  if (!el.value) return
  editor = monaco.editor.create(el.value, {
    value: props.modelValue,
    language: 'java',
    theme: resolveMonacoTheme(),
    fontSize: 14,
    fontFamily: '"JetBrains Mono", "Cascadia Code", Consolas, monospace',
    minimap: { enabled: false },
    scrollBeyondLastLine: false,
    automaticLayout: true,
    tabSize: 4,
    readOnly: Boolean(props.readonly),
    roundedSelection: true,
    lineNumbersMinChars: 3,
    padding: { top: 12, bottom: 12 },
  })
  decos = editor.createDecorationsCollection()

  editor.onDidChangeModelContent(() => {
    if (syncing || !editor) return
    emit('update:modelValue', editor.getValue())
  })

  editor.addCommand(monaco.KeyMod.CtrlCmd | monaco.KeyCode.Enter, () => {
    emit('run')
  })
})

watch(() => store.profile.theme, () => {
  monaco.editor.setTheme(resolveMonacoTheme())
})

watch(() => props.modelValue, (val) => {
  if (!editor || val === editor.getValue()) return
  syncing = true
  editor.setValue(val)
  syncing = false
})

watch(() => props.errorLine, (line) => {
  if (!decos) return
  if (!line || line < 1) {
    decos.set([])
    return
  }
  decos.set([{
    range: new monaco.Range(line, 1, line, 1),
    options: {
      isWholeLine: true,
      className: 'jc-error-line',
      glyphMarginClassName: 'jc-error-glyph',
    },
  }])
  editor?.revealLineInCenter(line)
})

function insertSnippet(snippet: string) {
  if (!editor) return
  const pos = editor.getPosition()
  if (!pos) return
  editor.executeEdits('snippet', [{
    range: new monaco.Range(pos.lineNumber, pos.column, pos.lineNumber, pos.column),
    text: snippet,
  }])
  editor.focus()
}

defineExpose({ insertSnippet })

onBeforeUnmount(() => {
  editor?.dispose()
})
</script>

<template>
  <div ref="el" class="w-full h-full min-h-[280px] rounded-xl overflow-hidden border" style="border-color: var(--border-color);" />
</template>

<style>
.jc-error-line {
  background: rgba(239, 68, 68, 0.22) !important;
  border-left: 3px solid #ef4444;
}
</style>
