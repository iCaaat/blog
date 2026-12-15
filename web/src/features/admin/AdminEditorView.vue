<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { ArrowLeft, Code, Eye, ImagePlus } from '@lucide/vue'
import { ElButton, ElInput, ElProgress } from 'element-plus'
import 'element-plus/es/components/progress/style/css'
import { onBeforeRouteLeave, onBeforeRouteUpdate, RouterLink, useRoute, useRouter } from 'vue-router'
import { getAdminPost, saveAdminPost, setPublication } from './adminPostsApi.js'
import { articleImageIds, renderMarkdown } from '../blog/markdown.js'
import { adminFilesApi } from '../files/adminFilesApi.js'
import { useImagePreview } from '../files/useImagePreview.js'

const route = useRoute()
const router = useRouter()
const id = computed(() => route.params.id || '')
const blank = () => ({ title: '', category: '', slug: '', excerpt: '', bodyMarkdown: '', coverUrl: '', coverAlt: '' })
const form = ref(blank())
const saved = ref(JSON.stringify(form.value))
const article = ref(null)
const loading = ref(true)
const pending = ref(false)
const error = ref('')
const notice = ref('')
const attempt = ref(0)
const ready = ref(false)
const editor = ref(null)
const imageInput = ref(null)
const uploading = ref(false)
const progress = ref(null)
const imageError = ref('')
let selection
const dirty = computed(() => JSON.stringify(form.value) !== saved.value)
const published = computed(() => article.value?.status === 'published')
const { loading: imagesLoading, failed: imagesFailed, resolve, retry } = useImagePreview(() => articleImageIds(form.value.bodyMarkdown))
const preview = computed(() => renderMarkdown(form.value.bodyMarkdown, resolve))

function chooseImage() {
  const textarea = editor.value.textarea
  selection = [textarea.selectionStart, textarea.selectionEnd]
  imageInput.value.click()
}

async function uploadImage(event) {
  const file = event.target.files[0]
  event.target.value = ''
  if (!file || uploading.value || pending.value) return
  uploading.value = true
  progress.value = 0
  imageError.value = ''
  try {
    const image = await adminFilesApi.upload(file, null, (percent) => { progress.value = percent }, 'ARTICLE_IMAGE')
    const [start, end] = selection
    const body = form.value.bodyMarkdown
    const reference = `![图片](article-image:${image.id})`
    form.value.bodyMarkdown = body.slice(0, start) + reference + body.slice(end)
    await nextTick()
    const textarea = editor.value.textarea
    textarea.focus()
    textarea.setSelectionRange(start + reference.length, start + reference.length)
  } catch (failure) {
    imageError.value = failure.status === 401 ? '登录已失效，重新登录后可继续上传图片。'
      : (failure.message || '图片上传失败，请重试')
  } finally {
    uploading.value = false
  }
}

function apply(post) {
  article.value = post
  const fields = blank()
  for (const field of Object.keys(fields)) fields[field] = post?.[field] ?? ''
  form.value = fields
  saved.value = JSON.stringify(fields)
}

