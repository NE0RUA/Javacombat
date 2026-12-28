export interface Profile {
  id: number
  name: string
  avatar: string
  level: number
  xp: number
  theme: 'dark' | 'light'
  sound: number
  onboarded: number
}

export interface MicroCard {
  id: string
  unitId?: number
  title: string
  examTag?: string
  diagramType: string
  plainExplain?: string
  bullets: string[]
  codeExample?: string
  trap: string
}

export interface FavoriteCardItem {
  cardId: string
  unitId: number
  unitTitle: string
  templeName: string
  badgeColor: string
  card: MicroCard
  createdAt: number
}

export interface WrongKpItem {
  kpId: string
  unitId: number
  unitTitle: string
  templeName: string
  badgeColor: string
  totalWrongCount: number
  wrongQuestionCount: number
  card: MicroCard
  questions: {
    id: string
    type: QuestionType
    stem: string
    options?: QuestionOption[]
    images?: string[]
    wrongCount: number
    answer: any
    explanation: string
  }[]
}

export interface CurriculumUnit {
  id: number
  slug: string
  title: string
  templeName: string
  badgeColor: string
  icon: string
  summary: string
  isExtension: boolean
  cards: MicroCard[]
  questionIds: string[]
  questionCount: number
  labIds: string[]
  arenaIds: string[]
  mastery: number
  doneQuestions: number
  doneLabs: number
  doneArenas: number
}

export interface QuestionOption {
  key: string
  text: string
}

export type QuestionType = 'mcq' | 'tf' | 'fill' | 'bug_hunt' | 'code_trace' | 'short_answer' | 'coding'

export interface Question {
  id: string
  source: string
  paperId: string
  type: QuestionType
  unitId: number
  stem: string
  codeSnippet?: string
  options: QuestionOption[]
  answer: any
  acceptedAnswers?: string[]
  keywords?: string[]
  images: string[]
  explanation: string
  variantGroupId: string
  isExtension: boolean
  kpId?: string
  kpTitle?: string
  progress?: any
}

export interface ParsonsBlock {
  id: string
  code: string
  display: string
  indent: number
  blankAnswer: string | null
  distractor: boolean
  reason?: string
}

export interface ParsonsData {
  blocks: ParsonsBlock[]
  distractors: ParsonsBlock[]
  wrapperPrefix?: string
  wrapperSuffix?: string
}

export interface LabItem {
  id: string
  unitId: number
  title: string
  sourceType: 'unit_lab' | 'exam' | 'extension'
  mode: 'console_oop' | 'io_sandbox' | 'jdbc_sandbox' | 'swing_sandbox'
  prompt: string
  images?: string[]
  mainClass: string
  referenceFiles: { filename: string; content: string }[]
  solutionCode: string
  skeletonCode: string
  parsons: ParsonsData
  stdin: string
  expectedContains: string[]
  hints?: string[]
  explanation?: string
  xp: number
  isExtension: boolean
  progress?: any
}

export interface ArenaLevel {
  id: string
  unitId: number
  order: number
  title: string
  subtitle: string
  difficulty: number
  xp: number
  optimalLines: number
  goal: string
  grid: string[]
  doors: { x: number; y: number; code: number }[]
  enemies: { x: number; y: number; name: string; hp: number; kind: string }[]
  hints: string[]
  explanation?: string
  starterCode: string
  solutionCode: string
  parsons: ParsonsData
  isExtension: boolean
  progress?: any
}

export interface ErrorDiagnostic {
  raw: string
  line: number | null
  title: string
  explanation: string
  fixHint: string
}

export interface PaperSummary {
  id: string
  title: string
  kind: 'exam' | 'unit_test'
  unitId?: number
  source: string
  durationMinutes: number
  questionIds: string[]
  questionCount: number
  hasImages: boolean
  bestAttempt?: { score: number; correct_count: number; total_questions: number; created_at: number } | null
}

export const TYPE_LABELS: Record<QuestionType, string> = {
  mcq: '单选',
  tf: '判断',
  fill: '填空',
  bug_hunt: '挑错',
  code_trace: '读程序',
  short_answer: '简答',
  coding: '编程',
}
