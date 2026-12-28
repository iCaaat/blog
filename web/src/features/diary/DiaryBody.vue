<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import { X } from '@lucide/vue'
import { diaryBlocks } from './diaryMedia.js'

const props = defineProps({
  paragraphs: { type: Array, required: true },
  resolve: { type: Function, required: true },
})
const blocks = computed(() => diaryBlocks(props.paragraphs))
const images = `${import.meta.env.BASE_URL}images`
const sketches = `url("${images}/diary-sketches.webp")`
const lightbox = ref(null)

function openLightbox(block) {
  const src = props.resolve(block.id)
  if (!src) return
  lightbox.value = { src, caption: block.caption || '' }
  window.addEventListener('keydown', onKeydown)
}

function closeLightbox() {
  lightbox.value = null
  window.removeEventListener('keydown', onKeydown)
}

function onKeydown(event) {
  if (event.key === 'Escape') closeLightbox()
}

onBeforeUnmount(() => window.removeEventListener('keydown', onKeydown))
</script>

<template>
  <template v-for="(block, index) in blocks" :key="index">
    <template v-if="block.type === 'art'">
      <figure v-if="block.name === 'forest'" class="photo-tape"><img :src="`${images}/forest.jpg`" :alt="block.alt" /></figure>
      <div v-else class="sketch" :class="block.name" role="img" :aria-label="block.alt"></div>
    </template>
    <figure v-else-if="block.type === 'photo'" :class="['uploaded', `photo-${block.style || 'tape'}`]">
      <div class="photo-frame">
        <button type="button" class="photo-trigger" :aria-label="block.caption ? `查看大图：${block.caption}` : '查看大图'" @click="openLightbox(block)">
          <img :src="resolve(block.id)" :alt="block.caption || '日记照片'" />
        </button>
      </div>
      <figcaption v-if="block.caption">{{ block.caption }}</figcaption>
    </figure>
    <p v-else><template v-for="(part, i) in block.parts" :key="i"><img v-if="part.id" class="sticker"
      :src="resolve(part.id)" :alt="part.caption || '表情包'" /><template v-else>{{ part.text }}</template></template></p>
  </template>
  <Teleport to="body">
    <div v-if="lightbox" class="diary-lightbox" role="dialog" aria-modal="true" aria-label="查看图片" @click.self="closeLightbox">
      <button type="button" class="lightbox-close" aria-label="关闭大图" @click="closeLightbox"><X :size="20" /></button>
      <figure class="lightbox-content">
        <img :src="lightbox.src" :alt="lightbox.caption || '日记照片'" />
        <figcaption v-if="lightbox.caption">{{ lightbox.caption }}</figcaption>
      </figure>
    </div>
  </Teleport>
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
}
.photo-trigger {
  display: block;
  width: 100%;
  padding: 0;
  border: 0;
  background: transparent;
  cursor: zoom-in;
}
figure img {
  display: block;
  width: 100%;
  height: auto;
  aspect-ratio: 2.25;
  object-fit: cover;
  object-position: center 67%;
}
figure.uploaded img { width: 100%; height: auto; aspect-ratio: auto; object-fit: contain; }
figcaption { margin: 8px 4px 0; color: #4a453b; font: 14px/1.6 var(--font-ui); text-align: center; }

/* 1. 胶带手账（默认，兼容历史日记） */
.photo-tape {
  padding: 10px;
  background: #fffcf4;
  box-shadow: 0 2px 4px #33241521, 1px 6px 18px #372c1a1a;
  transform: rotate(-1.2deg);
}
.photo-tape::before {
  content: '';
  position: absolute;
  top: -10px;
  left: 38%;
  width: 24%;
  height: 26px;
  transform: rotate(4deg);
  background: repeating-linear-gradient(90deg, #dbc493b8 0 2px, #dcc08eac 2px 4px);
}

/* 2. 拍立得 */
.photo-polaroid {
  width: min(82%, 440px);
  padding: 12px 12px 32px;
  background: #fffefb;
  border: 1px solid rgb(56 44 28 / 10%);
  box-shadow: 0 4px 10px rgb(34 25 14 / 12%), 0 14px 28px -12px rgb(34 25 14 / 22%);
}
.photo-polaroid figcaption {
  margin: 12px 6px -14px;
  color: #4f4638;
  font-family: var(--script);
  font-size: 16px;
}

/* 3. 简洁无框 */
.photo-clean {
  width: min(92%, 560px);
  padding: 0;
  background: transparent;
}
.photo-clean .photo-frame {
  overflow: hidden;
  border-radius: 12px;
  box-shadow: 0 10px 26px -10px rgb(20 28 24 / 26%);
}
.photo-clean figcaption {
  margin-top: 8px;
  color: var(--subtle, var(--color-muted));
  font-size: 13px;
}

/* 4. 复古胶片 */
.photo-film {
  width: min(90%, 530px);
  padding: 12px 26px;
  background: #1c1b19;
  border-radius: 4px;
  box-shadow: 0 10px 28px -10px rgb(0 0 0 / 48%);
}
.photo-film::before,
.photo-film::after {
  content: '';
  position: absolute;
  top: 10px;
  bottom: 10px;
  width: 10px;
  background: repeating-linear-gradient(
    to bottom,
    #f5efe1cc 0 10px,
    transparent 10px 20px
  );
  border-radius: 1px;
  opacity: .72;
}
.photo-film::before { left: 8px; }
.photo-film::after { right: 8px; }
.photo-film .photo-frame { border: 1px solid rgb(255 248 230 / 16%); }
.photo-film figcaption {
  margin-top: 8px;
  color: #dfd7c4;
  font: 12px/1.5 var(--font-code);
  letter-spacing: .06em;
}

/* 5. 角贴相卡 */
.photo-card {
  width: min(88%, 500px);
  padding: 14px;
  background: #fbf7ec;
  border: 1px solid #d5ccb4;
  box-shadow: 0 3px 8px rgb(42 34 22 / 10%);
}
.photo-card .photo-frame {
  position: relative;
  padding: 4px;
  border: 1px solid #cfc4a8;
  background: #fffdf8;
}
.photo-card::before,
.photo-card::after,
.photo-card .photo-frame::before,
.photo-card .photo-frame::after {
  content: '';
  position: absolute;
  width: 16px;
  height: 16px;
  border-color: #8f7754;
  border-style: solid;
  pointer-events: none;
  z-index: 2;
}
.photo-card::before { top: 6px; left: 6px; border-width: 2px 0 0 2px; }
.photo-card::after { top: 6px; right: 6px; border-width: 2px 2px 0 0; }
.photo-card .photo-frame::before { bottom: -9px; left: -9px; border-width: 0 0 2px 2px; }
.photo-card .photo-frame::after { bottom: -9px; right: -9px; border-width: 0 2px 2px 0; }
.photo-card figcaption { color: #544b3c; font-size: 13px; margin-top: 10px; }

.sticker { display: inline-block; width: auto; height: auto; max-width: min(6em, 100%); max-height: 4em; vertical-align: middle; }

.diary-lightbox {
  position: fixed;
  inset: 0;
  z-index: 2200;
  display: grid;
  place-items: center;
  padding: 24px;
  background: rgb(10 14 13 / 86%);
  backdrop-filter: blur(8px);
}
.lightbox-close {
  position: fixed;
  top: 18px;
  right: 18px;
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border: 1px solid rgb(255 255 255 / 26%);
  border-radius: 50%;
  background: rgb(20 26 24 / 72%);
  color: #f5f2ea;
  cursor: pointer;
}
.lightbox-close:hover { background: rgb(42 54 48 / 90%); }
.lightbox-content {
  width: auto;
  max-width: min(92vw, 1200px);
  max-height: 88vh;
  margin: 0;
  display: grid;
  gap: 10px;
  justify-items: center;
}
.lightbox-content img {
  width: auto;
  height: auto;
  max-width: min(92vw, 1200px);
  max-height: 82vh;
  aspect-ratio: auto;
  object-fit: contain;
  border-radius: 8px;
  box-shadow: 0 20px 56px rgb(0 0 0 / 50%);
}
.lightbox-content figcaption { margin: 0; color: #ece7db; font-size: 14px; }

@media (min-width: 821px) and (max-height: 820px) {
  .sketch { width: min(74%, 320px); margin-top: 26px; }
  figure { width: min(88%, 458px); margin-block: 25px; }
}
@media (max-width: 820px) {
  p { font-size: clamp(17px, 4.45vw, 20px); letter-spacing: .01em; text-wrap: pretty; }
  figure { width: 94%; margin-block: 28px; }
  .photo-tape { padding: 7px; }
  .photo-tape::before { height: 20px; }
  .photo-polaroid { padding: 9px 9px 26px; }
  .photo-film { padding: 9px 20px; }
  .photo-film::before, .photo-film::after { width: 7px; }
  .photo-film::before { left: 6px; }
  .photo-film::after { right: 6px; }
  .photo-card { padding: 10px; }
  figure img { aspect-ratio: 1.95; }
}
</style>
