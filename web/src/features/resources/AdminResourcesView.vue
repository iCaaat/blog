<script setup>
import { ArrowUpRight, Ellipsis, Library, Plus, Search, Trash2 } from '@lucide/vue'
import { ElButton, ElDialog, ElDropdown, ElDropdownItem, ElDropdownMenu, ElInput, ElMessage, ElMessageBox, ElOption, ElSelect } from 'element-plus'
import 'element-plus/es/components/dialog/style/css'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import 'element-plus/es/components/dropdown/style/css'
import { computed, ref, watch } from 'vue'
import { onBeforeRouteLeave, RouterLink, useRouter, useRoute } from 'vue-router'
import { adminSession } from '../admin/adminSession'
import ToolResourceEditor from './ToolResourceEditor.vue'
import AdminToolIcon from './AdminToolIcon.vue'
import { adminResources } from './resourcesApi.js'
import { hasTag, tagOptions } from './tags.js'
import { defaultPlatforms, splitPlatforms } from './platforms.js'

const router = useRouter()
const route = useRoute()
const entries = ref([])
const loading = ref(false)
const error = ref('')
const attempt = ref(0)
const search = ref('')
const selectedTag = ref('')
const tags = computed(() => tagOptions(entries.value))
const edit = ref(null)
const editorOpen = ref(false)
const editorBusy = ref(false)
const updating = ref(null)
const categories = computed(() => [...new Set(entries.value.map((item) => item.category))])
const platforms = computed(() => [...new Set([
  ...defaultPlatforms,
  ...entries.value.flatMap((item) => splitPlatforms(item.platforms)),
])])
const matches = computed(() => {
  const query = search.value.trim().toLowerCase()
  return entries.value.filter((item) => hasTag(item, selectedTag.value) &&
    [item.name, item.category, item.description, item.platforms, ...(item.tags ?? [])]
      .some((text) => text?.toLowerCase().includes(query)))
})

const needsPublication = computed(() => matches.value.some(item =>
  !item.visible || (item.installer && item.installer.visibility !== 'PUBLIC')))

function report(failure) {
  if (failure.status === 401) {
    adminSession.clear()
    router.replace({ name: 'admin-login', query: { redirect: route.fullPath } })
  }
  return failure.message || '操作失败，请重试'
}

