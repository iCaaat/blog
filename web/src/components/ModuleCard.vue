<script setup>
import { ArrowUpRight, LayoutGrid } from '@lucide/vue'
import { RouterLink } from 'vue-router'

defineProps({
  entry: { type: Object, required: true },
  variant: { type: String, default: 'compact' },
})
</script>

<template>
  <component
    :is="entry.to ? RouterLink : 'article'"
    :to="entry.to"
    class="module-card"
    :class="[`module-card--${variant}`, { 'module-available': entry.to, 'module-featured': entry.featured }]"
  >
    <img v-if="variant === 'cover' && entry.cover" class="module-cover" :src="entry.cover" alt="" loading="lazy" />
    <span v-else class="module-icon">
      <component :is="entry.icon ?? LayoutGrid" :size="24" :stroke-width="1.65" aria-hidden="true" />
    </span>
    <div class="module-copy">
      <h3>{{ entry.name }}</h3>
      <p>{{ entry.description }}</p>
    </div>
    <ArrowUpRight v-if="entry.to" class="module-action" :size="20" aria-hidden="true" />
    <span v-else class="module-status">规划中</span>
  </component>
</template>

<style scoped>
.module-card {
  display: grid;
  min-width: 0;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}
.module-available:hover { border-color: var(--color-accent); }
.module-icon {
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  border-radius: 8px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
}
.module-copy h3 { font-size: 20px; overflow-wrap: anywhere; }
.module-copy p { margin-top: 5px; color: var(--color-muted); font-size: 14px; }
.module-status { color: var(--color-muted); font-size: 12px; white-space: nowrap; }
.module-action { color: var(--color-accent); }

.module-card--compact {
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 16px;
  padding: 19px 20px;
}
html:is([data-theme='manual'], [data-theme='magazine']) .module-card--compact {
  grid-template-columns: minmax(0, 1fr) auto;
  align-content: start;
  align-items: start;
  min-height: 152px;
}
html:is([data-theme='manual'], [data-theme='magazine']) .module-card--compact .module-copy { grid-column: 1 / -1; grid-row: 2; }
html:is([data-theme='manual'], [data-theme='magazine']) .module-card--compact :is(.module-action, .module-status) { grid-column: 2; grid-row: 1; }
html[data-theme='magazine'] .module-card--compact.module-featured {
  align-content: end;
  color: var(--color-on-accent);
  background: var(--color-accent);
}
html[data-theme='magazine'] .module-card--compact.module-featured:hover { filter: brightness(1.12); }
html[data-theme='magazine'] .module-card--compact.module-featured h3 { font-size: clamp(24px, 4vw, 42px); }
html[data-theme='magazine'] .module-card--compact.module-featured :is(p, .module-action) { color: var(--color-on-accent); }

.module-card--cover {
  grid-template-columns: minmax(0, 1fr) auto;
  grid-template-rows: auto 1fr;
  align-items: start;
  gap: 14px 8px;
  border: 0;
  border-radius: 0;
  background: transparent;
}
.module-cover {
  grid-column: 1 / -1;
  aspect-ratio: 2.4;
  border-radius: var(--radius-card);
  background: var(--color-image-placeholder);
  object-fit: cover;
}
.module-card--cover > .module-icon { grid-column: 1 / -1; }
.module-card--cover :is(.module-status, .module-action) { margin-top: 3px; }
.module-card--cover.module-available:hover h3 { color: var(--color-accent); text-decoration: underline; text-underline-offset: 4px; }
.module-card--cover.module-available:hover .module-cover { filter: brightness(1.08); }
.module-card--cover p { text-wrap: balance; }

@media (max-width: 680px) {
  .module-card--cover {
    grid-template-columns: clamp(74px, 23vw, 114px) minmax(0, 1fr) auto;
    grid-template-rows: auto;
    align-items: center;
    gap: 12px;
  }
  .module-card--cover > :is(.module-cover, .module-icon) { grid-column: 1; }
  .module-cover { aspect-ratio: 1.18; }
  .module-card--compact { padding: 13px 12px; gap: 10px; }
  .module-icon { width: 36px; height: 36px; }
  .module-copy h3 { font-size: 17px; }
  .module-copy p { font-size: 13px; }
}
</style>
