<script setup>
import { computed } from 'vue'
import DiaryBody from './DiaryBody.vue'
import { apiUrl } from '../../api/http.js'
import { RouterLink } from 'vue-router'

const props = defineProps({
  entry: { type: Object, required: true },
})
const imageUrl = id => apiUrl(`/diary/${props.entry.date}/images/${id}`)
const weekday = computed(() => new Date(props.entry.date).toLocaleDateString('zh-CN', {
  weekday: 'long', timeZone: 'UTC',
}))
const sketches = `url("${import.meta.env.BASE_URL}images/diary-sketches.webp")`
</script>

<template>
  <article :id="`diary-${entry.date}`" aria-labelledby="diary-title">
    <RouterLink class="date-link" :to="{ name: 'diary', query: { date: entry.date } }" :aria-label="`${entry.date} 日记链接`">
      <time :datetime="entry.date">
        <span class="day">{{ entry.date.slice(-2) }}</span>
        <span>{{ entry.date.slice(0, 4) }} 年 {{ Number(entry.date.slice(5, 7)) }} 月</span>
        <span>{{ weekday }}</span>
      </time>
    </RouterLink>
    <h2 id="diary-title">{{ entry.title }}</h2>
    <DiaryBody :paragraphs="entry.paragraphs" :sample-image="entry.image" :resolve="imageUrl" />
    <div v-if="entry.sketch" class="sketch" :class="entry.sketch" aria-hidden="true"></div>
  </article>
</template>

<style scoped>
article {
  padding-bottom: clamp(36px, 6vh, 72px);
  overflow-wrap: anywhere;
}
.date-link { display: block; width: fit-content; }
.date-link:hover time { color: var(--rust); }
time {
  display: grid;
  grid-template-columns: auto 1fr;
  align-items: center;
  gap: 2px 18px;
  color: var(--subtle);
  font-size: 14px;
  line-height: 1.5;
  letter-spacing: .08em;
}
.day {
  grid-row: span 2;
  padding-right: 18px;
  border-right: 1px solid var(--rule);
  color: var(--rust);
  font: 54px/.95 'Times New Roman', serif;
  letter-spacing: -.04em;
}
h2 {
  margin-block: clamp(26px, 4vh, 45px) 22px;
  font: 700 clamp(36px, 3.4vw, 54px)/1.3 var(--script);
  letter-spacing: .08em;
}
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
.night .sketch {
  mix-blend-mode: normal;
  background-color: white;
  border: 9px solid white;
  filter: sepia(.22) brightness(.88);
  transform: rotate(1.5deg);
}
@media (min-width: 821px) and (max-height: 820px) {
  article { padding-bottom: 26px; }
  h2 { margin-block: 20px 14px; }
  .sketch { width: min(74%, 320px); margin-top: 26px; }
}
@media (max-width: 820px) {
  time { font-size: 13px; gap: 1px 13px; }
  .day { font-size: 44px; padding-right: 13px; }
  h2 { margin-block: 22px 14px; font-size: 32px; }
}
</style>
