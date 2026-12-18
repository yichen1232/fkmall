<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item>
        <el-input v-model="dataForm.key" placeholder="参数名" clearable></el-input>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
      </el-form-item>
    </el-form>
    <el-table :data="dataList" border v-loading="dataListLoading" style="width: 100%;">
      <el-table-column prop="id" header-align="center" align="center" label="id">
      </el-table-column>
      <el-table-column prop="orderReturnId" header-align="center" align="center" label="退款的订单">
      </el-table-column>
      <el-table-column prop="refund" header-align="center" align="center" label="退款金额">
      </el-table-column>
      <el-table-column prop="refundSn" header-align="center" align="center" label="退款交易流水号">
      </el-table-column>
      <el-table-column prop="refundStatus" header-align="center" align="center" label="退款状态">
      </el-table-column>
      <el-table-column prop="refundChannel" header-align="center" align="center" label="退款渠道[1-支付宝，2-微信，3-银联，4-汇款]">
      </el-table-column>
      <el-table-column prop="refundContent" header-align="center" align="center" label="">
      </el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="100" label="操作">
        <template #default="scope">
          <el-button link type="primary" size="small" @click="detailHandle(scope.row)">详情</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination @size-change="sizeChangeHandle" @current-change="currentChangeHandle" :current-page="pageIndex"
      :page-sizes="[10, 20, 50, 100]" :page-size="pageSize" :total="totalPage"
      layout="total, sizes, prev, pager, next, jumper">
    </el-pagination>
    <!-- 详情弹窗 -->
    <el-dialog v-model="detailVisible" title="退款流水详情" width="680px">
      <el-descriptions :column="2" border v-if="detail">
        <el-descriptions-item label="ID">{{ detail.id }}</el-descriptions-item>
        <el-descriptions-item label="退款的订单">{{ detail.orderReturnId }}</el-descriptions-item>
        <el-descriptions-item label="退款金额">{{ detail.refund }}</el-descriptions-item>
        <el-descriptions-item label="退款交易流水号">{{ detail.refundSn || '-' }}</el-descriptions-item>
        <el-descriptions-item label="退款状态">{{ detail.refundStatus }}</el-descriptions-item>
        <el-descriptions-item label="退款渠道">{{ refundChannelText(detail.refundChannel) }}</el-descriptions-item>
        <el-descriptions-item label="退款内容" :span="2">{{ detail.refundContent || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script>
import request from '@/utils/request'
export default {
  name: 'OrderRefund',
  data() {
    return {
      dataForm: { key: '' },
      dataList: [],
      pageIndex: 1,
      pageSize: 10,
      totalPage: 0,
      dataListLoading: false,
      detailVisible: false,
      detail: null
    }
  },
  created() {
    this.getDataList()
  },
  methods: {
    // 获取数据列表
    getDataList() {
      this.dataListLoading = true
      request({
        url: '/order/refundinfo/list',
        method: 'get',
        params: {
          'page': this.pageIndex,
          'limit': this.pageSize,
          'key': this.dataForm.key
        }
      }).then(response => {
        if (response && response.code === 0) {
          this.dataList = response.page.list
          this.totalPage = response.page.totalCount
        } else {
          this.dataList = []
          this.totalPage = 0
        }
        this.dataListLoading = false
      })
    },
    // 每页数
    sizeChangeHandle(val) {
      this.pageSize = val
      this.pageIndex = 1
      this.getDataList()
    },
    // 当前页
    currentChangeHandle(val) {
      this.pageIndex = val
      this.getDataList()
    },
    // 详情查询
    detailHandle(row) {
      this.detail = row
      this.detailVisible = true
    },
    refundChannelText(val) {
      const map = { 1: '支付宝', 2: '微信', 3: '银联', 4: '汇款' }
      return map[val] || val || '-'
    }
  }
}
</script>