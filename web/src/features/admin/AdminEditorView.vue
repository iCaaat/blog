<script setup>
import { computed } from 'vue'
import { ArrowLeft, Code, Eye } from '@lucide/vue'
import { ElButton, ElInput } from 'element-plus'
import { RouterLink, useRoute } from 'vue-router'
import { sampleArticles } from './sampleArticles'

const route = useRoute()
const article = computed(() => sampleArticles.find(({ slug }) => slug === route.params.slug))
const isNew = computed(() => !route.params.slug)
const markdown = computed(() => {
  const post = article.value
  return post ? `# ${post.title}\n\n${post.excerpt}\n\n## ${post.heading}\n\n${post.paragraph}` : ''
})
</script>

<template>
  <header class="editor-heading">
    <RouterLink class="text-link" :to="{ name: 'admin-posts' }"><ArrowLeft :size="16" aria-hidden="true" /> 文章管理</RouterLink>
    <h1 v-if="article">文章编辑器</h1>
    <h1 v-else-if="isNew">新建文章</h1>
    <h1 v-else>示例文章未找到</h1>
    <p v-if="article || isNew">只读界面预览</p>
  </header>

  <div v-if="article || isNew" class="editor-workspace">
    <div class="editor-meta">
      <label>
        <span>标题</span>
        <ElInput :model-value="article?.title ?? ''" placeholder="输入文章标题" readonly />
      </label>
      <label>
        <span>分类</span>
        <ElInput :model-value="article?.category ?? ''" placeholder="选择分类" readonly />
      </label>
      <label>
        <span>链接标识</span>
        <ElInput :model-value="article?.slug ?? ''" placeholder="例如 my-first-post" readonly />
      </label>
    </div>

    <div class="editor-panes">
      <section class="editor-pane" aria-labelledby="markdown-heading">
        <h2 id="markdown-heading"><Code :size="17" aria-hidden="true" /> Markdown</h2>
        <ElInput
          :model-value="markdown"
          type="textarea"
          :rows="12"
          placeholder="在这里编写正文"
          aria-labelledby="markdown-heading"
          resize="none"
          readonly
        />
      </section>

      <section class="editor-pane" aria-labelledby="preview-heading">
        <h2 id="preview-heading"><Eye :size="17" aria-hidden="true" /> 预览示例</h2>
        <article v-if="article" class="article-example">
          <h3>{{ article.title }}</h3>
          <p>{{ article.excerpt }}</p>
          <h4>{{ article.heading }}</h4>
          <p>{{ article.paragraph }}</p>
        </article>
        <p v-else class="preview-empty">文章预览将在这里显示。</p>
      </section>
    </div>

    <div class="editor-actions">
      <ElButton disabled>保存草稿</ElButton>
      <ElButton type="primary" disabled>发布文章</ElButton>
    </div>
  </div>
</template>

<style scoped>
.editor-heading { margin-bottom: 22px; }
h1 { margin-top: 7px; font-size: clamp(31px, 4vw, 44px); }
.editor-heading p { margin-top: 3px; color: var(--color-muted); font-size: 14px; }
.editor-workspace {
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  background: var(--color-surface);
}
.editor-meta {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(0, .8fr) minmax(0, 1.1fr);
  gap: 14px;
  padding: 16px;
}
.editor-meta label { display: grid; min-width: 0; gap: 6px; }
.editor-meta label > span { color: var(--color-muted); font-size: 13px; font-weight: 700; }
.editor-panes {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  border-block: 1px solid var(--color-border);
}
.editor-pane { min-width: 0; }
.editor-pane + .editor-pane { border-left: 1px solid var(--color-border); }
.editor-pane h2 {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 12px 16px;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-bg);
  color: var(--color-muted);
  font-size: 14px;
}
.editor-pane :deep(.el-textarea__inner) {
  padding: 15px 16px;
  border-radius: 0;
  background: var(--color-surface);
  box-shadow: none;
  color: var(--color-text);
  font: 13px/1.75 var(--font-code);
}
.editor-pane :deep(.el-textarea__inner:focus-visible) { outline-offset: -3px; }
.article-example { padding: 20px 18px; }
.article-example h3 { font-size: clamp(20px, 2.5vw, 28px); overflow-wrap: anywhere; }
.article-example h4 { margin-block: 17px 3px; font-size: 17px; }
.article-example p, .preview-empty { color: var(--color-muted); font-size: 14px; }
.article-example p { margin-top: 9px; }
.preview-empty { padding: 20px 18px; }
.editor-actions { display: flex; justify-content: flex-end; padding: 12px 16px; }
.editor-actions .el-button--primary {
  --el-button-disabled-bg-color: var(--color-accent-soft);
  --el-button-disabled-border-color: var(--color-border);
  --el-button-disabled-text-color: var(--color-muted);
}

@media (max-width: 560px) {
  .editor-meta { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 9px; padding: 12px; }
  .editor-meta label:first-child { grid-column: 1 / -1; }
  .editor-panes { grid-template-columns: 1fr; }
  .editor-pane + .editor-pane { border-top: 1px solid var(--color-border); border-left: 0; }
}
</style>
