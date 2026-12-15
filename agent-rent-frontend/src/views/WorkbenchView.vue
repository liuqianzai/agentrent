<template>
  <div class="grid grid-cols-1 lg:grid-cols-12 gap-5 min-h-[75vh]">
    <aside class="lg:col-span-3 saas-card p-4 flex flex-col gap-4">
      <div class="flex items-center justify-between">
        <h2 class="text-base font-semibold text-slate-900">我的智能体与会话</h2>
        <el-button size="small" plain @click="openKeyDrawer">密钥管理</el-button>
      </div>

      <div>
        <div class="text-xs text-slate-500 mb-1.5">选择要对话的智能体</div>
        <el-select v-model="selectedAgentId" placeholder="请选择智能体" class="w-full" @change="handleAgentSwitch">
          <el-option
            v-for="item in agentOptions"
            :key="item.agentId"
            :label="item.label"
            :value="item.agentId"
          />
        </el-select>
      </div>

      <div class="flex items-center justify-between pt-2 border-t border-slate-100">
        <span class="text-xs font-medium text-slate-500">历史会话</span>
        <el-button size="small" type="primary" :disabled="!selectedAgentId" @click="createNewSession">
          新建会话
        </el-button>
      </div>

      <div class="flex-1 overflow-y-auto space-y-1.5 max-h-[50vh]">
        <div v-if="sessions.length === 0" class="text-xs text-slate-400 text-center py-6">
          暂无会话，点击上方按钮开始对话
        </div>
        <div
          v-for="s in sessions"
          :key="s.id"
          class="group p-2.5 rounded-lg border text-sm cursor-pointer flex items-center justify-between gap-2 transition"
          :class="activeSessionId === s.id ? 'bg-indigo-50 border-indigo-200 text-indigo-800' : 'bg-white border-slate-100 hover:bg-slate-50 text-slate-700'"
          @click="selectSession(s.id)"
        >
          <div class="truncate">
            <div class="font-medium truncate">{{ s.title }}</div>
            <div class="text-xs text-slate-400 mt-0.5">{{ s.isSandbox === 1 ? '沙盒验收模式' : '标准对话' }}</div>
          </div>
          <el-button link type="danger" size="small" @click.stop="removeSession(s.id)">删除</el-button>
        </div>
      </div>
    </aside>

    <section class="lg:col-span-9 saas-card flex flex-col overflow-hidden">
      <div class="px-6 py-4 border-b border-slate-100 flex items-center justify-between gap-4 bg-white">
        <div>
          <h1 class="text-base font-semibold text-slate-900">
            {{ currentAgentName || '请选择左侧智能体开始开箱即用' }}
          </h1>
          <div class="text-xs text-slate-500 mt-0.5" v-if="selectedAgentId">
            <span v-if="isSandboxMode" class="text-amber-600 font-medium">定制沙盒验收模式（测试免扣积分）</span>
            <span v-else>系统已开启黑盒隔离与自动计费保护</span>
          </div>
        </div>
        <div class="flex items-center gap-2" v-if="selectedAgentId">
          <el-button size="small" plain @click="router.push(`/agents/${selectedAgentId}`)">查看智能体详情</el-button>
        </div>
      </div>

      <div ref="messageBoxRef" class="flex-1 overflow-y-auto p-6 space-y-4 bg-slate-50/50 max-h-[56vh] min-h-[380px]">
        <div v-if="!activeSessionId" class="h-full flex items-center justify-center text-sm text-slate-400 py-16">
          请先选择左侧智能体并新建会话，或在集市详情页点击试用对话。
        </div>

        <div
          v-for="(msg, idx) in messages"
          :key="msg.id || idx"
          class="flex"
          :class="msg.role === 'user' ? 'justify-end' : 'justify-start'"
        >
          <div
            class="max-w-[82%] rounded-2xl px-4 py-3 text-sm leading-relaxed shadow-sm"
            :class="msg.role === 'user' ? 'bg-indigo-600 text-white whitespace-pre-wrap' : 'bg-white border border-slate-200 text-slate-800'"
          >
            <div v-if="msg.role === 'user'">{{ msg.content }}</div>
            <div
              v-else
              class="markdown-body"
              v-html="renderMarkdown(msg.content || (streaming && idx === messages.length - 1 ? '正在思考生成中...' : ''))"
              @click="handleMarkdownClick"
            />
            <div
              v-if="msg.role === 'assistant' && msg.content"
              class="mt-2 pt-1.5 border-t border-slate-100 text-[11px] text-slate-400 flex items-center justify-between gap-3"
            >
              <div class="flex items-center gap-3" v-if="msg.billingMode && msg.billingMode !== 'WELCOME'">
                <span>{{ billingLabel(msg.billingMode) }}</span>
                <span>消耗 {{ msg.costPoints ?? 0 }} 积分</span>
              </div>
              <span v-else>开场引导</span>
              <el-button link size="small" class="!text-xs !text-slate-500" @click="copyAnswer(msg.content)">
                复制回答
              </el-button>
            </div>
          </div>
        </div>
      </div>

      <div class="p-4 border-t border-slate-100 bg-white">
        <div class="flex gap-3 items-end">
          <el-input
            v-model="inputContent"
            type="textarea"
            :rows="2"
            placeholder="输入你的问题，按 Enter 发送，Shift+Enter 换行"
            :disabled="!activeSessionId || streaming"
            @keydown.enter.exact.prevent="sendMessage"
          />
          <el-button
            v-if="streaming"
            type="danger"
            size="large"
            plain
            @click="stopStreaming"
          >
            停止生成
          </el-button>
          <el-button
            v-else
            type="primary"
            size="large"
            :disabled="!activeSessionId"
            @click="sendMessage"
          >
            发送
          </el-button>
        </div>
      </div>
    </section>

    <el-drawer v-model="keyDrawerVisible" title="专属 API Key 管理与调用日志" size="640px">
      <el-tabs v-model="keyDrawerTab" @tab-change="handleKeyTabChange">
        <el-tab-pane label="密钥管理" name="keys">
          <div class="space-y-5">
            <div class="p-4 rounded-xl bg-slate-50 border border-slate-200 space-y-3">
              <div class="text-sm font-semibold text-slate-900">签发新密钥</div>
              <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <el-select v-model="newKeyForm.agentId" placeholder="选择已租用或拥有的智能体" class="w-full">
                  <el-option
                    v-for="item in rentedOptions"
                    :key="item.agentId"
                    :label="item.agentName"
                    :value="item.agentId"
                  />
                </el-select>
                <el-input v-model="newKeyForm.keyName" placeholder="密钥名称，如 ERP生产环境" />
              </div>
              <el-button type="primary" :loading="creatingKey" @click="createApiKey">生成密钥</el-button>
            </div>

            <div class="p-4 rounded-xl bg-slate-900 text-slate-100 text-xs overflow-x-auto">
              <div class="text-slate-400 mb-1.5">OpenAI 兼容调用示例（POST /v1/chat/completions，支持 stream: true）</div>
              <pre class="m-0 leading-relaxed">curl -X POST http://localhost:8080/v1/chat/completions \
  -H "Authorization: Bearer ar-你的专属密钥" \
  -H "Content-Type: application/json" \
  -d '{"messages":[{"role":"user","content":"你好"}]}'</pre>
            </div>

            <div class="space-y-2.5">
              <div class="text-sm font-semibold text-slate-900">已签发密钥列表</div>
              <div v-if="apiKeys.length === 0" class="text-xs text-slate-400 py-4 text-center">暂无 API Key</div>
              <div
                v-for="k in apiKeys"
                :key="k.id"
                class="p-3 rounded-xl border border-slate-200 flex items-center justify-between gap-3"
              >
                <div class="min-w-0">
                  <div class="flex items-center gap-2">
                    <span class="text-sm font-medium text-slate-900">{{ k.keyName }}</span>
                    <el-tag size="small" :type="k.status === 'ACTIVE' ? 'success' : 'info'">
                      {{ k.status === 'ACTIVE' ? '有效' : '已吊销' }}
                    </el-tag>
                  </div>
                  <div class="text-xs font-mono text-slate-600 truncate mt-1">{{ k.apiKey }}</div>
                  <div class="text-xs text-slate-400 mt-0.5">累计调用 {{ k.totalCalls ?? 0 }} 次</div>
                </div>
                <el-button
                  v-if="k.status === 'ACTIVE'"
                  type="danger"
                  size="small"
                  plain
                  @click="revokeKey(k.id)"
                >
                  吊销
                </el-button>
              </div>
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane label="调用日志" name="logs">
          <div class="space-y-4">
            <div class="flex items-center gap-2">
              <el-select v-model="logKeyFilter" placeholder="全部密钥" clearable class="flex-1" @change="loadApiCallLogs(1)">
                <el-option v-for="k in apiKeys" :key="k.id" :label="k.keyName" :value="k.id" />
              </el-select>
              <el-button size="small" plain @click="loadApiCallLogs(1)">刷新日志</el-button>
            </div>

            <div v-if="apiLogs.length === 0" class="text-xs text-slate-400 py-8 text-center">
              暂无开放网关调用记录
            </div>
            <div v-else class="space-y-2.5">
              <div
                v-for="log in apiLogs"
                :key="log.id"
                class="p-3 rounded-xl border border-slate-200 text-xs space-y-1"
              >
                <div class="flex items-center justify-between gap-2">
                  <div class="flex items-center gap-2">
                    <span class="font-semibold text-slate-800">{{ log.keyName || '--' }}</span>
                    <span class="text-slate-500">{{ log.agentName || '--' }}</span>
                  </div>
                  <el-tag size="small" :type="log.status === 'SUCCESS' ? 'success' : 'danger'">
                    {{ log.status === 'SUCCESS' ? '成功' : '失败' }}
                  </el-tag>
                </div>
                <div class="text-slate-500 flex flex-wrap items-center justify-between gap-2">
                  <span>{{ log.streamMode === 1 ? '流式 SSE' : '非流式 JSON' }} · {{ billingLabel(log.billingMode) }} · 消耗 {{ log.costPoints ?? 0 }} 积分</span>
                  <span>耗时 {{ log.latencyMs }}ms · {{ String(log.createdAt || '').replace('T', ' ').slice(0, 19) }}</span>
                </div>
                <div v-if="log.errorMessage" class="text-rose-600">{{ log.errorMessage }}</div>
              </div>
            </div>

            <div class="flex justify-center" v-if="apiLogTotal > 15">
              <el-pagination
                background
                layout="prev, pager, next"
                :total="apiLogTotal"
                :page-size="15"
                :current-page="apiLogPage"
                @current-change="loadApiCallLogs"
              />
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-drawer>
  </div>
