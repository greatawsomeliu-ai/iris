<script setup lang="ts">
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

function goHome() {
  if (auth.isLoggedIn) {
    void router.push({ name: 'dashboard' })
    return
  }
  void router.push({ name: 'login' })
}
</script>

<template>
  <div class="not-found-page">
    <div class="not-found-card">
      <p class="not-found-brand">IRIS</p>
      <p class="not-found-code">404</p>
      <h1>页面不存在</h1>
      <p class="muted">你访问的地址无效或已被移除。</p>
      <el-button type="primary" @click="goHome">返回主页</el-button>
    </div>
  </div>
</template>

<style scoped>
.not-found-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  padding: 24px;
}

.not-found-card {
  width: min(420px, 100%);
  padding: 36px 32px;
  border-radius: 16px;
  border: 1px solid var(--iris-line);
  background: var(--iris-surface);
  box-shadow: var(--iris-shadow);
  text-align: center;
}

.not-found-brand {
  margin: 0 0 8px;
  font-family: 'Sora', 'Manrope', sans-serif;
  font-size: 14px;
  letter-spacing: 0.12em;
  color: var(--iris-accent);
}

.not-found-code {
  margin: 0;
  font-family: 'Sora', 'Manrope', sans-serif;
  font-size: 64px;
  line-height: 1;
  font-weight: 600;
  color: var(--iris-ink);
}

.not-found-card h1 {
  margin: 12px 0 8px;
  font-size: 22px;
}

.not-found-card .muted {
  margin: 0 0 24px;
  color: var(--iris-muted);
  font-size: 14px;
}
</style>
