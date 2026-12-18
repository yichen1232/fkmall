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
      <el-table-column prop="orderSn" header-align="center" align="center" label="订单号（对外业务号）">
      </el-table-column>
      <el-table-column prop="orderId" header-align="center" align="center" label="订单id">
      </el-table-column>
      <el-table-column prop="alipayTradeNo" header-align="center" align="center" label="支付宝交易流水号">
      </el-table-column>
      <el-table-column prop="totalAmount" header-align="center" align="center" label="支付总金额">
      </el-table-column>
      <el-table-column prop="subject" header-align="center" align="center" label="交易内容">
      </el-table-column>
      <el-table-column prop="paymentStatus" header-align="center" align="center" label="支付状态">
      </el-table-column>
      <el-table-column prop="createTime" header-align="center" align="center" label="创建时间">
      </el-table-column>
      <el-table-column prop="confirmTime" header-align="center" align="center" label="确认时间">
      </el-table-column>
      <el-table-column prop="callbackContent" header-align="center" align="center" label="回调内容">
      </el-table-column>
      <el-table-column prop="callbackTime" header-align="center" align="center" label="回调时间">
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
    <el-dialog v-model="detailVisible" title="支付流水详情" width="680px">
      <el-descriptions :column="2" border v-if="detail">
        <el-descriptions-item label="ID">{{ detail.id }}</el-descriptions-item>
        <el-descriptions-item label="订单ID">{{ detail.orderId }}</el-descriptions-item>
        <el-descriptions-item label="订单号">{{ detail.orderSn }}</el-descriptions-item>
        <el-descriptions-item label="支付总金额">{{ detail.totalAmount }}</el-descriptions-item>
        <el-descriptions-item label="支付宝流水号" :span="2">{{ detail.alipayTradeNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="交易内容" :span="2">{{ detail.subject || '-' }}</el-descriptions-item>
        <el-descriptions-item label="支付状态">{{ detail.paymentStatus }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ detail.createTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="确认时间">{{ detail.confirmTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="回调时间">{{ detail.callbackTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="回调内容" :span="2">{{ detail.callbackContent || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script>
import request from '@/utils/request'
export default {
  name: 'OrderPayment',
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
        url: '/order/paymentinfo/list',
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
    }
  }
}
</script>