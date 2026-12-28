<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import type { ArenaLevel } from '../types'
import { heroAvatarUrl, ENEMY_AVATAR_URLS } from '../utils/avatars'

export interface ArenaAnimEvent {
  seq: number
  type: string
  x: number
  y: number
  detail: string
}

interface Particle {
  x: number; y: number
  vx: number; vy: number
  life: number; maxLife: number
  size: number; color: string
  gravity?: number
  shape?: 'circle' | 'rect' | 'diamond'
  rot?: number; vrot?: number
}
interface Slash { x: number; y: number; angle: number; life: number; maxLife: number; color: string; radius: number }
interface Ring { x: number; y: number; life: number; maxLife: number; maxR: number; color: string }
interface Popup { x: number; y: number; text: string; color: string; life: number; maxLife: number }
interface AfterImage { x: number; y: number; alpha: number }
interface Firefly { x: number; y: number; r: number; speed: number; phase: number; color: string }

const props = withDefaults(defineProps<{
  level: ArenaLevel
  heroAvatar: string
  heroPos: { x: number; y: number }
  collectedGems: Set<string>
  openedDoors: Set<string>
  defeatedEnemies: Set<string>
  speech: string
  effectText?: string
  companionName?: string
  lastEvent?: ArenaAnimEvent | null
  passed?: boolean
  enemiesHp?: Record<string, number>
}>(), {
  effectText: '',
  companionName: '',
  lastEvent: null,
  passed: false,
  enemiesHp: () => ({}),
})

const canvas = ref<HTMLCanvasElement | null>(null)
const heroImg = new Image()
const enemyImgs: Record<string, HTMLImageElement> = {}
for (const [k, url] of Object.entries(ENEMY_AVATAR_URLS)) {
  const img = new Image()
  img.src = url
  enemyImgs[k] = img
}
let rafId = 0
let lastTs = 0
let clock = 0
let tileSize = 64

let startX = 0, startY = 0
let renderX = 0, renderY = 0
let targetX = 0, targetY = 0
let facingAngle = 0
let moveT = 1
const MOVE_DUR = 0.25
let lungeX = 0, lungeY = 0, lungeLife = 0
let squashTimer = 0
let shakeTime = 0
let shakeMag = 0
let portalAngle = 0
let confettiFired = false
let afterImageCooldown = 0
let speechScale = 0
let lastSpeech = ''

let particles: Particle[] = []
let slashes: Slash[] = []
let rings: Ring[] = []
let popups: Popup[] = []
let afterImages: AfterImage[] = []
let fireflies: Firefly[] = []

const CONFETTI_COLORS = ['#fbbf24', '#38bdf8', '#10b981', '#f472b6', '#a78bfa', '#fb923c', '#f8fafc']

function initFireflies(cw: number, ch: number) {
  fireflies = Array.from({ length: 14 }, (_, i) => ({
    x: Math.random() * cw,
    y: Math.random() * ch,
    r: 1.4 + Math.random() * 2.2,
    speed: 8 + Math.random() * 14,
    phase: Math.random() * Math.PI * 2,
    color: i % 3 === 0 ? '#fde047' : (i % 3 === 1 ? '#7dd3fc' : '#6ee7b7'),
  }))
}

function gridCenter(gx: number, gy: number) {
  return { x: gx * tileSize + tileSize / 2, y: gy * tileSize + tileSize / 2 }
}
function easeOutCubic(t: number) { return 1 - Math.pow(1 - t, 3) }

function snapHero(pos: { x: number; y: number }) {
  startX = renderX = targetX = pos.x
  startY = renderY = targetY = pos.y
  moveT = 1
  afterImages = []
}

