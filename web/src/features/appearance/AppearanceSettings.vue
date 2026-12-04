<script setup>
import { ref } from 'vue'
import { SlidersHorizontal } from '@lucide/vue'
import { ElButton, ElOption, ElPopover, ElRadioButton, ElRadioGroup, ElSelect } from 'element-plus'
import { appearanceFonts, appearanceThemes, colorModes } from '../../config/appearance'
import { appearance } from '../../composables/useAppearance'

const isOpen = ref(false)
</script>

<template>
  <ElPopover
    v-model:visible="isOpen"
    :width="344"
    placement="bottom-end"
    trigger="click"
    :teleported="false"
    :show-arrow="true"
    popper-class="appearance-popover"
  >
    <template #reference>
      <ElButton class="appearance-trigger" :aria-expanded="isOpen" aria-label="显示设置">
        <SlidersHorizontal :size="16" aria-hidden="true" />
        <span>显示设置</span>
      </ElButton>
    </template>

    <div class="appearance-panel">
      <header class="appearance-heading">
        <div>
          <h2>显示设置</h2>
          <p>调整阅读界面的外观</p>
        </div>
      </header>

      <section class="appearance-field" aria-labelledby="appearance-theme-label">
        <h3 id="appearance-theme-label">页面风格</h3>
        <ElRadioGroup
          v-model="appearance.theme"
          class="appearance-theme-options"
          size="small"
          aria-labelledby="appearance-theme-label"
        >
          <ElRadioButton
            v-for="option in appearanceThemes"
            :key="option.id"
            :value="option.id"
          >
            {{ option.name }}
          </ElRadioButton>
        </ElRadioGroup>
      </section>

      <section class="appearance-field" aria-labelledby="appearance-font-label">
        <h3 id="appearance-font-label">字体</h3>
        <ElSelect
          v-model="appearance.font"
          :teleported="false"
          aria-labelledby="appearance-font-label"
          aria-label="字体"
          size="default"
        >
          <ElOption
            v-for="option in appearanceFonts"
            :key="option.id"
            :label="option.name"
            :value="option.id"
          />
        </ElSelect>
      </section>

      <section class="appearance-field" aria-labelledby="appearance-color-label">
        <h3 id="appearance-color-label">色调</h3>
        <ElRadioGroup
          v-model="appearance.colorMode"
          class="appearance-color-options"
          size="small"
          aria-labelledby="appearance-color-label"
        >
          <ElRadioButton
            v-for="option in colorModes"
            :key="option.id"
            :value="option.id"
          >
            {{ option.name }}
          </ElRadioButton>
        </ElRadioGroup>
      </section>
    </div>
  </ElPopover>
</template>
