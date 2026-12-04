<script setup>
import { computed } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import PostRow from './components/PostRow.vue'
import { posts } from './posts'

const route = useRoute()
const categories = [...new Set(posts.map((post) => post.category))]
const category = computed(() => categories.find((value) => value === route.query.category))
const groups = computed(() => {
  const selected = category.value ? posts.filter((post) => post.category === category.value) : posts
  const byYear = new Map()
  for (const post of selected) {
    const year = post.date.slice(0, 4)
    if (!byYear.has(year)) byYear.set(year, [])
    byYear.get(year).push(post)
  }
  return byYear
})
</script>

<template>
  <header class="page-heading">
    <h1>文章归档</h1>
    <p>按年份翻阅，或从一个主题开始。</p>
  </header>

  <nav class="category-filter" aria-label="文章分类">
    <RouterLink :to="{ name: 'posts' }" custom v-slot="{ href, navigate }">
      <a :href="href" :class="{ selected: !category }" :aria-current="!category ? 'page' : undefined" @click="navigate">全部</a>
    </RouterLink>
    <RouterLink
      v-for="label in categories"
      :key="label"
      :to="{ name: 'posts', query: { category: label } }"
      custom
      v-slot="{ href, navigate }"
    >
      <a :href="href" :class="{ selected: label === category }" :aria-current="label === category ? 'page' : undefined" @click="navigate">{{ label }}</a>
    </RouterLink>
  </nav>

  <section v-for="[year, entries] in groups" :key="year" class="archive-group" :aria-labelledby="`year-${year}`">
    <h2 :id="`year-${year}`">{{ year }}</h2>
    <ul class="post-list">
      <PostRow v-for="post in entries" :key="post.slug" :post="post" />
    </ul>
  </section>
</template>

<style scoped>
.category-filter { display: flex; flex-wrap: wrap; gap: 8px; margin-bottom: 36px; }
.category-filter a {
  padding: 5px 13px;
  border: 1px solid var(--color-border);
  border-radius: 5px;
  color: var(--color-muted);
  background: var(--color-surface);
  font-size: 13px;
  font-weight: 600;
}
.category-filter a:hover { border-color: var(--color-accent); color: var(--color-accent); }
.category-filter .selected, .category-filter .selected:hover { border-color: var(--color-accent); color: var(--color-on-accent); background: var(--color-accent); }
.archive-group { display: grid; grid-template-columns: 120px minmax(0, 1fr); gap: 22px; margin-bottom: 36px; }
.archive-group:last-child { margin-bottom: 60px; }
.archive-group h2 { padding-top: 12px; font-size: 25px; color: var(--color-accent); }

@media (max-width: 680px) {
  .category-filter { margin-bottom: 24px; }
  .archive-group { grid-template-columns: 1fr; gap: 10px; margin-bottom: 26px; }
  .archive-group h2 { padding-top: 0; }
}
</style>
