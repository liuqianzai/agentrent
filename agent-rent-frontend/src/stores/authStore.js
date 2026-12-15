import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { getToken, setToken } from '@/api/http'
import { tradeApi } from '@/api/tradeApi'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(getToken())
  const user = ref(null)
  const unreadCount = ref(0)

  const isLoggedIn = computed(() => Boolean(token.value && user.value))
  const isAdmin = computed(() => user.value?.role === 'ADMIN')

  async function fetchMe() {
    if (!token.value) {
      return null
    }
    try {
      user.value = await tradeApi.getMe()
      await fetchUnreadCount()
      return user.value
    } catch {
      logout()
      return null
    }
  }

  async function fetchUnreadCount() {
    if (!token.value) {
      unreadCount.value = 0
      return
    }
    try {
      unreadCount.value = await tradeApi.getUnreadCount()
    } catch {
      unreadCount.value = 0
    }
  }

  function setAuth(authVo) {
    token.value = authVo.token
    setToken(authVo.token)
    user.value = authVo.user
  }

  function logout() {
    token.value = ''
    setToken('')
    user.value = null
    unreadCount.value = 0
  }

  return {
    token,
    user,
    unreadCount,
    isLoggedIn,
    isAdmin,
    fetchMe,
    fetchUnreadCount,
    setAuth,
    logout
  }
})
