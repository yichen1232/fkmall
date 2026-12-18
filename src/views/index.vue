<template>
  <div class="app-container dashboard">
    <!--
      首页看板。
      角色不靠前端"藏数据"：/order/order/dashboard 的视角由网关注入的 X-Merchant-Id 决定，
      管理员返回里根本没有成本/利润/抽成字段，商家才有。前端只照字段渲染。
    -->
    <el-card shadow="never" class="welcome">
      <div class="welcome__left">
        <h2 class="welcome__title">{{ greeting }}，{{ nickname }}</h2>
        <p class="welcome__sub">
          <el-tag :type="isAdmin ? 'warning' : 'success'" size="small">{{ isAdmin ? '管理员' : '商家' }}</el-tag>
          <span v-if="isAdmin">平台整体经营数据：订单、销售额与用户/商家规模（成本、利润、抽成属于商家经营细节，管理员视角不展示）</span>
          <span v-else>本店经营数据，平台按利润的 {{ commissionRate }}% 抽成</span>
        </p>
      </div>
      <div class="welcome__right">
        <el-radio-group v-model="range" size="small" @change="load">
          <el-radio-button v-for="item in rangeOptions" :key="item.value" :label="item.value">
            {{ item.label }}
          </el-radio-button>
        </el-radio-group>
        <el-button size="small" :loading="loading" @click="load">刷新</el-button>
      </div>
    </el-card>

    <el-row :gutter="12" v-loading="loading">
      <el-col :span="6" v-for="card in cards" :key="card.key">
        <el-card shadow="hover" class="metric">
          <div class="metric__label">{{ card.label }}</div>
          <div class="metric__value" :class="card.tone">{{ card.value }}</div>
          <div class="metric__tip">{{ card.tip }}</div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 用户 / 商家统计只有管理员看：商家视角的用户数、商家数属于平台信息 -->
    <el-card v-if="isAdmin" shadow="never" class="chart" v-loading="statLoading">
      <template #header>
        <div class="chart__head">
          <span>用户 / 商家数量统计</span>
          <span class="chart__sub">
            {{ statData.rangeLabel || '' }}新增（{{ statData.granularity === 'month' ? '按月' : '按天' }}）
          </span>
        </div>
      </template>
      <div ref="statChartRef" class="chart__body"></div>
      <p class="chart__empty" v-if="!statLabels.length">当前区间没有新增数据</p>
    </el-card>

    <!-- 热门商品 Top10：管理员全平台，商家只看自己店铺 -->
    <el-card shadow="never" class="hot" v-loading="loading">
      <template #header>
        <div class="chart__head">
          <span>热门商品 Top10</span>
          <span class="chart__sub">{{ isAdmin ? '全平台' : '本店' }} · {{ data.rangeLabel || '' }}按销量排序</span>
        </div>
      </template>
      <el-table v-if="topProducts.length" :data="topProducts" size="small" stripe>
        <el-table-column label="#" prop="rank" width="56" align="center" />
        <el-table-column label="商品" min-width="320">
          <template #default="{ row }">
            <div class="hot__cell">
              <el-image v-if="row.pic" :src="row.pic" fit="cover" class="hot__img" />
              <span class="hot__name">{{ row.skuName || '未知商品' }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="销量" prop="quantity" width="90" align="right" />
        <el-table-column label="销售额" width="130" align="right">
          <template #default="{ row }">{{ money(row.amount) }}</template>
        </el-table-column>
      </el-table>
      <p v-else class="chart__empty">该区间还没有销售数据</p>
    </el-card>

    <el-card shadow="never" class="note" v-if="!isAdmin">
      <template #header>
        <span>结算说明</span>
      </template>
      <p class="note__line">
        销售额 = 该时段内本店商品的实际支付金额；成本 = 下单时的商品成本快照（数量 × 成本价）；
        利润 = 销售额 − 成本；平台抽成 = 利润 × {{ commissionRate }}%；实际到手 = 利润 − 抽成。
      </p>
      <p class="note__line note__line--muted">
        成本为 0 的商品会让利润虚高，记得在商品管理里维护成本价。
      </p>
    </el-card>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import request from '@/utils/request'
import useUserStore from '@/store/modules/user'

const userStore = useUserStore()

const rangeOptions = [
  { value: 'today', label: '今天' },
  { value: '7d', label: '近七天' },
  { value: 'month', label: '这个月' },
  { value: 'lastMonth', label: '上个月' },
  { value: 'year', label: '今年' },
  { value: 'lastYear', label: '去年' }
]

const range = ref('today')
const loading = ref(false)
const data = ref({})

/** 用户/商家统计（只有管理员会去请求） */
const statLoading = ref(false)
const statData = ref({})
const statChartRef = ref(null)
const statLabels = computed(() => statData.value.labels || [])
// echarts 实例不放进 ref：进 Vue 响应式会拖性能（和 member/statistics.vue 一样的处理）
let statChart = null

/** 若依 getInfo 返回的 roles 是 role_key 列表，管理员就是 'admin' */
const isAdmin = computed(() => (userStore.roles || []).includes('admin'))
/** 热门商品 Top10（后端已经按视角过滤：管理员全平台，商家只有本店） */
const topProducts = computed(() => (data.value && data.value.topProducts) || [])
const nickname = computed(() => userStore.nickName || userStore.name || '用户')
const commissionRate = computed(() => (data.value.commissionRate === undefined ? 10 : data.value.commissionRate))

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '凌晨好'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const cards = computed(() => {
  const d = data.value || {}
  const base = [
    { key: 'orderCount', label: '用户订单数', value: int(d.orderCount), tone: 'primary', tip: `${d.rangeLabel || ''}成交订单` },
    { key: 'salesAmount', label: '销售额', value: money(d.salesAmount), tone: 'danger', tip: '实际支付金额合计' }
  ]
  // 商家才有这些字段；管理员后端根本不返回，所以取不到就不渲染
  if (!isAdmin.value && d.costAmount !== undefined) {
    base.push(
      { key: 'costAmount', label: '成本', value: money(d.costAmount), tone: 'info', tip: '数量 × 成本价快照' },
      { key: 'profit', label: '利润', value: money(d.profit), tone: 'success', tip: '销售额 − 成本' },
      {
        key: 'commission',
        label: `平台抽成（${commissionRate.value}%）`,
        value: money(d.commission),
        tone: 'warning',
        tip: '利润 × 抽成比例'
      },
      { key: 'netProfit', label: '实际到手', value: money(d.netProfit), tone: 'success', tip: '利润 − 抽成' }
    )
  }
  // 管理员多两块：平台侧的用户数、商家数（走 /mall/stat/overview，商家看不到这个接口）
  if (isAdmin.value) {
    const s = statData.value || {}
    base.push(
      { key: 'memberTotal', label: '用户数量', value: int(s.memberTotal), tone: 'success', tip: `本区间新增 ${int(s.newMemberCount)}` },
      { key: 'merchantTotal', label: '商家数量', value: int(s.merchantTotal), tone: 'warning', tip: `本区间新增 ${int(s.newMerchantCount)}` }
    )
  }
  return base
})

async function load() {
  loading.value = true
  try {
    const res = await request({
      url: '/order/order/dashboard',
      method: 'get',
      params: { range: range.value }
    })
    data.value = (res && res.data) || {}
  } catch (e) {
    data.value = {}
  } finally {
    loading.value = false
  }

  // 用户/商家统计只有管理员有权限，商家账号调这个接口会 403，所以直接不请求
  if (isAdmin.value) {
    await loadStat()
  }
}

/** 平台统计：用户数量、商家数量 + 区间新增趋势 */
async function loadStat() {
  statLoading.value = true
  try {
    const res = await request({
      url: '/mall/stat/overview',
      method: 'get',
      params: { range: range.value }
    })
    statData.value = (res && res.data) || {}
  } catch (e) {
    statData.value = {}
  } finally {
    statLoading.value = false
  }
  // 卡片是 v-if 渲染的，等 DOM 出来再 init，否则容器 ref 还是 null
  await nextTick()
  renderStatChart()
}

function renderStatChart() {
  if (!statChartRef.value) {
    return
  }
  if (!statChart) {
    statChart = echarts.init(statChartRef.value)
    window.addEventListener('resize', resizeStatChart)
  }
  const d = statData.value || {}
  statChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['新增用户', '新增商家'], top: 0, right: 10 },
    grid: { left: 48, right: 24, top: 36, bottom: 28 },
    xAxis: { type: 'category', data: d.labels || [], axisLabel: { color: '#909399' } },
    // minInterval: 1 —— 人数都是整数，别让坐标轴出现 0.5 这种刻度
    yAxis: { type: 'value', minInterval: 1, axisLabel: { color: '#909399' } },
    series: [
      { name: '新增用户', type: 'bar', barMaxWidth: 36, itemStyle: { color: '#409eff' }, data: d.memberSeries || [] },
      { name: '新增商家', type: 'bar', barMaxWidth: 36, itemStyle: { color: '#e6a23c' }, data: d.merchantSeries || [] }
    ]
  })
  statChart.resize()
}

