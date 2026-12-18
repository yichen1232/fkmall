<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item label="状态">
        <el-select v-model="dataForm.status" placeholder="全部" clearable style="width: 140px">
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label"
            :value="item.value"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="订单号">
        <el-input v-model="dataForm.orderSn" placeholder="订单号" clearable style="width: 190px"></el-input>
      </el-form-item>
      <el-form-item label="会员名">
        <el-input v-model="dataForm.memberUsername" placeholder="会员名" clearable style="width: 140px"></el-input>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
        <el-button @click="resetQuery()">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="dataList" border v-loading="dataListLoading" style="width: 100%">
      <el-table-column prop="id" header-align="center" align="center" label="申请单号" width="90"></el-table-column>
      <el-table-column prop="orderSn" header-align="center" align="center" label="订单号" width="185">
      </el-table-column>
      <el-table-column header-align="center" align="center" label="会员名" width="110">
        <template #default="scope">{{ scope.row.memberUsername || '-' }}</template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="退货商品" min-width="220">
        <template #default="scope">
          <span class="sku">{{ scope.row.skuName || '-' }}</span>
          <span class="qty">×{{ scope.row.skuCount || 0 }}</span>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="退款金额" width="110">
        <template #default="scope">{{ money(scope.row.returnAmount) }}</template>
      </el-table-column>
      <el-table-column prop="reason" header-align="center" align="center" label="退货原因" width="140">
      </el-table-column>
      <el-table-column header-align="center" align="center" label="状态" width="100">
        <template #default="scope">
          <el-tag :type="statusTagType(scope.row.status)">{{ statusText(scope.row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="申请时间" width="165">
        <template #default="scope">{{ fmtTime(scope.row.createTime) }}</template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="处理时间" width="165">
        <template #default="scope">{{ fmtTime(scope.row.handleTime) || '-' }}</template>
      </el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="200" label="操作">
        <template #default="scope">
          <el-button link type="primary" size="small" @click="detailHandle(scope.row)">详情</el-button>
          <!-- 待处理：审核 -->
          <el-button v-if="scope.row.status === 0" v-hasPermi="['order:orderreturnapply:audit']" link type="primary"
            size="small" @click="auditHandle(scope.row)">审核</el-button>
          <!-- 退货中：确认收到货 -->
          <el-button v-if="scope.row.status === 1" v-hasPermi="['order:orderreturnapply:receive']" link type="primary"
            size="small" @click="receiveHandle(scope.row)">确认收货</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination @size-change="sizeChangeHandle" @current-change="currentChangeHandle" :current-page="pageIndex"
      :page-sizes="[10, 20, 50, 100]" :page-size="pageSize" :total="totalPage"
      layout="total, sizes, prev, pager, next, jumper"></el-pagination>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="退货单详情" width="760px">
      <el-descriptions :column="2" border v-if="detail">
        <el-descriptions-item label="申请单号">{{ detail.id }}</el-descriptions-item>
        <el-descriptions-item label="订单号">{{ detail.orderSn }}</el-descriptions-item>
        <el-descriptions-item label="会员">{{ detail.memberUsername || '-' }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusTagType(detail.status)">{{ statusText(detail.status) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="退货商品" :span="2">
          {{ detail.skuName }} ｜ 品牌：{{ detail.skuBrand || '-' }} ｜ 数量：{{ detail.skuCount }}
        </el-descriptions-item>
        <el-descriptions-item label="退款金额">{{ money(detail.returnAmount) }}</el-descriptions-item>
        <el-descriptions-item label="退货人">{{ (detail.returnName || '') + ' ' + (detail.returnPhone || '')
          }}</el-descriptions-item>
        <el-descriptions-item label="退货原因" :span="2">{{ detail.reason || '-' }}</el-descriptions-item>
        <el-descriptions-item label="问题描述" :span="2">{{ detail['description述'] || '-' }}</el-descriptions-item>
        <el-descriptions-item label="处理备注" :span="2">{{ detail.handleNote || '-' }}</el-descriptions-item>
        <el-descriptions-item label="回寄地址" :span="2">{{ detail.companyAddress || '-' }}</el-descriptions-item>
        <el-descriptions-item label="回寄收货人">{{ detail.receiveMan || '-' }}</el-descriptions-item>
        <el-descriptions-item label="回寄电话">{{ detail.receivePhone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="收货备注" :span="2">{{ detail.receiveNote || '-' }}</el-descriptions-item>
      </el-descriptions>
      <div v-if="detailPics.length" class="pics">
        <p class="pics__title">凭证图片</p>
        <el-image v-for="(src, index) in detailPics" :key="index" :src="src" :preview-src-list="detailPics" fit="cover"
          class="pics__item"></el-image>
      </div>
    </el-dialog>

    <!-- 审核 -->
    <el-dialog v-model="auditVisible" title="审核退货申请" width="560px">
      <el-form :model="auditForm" :rules="auditRule" ref="auditForm" label-width="96px">
        <el-form-item label="申请单号">
          <el-input v-model="auditForm.id" disabled></el-input>
        </el-form-item>
        <el-form-item label="审核结果" prop="status">
          <el-radio-group v-model="auditForm.status">
            <el-radio :label="1">通过（转退货中）</el-radio>
            <el-radio :label="3">拒绝</el-radio>
          </el-radio-group>
        </el-form-item>
        <!-- 通过才需要回寄信息，用户要按这个地址把货寄回来 -->
        <template v-if="auditForm.status === 1">
          <el-form-item label="回寄地址" prop="companyAddress">
            <el-input v-model="auditForm.companyAddress" placeholder="例如：北京市海淀区xx路xx号 方块商城售后部"></el-input>
          </el-form-item>
          <el-form-item label="收货人">
            <el-input v-model="auditForm.receiveMan" placeholder="售后组"></el-input>
          </el-form-item>
          <el-form-item label="联系电话">
            <el-input v-model="auditForm.receivePhone" placeholder="010-00000000"></el-input>
          </el-form-item>
        </template>
        <el-form-item label="处理备注">
          <el-input type="textarea" :rows="3" v-model="auditForm.handleNote" placeholder="拒绝时建议写清原因"></el-input>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="primary" :loading="auditSubmitting" @click="auditSubmit()">提交审核</el-button>
      </template>
    </el-dialog>

    <!-- 确认收货 -->
    <el-dialog v-model="receiveVisible" title="确认收到退货" width="500px">
      <el-form :model="receiveForm" :rules="receiveRule" ref="receiveForm" label-width="96px">
        <el-form-item label="申请单号">
          <el-input v-model="receiveForm.id" disabled></el-input>
        </el-form-item>
        <el-form-item label="收货人">
          <el-input v-model="receiveForm.receiveMan" placeholder="默认 admin"></el-input>
        </el-form-item>
        <el-form-item label="收货备注">
          <el-input type="textarea" :rows="3" v-model="receiveForm.receiveNote" placeholder="例如：外包装完好，已验货"></el-input>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="receiveVisible = false">取消</el-button>
        <el-button type="primary" :loading="receiveSubmitting" @click="receiveSubmit()">确认收货</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import request from '@/utils/request'

export default {
  name: 'OrderReturn',
  data() {
    const validateAddress = (rule, value, callback) => {
      if (this.auditForm.status === 1 && !String(value || '').trim()) {
        return callback(new Error('审核通过必须填写回寄地址'))
      }
      callback()
    }
    return {
      dataForm: {
        status: '',
        orderSn: '',
        memberUsername: ''
      },
      statusOptions: [
        { value: 0, label: '待处理' },
        { value: 1, label: '退货中' },
        { value: 2, label: '已完成' },
        { value: 3, label: '已拒绝' }
      ],
      dataList: [],
      pageIndex: 1,
      pageSize: 10,
      totalPage: 0,
      dataListLoading: false,
      // 详情
      detailVisible: false,
      detail: {},
      detailPics: [],
      // 审核
      auditVisible: false,
      auditSubmitting: false,
      auditForm: { id: '', status: 1, handleNote: '', companyAddress: '', receiveMan: '', receivePhone: '' },
      auditRule: {
        status: [{ required: true, message: '请选择审核结果', trigger: 'change' }],
        companyAddress: [{ validator: validateAddress, trigger: 'blur' }]
      },
      // 收货
      receiveVisible: false,
      receiveSubmitting: false,
      receiveForm: { id: '', receiveMan: '', receiveNote: '' },
      receiveRule: {}
    }
  },
  created() {
    this.getDataList()
  },
  methods: {
    getDataList() {
      this.dataListLoading = true
      request({
        url: '/order/orderreturnapply/list',
        method: 'get',
        params: {
          page: this.pageIndex,
          limit: this.pageSize,
          status: this.dataForm.status === '' ? undefined : this.dataForm.status,
          orderSn: this.dataForm.orderSn || undefined,
          memberUsername: this.dataForm.memberUsername || undefined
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
      }).catch(() => {
        this.dataListLoading = false
      })
    },
    resetQuery() {
      this.dataForm.status = ''
      this.dataForm.orderSn = ''
      this.dataForm.memberUsername = ''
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
    detailHandle(row) {
      this.detail = row
      this.detailPics = this.parsePics(row.descPics)
      this.detailVisible = true
    },
    auditHandle(row) {
      this.auditForm = {
        id: row.id,
        status: 1,
        handleNote: '',
        companyAddress: '',
        receiveMan: '售后组',
        receivePhone: ''
      }
      this.auditVisible = true
      this.$nextTick(() => {
        this.$refs.auditForm && this.$refs.auditForm.clearValidate()
      })
    },
    auditSubmit() {
      this.$refs.auditForm.validate(valid => {
        if (!valid) {
          return
        }
        this.auditSubmitting = true
        request({
          url: '/order/orderreturnapply/audit',
          method: 'post',
          data: { ...this.auditForm }
        }).then(response => {
          if (response && response.code === 0) {
            this.$modal.msgSuccess(this.auditForm.status === 1 ? '已通过，等待用户寄回' : '已拒绝')
            this.auditVisible = false
            this.getDataList()
          }
        }).finally(() => {
          this.auditSubmitting = false
        })
      })
    },
    receiveHandle(row) {
      this.receiveForm = { id: row.id, receiveMan: '', receiveNote: '' }
      this.receiveVisible = true
      this.$nextTick(() => {
        this.$refs.receiveForm && this.$refs.receiveForm.clearValidate()
      })
    },
    receiveSubmit() {
      this.receiveSubmitting = true
      request({
        url: '/order/orderreturnapply/receive',
        method: 'post',
        data: { ...this.receiveForm }
      }).then(response => {
        if (response && response.code === 0) {
          this.$modal.msgSuccess('已确认收货，退款流水已生成')
          this.receiveVisible = false
          this.getDataList()
        }
      }).finally(() => {
        this.receiveSubmitting = false
      })
    },
    // descPics 存的是 JSON 数组字符串，解析失败就当成单个地址
    parsePics(raw) {
      if (!raw) {
        return []
      }
      try {
        const arr = JSON.parse(raw)
        return Array.isArray(arr) ? arr : [raw]
      } catch (e) {
        return [raw]
      }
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
    money(value) {
      if (value === null || value === undefined || value === '') {
        return '-'
      }
      return '¥' + Number(value).toFixed(2)
    },
    statusText(status) {
      const hit = this.statusOptions.find(item => item.value === status)
      return hit ? hit.label : '-'
    },
    statusTagType(status) {
      if (status === 0) return 'warning'
      if (status === 1) return 'primary'
      if (status === 2) return 'success'
      return 'info'
    }
  }
}
</script>

<style scoped>
.sku {
  margin-right: 6px;
}

.qty {
  color: #909399;
}

.pics {
  margin-top: 12px;
}

.pics__title {
  margin: 0 0 8px;
  font-size: 13px;
  color: #606266;
}

.pics__item {
  width: 88px;
  height: 88px;
  margin-right: 8px;
  border: 1px solid #ebeef5;
  border-radius: 4px;
}
</style>