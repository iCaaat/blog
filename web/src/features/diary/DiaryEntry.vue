<script setup>
import { computed } from 'vue'
import { Cloud, CloudFog, CloudRain, CloudSnow, MapPin, Sun } from '@lucide/vue'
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
const weatherIcons = { sun: Sun, cloud: Cloud, rain: CloudRain, snow: CloudSnow, fog: CloudFog }
const weatherIcon = computed(() => weatherIcons[props.entry.weatherEffect] || Cloud)
</script>

<template>
  <article :id="`diary-${entry.date}`" aria-labelledby="diary-title">
    <header class="entry-meta">
      <RouterLink class="date-link" :to="{ name: 'diary', query: { date: entry.date } }" :aria-label="`${entry.date} 日记链接`">
        <time :datetime="entry.date">
          <span class="day">{{ entry.date.slice(-2) }}</span>
          <span>{{ entry.date.slice(0, 4) }} 年 {{ Number(entry.date.slice(5, 7)) }} 月</span>
          <span>{{ weekday }}</span>
        </time>
      </RouterLink>
      <div v-if="entry.weather" class="entry-weather" aria-label="当日天气">
        <span class="weather-city"><MapPin :size="15" aria-hidden="true" />{{ entry.weather.city }}</span>
        <span class="weather-conditions">
          <component :is="weatherIcon" :size="18" aria-hidden="true" />
          <span>{{ entry.weather.description }}</span>
          <span class="weather-temperature">{{ entry.weather.lowTemp }}～{{ entry.weather.highTemp }}°C</span>
        </span>
      </div>
    </header>
    <h2 id="diary-title">{{ entry.title || '当日手记' }}</h2>
    <div v-if="entry.paragraphs?.length" class="legacy-body">
      <DiaryBody :paragraphs="entry.paragraphs" :resolve="imageUrl" />
    </div>
    <ol v-if="entry.notes?.length" class="notes" aria-label="当天的短记">
      <li v-for="(note, index) in entry.notes" :key="index">
        <time class="note-time" :datetime="`${entry.date}T${note.time}`">{{ note.time }}</time>
        <div class="note-body">
          <DiaryBody :paragraphs="note.paragraphs" :resolve="imageUrl" />
        </div>
      </li>
    </ol>
  </article>
</template>

<style scoped>
article {
  padding-bottom: clamp(36px, 6vh, 72px);
  overflow-wrap: anywhere;
}
.date-link { display: block; width: fit-content; }
.entry-meta { display: flex; align-items: center; gap: 14px 25px; flex-wrap: wrap; padding-right: 42px; }
.entry-weather { min-width: 0; color: var(--subtle); display: grid; gap: 5px; font-size: 14px; line-height: 1.5; }
.weather-city, .weather-conditions { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.weather-city svg, .weather-conditions svg { flex: none; color: var(--rust); }
.weather-temperature { white-space: nowrap; font-variant-numeric: tabular-nums; }
.date-link:hover time { color: var(--rust); }
.date-link time {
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
.notes { display: grid; gap: 24px; margin: 0; padding: 0; list-style: none; }
.legacy-body + .notes { margin-top: 28px; }
.notes li { display: grid; grid-template-columns: 3.5rem minmax(0, 1fr); gap: 16px; align-items: baseline; }
.note-time {
  color: var(--rust);
  font: 16px/1.5 Georgia, serif;
  font-variant-numeric: lining-nums tabular-nums;
  letter-spacing: .04em;
}
.note-body :deep(figure:last-child) { margin-bottom: 0; }
h2 {
  margin-block: clamp(26px, 4vh, 45px) 22px;
  font: 700 clamp(36px, 3.4vw, 54px)/1.3 var(--script);
  letter-spacing: .08em;
}
@media (min-width: 821px) and (max-height: 820px) {
  article { padding-bottom: 26px; }
  h2 { margin-block: 20px 14px; }
}
@media (max-width: 820px) {
  .entry-meta { gap: 12px 16px; padding-right: 30px; }
  .entry-weather { font-size: 12px; }
  .date-link time { font-size: 13px; gap: 1px 13px; }
  .notes { gap: 20px; }
  .notes li { grid-template-columns: minmax(0, 1fr); gap: 4px; }
  .note-time { font-size: 14px; }
  .day { font-size: 44px; padding-right: 13px; }
  h2 { margin-block: 22px 14px; font-size: 32px; }
}
</style>
