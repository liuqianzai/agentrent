<template>
  <div class="space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">定制担保订单</h1>
        <p class="text-sm text-slate-500 mt-1">支持沙盒试跑验收、退回修改、自动分账放款与平台仲裁</p>
      </div>
      <el-radio-group v-model="roleFilter" @change="loadOrders">
        <el-radio-button value="">全部订单</el-radio-button>
        <el-radio-button value="buyer">我发起的定制</el-radio-button>
        <el-radio-button value="seller">我承接的定制</el-radio-button>
      </el-radio-group>
    </div>

    <div v-loading="loading" class="space-y-4">
      <div v-if="orders.length === 0 && !loading" class="saas-card p-12 text-center text-slate-400">
        暂无定制订单，可前往需求大厅发布或竞标。
      </div>

      <div v-for="order in orders" :key="order.id" class="saas-card p-5 space-y-4">
        <div class="flex flex-wrap items-start justify-between gap-3">
          <div>
            <div class="flex items-center gap-2 mb-1">
              <span class="text-xs font-mono text-slate-400">{{ order.orderNo }}</span>
              <el-tag size="small" :type="statusType(order.status)">{{ statusLabel(order.status) }}</el-tag>
              <el-tag size="small" effect="plain">
                {{ order.sourceType === 'DIRECT_HIRE' ? '定向委托' : '需求选标' }}
              </el-tag>
            </div>
            <h3 class="text-lg font-semibold text-slate-900">{{ order.title }}</h3>
          </div>
          <div class="text-right">
            <div class="text-base font-bold text-indigo-600">托管金额 {{ order.escrowAmount }} 积分</div>
            <div class="text-xs text-slate-500 mt-0.5">
              买家：{{ order.buyerNickname }} · 开发者：{{ order.sellerNickname }}
            </div>
          </div>
        </div>

        <p class="text-sm text-slate-600 bg-slate-50 rounded-xl p-3.5 border border-slate-100 whitespace-pre-line">
          {{ order.requirement }}
        </p>

        <div v-if="order.deliveredAgentId" class="p-3.5 rounded-xl bg-emerald-50 border border-emerald-200 text-sm text-emerald-900 flex flex-wrap items-center justify-between gap-3">
          <div>
            <span class="font-semibold">已交付私有智能体：{{ order.deliveredAgentName || `#${order.deliveredAgentId}` }}</span>
            <div class="text-xs text-emerald-700 mt-0.5">{{ order.deliveryNote }}</div>
          </div>
          <el-button type="success" size="small" @click="goSandboxTest(order.deliveredAgentId)">
            沙盒测试
          </el-button>
        </div>

        <div v-if="order.disputeReason" class="p-3 rounded-xl bg-rose-50 border border-rose-200 text-xs text-rose-700">
          纠纷原因：{{ order.disputeReason }}
          <span v-if="order.arbitrationResult"> · 仲裁结果：{{ order.arbitrationResult }}</span>
        </div>

        <div class="flex flex-wrap items-center justify-between gap-3 pt-2 border-t border-slate-100">
          <div class="flex flex-wrap gap-2">
            <template v-if="authStore.user?.id === order.sellerId">
              <el-button v-if="order.status === 'PENDING_ACCEPT'" type="primary" size="small" @click="handleAccept(order.id)">
                确认接单
              </el-button>
              <el-button v-if="order.status === 'PENDING_ACCEPT'" type="danger" size="small" plain @click="handleReject(order.id)">
                拒绝接单
              </el-button>
              <el-button
                v-if="order.status === 'IN_PROGRESS' || order.status === 'DELIVERED'"
                type="primary"
                size="small"
                @click="openDeliverDialog(order)"
              >
                交付智能体
              </el-button>
            </template>

            <template v-if="authStore.user?.id === order.buyerId">
              <el-button v-if="order.status === 'DELIVERED'" type="success" size="small" @click="handleConfirm(order.id)">
                确认验收
              </el-button>
              <el-button v-if="order.status === 'DELIVERED'" type="warning" size="small" plain @click="openActionDialog(order, 'revision')">
                退回修改
              </el-button>
            </template>

            <el-button
              v-if="order.status === 'IN_PROGRESS' || order.status === 'DELIVERED'"
              type="danger"
              size="small"
              plain
              @click="openActionDialog(order, 'dispute')"
            >
              申请仲裁
            </el-button>
          </div>

          <el-button size="small" plain @click="openMessageDrawer(order)">沟通记录</el-button>
        </div>
      </div>
    </div>

    <el-dialog v-model="deliverVisible" title="交付定制专属智能体" width="580px">
      <el-form :model="deliverForm" label-position="top">
        <el-form-item label="交付方式">
          <el-radio-group v-model="deliverMode">
            <el-radio-button value="new">在线创建私有智能体交付</el-radio-button>
            <el-radio-button value="existing">关联我名下已有智能体</el-radio-button>
          </el-radio-group>
        </el-form-item>

        <template v-if="deliverMode === 'existing'">
          <el-form-item label="选择已有智能体">
            <el-select v-model="deliverForm.existingAgentId" class="w-full" placeholder="请选择">
              <el-option v-for="a in sellerAgents" :key="a.id" :label="a.name" :value="a.id" />
            </el-select>
          </el-form-item>
        </template>

        <template v-else>
          <div class="grid grid-cols-2 gap-3">
            <el-form-item label="专属智能体名称">
              <el-input v-model="deliverForm.newAgentName" placeholder="例如：企业专属客服助手" />
            </el-form-item>
            <el-form-item label="运行模式">
              <el-select v-model="deliverForm.runtimeType" class="w-full">
                <el-option label="平台托管型" value="HOSTED" />
                <el-option label="外部接口代理" value="EXTERNAL_API" />
              </el-select>
            </el-form-item>
          </div>
          <el-form-item label="智能体简介">
            <el-input v-model="deliverForm.newAgentSummary" />
          </el-form-item>
          <el-form-item v-if="deliverForm.runtimeType === 'HOSTED'" label="定制系统提示词">
            <el-input v-model="deliverForm.systemPrompt" type="textarea" :rows="4" />
          </el-form-item>
          <el-form-item v-else label="外部 Agent 接口地址">
            <el-input v-model="deliverForm.externalApiUrl" placeholder="https://... 或 mock://custom" />
          </el-form-item>
          <el-form-item label="开场白">
            <el-input v-model="deliverForm.welcomeMessage" />
          </el-form-item>
        </template>

        <el-form-item label="交付说明">
          <el-input v-model="deliverForm.deliveryNote" placeholder="说明验收测试要点与使用建议" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="deliverVisible = false">取消</el-button>
        <el-button type="primary" :loading="delivering" @click="submitDeliver">确认交付</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="remarkVisible" :title="remarkAction === 'revision' ? '填写退回修改意见' : '填写纠纷仲裁说明'" width="460px">
      <el-input v-model="remarkText" type="textarea" :rows="4" placeholder="请详细说明原因或需要调整的地方" />
      <template #footer>
        <el-button @click="remarkVisible = false">取消</el-button>
        <el-button type="primary" @click="submitRemarkAction">提交</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="msgDrawerVisible" :title="`订单沟通记录：${activeMsgOrder?.title || ''}`" size="480px">
      <div class="flex flex-col h-full justify-between gap-4">
        <div class="space-y-3 overflow-y-auto flex-1">
          <div v-if="orderMessages.length === 0" class="text-xs text-slate-400 text-center py-8">暂无留言</div>
          <div
            v-for="m in orderMessages"
            :key="m.id"
            class="p-3 rounded-xl border text-sm"
            :class="m.senderId === authStore.user?.id ? 'bg-indigo-50 border-indigo-100' : 'bg-slate-50 border-slate-200'"
          >
            <div class="text-xs font-semibold text-slate-800 mb-1">{{ m.senderNickname }}</div>
            <div class="text-slate-700 whitespace-pre-wrap">{{ m.content }}</div>
          </div>
        </div>
        <div class="flex gap-2 pt-3 border-t border-slate-200">
          <el-input v-model="orderMsgInput" placeholder="输入沟通消息（全程留痕便于验收与仲裁）" @keyup.enter="sendOrderMessage" />
          <el-button type="primary" @click="sendOrderMessage">发送</el-button>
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
import { agentApi } from '@/api/agentApi'
import { useAuthStore } from '@/stores/authStore'

