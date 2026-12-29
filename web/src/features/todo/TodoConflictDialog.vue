<script setup>
import { computed, ref, watch } from 'vue'
import { AlertTriangle } from '@lucide/vue'
import { ElButton, ElDialog } from 'element-plus'
import 'element-plus/es/components/dialog/style/css'
import { diffTodoData } from './todoDiff.js'
import { emptyTodoData, flattenTasks } from './todoSnapshot.js'

const props = defineProps({
  conflict: { type: Object, default: null },
  busy: Boolean,
})
const emit = defineEmits(['use-remote', 'use-local', 'defer'])

const mode = ref('diff')
watch(() => props.conflict, () => { mode.value = 'diff' })

const diff = computed(() => {
  if (!props.conflict) return null
  return diffTodoData(props.conflict.localData, props.conflict.remote.data || emptyTodoData())
})

const remoteTimeText = computed(() => {
  const value = props.conflict?.remote?.updatedAt
  if (!value) return '尚无时间'
  const d = new Date(value)
  return Number.isNaN(d.getTime()) ? value : d.toLocaleString('zh-CN')
})

const localPreviewList = computed(() => diff.value ? flattenTasks(diff.value.localNormalized.tasks) : [])
const remotePreviewList = computed(() => diff.value ? flattenTasks(diff.value.remoteNormalized.tasks) : [])
</script>

<template>
  <ElDialog :model-value="Boolean(conflict)" width="min(760px, calc(100vw - 24px))"
    :close-on-click-modal="false" :show-close="!busy" :close-on-press-escape="!busy"
    append-to-body @close="emit('defer')">
    <template #header>
      <div class="conflict-head">
        <AlertTriangle :size="18" class="warn-icon" aria-hidden="true" />
        <strong>检测到多端版本冲突</strong>
      </div>
    </template>

    <div v-if="conflict && diff" class="conflict-wrap">
      <p class="conflict-desc">
        云端数据已被其他页面或桌面端更新。请先核对差异再决定保留哪一版；选择覆盖前，服务器会自动把云端旧版归档至历史快照。
      </p>

      <div class="meta-grid">
        <div class="meta-card local">
          <strong>当前页面修改</strong>
          <span>基于 v{{ conflict.localVersion }} · 共 {{ diff.summary.localTaskTotal }} 项任务</span>
        </div>
        <div class="meta-card remote">
          <strong>云端最新版本</strong>
          <span>版本 v{{ conflict.remote.version }} · 共 {{ diff.summary.remoteTaskTotal }} 项任务 · {{ remoteTimeText }}</span>
        </div>
      </div>

      <div class="view-tabs" role="tablist" aria-label="冲突查看模式">
        <button type="button" role="tab" :aria-selected="mode === 'diff'" @click="mode = 'diff'">
          差异明细
          <small>{{ diff.summary.changedCount + diff.summary.localOnlyCount + diff.summary.remoteOnlyCount }}</small>
        </button>
        <button type="button" role="tab" :aria-selected="mode === 'full'" @click="mode = 'full'">
          双端全量预览
        </button>
      </div>

      <div v-if="mode === 'diff'" class="diff-scroll">
        <p v-if="!diff.hasChanges" class="diff-empty">双端任务内容完全一致，可直接采用云端版本更新版本号。</p>

        <section v-if="diff.tasks.changed.length" class="diff-section">
          <h3>内容变更（{{ diff.tasks.changed.length }}）</h3>
          <article v-for="item in diff.tasks.changed" :key="item.id" class="diff-card changed">
            <strong>{{ item.path }}</strong>
            <ul>
              <li v-for="(c, idx) in item.changes" :key="idx">
                <span class="tag">{{ c.field }}</span>
                <del>{{ c.from }}</del>
                <span aria-hidden="true">→</span>
                <ins>{{ c.to }}</ins>
              </li>
            </ul>
          </article>
        </section>

        <section v-if="diff.tasks.localOnly.length" class="diff-section">
          <h3>仅当前页面存在（{{ diff.tasks.localOnly.length }}）</h3>
          <article v-for="item in diff.tasks.localOnly" :key="item.id" class="diff-card added">
            <span class="badge add">+ 本地</span>
            <strong>{{ item.path }}</strong>
            <small>{{ item.done ? '已完成' : '待办' }} · {{ item.groupName }}</small>
          </article>
        </section>

        <section v-if="diff.tasks.remoteOnly.length" class="diff-section">
          <h3>仅云端存在（{{ diff.tasks.remoteOnly.length }}）</h3>
          <article v-for="item in diff.tasks.remoteOnly" :key="item.id" class="diff-card removed">
            <span class="badge remove">- 云端</span>
            <strong>{{ item.path }}</strong>
            <small>{{ item.done ? '已完成' : '待办' }} · {{ item.groupName }}</small>
          </article>
        </section>

        <section v-if="diff.groups.changed.length || diff.groups.localOnly.length || diff.groups.remoteOnly.length || diff.placement.length" class="diff-section">
          <h3>分组与设置差异</h3>
          <article v-for="g in diff.groups.changed" :key="'gc-' + g.id" class="diff-card changed">
            <strong>分组「{{ g.name }}」</strong>
            <ul>
              <li v-for="(c, idx) in g.changes" :key="idx">
                <span class="tag">{{ c.field }}</span><del>{{ c.from }}</del> → <ins>{{ c.to }}</ins>
              </li>
            </ul>
          </article>
          <article v-for="g in diff.groups.localOnly" :key="'gl-' + g.id" class="diff-card added">
            <span class="badge add">+ 分组</span><strong>{{ g.name }}</strong>
          </article>
          <article v-for="g in diff.groups.remoteOnly" :key="'gr-' + g.id" class="diff-card removed">
            <span class="badge remove">- 分组</span><strong>{{ g.name }}</strong>
          </article>
          <article v-for="(p, idx) in diff.placement" :key="'pl-' + idx" class="diff-card changed">
            <span class="tag">{{ p.label }}新增位置</span><del>{{ p.from }}</del> → <ins>{{ p.to }}</ins>
          </article>
        </section>
      </div>

      <div v-else class="full-grid">
        <section class="full-col">
          <h3>当前页面（{{ localPreviewList.length }}）</h3>
          <ul v-if="localPreviewList.length">
            <li v-for="task in localPreviewList" :key="task.id" :class="{ done: task.done }">
              <span>{{ task.done ? '✓' : '○' }}</span>
              <span>{{ task.text || '（空）' }}</span>
            </li>
          </ul>
          <p v-else class="diff-empty">暂无任务</p>
        </section>
        <section class="full-col">
          <h3>云端 v{{ conflict.remote.version }}（{{ remotePreviewList.length }}）</h3>
          <ul v-if="remotePreviewList.length">
            <li v-for="task in remotePreviewList" :key="task.id" :class="{ done: task.done }">
              <span>{{ task.done ? '✓' : '○' }}</span>
              <span>{{ task.text || '（空）' }}</span>
            </li>
          </ul>
          <p v-else class="diff-empty">暂无任务</p>
        </section>
      </div>
    </div>

    <template #footer>
      <div class="conflict-footer">
        <ElButton :disabled="busy" @click="emit('defer')">暂不处理</ElButton>
        <ElButton :disabled="busy" @click="emit('use-remote')">采用云端 v{{ conflict?.remote?.version }}</ElButton>
        <ElButton type="primary" :loading="busy" @click="emit('use-local')">
          用当前修改覆盖云端（v{{ (conflict?.remote?.version ?? 0) + 1 }}）
        </ElButton>
      </div>
    </template>
  </ElDialog>
