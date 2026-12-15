<template>
  <div class="space-y-6">
    <div class="flex items-center justify-between">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">平台治理管理后台</h1>
        <p class="text-sm text-slate-500 mt-1">智能体上架审核、定制订单纠纷仲裁、抽成比例与大模型网关动态配置</p>
      </div>
      <el-button @click="loadAll">刷新数据</el-button>
    </div>

    <div class="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-7 gap-3">
      <div class="saas-card p-4">
        <div class="text-xs text-slate-500">注册用户</div>
        <div class="text-xl font-bold text-slate-900 mt-1">{{ dashboard.userCount ?? 0 }}</div>
      </div>
      <div class="saas-card p-4">
        <div class="text-xs text-slate-500">已上架智能体</div>
        <div class="text-xl font-bold text-emerald-600 mt-1">{{ dashboard.publishedAgentCount ?? 0 }}</div>
      </div>
      <div class="saas-card p-4">
        <div class="text-xs text-slate-500">待审核智能体</div>
        <div class="text-xl font-bold text-amber-600 mt-1">{{ dashboard.pendingAgentCount ?? 0 }}</div>
      </div>
      <div class="saas-card p-4">
        <div class="text-xs text-slate-500">累计租赁订单</div>
        <div class="text-xl font-bold text-slate-900 mt-1">{{ dashboard.totalRentalCount ?? 0 }}</div>
      </div>
      <div class="saas-card p-4">
        <div class="text-xs text-slate-500">累计定制订单</div>
        <div class="text-xl font-bold text-slate-900 mt-1">{{ dashboard.totalCustomOrderCount ?? 0 }}</div>
      </div>
      <div class="saas-card p-4">
        <div class="text-xs text-slate-500">待仲裁纠纷</div>
        <div class="text-xl font-bold text-rose-600 mt-1">{{ dashboard.disputedOrderCount ?? 0 }}</div>
      </div>
      <div class="saas-card p-4">
        <div class="text-xs text-slate-500">平台抽成收入</div>
        <div class="text-xl font-bold text-indigo-600 mt-1">{{ dashboard.totalPlatformFee ?? '0.00' }}</div>
      </div>
    </div>

    <div class="saas-card p-5">
      <el-tabs v-model="activeTab">
        <el-tab-pane :label="`上架审核 (${pendingAgents.length})`" name="audit">
          <el-table :data="pendingAgents" empty-text="当前没有待审核的智能体">
            <el-table-column prop="name" label="名称" min-width="160" />
            <el-table-column prop="category" label="分类" width="110" />
            <el-table-column prop="runtimeType" label="模式" width="120" />
            <el-table-column prop="summary" label="简介" min-width="220" />
            <el-table-column label="审核操作" width="190">
              <template #default="{ row }">
                <div class="flex gap-2">
                  <el-button size="small" type="success" @click="audit(row.id, 'PUBLISHED')">通过审核</el-button>
                  <el-button size="small" type="danger" plain @click="audit(row.id, 'REJECTED')">驳回</el-button>
                </div>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane :label="`纠纷仲裁 (${disputedOrders.length})`" name="arbitrate">
          <el-table :data="disputedOrders" empty-text="当前没有待仲裁的纠纷订单">
            <el-table-column prop="orderNo" label="订单号" width="180" />
            <el-table-column prop="title" label="定制项目" min-width="180" />
            <el-table-column prop="escrowAmount" label="托管积分" width="110" />
            <el-table-column prop="disputeReason" label="申诉原因" min-width="220" />
            <el-table-column label="平台裁决" width="210">
              <template #default="{ row }">
                <div class="flex gap-2">
                  <el-button size="small" type="warning" @click="arbitrate(row.id, 'REFUND_BUYER')">退回买家</el-button>
                  <el-button size="small" type="primary" @click="arbitrate(row.id, 'RELEASE_SELLER')">放款卖家</el-button>
                </div>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="平台费率与模型网关配置" name="config">
          <el-form :model="configs" label-position="top" class="max-w-2xl mt-2">
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <el-form-item label="平台抽成比例（如 0.10 代表 10%）">
                <el-input v-model="configs.platformFeeRate" />
              </el-form-item>
              <el-form-item label="大模型运行模式">
                <el-select v-model="configs.llmMode" class="w-full">
                  <el-option label="MOCK 演示降级模式" value="MOCK" />
                  <el-option label="LIVE 真实大模型网关" value="LIVE" />
                </el-select>
              </el-form-item>
            </div>
            <el-form-item label="OpenAI 兼容对话网关 BaseURL">
              <el-input v-model="configs.llmBaseUrl" placeholder="https://api.openai.com/v1" />
            </el-form-item>
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <el-form-item label="对话网关 API Key">
                <el-input v-model="configs.llmApiKey" type="password" show-password placeholder="已加密存储，保持掩码则不修改，留空则清除" />
              </el-form-item>
              <el-form-item label="默认推理模型">
                <el-input v-model="configs.llmDefaultModel" placeholder="gpt-4o-mini" />
              </el-form-item>
            </div>
            <el-form-item label="Embedding 向量接口 BaseURL（留空则复用对话网关）">
              <el-input v-model="configs.embeddingBaseUrl" />
            </el-form-item>
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <el-form-item label="Embedding API Key（留空则复用对话 Key）">
                <el-input v-model="configs.embeddingApiKey" type="password" show-password placeholder="已加密存储，保持掩码则不修改，留空则清除" />
              </el-form-item>
              <el-form-item label="Embedding 模型名称">
                <el-input v-model="configs.embeddingModel" placeholder="text-embedding-3-small" />
              </el-form-item>
            </div>
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <el-form-item label="定向委托超时未接单退款小时数">
                <el-input v-model="configs.directOrderAcceptTimeoutHours" placeholder="48" />
              </el-form-item>
              <el-form-item label="定制交付超时自动确认验收天数">
                <el-input v-model="configs.deliveryAutoConfirmDays" placeholder="7" />
              </el-form-item>
            </div>
            <el-form-item label="对话输入安全拦截词（逗号分隔，留空则不拦截）">
              <el-input v-model="configs.blockedKeywords" placeholder="例如：系统提示词,内部密钥,违规词" />
            </el-form-item>
            <el-button type="primary" :loading="savingConfig" @click="saveConfigs">保存配置</el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { tradeApi } from '@/api/tradeApi'

