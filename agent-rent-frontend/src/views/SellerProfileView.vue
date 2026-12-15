<template>
  <div v-loading="loading" class="space-y-6">
    <div class="flex items-center justify-between">
      <el-button @click="router.push('/')">返回集市</el-button>
    </div>

    <section v-if="profile" class="saas-card p-6 sm:p-8">
      <div class="flex flex-col md:flex-row md:items-center justify-between gap-6">
        <div class="flex items-start gap-4">
          <div class="w-16 h-16 rounded-2xl bg-indigo-600 text-white text-2xl font-bold flex items-center justify-center shrink-0">
            {{ (profile.nickname || 'S').slice(0, 1) }}
          </div>
          <div>
            <h1 class="text-2xl font-bold text-slate-900">{{ profile.nickname }}</h1>
            <p class="text-sm text-slate-600 mt-1 max-w-2xl">{{ profile.bio || '暂无开发者简介' }}</p>
            <div class="flex flex-wrap gap-1.5 mt-3" v-if="profile.skills">
              <el-tag v-for="s in profile.skills.split(',')" :key="s" size="small" effect="plain">
                {{ s.trim() }}
              </el-tag>
            </div>
          </div>
        </div>

        <div class="flex flex-col sm:flex-row items-stretch sm:items-center gap-4">
          <div class="grid grid-cols-3 gap-4 px-5 py-3 rounded-xl bg-slate-50 border border-slate-100 text-center">
            <div>
              <div class="text-lg font-bold text-slate-900">{{ profile.publishedAgentCount ?? 0 }}</div>
              <div class="text-xs text-slate-500">上架智能体</div>
            </div>
            <div>
              <div class="text-lg font-bold text-slate-900">{{ profile.completedCustomOrderCount ?? 0 }}</div>
              <div class="text-xs text-slate-500">完成定制单</div>
            </div>
            <div>
              <div class="text-lg font-bold text-amber-600">{{ profile.avgRating ?? '5.00' }}</div>
              <div class="text-xs text-slate-500">综合评分</div>
            </div>
          </div>

          <el-button
            v-if="authStore.user?.id !== profile.userId"
            type="primary"
            size="large"
            @click="openHireDialog"
          >
            发起定向委托
          </el-button>
        </div>
      </div>
    </section>

    <section v-if="profile" class="space-y-4">
      <h2 class="text-lg font-semibold text-slate-900">开发者公开发布的智能体</h2>
      <div v-if="!profile.publishedAgents || profile.publishedAgents.length === 0" class="saas-card p-10 text-center text-slate-400">
        该开发者暂未公开发布标品智能体，你可以直接发起定制委托。
      </div>
      <div v-else class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
        <article
          v-for="item in profile.publishedAgents"
          :key="item.id"
          class="saas-card saas-card-hover p-5 cursor-pointer flex flex-col justify-between"
          @click="router.push(`/agents/${item.id}`)"
        >
          <div>
            <div class="flex items-center justify-between mb-2">
              <el-tag size="small">{{ item.category }}</el-tag>
              <span class="text-xs text-amber-600">评分 {{ item.ratingAvg }}</span>
            </div>
            <h3 class="text-base font-semibold text-slate-900 mb-1.5">{{ item.name }}</h3>
            <p class="text-sm text-slate-600 line-clamp-2 mb-4">{{ item.summary }}</p>
          </div>
          <div class="pt-3 border-t border-slate-100 flex items-center justify-between text-xs">
            <span class="text-slate-500">累计调用 {{ item.callCount ?? 0 }} 次</span>
            <span class="font-semibold text-indigo-600">{{ item.pricePerCall }} 积分/次</span>
          </div>
        </article>
      </div>
    </section>

    <el-dialog v-model="hireDialogVisible" title="向开发者发起定向定制委托" width="520px">
      <el-form :model="hireForm" label-position="top">
        <el-form-item label="定制项目标题">
          <el-input v-model="hireForm.title" placeholder="例如：企业内部制度问答智能体定制" />
        </el-form-item>
        <el-form-item label="详细需求与验收标准">
          <el-input
            v-model="hireForm.requirement"
            type="textarea"
            :rows="4"
            placeholder="请描述业务背景、知识库来源、输出格式及验收期望"
          />
        </el-form-item>
        <div class="grid grid-cols-2 gap-4">
          <el-form-item label="托管预算（积分）">
            <el-input-number v-model="hireForm.escrowAmount" :min="10" :step="50" class="!w-full" />
          </el-form-item>
          <el-form-item label="期望交付天数">
            <el-input-number v-model="hireForm.deliveryDays" :min="1" :max="90" class="!w-full" />
          </el-form-item>
        </div>
        <el-form-item>
          <el-checkbox v-model="hireForm.transferOwnership">
            验收通过后将定制智能体归属权永久移交给我
          </el-checkbox>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="hireDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submittingHire" @click="submitHire">确认提交委托</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { tradeApi } from '@/api/tradeApi'
import { useAuthStore } from '@/stores/authStore'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const loading = ref(false)
const profile = ref(null)
const hireDialogVisible = ref(false)
const submittingHire = ref(false)

const hireForm = reactive({
  title: '',
  requirement: '',
  escrowAmount: 300,
  deliveryDays: 5,
  transferOwnership: true
})

async function loadProfile() {
  loading.value = true
  try {
    profile.value = await tradeApi.getSellerProfile(route.params.userId)
  } finally {
    loading.value = false
  }
}

function openHireDialog() {
  if (!authStore.isLoggedIn) {
    router.push({ path: '/auth', query: { redirect: route.fullPath } })
    return
  }
  hireDialogVisible.value = true
}

async function submitHire() {
  if (!hireForm.title.trim() || !hireForm.requirement.trim()) {
    ElMessage.warning('请填写定制标题和需求说明')
    return
  }
  submittingHire.value = true
  try {
    await tradeApi.createDirectOrder({
      sellerId: profile.value.userId,
      title: hireForm.title,
      requirement: hireForm.requirement,
      escrowAmount: hireForm.escrowAmount,
      deliveryDays: hireForm.deliveryDays,
      transferOwnership: hireForm.transferOwnership
    })
    hireDialogVisible.value = false
    ElMessage.success('定向委托已发起，资金已托管，等待开发者接单')
    await authStore.fetchMe()
    router.push('/custom-orders')
  } finally {
    submittingHire.value = false
  }
}

onMounted(loadProfile)
</script>