function resizeStatChart() {
  if (statChart) {
    statChart.resize()
  }
}

onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeStatChart)
  if (statChart) {
    statChart.dispose()
    statChart = null
  }
})

function int(value) {
  return value === null || value === undefined ? 0 : Number(value)
}

/** 金额千分位 + 两位小数 */
function money(value) {
  if (value === null || value === undefined) {
    return '¥0.00'
  }
  return '¥' + Number(value).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

onMounted(() => {
  load()
})
</script>

<style scoped>
.dashboard {
  padding-top: 8px;
}

.welcome {
  margin-bottom: 12px;
}

.welcome :deep(.el-card__body) {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.welcome__title {
  margin: 0;
  font-size: 20px;
  color: #303133;
}

.welcome__sub {
  margin: 6px 0 0;
  font-size: 13px;
  color: #909399;
}

.welcome__sub .el-tag {
  margin-right: 8px;
}

.welcome__right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.metric {
  margin-bottom: 12px;
}

.metric__label {
  font-size: 13px;
  color: #909399;
}

.metric__value {
  margin-top: 6px;
  font-size: 24px;
  font-weight: 600;
  line-height: 1.2;
}

.metric__value.primary {
  color: #409eff;
}

.metric__value.danger {
  color: #e1251b;
}

.metric__value.success {
  color: #67c23a;
}

.metric__value.warning {
  color: #e6a23c;
}

.metric__value.info {
  color: #606266;
}

.metric__tip {
  margin-top: 4px;
  font-size: 12px;
  color: #c0c4cc;
}

.note {
  margin-top: 4px;
}

/* 用户/商家统计柱状图 */
.chart {
  margin-bottom: 12px;
}

.chart__head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
}

.chart__sub {
  font-size: 12px;
  color: #909399;
}

/* echarts 需要容器有明确高度，否则高度为 0 什么都不画 */
.chart__body {
  width: 100%;
  height: 320px;
}

.chart__empty {
  margin: 0 0 8px;
  font-size: 13px;
  color: #909399;
  text-align: center;
}

/* 热门商品 Top10 */
.hot {
  margin-bottom: 12px;
}

.hot__cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.hot__img {
  width: 36px;
  height: 36px;
  border-radius: 4px;
  flex: 0 0 auto;
}

.hot__name {
  font-size: 13px;
  color: #303133;
  line-height: 18px;
}

.note__line {
  margin: 0 0 6px;
  font-size: 13px;
  line-height: 22px;
  color: #606266;
}

.note__line--muted {
  color: #909399;
}
</style>