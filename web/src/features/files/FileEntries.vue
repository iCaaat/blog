<script setup>
import { ArrowUpRight, ChevronRight, Folder } from '@lucide/vue'
import { RouterLink } from 'vue-router'

defineProps({
  folders: { type: Array, required: true },
  files: { type: Array, required: true },
  viewMode: { type: String, required: true },
  folderLink: { type: Function, required: true },
  fileTypes: { type: Object, required: true },
  iconFor: { type: Function, default: () => undefined },
})
const emit = defineEmits(['open'])
</script>

<template>
  <table v-if="viewMode === 'list'" class="file-table" aria-label="当前目录的文件和文件夹">
    <colgroup>
      <col />
      <col class="type-col" />
      <col class="size-col" />
      <col class="date-col" />
      <col class="actions-col" />
    </colgroup>
    <thead>
      <tr>
        <th scope="col">名称</th>
        <th scope="col" class="type-cell">类型</th>
        <th scope="col" class="size-cell">大小</th>
        <th scope="col" class="date-cell">更新时间</th>
        <th scope="col" aria-label="操作"></th>
      </tr>
    </thead>
    <tbody>
      <tr v-for="folder in folders" :key="folder.path">
        <td>
          <RouterLink class="item-link" :to="folderLink(folder.path)" :aria-label="folder.name" aria-current-value="false">
            <span class="item-icon folder-icon"><Folder :size="19" aria-hidden="true" /></span>
            <span class="item-copy">
              <span class="item-name">{{ folder.name }}</span>
              <span class="mobile-meta">文件夹</span>
            </span>
            <ChevronRight class="item-arrow" :size="16" aria-hidden="true" />
          </RouterLink>
        </td>
        <td class="type-cell">文件夹</td>
        <td class="size-cell">—</td>
        <td class="date-cell"><time :datetime="folder.modified">{{ folder.modified }}</time></td>
        <td><slot name="actions" :entry="folder" :folder="true" /></td>
      </tr>
      <tr v-for="file in files" :key="file.id ?? file.name">
        <td>
          <button class="item-link" type="button" :aria-label="file.name" @click="emit('open', file)">
            <span class="item-icon">
              <img v-if="iconFor(file)" class="embedded-icon" :src="iconFor(file)" alt="" />
              <component v-else :is="fileTypes[file.kind].icon" :size="19" aria-hidden="true" />
            </span>
            <span class="item-copy">
              <span class="item-name">{{ file.name }}</span>
              <span class="mobile-meta">{{ fileTypes[file.kind].label }} · {{ file.size }}{{ file.access ? ` · ${file.access}` : '' }}</span>
            </span>
            <ArrowUpRight class="item-arrow" :size="15" aria-hidden="true" />
          </button>
        </td>
        <td class="type-cell">{{ fileTypes[file.kind].label }}<span v-if="file.access" class="item-visibility">{{ file.access }}</span></td>
        <td class="size-cell">{{ file.size }}</td>
        <td class="date-cell"><time :datetime="file.modified">{{ file.modified }}</time></td>
        <td><slot name="actions" :entry="file" /></td>
      </tr>
    </tbody>
  </table>

  <ul v-else class="file-grid" role="list" aria-label="当前目录的文件和文件夹">
    <li v-for="folder in folders" :key="`folder:${folder.path}`" class="file-tile">
      <RouterLink
        class="tile-entry"
        :to="folderLink(folder.path)"
        :aria-label="folder.name"
        aria-current-value="false"
      >
        <span class="tile-visual folder-visual"><Folder :size="38" aria-hidden="true" /></span>
        <span class="tile-caption">
          <span class="item-name">{{ folder.name }}</span>
          <span class="tile-meta">文件夹</span>
        </span>
      </RouterLink>
      <div class="tile-actions"><slot name="actions" :entry="folder" :folder="true" /></div>
    </li>
    <li v-for="file in files" :key="`file:${file.id ?? file.name}`" class="file-tile">
      <button class="tile-entry" type="button" :aria-label="file.name" @click="emit('open', file)">
        <span class="tile-visual">
          <img v-if="file.src" :src="file.src" alt="" loading="lazy" />
          <img v-else-if="iconFor(file)" class="embedded-icon" :src="iconFor(file)" alt="" />
          <component v-else :is="fileTypes[file.kind].icon" :size="38" aria-hidden="true" />
        </span>
        <span class="tile-caption">
          <span class="item-name">{{ file.name }}</span>
          <span class="tile-meta">{{ fileTypes[file.kind].label }} · {{ file.size }}{{ file.access ? ` · ${file.access}` : '' }}</span>
        </span>
      </button>
      <div class="tile-actions"><slot name="actions" :entry="file" /></div>
    </li>
  </ul>