const router = useRouter()
const authStore = useAuthStore()

const loading = ref(false)
const roleFilter = ref('')
const orders = ref([])

const deliverVisible = ref(false)
const deliverMode = ref('new')
const delivering = ref(false)
const targetOrderId = ref(null)
const sellerAgents = ref([])
const deliverForm = reactive({
  existingAgentId: null,
  newAgentName: '',
  newAgentSummary: '',
  runtimeType: 'HOSTED',
  systemPrompt: '',
  welcomeMessage: '',
  modelName: 'gpt-4o-mini',
  externalApiUrl: '',
  externalApiKey: '',
  deliveryNote: ''
})

const remarkVisible = ref(false)
const remarkAction = ref('revision')
const remarkOrderId = ref(null)
const remarkText = ref('')

const msgDrawerVisible = ref(false)
const activeMsgOrder = ref(null)
const orderMessages = ref([])
const orderMsgInput = ref('')

function statusLabel(status) {
  const map = {
    PENDING_ACCEPT: '待开发者接单',
    IN_PROGRESS: '制作开发中的',
    DELIVERED: '待买家沙盒验收',
    COMPLETED: '已验收完成',
    DISPUTED: '纠纷仲裁中',
    REFUNDED: '已退回资金'
  }
  return map[status] || status
}