function spawnBurst(cx: number, cy: number, count: number, colors: string[], speed = 135, gravity = 180, shape: Particle['shape'] = 'circle') {
  for (let i = 0; i < count; i++) {
    const a = (Math.PI * 2 * i) / count + (Math.random() - 0.5) * 0.5
    const s = speed * (0.45 + Math.random() * 0.85)
    particles.push({
      x: cx, y: cy,
      vx: Math.cos(a) * s,
      vy: Math.sin(a) * s - (gravity > 0 ? 40 : 0),
      life: 0, maxLife: 0.45 + Math.random() * 0.4,
      size: 2.5 + Math.random() * 3.5,
      color: colors[i % colors.length],
      gravity, shape,
      rot: Math.random() * Math.PI,
      vrot: (Math.random() - 0.5) * 9,
    })
  }
}

function fireConfetti() {
  const c = canvas.value
  if (!c) return
  const dpr = Math.min(2, window.devicePixelRatio || 1)
  const cw = c.width / dpr
  const ch = c.height / dpr
  for (let i = 0; i < 65; i++) {
    particles.push({
      x: cw * (0.1 + Math.random() * 0.8),
      y: ch * (0.08 + Math.random() * 0.25),
      vx: (Math.random() - 0.5) * 260,
      vy: -130 - Math.random() * 140,
      life: 0, maxLife: 1.0 + Math.random() * 0.85,
      size: 4 + Math.random() * 4.5,
      color: CONFETTI_COLORS[i % CONFETTI_COLORS.length],
      gravity: 340, shape: 'rect',
      rot: Math.random() * Math.PI,
      vrot: (Math.random() - 0.5) * 14,
    })
  }
  popups.push({ x: cw / 2, y: ch * 0.4, text: '🎉 通关!', color: '#fde047', life: 0, maxLife: 1.4 })
}

function handleEvent(ev: ArenaAnimEvent | null | undefined) {
  if (!ev) return
  const c = gridCenter(ev.x, ev.y)
  const hc = gridCenter(renderX, renderY)

  if (ev.type === 'spawn') {
    snapHero({ x: ev.x, y: ev.y })
    rings.push({ x: c.x, y: c.y, life: 0, maxLife: 0.58, maxR: tileSize * 0.85, color: '#38bdf8' })
    spawnBurst(c.x, c.y, 14, ['#38bdf8', '#fbbf24', '#e0f2fe'], 100, 0, 'diamond')
  } else if (ev.type === 'gem') {
    spawnBurst(c.x, c.y, 18, ['#38bdf8', '#7dd3fc', '#fde047', '#ffffff'], 135, 70, 'diamond')
    rings.push({ x: c.x, y: c.y, life: 0, maxLife: 0.48, maxR: tileSize * 0.78, color: '#38bdf8' })
    popups.push({ x: c.x, y: c.y - tileSize * 0.3, text: '+1 💎', color: '#7dd3fc', life: 0, maxLife: 0.9 })
  } else if (ev.type === 'attack' || ev.type === 'kill') {
    const dx = ev.x - renderX
    const dy = ev.y - renderY
    const angle = Math.atan2(dy || 0, dx || 1)
    facingAngle = angle
    lungeX = Math.cos(angle) * tileSize * 0.36
    lungeY = Math.sin(angle) * tileSize * 0.36
    lungeLife = 0.24
    const isKill = ev.type === 'kill'
    slashes.push({ x: c.x, y: c.y, angle, life: 0, maxLife: 0.28, color: isKill ? '#fde047' : '#38bdf8', radius: tileSize * 0.6 })
    spawnBurst(c.x, c.y, isKill ? 26 : 16, isKill ? ['#fbbf24', '#ef4444', '#fde047', '#fb923c'] : ['#fbbf24', '#f8fafc', '#fb923c'], isKill ? 200 : 145, 200, 'circle')
    shakeTime = isKill ? 0.28 : 0.16
    shakeMag = isKill ? 6.5 : 3.5
    popups.push({ x: c.x, y: c.y - tileSize * 0.35, text: isKill ? '💥 KO!' : '⚔️ -1', color: isKill ? '#fde047' : '#f87171', life: 0, maxLife: 0.9 })
    if (isKill) rings.push({ x: c.x, y: c.y, life: 0, maxLife: 0.55, maxR: tileSize * 0.98, color: '#fbbf24' })
  } else if (ev.type === 'unlock') {
    spawnBurst(c.x, c.y, 22, ['#fbbf24', '#f59e0b', '#fef3c7', '#b45309'], 165, 240, 'rect')
    rings.push({ x: c.x, y: c.y, life: 0, maxLife: 0.6, maxR: tileSize * 0.92, color: '#f59e0b' })
    shakeTime = 0.16
    shakeMag = 3
    popups.push({ x: c.x, y: c.y - tileSize * 0.3, text: '🔓 解锁!', color: '#fde047', life: 0, maxLife: 0.95 })
  } else if (ev.type === 'summon') {
    const isIce = String(ev.detail).toLowerCase().includes('ice') || String(ev.detail).includes('冰')
    const col = isIce ? '#38bdf8' : '#f97316'
    const cols = isIce ? ['#38bdf8', '#e0f2fe', '#67e8f9'] : ['#f97316', '#fde047', '#ef4444']
    rings.push({ x: hc.x, y: hc.y, life: 0, maxLife: 0.7, maxR: tileSize * 1.15, color: col })
    spawnBurst(hc.x, hc.y, 26, cols, 160, -65, 'diamond')
    popups.push({ x: hc.x, y: hc.y - tileSize * 0.48, text: isIce ? '❄️ 冰霜法阵!' : '🔥 烈焰法阵!', color: col, life: 0, maxLife: 1.05 })
  } else if (ev.type === 'blocked' || ev.type === 'error') {
    const dx = ev.x - renderX
    const dy = ev.y - renderY
    lungeX = Math.sign(dx || 1) * tileSize * 0.16
    lungeY = Math.sign(dy) * tileSize * 0.16
    lungeLife = 0.18
    spawnBurst(c.x, c.y, 12, ['#ef4444', '#fca5a5', '#f59e0b'], 115, 120, 'circle')
    shakeTime = 0.24
    shakeMag = 4.5
    popups.push({ x: c.x, y: c.y - tileSize * 0.3, text: '⚠️ 受阻!', color: '#fca5a5', life: 0, maxLife: 0.75 })
  }
}

