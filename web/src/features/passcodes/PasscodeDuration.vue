<script setup>
import { ElInputNumber, ElOption, ElSelect } from 'element-plus'
import 'element-plus/es/components/input-number/style/css'

const amount = defineModel('amount', { type: Number })
const unit = defineModel('unit', { type: Number })
defineProps({ disabled: Boolean })
</script>

<template>
  <div class="duration-field">
    <ElInputNumber v-model="amount" :min="1" :max="unit === 24 ? 365 : 8760" :precision="0"
      :disabled="disabled" aria-label="有效时长" />
    <ElSelect v-model="unit" :disabled="disabled" aria-label="时长单位">
      <ElOption label="天" :value="24" />
      <ElOption label="小时" :value="1" />
    </ElSelect>
  </div>
</template>

<style scoped>
.duration-field { display: grid; grid-template-columns: minmax(0, 1fr) 82px; gap: 8px; }
.duration-field :deep(.el-input-number), .duration-field :deep(.el-select) { width: 100%; }
</style>
