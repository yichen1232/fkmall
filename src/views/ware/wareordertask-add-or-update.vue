<!--
  库存工作单 —— 新增/修改弹窗（wms_ware_order_task）

  关于「订单号」：
    订单号是下单时由订单服务生成的（雪花/时间戳串），人不该手打。
    所以这里改成「从订单列表里选一张订单」，选中后把收货人、电话、地址、付款方式、
    订单备注、订单金额全部自动带出来，订单号只是跟着订单走。

  为什么能查到订单：
    订单服务默认对 /** 加了 C 端登录拦截器（后台调会 302 到 auth.fkmall.work/login.html），
    所以我在 order 服务里加了两个管理端只读接口并放行拦截器：
      GET /order/order/admin/list?page=&limit=&key=   订单分页（key 模糊搜订单号/收货人/手机号）
      GET /order/order/admin/info?orderSn=            按订单号查一张

  其余字段：
    仓库 -> 仓库名下拉（wms_ware_info）；任务状态/付款方式 -> 中文下拉；
    创建时间 -> 日期时间选择器，新增默认当前时间。
-->
<template>
  <el-dialog :title="!dataForm.id ? '新增' : '修改'" :close-on-click-modal="false" v-model="visible" width="700px">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" label-width="110px">
      <el-form-item label="关联订单" prop="orderSn">
        <el-select v-model="dataForm.orderSn" filterable remote clearable :remote-method="searchOrders"
          :loading="orderLoading" placeholder="输入订单号 / 收货人 / 手机号 搜索订单" style="width: 100%" @change="handleOrderChange">
          <el-option v-for="order in orderOptions" :key="order.id" :label="orderLabel(order)" :value="order.orderSn">
            <span class="opt-sn">{{ order.orderSn }}</span>
            <span class="opt-side">{{ order.receiverName || '无收货人' }} · ¥{{ money(order.payAmount) }}</span>
          </el-option>
        </el-select>
        <div class="tip warn" v-if="orderError">{{ orderError }}</div>

      </el-form-item>
      <el-form-item label="所属仓库" prop="wareId">
        <el-select v-model="dataForm.wareId" placeholder="请选择仓库" style="width: 100%">
          <el-option v-for="ware in warehouses" :key="ware.id" :label="ware.name" :value="ware.id"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="任务状态" prop="taskStatus">
        <el-select v-model="dataForm.taskStatus" placeholder="请选择任务状态" style="width: 100%">
          <el-option label="锁定中（下单锁库存）" :value="0"></el-option>
          <el-option label="已解锁（订单关闭/超时）" :value="1"></el-option>
          <el-option label="已扣减（支付成功）" :value="2"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="付款方式" prop="paymentWay">
        <el-radio-group v-model="dataForm.paymentWay">
          <el-radio :label="1">在线付款</el-radio>
          <el-radio :label="2">货到付款</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="收货人" prop="consignee">
        <el-input v-model="dataForm.consignee" placeholder="选中订单后自动带出" clearable></el-input>
      </el-form-item>
      <el-form-item label="收货人电话" prop="consigneeTel">
        <el-input v-model="dataForm.consigneeTel" placeholder="选中订单后自动带出" clearable></el-input>
      </el-form-item>
      <el-form-item label="配送地址" prop="deliveryAddress">
        <el-input v-model="dataForm.deliveryAddress" type="textarea" :rows="2" placeholder="省市区 + 街道门牌"></el-input>
      </el-form-item>
      <el-form-item label="订单备注" prop="orderComment">
        <el-input v-model="dataForm.orderComment" placeholder="下单时用户留的备注" clearable></el-input>
      </el-form-item>
      <el-form-item label="订单描述" prop="orderBody">
        <el-input v-model="dataForm.orderBody" placeholder="订单金额/商品摘要" clearable></el-input>
      </el-form-item>

      <el-form-item label="工作单备注" prop="taskComment">
        <el-input v-model="dataForm.taskComment" type="textarea" :rows="2" placeholder="仓库内部备注"></el-input>
      </el-form-item>
    </el-form>
    <template #footer>
      <span class="dialog-footer">
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="dataFormSubmit()">确定</el-button>
      </span>
    </template>
  </el-dialog>
</template>

<script>
import request from '@/utils/request'

function nowText() {
  const d = new Date()
  const pad = n => (n < 10 ? '0' + n : '' + n)
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

export default {
  name: 'WareordertaskAddOrUpdate',
  data() {
    return {
      visible: false,
      submitting: false,
      warehouses: [],
      // 订单下拉
      orderOptions: [],
      orderLoading: false,
      orderError: '',
      // 选中订单的 id（工单表的 order_id，手工新增时跟随选中的订单）
      orderId: null,
      dataForm: {
        id: 0,
        orderSn: '',
        consignee: '',
        consigneeTel: '',
        deliveryAddress: '',
        orderComment: '',
        paymentWay: 1,
        taskStatus: 0,
        orderBody: '',
        trackingNo: '',
        createTime: '',
        modifyTime: '',
        wareId: '',
        taskComment: ''
      },
      dataRule: {
        orderSn: [
          { required: true, message: '请选择所属订单', trigger: 'change' }
        ],
        wareId: [
          { required: true, message: '请选择仓库', trigger: 'change' }
        ],
        taskStatus: [
          { required: true, message: '请选择任务状态', trigger: 'change' }
        ]
      }
    }
  },
  methods: {
    init(id) {
      this.dataForm.id = id || 0
      this.visible = true
      this.submitting = false
      this.orderId = null
      this.orderError = ''
      this.resetForm()
      this.loadWarehouses()
      if (this.dataForm.id) {
        this.loadInfo()
      } else {
        // 新增：先把最近的订单拉出来，省得还要打字
        this.searchOrders('')
      }
    },
    resetForm() {
      this.dataForm.orderSn = ''
      this.dataForm.consignee = ''
      this.dataForm.consigneeTel = ''
      this.dataForm.deliveryAddress = ''
      this.dataForm.orderComment = ''
      this.dataForm.paymentWay = 1
      this.dataForm.taskStatus = 0
      this.dataForm.orderBody = ''
      this.dataForm.trackingNo = ''
      this.dataForm.wareId = ''
      this.dataForm.taskComment = ''
      this.dataForm.modifyTime = ''
      // 新增时默认当前时间，省得手打
      this.dataForm.createTime = nowText()
    },
    loadWarehouses() {
      if (this.warehouses.length > 0) {
        return
      }
      request({
        url: '/ware/wareinfo/list',
        method: 'get',
        params: { 'page': 1, 'limit': 200 }
      }).then(response => {
        if (response && response.code === 0 && response.page && response.page.list) {
          this.warehouses = response.page.list
        }
      }).catch(() => { })
    },
    // 订单下拉：key 模糊搜订单号/收货人/手机号，空字符串 = 取最近的订单
    searchOrders(query) {
      const params = { 'page': 1, 'limit': 50 }
      if (query) {
        params.key = query.trim()
      }
      this.orderLoading = true
      return request({
        url: '/order/order/admin/list',
        method: 'get',
        params
      }).then(response => {
        if (response && response.code === 0 && response.page) {
          this.orderOptions = response.page.list || []
          this.orderError = ''
        } else {
          this.orderOptions = []
          this.orderError = (response && response.msg) ? response.msg : '订单列表加载失败'
        }
      }).catch(() => {
        this.orderOptions = []
        this.orderError = '订单列表加载失败：确认 fkmall-order 已重启（新增 /order/order/admin/list 接口）'
      }).finally(() => {
        this.orderLoading = false
      })
    },
    orderLabel(order) {
      const name = order.receiverName || '无收货人'
      return `${order.orderSn} · ${name} · ¥${this.money(order.payAmount)}`
    },
    // 选订单 -> 自动带出工单要用的那些字段
    handleOrderChange(orderSn) {
      const order = this.orderOptions.find(item => item.orderSn === orderSn)
      if (!order) {
        return
      }
      this.orderId = order.id
      this.dataForm.consignee = order.receiverName || ''
      this.dataForm.consigneeTel = order.receiverPhone || ''
      this.dataForm.deliveryAddress = [
        order.receiverProvince,
        order.receiverCity,
        order.receiverRegion,
        order.receiverDetailAddress
      ].filter(Boolean).join('')
      this.dataForm.orderComment = order.note || ''
      // order.pay_type：1 支付宝 / 2 微信 / 3 银联 / 4 货到付款
      this.dataForm.paymentWay = Number(order.payType) === 4 ? 2 : 1
      this.dataForm.orderBody = '订单金额 ¥' + this.money(order.payAmount)
      if (!this.dataForm.createTime) {
        this.dataForm.createTime = order.createTime || nowText()
      }
    },
    money(value) {
      if (value === null || value === undefined || value === '') {
        return '-'
      }
      return Number(value).toFixed(2)
    },
    loadInfo() {
      request({
        url: `/ware/wareordertask/info/${this.dataForm.id}`,
        method: 'get'
      }).then(response => {
        if (response && response.code === 0 && response.wareOrderTask) {
          const data = response.wareOrderTask
          this.orderId = data.orderId
          this.dataForm.orderSn = data.orderSn || ''
          this.dataForm.consignee = data.consignee || ''
          this.dataForm.consigneeTel = data.consigneeTel || ''
          this.dataForm.deliveryAddress = data.deliveryAddress || ''
          this.dataForm.orderComment = data.orderComment || ''
          this.dataForm.paymentWay = data.paymentWay === null || data.paymentWay === undefined ? 1 : Number(data.paymentWay)
          this.dataForm.taskStatus = data.taskStatus === null || data.taskStatus === undefined ? 0 : Number(data.taskStatus)
          this.dataForm.orderBody = data.orderBody || ''
          this.dataForm.trackingNo = data.trackingNo || ''
          this.dataForm.createTime = data.createTime || nowText()
          this.dataForm.modifyTime = data.modifyTime || ''
          this.dataForm.wareId = data.wareId === null || data.wareId === undefined ? '' : data.wareId
          this.dataForm.taskComment = data.taskComment || ''
          // 把这张工单对应的订单也塞进下拉，否则编辑时下拉框显示不出订单号
          this.searchOrders(this.dataForm.orderSn)
        }
      })
    },
    // 表单提交
    dataFormSubmit() {
      this.$refs['dataForm'].validate((valid) => {
        if (!valid) {
          return
        }
        this.submitting = true
        request({
          url: `/ware/wareordertask/${!this.dataForm.id ? 'save' : 'update'}`,
          method: 'post',
          data: {
            'id': this.dataForm.id || undefined,
            'orderId': this.orderId,
            'orderSn': this.dataForm.orderSn,
            'consignee': this.dataForm.consignee,
            'consigneeTel': this.dataForm.consigneeTel,
            'deliveryAddress': this.dataForm.deliveryAddress,
            'orderComment': this.dataForm.orderComment,
            'paymentWay': this.dataForm.paymentWay,
            'taskStatus': this.dataForm.taskStatus,
            'orderBody': this.dataForm.orderBody,
            'trackingNo': this.dataForm.trackingNo,
            'createTime': this.dataForm.createTime,
            // 修改时间由前端在保存时打点：新增不带，修改必带
            'modifyTime': this.dataForm.id ? nowText() : undefined,
            'wareId': this.dataForm.wareId,
            'taskComment': this.dataForm.taskComment
          }
        }).then(response => {
          if (response && response.code === 0) {
            this.$modal.msgSuccess('操作成功')
            this.visible = false
            this.$emit('refreshDataList')
          } else {
            this.$modal.msgError(response.msg)
          }
        }).finally(() => {
          this.submitting = false
        })
      })
    }
  }
}
</script>

<style scoped>
.tip {
  line-height: 1.6;
  color: #909399;
  font-size: 12px;
}

.tip.warn {
  color: #e6a23c;
}

.opt-sn {
  color: #303133;
}

.opt-side {
  float: right;
  color: #909399;
  font-size: 12px;
  margin-left: 12px;
}
</style>