</template>

<style scoped>
.file-table { width: 100%; border-collapse: collapse; table-layout: fixed; text-align: left; }
.type-col { width: 112px; }
.size-col { width: 86px; }
.date-col { width: 118px; }
.actions-col { width: 49px; }
.file-table thead { background: var(--color-bg); }
.file-table :is(th, td) { border-top: 1px solid var(--color-border); }
.file-table th { padding: 9px 0; color: var(--color-muted); font-size: 12px; font-weight: 750; }
.file-table th:first-child { padding-inline-start: 20px; }
.file-table td { color: var(--color-muted); font-size: 13px; }
.file-table tbody tr:hover { background: var(--color-accent-soft); }
.date-cell time, .size-cell { font-variant-numeric: tabular-nums; }
.item-link {
  display: flex;
  width: 100%;
  min-height: 62px;
  align-items: center;
  gap: 11px;
  padding: 9px 15px 9px 20px;
  border: 0;
  background: transparent;
  color: var(--color-text);
  cursor: pointer;
  text-align: left;
}
.item-link:focus-visible { outline-offset: -3px; }
.item-icon {
  display: grid;
  place-items: center;
  width: 35px;
  height: 35px;
  flex: 0 0 35px;
  border-radius: 7px;
  background: var(--color-bg);
  color: var(--color-muted);
}
.item-icon.folder-icon { background: var(--color-accent-soft); color: var(--color-accent); }
.item-copy { min-width: 0; }
.item-name { display: block; font-size: 14px; font-weight: 700; overflow-wrap: anywhere; }
.item-arrow { margin-inline-start: auto; color: var(--color-muted); }
.item-link:hover .item-arrow { color: var(--color-accent); }
.mobile-meta { display: none; }
.file-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(142px, 1fr));
  gap: 12px;
  margin: 0;
  padding: 16px 20px 20px;
  border-top: 1px solid var(--color-border);
  list-style: none;
}
.file-tile { position: relative; min-width: 0; }
.tile-entry {
  display: flex;
  flex-direction: column;
  width: 100%;
  height: 100%;
  padding: 0;
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-card);
  background: var(--color-surface);
  color: var(--color-text);
  text-align: left;
  cursor: pointer;
}
.tile-entry:hover { border-color: var(--color-accent); }
.tile-visual {
  display: grid;
  place-items: center;
  width: 100%;
  aspect-ratio: 1.7;
  overflow: hidden;
  background: var(--color-bg);
  color: var(--color-muted);
}
.tile-visual.folder-visual { background: var(--color-accent-soft); color: var(--color-accent); }
.tile-visual img { width: 100%; height: 100%; min-height: 0; object-fit: cover; }
.item-icon .embedded-icon { width: 25px; height: 25px; object-fit: contain; }
.tile-visual .embedded-icon { width: min(64px, 65%); height: auto; aspect-ratio: 1; object-fit: contain; }
.tile-caption { display: grid; gap: 3px; padding: 8px 10px 10px; }
.tile-meta { color: var(--color-muted); font-size: 12px; }
.tile-actions { position: absolute; inset: 6px 6px auto auto; }
.tile-actions :deep(.file-actions-trigger) {
  border-color: var(--color-border);
  background: var(--color-surface);
}
.item-visibility { display: block; font-size: 11px; }

@container (max-width: 530px) {
  .type-col, .size-col, .date-col, .type-cell, .size-cell, .date-cell { display: none; }
  .file-table th:first-child { padding-inline-start: 14px; }
  .item-link { padding-inline: 14px; }
  .mobile-meta { display: block; color: var(--color-muted); font-size: 12px; }
  .actions-col { width: 42px; }
  .file-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); padding: 12px; gap: 9px; }
}
</style>
