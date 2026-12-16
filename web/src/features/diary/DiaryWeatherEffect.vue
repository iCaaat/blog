<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { animateParticles } from './weatherParticles.js'

const props = defineProps({
  kind: { type: String, required: true },
  cover: { type: HTMLImageElement, required: true },
  night: Boolean,
})
const canvas = ref(null)
let stop
onMounted(() => {
  if (canvas.value) stop = animateParticles(canvas.value, props.cover, props.kind, () => props.night)
})
onUnmounted(() => stop?.())
</script>

<template>
  <div class="weather-layer" :class="[kind, { dim: night }]" aria-hidden="true">
    <canvas v-if="['rain', 'snow', 'sun'].includes(kind)" ref="canvas"></canvas>
  </div>
</template>

<style scoped>
.weather-layer {
  position: fixed;
  inset: 0;
  z-index: 2;
  overflow: hidden;
  pointer-events: none;
  animation: appear 1.4s ease-out both;
}
canvas { display: block; width: 100%; height: 100%; }
.rain { background: linear-gradient(165deg, #5072931c, #57798d08 72%, transparent); }
.snow { background: linear-gradient(165deg, #d8efff1c, transparent); }
.sun::before, .fog::before, .fog::after, .cloud::before, .cloud::after {
  content: '';
  position: absolute;
  inset: -15%;
  animation: drift 26s ease-in-out infinite alternate;
}
.sun::before {
  background:
    radial-gradient(ellipse at 32% 10%, #ffe29a70, transparent 50%),
    conic-gradient(from 120deg at 28% 0%, transparent, #ffdc8045 10deg, transparent 14deg,
      #ffdb772b 17deg, transparent 26deg, #fff1b047 34deg, transparent 38deg,
      #ffe09733 40deg, transparent 52deg, #fff0b13d 63deg, transparent 72deg);
  mask-image: linear-gradient(#000 20%, transparent 90%);
  animation-duration: 14s;
}
.dim.sun::before { opacity: .5; }
.fog::before, .fog::after {
  background:
    radial-gradient(ellipse 36% 14% at 26% 38%, #f1ffff42, transparent),
    radial-gradient(ellipse 45% 12% at 71% 58%, #a2b6be40, transparent),
    radial-gradient(ellipse 38% 17% at 44% 80%, #cee3e83b, transparent);
}
.cloud::before, .cloud::after {
  background:
    radial-gradient(ellipse 33% 29% at 28% 27%, #26445642, transparent),
    radial-gradient(ellipse 26% 18% at 54% 39%, #314f622e, transparent),
    radial-gradient(ellipse 40% 24% at 87% 68%, #61768432, transparent);
}
.fog::after, .cloud::after {
  inset: -32% -30% 5%;
  animation: drift 18s -6s ease-in-out infinite alternate-reverse;
  opacity: .65;
}
@keyframes appear { from { opacity: 0; } to { opacity: 1; } }
@keyframes drift { from { transform: translate(-11%, 2%); } to { transform: translate(11%, -2%); } }
@media print, (prefers-reduced-motion: reduce) {
  .weather-layer { display: none; }
}
</style>
