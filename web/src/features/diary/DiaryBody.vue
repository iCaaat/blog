<script setup>
import { computed } from 'vue'
import { diaryBlocks } from './diaryMedia.js'

const props = defineProps({
  paragraphs: { type: Array, required: true },
  resolve: { type: Function, required: true },
  sampleImage: Object,
})
const blocks = computed(() => {
  const content = diaryBlocks(props.paragraphs)
  if (props.sampleImage) content.splice(1, 0, { type: 'photo', ...props.sampleImage })
  return content
})
</script>

<template>
  <template v-for="(block, index) in blocks" :key="index">
    <figure v-if="block.type === 'photo'" :class="{ uploaded: block.id }">
      <img :src="block.src || resolve(block.id)" :alt="block.alt || block.caption || '日记照片'" />
      <figcaption v-if="block.caption">{{ block.caption }}</figcaption>
    </figure>
    <p v-else><template v-for="(part, i) in block.parts" :key="i"><img v-if="part.id" class="sticker"
      :src="resolve(part.id)" :alt="part.caption || '表情包'" /><template v-else>{{ part.text }}</template></template></p>
  </template>
</template>

<style scoped>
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
  figure { width: min(88%, 458px); margin-block: 25px; }
}
@media (max-width: 820px) {
  p { font-size: clamp(17px, 4.45vw, 20px); letter-spacing: .01em; text-wrap: pretty; }
  figure { width: 94%; margin-block: 28px; padding: 7px; }
  figure::before { height: 20px; }
  figure img { aspect-ratio: 1.95; }
}
</style>
