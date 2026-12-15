<template>
  <div v-loading="loading" class="space-y-6">
    <div class="flex items-center justify-between">
      <el-button @click="router.push('/')">返回集市</el-button>
      <div class="text-xs text-slate-500">黑盒隔离运行 · 底层提示词与密钥全程加密保护</div>
    </div>

    <div v-if="agent" class="grid grid-cols-1 lg:grid-cols-3 gap-6">
      <div class="lg:col-span-2 space-y-6">
        <section class="saas-card p-6">
          <div class="flex flex-wrap items-center gap-2 mb-3">
            <el-tag>{{ agent.category }}</el-tag>
            <el-tag :type="agent.runtimeType === 'HOSTED' ? 'success' : 'warning'" effect="plain">
              {{ agent.runtimeType === 'HOSTED' ? '平台托管 · 知识库混合检索' : '外部接口代理网关' }}
            </el-tag>
            <el-tag v-if="agent.knowledgeDocCount > 0" type="info" effect="plain">
              已挂载 {{ agent.knowledgeDocCount }} 份知识库文档
            </el-tag>
          </div>

          <h1 class="text-2xl font-bold text-slate-900 mb-2">{{ agent.name }}</h1>
          <p class="text-slate-600 text-sm leading-relaxed mb-5">{{ agent.summary }}</p>

          <div class="grid grid-cols-3 gap-4 p-4 rounded-xl bg-slate-50 border border-slate-100 text-center">
            <div>
              <div class="text-lg font-bold text-slate-900">{{ agent.callCount ?? 0 }}</div>
              <div class="text-xs text-slate-500">累计调用次数</div>
            </div>
            <div>
              <div class="text-lg font-bold text-slate-900">{{ agent.rentalCount ?? 0 }}</div>
              <div class="text-xs text-slate-500">累计租用人数</div>
            </div>
            <div>
              <div class="text-lg font-bold text-amber-600">{{ agent.ratingAvg ?? '5.00' }}</div>
              <div class="text-xs text-slate-500">{{ agent.ratingCount ?? 0 }} 条评分</div>
            </div>
          </div>

          <div class="mt-6">
            <h2 class="text-base font-semibold text-slate-900 mb-2">能力与适用场景说明</h2>
            <div class="text-sm text-slate-700 whitespace-pre-line leading-relaxed">
              {{ agent.description || '--' }}
            </div>
          </div>

          <div class="mt-6 pt-5 border-t border-slate-100 flex flex-wrap items-center justify-between gap-4">
            <div class="flex items-center gap-3">
              <div class="w-10 h-10 rounded-full bg-indigo-100 text-indigo-700 font-semibold flex items-center justify-center">
                {{ (agent.sellerNickname || 'S').slice(0, 1) }}
              </div>
              <div>
                <div class="text-sm font-semibold text-slate-900">{{ agent.sellerNickname || '--' }}</div>
                <div class="text-xs text-slate-500 line-clamp-1 max-w-md">{{ agent.sellerBio || '暂无个人简介' }}</div>
              </div>
            </div>
            <el-button plain @click="router.push(`/sellers/${agent.sellerId}`)">查看开发者主页</el-button>
          </div>
        </section>

        <section class="saas-card p-6 space-y-4">
          <div class="flex items-center justify-between">
            <h2 class="text-base font-semibold text-slate-900">用户评价</h2>
            <span class="text-xs text-slate-500">共 {{ reviews.length }} 条评价</span>
          </div>

          <div v-if="authStore.isLoggedIn" class="p-4 rounded-xl bg-slate-50 border border-slate-100 space-y-3">
            <div class="flex items-center gap-3">
              <span class="text-sm text-slate-700">我的评分</span>
              <el-rate v-model="reviewForm.rating" />
            </div>
            <el-input
              v-model="reviewForm.content"
              type="textarea"
              :rows="2"
              placeholder="分享你使用该智能体的真实体验..."
            />
            <div class="flex justify-end">
              <el-button type="primary" size="small" :loading="reviewSubmitting" @click="submitReview">
                提交评价
              </el-button>
            </div>
          </div>

          <div v-if="reviews.length === 0" class="text-sm text-slate-400 py-4 text-center">
            暂无评价，欢迎试用后留下第一条反馈。
          </div>

          <div v-else class="divide-y divide-slate-100">
            <div v-for="r in reviews" :key="r.id" class="py-3">
              <div class="flex items-center justify-between mb-1">
                <span class="text-sm font-medium text-slate-800">{{ r.userNickname || '匿名用户' }}</span>
                <span class="text-xs text-amber-600">{{ r.rating }} 分 · {{ formatTime(r.createdAt) }}</span>
              </div>
              <p class="text-sm text-slate-600">{{ r.content }}</p>
            </div>
          </div>
        </section>
      </div>

      <aside class="space-y-4">
        <div class="saas-card p-6 space-y-4 sticky top-24">
          <div class="flex items-center justify-between">
            <span class="text-base font-semibold text-slate-900">开箱即用与租赁方案</span>
            <el-tag v-if="agent.hasActiveRental" type="success" size="small">
              已开通 {{ planLabel(agent.activePlanType) }}
            </el-tag>
          </div>

          <div class="p-3.5 rounded-xl bg-indigo-50 border border-indigo-100 text-xs text-indigo-800 space-y-1">
            <div>当前剩余免费试用次数：<strong>{{ agent.remainingFreeTrials ?? 0 }}</strong> 次</div>
            <div v-if="agent.hasActiveRental && agent.activePlanType !== 'PAY_PER_CALL'">
              订阅剩余额度：<strong>{{ agent.activeRemainingQuota ?? 0 }}</strong> 次
            </div>
          </div>

          <el-button type="primary" size="large" class="w-full" @click="goWorkbench">
            {{ agent.hasActiveRental ? '进入工作台使用' : '立即试用对话' }}
          </el-button>

          <div class="space-y-3 pt-2">
            <div class="p-3.5 rounded-xl border border-slate-200 flex items-center justify-between">
              <div>
                <div class="text-sm font-semibold text-slate-900">按次随用随扣</div>
                <div class="text-xs text-slate-500">每次调用扣除 {{ agent.pricePerCall }} 积分</div>
              </div>
              <el-button size="small" plain :loading="rentingPlan === 'PAY_PER_CALL'" @click="rentPlan('PAY_PER_CALL')">
                开通按次计费
              </el-button>
            </div>

            <div class="p-3.5 rounded-xl border border-slate-200 flex items-center justify-between">
              <div>
                <div class="text-sm font-semibold text-slate-900">7天周租包（{{ agent.priceWeekly }} 积分）</div>
                <div class="text-xs text-slate-500">含 {{ agent.weeklyQuota }} 次调用额度</div>
              </div>
              <el-button size="small" type="primary" plain :loading="rentingPlan === 'WEEKLY'" @click="rentPlan('WEEKLY')">
                购买周租套餐
              </el-button>
            </div>

            <div class="p-3.5 rounded-xl border border-indigo-200 bg-indigo-50/30 flex items-center justify-between">
              <div>
                <div class="text-sm font-semibold text-slate-900">30天月租包（{{ agent.priceMonthly }} 积分）</div>
                <div class="text-xs text-slate-500">含 {{ agent.monthlyQuota }} 次调用额度，支持生成 API Key</div>
              </div>
              <el-button size="small" type="primary" :loading="rentingPlan === 'MONTHLY'" @click="rentPlan('MONTHLY')">
                购买月租套餐
              </el-button>
            </div>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { agentApi } from '@/api/agentApi'
