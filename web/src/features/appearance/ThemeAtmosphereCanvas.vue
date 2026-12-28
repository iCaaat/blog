<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { appearance } from '../../composables/useAppearance'

const canvasRef = ref(null)

let rafId = 0
let ctx = null
let width = 0
let height = 0
let dpr = 1
let lastTime = 0
let lastPointerX = null
let windTarget = 0
let windCurrent = 0
let reducedMotion = false
let meteorCooldown = 2.4

const particles = []
const meteors = []

function rand(min, max) {
  return min + Math.random() * (max - min)
}

function createParticle(theme, initial = false) {
  const depth = Math.random()

  if (theme === 'christmas') {
    return {
      x: Math.random() * width,
      y: initial ? Math.random() * height : rand(-36, -6),
      r: 1.1 + depth * 2.8,
      vy: 16 + depth * 32,
      vx: rand(-7, 7),
      swayAmp: 8 + depth * 16,
      swaySpeed: rand(0.6, 1.4),
      phase: rand(0, Math.PI * 2),
      alpha: 0.24 + depth * 0.44,
      depth,
    }
  }

  if (theme === 'manual') {
    return {
      x: Math.random() * width,
      y: Math.random() * height,
      r: 0.8 + depth * 1.5,
      vx: rand(-5, 5),
      vy: rand(-4, 4),
      phase: rand(0, Math.PI * 2),
      speed: rand(0.9, 2.2),
      alpha: 0.16 + depth * 0.36,
      depth,
    }
  }

  if (theme === 'magazine') {
    const isBokeh = depth > 0.78
    return {
      x: Math.random() * width,
      y: initial ? Math.random() * height : height + rand(12, 48),
      r: isBokeh ? rand(10, 26) : rand(1.1, 2.6),
      vx: rand(-6, 9),
      vy: isBokeh ? rand(-8, -4) : rand(-14, -6),
      phase: rand(0, Math.PI * 2),
      speed: rand(0.5, 1.2),
      alpha: isBokeh ? rand(0.035, 0.085) : rand(0.16, 0.42),
      isBokeh,
      depth,
    }
  }

  // Default 'paper': serene forest golden firefly motes
  return {
    x: Math.random() * width,
    y: Math.random() * height,
    r: 1.0 + depth * 2.0,
    vx: rand(-6, 8),
    vy: rand(-10, -2),
    phase: rand(0, Math.PI * 2),
    speed: rand(0.7, 1.7),
    alpha: 0.14 + depth * 0.38,
    warm: Math.random() > 0.38,
    depth,
  }
}

function initScene() {
  particles.length = 0
  meteors.length = 0
  const theme = appearance.theme
  const densityDiv = theme === 'christmas' ? 25000 : theme === 'manual' ? 34000 : 38000
  const maxCount = theme === 'christmas' ? 72 : 44
  const count = Math.min(maxCount, Math.max(22, Math.round((width * height) / densityDiv)))
  for (let i = 0; i < count; i += 1) {
    particles.push(createParticle(theme, true))
  }
}

function spawnMeteor() {
  const startX = rand(width * 0.32, width * 0.96)
  const startY = rand(height * 0.04, height * 0.32)
  const speed = rand(460, 680)
  const angle = rand(2.35, 2.65) // diagonal down-left
  meteors.push({
    x: startX,
    y: startY,
    vx: Math.cos(angle) * speed,
    vy: Math.sin(angle) * speed,
    len: rand(70, 128),
    life: 0,
    maxLife: rand(0.55, 0.95),
  })
}

function resize() {
  const canvas = canvasRef.value
  if (!canvas) return
  width = Math.max(1, window.innerWidth)
  height = Math.max(1, window.innerHeight)
  dpr = Math.min(window.devicePixelRatio || 1, 2)
  canvas.width = Math.round(width * dpr)
  canvas.height = Math.round(height * dpr)
  ctx = canvas.getContext('2d')
  if (ctx) ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  initScene()
}

function onPointerMove(event) {
  if (lastPointerX !== null) {
    const delta = event.clientX - lastPointerX
    windTarget = Math.max(-75, Math.min(75, windTarget + delta * 0.85))
  }
  lastPointerX = event.clientX
}

function drawPaper(dt, t, isDark) {
  for (let i = 0; i < particles.length; i += 1) {
    const p = particles[i]
    if (!reducedMotion) {
      p.x += (p.vx + Math.sin(t * p.speed + p.phase) * 7) * dt
      p.y += p.vy * dt
      if (p.y < -16) {
        p.y = height + 12
        p.x = Math.random() * width
      }
      if (p.x < -16) p.x = width + 14
      if (p.x > width + 16) p.x = -14
    }
    const pulse = 0.45 + 0.55 * Math.sin(t * p.speed + p.phase)
    const a = p.alpha * pulse * (isDark ? 1 : 0.55)
    ctx.fillStyle = p.warm
      ? (isDark ? `rgba(246, 208, 134, ${a})` : `rgba(198, 146, 62, ${a})`)
      : (isDark ? `rgba(139, 226, 184, ${a})` : `rgba(46, 128, 92, ${a})`)
    ctx.beginPath()
    ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2)
    ctx.fill()
  }
}

