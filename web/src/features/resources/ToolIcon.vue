<script setup>
import { Globe, Library } from '@lucide/vue'
import { ref, watch } from 'vue'

const props = defineProps({
  src: { type: String, default: '' },
  software: Boolean,
  lazy: Boolean,
})
const failed = ref(false)
const loaded = ref(false)
watch(() => props.src, () => {
  failed.value = false
  loaded.value = false
})
</script>

<template>
  <span class="tool-icon" aria-hidden="true">
    <component v-if="!loaded || failed" :is="software ? Library : Globe" :size="24" :stroke-width="1.75" />
    <img v-if="src && !failed" :key="src" :src="src" alt="" :loading="lazy ? 'lazy' : undefined"
      :class="{ 'is-loaded': loaded }" @load="loaded = true" @error="failed = true" />
  </span>
</template>

<style scoped>
.tool-icon {
  display: grid;
  place-items: center;
  flex: none;
  width: 44px;
  height: 44px;
  border-radius: 10px;
  background: var(--color-accent-soft);
  color: var(--color-accent);
}
.tool-icon > * { grid-area: 1 / 1; }
.tool-icon img { width: 34px; height: 34px; object-fit: contain; opacity: 0; }
.tool-icon img.is-loaded { opacity: 1; }
</style>
