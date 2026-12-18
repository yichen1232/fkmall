<template>
  <div class="mod-config">
    <!--
      统计信息页：数字全部来自后端聚合接口，前端只负责画。
        GET /member/statistics/overview     概览卡片
        GET /member/statistics/trend        会员数趋势（fk_ums）
        GET /order/order/trend              订单数趋势（fk_oms，由订单服务提供）
      订单和会员在不同库，所以是两次独立请求。图表用项目里已经装好的 echarts 5.4.3。
    -->
    <div class="toolbar">
      <el-radio-group v-model="days" size="small" @change="loadTrend">
        <el-radio-button :label="7">近 7 天</el-radio-button>
        <el-radio-button :label="14">近 14 天</el-radio-button>
        <el-radio-button :label="30">近 30 天</el-radio-button>
      </el-radio-group>
      <el-button size="small" :loading="loading" @click="loadAll">刷新</el-button>
    </div>

    <el-row :gutter="12" v-loading="loading">
      <el-col :span="6" v-for="card in cards" :key="card.key">
        <el-card shadow="hover" class="stat-card">
          <div class="stat-card__label">{{ card.label }}</div>
          <div class="stat-card__value" :class="card.tone">{{ card.value }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="12">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div class="chart-card__header">
              <span>近 {{ days }} 天订单数</span>
              <span class="chart-card__sum">合计 {{ orderSum }} 单</span>
            </div>
          </template>
          <div ref="orderChartRef" class="chart"></div>
        </el-card>
      </el-col>

      <el-col :span="12">
        <el-card shadow="never">
          <template #header>
            <div class="chart-card__header">
              <span>近 {{ days }} 天新增会员</span>
              <span class="chart-card__sum">合计 {{ memberSum }} 人</span>
            </div>
          </template>
          <div ref="memberChartRef" class="chart"></div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script>
import * as echarts from 'echarts'
import request from '@/utils/request'

export default {
  name: 'MemberStatistics',
  data() {
    return {
      loading: false,
      days: 7,
      overview: {},
      // 订单数（订单服务）、会员数（会员服务），两个库分开查
      orderTrend: [],
      memberTrend: []
    }
  },
  computed: {
    cards() {
      const o = this.overview || {}
      return [
        { key: 'totalMembers', label: '会员总数', value: this.num(o.totalMembers), tone: 'primary' },
        { key: 'newMembers7d', label: '近 7 天新增', value: this.num(o.newMembers7d), tone: 'success' },
        { key: 'totalOrders', label: '订单总数', value: this.num(o.totalOrders), tone: 'primary' },
        { key: 'totalConsume', label: '消费总额', value: this.money(o.totalConsume), tone: 'danger' },
        { key: 'avgOrderAmount', label: '客单价', value: this.money(o.avgOrderAmount), tone: 'danger' },
        { key: 'totalCoupons', label: '领券张数', value: this.num(o.totalCoupons), tone: 'primary' },
        { key: 'totalComments', label: '评价数', value: this.num(o.totalComments), tone: 'primary' },
        { key: 'totalIntegration', label: '会员积分总额', value: this.num(o.totalIntegration), tone: 'warning' }
      ]
    },
    orderSum() {
      return this.orderTrend.reduce((sum, item) => sum + Number(item.count || 0), 0)
    },
    memberSum() {
      return this.memberTrend.reduce((sum, item) => sum + Number(item.count || 0), 0)
    }
  },
  mounted() {
    // 实例挂在 this 上而不是 data 里：data 会被 Vue 做成响应式，echarts 实例进去会掉性能
    this.orderChart = echarts.init(this.$refs.orderChartRef)
    this.memberChart = echarts.init(this.$refs.memberChartRef)
    this.handleResize = () => {
      this.orderChart && this.orderChart.resize()
      this.memberChart && this.memberChart.resize()
    }
    window.addEventListener('resize', this.handleResize)
    this.loadAll()
  },
  beforeUnmount() {
    window.removeEventListener('resize', this.handleResize)
    // 不 dispose 会泄漏 canvas 和定时器
    this.orderChart && this.orderChart.dispose()
    this.memberChart && this.memberChart.dispose()
    this.orderChart = null
    this.memberChart = null
  },
  methods: {
    loadAll() {
      this.loading = true
      Promise.all([this.loadOverview(), this.loadTrend()]).finally(() => {
        this.loading = false
      })
    },
    async loadOverview() {
      try {
        const res = await request({ url: '/member/statistics/overview', method: 'get' })
        // request 拦截器 resolve 的是整个 body，业务数据在 res.data
        this.overview = (res && res.data) || {}
      } catch (e) {
        this.overview = {}
      }
    },
    /** 两条趋势并行拉，任一失败不影响另一条 */
    async loadTrend() {
      const params = { days: this.days }
      const [orders, members] = await Promise.allSettled([
        request({ url: '/order/order/trend', method: 'get', params }),
        request({ url: '/member/statistics/trend', method: 'get', params })
      ])
      this.orderTrend = orders.status === 'fulfilled' && orders.value && orders.value.data ? orders.value.data : []
      this.memberTrend = members.status === 'fulfilled' && members.value && members.value.data ? members.value.data : []
      this.renderChart(this.orderChart, this.orderTrend, '#20b2aa', '单')
      this.renderChart(this.memberChart, this.memberTrend, '#409eff', '人')
    },
    /**
     * 画柱状图
     *
     * minInterval: 1 —— 会员/订单都是整数，不设的话 y 轴会出现 0.5 这种刻度
     * label.show   —— 数据少的时候柱子上直接标数字，比看坐标轴直观
     */
    renderChart(chart, list, color, unit) {
      if (!chart) {
        return
      }
      const dates = list.map(item => String(item.date || '').slice(5))
      const values = list.map(item => Number(item.count || 0))
      chart.setOption({
        grid: { left: 40, right: 16, top: 30, bottom: 28 },
        tooltip: {
          trigger: 'axis',
          axisPointer: { type: 'shadow' },
          formatter: params => `${params[0].axisValue}<br/>${params[0].value} ${unit}`
        },
        xAxis: {
          type: 'category',
          data: dates,
          axisTick: { alignWithLabel: true },
          axisLine: { lineStyle: { color: '#c0c4cc' } },
          axisLabel: { fontSize: 11, color: '#606266' }
        },
        yAxis: {
          type: 'value',
          minInterval: 1,
          axisLabel: { fontSize: 11, color: '#606266' },
          splitLine: { lineStyle: { type: 'dashed', color: '#ebeef5' } }
        },
        series: [{
          type: 'bar',
          data: values,
          barMaxWidth: 26,
          itemStyle: { color: color, borderRadius: [3, 3, 0, 0] },
          label: { show: true, position: 'top', fontSize: 11, color: '#606266' }
        }]
      }, true)
    },
    num(value) {
      return value === null || value === undefined ? 0 : Number(value)
    },
    money(value) {
      if (value === null || value === undefined) {
        return '¥0.00'
      }
      return '¥' + Number(value).toFixed(2)
    }
  }
}
</script>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  margin-bottom: 12px;
}

.stat-card {
  margin-bottom: 12px;
}

.stat-card__label {
  font-size: 13px;
  color: #909399;
}

.stat-card__value {
  margin-top: 6px;
  font-size: 24px;
  font-weight: 600;
  line-height: 1.2;
}

.stat-card__value.primary {
  color: #409eff;
}

.stat-card__value.success {
  color: #67c23a;
}

.stat-card__value.danger {
  color: #e1251b;
}

.stat-card__value.warning {
  color: #e6a23c;
}

.chart-card__header {
  display: flex;
  justify-content: space-between;
  font-size: 14px;
  color: #303133;
}

.chart-card__sum {
  color: #909399;
}

/* echarts 需要容器有明确高度，否则高度为 0 什么都不画 */
.chart {
  height: 260px;
}
</style>
