<script setup>
import { ElButton, ElInput, ElMessageBox, ElOption, ElSelect } from 'element-plus'
import 'element-plus/es/components/message-box/style/css'
import { computed, ref } from 'vue'
import { adminFilesApi } from '../files/adminFilesApi.js'
import ResourceInstallerPicker from './ResourceInstallerPicker.vue'
import { adminResources } from './resourcesApi.js'

const props = defineProps({
  item: { type: Object, default: null },
  categories: { type: Array, required: true },
})
const busy = defineModel('busy', { type: Boolean, default: false })
const emit = defineEmits(['saved', 'changed', 'cancel'])
const fields = ref({
  name: props.item?.name ?? '',
  type: props.item?.type ?? 'SOFTWARE',
  category: props.item?.category ?? '',
  description: props.item?.description ?? '',
  platforms: props.item?.platforms ?? '',
  websiteUrl: props.item?.websiteUrl ?? '',
  downloadUrl: props.item?.downloadUrl ?? '',
})
const installer = ref(props.item?.installer ?? null)
const mode = ref('')
const error = ref('')
const software = computed(() => fields.value.type === 'SOFTWARE')
const linked = computed(() => software.value && installer.value && installer.value.id === props.item?.installerFileId)

function report(failure) {
  error.value = failure.status === 401
    ? '登录已失效。请保留表单内容，重新登录后再试。'
    : failure.message || '操作失败，请重试'
}

function pick(file) {
  mode.value = ''
  error.value = ''
  installer.value = { id: file.id, name: file.name, visibility: file.visibility }
}

async function save() {
  if (busy.value) return
  error.value = ''
  if (!fields.value.name.trim() || !fields.value.category.trim() || !fields.value.description.trim()) {
    error.value = '请填写名称、分类和简介。'
    return
  }
  if (!software.value && !fields.value.websiteUrl.trim()) {
    error.value = '请填写网页访问地址。'
    return
  }
  busy.value = true
  try {
    const result = await adminResources.save(props.item?.id, {
      ...fields.value,
      downloadUrl: software.value ? fields.value.downloadUrl : '',
      installerFileId: software.value ? installer.value?.id ?? null : null,
    })
    emit('saved', result)
  } catch (failure) {
    report(failure)
  } finally {
    busy.value = false
  }
}

async function toggleInstaller() {
  if (!linked.value || busy.value) return
  const target = installer.value
  const makePublic = target.visibility !== 'PUBLIC'
  busy.value = true
  error.value = ''
  try {
    try {
      await ElMessageBox.confirm(makePublic
        ? '公开后，拿到文件链接的人都可以下载安装包。'
        : '转为私有后，使用同一安装包的本站下载和公开链接会一起失效。',
      makePublic ? '公开安装包' : '转为私有', {
        confirmButtonText: makePublic ? '确认公开' : '确认转为私有',
        cancelButtonText: '取消', type: 'warning',
      })
    } catch {
      return
    }
    const result = await adminFilesApi.setVisibility(target.id, makePublic ? 'PUBLIC' : 'PRIVATE')
    pick(result)
    emit('changed', { ...props.item, installer: installer.value })
  } catch (failure) {
    report(failure)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <form class="resource-form" @submit.prevent="save">
    <div class="form-fields">
      <label><span>名称</span><ElInput v-model="fields.name" maxlength="120" :disabled="busy" required /></label>
      <label>
        <span>类型</span>
        <ElSelect v-model="fields.type" aria-label="类型" :disabled="busy" @change="mode = ''">
          <ElOption label="软件" value="SOFTWARE" />
          <ElOption label="网页" value="WEB" />
        </ElSelect>
      </label>
      <label>
        <span>分类</span>
        <ElSelect v-model="fields.category" aria-label="分类" filterable allow-create default-first-option
          placeholder="选择或输入新分类" :disabled="busy">
          <ElOption v-for="category in categories" :key="category" :label="category" :value="category" />
        </ElSelect>
      </label>
      <label><span>平台</span><ElInput v-model="fields.platforms" maxlength="255" placeholder="例如 Windows, macOS" :disabled="busy" /></label>
      <label class="full-field">
        <span>简介</span>
        <ElInput v-model="fields.description" type="textarea" maxlength="500" :rows="3" :disabled="busy" required />
      </label>
      <label><span>访问地址</span><ElInput v-model="fields.websiteUrl" maxlength="1024" placeholder="https://" :disabled="busy" /></label>
      <label v-if="software">
        <span>官方下载地址</span><ElInput v-model="fields.downloadUrl" maxlength="1024" placeholder="https://" :disabled="busy" />
      </label>
    </div>

    <section v-if="software" class="installer-section" aria-labelledby="installer-heading">
      <h3 id="installer-heading">本站安装包</h3>
      <p v-if="installer">{{ installer.name }} · {{ installer.visibility === 'PUBLIC' ? '公开' : '私有' }}</p>
      <p v-else>尚未关联安装包。</p>
      <p v-if="installer && !linked">保存条目后可管理安装包的公开状态。</p>
      <div class="editor-actions">
        <ElButton size="small" :disabled="busy" :aria-pressed="mode === 'choose'" @click="mode = 'choose'">选择已有文件</ElButton>
        <ElButton size="small" :disabled="busy" :aria-pressed="mode === 'upload'" @click="mode = 'upload'">上传安装包</ElButton>
        <ElButton v-if="installer" size="small" :disabled="busy" @click="installer = null">解除关联</ElButton>
        <ElButton v-if="linked" size="small" :disabled="busy" @click="toggleInstaller">
          {{ installer.visibility === 'PUBLIC' ? '转为私有' : '公开安装包' }}
        </ElButton>
      </div>
      <ResourceInstallerPicker v-if="mode" :key="mode" v-model:busy="busy" :mode="mode"
        @pick="pick" @cancel="mode = ''" @error="(failure) => { if (failure.status === 401) report(failure) }" />
    </section>

    <p v-if="error" class="form-error" role="alert">{{ error }}</p>
    <div class="editor-actions form-actions">
      <ElButton :disabled="busy" @click="emit('cancel')">取消</ElButton>
      <ElButton native-type="submit" type="primary" :loading="busy">保存条目</ElButton>
    </div>
  </form>
</template>

<style scoped>
.resource-form, .form-fields, .form-fields label, .installer-section { display: grid; gap: 10px; min-width: 0; }
.form-fields { grid-template-columns: repeat(2, minmax(0, 1fr)); }
.form-fields label { gap: 5px; font-weight: 600; }
.full-field { grid-column: 1 / -1; }
.installer-section { padding-block: 12px; border-block: 1px solid var(--color-border); overflow-wrap: anywhere; }
.installer-section p { color: var(--color-muted); font-size: 13px; }
.editor-actions { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
.editor-actions :deep(.el-button) { margin: 0; }
.form-actions { justify-content: flex-end; }
.form-error { color: var(--el-color-danger); }
@media (max-width: 450px) { .form-fields { grid-template-columns: 1fr; } }
</style>
