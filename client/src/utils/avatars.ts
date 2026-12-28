export interface HeroProfile {
  file: string
  name: string
  title: string
  accent: string
}

export const DEFAULT_AVATAR = 'char_whale.png'
export const BOSS_AVATAR = 'boss_dragon.png'
export const BOSS_NAME = '编译魔 · 白龙'

export const HERO_PROFILES: HeroProfile[] = [
  { file: 'char_whale.png', name: '大肥鱼', title: '爱吃白饭', accent: '#0A84FF' },
  { file: 'char_daisy.png', name: '克劳德', title: '宗门圣女', accent: '#FF9F0A' },
  { file: 'char_starcat.png', name: '哈基米', title: '富家千金', accent: '#A855F7' },
  { file: 'char_zmaid.png', name: 'GLM', title: '总是犯困', accent: '#3B82F6' },
  { file: 'char_fan.png', name: '千问', title: '大小姐', accent: '#2563EB' },
  { file: 'char_flute.png', name: 'KIMI', title: '月之暗面', accent: '#64D2FF' },
]

const VALID_HERO_FILES = new Set(HERO_PROFILES.map(h => h.file))

export function normalizeHeroAvatar(avatar?: string | null): string {
  if (avatar && VALID_HERO_FILES.has(avatar)) return avatar
  return DEFAULT_AVATAR
}

export function heroAvatarUrl(avatar?: string | null): string {
  return `/mobile-art/characters/${normalizeHeroAvatar(avatar)}`
}

export const BOSS_AVATAR_URL = `/mobile-art/characters/${BOSS_AVATAR}`
export const ARENA_BANNER_URL = '/mobile-art/banners/arena_banner.png'

export const ENEMY_AVATAR_URLS: Record<string, string> = {
  slime: '/mobile-art/enemies/enemy_slime.png',
  golem: '/mobile-art/enemies/enemy_golem.png',
  knight: '/mobile-art/enemies/enemy_knight.png',
  boss: BOSS_AVATAR_URL,
}
