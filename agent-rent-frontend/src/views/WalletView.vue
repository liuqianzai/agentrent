<template>
  <div class="space-y-6">
    <div class="flex flex-wrap items-center justify-between gap-4">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">积分钱包与收支明细</h1>
        <p class="text-sm text-slate-500 mt-1">统一管理可用积分、定制担保冻结金额与创作者分账收益</p>
      </div>
      <el-button type="primary" @click="rechargeVisible = true">积分充值</el-button>
    </div>

    <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4" v-loading="loading">
      <div class="saas-card p-5">
        <div class="text-xs text-slate-500">当前可用积分</div>
        <div class="text-2xl font-bold text-indigo-600 mt-1">{{ wallet.balance ?? '0.00' }}</div>
      </div>
      <div class="saas-card p-5">
        <div class="text-xs text-slate-500">定制担保冻结</div>
        <div class="text-2xl font-bold text-amber-600 mt-1">{{ wallet.frozenBalance ?? '0.00' }}</div>
      </div>
      <div class="saas-card p-5">
        <div class="text-xs text-slate-500">累计充值积分</div>
        <div class="text-2xl font-bold text-slate-900 mt-1">{{ wallet.totalRecharged ?? '0.00' }}</div>
      </div>
      <div class="saas-card p-5">
        <div class="text-xs text-slate-500">累计创作者分账收益</div>
        <div class="text-2xl font-bold text-emerald-600 mt-1">{{ wallet.totalEarned ?? '0.00' }}</div>
      </div>
    </div>

    <div class="saas-card overflow-hidden">
      <div class="px-5 py-4 border-b border-slate-100 font-semibold text-slate-900">交易流水记录</div>
      <el-table :data="transactions" empty-text="暂无积分流水">
        <el-table-column label="业务类型" width="140">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ bizLabel(row.bizType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="变动金额" width="130">
          <template #default="{ row }">
            <span :class="Number(row.amount) >= 0 ? 'text-emerald-600 font-semibold' : 'text-rose-600 font-semibold'">
              {{ Number(row.amount) >= 0 ? `+${row.amount}` : row.amount }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="balanceAfter" label="变动后余额" width="130" />
        <el-table-column prop="remark" label="摘要说明" min-width="240" />
        <el-table-column label="时间" width="170">
          <template #default="{ row }">
            <span class="text-xs text-slate-500">{{ formatTime(row.createdAt) }}</span>
          </template>
        </el-table-column>
      </el-table>

      <div class="p-4 flex justify-end" v-if="total > pageSize">
        <el-pagination
          background
          layout="prev, pager, next"
          :total="total"
          :page-size="pageSize"
          :current-page="pageNum"
          @current-change="loadTransactions"
        />
      </div>
    </div>

    <el-dialog v-model="rechargeVisible" title="平台积分模拟充值" width="420px">
      <div class="space-y-4">
        <div class="text-xs text-slate-500">MVP 演示环境支持直接模拟充值积分用于租赁与担保定制</div>
        <div class="flex flex-wrap gap-2">
          <el-button v-for="amt in [100, 500, 1000, 5000]" :key="amt" size="small" plain @click="rechargeAmount = amt">
            {{ amt }} 积分
          </el-button>
        </div>
        <el-input-number v-model="rechargeAmount" :min="1" :step="100" class="!w-full" />
      </div>
      <template #footer>
        <el-button @click="rechargeVisible = false">取消</el-button>
        <el-button type="primary" :loading="recharging" @click="doRecharge">确认充值</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { tradeApi } from '@/api/tradeApi'
import { useAuthStore } from '@/stores/authStore'

const authStore = useAuthStore()
const loading = ref(false)
const wallet = ref({})
const transactions = ref([])
const pageNum = ref(1)
const pageSize = 15
const total = ref(0)

const rechargeVisible = ref(false)
const rechargeAmount = ref(500)
const recharging = ref(false)

function bizLabel(type) {
  const map = {
    WELCOME_BONUS: '注册赠礼',
    RECHARGE: '积分充值',
    CALL_PAY: '按次消费',
    CALL_INCOME: '调用分账收入',
    CALL_REFUND: '调用失败退费',
    CALL_INCOME_REVERSAL: '调用失败冲正',
    RENTAL_PAY: '套餐租用支出',
    RENTAL_INCOME: '套餐分账收入',
    CUSTOM_FREEZE: '定制资金冻结',
    CUSTOM_INCOME: '定制验收收入',
    CUSTOM_REFUND: '定制退款退回'
  }
  return map[type] || type
}

function formatTime(val) {
  return val ? String(val).replace('T', ' ').slice(0, 19) : '--'
}

async function loadAll() {
  loading.value = true
  try {
    wallet.value = (await tradeApi.getWallet()) || {}
    await loadTransactions(1)
  } finally {
    loading.value = false
  }
}

async function loadTransactions(page = 1) {
  pageNum.value = page
  const res = await tradeApi.listTransactions({ pageNum: page, pageSize })
  transactions.value = res.records || []
  total.value = res.total || 0
}

async function doRecharge() {
  recharging.value = true
  try {
    await tradeApi.recharge(rechargeAmount.value)
    rechargeVisible.value = false
    ElMessage.success(`已成功充值 ${rechargeAmount.value} 积分`)
    await Promise.all([loadAll(), authStore.fetchMe()])
  } finally {
    recharging.value = false
  }
}

onMounted(loadAll)
</script>