watch([id, attempt], async ([postId], _, onCleanup) => {
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  // A newly saved draft is already in memory when its URL changes.
  if (postId && article.value?.id === postId && ready.value) return
  loading.value = true
  ready.value = false
  error.value = ''
  notice.value = ''
  imageError.value = ''
  try {
    const post = postId ? await getAdminPost(postId, controller.signal) : null
    if (controller.signal.aborted) return
    apply(post)
    ready.value = true
  } catch (failure) {
    if (!controller.signal.aborted) error.value = failure.status === 404 ? '文章未找到' : (failure.message || '文章加载失败')
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })

async function perform(action) {
  if (pending.value || uploading.value) return
  pending.value = true
  error.value = ''
  notice.value = ''
  try {
    if (action === 'unpublish') {
      apply(await setPublication(id.value, false))
      notice.value = '已撤回为草稿'
      return
    }
    const creating = !id.value
    if (creating || dirty.value) apply(await saveAdminPost(id.value, form.value))
    // Keep the draft address even if the subsequent publish request fails.
    if (creating) await router.replace({ name: 'admin-editor', params: { id: article.value.id } })
    if (action === 'publish') apply(await setPublication(article.value.id, true))
    notice.value = published.value ? '公开文章已更新' : '草稿已保存'
  } catch (failure) {
    error.value = failure.status === 401 ? '登录已失效。请在另一标签页登录，或保留正文后重新登录。'
      : (failure.message || '操作失败，请重试')
  } finally {
    pending.value = false
  }
}

function allowNavigation() {
  return !pending.value && !uploading.value && (!dirty.value || window.confirm('有未保存的修改，确定离开？'))
}

onBeforeRouteLeave(allowNavigation)
onBeforeRouteUpdate((to) => {
  if (to.params.id === id.value || (pending.value && !id.value && to.params.id === article.value?.id)) return true
  return allowNavigation()
})

function beforeUnload(event) {
  if (!dirty.value && !pending.value && !uploading.value) return
  event.preventDefault()
  event.returnValue = ''
}

onMounted(() => window.addEventListener('beforeunload', beforeUnload))
onUnmounted(() => window.removeEventListener('beforeunload', beforeUnload))
</script>

<template>
  <header class="editor-heading">
    <RouterLink class="text-link" :to="{ name: 'admin-posts' }"><ArrowLeft :size="16" aria-hidden="true" /> 文章管理</RouterLink>
    <h1>{{ id ? '文章编辑器' : '新建文章' }}</h1>
    <p v-if="ready">{{ published ? '已发布' : '草稿' }}<span v-if="dirty"> · 有未保存的修改</span></p>
    <RouterLink v-if="published" class="text-link" :to="{ name: 'post', params: { slug: article.slug } }">查看公开文章</RouterLink>
  </header>

  <p v-if="loading" role="status">正在加载文章…</p>
  <div v-else-if="!ready">
    <p role="alert">{{ error }}</p>
    <ElButton @click="attempt++">重试</ElButton>
  </div>
  <form v-else class="editor-workspace" @submit.prevent="perform('save')">
    <div class="editor-meta">
      <label>
        <span>标题</span>
        <ElInput v-model="form.title" :maxlength="200" required :disabled="pending" />
      </label>
      <label>
        <span>分类</span>
        <ElInput v-model="form.category" :maxlength="80" required :disabled="pending" />
      </label>
      <label>
        <span>链接标识</span>
        <ElInput v-model="form.slug" placeholder="例如 my-first-post" :maxlength="160" required
          pattern="[a-z0-9]+(?:-[a-z0-9]+)*" :disabled="pending || published" />
      </label>
      <label class="excerpt-field">
        <span>摘要</span>
        <ElInput v-model="form.excerpt" type="textarea" :rows="2" :maxlength="500" :disabled="pending" />
      </label>
      <label>
        <span>封面地址</span>
        <ElInput v-model="form.coverUrl" :maxlength="512" :disabled="pending" />
      </label>
      <label>
        <span>封面替代文字</span>
        <ElInput v-model="form.coverAlt" :maxlength="255" :disabled="pending" />
      </label>
    </div>

    <div class="editor-panes">
      <section class="editor-pane" aria-labelledby="markdown-heading">
        <div class="pane-toolbar">
          <h2 id="markdown-heading"><Code :size="17" aria-hidden="true" /> Markdown</h2>
          <ElButton size="small" :disabled="pending || uploading" @click="chooseImage">
            <ImagePlus :size="16" aria-hidden="true" /> 上传图片
          </ElButton>
          <input ref="imageInput" type="file" accept="image/png,image/jpeg,image/gif" hidden @change="uploadImage" />
        </div>
        <div v-if="uploading" class="image-status" role="status">
          <span>{{ progress === 100 ? '正在验证图片…' : '正在上传图片…' }}</span>
          <ElProgress :percentage="progress ?? 0" :indeterminate="progress === null" :show-text="progress !== null" />
        </div>
        <p v-if="imageError" class="image-status" role="alert">{{ imageError }}</p>
        <ElInput
          ref="editor"
          v-model="form.bodyMarkdown"
          type="textarea"
          :rows="12"
          placeholder="在这里编写正文"
          aria-labelledby="markdown-heading"
          resize="none"
          :disabled="pending"
          :readonly="uploading"
        />
      </section>

      <section class="editor-pane" aria-labelledby="preview-heading">
        <div class="pane-toolbar"><h2 id="preview-heading"><Eye :size="17" aria-hidden="true" /> 文章预览</h2></div>
        <p v-if="imagesLoading" class="image-status" role="status">正在加载正文图片…</p>
        <div v-if="imagesFailed" class="image-status">
          <span role="alert">有正文图片无法预览。</span>
          <ElButton size="small" @click="retry">重试图片预览</ElButton>
        </div>
        <article v-if="form.title || form.excerpt || preview" class="article-example">
          <h3 v-if="form.title">{{ form.title }}</h3>
          <p v-if="form.excerpt">{{ form.excerpt }}</p>
          <div class="preview-content" v-html="preview" />
        </article>
        <p v-else class="preview-empty">文章预览将在这里显示。</p>
      </section>
    </div>

    <div class="editor-actions">
      <p v-if="error" role="alert">{{ error }}</p>
      <p v-else-if="notice" role="status">{{ notice }}</p>
      <ElButton v-if="published" :disabled="pending || uploading || dirty" @click="perform('unpublish')">撤回发布</ElButton>
      <ElButton :type="published ? 'primary' : 'default'" native-type="submit" :disabled="pending || uploading || (!!id && !dirty)">
        {{ published ? '保存公开修改' : '保存草稿' }}
      </ElButton>
      <ElButton v-if="!published" type="primary" :disabled="pending || uploading || !form.title.trim() || !form.category.trim()
          || !form.slug || !form.excerpt.trim() || !form.bodyMarkdown.trim()" @click="perform('publish')">发布文章</ElButton>
    </div>
  </form>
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
.excerpt-field { grid-column: 1 / -1; }
.editor-panes {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  border-block: 1px solid var(--color-border);
}
.editor-pane { min-width: 0; }
.editor-pane + .editor-pane { border-left: 1px solid var(--color-border); }
.pane-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 49px;
  gap: 8px;
  padding: 8px 16px;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-bg);
}
.pane-toolbar h2 {
  display: flex;
  align-items: center;
  gap: 7px;
  color: var(--color-muted);
  font-size: 14px;
}
.pane-toolbar :deep(.el-button span) { gap: 4px; }
.image-status { display: grid; justify-items: start; gap: 5px; padding: 9px 16px; color: var(--color-muted); font-size: 13px; }
.image-status :deep(.el-progress) { width: 100%; }
.image-status[role="alert"], .image-status [role="alert"] { color: var(--el-color-danger); }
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
.editor-actions { display: flex; flex-wrap: wrap; align-items: center; justify-content: flex-end; gap: 8px; padding: 12px 16px; }
.editor-actions p { margin-right: auto; color: var(--color-muted); }
.editor-actions .el-button + .el-button { margin-left: 0; }
.preview-content { overflow-wrap: anywhere; margin-top: 12px; line-height: 1.7; }
.preview-content :deep(img) { max-width: 100%; height: auto; }
.preview-content :deep(pre) { overflow: auto; padding: 12px; background: var(--color-code-bg); color: var(--color-code-text); }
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
