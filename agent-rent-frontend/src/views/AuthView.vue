<template>
  <div class="min-h-screen bg-gradient-to-br from-slate-50 via-indigo-50/40 to-slate-100 flex items-center justify-center p-4">
    <div class="w-full max-w-md saas-card p-8">
      <div class="flex items-center justify-between mb-6">
        <div class="flex items-center gap-2.5">
          <div class="w-9 h-9 rounded-lg bg-indigo-600 text-white font-bold flex items-center justify-center text-sm">
            AR
          </div>
          <div>
            <div class="text-lg font-bold text-slate-900">AgentRent</div>
            <div class="text-xs text-slate-500">智能体租赁与定制交易平台</div>
          </div>
        </div>
        <el-button text @click="router.push('/')">返回集市</el-button>
      </div>

      <el-tabs v-model="activeTab" stretch>
        <el-tab-pane label="账号登录" name="login">
          <el-form :model="loginForm" label-position="top" class="mt-2" @submit.prevent="handleLogin">
            <el-form-item label="用户名">
              <el-input v-model="loginForm.username" placeholder="请输入用户名" />
            </el-form-item>
            <el-form-item label="密码">
              <el-input v-model="loginForm.password" type="password" show-password placeholder="请输入密码" />
            </el-form-item>
            <el-button type="primary" class="w-full mt-2" size="large" :loading="submitting" @click="handleLogin">
              登录
            </el-button>
          </el-form>

          <div class="mt-5 pt-4 border-t border-slate-100">
            <div class="text-xs text-slate-500 mb-2">演示账号快捷填充（默认密码 123456）</div>
            <div class="flex flex-wrap gap-2">
              <el-button size="small" plain @click="fillDemo('buyer_chen')">买家体验号</el-button>
              <el-button size="small" plain @click="fillDemo('seller_lin')">卖家创作者</el-button>
              <el-button size="small" plain @click="fillDemo('admin')">平台管理员</el-button>
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane label="新用户注册" name="register">
          <el-form :model="registerForm" label-position="top" class="mt-2" @submit.prevent="handleRegister">
            <el-form-item label="用户名">
              <el-input v-model="registerForm.username" placeholder="3-32位字母或数字" />
            </el-form-item>
            <el-form-item label="显示昵称">
              <el-input v-model="registerForm.nickname" placeholder="将在市场和接单主页展示" />
            </el-form-item>
            <el-form-item label="登录密码">
              <el-input v-model="registerForm.password" type="password" show-password placeholder="至少6位密码" />
            </el-form-item>
            <div class="text-xs text-indigo-600 bg-indigo-50 rounded-lg px-3 py-2 mb-3">
              新用户注册即赠送 500 体验积分，可用于租用或试用任意智能体。
            </div>
            <el-button type="primary" class="w-full" size="large" :loading="submitting" @click="handleRegister">
              注册并进入平台
            </el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { tradeApi } from '@/api/tradeApi'
import { useAuthStore } from '@/stores/authStore'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const activeTab = ref('login')
const submitting = ref(false)

const loginForm = reactive({
  username: '',
  password: ''
})

const registerForm = reactive({
  username: '',
  nickname: '',
  password: ''
})

function fillDemo(username) {
  loginForm.username = username
  loginForm.password = '123456'
}

async function handleLogin() {
  if (!loginForm.username || !loginForm.password) {
    ElMessage.warning('请填写用户名和密码')
    return
  }
  submitting.value = true
  try {
    const res = await tradeApi.login(loginForm)
    authStore.setAuth(res)
    await authStore.fetchUnreadCount()
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    router.push(redirect)
  } finally {
    submitting.value = false
  }
}

async function handleRegister() {
  if (!registerForm.username || !registerForm.nickname || !registerForm.password) {
    ElMessage.warning('请完整填写注册信息')
    return
  }
  submitting.value = true
  try {
    const res = await tradeApi.register(registerForm)
    authStore.setAuth(res)
    ElMessage.success('注册成功，已赠送 500 体验积分')
    router.push('/')
  } finally {
    submitting.value = false
  }
}
</script>