</template>

<script setup>
import { ref, reactive, computed, nextTick, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { agentApi } from '@/api/agentApi'
import { runtimeApi } from '@/api/runtimeApi'
import { useAuthStore } from '@/stores/authStore'
import { renderMarkdown, handleMarkdownClick } from '@/utils/markdown'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const rentals = ref([])
const extraAgent = ref(null)
const selectedAgentId = ref(null)
const isSandboxMode = ref(false)
const sessions = ref([])
const activeSessionId = ref(null)
const messages = ref([])
const inputContent = ref('')
const streaming = ref(false)
const abortController = ref(null)
const messageBoxRef = ref(null)

const keyDrawerVisible = ref(false)
const keyDrawerTab = ref('keys')
const apiKeys = ref([])
const apiLogs = ref([])
const apiLogTotal = ref(0)
const apiLogPage = ref(1)
const logKeyFilter = ref(null)
const creatingKey = ref(false)
const newKeyForm = reactive({
  agentId: null,
  keyName: ''
})

const rentedOptions = computed(() => {
  const seen = new Set()
  return rentals.value.filter((r) => {
    if (seen.has(r.agentId)) {
      return false
    }
    seen.add(r.agentId)
    return true
  })
})

const agentOptions = computed(() => {
  const list = rentedOptions.value.map((r) => ({
    agentId: r.agentId,
    label: `${r.agentName}${r.isOwnedCustom ? '（定制拥有）' : ''}`
  }))
  if (extraAgent.value && !list.some((i) => i.agentId === extraAgent.value.id)) {
    list.unshift({
      agentId: extraAgent.value.id,
      label: `${extraAgent.value.name}（试用/沙盒）`
    })
  }
  return list
})

const currentAgentName = computed(() => {
  const found = agentOptions.value.find((i) => i.agentId === selectedAgentId.value)
  return found ? found.label : ''
})

function billingLabel(mode) {
  const map = {
    TRIAL: '免费试用',
    SUBSCRIPTION: '订阅套餐扣额',
    PAY_PER_CALL: '按次积分扣费',
    SANDBOX: '定制沙盒免费',
    OWNER_FREE: '拥有者免费'
  }
  return map[mode] || mode
}

function scrollBottom() {
  nextTick(() => {
    if (messageBoxRef.value) {
      messageBoxRef.value.scrollTop = messageBoxRef.value.scrollHeight
    }
  })
}

async function initWorkbench() {
  rentals.value = (await agentApi.listMyRentals()) || []
  const queryAgentId = route.query.agentId ? Number(route.query.agentId) : null
  isSandboxMode.value = route.query.sandbox === '1'

  if (queryAgentId) {
    try {
      extraAgent.value = await agentApi.getDetail(queryAgentId)
    } catch {
      // ignore if restricted
    }
    selectedAgentId.value = queryAgentId
    await loadAgentSessions(true)
  } else if (agentOptions.value.length > 0) {
    selectedAgentId.value = agentOptions.value[0].agentId
    await loadAgentSessions(false)
  }
}

async function handleAgentSwitch() {
  isSandboxMode.value = false
  await loadAgentSessions(true)
}

async function loadAgentSessions(autoCreateIfEmpty) {
  if (!selectedAgentId.value) {
    sessions.value = []
    activeSessionId.value = null
    messages.value = []
    return
  }
  sessions.value = (await runtimeApi.listSessions(selectedAgentId.value)) || []
  if (sessions.value.length > 0 && !isSandboxMode.value) {
    await selectSession(sessions.value[0].id)
  } else if (autoCreateIfEmpty) {
    await createNewSession()
  } else {
    activeSessionId.value = null
    messages.value = []
  }
}

async function createNewSession() {
  if (!selectedAgentId.value) {
    return
  }
  const session = await runtimeApi.createSession({
    agentId: selectedAgentId.value,
    title: isSandboxMode.value ? '定制沙盒验收会话' : `${currentAgentName.value || '新对话'}`,
    sandbox: isSandboxMode.value
  })
  sessions.value.unshift(session)
  await selectSession(session.id)
}

async function selectSession(sessionId) {
  activeSessionId.value = sessionId
  messages.value = (await runtimeApi.listMessages(sessionId)) || []
  scrollBottom()
}

async function removeSession(sessionId) {
  await runtimeApi.deleteSession(sessionId)
  sessions.value = sessions.value.filter((s) => s.id !== sessionId)
  if (activeSessionId.value === sessionId) {
    if (sessions.value.length > 0) {
      await selectSession(sessions.value[0].id)
    } else {
      activeSessionId.value = null
      messages.value = []
    }
  }
}

async function sendMessage() {
  const content = inputContent.value.trim()
  if (!content || !activeSessionId.value || streaming.value) {
    return
  }
  inputContent.value = ''
  messages.value.push({ role: 'user', content })
  const assistantMsg = reactive({ role: 'assistant', content: '', billingMode: '', costPoints: 0 })
  messages.value.push(assistantMsg)
  streaming.value = true
  abortController.value = new AbortController()
  scrollBottom()

  try {
    await runtimeApi.streamChatMessage({
      sessionId: activeSessionId.value,
      content,
      signal: abortController.value.signal,
      onChunk(token) {
        assistantMsg.content += token
        scrollBottom()
      },
      async onDone(meta) {
        assistantMsg.billingMode = meta.billingMode
        assistantMsg.costPoints = meta.costPoints
        await authStore.fetchMe()
      },
      onError(errMsg) {
        assistantMsg.content = `调用失败：${errMsg}`
        ElMessage.error(errMsg)
      }
    })
  } finally {
    streaming.value = false
    abortController.value = null
  }
}

function stopStreaming() {
  abortController.value?.abort()
}

async function copyAnswer(text) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制回答内容')
  } catch {
    ElMessage.warning('复制失败，请手动选中文本复制')
  }
}

