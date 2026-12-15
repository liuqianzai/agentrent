<template>
  <div class="space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">定制需求大厅</h1>
        <p class="text-sm text-slate-500 mt-1">找不到现成智能体？发布定制需求吸引开发者竞标，平台提供积分托管担保</p>
      </div>
      <el-button type="primary" @click="openPublishDialog">发布定制需求</el-button>
    </div>

    <div class="saas-card p-4 flex flex-wrap items-center gap-3">
      <el-select v-model="filters.category" placeholder="全部分类" clearable class="w-40" @change="loadDemands(1)">
        <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
      </el-select>
      <el-select v-model="filters.status" placeholder="需求状态" clearable class="w-36" @change="loadDemands(1)">
        <el-option label="招标中" value="OPEN" />
        <el-option label="已选标" value="MATCHED" />
      </el-select>
      <el-button @click="loadDemands(1)">刷新列表</el-button>
    </div>

    <div v-loading="loading" class="grid grid-cols-1 md:grid-cols-2 gap-5">
      <div v-if="demands.length === 0 && !loading" class="md:col-span-2 saas-card p-12 text-center text-slate-400">
        暂无定制需求，欢迎发布你的第一个场景需求。
      </div>

      <article
        v-for="item in demands"
        :key="item.id"
        class="saas-card saas-card-hover p-5 flex flex-col justify-between cursor-pointer"
        @click="openDetailDrawer(item.id)"
      >
        <div>
          <div class="flex items-center justify-between gap-2 mb-2.5">
            <div class="flex items-center gap-2">
              <el-tag size="small">{{ item.category }}</el-tag>
              <el-tag size="small" :type="item.status === 'OPEN' ? 'success' : 'info'" effect="plain">
                {{ item.status === 'OPEN' ? '招标中' : '已选标托管' }}
              </el-tag>
            </div>
            <span class="text-xs text-slate-500">交付期望 {{ item.deliveryDays }} 天</span>
          </div>

          <h3 class="text-base font-semibold text-slate-900 mb-2">{{ item.title }}</h3>
          <p class="text-sm text-slate-600 line-clamp-3 mb-4">{{ item.description }}</p>
        </div>

        <div class="pt-3 border-t border-slate-100 flex items-center justify-between text-xs">
          <span class="text-slate-500">发布方：{{ item.buyerNickname || '需求方' }} · 已有 {{ item.bidCount ?? 0 }} 人投标</span>
          <span class="font-semibold text-indigo-600">{{ item.budgetMin }} - {{ item.budgetMax }} 积分</span>
        </div>
      </article>
    </div>

    <div class="flex justify-center" v-if="total > filters.pageSize">
      <el-pagination
        background
        layout="prev, pager, next"
        :total="total"
        :page-size="filters.pageSize"
        :current-page="filters.pageNum"
        @current-change="loadDemands"
      />
    </div>

    <el-dialog v-model="publishVisible" title="发布量身定制需求" width="560px">
      <el-form :model="demandForm" label-position="top">
        <el-form-item label="需求标题">
          <el-input v-model="demandForm.title" placeholder="例如：私域微信社群自动答疑与线索提取智能体" />
        </el-form-item>
        <el-form-item label="业务分类">
          <el-select v-model="demandForm.category" class="w-full">
            <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <div class="grid grid-cols-3 gap-3">
          <el-form-item label="最低预算（积分）">
            <el-input-number v-model="demandForm.budgetMin" :min="10" :step="50" class="!w-full" />
          </el-form-item>
          <el-form-item label="最高预算（积分）">
            <el-input-number v-model="demandForm.budgetMax" :min="10" :step="50" class="!w-full" />
          </el-form-item>
          <el-form-item label="期望天数">
            <el-input-number v-model="demandForm.deliveryDays" :min="1" :max="90" class="!w-full" />
          </el-form-item>
        </div>
        <el-form-item label="详细需求描述与验收标准">
          <el-input v-model="demandForm.description" type="textarea" :rows="4" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="publishVisible = false">取消</el-button>
        <el-button type="primary" :loading="submittingDemand" @click="submitDemand">发布需求</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="需求详情与竞标方案" size="640px">
      <div v-if="activeDemand" class="space-y-6">
        <div class="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-2">
          <div class="flex items-center justify-between">
            <el-tag size="small">{{ activeDemand.category }}</el-tag>
            <span class="text-sm font-semibold text-indigo-600">
              预算 {{ activeDemand.budgetMin }} - {{ activeDemand.budgetMax }} 积分
            </span>
          </div>
          <h2 class="text-lg font-bold text-slate-900">{{ activeDemand.title }}</h2>
          <p class="text-sm text-slate-700 whitespace-pre-line">{{ activeDemand.description }}</p>
          <div class="text-xs text-slate-500 pt-1">
            发布方：{{ activeDemand.buyerNickname }} · 期望 {{ activeDemand.deliveryDays }} 天内交付
          </div>
        </div>

        <div
          v-if="authStore.isLoggedIn && activeDemand.status === 'OPEN' && authStore.user?.id !== activeDemand.buyerId"
          class="p-4 rounded-xl border border-indigo-200 bg-indigo-50/30 space-y-3"
        >
          <div class="text-sm font-semibold text-slate-900">我要接单报价</div>
          <div class="grid grid-cols-2 gap-3">
            <el-input-number v-model="bidForm.quotePrice" :min="10" :step="50" class="!w-full" />
            <el-input-number v-model="bidForm.deliveryDays" :min="1" :max="90" class="!w-full" />
          </div>
          <el-input v-model="bidForm.proposal" type="textarea" :rows="3" placeholder="简述你的实现方案、知识库处理策略与交付经验" />
          <el-button type="primary" :loading="submittingBid" @click="submitBid">提交报价</el-button>
        </div>

        <div class="space-y-3">
          <div class="text-sm font-semibold text-slate-900">
            竞标方案列表（仅需求发布方和投标开发者本人可见）
          </div>
          <div v-if="!activeDemand.bids || activeDemand.bids.length === 0" class="text-xs text-slate-400 py-4 text-center">
            暂无可见投标记录
          </div>
          <div
            v-for="bid in activeDemand.bids"
            :key="bid.id"
            class="p-4 rounded-xl border border-slate-200 space-y-2"
          >
            <div class="flex items-center justify-between">
              <div class="font-medium text-sm text-slate-900">{{ bid.sellerNickname || '开发者' }}</div>
              <div class="text-xs font-semibold text-indigo-600">报价 {{ bid.quotePrice }} 积分 · {{ bid.deliveryDays }} 天交付</div>
            </div>
            <p class="text-sm text-slate-600 whitespace-pre-line">{{ bid.proposal }}</p>
            <div class="flex items-center justify-between pt-1">
              <el-tag size="small" :type="bid.status === 'SELECTED' ? 'success' : 'info'">{{ bid.status }}</el-tag>
              <el-button
                v-if="activeDemand.status === 'OPEN' && authStore.user?.id === activeDemand.buyerId"
                type="primary"
                size="small"
                @click="chooseBid(bid.id)"
              >
                选标托管
              </el-button>
            </div>
          </div>
        </div>

        <div v-if="authStore.isLoggedIn" class="space-y-3 pt-4 border-t border-slate-200">
          <div class="text-sm font-semibold text-slate-900">需求沟通留言</div>
          <div class="space-y-2 max-h-52 overflow-y-auto">
            <div v-if="demandMessages.length === 0" class="text-xs text-slate-400">暂无沟通留言</div>
            <div
              v-for="m in demandMessages"
              :key="m.id"
              class="p-2.5 rounded-lg bg-slate-50 border border-slate-100 text-xs"
            >
              <div class="font-medium text-slate-800">{{ m.senderNickname }}</div>
              <div class="text-slate-600 mt-0.5">{{ m.content }}</div>
            </div>
          </div>
          <div class="flex gap-2">
            <el-input v-model="msgInput" placeholder="输入对需求细节的疑问或补充说明" />
            <el-button type="primary" @click="sendDemandMsg">发送</el-button>
          </div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { tradeApi } from '@/api/tradeApi'
