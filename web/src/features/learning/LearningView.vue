<script setup>
import { ref } from 'vue'
import { ArrowLeft } from '@lucide/vue'
import { ElButton, ElInput } from 'element-plus'
import { RouterLink } from 'vue-router'
import { adminSession } from '../admin/adminSession.js'

const question = ref('')
const answer = ref('')
const elapsedMs = ref(null)
const error = ref('')
const loading = ref('')

async function ask(mode) {
  if (!question.value.trim() || loading.value) return
  loading.value = mode
  answer.value = ''
  elapsedMs.value = null
  error.value = ''
  try {
    const result = await adminSession.request(`/admin/learning/${mode}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ question: question.value.trim() }),
    })
    answer.value = result.answer || '模型未返回文本'
    elapsedMs.value = result.elapsedMs ?? null
  } catch (failure) {
    error.value = failure.message || '模型请求失败'
  } finally {
    loading.value = ''
  }
}
</script>

<template>
  <section class="learning">
    <RouterLink class="text-link" :to="{ name: 'hub' }"><ArrowLeft :size="17" /> 站点导航</RouterLink>
    <header class="page-heading">
      <h1>AI 学习</h1>
      <p>Spring AI 单轮问答</p>
      <RouterLink class="text-link" :to="{ name: 'admin-ai' }">AI 配置管理</RouterLink>
    </header>
    <form class="question-form" @submit.prevent="ask('chat')">
      <label for="learning-question">问题</label>
      <ElInput id="learning-question" v-model="question" type="textarea" :rows="5"
        maxlength="2000" placeholder="输入一个问题" />
      <div class="actions">
        <ElButton native-type="submit" :loading="loading === 'chat'" :disabled="!question.trim() || !!loading">普通问答</ElButton>
        <ElButton native-type="button" type="primary" :loading="loading === 'responses'"
          :disabled="!question.trim() || !!loading" @click="ask('responses')">Responses API</ElButton>
      </div>
    </form>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <section v-if="answer" class="answer" aria-live="polite">
      <h2>模型回答</h2>
      <p v-if="elapsedMs !== null" class="elapsed">后端耗时 {{ elapsedMs }} ms</p>
      <p>{{ answer }}</p>
    </section>
  </section>
</template>

<style scoped>
.learning { width: min(100%, 740px); margin: 32px auto 60px; }
.learning .page-heading { padding-top: 20px; }
.learning .page-heading h1 { font-size: 32px; }
.question-form { display: grid; gap: 12px; }
.question-form label { font-weight: 650; }
.actions { display: flex; flex-wrap: wrap; gap: 10px; }
.actions .el-button { margin: 0; min-width: 100px; }
.error { margin-top: 20px; color: var(--el-color-danger); overflow-wrap: anywhere; }
.answer { margin-top: 24px; padding: 20px; border: 1px solid var(--color-border); background: var(--color-surface); border-radius: var(--radius-card); }
.answer h2 { font-size: 18px; margin-bottom: 12px; }
.answer p { white-space: pre-wrap; overflow-wrap: anywhere; line-height: 1.8; }
.answer .elapsed { color: var(--color-muted); font-size: 13px; margin-bottom: 10px; }
</style>