function drawChristmas(dt, t, isDark) {
  windTarget *= Math.pow(0.22, dt)
  windCurrent += (windTarget - windCurrent) * Math.min(1, dt * 4)

  for (let i = 0; i < particles.length; i += 1) {
    const f = particles[i]
    if (!reducedMotion) {
      const sway = Math.sin(t * f.swaySpeed + f.phase) * f.swayAmp
      f.x += (f.vx + sway + windCurrent * (0.4 + f.depth * 0.9)) * dt
      f.y += f.vy * dt
      if (f.y > height + 12) {
        particles[i] = createParticle('christmas', false)
        continue
      }
      if (f.x < -20) f.x = width + 18
      if (f.x > width + 20) f.x = -18
    }
    const alpha = isDark ? f.alpha : f.alpha * 0.68
    ctx.fillStyle = isDark
      ? `rgba(255, 249, 238, ${alpha})`
      : `rgba(162, 186, 174, ${alpha})`
    ctx.beginPath()
    ctx.arc(f.x, f.y, f.r, 0, Math.PI * 2)
    ctx.fill()
  }
}

function drawManual(dt, t, isDark) {
  // Subtle drifting telemetry star nodes
  for (let i = 0; i < particles.length; i += 1) {
    const p = particles[i]
    if (!reducedMotion) {
      p.x += p.vx * dt
      p.y += p.vy * dt
      if (p.x < -10) p.x = width + 8
      if (p.x > width + 10) p.x = -8
      if (p.y < -10) p.y = height + 8
      if (p.y > height + 10) p.y = -8
    }
    const pulse = 0.5 + 0.5 * Math.sin(t * p.speed + p.phase)
    const a = p.alpha * pulse * (isDark ? 1 : 0.45)
    ctx.fillStyle = isDark ? `rgba(142, 206, 255, ${a})` : `rgba(31, 87, 164, ${a})`
    ctx.beginPath()
    ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2)
    ctx.fill()
  }

  // Occasional restrained diagonal meteor streak
  if (!reducedMotion) {
    meteorCooldown -= dt
    if (meteorCooldown <= 0 && meteors.length < 2) {
      spawnMeteor()
      meteorCooldown = rand(3.2, 6.4)
    }
    for (let i = meteors.length - 1; i >= 0; i -= 1) {
      const m = meteors[i]
      m.life += dt
      if (m.life >= m.maxLife) {
        meteors.splice(i, 1)
        continue
      }
      m.x += m.vx * dt
      m.y += m.vy * dt
      const progress = m.life / m.maxLife
      const fade = Math.sin(progress * Math.PI) * (isDark ? 0.55 : 0.32)
      const speed = Math.hypot(m.vx, m.vy) || 1
      const tailX = m.x - (m.vx / speed) * m.len
      const tailY = m.y - (m.vy / speed) * m.len
      const grad = ctx.createLinearGradient(m.x, m.y, tailX, tailY)
      grad.addColorStop(0, isDark ? `rgba(180, 234, 255, ${fade})` : `rgba(31, 108, 196, ${fade})`)
      grad.addColorStop(1, 'rgba(140, 206, 255, 0)')
      ctx.strokeStyle = grad
      ctx.lineWidth = 1.4
      ctx.beginPath()
      ctx.moveTo(m.x, m.y)
      ctx.lineTo(tailX, tailY)
      ctx.stroke()
    }
  }
}

function drawMagazine(dt, t, isDark) {
  for (let i = 0; i < particles.length; i += 1) {
    const p = particles[i]
    if (!reducedMotion) {
      p.x += (p.vx + Math.sin(t * p.speed + p.phase) * 5) * dt
      p.y += p.vy * dt
      if (p.y < -40) {
        particles[i] = createParticle('magazine', false)
        continue
      }
      if (p.x < -30) p.x = width + 26
      if (p.x > width + 30) p.x = -26
    }
    const pulse = 0.72 + 0.28 * Math.sin(t * p.speed + p.phase)
    const a = p.alpha * pulse * (isDark ? 1 : 0.6)
    if (p.isBokeh) {
      const grad = ctx.createRadialGradient(p.x, p.y, 0, p.x, p.y, p.r)
      grad.addColorStop(0, isDark ? `rgba(245, 194, 126, ${a})` : `rgba(212, 136, 74, ${a})`)
      grad.addColorStop(1, 'rgba(245, 194, 126, 0)')
      ctx.fillStyle = grad
    } else {
      ctx.fillStyle = isDark ? `rgba(250, 212, 152, ${a})` : `rgba(176, 98, 56, ${a})`
    }
    ctx.beginPath()
    ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2)
    ctx.fill()
  }
}

function frame(now) {
  if (!ctx) return
  const dt = lastTime ? Math.min(0.05, (now - lastTime) / 1000) : 0.016
  lastTime = now
  const t = now / 1000
  const isDark = appearance.colorMode === 'dark'

  ctx.clearRect(0, 0, width, height)

  if (appearance.theme === 'christmas') drawChristmas(dt, t, isDark)
  else if (appearance.theme === 'manual') drawManual(dt, t, isDark)
  else if (appearance.theme === 'magazine') drawMagazine(dt, t, isDark)
  else drawPaper(dt, t, isDark)

  rafId = window.requestAnimationFrame(frame)
}

watch(
  () => appearance.theme,
  () => {
    if (width && height) initScene()
  },
)

onMounted(() => {
  reducedMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false
  resize()
  window.addEventListener('resize', resize)
  window.addEventListener('pointermove', onPointerMove, { passive: true })
  rafId = window.requestAnimationFrame(frame)
})

onBeforeUnmount(() => {
  window.cancelAnimationFrame(rafId)
  window.removeEventListener('resize', resize)
  window.removeEventListener('pointermove', onPointerMove)
})
</script>

<template>
  <canvas ref="canvasRef" class="theme-atmosphere-canvas" aria-hidden="true" />
</template>

<style scoped>
.theme-atmosphere-canvas {
  position: fixed;
  inset: 0;
  width: 100vw;
  height: 100vh;
  pointer-events: none;
  z-index: 30;
}
</style>