import { useAuthStore } from '@/stores/authStore'

const router = useRouter()
const authStore = useAuthStore()
const categories = ['客服运营', '法务合规', '编程研发', '商业分析', '营销文案', '办公提效']

const loading = ref(false)
const demands = ref([])
const total = ref(0)
const filters = reactive({
  category: '',
  status: '',
  pageNum: 1,
  pageSize: 10
})

const publishVisible = ref(false)
const submittingDemand = ref(false)
const demandForm = reactive({
  title: '',
  description: '',
  category: '客服运营',
  budgetMin: 200,
  budgetMax: 600,
  deliveryDays: 5
})

const detailVisible = ref(false)
const activeDemand = ref(null)
const submittingBid = ref(false)
const bidForm = reactive({
  quotePrice: 300,
  deliveryDays: 4,
  proposal: ''
})

const demandMessages = ref([])
const msgInput = ref('')

async function loadDemands(page = 1) {
  filters.pageNum = page
  loading.value = true
  try {
    const res = await tradeApi.listDemands({
      category: filters.category || undefined,
      status: filters.status || undefined,
      pageNum: filters.pageNum,
      pageSize: filters.pageSize
    })
    demands.value = res.records || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function openPublishDialog() {
  if (!authStore.isLoggedIn) {
    router.push({ path: '/auth', query: { redirect: '/demands' } })
    return
  }
  publishVisible.value = true
}

async function submitDemand() {
  if (!demandForm.title.trim() || !demandForm.description.trim()) {
    ElMessage.warning('请填写需求标题和描述')
    return
  }
  submittingDemand.value = true
  try {
    await tradeApi.createDemand(demandForm)
    publishVisible.value = false
    ElMessage.success('定制需求已发布')
    await loadDemands(1)
  } finally {
    submittingDemand.value = false
  }
}

async function openDetailDrawer(id) {
  detailVisible.value = true
  activeDemand.value = await tradeApi.getDemandDetail(id)
  if (authStore.isLoggedIn) {
    demandMessages.value = (await tradeApi.listMessages('DEMAND', id)) || []
  } else {
    demandMessages.value = []
  }
}

async function submitBid() {
  if (!bidForm.proposal.trim()) {
    ElMessage.warning('请填写技术方案说明')
    return
  }
  submittingBid.value = true
  try {
    await tradeApi.submitBid(activeDemand.value.id, bidForm)
    bidForm.proposal = ''
    ElMessage.success('报价方案已提交')
    activeDemand.value = await tradeApi.getDemandDetail(activeDemand.value.id)
    await loadDemands(filters.pageNum)
  } finally {
    submittingBid.value = false
  }
}

async function chooseBid(bidId) {
  await ElMessageBox.confirm('选标后将立即从钱包冻结对应积分作为担保托管资金，是否确认？', '选标确认', {
    confirmButtonText: '确认托管',
    cancelButtonText: '取消'
  })
  await tradeApi.selectBid(activeDemand.value.id, bidId)
  ElMessage.success('已选标并完成资金托管，订单已生成')
  detailVisible.value = false
  await authStore.fetchMe()
  router.push('/custom-orders')
}

async function sendDemandMsg() {
  if (!msgInput.value.trim() || !activeDemand.value) {
    return
  }
  const isBuyer = authStore.user?.id === activeDemand.value.buyerId
  const receiverId = isBuyer
    ? (activeDemand.value.bids?.[0]?.sellerId || activeDemand.value.buyerId)
    : activeDemand.value.buyerId
  await tradeApi.sendMessage({
    targetType: 'DEMAND',
    targetId: activeDemand.value.id,
    receiverId,
    content: msgInput.value
  })
  msgInput.value = ''
  demandMessages.value = (await tradeApi.listMessages('DEMAND', activeDemand.value.id)) || []
}

onMounted(() => loadDemands(1))
</script>