watch(attempt, async (_, __, onCleanup) => {
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  loading.value = true
  error.value = ''
  try {
    const result = await adminResources.list(controller.signal)
    if (!controller.signal.aborted) entries.value = result
  } catch (failure) {
    if (!controller.signal.aborted) error.value = report(failure)
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })

function openEditor(item = null) {
  edit.value = item
  editorOpen.value = true
}

function updateEntry(item) {
  entries.value = [...entries.value.filter(({ id }) => id !== item.id), item]
    .sort((a, b) => a.category.localeCompare(b.category, 'zh-CN') || a.name.localeCompare(b.name, 'zh-CN'))
}

function onSaved(item) {
  updateEntry(item)
  editorOpen.value = false
  ElMessage.success(item.visible ? '公开条目已更新' : '已保存，可在列表中显示条目')
}

async function toggle(item) {
  if (updating.value) return
  updating.value = item.id
  try {
    updateEntry(await adminResources.setVisible(item.id, !item.visible))
    ElMessage.success(item.visible ? '条目已隐藏' : '条目已显示')
  } catch (failure) {
    ElMessage.error(report(failure))
  } finally {
    updating.value = null
  }
}

async function remove(item) {
  if (updating.value) return
  updating.value = item.id
  try {
    try {
      await ElMessageBox.confirm(`确定删除「${item.name}」？关联的安装包会保留。`, '删除收藏条目', {
        confirmButtonText: '删除', cancelButtonText: '取消', confirmButtonClass: 'el-button--danger',
        type: 'warning',
      })
    } catch {
      return
    }
    await adminResources.remove(item.id)
    entries.value = entries.value.filter(({ id }) => id !== item.id)
    ElMessage.success('条目已删除')
  } catch (failure) {
    ElMessage.error(report(failure))
  } finally {
    updating.value = null
  }
}

async function setAllVisible(visible) {
  if (updating.value || loading.value || error.value) return
  const action = visible ? '显示' : '隐藏'
  updating.value = visible ? 'show-all' : 'hide-all'
  try {
    try {
      await ElMessageBox.confirm(
        `将${action}所有收藏条目，包括搜索结果之外的条目。安装包的公开状态保持原样。`,
        `一键${action}`, {
          confirmButtonText: `全部${action}`, cancelButtonText: '取消', type: 'warning',
        },
      )
    } catch {
      return
    }
    const { affected } = await adminResources.setAllVisible(visible)
    attempt.value += 1
    ElMessage.success(affected ? `已${action} ${affected} 个条目` : `所有条目均已${action}`)
  } catch (failure) {
    ElMessage.error(report(failure))
  } finally {
    updating.value = null
  }
}

async function publishList() {
  if (updating.value || !needsPublication.value) return
  const current = matches.value
  const items = current.map(({ id, installerFileId }) => ({ id, installerFileId }))
  const hidden = current.filter(item => !item.visible).length
  const files = new Set(current.filter(item => item.installer?.visibility === 'PRIVATE').map(item => item.installer.id))
  const selectedIds = new Set(items.map(item => item.id))
  const shared = entries.value.some(item => !selectedIds.has(item.id) && files.has(item.installerFileId))
  const notice = shared ? '部分安装包也被列表外的工具引用，公开后同一文件链接均可下载。' : ''
  updating.value = 'publish-list'
  try {
    try {
      await ElMessageBox.confirm(
        `当前列表共 ${items.length} 个工具，将显示 ${hidden} 个条目、公开 ${files.size} 个安装包。${notice}`,
        '一键公开当前列表', { confirmButtonText: '确认公开', cancelButtonText: '取消', type: 'warning' },
      )
    } catch {
      return
    }
    const { entriesShown, filesPublished } = await adminResources.publish(items)
    ElMessage.success(`已显示 ${entriesShown} 个条目，公开 ${filesPublished} 个安装包`)
    attempt.value += 1
  } catch (failure) {
    ElMessage.error(report(failure))
    if (failure.status === 409) attempt.value += 1
  } finally {
    updating.value = null
  }
}

onBeforeRouteLeave(() => !editorBusy.value)
</script>

<template>
  <div class="resources-admin">
    <header class="resources-heading">
      <div>
        <h1>工具收藏</h1>
        <RouterLink class="text-link" :to="{ name: 'resources' }">
          查看公开页 <ArrowUpRight :size="15" aria-hidden="true" />
        </RouterLink>
      </div>
      <ElButton type="primary" :disabled="loading || Boolean(error) || Boolean(updating)" @click="openEditor()">
        <Plus :size="16" aria-hidden="true" /> 新增工具
      </ElButton>
    </header>

    <section class="resource-panel" aria-label="收藏条目">
      <div class="resource-toolbar">
        <ElInput v-model="search" type="search" clearable aria-label="搜索收藏"
          placeholder="搜索名称、分类、平台或标签">
          <template #prefix><Search :size="16" aria-hidden="true" /></template>
        </ElInput>
        <ElSelect v-if="tags.length || selectedTag" v-model="selectedTag" clearable filterable
          class="tag-filter" aria-label="按标签筛选收藏" placeholder="全部标签">
          <ElOption v-for="tag in tags" :key="tag" :label="tag" :value="tag" />
        </ElSelect>
        <span v-if="!loading && !error" role="status">{{ matches.length }} 个条目</span>
        <div class="bulk-actions">
          <ElButton size="small" type="primary" :loading="updating === 'publish-list'"
            :disabled="!!updating || loading || !!error || !needsPublication"
            @click="publishList">一键公开</ElButton>
          <ElButton size="small" :loading="updating === 'hide-all'"
            :disabled="!!updating || loading || !!error || !entries.some((item) => item.visible)"
            @click="setAllVisible(false)">一键隐藏</ElButton>
          <ElButton size="small" :loading="updating === 'show-all'"
            :disabled="!!updating || loading || !!error || !entries.some((item) => !item.visible)"
            @click="setAllVisible(true)">一键显示</ElButton>
        </div>
      </div>
      <div v-if="loading" class="resource-state" role="status">正在读取收藏…</div>
      <div v-else-if="error" class="resource-state">
        <p role="alert">{{ error }}</p>
        <ElButton @click="attempt += 1">重试</ElButton>
      </div>
      <ul v-else-if="matches.length" class="resource-list">
        <li v-for="item in matches" :key="item.id">
          <div class="resource-copy">
            <h2><AdminToolIcon :item="item" /><span>{{ item.name }}</span></h2>
            <p>{{ item.category }} · {{ item.type === 'SOFTWARE' ? '软件' : '网页' }} · {{ item.visible ? '已显示' : '已隐藏' }}</p>
            <p v-if="item.tags?.length">{{ item.tags.join(' · ') }}</p>
            <p v-if="item.installer">安装包 {{ item.installer.name }} · {{ item.installer.visibility === 'PUBLIC' ? '公开' : '私有' }}</p>
          </div>
          <div class="row-actions">
            <ElButton size="small" :disabled="Boolean(updating)" :aria-label="'编辑 ' + item.name" @click="openEditor(item)">编辑</ElButton>
            <ElButton size="small" :loading="updating === item.id" :disabled="Boolean(updating)"
              :aria-label="(item.visible ? '隐藏 ' : '显示 ') + item.name" @click="toggle(item)">
              {{ item.visible ? '隐藏' : '显示' }}
            </ElButton>
            <ElDropdown trigger="click" :disabled="Boolean(updating)" @command="remove(item)">
              <ElButton size="small" :disabled="Boolean(updating)" :aria-label="item.name + ' 的更多操作'" title="更多操作">
                <Ellipsis :size="17" aria-hidden="true" />
              </ElButton>
              <template #dropdown>
                <ElDropdownMenu>
                  <ElDropdownItem command="delete"><Trash2 :size="14" aria-hidden="true" /> 删除条目</ElDropdownItem>
                </ElDropdownMenu>
              </template>
            </ElDropdown>
          </div>
        </li>
      </ul>
      <div v-else class="resource-state">
        <Library :size="23" aria-hidden="true" />
        <p>{{ search.trim() || selectedTag ? '没有找到匹配的条目' : '暂时没有收藏条目' }}</p>
        <ElButton v-if="search.trim() || selectedTag" size="small" @click="search = ''; selectedTag = ''">清除筛选</ElButton>
      </div>
    </section>

    <ElDialog v-model="editorOpen" append-to-body destroy-on-close :title="edit ? '编辑工具' : '新增工具'"
      width="min(640px, calc(100% - 28px))" top="5vh" :show-close="!editorBusy"
      :close-on-click-modal="false" :close-on-press-escape="!editorBusy">
      <ToolResourceEditor v-if="editorOpen" v-model:busy="editorBusy" :item="edit" :tags="tags" :categories="categories" :platforms="platforms"
        @saved="onSaved" @changed="attempt++" @cancel="editorOpen = false" />
    </ElDialog>
  </div>
</template>

<style scoped>
.resources-heading, .resource-toolbar, .resource-list li, .row-actions { display: flex; align-items: center; gap: 12px; }
.resources-heading { justify-content: space-between; margin-bottom: 20px; }
.resources-heading h1 { font-size: clamp(29px, 4vw, 42px); }
.resources-heading :deep(.el-button span) { gap: 5px; }
.resource-panel { border: 1px solid var(--color-border); border-radius: var(--radius-card); background: var(--color-surface); }
.resource-toolbar { flex-wrap: wrap; padding: 14px 16px; color: var(--color-muted); font-size: 13px; }
.resource-toolbar .el-input { width: min(310px, 100%); }
.tag-filter { width: min(150px, 100%); }
:is(.tag-filter, .resource-form) :deep(.el-select__wrapper.is-focused .el-select__input:focus-visible) {
  outline: none;
}
@media (forced-colors: active) {
  :is(.tag-filter, .resource-form) :deep(.el-select__wrapper.is-focused) {
    outline: 2px solid Highlight;
    outline-offset: -2px;
  }
}
.bulk-actions { display: flex; flex-wrap: wrap; gap: 6px; margin-inline-start: auto; }
.bulk-actions :deep(.el-button) { margin: 0; }
.resource-list { list-style: none; padding: 0; margin: 0; }
.resource-list li { justify-content: space-between; border-top: 1px solid var(--color-border); padding: 13px 16px; }
.resource-copy { min-width: 0; overflow-wrap: anywhere; }
.resource-copy h2 { display: flex; align-items: center; gap: 8px; font-size: 17px; }
.resource-copy h2 :deep(.tool-icon) { width: 28px; height: 28px; border-radius: 6px; }
.resource-copy h2 :deep(.tool-icon img), .resource-copy h2 :deep(.tool-icon svg) { width: 20px; height: 20px; }
.resource-copy p { color: var(--color-muted); font-size: 13px; }
.row-actions { flex-shrink: 0; gap: 6px; }
.row-actions :deep(.el-button) { margin: 0; }
.resource-state { display: grid; padding: 40px 12px; gap: 9px; justify-items: center; text-align: center; color: var(--color-muted); }
@media (max-width: 400px) {
  .resource-list li { align-items: start; flex-direction: column; gap: 7px; }
}
</style>