watch(() => props.heroAvatar, (av) => { heroImg.src = heroAvatarUrl(av) }, { immediate: true })
watch(() => props.level?.id, () => {
  particles = []; slashes = []; rings = []; popups = []; afterImages = []
  confettiFired = false
  snapHero(props.heroPos)
})
watch(() => [props.heroPos.x, props.heroPos.y], ([nx, ny]) => {
  if (Math.abs(nx - targetX) > 2 || Math.abs(ny - targetY) > 2) {
    snapHero({ x: nx, y: ny })
  } else if (nx !== targetX || ny !== targetY) {
    facingAngle = Math.atan2(ny - targetY, nx - targetX)
    startX = renderX
    startY = renderY
    targetX = nx
    targetY = ny
    moveT = 0
  }
})
watch(() => props.lastEvent?.seq, () => handleEvent(props.lastEvent))
watch(() => props.passed, (val) => {
  if (val && !confettiFired) { confettiFired = true; fireConfetti() }
  else if (!val) { confettiFired = false }
})

function updateAndRender(ts: number) {
  const dt = lastTs ? Math.min(0.05, (ts - lastTs) / 1000) : 0.016
  lastTs = ts
  clock += dt
  portalAngle += dt * 2.1

  if (props.speech && props.speech !== lastSpeech) {
    lastSpeech = props.speech
    speechScale = 0.2
  } else if (!props.speech) {
    lastSpeech = ''
  }
  if (props.speech && speechScale < 1) {
    speechScale = Math.min(1, speechScale + dt * 5.5)
  }

  if (moveT < 1) {
    moveT = Math.min(1, moveT + dt / MOVE_DUR)
    const e = easeOutCubic(moveT)
    renderX = startX + (targetX - startX) * e
    renderY = startY + (targetY - startY) * e
    afterImageCooldown -= dt
    if (afterImageCooldown <= 0) {
      afterImages.push({ x: renderX, y: renderY, alpha: 0.42 })
      if (afterImages.length > 4) afterImages.shift()
      afterImageCooldown = 0.045
    }
    if (moveT === 1) {
      squashTimer = 0.18
      const lc = gridCenter(renderX, renderY)
      rings.push({ x: lc.x, y: lc.y + tileSize * 0.24, life: 0, maxLife: 0.32, maxR: tileSize * 0.42, color: 'rgba(251,191,36,0.6)' })
    }
  }
  afterImages.forEach(a => { a.alpha -= dt * 1.9 })
  afterImages = afterImages.filter(a => a.alpha > 0.02)

  if (squashTimer > 0) squashTimer = Math.max(0, squashTimer - dt)
  if (lungeLife > 0) lungeLife = Math.max(0, lungeLife - dt)
  if (shakeTime > 0) shakeTime = Math.max(0, shakeTime - dt)

  particles.forEach(p => {
    p.life += dt; p.x += p.vx * dt; p.y += p.vy * dt
    if (p.gravity) p.vy += p.gravity * dt
    if (p.rot !== undefined && p.vrot) p.rot += p.vrot * dt
  })
  particles = particles.filter(p => p.life < p.maxLife)
  slashes.forEach(s => { s.life += dt }); slashes = slashes.filter(s => s.life < s.maxLife)
  rings.forEach(r => { r.life += dt }); rings = rings.filter(r => r.life < r.maxLife)
  popups.forEach(p => { p.life += dt; p.y -= 40 * dt }); popups = popups.filter(p => p.life < p.maxLife)

  draw(dt)
  rafId = requestAnimationFrame(updateAndRender)
}

