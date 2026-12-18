<template>
  <div class="mod-config">
    <!--
      这个页面对应菜单「会员管理 → 积分变化」，路由 member/growth（name 必须保持 MemberGrowth，
      否则标签页 keep-alive 失效）。积分和成长值是两个账本，放同一个页面的两个 tab 里：
        积分：ums_integration_change_history，用于抵扣
        成长值：ums_growth_change_history，用于升级（门槛看「会员等级」）
    -->
    <el-tabs v-model="activeTab" @tab-change="onTabChange">
      <el-tab-pane :label="tabConfig.integration.label" name="integration"></el-tab-pane>
      <el-tab-pane :label="tabConfig.growth.label" name="growth"></el-tab-pane>
    </el-tabs>

    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item label="会员ID">
        <el-input v-model="dataForm.memberId" placeholder="会员 id" clearable style="width: 130px"></el-input>
      </el-form-item>
      <el-form-item label="来源">
        <el-select v-model="dataForm.sourceType" placeholder="全部" clearable style="width: 150px">
          <el-option v-for="item in current.sourceOptions" :key="item.value" :label="item.label"
            :value="item.value"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="时间">
        <el-date-picker v-model="dataForm.timeRange" type="daterange" value-format="YYYY-MM-DD"
          range-separator="至" start-placeholder="开始日期" end-placeholder="结束日期" style="width: 240px">
        </el-date-picker>
      </el-form-item>
      <el-form-item label="备注">
        <el-input v-model="dataForm.key" placeholder="备注关键词" clearable style="width: 150px"></el-input>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
        <el-button @click="resetQuery()">重置</el-button>
      </el-form-item>
    </el-form>

    <el-alert type="info" :closable="false" show-icon style="margin-bottom: 12px" :title="current.tip" />

    <el-table :data="dataList" border v-loading="dataListLoading" style="width: 100%">
      <el-table-column prop="id" header-align="center" align="center" label="流水号" width="90"></el-table-column>
      <el-table-column prop="memberId" header-align="center" align="center" label="会员ID" width="100"></el-table-column>
      <el-table-column header-align="center" align="center" :label="current.valueLabel" width="130">
        <template #default="scope">
          <span :class="scope.row.changeCount >= 0 ? 'up' : 'down'">
            {{ scope.row.changeCount >= 0 ? '+' : '' }}{{ scope.row.changeCount }}
          </span>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="来源" width="130">
        <template #default="scope">
          <el-tag :type="sourceTagType(scope.row[current.sourceField])">
            {{ sourceText(scope.row[current.sourceField]) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="note" header-align="center" align="center" label="备注" min-width="240">
      </el-table-column>
      <el-table-column header-align="center" align="center" label="时间" width="165">
        <template #default="scope">{{ fmtTime(scope.row.createTime) }}</template>
      </el-table-column>
    </el-table>

    <div class="footer-bar">
      <span class="footer-bar__sum">
        本页合计：<b :class="pageSum >= 0 ? 'up' : 'down'">{{ pageSum >= 0 ? '+' : '' }}{{ pageSum }}</b>
      </span>
      <el-pagination @size-change="sizeChangeHandle" @current-change="currentChangeHandle"
        :current-page="pageIndex" :page-sizes="[10, 20, 50, 100]" :page-size="pageSize" :total="totalPage"
        layout="total, sizes, prev, pager, next, jumper"></el-pagination>
    </div>
  </div>
</template>

<script>
import request from '@/utils/request'

export default {
  name: 'MemberGrowth',
  data() {
    return {
      activeTab: 'integration',
      tabConfig: {
        integration: {
          label: '积分变化',
          // 表名 integration_change_history，注意来源列叫 source_tyoe（少个 p，历史遗留）
          url: '/member/integrationchangehistory/list',
          sourceField: 'sourceTyoe',
          valueLabel: '积分变化',
          tip: '积分流水由系统写入（购物返积分 / 活动赠送 / 管理员调整 / 积分抵扣），后台只读',
          sourceOptions: [
            { value: 0, label: '购物' },
            { value: 1, label: '管理员修改' },
            { value: 2, label: '活动' }
          ]
        },
        growth: {
          label: '成长值变化',
          url: '/member/growthchangehistory/list',
          sourceField: 'sourceType',
          valueLabel: '成长值变化',
          tip: '成长值满等级门槛会自动升级（门槛在「会员等级」页配置），后台只读',
          sourceOptions: [
            { value: 0, label: '购物' },
            { value: 1, label: '管理员修改' }
          ]
        }
      },
      dataForm: {
        memberId: '',
        sourceType: '',
        key: '',
        timeRange: []
      },
      dataList: [],
      pageIndex: 1,
      pageSize: 10,
      totalPage: 0,
      dataListLoading: false
    }
  },
  computed: {
    current() {
      return this.tabConfig[this.activeTab]
    },
    // 当前页净变化，运营核对时不用自己加
    pageSum() {
      return this.dataList.reduce((sum, row) => sum + Number(row.changeCount || 0), 0)
    }
  },
  created() {
    this.getDataList()
  },
  methods: {
    onTabChange() {
      // 切 tab 时清掉上一个账本的筛选条件，避免"来源=活动"带到成长值（那边只有 0/1）
      this.resetQuery()
    },
    getDataList() {
      this.dataListLoading = true
      const range = this.dataForm.timeRange || []
      const params = {
        page: this.pageIndex,
        limit: this.pageSize,
        memberId: this.dataForm.memberId || undefined,
        key: this.dataForm.key || undefined,
        startTime: range[0] || undefined,
        // 结束日期补到当天 23:59:59，否则当天的流水会被漏掉
        endTime: range[1] ? range[1] + ' 23:59:59' : undefined
      }
      // 来源字段名两个表不一样（source_tyoe / source_type），按当前 tab 传
      if (this.dataForm.sourceType !== '') {
        params[this.current.sourceField] = this.dataForm.sourceType
      }
      request({
        url: this.current.url,
        method: 'get',
        params
      }).then(response => {
        if (response && response.code === 0) {
          this.dataList = response.page.list
          this.totalPage = response.page.totalCount
        } else {
          this.dataList = []
          this.totalPage = 0
        }
        this.dataListLoading = false
      }).catch(() => {
        this.dataListLoading = false
      })
    },
    resetQuery() {
      this.dataForm = { memberId: '', sourceType: '', key: '', timeRange: [] }
      this.pageIndex = 1
      this.getDataList()
    },
    sizeChangeHandle(val) {
      this.pageSize = val
      this.pageIndex = 1
      this.getDataList()
    },
    currentChangeHandle(val) {
      this.pageIndex = val
      this.getDataList()
    },
    fmtTime(value) {
      if (!value) {
        return ''
      }
      const date = new Date(value)
      if (isNaN(date.getTime())) {
        return String(value)
      }
      const pad = n => String(n).padStart(2, '0')
      return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
    },
    sourceText(type) {
      const hit = this.current.sourceOptions.find(item => item.value === type)
      return hit ? hit.label : '-'
    },
    sourceTagType(type) {
      if (type === 0) return 'success'
      if (type === 1) return 'warning'
      return 'primary'
    }
  }
}
</script>

<style scoped>
.up {
  color: #e1251b;
  font-weight: 600;
}

.down {
  color: #67c23a;
  font-weight: 600;
}

.footer-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 12px;
}

.footer-bar__sum {
  font-size: 13px;
  color: #606266;
}
</style>
