<template>
  <div class="space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">卖家创作中心</h1>
        <p class="text-sm text-slate-500 mt-1">管理你上架或拥有的智能体、上传知识库文档与配置黑盒代理接口</p>
      </div>
      <el-button type="primary" @click="openCreateDialog">新建智能体</el-button>
    </div>

    <section v-if="analytics" class="space-y-4">
      <div class="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div class="saas-card p-4">
          <div class="text-xs text-slate-500">累计服务调用</div>
          <div class="text-2xl font-bold text-slate-900 mt-1">{{ analytics.totalCalls ?? 0 }}</div>
        </div>
        <div class="saas-card p-4">
          <div class="text-xs text-slate-500">近 7 日调用次数</div>
          <div class="text-2xl font-bold text-indigo-600 mt-1">{{ analytics.last7DaysCalls ?? 0 }}</div>
        </div>
        <div class="saas-card p-4">
          <div class="text-xs text-slate-500">近 7 日分账收益</div>
          <div class="text-2xl font-bold text-emerald-600 mt-1">{{ analytics.last7DaysIncome ?? '0.00' }}</div>
        </div>
        <div class="saas-card p-4">
          <div class="text-xs text-slate-500">累计创作者收益</div>
          <div class="text-2xl font-bold text-slate-900 mt-1">{{ analytics.totalEarned ?? '0.00' }}</div>
        </div>
      </div>

      <div class="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <div class="lg:col-span-2 saas-card p-5">
          <div class="flex items-center justify-between mb-4">
            <h2 class="text-sm font-semibold text-slate-900">近 7 日调用与收益趋势</h2>
            <span class="text-xs text-slate-400">蓝色柱为调用次数</span>
          </div>
          <div class="grid grid-cols-7 gap-2 items-end h-32 pt-4">
            <div
              v-for="d in analytics.dailyStats || []"
              :key="d.date"
              class="flex flex-col items-center justify-end h-full gap-1"
            >
              <span class="text-[11px] text-slate-500">{{ d.calls }}</span>
              <div
                class="w-full max-w-[32px] rounded-t bg-indigo-500/85 transition-all"
                :style="{ height: `${Math.max(6, Math.round((Number(d.calls || 0) / maxDailyCalls) * 72))}px` }"
              />
              <span class="text-[11px] text-slate-400">{{ d.date.slice(5) }}</span>
              <span class="text-[10px] text-emerald-600">+{{ d.income }}</span>
            </div>
          </div>
        </div>

        <div class="saas-card p-5">
          <h2 class="text-sm font-semibold text-slate-900 mb-3">热门智能体排行</h2>
          <div v-if="!analytics.topAgents || analytics.topAgents.length === 0" class="text-xs text-slate-400 py-6 text-center">
            暂无上架智能体数据
          </div>
          <div v-else class="space-y-2.5">
            <div
              v-for="(item, idx) in analytics.topAgents"
              :key="item.id"
              class="flex items-center justify-between text-xs py-1 border-b border-slate-100 last:border-0"
            >
              <span class="text-slate-700 font-medium truncate max-w-[160px]">{{ idx + 1 }}. {{ item.name }}</span>
              <span class="text-slate-500 shrink-0">{{ item.callCount ?? 0 }} 次 · {{ item.ratingAvg ?? '5.00' }} 分</span>
            </div>
          </div>
        </div>
      </div>
    </section>

    <div class="saas-card overflow-hidden" v-loading="loading">
      <el-table :data="myAgents" empty-text="你还没有创建过智能体，点击右上角新建一个吧">
        <el-table-column prop="name" label="智能体名称" min-width="180" />
        <el-table-column prop="category" label="分类" width="110" />
        <el-table-column label="运行模式" width="120">
          <template #default="{ row }">
            <el-tag size="small" :type="row.runtimeType === 'HOSTED' ? 'success' : 'warning'" effect="plain">
              {{ row.runtimeType === 'HOSTED' ? '平台托管' : '外部网关' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="130">
          <template #default="{ row }">
            <el-tag size="small" :type="statusTagType(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="定价（次/周/月）" min-width="160">
          <template #default="{ row }">
            <span class="text-xs text-slate-600">{{ row.pricePerCall }} / {{ row.priceWeekly }} / {{ row.priceMonthly }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="callCount" label="调用次数" width="100" />
        <el-table-column label="操作" width="350" fixed="right">
          <template #default="{ row }">
            <div class="flex items-center gap-1.5 flex-wrap">
              <el-button size="small" plain @click="openEditDialog(row)">编辑</el-button>
              <el-button
                v-if="row.runtimeType === 'HOSTED'"
                size="small"
                type="primary"
                plain
                @click="openKnowledgeDrawer(row)"
              >
                知识库
              </el-button>
              <el-button
                v-if="row.runtimeType === 'HOSTED'"
                size="small"
                plain
                @click="openToolDrawer(row)"
              >
                工具扩展
              </el-button>
              <el-button
                v-if="row.visibility === 'PUBLIC' && row.status === 'PUBLISHED'"
                size="small"
                type="warning"
                plain
                @click="changeStatus(row.id, 'OFFLINE')"
              >
                下架
              </el-button>
              <el-button
                v-if="row.visibility === 'PUBLIC' && (row.status === 'OFFLINE' || row.status === 'REJECTED')"
                size="small"
                type="success"
                plain
                @click="changeStatus(row.id, 'PENDING_REVIEW')"
              >
                提交审核
              </el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="formVisible" :title="editingId ? '编辑智能体配置' : '创建并上架新智能体'" width="680px">
      <el-form :model="agentForm" label-position="top">
        <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <el-form-item label="智能体名称">
            <el-input v-model="agentForm.name" placeholder="例如：跨境电商售后专家" />
          </el-form-item>
          <el-form-item label="业务分类">
            <el-select v-model="agentForm.category" class="w-full">
              <el-option v-for="c in categories" :key="c" :label="c" :value="c" />
            </el-select>
          </el-form-item>
        </div>

        <el-form-item label="一句话简介">
          <el-input v-model="agentForm.summary" maxlength="200" placeholder="展示在集市卡片上的核心卖点" />
        </el-form-item>

        <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <el-form-item label="接入运行模式">
            <el-radio-group v-model="agentForm.runtimeType">
              <el-radio-button value="HOSTED">平台托管（提示词+知识库）</el-radio-button>
              <el-radio-button value="EXTERNAL_API">外部接口代理</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="标签（逗号分隔）">
            <el-input v-model="agentForm.tags" placeholder="电商,知识库,自动化" />
          </el-form-item>
        </div>

        <template v-if="agentForm.runtimeType === 'HOSTED'">
          <el-form-item label="系统提示词（黑盒保护，仅平台运行时可见）">
            <el-input v-model="agentForm.systemPrompt" type="textarea" :rows="4" placeholder="定义智能体角色、工作流程与输出规范" />
          </el-form-item>
          <div class="grid grid-cols-3 gap-4">
            <el-form-item label="推荐模型">
              <el-input v-model="agentForm.modelName" placeholder="gpt-4o-mini" />
            </el-form-item>
            <el-form-item label="温度 Temperature">
              <el-input-number v-model="agentForm.temperature" :min="0" :max="2" :step="0.1" class="!w-full" />
            </el-form-item>
            <el-form-item label="最大输出 Token">
              <el-input-number v-model="agentForm.maxTokens" :min="256" :max="8192" :step="256" class="!w-full" />
            </el-form-item>
          </div>
        </template>

        <template v-else>
          <el-form-item label="外部 Agent 接口地址（支持 OpenAI 兼容 SSE 或 JSON 接口）">
            <el-input v-model="agentForm.externalApiUrl" placeholder="https://api.example.com/v1/chat/completions 或 mock://demo" />
          </el-form-item>
          <div class="grid grid-cols-2 gap-4">
            <el-form-item label="外部接口鉴权密钥（平台加密保存）">
              <el-input v-model="agentForm.externalApiKey" type="password" show-password placeholder="已加密保存，编辑时保持掩码不变" />
            </el-form-item>
            <el-form-item label="外部接口协议">
              <el-select v-model="agentForm.externalProtocol" class="w-full">
                <el-option label="OpenAI 兼容流式" value="OPENAI_COMPATIBLE" />
                <el-option label="自定义 JSON 问答" value="CUSTOM_JSON" />
              </el-select>
            </el-form-item>
          </div>
        </template>

        <el-form-item label="开场白">
          <el-input v-model="agentForm.welcomeMessage" placeholder="买家打开工作台时智能体发送的第一句话" />
        </el-form-item>

        <el-form-item label="详细介绍">
          <el-input v-model="agentForm.description" type="textarea" :rows="3" />
        </el-form-item>

        <div class="grid grid-cols-2 sm:grid-cols-3 gap-3">
          <el-form-item label="免费试用次数">
            <el-input-number v-model="agentForm.freeTrialCount" :min="0" :max="50" class="!w-full" />
          </el-form-item>
          <el-form-item label="按次价格（积分）">
            <el-input-number v-model="agentForm.pricePerCall" :min="0" :step="1" class="!w-full" />
          </el-form-item>
          <el-form-item label="周租价格（积分）">
            <el-input-number v-model="agentForm.priceWeekly" :min="0" :step="5" class="!w-full" />
          </el-form-item>
          <el-form-item label="周租包含次数">
            <el-input-number v-model="agentForm.weeklyQuota" :min="10" :step="50" class="!w-full" />
          </el-form-item>
          <el-form-item label="月租价格（积分）">
            <el-input-number v-model="agentForm.priceMonthly" :min="0" :step="10" class="!w-full" />
          </el-form-item>
          <el-form-item label="月租包含次数">
            <el-input-number v-model="agentForm.monthlyQuota" :min="50" :step="100" class="!w-full" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveAgent">保存</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="kbDrawerVisible" :title="`知识库管理：${kbAgent?.name || ''}`" size="600px" @close="stopKbPolling">
      <div class="space-y-5">
        <div class="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-3">
          <div class="text-sm font-medium text-slate-800">上传业务文档（支持 TXT、Markdown、PDF）</div>
          <div class="flex items-center gap-3">
            <input ref="fileInputRef" type="file" accept=".txt,.md,.markdown,.pdf" class="text-sm text-slate-600" />
            <el-button type="primary" :loading="uploadingKb" @click="uploadDoc">上传并切片入库</el-button>
          </div>
          <div class="text-xs text-slate-500">
            文档会自动分段切片并存入 MySQL；配置 Embedding 后自动启用向量与关键词 RRF 混合检索。
          </div>
        </div>

        <div class="space-y-2.5">
          <div class="flex items-center justify-between">
            <div class="text-sm font-semibold text-slate-900">已挂载文档（{{ kbDocs.length }}）</div>
            <el-button size="small" plain @click="refreshKbDocs">刷新状态</el-button>
          </div>
          <div v-if="kbDocs.length === 0" class="text-xs text-slate-400 py-4 text-center">暂无知识库文档</div>
          <div
            v-for="doc in kbDocs"
            :key="doc.id"
            class="p-3.5 rounded-xl border border-slate-200 flex items-center justify-between gap-3"
          >
            <div>
              <div class="flex items-center gap-2">
                <span class="text-sm font-medium text-slate-900">{{ doc.fileName }}</span>
                <el-tag size="small" :type="docStatusType(doc.status)">{{ docStatusLabel(doc.status) }}</el-tag>
              </div>
              <div class="text-xs text-slate-500 mt-0.5">
                {{ doc.fileType }} · {{ doc.charCount }} 字符 · {{ doc.chunkCount }} 个切片
              </div>
            </div>
            <div class="flex items-center gap-2">
              <el-button size="small" plain :disabled="doc.status !== 'READY'" @click="previewChunks(doc.id)">
                查看切片
              </el-button>
              <el-button size="small" type="danger" plain @click="removeDoc(doc.id)">删除</el-button>
            </div>
          </div>
        </div>

        <div v-if="previewChunkList.length > 0" class="space-y-2 pt-3 border-t border-slate-200">
          <div class="text-sm font-semibold text-slate-900">切片预览</div>
          <div
            v-for="chunk in previewChunkList"
            :key="chunk.id"
            class="p-3 rounded-lg bg-slate-50 border border-slate-100 text-xs text-slate-700 whitespace-pre-wrap"
          >
            <div class="text-slate-400 mb-1">切片序号 {{ chunk.chunkIndex }} · 向量维度 {{ chunk.embeddingDim }}</div>
            <div>{{ chunk.content }}</div>
          </div>
        </div>
      </div>
    </el-drawer>

    <el-drawer v-model="toolDrawerVisible" :title="`工具扩展：${toolAgent?.name || ''}`" size="580px">
      <div class="space-y-5">
        <div class="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-3">
          <div class="text-sm font-semibold text-slate-900">新增 HTTP 工具（按关键词自动触发注入上下文）</div>
          <el-form :model="toolForm" label-position="top">
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <el-form-item label="工具名称">
                <el-input v-model="toolForm.name" placeholder="例如：订单物流查询" />
              </el-form-item>
              <el-form-item label="请求方法">
                <el-select v-model="toolForm.httpMethod" class="w-full">
                  <el-option label="POST" value="POST" />
                  <el-option label="GET" value="GET" />
                </el-select>
              </el-form-item>
            </div>
            <el-form-item label="触发关键词（逗号分隔，留空则每轮必触发）">
              <el-input v-model="toolForm.triggerKeywords" placeholder="例如：物流,快递,运费" />
            </el-form-item>
            <el-form-item label="工具接口地址（支持 https:// 或演示 mock://tool/demo）">
              <el-input v-model="toolForm.endpointUrl" placeholder="https://api.example.com/tool 或 mock://tool/demo" />
            </el-form-item>
            <el-form-item label="鉴权请求头 Authorization（可选，加密保存）">
              <el-input v-model="toolForm.authHeader" type="password" show-password placeholder="例如：Bearer xxx" />
            </el-form-item>
            <el-form-item label="工具说明">
              <el-input v-model="toolForm.description" placeholder="说明该工具返回的业务数据" />
            </el-form-item>
          </el-form>
          <el-button type="primary" :loading="savingTool" @click="submitTool">添加工具</el-button>
        </div>

        <div class="space-y-2.5">
          <div class="text-sm font-semibold text-slate-900">已挂载工具（{{ agentTools.length }}）</div>
          <div v-if="agentTools.length === 0" class="text-xs text-slate-400 py-4 text-center">暂无绑定工具</div>
          <div
            v-for="t in agentTools"
            :key="t.id"
            class="p-3.5 rounded-xl border border-slate-200 flex items-center justify-between gap-3"
          >
            <div class="min-w-0">
              <div class="flex items-center gap-2">
                <span class="text-sm font-medium text-slate-900">{{ t.name }}</span>
                <el-tag size="small" effect="plain">{{ t.httpMethod }}</el-tag>
              </div>
              <div class="text-xs text-slate-500 truncate mt-0.5">{{ t.endpointUrl }}</div>
              <div class="text-xs text-slate-400 mt-0.5">触发词：{{ t.triggerKeywords || '全量触发' }}</div>
            </div>
            <el-button size="small" type="danger" plain @click="removeTool(t.id)">删除</el-button>
          </div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { agentApi } from '@/api/agentApi'

const categories = ['客服运营', '法务合规', '编程研发', '商业分析', '营销文案', '办公提效']
const loading = ref(false)
const myAgents = ref([])
const analytics = ref(null)
const formVisible = ref(false)
const editingId = ref(null)
const saving = ref(false)

const toolDrawerVisible = ref(false)
const toolAgent = ref(null)
const agentTools = ref([])
const savingTool = ref(false)
const toolForm = reactive({
  name: '',
  description: '',
  endpointUrl: '',
  httpMethod: 'POST',
  authHeader: '',
  triggerKeywords: '',
  enabled: 1
})

const maxDailyCalls = computed(() => {
  const stats = analytics.value?.dailyStats || []
  return Math.max(1, ...stats.map((d) => Number(d.calls || 0)))
})

const kbDrawerVisible = ref(false)
const kbAgent = ref(null)
const kbDocs = ref([])
const previewChunkList = ref([])
const uploadingKb = ref(false)
const fileInputRef = ref(null)
let kbPollTimer = null

function docStatusLabel(status) {
  const map = { PROCESSING: '切片处理中', READY: '已就绪', FAILED: '处理失败' }
  return map[status] || status
}

function docStatusType(status) {
  if (status === 'READY') {
    return 'success'
  }
  if (status === 'PROCESSING') {
    return 'warning'
  }
  return 'danger'
}

function stopKbPolling() {
  if (kbPollTimer) {
    clearInterval(kbPollTimer)
    kbPollTimer = null
  }
}

function syncKbPolling() {
  const hasProcessing = kbDocs.value.some((d) => d.status === 'PROCESSING')
  if (kbDrawerVisible.value && hasProcessing && !kbPollTimer) {
    kbPollTimer = setInterval(() => {
      refreshKbDocs()
    }, 2500)
  } else if (!hasProcessing || !kbDrawerVisible.value) {
    stopKbPolling()
  }
}

const agentForm = reactive({
  name: '',
  summary: '',
  description: '',
  category: '客服运营',
  tags: '',
  coverUrl: '',
  runtimeType: 'HOSTED',
  systemPrompt: '',
  welcomeMessage: '',
  modelName: 'gpt-4o-mini',
  temperature: 0.7,
  maxTokens: 2048,
  externalApiUrl: '',
  externalApiKey: '',
  externalProtocol: 'OPENAI_COMPATIBLE',
  freeTrialCount: 3,
  pricePerCall: 2,
  priceWeekly: 30,
  priceMonthly: 99,
  weeklyQuota: 200,
  monthlyQuota: 1000
})

function statusLabel(status) {
  const map = {
    PENDING_REVIEW: '待审核',
    PUBLISHED: '已上架',
    REJECTED: '已驳回',
    OFFLINE: '已下架',
    PRIVATE_ACTIVE: '私有定制'
  }
  return map[status] || status
}

function statusTagType(status) {
  if (status === 'PUBLISHED' || status === 'PRIVATE_ACTIVE') {
    return 'success'
  }
  if (status === 'PENDING_REVIEW') {
    return 'warning'
  }
  if (status === 'REJECTED') {
    return 'danger'
  }
  return 'info'
}

async function loadMyAgents() {
  loading.value = true
  try {
    const [agentList, analyticsData] = await Promise.all([
      agentApi.listSellerAgents(),
      agentApi.getSellerAnalytics()
    ])
    myAgents.value = agentList || []
    analytics.value = analyticsData || null
  } finally {
    loading.value = false
  }
}

async function openToolDrawer(row) {
  toolAgent.value = row
  toolDrawerVisible.value = true
  agentTools.value = (await agentApi.listAgentTools(row.id)) || []
}

async function submitTool() {
  if (!toolForm.name.trim() || !toolForm.endpointUrl.trim()) {
    ElMessage.warning('请填写工具名称和接口地址')
    return
  }
  savingTool.value = true
  try {
    await agentApi.createAgentTool(toolAgent.value.id, toolForm)
    Object.assign(toolForm, {
      name: '',
      description: '',
      endpointUrl: '',
      httpMethod: 'POST',
      authHeader: '',
      triggerKeywords: '',
      enabled: 1
    })
    ElMessage.success('工具已添加')
    agentTools.value = (await agentApi.listAgentTools(toolAgent.value.id)) || []
  } finally {
    savingTool.value = false
  }
}

async function removeTool(toolId) {
  await agentApi.deleteAgentTool(toolId)
  ElMessage.success('工具已移除')
  agentTools.value = (await agentApi.listAgentTools(toolAgent.value.id)) || []
}

function openCreateDialog() {
  editingId.value = null
  Object.assign(agentForm, {
    name: '',
    summary: '',
    description: '',
    category: '客服运营',
    tags: '',
    coverUrl: '',
    runtimeType: 'HOSTED',
    systemPrompt: '',
    welcomeMessage: '',
    modelName: 'gpt-4o-mini',
    temperature: 0.7,
    maxTokens: 2048,
    externalApiUrl: '',
    externalApiKey: '',
    externalProtocol: 'OPENAI_COMPATIBLE',
    freeTrialCount: 3,
    pricePerCall: 2,
    priceWeekly: 30,
    priceMonthly: 99,
    weeklyQuota: 200,
    monthlyQuota: 1000
  })
  formVisible.value = true
}

async function openEditDialog(row) {
  const detail = await agentApi.getSellerDetail(row.id)
  editingId.value = row.id
  Object.assign(agentForm, {
    name: detail.name,
    summary: detail.summary,
    description: detail.description || '',
    category: detail.category,
    tags: detail.tags || '',
    coverUrl: detail.coverUrl || '',
    runtimeType: detail.runtimeType,
    systemPrompt: detail.systemPrompt || '',
    welcomeMessage: detail.welcomeMessage || '',
    modelName: detail.modelName || 'gpt-4o-mini',
    temperature: Number(detail.temperature ?? 0.7),
    maxTokens: detail.maxTokens ?? 2048,
    externalApiUrl: detail.externalApiUrl || '',
    externalApiKey: detail.externalApiKey || '',
    externalProtocol: detail.externalProtocol || 'OPENAI_COMPATIBLE',
    freeTrialCount: detail.freeTrialCount ?? 3,
    pricePerCall: Number(detail.pricePerCall ?? 2),
    priceWeekly: Number(detail.priceWeekly ?? 30),
    priceMonthly: Number(detail.priceMonthly ?? 99),
    weeklyQuota: detail.weeklyQuota ?? 200,
    monthlyQuota: detail.monthlyQuota ?? 1000
  })
  formVisible.value = true
}

async function saveAgent() {
  if (!agentForm.name.trim() || !agentForm.summary.trim()) {
    ElMessage.warning('请填写智能体名称和简介')
    return
  }
  saving.value = true
  try {
    if (editingId.value) {
      await agentApi.updateAgent(editingId.value, agentForm)
      ElMessage.success('智能体配置已更新')
    } else {
      await agentApi.createAgent(agentForm)
      ElMessage.success('智能体已创建并提交审核')
    }
    formVisible.value = false
    await loadMyAgents()
  } finally {
    saving.value = false
  }
}

async function changeStatus(id, status) {
  await agentApi.updateAgentStatus(id, status)
  ElMessage.success('状态已更新')
  await loadMyAgents()
}

async function openKnowledgeDrawer(row) {
  kbAgent.value = row
  previewChunkList.value = []
  kbDrawerVisible.value = true
  await refreshKbDocs()
}

async function refreshKbDocs() {
  if (!kbAgent.value) {
    return
  }
  kbDocs.value = (await agentApi.listKnowledge(kbAgent.value.id)) || []
  syncKbPolling()
}

async function uploadDoc() {
  const file = fileInputRef.value?.files?.[0]
  if (!file) {
    ElMessage.warning('请先选择要上传的文档文件')
    return
  }
  uploadingKb.value = true
  try {
    await agentApi.uploadKnowledge(kbAgent.value.id, file)
    fileInputRef.value.value = ''
    ElMessage.success('文档已提交后台切片与向量化处理')
    await refreshKbDocs()
  } finally {
    uploadingKb.value = false
  }
}

async function previewChunks(docId) {
  previewChunkList.value = (await agentApi.listChunks(docId)) || []
}

async function removeDoc(docId) {
  await agentApi.deleteKnowledge(docId)
  previewChunkList.value = []
  ElMessage.success('知识文档已删除')
  await refreshKbDocs()
}

onMounted(loadMyAgents)
onBeforeUnmount(stopKbPolling)
</script>
