import { DEFAULT_AVATAR, normalizeHeroAvatar } from '../utils/avatars'
import { defineStore } from 'pinia'
import { ref } from 'vue'
import type { CurriculumUnit, Profile } from '../types'
import { sfx, setSfxEnabled } from '../utils/sfx'
import { applyHieTheme, getInitialTheme, type HieTheme } from '../utils/hieMotion'

export const useGameStore = defineStore('game', () => {
  const profile = ref<Profile>({
    id: 1,
    name: '见习魔导士',
    avatar: DEFAULT_AVATAR,
    level: 1,
    xp: 0,
    theme: getInitialTheme(),
    sound: 1,
    onboarded: 0,
  })
  const dueCount = ref(0)
  const readiness = ref(0)
  const totalQuestions = ref(0)
  const labsPassed = ref(0)
  const arenasPassed = ref(0)
  const mainline = ref<CurriculumUnit[]>([])
  const extensions = ref<CurriculumUnit[]>([])
  const favoriteCardIds = ref<string[]>([])
  const loaded = ref(false)
  const toast = ref<{ text: string; kind: 'ok' | 'info' | 'xp' } | null>(null)

  function showToast(text: string, kind: 'ok' | 'info' | 'xp' = 'info') {
    toast.value = { text, kind }
    setTimeout(() => {
      if (toast.value?.text === text) toast.value = null
    }, 2800)
  }

  async function bootstrap() {
    const data = await fetch('/api/bootstrap').then(r => r.json())
    const serverTheme: HieTheme = data.profile?.theme === 'light' ? 'light' : 'dark'
    profile.value = {
      ...data.profile,
      theme: serverTheme,
      avatar: normalizeHeroAvatar(data.profile?.avatar),
    }
    dueCount.value = data.dueCount
    readiness.value = data.readiness
    totalQuestions.value = data.totalQuestions
    labsPassed.value = data.labsPassed
    arenasPassed.value = data.arenasPassed
    favoriteCardIds.value = data.favoriteCardIds || []
    document.documentElement.classList.remove('theme-paper')
    applyHieTheme(serverTheme, false)
    setSfxEnabled(Boolean(data.profile.sound))
    loaded.value = true
  }

  async function fetchCurriculum() {
    const data = await fetch('/api/curriculum').then(r => r.json())
    mainline.value = data.mainline
    extensions.value = data.extensions
    readiness.value = data.overallReadiness
  }

  async function updateProfile(patch: Partial<Pick<Profile, 'name' | 'avatar' | 'theme' | 'sound' | 'onboarded'>>) {
    const next = await fetch('/api/profile', {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(patch),
    }).then(r => r.json())
    profile.value = {
      ...next,
      theme: next.theme === 'light' ? 'light' : 'dark',
      avatar: normalizeHeroAvatar(next.avatar),
    }
    applyHieTheme(profile.value.theme, false)
    setSfxEnabled(Boolean(next.sound))
  }

  async function toggleTheme() {
    const next: HieTheme = profile.value.theme === 'light' ? 'dark' : 'light'
    profile.value.theme = next
    applyHieTheme(next, true)
    sfx.click()
    try {
      await updateProfile({ theme: next })
    } catch { /* keep local preference if offline */ }
  }

  function syncReward(reward: { xp: number; level: number; leveledUp: boolean; gained: number } | null | undefined) {
    if (!reward) return
    profile.value.xp = reward.xp
    profile.value.level = reward.level
    if (reward.leveledUp) {
      sfx.levelUp()
      showToast(`升级了！Lv.${reward.level} (+${reward.gained} XP)`, 'xp')
    } else if (reward.gained > 0) {
      showToast(`+${reward.gained} XP`, 'xp')
    }
  }

  function isCardFavorited(cardId: string | undefined) {
    return Boolean(cardId && favoriteCardIds.value.includes(cardId))
  }

  async function toggleFavoriteCard(cardId: string, unitId: number) {
    const res = await fetch('/api/favorites/cards/toggle', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ cardId, unitId }),
    }).then(r => r.json())
    if (res.ok) {
      favoriteCardIds.value = res.favoriteCardIds || []
      showToast(res.favorited ? '已收藏到「封印魔典」' : '已取消收藏', res.favorited ? 'ok' : 'info')
    }
    return res
  }

  return {
    profile, dueCount, readiness, totalQuestions, labsPassed, arenasPassed,
    mainline, extensions, favoriteCardIds, loaded, toast,
    bootstrap, fetchCurriculum, updateProfile, toggleTheme, syncReward, showToast,
    isCardFavorited, toggleFavoriteCard,
  }
})
