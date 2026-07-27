<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { fetchCaptcha } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const loading = ref(false)
const captchaLoading = ref(false)
const captchaImage = ref('')
const mode = ref<'login' | 'register'>('login')

const form = reactive({
  username: '',
  password: '',
  email: '',
  captchaId: '',
  captchaCode: '',
})

const title = computed(() => (mode.value === 'login' ? '登录' : '注册'))
const hint = computed(() =>
  mode.value === 'login' ? '使用账号进入工作台' : '填写账号信息创建 IRIS 账号',
)
const submitText = computed(() => (mode.value === 'login' ? '进入系统' : '注册并登录'))

async function loadCaptcha() {
  captchaLoading.value = true
  try {
    const data = await fetchCaptcha()
    form.captchaId = data.captchaId
    form.captchaCode = ''
    captchaImage.value = data.imageBase64
  } catch (error) {
    captchaImage.value = ''
    form.captchaId = ''
    ElMessage.error(error instanceof Error ? error.message : '加载失败')
  } finally {
    captchaLoading.value = false
  }
}

function switchMode(next: 'login' | 'register') {
  mode.value = next
  form.password = ''
  form.captchaCode = ''
  void loadCaptcha()
}

async function onSubmit() {
  if (!form.username.trim()) {
    ElMessage.warning('请输入账号')
    return
  }
  if (!form.password.trim()) {
    ElMessage.warning('请输入密码')
    return
  }
  if (mode.value === 'register' && !form.email.trim()) {
    ElMessage.warning('请输入邮箱')
    return
  }
  if (!form.captchaCode.trim()) {
    ElMessage.warning('请输入验证码')
    return
  }
  if (!form.captchaId) {
    ElMessage.warning('请刷新验证码')
    await loadCaptcha()
    return
  }
  loading.value = true
  try {
    if (mode.value === 'login') {
      await auth.login({
        username: form.username.trim(),
        password: form.password,
        captchaId: form.captchaId,
        captchaCode: form.captchaCode.trim(),
      })
    } else {
      await auth.register({
        username: form.username.trim(),
        password: form.password,
        email: form.email.trim(),
        captchaId: form.captchaId,
        captchaCode: form.captchaCode.trim(),
      })
    }
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    await router.replace(redirect && redirect.startsWith('/') ? redirect : '/')
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : mode.value === 'login' ? '登录失败' : '注册失败')
    await loadCaptcha()
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void loadCaptcha()
})
</script>

<template>
  <div class="login-page">
    <section class="login-visual" aria-hidden="true">
      <div class="visual-orb visual-orb-a" />
      <div class="visual-orb visual-orb-b" />
      <div class="visual-copy">
        <p class="eyebrow">IRIS PLATFORM</p>
        <h2>把复杂审核<br />收敛成清晰流程</h2>
        <p>文档审核与工单审核并行管理，统一入口，状态可视。</p>
      </div>
    </section>

    <section class="login-panel">
      <div class="login-box">
        <div class="brand-inline">
          <img class="brand-mark" src="/logo.png" width="40" height="40" alt="iris" />
          <div>
            <strong>IRIS</strong>
            <p>智能文档审核系统</p>
          </div>
        </div>

        <h1>{{ title }}</h1>
        <p class="hint">{{ hint }}</p>

        <el-form :model="form" label-position="top" autocomplete="off" @submit.prevent>
          <el-form-item label="账号">
            <el-input
              v-model="form.username"
              size="large"
              name="iris-username"
              autocomplete="off"
              placeholder="请输入账号"
            />
          </el-form-item>
          <el-form-item v-if="mode === 'register'" label="邮箱" required>
            <el-input
              v-model="form.email"
              size="large"
              name="iris-email"
              autocomplete="off"
              placeholder="请输入邮箱"
            />
          </el-form-item>
          <el-form-item label="密码">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              size="large"
              name="iris-password"
              autocomplete="new-password"
              placeholder="请输入密码"
            />
          </el-form-item>
          <el-form-item label="验证码">
            <div class="login-captcha-row">
              <el-input
                v-model="form.captchaCode"
                size="large"
                maxlength="8"
                name="iris-captcha"
                autocomplete="off"
                placeholder="请输入验证码"
                @keyup.enter="onSubmit"
              />
              <button
                type="button"
                class="login-captcha-img"
                :disabled="captchaLoading"
                title="点击刷新验证码"
                @click="loadCaptcha"
              >
                <img v-if="captchaImage" :src="captchaImage" alt="验证码" />
                <span v-else>{{ captchaLoading ? '加载中…' : '点击获取' }}</span>
              </button>
            </div>
          </el-form-item>
          <el-button class="login-btn" type="primary" size="large" :loading="loading" @click="onSubmit">
            {{ submitText }}
          </el-button>
        </el-form>

        <p class="login-switch">
          <template v-if="mode === 'login'">
            还没有账号？
            <button type="button" class="login-switch-link" @click="switchMode('register')">去注册</button>
          </template>
          <template v-else>
            已有账号？
            <button type="button" class="login-switch-link" @click="switchMode('login')">去登录</button>
          </template>
        </p>
      </div>
    </section>
  </div>
</template>
