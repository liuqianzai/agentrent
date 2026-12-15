<template>
  <div class="space-y-6">
    <section class="saas-card p-6 sm:p-8 bg-gradient-to-r from-indigo-600 via-indigo-600 to-slate-900 text-white border-0">
      <div class="max-w-3xl">
        <div class="inline-flex items-center px-2.5 py-1 rounded-full bg-white/15 text-xs font-medium mb-3">
          黑盒运行保护 · 知识库混合检索 · 担保定制
        </div>
        <h1 class="text-2xl sm:text-3xl font-bold tracking-tight mb-2">
          开箱即用的智能体集市，也可以找开发者量身定制
        </h1>
        <p class="text-sm sm:text-base text-indigo-100 leading-relaxed mb-5">
          每位用户既是创作者也是需求方：上架你的专属智能体按次或订阅变现，或发布业务需求由认证开发者托管交付。
        </p>
        <div class="flex flex-wrap gap-3">
          <el-button type="primary" color="#ffffff" class="!text-indigo-700 font-semibold" @click="router.push('/studio')">
            上架我的智能体
          </el-button>
          <el-button plain class="!bg-white/10 !text-white !border-white/30" @click="router.push('/demands')">
            发布定制需求
          </el-button>
        </div>
      </div>
    </section>

    <section class="saas-card p-4">
      <div class="grid grid-cols-1 md:grid-cols-12 gap-3 items-center">
        <div class="md:col-span-4">
          <el-input
            v-model="queryParams.keyword"
            placeholder="搜索智能体名称、标签或场景描述"
            clearable
            @keyup.enter="loadMarket(1)"
          />
        </div>
        <div class="md:col-span-3">
          <el-select v-model="queryParams.category" placeholder="全部分类" clearable class="w-full" @change="loadMarket(1)">
            <el-option v-for="cat in categories" :key="cat" :label="cat" :value="cat" />
          </el-select>
        </div>
        <div class="md:col-span-2">
          <el-select v-model="queryParams.runtimeType" placeholder="运行模式" clearable class="w-full" @change="loadMarket(1)">
            <el-option label="平台托管型" value="HOSTED" />
            <el-option label="外部接口代理" value="EXTERNAL_API" />
          </el-select>
        </div>
        <div class="md:col-span-3 flex items-center justify-end gap-2">
          <el-select v-model="queryParams.sortBy" class="w-32" @change="loadMarket(1)">
            <el-option label="综合热度" value="hot" />
            <el-option label="最新发布" value="newest" />
            <el-option label="评分最高" value="rating" />
          </el-select>
          <el-button type="primary" @click="loadMarket(1)">搜索</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </div>
      </div>
    </section>

    <section v-loading="loading">
      <div v-if="agents.length === 0 && !loading" class="saas-card p-12 text-center text-slate-500">
        暂未找到符合条件的智能体，试试调整筛选条件或发布一条定制需求。
      </div>

      <div v-else class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
        <article
          v-for="item in agents"
          :key="item.id"
          class="saas-card saas-card-hover p-5 flex flex-col justify-between cursor-pointer"
          @click="router.push(`/agents/${item.id}`)"
        >
          <div>
            <div class="flex items-start justify-between gap-2 mb-3">
              <div class="flex items-center gap-2 flex-wrap">
                <el-tag size="small" effect="light">{{ item.category }}</el-tag>
                <el-tag size="small" :type="item.runtimeType === 'HOSTED' ? 'success' : 'warning'" effect="plain">
                  {{ item.runtimeType === 'HOSTED' ? '托管RAG' : '外部网关' }}
                </el-tag>
              </div>
              <span class="text-xs font-medium text-amber-600">评分 {{ item.ratingAvg ?? '5.00' }}</span>
            </div>

            <h3 class="text-base font-semibold text-slate-900 mb-1.5 line-clamp-1">{{ item.name }}</h3>
            <p class="text-sm text-slate-600 line-clamp-2 min-h-[2.5rem] mb-3">{{ item.summary }}</p>

            <div class="flex flex-wrap gap-1.5 mb-4">
              <span
                v-for="tag in splitTags(item.tags)"
                :key="tag"
                class="text-xs px-2 py-0.5 rounded bg-slate-100 text-slate-600"
              >
                {{ tag }}
              </span>
            </div>
          </div>

          <div class="pt-3 border-t border-slate-100 flex items-center justify-between text-xs">
            <div class="text-slate-500">
              <span>{{ item.sellerNickname || '认证作者' }}</span>
              <span class="mx-1.5">·</span>
              <span>调用 {{ item.callCount ?? 0 }}</span>
            </div>
            <div class="font-semibold text-indigo-600">
              {{ item.pricePerCall }} 积分/次
            </div>
          </div>
        </article>
      </div>

      <div class="mt-6 flex justify-center" v-if="total > queryParams.pageSize">
        <el-pagination
          background
          layout="prev, pager, next"
          :total="total"
          :page-size="queryParams.pageSize"
          :current-page="queryParams.pageNum"
          @current-change="loadMarket"
        />
      </div>
    </section>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { agentApi } from '@/api/agentApi'

const router = useRouter()
const categories = ['客服运营', '法务合规', '编程研发', '商业分析', '营销文案', '办公提效']

const loading = ref(false)
const agents = ref([])
const total = ref(0)

const queryParams = reactive({
  keyword: '',
  category: '',
  runtimeType: '',
  sortBy: 'hot',
  pageNum: 1,
  pageSize: 12
})

function splitTags(tagsStr) {
  if (!tagsStr) {
    return []
  }
  return tagsStr.split(',').map((t) => t.trim()).filter(Boolean).slice(0, 3)
}

async function loadMarket(page = 1) {
  queryParams.pageNum = page
  loading.value = true
  try {
    const res = await agentApi.listMarket({
      keyword: queryParams.keyword || undefined,
      category: queryParams.category || undefined,
      runtimeType: queryParams.runtimeType || undefined,
      sortBy: queryParams.sortBy,
      pageNum: queryParams.pageNum,
      pageSize: queryParams.pageSize
    })
    agents.value = res.records || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function resetFilters() {
  queryParams.keyword = ''
  queryParams.category = ''
  queryParams.runtimeType = ''
  queryParams.sortBy = 'hot'
  loadMarket(1)
}

onMounted(() => loadMarket(1))
</script>