function draw(dt: number) {
  const c = canvas.value
  if (!c || !props.level) return
  const rows = props.level.grid
  const h = rows.length
  const w = rows[0].length
  tileSize = Math.min(76, Math.floor(580 / w), Math.floor(340 / h))
  const cw = w * tileSize
  const ch = h * tileSize
  const dpr = Math.min(2, window.devicePixelRatio || 1)
  if (c.width !== Math.round(cw * dpr) || c.height !== Math.round(ch * dpr)) {
    c.width = Math.round(cw * dpr)
    c.height = Math.round(ch * dpr)
    c.style.width = `${cw}px`
    c.style.height = `${ch}px`
    initFireflies(cw, ch)
  }
  const ctx = c.getContext('2d')
  if (!ctx) return

  ctx.save()
  ctx.scale(dpr, dpr)
  if (shakeTime > 0) {
    const k = shakeTime * 4
    ctx.translate((Math.random() - 0.5) * shakeMag * k, (Math.random() - 0.5) * shakeMag * k)
  }

  // Tiles
  for (let y = 0; y < h; y++) {
    for (let x = 0; x < w; x++) {
      const cell = rows[y][x]
      const px = x * tileSize
      const py = y * tileSize
      if (cell === '#') {
        ctx.fillStyle = '#0f172a'
        ctx.fillRect(px, py, tileSize, tileSize)
        const wg = ctx.createLinearGradient(px, py, px, py + tileSize)
        wg.addColorStop(0, '#475569')
        wg.addColorStop(0.75, '#1e293b')
        wg.addColorStop(1, '#0f172a')
        ctx.fillStyle = wg
        ctx.beginPath()
        ctx.roundRect(px + 2, py + 2, tileSize - 4, tileSize - 6, 6)
        ctx.fill()
        ctx.strokeStyle = 'rgba(255,255,255,0.08)'
        ctx.lineWidth = 1
        ctx.stroke()
      } else {
        ctx.fillStyle = (x + y) % 2 === 0 ? '#0d1526' : '#121d33'
        ctx.fillRect(px, py, tileSize, tileSize)
        ctx.strokeStyle = 'rgba(148,163,184,0.1)'
        ctx.lineWidth = 1
        ctx.strokeRect(px, py, tileSize, tileSize)
      }

      if (cell === 'G') {
        const cx = px + tileSize / 2
        const cy = py + tileSize / 2
        const pulse = 1 + Math.sin(clock * 4) * 0.09
        const grad = ctx.createRadialGradient(cx, cy, 4, cx, cy, tileSize * 0.5 * pulse)
        grad.addColorStop(0, '#fef08a')
        grad.addColorStop(0.45, 'rgba(245,158,11,0.72)')
        grad.addColorStop(1, 'rgba(245,158,11,0)')
        ctx.fillStyle = grad
        ctx.beginPath()
        ctx.arc(cx, cy, tileSize * 0.5 * pulse, 0, Math.PI * 2)
        ctx.fill()

        ctx.save()
        ctx.translate(cx, cy)
        ctx.rotate(portalAngle)
        ctx.strokeStyle = 'rgba(254, 240, 138, 0.9)'
        ctx.lineWidth = 2.2
        ctx.setLineDash([7, 5])
        ctx.beginPath()
        ctx.arc(0, 0, tileSize * 0.35, 0, Math.PI * 2)
        ctx.stroke()
        ctx.rotate(-portalAngle * 2.3)
        ctx.strokeStyle = 'rgba(56, 189, 248, 0.8)'
        ctx.setLineDash([4, 4])
        ctx.beginPath()
        ctx.arc(0, 0, tileSize * 0.24, 0, Math.PI * 2)
        ctx.stroke()
        ctx.restore()

        ctx.font = `${Math.round(tileSize * 0.38)}px sans-serif`
        ctx.textAlign = 'center'
        ctx.textBaseline = 'middle'
        ctx.fillText('🚪', cx, cy + 2)
      }

      const k = `${x},${y}`
      if (cell === '*' && !props.collectedGems.has(k)) {
        const cx = px + tileSize / 2
        const bob = Math.sin(clock * 3.8 + x * 1.1) * 5
        const cy = py + tileSize / 2 + bob

        ctx.fillStyle = 'rgba(0,0,0,0.36)'
        ctx.beginPath()
        ctx.ellipse(cx, py + tileSize * 0.78, tileSize * 0.16, tileSize * 0.06, 0, 0, Math.PI * 2)
        ctx.fill()

        const glow = ctx.createRadialGradient(cx, cy, 2, cx, cy, tileSize * 0.38)
        glow.addColorStop(0, 'rgba(56,189,248,0.65)')
        glow.addColorStop(1, 'rgba(56,189,248,0)')
        ctx.fillStyle = glow
        ctx.beginPath()
        ctx.arc(cx, cy, tileSize * 0.38, 0, Math.PI * 2)
        ctx.fill()

        ctx.fillStyle = '#38bdf8'
        ctx.beginPath()
        ctx.moveTo(cx, cy - tileSize * 0.22)
        ctx.lineTo(cx + tileSize * 0.18, cy)
        ctx.lineTo(cx, cy + tileSize * 0.22)
        ctx.lineTo(cx - tileSize * 0.18, cy)
        ctx.closePath()
        ctx.fill()
        ctx.strokeStyle = '#e0f2fe'
        ctx.lineWidth = 2
        ctx.stroke()

        const tw = Math.max(0, Math.sin(clock * 5.2 + x * 2))
        if (tw > 0.55) {
          ctx.fillStyle = `rgba(255,255,255,${tw})`
          ctx.beginPath()
          ctx.arc(cx - tileSize * 0.06, cy - tileSize * 0.08, 2.8 * tw, 0, Math.PI * 2)
          ctx.fill()
        }
      }

      const door = props.level.doors.find(d => d.x === x && d.y === y)
      if (door && !props.openedDoors.has(k)) {
        const dg = ctx.createLinearGradient(px, py, px + tileSize, py + tileSize)
        dg.addColorStop(0, '#b45309')
        dg.addColorStop(0.5, '#78350f')
        dg.addColorStop(1, '#92400e')
        ctx.fillStyle = dg
        ctx.beginPath()
        ctx.roundRect(px + 6, py + 4, tileSize - 12, tileSize - 8, 7)
        ctx.fill()
        ctx.strokeStyle = `rgba(251,191,36,${0.72 + Math.sin(clock * 4) * 0.28})`
        ctx.lineWidth = 2.5
        ctx.stroke()
        ctx.fillStyle = '#fef3c7'
        ctx.font = 'bold 12px monospace'
        ctx.textAlign = 'center'
        ctx.textBaseline = 'middle'
        ctx.fillText(String(door.code), px + tileSize / 2, py + tileSize / 2)
      }
    }
  }

  // Ambient floating fireflies
  for (const f of fireflies) {
    f.y -= f.speed * dt
    f.x += Math.sin(clock * 1.4 + f.phase) * 8 * dt
    if (f.y < -6) { f.y = ch + 6; f.x = Math.random() * cw }
    const alpha = 0.2 + 0.4 * Math.abs(Math.sin(clock * 2.1 + f.phase))
    ctx.save()
    ctx.globalAlpha = alpha
    ctx.fillStyle = f.color
    ctx.beginPath()
    ctx.arc(f.x, f.y, f.r, 0, Math.PI * 2)
    ctx.fill()
    ctx.restore()
  }

  // Shockwave Rings
  for (const r of rings) {
    const t = r.life / r.maxLife
    ctx.save()
    ctx.strokeStyle = r.color
    ctx.globalAlpha = 1 - t
    ctx.lineWidth = 3.5 * (1 - t * 0.65)
    ctx.beginPath()
    ctx.arc(r.x, r.y, r.maxR * easeOutCubic(t), 0, Math.PI * 2)
    ctx.stroke()
    ctx.restore()
  }

  // Enemies
  for (const e of props.level.enemies) {
    const k = `${e.x},${e.y}`
    if (props.defeatedEnemies.has(k)) continue
    const cx = e.x * tileSize + tileSize / 2
    const breath = 1 + Math.sin(clock * 3.6 + e.x) * 0.065
    const cy = e.y * tileSize + tileSize / 2

    ctx.fillStyle = 'rgba(0,0,0,0.36)'
    ctx.beginPath()
    ctx.ellipse(cx, cy + tileSize * 0.34, tileSize * 0.24, tileSize * 0.08, 0, 0, Math.PI * 2)
    ctx.fill()

    ctx.fillStyle = 'rgba(239,68,68,0.22)'
    ctx.beginPath()
    ctx.arc(cx, cy, tileSize * 0.36 * breath, 0, Math.PI * 2)
    ctx.fill()

    ctx.save()
    ctx.translate(cx, cy)
    ctx.scale(breath, 2 - breath)
    const eImg = enemyImgs[e.kind] || enemyImgs.slime
    if (eImg && eImg.complete && eImg.naturalWidth > 0) {
      const r = tileSize * 0.36
      ctx.beginPath()
      ctx.arc(0, 0, r, 0, Math.PI * 2)
      ctx.clip()
      ctx.drawImage(eImg, -r, -r, r * 2, r * 2)
    } else {
      ctx.font = `${Math.round(tileSize * 0.46)}px sans-serif`
      ctx.textAlign = 'center'
      ctx.textBaseline = 'middle'
      const icon = e.kind === 'boss' ? '🐉' : (e.kind === 'golem' ? '🤖' : (e.kind === 'knight' ? '🛡️' : '👾'))
      ctx.fillText(icon, 0, 2)
    }
    ctx.restore()

    const curHp = props.enemiesHp?.[k] ?? e.hp
    const ratio = Math.max(0, Math.min(1, curHp / e.hp))
    const bw = tileSize * 0.62
    const bx = cx - bw / 2
    const by = e.y * tileSize + 5
    ctx.fillStyle = 'rgba(15,23,42,0.85)'
    ctx.fillRect(bx, by, bw, 5)
    ctx.fillStyle = ratio > 0.5 ? '#ef4444' : '#fbbf24'
    ctx.fillRect(bx, by, bw * ratio, 5)
  }

  // Hero motion afterimages
  for (const ai of afterImages) {
    const ac = gridCenter(ai.x, ai.y)
    ctx.save()
    ctx.globalAlpha = ai.alpha * 0.55
    ctx.fillStyle = '#fbbf24'
    ctx.beginPath()
    ctx.arc(ac.x, ac.y, tileSize * 0.29, 0, Math.PI * 2)
    ctx.fill()
    ctx.restore()
  }

  // Hero
  const hop = moveT < 1 ? Math.sin(moveT * Math.PI) * 15 : 0
  const idleBob = moveT >= 1 ? Math.sin(clock * 3.2) * 2.8 : 0
  const lungeFrac = lungeLife > 0 ? Math.sin((lungeLife / 0.24) * Math.PI) : 0
  const hx = renderX * tileSize + tileSize / 2 + lungeX * lungeFrac
  const hy = renderY * tileSize + tileSize / 2 + lungeY * lungeFrac - hop + idleBob

  let sx = 1, sy = 1
  if (squashTimer > 0) {
    const sf = Math.sin((squashTimer / 0.18) * Math.PI) * 0.17
    sx = 1 + sf; sy = 1 - sf
  } else if (moveT < 1) {
    const st = Math.sin(moveT * Math.PI) * 0.11
    sx = 1 - st * 0.6; sy = 1 + st
  }

  const shadowScale = Math.max(0.5, 1 - hop / 32)
  ctx.fillStyle = 'rgba(0,0,0,0.42)'
  ctx.beginPath()
  ctx.ellipse(renderX * tileSize + tileSize / 2, renderY * tileSize + tileSize * 0.8, tileSize * 0.28 * shadowScale, tileSize * 0.09 * shadowScale, 0, 0, Math.PI * 2)
  ctx.fill()

  ctx.strokeStyle = `rgba(251,191,36,${0.4 + Math.sin(clock * 3.8) * 0.22})`
  ctx.lineWidth = 2
  ctx.beginPath()
  ctx.ellipse(renderX * tileSize + tileSize / 2, renderY * tileSize + tileSize * 0.8, tileSize * 0.35, tileSize * 0.11, 0, 0, Math.PI * 2)
  ctx.stroke()

  // Direction indicator triangle
  ctx.save()
  ctx.translate(hx, hy)
  ctx.rotate(facingAngle)
  ctx.fillStyle = 'rgba(251,191,36,0.9)'
  ctx.beginPath()
  ctx.moveTo(tileSize * 0.48, 0)
  ctx.lineTo(tileSize * 0.38, -5)
  ctx.lineTo(tileSize * 0.38, 5)
  ctx.closePath()
  ctx.fill()
  ctx.restore()

  ctx.save()
  ctx.translate(hx, hy)
  ctx.scale(sx, sy)
  if (heroImg.complete && heroImg.naturalWidth > 0) {
    ctx.save()
    ctx.beginPath()
    ctx.arc(0, 0, tileSize * 0.37, 0, Math.PI * 2)
    ctx.clip()
    ctx.drawImage(heroImg, -tileSize * 0.37, -tileSize * 0.37, tileSize * 0.74, tileSize * 0.74)
    ctx.restore()
    ctx.strokeStyle = '#fbbf24'
    ctx.lineWidth = 2.6
    ctx.beginPath()
    ctx.arc(0, 0, tileSize * 0.37, 0, Math.PI * 2)
    ctx.stroke()
  } else {
    ctx.font = `${Math.round(tileSize * 0.5)}px sans-serif`
    ctx.textAlign = 'center'
    ctx.textBaseline = 'middle'
    ctx.fillText('🧙', 0, 2)
  }
  ctx.restore()

  // Double-layer glowing sword slashes
  for (const s of slashes) {
    const t = s.life / s.maxLife
    ctx.save()
    ctx.translate(s.x, s.y)
    ctx.rotate(s.angle)
    ctx.globalAlpha = 1 - t
    ctx.lineCap = 'round'
    // Outer colored glow
    ctx.strokeStyle = s.color
    ctx.lineWidth = 11 * (1 - t * 0.65)
    ctx.beginPath()
    ctx.arc(-s.radius * 0.2, 0, s.radius, -1.15 + t * 0.5, 0.95 - t * 0.2)
    ctx.stroke()
    // Inner white blade core
    ctx.strokeStyle = '#ffffff'
    ctx.lineWidth = 4 * (1 - t * 0.7)
    ctx.beginPath()
    ctx.arc(-s.radius * 0.2, 0, s.radius, -1.0 + t * 0.5, 0.8 - t * 0.2)
    ctx.stroke()
    ctx.restore()
  }

  // Particles
  for (const p of particles) {
    const alpha = Math.max(0, 1 - p.life / p.maxLife)
    ctx.save()
    ctx.globalAlpha = alpha
    ctx.fillStyle = p.color
    ctx.translate(p.x, p.y)
    if (p.rot) ctx.rotate(p.rot)
    if (p.shape === 'rect') {
      ctx.fillRect(-p.size / 2, -p.size / 2, p.size, p.size * 0.65)
    } else if (p.shape === 'diamond') {
      ctx.beginPath()
      ctx.moveTo(0, -p.size)
      ctx.lineTo(p.size * 0.75, 0)
      ctx.lineTo(0, p.size)
      ctx.lineTo(-p.size * 0.75, 0)
      ctx.closePath()
      ctx.fill()
    } else {
      ctx.beginPath()
      ctx.arc(0, 0, p.size, 0, Math.PI * 2)
      ctx.fill()
    }
    ctx.restore()
  }

  // Elastic Speech Bubble with tail
  if (props.speech) {
    const bx = Math.min(Math.max(hx, 82), cw - 82)
    const by = Math.max(22, hy - tileSize * 0.64)
    ctx.save()
    ctx.translate(bx, by)
    const popS = Math.min(1, speechScale * 1.06)
    ctx.scale(popS, popS)
    ctx.font = 'bold 12px sans-serif'
    const tw = ctx.measureText(props.speech).width + 20
    ctx.fillStyle = 'rgba(255,255,255,0.97)'
    ctx.beginPath()
    ctx.roundRect(-tw / 2, -14, tw, 24, 9)
    ctx.fill()
    ctx.beginPath()
    ctx.moveTo(-5, 10)
    ctx.lineTo(0, 16)
    ctx.lineTo(5, 10)
    ctx.closePath()
    ctx.fill()
    ctx.fillStyle = '#0f172a'
    ctx.textAlign = 'center'
    ctx.textBaseline = 'middle'
    ctx.fillText(props.speech, 0, -2)
    ctx.restore()
  }

  // Floating popups
  for (const p of popups) {
    const alpha = Math.max(0, 1 - p.life / p.maxLife)
    ctx.save()
    ctx.globalAlpha = alpha
    ctx.font = '900 16px sans-serif'
    ctx.textAlign = 'center'
    ctx.strokeStyle = 'rgba(15,23,42,0.9)'
    ctx.lineWidth = 4
    ctx.strokeText(p.text, p.x, p.y)
    ctx.fillStyle = p.color
    ctx.fillText(p.text, p.x, p.y)
    ctx.restore()
  }

  ctx.restore()
}

onMounted(() => {
  snapHero(props.heroPos)
  rafId = requestAnimationFrame(updateAndRender)
})
onBeforeUnmount(() => { if (rafId) cancelAnimationFrame(rafId) })
</script>

<template>
  <div class="jc-keep-dark flex items-center justify-center bg-slate-950/95 rounded-xl p-4 border border-slate-700/80 min-h-[240px] shadow-inner">
    <canvas ref="canvas" class="rounded-lg shadow-2xl max-w-full" />
  </div>
</template>