import { useAuthStore } from '@/stores/authStore'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const loading = ref(false)
const agent = ref(null)
const reviews = ref([])
const rentingPlan = ref('')
const reviewSubmitting = ref(false)

const reviewForm = reactive({
  rating: 5,
  content: ''
})

function planLabel(plan) {
  const map = { PAY_PER_CALL: '按次计费', WEEKLY: '周租套餐', MONTHLY: '月租套餐', CUSTOM_OWNED: '定制买断' }
  return map[plan] || plan
}

function formatTime(val) {
  return val ? String(val).replace('T', ' ').slice(0, 16) : '--'
}

async function loadData() {
  const id = route.params.id
  loading.value = true
  try {
    const [detailData, reviewData] = await Promise.all([
      agentApi.getDetail(id),
      agentApi.listReviews(id)
    ])
    agent.value = detailData
    reviews.value = reviewData || []
  } finally {
    loading.value = false
  }
}

function goWorkbench() {
  if (!authStore.isLoggedIn) {
    router.push({ path: '/auth', query: { redirect: `/workbench?agentId=${agent.value.id}` } })
    return
  }
  router.push({ path: '/workbench', query: { agentId: agent.value.id } })
}

async function rentPlan(planType) {
  if (!authStore.isLoggedIn) {
    router.push({ path: '/auth', query: { redirect: route.fullPath } })
    return
  }
  rentingPlan.value = planType
  try {
    await agentApi.createRental({ agentId: agent.value.id, planType })
    ElMessage.success('租赁方案开通成功，可直接在工作台对话或生成专属 API Key')
    await Promise.all([loadData(), authStore.fetchMe()])
  } finally {
    rentingPlan.value = ''
  }
}

async function submitReview() {
  if (!reviewForm.content.trim()) {
    ElMessage.warning('请输入评价内容')
    return
  }
  reviewSubmitting.value = true
  try {
    await agentApi.createReview(agent.value.id, reviewForm)
    reviewForm.content = ''
    reviewForm.rating = 5
    ElMessage.success('评价已发布')
    await loadData()
  } finally {
    reviewSubmitting.value = false
  }
}

onMounted(loadData)
</script>
