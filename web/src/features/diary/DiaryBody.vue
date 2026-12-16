<script setup>
import { computed } from 'vue'
import { diaryBlocks } from './diaryMedia.js'

const props = defineProps({
  paragraphs: { type: Array, required: true },
  resolve: { type: Function, required: true },
})
const blocks = computed(() => diaryBlocks(props.paragraphs))
const images = `${import.meta.env.BASE_URL}images`
const sketches = `url("${images}/diary-sketches.webp")`
</script>

<template>
  <template v-for="(block, index) in blocks" :key="index">
    <template v-if="block.type === 'art'">
      <figure v-if="block.name === 'forest'"><img :src="`${images}/forest.jpg`" :alt="block.alt" /></figure>
      <div v-else class="sketch" :class="block.name" role="img" :aria-label="block.alt"></div>
    </template>
    <figure v-else-if="block.type === 'photo'" class="uploaded">
      <img :src="resolve(block.id)" :alt="block.caption || '日记照片'" />
      <figcaption v-if="block.caption">{{ block.caption }}</figcaption>
    </figure>
    <p v-else><template v-for="(part, i) in block.parts" :key="i"><img v-if="part.id" class="sticker"
      :src="resolve(part.id)" :alt="part.caption || '表情包'" /><template v-else>{{ part.text }}</template></template></p>
  </template>
</template>

<style scoped>
.sketch {
  width: min(78%, 365px);
  margin: clamp(28px, 5vh, 60px) auto 0;
  aspect-ratio: 1.5;
  background-image: v-bind(sketches);
  background-size: 200% 200%;
  mix-blend-mode: multiply;
}
.river { background-position: right top; }
.flowers { background-position: left bottom; }
.lamp { background-position: right bottom; }
.night .sketch, .dark .preview .sketch {
  mix-blend-mode: normal;
  background-color: white;
  border: 9px solid white;
  filter: sepia(.22) brightness(.88);
  transform: rotate(1.5deg);
}
p {
  white-space: pre-wrap;
  --line: 2em;
  font-family: var(--script);
  font-size: clamp(19px, 1.52vw, 22px);
  line-height: var(--line);
  letter-spacing: .035em;
  background: repeating-linear-gradient(transparent 0 calc(var(--line) - 1px), var(--rule) 0 var(--line));
}
p + p { margin-top: 1em; }
figure {
  position: relative;
  width: min(89%, 510px);
  margin: clamp(28px, 4vh, 42px) auto;
  padding: 10px;
  background: #fffcf4;
  box-shadow: 0 2px 4px #33241521, 1px 6px 18px #372c1a1a;
  transform: rotate(-1.5deg);
}
figure::before {
  content: '';
  position: absolute;
  top: -10px;
  left: 38%;
  width: 24%;
  height: 26px;
  transform: rotate(4deg);
  background: repeating-linear-gradient(90deg, #dbc493b8 0 2px, #dcc08eac 2px 4px);
}
figure img {
  height: auto;
  aspect-ratio: 2.25;
  object-fit: cover;
  object-position: center 67%;
}
figure.uploaded img { width: 100%; height: auto; aspect-ratio: auto; object-fit: contain; }
figcaption { margin: 6px 4px 0; color: #4a453b; font: 14px/1.6 var(--font-ui); text-align: center; }
.sticker { display: inline-block; width: auto; height: auto; max-width: min(6em, 100%); max-height: 4em; vertical-align: middle; }
@media (min-width: 821px) and (max-height: 820px) {
  .sketch { width: min(74%, 320px); margin-top: 26px; }
  figure { width: min(88%, 458px); margin-block: 25px; }
}
@media (max-width: 820px) {
  p { font-size: clamp(17px, 4.45vw, 20px); letter-spacing: .01em; text-wrap: pretty; }
  figure { width: 94%; margin-block: 28px; padding: 7px; }
  figure::before { height: 20px; }
  figure img { aspect-ratio: 1.95; }
}
</style>