async function openKeyDrawer() {
  keyDrawerVisible.value = true
  keyDrawerTab.value = 'keys'
  apiKeys.value = (await agentApi.listApiKeys()) || []
}

async function handleKeyTabChange(tabName) {
  if (tabName === 'logs') {
    await loadApiCallLogs(1)
  }
}

async function loadApiCallLogs(page = 1) {
  apiLogPage.value = page
  const res = await agentApi.listApiCallLogs({
    apiKeyId: logKeyFilter.value || undefined,
    pageNum: page,
    pageSize: 15
  })
  apiLogs.value = res?.records || []
  apiLogTotal.value = res?.total || 0
}

async function createApiKey() {
  if (!newKeyForm.agentId || !newKeyForm.keyName.trim()) {
    ElMessage.warning('请选择智能体并填写密钥名称')
    return
  }
  creatingKey.value = true
  try {
    await agentApi.createApiKey({ agentId: newKeyForm.agentId, keyName: newKeyForm.keyName })
    newKeyForm.keyName = ''
    ElMessage.success('API Key 已生成')
    apiKeys.value = (await agentApi.listApiKeys()) || []
  } finally {
    creatingKey.value = false
  }
}

async function revokeKey(id) {
  await agentApi.revokeApiKey(id)
  ElMessage.success('密钥已吊销')
  apiKeys.value = (await agentApi.listApiKeys()) || []
}

onMounted(initWorkbench)
</script>
