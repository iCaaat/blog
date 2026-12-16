// Reuse a soft-edged flake. Its blue shadow stays visible against cream paper.
function snowflake() {
  const sprite = document.createElement('canvas')
  sprite.width = sprite.height = 32
  const ctx = sprite.getContext('2d')
  const color = ctx.createRadialGradient(16, 16, 0, 16, 16, 16)
  color.addColorStop(0, '#fff')
  color.addColorStop(.32, '#f7fcff')
  color.addColorStop(.54, '#8eb4d1b8')
  color.addColorStop(1, '#8eb4d100')
  ctx.fillStyle = color
  ctx.fillRect(0, 0, 32, 32)
  return sprite
}

// One coordinate space keeps the trajectories continuous across the book spine.
export function animateParticles(canvas, cover, kind, isNight) {
  const ctx = canvas.getContext('2d')
  if (!ctx) return
  const rain = kind === 'rain'
  const snow = kind === 'snow'
  const flake = snow && snowflake()
  const density = rain ? 320 : snow ? 155 : 70
  let width, height, particles, frame
  let last = 0
  let time = 0

  function resize() {
    width = canvas.clientWidth
    height = canvas.clientHeight
    const scale = Math.min(devicePixelRatio, 1.5, Math.sqrt(3000000 / (width * height)))
    canvas.width = Math.round(width * scale)
    canvas.height = Math.round(height * scale)
    ctx.scale(scale, scale)
    ctx.lineCap = 'round'
    const area = Math.min(2, (width + 80) * (height + 80) / 1000000)
    particles = Array.from({ length: Math.ceil(area * density) }, () => ({
      x: Math.random() * width, y: Math.random() * height,
      depth: Math.random(), phase: Math.random() * Math.PI * 2,
    }))
  }

  function draw(now) {
    frame = requestAnimationFrame(draw)
    if (now - last < 1000 / 35) return
    const dt = Math.min(.06, (now - last) / 1000)
    time += dt
    last = now
    ctx.clearRect(0, 0, width, height)
    const { right, bottom } = cover.getBoundingClientRect()
    const night = isNight()
    const wind = .19 + .04 * Math.sin(time * .8)
    for (const p of particles) {
      const z = p.depth
      const sway = Math.sin(time * .9 + p.phase)
      const speed = rain ? 400 + 490 * z : snow ? 24 + 60 * z : -9 - 14 * z
      p.y += dt * speed
      p.x += dt * (rain ? -wind * speed : 12 + sway * (10 + 20 * z))
      if (p.y > height + 40) p.y -= height + 80
      if (p.y < -40) p.y += height + 80
      if (p.x < -40) p.x += width + 80
      if (p.x > width + 40) p.x -= width + 80

      const forest = p.x < right && p.y < bottom
      const light = forest || night
      ctx.beginPath()
      if (rain) {
        const length = 9 + 23 * z
        ctx.strokeStyle = light ? '#d7f3ff' : '#446c83'
        ctx.globalAlpha = (.16 + .33 * z) * (forest ? 1 : .55)
        ctx.lineWidth = .65 + .75 * z
        ctx.moveTo(p.x, p.y)
        ctx.lineTo(p.x + wind * length, p.y - length)
        ctx.stroke()
      } else if (snow) {
        const size = 4 + 11 * z * z
        ctx.globalAlpha = (.42 + .55 * z) * (forest ? 1 : .72)
        ctx.drawImage(flake, p.x - size / 2, p.y - size / 2, size, size)
      } else {
        const radius = .7 + 2.6 * z * z
        ctx.arc(p.x, p.y, radius, 0, Math.PI * 2)
        ctx.globalAlpha = (.36 + .5 * z) * (forest ? 1 : .66) * (.6 + .4 * sway)
        ctx.fillStyle = light ? '#ffefae' : '#d99926'
        ctx.fill()
      }
    }
  }

  function syncPlayback() {
    cancelAnimationFrame(frame)
    if (!document.hidden) frame = requestAnimationFrame(draw)
  }
  resize()
  syncPlayback()
  window.addEventListener('resize', resize)
  document.addEventListener('visibilitychange', syncPlayback)
  return () => {
    cancelAnimationFrame(frame)
    window.removeEventListener('resize', resize)
    document.removeEventListener('visibilitychange', syncPlayback)
  }
}
