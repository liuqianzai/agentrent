import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/authStore'
import { getToken } from '@/api/http'
import MainLayout from '@/layouts/MainLayout.vue'

const routes = [
  {
    path: '/auth',
    name: 'Auth',
    component: () => import('@/views/AuthView.vue')
  },
  {
    path: '/',
    component: MainLayout,
    children: [
      {
        path: '',
        name: 'Market',
        component: () => import('@/views/MarketView.vue')
      },
      {
        path: 'agents/:id',
        name: 'AgentDetail',
        component: () => import('@/views/AgentDetailView.vue')
      },
      {
        path: 'sellers/:userId',
        name: 'SellerProfile',
        component: () => import('@/views/SellerProfileView.vue')
      },
      {
        path: 'workbench',
        name: 'Workbench',
        component: () => import('@/views/WorkbenchView.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'studio',
        name: 'SellerStudio',
        component: () => import('@/views/SellerStudioView.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'demands',
        name: 'DemandHall',
        component: () => import('@/views/DemandHallView.vue')
      },
      {
        path: 'custom-orders',
        name: 'CustomOrders',
        component: () => import('@/views/CustomOrderView.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'wallet',
        name: 'Wallet',
        component: () => import('@/views/WalletView.vue'),
        meta: { requiresAuth: true }
      },
      {
        path: 'admin',
        name: 'Admin',
        component: () => import('@/views/AdminView.vue'),
        meta: { requiresAuth: true, requiresAdmin: true }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach(async (to) => {
  const authStore = useAuthStore()
  if (getToken() && !authStore.user) {
    await authStore.fetchMe()
  }
  if (to.meta.requiresAuth && !authStore.isLoggedIn) {
    return { path: '/auth', query: { redirect: to.fullPath } }
  }
  if (to.meta.requiresAdmin && !authStore.isAdmin) {
    return { path: '/' }
  }
  return true
})

export default router
