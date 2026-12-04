<script setup>
import ModuleCard from '../../components/ModuleCard.vue'
import { moduleGroups } from '../../config/navigation'
</script>

<template>
  <header class="page-heading">
    <h1>站点导航</h1>
    <p>从这里访问博客和个人工具。</p>
  </header>

  <div class="module-grid">
    <div v-for="group in moduleGroups" :key="group.title" class="module-group">
      <h2 class="module-group-title">{{ group.title }}</h2>
      <ModuleCard v-for="entry in group.entries" :key="entry.id" :entry="entry" />
    </div>
  </div>
</template>

<style scoped>
.module-grid { margin-block: 32px 64px; }
.module-group + .module-group { margin-top: 25px; }
.module-group-title { margin-bottom: 10px; color: var(--color-muted); font-size: 13px; font-weight: 650; }
.module-group .module-card + .module-card { margin-top: 8px; }

html:is([data-theme='manual'], [data-theme='magazine']) .module-grid { display: grid; gap: 12px; }
html:is([data-theme='manual'], [data-theme='magazine']) .module-group { display: contents; }
html:is([data-theme='manual'], [data-theme='magazine']) .module-group-title { display: none; }
html:is([data-theme='manual'], [data-theme='magazine']) .module-group .module-card + .module-card { margin-top: 0; }
html[data-theme='manual'] .module-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
html[data-theme='magazine'] .module-grid { grid-template-columns: 1.25fr 1fr; }
html[data-theme='magazine'] .module-featured { grid-row: span 2; }

@media (max-width: 680px) {
  .module-grid { margin-block: 22px 42px; }
  html:is([data-theme='manual'], [data-theme='magazine']) .module-grid { grid-template-columns: 1fr; }
  html[data-theme='magazine'] .module-featured { grid-row: auto; }
}
</style>