function statusType(status) {
  if (status === 'COMPLETED') {
    return 'success'
  }
  if (status === 'DELIVERED' || status === 'PENDING_ACCEPT') {
    return 'warning'
  }
  if (status === 'DISPUTED') {
    return 'danger'
  }
  return 'info'
}

async function loadOrders() {
  loading.value = true
  try {
    orders.value = (await tradeApi.listMyOrders(roleFilter.value)) || []
  } finally {
    loading.value = false
  }
}

async function handleAccept(id) {
  await tradeApi.acceptOrder(id)
  ElMessage.success('已接单，请按约定时限完成交付')
  await loadOrders()
}

async function handleReject(id) {
  await ElMessageBox.confirm('确认拒绝该定向委托？托管积分将退回买家。', '拒单确认')
  await tradeApi.rejectOrder(id)
  ElMessage.success('已拒单并退回买家托管资金')
  await loadOrders()
}

async function openDeliverDialog(order) {
  targetOrderId.value = order.id
  deliverMode.value = 'new'
  deliverForm.existingAgentId = null
  deliverForm.newAgentName = `${order.title}专属智能体`
  deliverForm.newAgentSummary = order.title
  deliverForm.runtimeType = 'HOSTED'
  deliverForm.systemPrompt = ''
  deliverForm.welcomeMessage = '你好，我是为你专属定制的智能体，欢迎测试验收。'
  deliverForm.deliveryNote = '已完成初版配置，请进入沙盒进行多轮验收测试。'
  sellerAgents.value = (await agentApi.listSellerAgents()) || []
  deliverVisible.value = true
}

async function submitDeliver() {
  delivering.value = true
  try {
    const payload = deliverMode.value === 'existing'
      ? { existingAgentId: deliverForm.existingAgentId, deliveryNote: deliverForm.deliveryNote }
      : { ...deliverForm, existingAgentId: null }
    await tradeApi.deliverOrder(targetOrderId.value, payload)
    deliverVisible.value = false
    ElMessage.success('交付成功，已通知买家进行沙盒验收')
    await loadOrders()
  } finally {
    delivering.value = false
  }
}

function goSandboxTest(agentId) {
  router.push({ path: '/workbench', query: { agentId, sandbox: '1' } })
}

async function handleConfirm(id) {
  await ElMessageBox.confirm('确认验收通过后，托管积分将自动结算给开发者，定制智能体归属权将移交至你名下。', '确认验收')
  await tradeApi.confirmOrder(id)
  ElMessage.success('验收完成，资金已结算放款')
  await Promise.all([loadOrders(), authStore.fetchMe()])
}

function openActionDialog(order, type) {
  remarkOrderId.value = order.id
  remarkAction.value = type
  remarkText.value = ''
  remarkVisible.value = true
}

async function submitRemarkAction() {
  if (remarkAction.value === 'revision') {
    await tradeApi.revisionOrder(remarkOrderId.value, remarkText.value)
    ElMessage.success('已退回给开发者修改')
  } else {
    await tradeApi.disputeOrder(remarkOrderId.value, remarkText.value)
    ElMessage.success('已发起平台纠纷仲裁，等待管理员裁决')
  }
  remarkVisible.value = false
  await loadOrders()
}

async function openMessageDrawer(order) {
  activeMsgOrder.value = order
  msgDrawerVisible.value = true
  orderMessages.value = (await tradeApi.listMessages('ORDER', order.id)) || []
  await tradeApi.markRead('ORDER', order.id)
  await authStore.fetchUnreadCount()
}

async function sendOrderMessage() {
  if (!orderMsgInput.value.trim() || !activeMsgOrder.value) {
    return
  }
  const o = activeMsgOrder.value
  const receiverId = authStore.user?.id === o.buyerId ? o.sellerId : o.buyerId
  await tradeApi.sendMessage({
    targetType: 'ORDER',
    targetId: o.id,
    receiverId,
    content: orderMsgInput.value
  })
  orderMsgInput.value = ''
  orderMessages.value = (await tradeApi.listMessages('ORDER', o.id)) || []
}

onMounted(loadOrders)
</script>
