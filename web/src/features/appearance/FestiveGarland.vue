<script setup>
import { reactive } from 'vue'

const bulbs = reactive([
  { id: 0, x: 10, drop: 10, color: 'gold', angle: 0, lit: false },
  { id: 1, x: 21, drop: 15, color: 'berry', angle: 0, lit: false },
  { id: 2, x: 32, drop: 11, color: 'warm', angle: 0, lit: false },
  { id: 3, x: 44, drop: 16, color: 'pine', angle: 0, lit: false },
  { id: 4, x: 56, drop: 11, color: 'gold', angle: 0, lit: false },
  { id: 5, x: 68, drop: 16, color: 'berry', angle: 0, lit: false },
  { id: 6, x: 79, drop: 11, color: 'warm', angle: 0, lit: false },
  { id: 7, x: 90, drop: 14, color: 'gold', angle: 0, lit: false },
])

const timers = new Map()

function nudgeBulb(bulb, event) {
  const dir = (event?.movementX ?? 1) >= 0 ? -1 : 1
  bulb.angle = dir * (16 + Math.random() * 8)
  bulb.lit = true

  clearTimeout(timers.get(bulb.id))
  setTimeout(() => {
    bulb.angle = -dir * 9
  }, 150)
  setTimeout(() => {
    bulb.angle = dir * 4
  }, 310)
  const resetId = setTimeout(() => {
    bulb.angle = 0
    bulb.lit = false
  }, 540)
  timers.set(bulb.id, resetId)
}
</script>

<template>
  <div class="festive-garland" aria-hidden="true">
    <svg class="garland-cord" viewBox="0 0 400 22" preserveAspectRatio="none">
      <path
        d="M 14 1 Q 62 15 110 2 T 204 3 T 298 2 T 386 1"
        fill="none"
        stroke="currentColor"
        stroke-width="1.2"
      />
    </svg>
    <span
      v-for="bulb in bulbs"
      :key="bulb.id"
      class="garland-bulb"
      :class="[`bulb--${bulb.color}`, { 'is-plucked': bulb.lit }]"
      :style="{
        left: `${bulb.x}%`,
        '--bulb-drop': `${bulb.drop}px`,
        transform: `translateX(-50%) rotate(${bulb.angle}deg)`,
      }"
      @pointerenter="nudgeBulb(bulb, $event)"
      @click.stop="nudgeBulb(bulb, $event)"
    >
      <i class="bulb-cap" />
      <i class="bulb-glass" />
    </span>
  </div>
</template>

<style scoped>
.festive-garland {
  position: absolute;
  left: 18px;
  right: 18px;
  top: calc(100% - 2px);
  height: 24px;
  pointer-events: none;
  color: color-mix(in srgb, var(--color-accent) 42%, var(--color-border));
}

.garland-cord {
  width: 100%;
  height: 16px;
  opacity: 0.7;
}

.garland-bulb {
  position: absolute;
  top: 1px;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 2px 5px 4px;
  transform-origin: 50% 0%;
  transition: transform 0.24s cubic-bezier(0.34, 1.56, 0.64, 1);
  pointer-events: auto;
  cursor: pointer;
}

.bulb-cap {
  width: 4px;
  height: var(--bulb-drop);
  border-left: 1px solid currentColor;
  opacity: 0.6;
}

.bulb-glass {
  width: 8px;
  height: 10px;
  border-radius: 50% 50% 55% 55%;
  transition: transform 0.22s ease, box-shadow 0.25s ease, filter 0.25s ease;
  animation: bulb-breathe 3.6s ease-in-out infinite;
}

.garland-bulb:nth-child(odd) .bulb-glass {
  animation-delay: -1.8s;
}

.bulb--gold .bulb-glass {
  background: radial-gradient(circle at 35% 32%, #fff8dc, #eab557 68%, #c0862b);
  box-shadow: 0 0 9px rgb(238 184 88 / 62%);
}

.bulb--berry .bulb-glass {
  background: radial-gradient(circle at 35% 32%, #ffd7d5, #dc524e 68%, #9e2926);
  box-shadow: 0 0 9px rgb(220 82 78 / 55%);
}

.bulb--warm .bulb-glass {
  background: radial-gradient(circle at 35% 32%, #ffffff, #f7dfb2 70%, #CFA76E);
  box-shadow: 0 0 8px rgb(247 223 178 / 58%);
}

.bulb--pine .bulb-glass {
  background: radial-gradient(circle at 35% 32%, #d8f7e5, #3d8b66 70%, #1e523a);
  box-shadow: 0 0 8px rgb(61 139 102 / 52%);
}

.garland-bulb.is-plucked .bulb-glass {
  transform: scale(1.32);
  filter: brightness(1.25);
  box-shadow: 0 0 16px rgb(255 215 128 / 95%);
}

@keyframes bulb-breathe {
  0%, 100% { opacity: 0.84; }
  50% { opacity: 1; }
}

@media (prefers-reduced-motion: reduce) {
  .bulb-glass { animation: none; }
}
</style>
