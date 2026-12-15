<template>
  <div class="min-h-screen flex flex-col bg-slate-50">
    <header class="sticky top-0 z-30 bg-white/95 backdrop-blur border-b border-slate-200">
      <div class="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-4">
        <div class="flex items-center gap-3 sm:gap-8">
          <el-button class="md:hidden" size="small" plain @click="mobileMenuVisible = true">
            菜单
          </el-button>
          <router-link to="/" class="flex items-center gap-2.5 no-underline">
            <div class="w-8 h-8 rounded-lg bg-indigo-600 text-white font-bold flex items-center justify-center text-sm shadow-sm">
              AR
            </div>
            <span class="text-lg font-bold tracking-tight text-slate-900">AgentRent</span>
          </router-link>

          <nav class="hidden md:flex items-center gap-1">
            <router-link
              v-for="item in navItems"
              :key="item.path"
              :to="item.path"
              class="px-3 py-1.5 rounded-lg text-sm font-medium transition-colors no-underline"
              :class="isActive(item.path) ? 'bg-indigo-50 text-indigo-700' : 'text-slate-600 hover:text-slate-900 hover:bg-slate-100'"
            >
              <span>{{ item.label }}</span>
              <span
                v-if="item.path === '/custom-orders' && authStore.unreadCount > 0"
                class="ml-1.5 inline-flex items-center px-1.5 py-0.5 text-xs rounded-full bg-rose-500 text-white"
              >
                {{ authStore.unreadCount }}
              </span>
            </router-link>
          </nav>
        </div>

        <div class="flex items-center gap-3">
          <template v-if="authStore.isLoggedIn">
            <router-link to="/wallet" class="no-underline">
              <div class="px-3 py-1.5 rounded-lg bg-slate-100 hover:bg-slate-200/70 text-xs font-medium text-slate-700 transition">
                可用积分 {{ authStore.user?.balance ?? '0.00' }}
              </div>
            </router-link>

            <el-button v-if="authStore.isAdmin" size="small" plain @click="router.push('/admin')">
              管理后台
            </el-button>

            <el-dropdown trigger="click" @command="handleUserCommand">
              <div class="flex items-center gap-2 cursor-pointer px-2 py-1 rounded-lg hover:bg-slate-100">
                <div class="w-7 h-7 rounded-full bg-indigo-100 text-indigo-700 text-xs font-semibold flex items-center justify-center">
                  {{ (authStore.user?.nickname || 'U').slice(0, 1) }}
                </div>
                <span class="text-sm font-medium text-slate-700 hidden sm:inline">{{ authStore.user?.nickname }}</span>
              </div>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="profile">编辑个人资料</el-dropdown-item>
                  <el-dropdown-item command="seller">我的开发者主页</el-dropdown-item>
                  <el-dropdown-item command="wallet">积分钱包</el-dropdown-item>
                  <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <el-button type="primary" @click="router.push('/auth')">登录或注册</el-button>
          </template>
        </div>
      </div>
    </header>

    <main class="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-6">
      <router-view />
    </main>

    <footer class="border-t border-slate-200 bg-white py-5 text-center text-xs text-slate-400">
      AgentRent 智能体租赁与按需定制交易平台
    </footer>

    <el-drawer v-model="mobileMenuVisible" direction="ltr" size="260px" title="导航菜单">
      <div class="flex flex-col gap-1.5">
        <router-link
          v-for="item in navItems"
          :key="item.path"
          :to="item.path"
          class="px-3 py-2.5 rounded-lg text-sm font-medium no-underline flex items-center justify-between"
          :class="isActive(item.path) ? 'bg-indigo-50 text-indigo-700' : 'text-slate-700 hover:bg-slate-100'"
          @click="mobileMenuVisible = false"
        >
          <span>{{ item.label }}</span>
          <span
            v-if="item.path === '/custom-orders' && authStore.unreadCount > 0"
            class="px-1.5 py-0.5 text-xs rounded-full bg-rose-500 text-white"
          >
            {{ authStore.unreadCount }}
          </span>
        </router-link>
        <router-link
          v-if="authStore.isLoggedIn"
          to="/wallet"
          class="px-3 py-2.5 rounded-lg text-sm font-medium text-slate-700 hover:bg-slate-100 no-underline"
          @click="mobileMenuVisible = false"
        >
          积分钱包
        </router-link>
        <router-link
          v-if="authStore.isAdmin"
          to="/admin"
          class="px-3 py-2.5 rounded-lg text-sm font-medium text-slate-700 hover:bg-slate-100 no-underline"
          @click="mobileMenuVisible = false"
        >
          管理后台
        </router-link>
      </div>
    </el-drawer>

    <el-dialog v-model="profileDialogVisible" title="编辑个人资料" width="480px">
      <el-form :model="profileForm" label-position="top">
        <el-form-item label="昵称">
          <el-input v-model="profileForm.nickname" maxlength="32" />
        </el-form-item>
        <el-form-item label="擅长技能标签（逗号分隔）">
          <el-input v-model="profileForm.skills" placeholder="例如：知识库RAG,Java网关,Dify工作流" />
        </el-form-item>
        <el-form-item label="个人简介">
          <el-input v-model="profileForm.bio" type="textarea" :rows="3" maxlength="500" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="profileDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="savingProfile" @click="saveProfile">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/authStore'
import { tradeApi } from '@/api/tradeApi'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const navItems = [
  { path: '/', label: '智能体集市' },
  { path: '/workbench', label: '使用工作台' },
  { path: '/studio', label: '创作中心' },
  { path: '/demands', label: '定制需求大厅' },
  { path: '/custom-orders', label: '定制订单' }
]

const mobileMenuVisible = ref(false)
const profileDialogVisible = ref(false)
const savingProfile = ref(false)
const profileForm = reactive({
  nickname: '',
  avatarUrl: '',
  bio: '',
  skills: ''
})

function isActive(path) {
  if (path === '/') {
    return route.path === '/' || route.path.startsWith('/agents/')
  }
  return route.path.startsWith(path)
}

function handleUserCommand(cmd) {
  if (cmd === 'profile') {
    profileForm.nickname = authStore.user?.nickname || ''
    profileForm.avatarUrl = authStore.user?.avatarUrl || ''
    profileForm.bio = authStore.user?.bio || ''
    profileForm.skills = authStore.user?.skills || ''
    profileDialogVisible.value = true
  } else if (cmd === 'seller') {
    router.push(`/sellers/${authStore.user.id}`)
  } else if (cmd === 'wallet') {
    router.push('/wallet')
  } else if (cmd === 'logout') {
    authStore.logout()
    router.push('/auth')
  }
}

async function saveProfile() {
  savingProfile.value = true
  try {
    const updated = await tradeApi.updateProfile(profileForm)
    authStore.user = updated
    profileDialogVisible.value = false
    ElMessage.success('个人资料已更新')
  } finally {
    savingProfile.value = false
  }
}
</script>
