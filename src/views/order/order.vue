<template>
  <div class="mod-config">
    <!--
      订单列表：真实后台不做"新增/修改/删除"——
      订单由用户下单产生，金额和状态只能通过业务动作推进（发货、关闭、退款），
      所以顶部只留查询，操作列只留「详情 / 发货 / 关闭」。
    -->
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item label="订单号">
        <el-input v-model="dataForm.orderSn" placeholder="订单号" clearable style="width: 190px"></el-input>
      </el-form-item>
      <el-form-item label="用户名">
        <el-input v-model="dataForm.memberUsername" placeholder="用户名" clearable style="width: 150px"></el-input>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="dataForm.status" placeholder="全部" clearable style="width: 150px">
          <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
        <el-button @click="resetQuery()">重置</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="dataList" border v-loading="dataListLoading" style="width: 100%">
      <el-table-column prop="orderSn" header-align="center" align="center" label="订单号" width="185">
      </el-table-column>
      <el-table-column header-align="center" align="center" label="用户名" width="110">
        <template #default="scope">
          <!-- member_username 是下单时的用户名快照；老数据没写全的才退回显示会员 id -->
          {{ scope.row.memberUsername || ('ID ' + scope.row.memberId) }}
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="应付金额" width="110">
        <template #default="scope">{{ money(scope.row.payAmount) }}</template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="支付方式" width="100">
        <template #default="scope">{{ payTypeText(scope.row.payType) }}</template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="订单状态" width="105">
        <template #default="scope">
          <el-tag :type="statusTagType(scope.row.status)">{{ statusText(scope.row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="下单时间" width="165">
        <template #default="scope">{{ fmtTime(scope.row.createTime) }}</template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="物流" min-width="180">
        <template #default="scope">
          <span v-if="scope.row.deliverySn">{{ scope.row.deliveryCompany }} {{ scope.row.deliverySn }}</span>
          <span v-else class="muted">未发货</span>
        </template>
      </el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="190" label="操作">
        <template #default="scope">
          <el-button link type="primary" size="small" @click="detailHandle(scope.row)">详情</el-button>
          <!-- 只有已付款(1)能发货 -->
          <el-button v-if="scope.row.status === 1" v-hasPermi="['order:order:delivery']" link type="primary" size="small"
            @click="deliveryHandle(scope.row)">发货</el-button>
          <!-- 待付款(0)/已付款(1) 可以关闭；已发货之后要走售后退款，不给关 -->
          <el-button v-if="scope.row.status === 0 || scope.row.status === 1" v-hasPermi="['order:order:close']" link
            type="danger" size="small" @click="closeHandle(scope.row)">关闭</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination @size-change="sizeChangeHandle" @current-change="currentChangeHandle" :current-page="pageIndex"
      :page-sizes="[10, 20, 50, 100]" :page-size="pageSize" :total="totalPage"
      layout="total, sizes, prev, pager, next, jumper"></el-pagination>

    <!-- 订单详情 -->
    <el-dialog v-model="detailVisible" title="订单详情" width="880px">
      <el-descriptions :column="2" border v-if="detail">
        <el-descriptions-item label="订单号">{{ detail.orderSn }}</el-descriptions-item>
        <el-descriptions-item label="用户名">{{ detail.memberUsername }}</el-descriptions-item>
        <el-descriptions-item label="订单状态">
          <el-tag :type="statusTagType(detail.status)">{{ statusText(detail.status) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="支付方式">{{ payTypeText(detail.payType) }}</el-descriptions-item>
        <el-descriptions-item label="订单总额">{{ money(detail.totalAmount) }}</el-descriptions-item>
        <el-descriptions-item label="应付金额">{{ money(detail.payAmount) }}</el-descriptions-item>
        <el-descriptions-item label="运费">{{ money(detail.freightAmount) }}</el-descriptions-item>
        <el-descriptions-item label="优惠券抵扣">{{ money(detail.couponAmount) }}</el-descriptions-item>
        <el-descriptions-item label="下单时间">{{ fmtTime(detail.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="支付时间">{{ fmtTime(detail.paymentTime) || '-' }}</el-descriptions-item>
        <el-descriptions-item label="发货时间">{{ fmtTime(detail.deliveryTime) || '-' }}</el-descriptions-item>
        <el-descriptions-item label="物流">
          {{ detail.deliverySn ? detail.deliveryCompany + ' ' + detail.deliverySn : '未发货' }}
        </el-descriptions-item>
        <el-descriptions-item label="收货人" :span="2">
          {{ (detail.receiverName || '') + ' ' + (detail.receiverPhone || '') }}
        </el-descriptions-item>
        <el-descriptions-item label="收货地址" :span="2">
          {{ (detail.receiverProvince || '') + (detail.receiverCity || '') + (detail.receiverRegion || '') + (detail.receiverDetailAddress || '') }}
        </el-descriptions-item>
        <el-descriptions-item label="订单备注" :span="2">{{ detail.note || '-' }}</el-descriptions-item>
      </el-descriptions>

      <el-table :data="detailItems" border size="small" style="margin-top: 16px" v-loading="detailLoading">
        <el-table-column prop="skuName" label="商品" min-width="220"></el-table-column>
        <el-table-column prop="skuAttrsVals" label="规格" min-width="140"></el-table-column>
        <el-table-column label="单价" width="100" align="center">
          <template #default="scope">{{ money(scope.row.skuPrice) }}</template>
        </el-table-column>
        <el-table-column prop="skuQuantity" label="数量" width="70" align="center"></el-table-column>
        <el-table-column label="小计" width="100" align="center">
          <template #default="scope">{{ money(scope.row.realAmount) }}</template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <!-- 发货 -->
    <el-dialog v-model="deliveryVisible" title="订单发货" width="520px">
      <el-form :model="deliveryForm" :rules="deliveryRule" ref="deliveryForm" label-width="90px">
        <el-form-item label="订单号">
          <el-input v-model="deliveryForm.orderSn" disabled></el-input>
        </el-form-item>
        <el-form-item label="物流公司" prop="deliveryCompany">
          <el-select v-model="deliveryForm.deliveryCompany" placeholder="请选择物流公司" style="width: 100%"
            @change="onDeliveryCompanyChange">
            <el-option v-for="item in deliveryCompanies" :key="item.code" :label="item.name" :value="item.name">
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="物流单号" prop="deliverySn">
          <el-input v-model="deliveryForm.deliverySn" placeholder="自动生成，可手动改">
            <template #append>
              <el-button @click="deliveryForm.deliverySn = genDeliverySn(deliveryForm.deliveryCompany)">重新生成</el-button>
            </template>
          </el-input>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="deliveryForm.note" placeholder="可选，会写进操作历史"></el-input>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="deliveryVisible = false">取消</el-button>
        <el-button type="primary" :loading="deliverySubmitting" @click="deliverySubmit()">确认发货</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import request from '@/utils/request'

export default {
  name: 'OrderOrder',
  data() {
    return {
      dataForm: {
        orderSn: '',
        memberUsername: '',
        status: ''
      },
      // 与后端 OrderStatusEnum 保持一致（别照抄 renren 生成的那套旧注释）
      statusOptions: [
        { value: 0, label: '待付款' },
        { value: 1, label: '已付款' },
        { value: 2, label: '已发货' },
        { value: 3, label: '已完成' },
        { value: 4, label: '已取消' },
        { value: 5, label: '售后中' },
        { value: 6, label: '售后完成' }
      ],
      dataList: [],
      pageIndex: 1,
      pageSize: 10,
      totalPage: 0,
      dataListLoading: false,
      // 详情
      detailVisible: false,
      detailLoading: false,
      detail: {},
      detailItems: [],
      // 发货
      deliveryVisible: false,
      deliverySubmitting: false,
      /*
       * 物流公司做成下拉：手填容易出现"顺丰/顺丰速运/顺丰快递"三种写法，
       * 对账、按物流筛选时全对不上。code 只用于按公司拼单号前缀。
       */
      deliveryCompanies: [
        { code: 'SF', name: '顺丰速运' },
        { code: 'JD', name: '京东物流' },
        { code: 'ZTO', name: '中通快递' },
        { code: 'YTO', name: '圆通速递' },
        { code: 'YD', name: '韵达快递' },
        { code: 'STO', name: '申通快递' },
        { code: 'JT', name: '极兔速递' },
        { code: 'EMS', name: 'EMS' },
        { code: 'DBL', name: '德邦物流' },
        { code: 'YZPY', name: '邮政快递包裹' }
      ],
      deliveryForm: {
        orderSn: '',
        deliveryCompany: '',
        deliverySn: '',
        note: ''
      },
      deliveryRule: {
        deliveryCompany: [{ required: true, message: '物流公司不能为空', trigger: 'blur' }],
        deliverySn: [{ required: true, message: '物流单号不能为空', trigger: 'blur' }]
      }
    }
  },
  created() {
    this.getDataList()
  },
  methods: {
    getDataList() {
      this.dataListLoading = true
      request({
        url: '/order/order/list',
        method: 'get',
        params: {
          page: this.pageIndex,
          limit: this.pageSize,
          orderSn: this.dataForm.orderSn || undefined,
          memberUsername: this.dataForm.memberUsername || undefined,
          // 空串不要传：后端把 '' 当"筛 0"（MySQL 里 0 = '' 为真）
          status: this.dataForm.status === '' ? undefined : this.dataForm.status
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
      this.dataForm.orderSn = ''
      this.dataForm.memberUsername = ''
      this.dataForm.status = ''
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
    // 详情：订单主体 + 明细
    detailHandle(row) {
      this.detailVisible = true
      this.detail = row
      this.detailItems = []
      this.detailLoading = true
      request({
        url: `/order/order/info/${row.id}`,
        method: 'get'
      }).then(response => {
        if (response && response.code === 0 && response.order) {
          this.detail = response.order
        }
      })
      request({
        url: `/order/order/items/${row.id}`,
        method: 'get'
      }).then(response => {
        if (response && response.code === 0) {
          this.detailItems = response.items || []
        }
        this.detailLoading = false
      }).catch(() => {
        this.detailLoading = false
      })
    },
    deliveryHandle(row) {
      this.deliveryForm.orderSn = row.orderSn
      // 默认顺丰，单号打开就生成好，运营不改也能直接提交
      this.deliveryForm.deliveryCompany = this.deliveryCompanies[0].name
      this.deliveryForm.deliverySn = this.genDeliverySn(this.deliveryCompanies[0].name)
      this.deliveryForm.note = ''
      this.deliveryVisible = true
      this.$nextTick(() => {
        this.$refs.deliveryForm && this.$refs.deliveryForm.clearValidate()
      })
    },
    /** 切换物流公司时重新生成单号（前缀跟着公司变） */
    onDeliveryCompanyChange(company) {
      this.deliveryForm.deliverySn = this.genDeliverySn(company)
    },
    /**
     * 生成一个像样的物流单号：公司前缀 + 时间戳后 9 位 + 3 位随机数
     *
     * 真实单号由快递公司面单系统分配，这里只是"示例级"的自动填充，
     * 运营拿到真实单号后直接覆盖即可（输入框没锁）。
     */
    genDeliverySn(company) {
      const hit = this.deliveryCompanies.find(item => item.name === company)
      const prefix = hit ? hit.code : 'SF'
      const stamp = String(Date.now()).slice(-9)
      const rand = String(Math.floor(Math.random() * 1000)).padStart(3, '0')
      return `${prefix}${stamp}${rand}`
    },
    deliverySubmit() {
      this.$refs.deliveryForm.validate(valid => {
        if (!valid) {
          return
        }
        this.deliverySubmitting = true
        request({
          url: '/order/order/delivery',
          method: 'post',
          data: { ...this.deliveryForm }
        }).then(response => {
          if (response && response.code === 0) {
            this.$modal.msgSuccess('发货成功')
            this.deliveryVisible = false
            this.getDataList()
          }
        }).finally(() => {
          this.deliverySubmitting = false
        })
      })
    },
    // 关闭：后端只允许 待付款/已付款；已付款的会提示需另行走退款
    closeHandle(row) {
      const tip = row.status === 1
        ? '该订单已付款，关闭后需要另行走售后退款与库存回补，确定关闭？'
        : '关闭后订单不可恢复，确定关闭？'
      this.$modal.confirm(tip).then(() => {
        request({
          url: '/order/order/close',
          method: 'post',
          data: { orderSn: row.orderSn, note: '后台关闭订单' }
        }).then(response => {
          if (response && response.code === 0) {
            this.$modal.msgSuccess('订单已关闭')
            this.getDataList()
          }
        })
      }).catch(() => {})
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
    payTypeText(payType) {
      const map = { 1: '支付宝', 2: '微信', 3: '银联', 4: '货到付款' }
      return map[payType] || '-'
    },
    statusText(status) {
      const hit = this.statusOptions.find(item => item.value === status)
      return hit ? hit.label : '-'
    },
    statusTagType(status) {
      if (status === 0) return 'warning'
      if (status === 1) return 'primary'
      if (status === 2 || status === 3) return 'success'
      if (status === 4) return 'info'
      return 'danger'
    }
  }
}
</script>

<style scoped>
.muted {
  color: #909399;
}
</style>
