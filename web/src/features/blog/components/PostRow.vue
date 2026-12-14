<script setup>
import { ArrowUpRight } from '@lucide/vue'
import { RouterLink } from 'vue-router'

defineProps({
  post: { type: Object, required: true },
  preview: Boolean,
})
</script>

<template>
  <li>
    <RouterLink class="post-row" :class="{ 'post-preview': preview }" :to="{ name: 'post', params: { slug: post.slug } }">
      <time :datetime="post.publishedAt ?? post.date">{{ (post.publishedAt ?? post.date).slice(0, 10).replaceAll('-', '.') }}</time>
      <div class="post-copy">
        <div class="post-row-title">{{ post.title }}</div>
        <p>{{ post.excerpt }}</p>
      </div>
      <span class="topic-label">{{ post.category }}</span>
      <ArrowUpRight :size="17" aria-hidden="true" />
    </RouterLink>
  </li>
</template>

<style scoped>
.post-row {
  display: grid;
  grid-template-columns: 105px minmax(0, 1fr) auto auto;
  gap: 20px;
  align-items: center;
  padding-block: 16px;
  border-bottom: 1px solid var(--color-border);
}
.post-row:hover .post-row-title { color: var(--color-accent); text-decoration: underline; text-underline-offset: 4px; }
.post-row time { color: var(--color-muted); font-size: 12px; font-variant-numeric: tabular-nums; }
.post-row-title { font-size: 17px; font-weight: 700; }
.post-row p { margin-top: 3px; color: var(--color-muted); font-size: 13px; line-height: 1.75; }
.post-row svg { color: var(--color-accent); }
.topic-label { padding: 2px 8px; border-radius: 4px; color: var(--color-accent); background: var(--color-accent-soft); font-size: 12px; }
@media (max-width: 680px) {
  .post-row { grid-template-columns: minmax(0, 1fr) auto auto; gap: 2px 10px; padding-block: 12px; }
  .post-row time { grid-column: 1 / -1; }
  .post-row p { display: none; }
  .post-row-title { font-size: 16px; }
}
.post-preview {
  grid-template-columns: auto minmax(0, 1fr) auto;
  gap: 10px 12px;
  padding: 0;
  border: none;
  overflow-wrap: anywhere;
}
.post-preview time { grid-area: 1 / 1; font-size: 13px; }
.post-preview .topic-label { grid-area: 1 / 2; justify-self: start; }
.post-preview svg { grid-area: 1 / 3; }
.post-preview .post-copy { grid-column: 1 / -1; }
.post-preview .post-row-title { font-size: clamp(18px, 1.7vw, 21px); line-height: 1.5; }
.post-preview p {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  margin-top: 6px;
  font-size: 14px;
}
</style>