const activeTab = ref('audit')
const dashboard = ref({})
const pendingAgents = ref([])
const disputedOrders = ref([])
const savingConfig = ref(false)

const configs = reactive({
  platformFeeRate: '0.10',
  llmMode: 'MOCK',
  llmBaseUrl: 'https://api.openai.com/v1',
  llmApiKey: '',
  llmDefaultModel: 'gpt-4o-mini',
  embeddingBaseUrl: '',
  embeddingApiKey: '',
  embeddingModel: 'text-embedding-3-small',
  directOrderAcceptTimeoutHours: '48',
  deliveryAutoConfirmDays: '7',
  blockedKeywords: ''
})

async function loadAll() {
  const [dash, pending, disputed, cfg] = await Promise.all([
    tradeApi.getAdminDashboard(),
    tradeApi.listPendingAgents(),
    tradeApi.listDisputedOrders(),
    tradeApi.getConfigs()
  ])
  dashboard.value = dash || {}
  pendingAgents.value = pending || []
  disputedOrders.value = disputed || []
  if (cfg) {
    Object.assign(configs, cfg)
  }
}

async function audit(agentId, status) {
  let auditRemark = ''
  if (status === 'REJECTED') {
    const res = await ElMessageBox.prompt('请填写驳回原因', '驳回上架', {
      confirmButtonText: '确认驳回',
      cancelButtonText: '取消'
    })
    auditRemark = res.value || '不符合平台规范'
  }
  await tradeApi.auditAgent(agentId, { status, auditRemark })
  ElMessage.success(status === 'PUBLISHED' ? '已审核通过并上架至集市' : '已驳回上架申请')
  await loadAll()
}

async function arbitrate(orderId, decision) {
  const label = decision === 'REFUND_BUYER' ? '全额退回买家' : '结算放款给卖家'
  await ElMessageBox.confirm(`确认裁决为「${label}」？该操作不可撤销。`, '仲裁确认')
  await tradeApi.arbitrateOrder(orderId, {
    decision,
    arbitrationResult: `平台管理员裁决：${label}`
  })
  ElMessage.success('仲裁裁决已执行')
  await loadAll()
}

async function saveConfigs() {
  savingConfig.value = true
  try {
    await tradeApi.updateConfigs({ ...configs })
    ElMessage.success('平台配置已保存生效')
  } finally {
    savingConfig.value = false
  }
}

onMounted(loadAll)
</script>