</template>

<style scoped>
.conflict-head { display: flex; align-items: center; gap: 8px; }
.warn-icon { color: var(--el-color-warning); }
.conflict-wrap { display: grid; gap: 12px; font-size: 13px; }
.conflict-desc { color: var(--color-muted); line-height: 1.55; }
.meta-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
.meta-card {
  padding: 10px 12px;
  border-radius: 8px;
  border: 1px solid var(--color-border);
  display: grid;
  gap: 3px;
  background: var(--color-bg);
}
.meta-card span { color: var(--color-muted); font-size: 12px; font-variant-numeric: tabular-nums; }
.view-tabs { display: flex; gap: 6px; border-bottom: 1px solid var(--color-border); }
.view-tabs button {
  padding: 7px 12px;
  border: 0;
  border-bottom: 2px solid transparent;
  background: transparent;
  color: var(--color-muted);
  cursor: pointer;
  font-size: 13px;
}
.view-tabs button[aria-selected='true'] { color: var(--color-accent); border-color: var(--color-accent); font-weight: 700; }
.view-tabs small { margin-left: 4px; padding: 1px 6px; border-radius: 999px; background: var(--color-accent-soft); color: var(--color-accent); font-size: 11px; }
.diff-scroll { max-height: 46vh; overflow-y: auto; display: grid; gap: 12px; padding-right: 4px; }
.diff-section { display: grid; gap: 6px; }
.diff-section h3 { font-size: 13px; color: var(--color-muted); }
.diff-card {
  padding: 9px 10px;
  border-radius: 8px;
  border: 1px solid var(--color-border);
  display: grid;
  gap: 4px;
  overflow-wrap: anywhere;
}
.diff-card.added { border-left: 3px solid #2e9a6d; }
.diff-card.removed { border-left: 3px solid #c95848; }
.diff-card.changed { border-left: 3px solid #c98f32; }
.diff-card ul { list-style: none; padding: 0; margin: 0; display: grid; gap: 3px; }
.diff-card li { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; font-size: 12px; }
.diff-card small { color: var(--color-muted); font-size: 12px; }
.diff-card del { color: #c95848; text-decoration: line-through; }
.diff-card ins { color: #2e9a6d; text-decoration: none; font-weight: 600; }
.tag, .badge {
  display: inline-block;
  padding: 1px 6px;
  border-radius: 4px;
  font-size: 11px;
  width: fit-content;
}
.tag { background: color-mix(in srgb, var(--color-border) 55%, transparent); color: var(--color-text); }
.badge.add { background: color-mix(in srgb, #2e9a6d 16%, transparent); color: #2e9a6d; }
.badge.remove { background: color-mix(in srgb, #c95848 16%, transparent); color: #c95848; }
.diff-empty { color: var(--color-muted); padding: 14px 4px; text-align: center; }
.full-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; max-height: 46vh; overflow-y: auto; }
.full-col { border: 1px solid var(--color-border); border-radius: 8px; padding: 10px; }
.full-col h3 { font-size: 13px; margin-bottom: 8px; }
.full-col ul { list-style: none; padding: 0; display: grid; gap: 4px; font-size: 13px; }
.full-col li { display: flex; gap: 6px; overflow-wrap: anywhere; }
.full-col li.done { color: var(--color-muted); text-decoration: line-through; }
.conflict-footer { display: flex; justify-content: flex-end; flex-wrap: wrap; gap: 8px; }
.conflict-footer :deep(.el-button) { margin: 0; }
@media (max-width: 600px) {
  .meta-grid, .full-grid { grid-template-columns: 1fr; }
}
</style>
