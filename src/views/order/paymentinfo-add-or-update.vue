<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    v-model="visible">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" @keyup.enter="dataFormSubmit()" label-width="120px">
    <el-form-item label="订单号（对外业务号）" prop="orderSn">
      <el-input v-model="dataForm.orderSn" placeholder="订单号（对外业务号）"></el-input>
    </el-form-item>
    <el-form-item label="订单id" prop="orderId">
      <el-input v-model="dataForm.orderId" placeholder="订单id"></el-input>
    </el-form-item>
    <el-form-item label="支付宝交易流水号" prop="alipayTradeNo">
      <el-input v-model="dataForm.alipayTradeNo" placeholder="支付宝交易流水号"></el-input>
    </el-form-item>
    <el-form-item label="支付总金额" prop="totalAmount">
      <el-input v-model="dataForm.totalAmount" placeholder="支付总金额"></el-input>
    </el-form-item>
    <el-form-item label="交易内容" prop="subject">
      <el-input v-model="dataForm.subject" placeholder="交易内容"></el-input>
    </el-form-item>
    <el-form-item label="支付状态" prop="paymentStatus">
      <el-input v-model="dataForm.paymentStatus" placeholder="支付状态"></el-input>
    </el-form-item>
    <el-form-item label="创建时间" prop="createTime">
      <el-input v-model="dataForm.createTime" placeholder="创建时间"></el-input>
    </el-form-item>
    <el-form-item label="确认时间" prop="confirmTime">
      <el-input v-model="dataForm.confirmTime" placeholder="确认时间"></el-input>
    </el-form-item>
    <el-form-item label="回调内容" prop="callbackContent">
      <el-input v-model="dataForm.callbackContent" placeholder="回调内容"></el-input>
    </el-form-item>
    <el-form-item label="回调时间" prop="callbackTime">
      <el-input v-model="dataForm.callbackTime" placeholder="回调时间"></el-input>
    </el-form-item>
    </el-form>
    <template #footer>
      <span class="dialog-footer">
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" @click="dataFormSubmit()">确定</el-button>
      </span>
    </template>
  </el-dialog>
</template>

<script>
  import request from '@/utils/request'
  export default {
    name: 'OrderPaymentinfoAddOrUpdate',
    data () {
      return {
        visible: false,
        dataForm: {
          id: 0,
          orderSn: '',
          orderId: '',
          alipayTradeNo: '',
          totalAmount: '',
          subject: '',
          paymentStatus: '',
          createTime: '',
          confirmTime: '',
          callbackContent: '',
          callbackTime: ''
        },
        dataRule: {
          orderSn: [
            { required: true, message: '订单号（对外业务号）不能为空', trigger: 'blur' }
          ],
          orderId: [
            { required: true, message: '订单id不能为空', trigger: 'blur' }
          ],
          alipayTradeNo: [
            { required: true, message: '支付宝交易流水号不能为空', trigger: 'blur' }
          ],
          totalAmount: [
            { required: true, message: '支付总金额不能为空', trigger: 'blur' }
          ],
          subject: [
            { required: true, message: '交易内容不能为空', trigger: 'blur' }
          ],
          paymentStatus: [
            { required: true, message: '支付状态不能为空', trigger: 'blur' }
          ],
          createTime: [
            { required: true, message: '创建时间不能为空', trigger: 'blur' }
          ],
          confirmTime: [
            { required: true, message: '确认时间不能为空', trigger: 'blur' }
          ],
          callbackContent: [
            { required: true, message: '回调内容不能为空', trigger: 'blur' }
          ],
          callbackTime: [
            { required: true, message: '回调时间不能为空', trigger: 'blur' }
          ]
        }
      }
    },
    methods: {
      init (id) {
        this.dataForm.id = id || 0
        this.visible = true
        this.$nextTick(() => {
          this.$refs['dataForm'].resetFields()
          if (this.dataForm.id) {
            request({
              url: `/order/paymentinfo/info/${this.dataForm.id}`,
              method: 'get'
            }).then(response => {
              if (response && response.code === 0) {
                this.dataForm.orderSn = response.paymentInfo.orderSn
                this.dataForm.orderId = response.paymentInfo.orderId
                this.dataForm.alipayTradeNo = response.paymentInfo.alipayTradeNo
                this.dataForm.totalAmount = response.paymentInfo.totalAmount
                this.dataForm.subject = response.paymentInfo.subject
                this.dataForm.paymentStatus = response.paymentInfo.paymentStatus
                this.dataForm.createTime = response.paymentInfo.createTime
                this.dataForm.confirmTime = response.paymentInfo.confirmTime
                this.dataForm.callbackContent = response.paymentInfo.callbackContent
                this.dataForm.callbackTime = response.paymentInfo.callbackTime
              }
            })
          }
        })
      },
      // 表单提交
      dataFormSubmit () {
        this.$refs['dataForm'].validate((valid) => {
          if (valid) {
            request({
              url: `/order/paymentinfo/${!this.dataForm.id ? 'save' : 'update'}`,
              method: 'post',
              data: {
                'id': this.dataForm.id || undefined,
                'orderSn': this.dataForm.orderSn,
                'orderId': this.dataForm.orderId,
                'alipayTradeNo': this.dataForm.alipayTradeNo,
                'totalAmount': this.dataForm.totalAmount,
                'subject': this.dataForm.subject,
                'paymentStatus': this.dataForm.paymentStatus,
                'createTime': this.dataForm.createTime,
                'confirmTime': this.dataForm.confirmTime,
                'callbackContent': this.dataForm.callbackContent,
                'callbackTime': this.dataForm.callbackTime
              }
            }).then(response => {
              if (response && response.code === 0) {
                this.$modal.msgSuccess('操作成功')
                this.visible = false
                this.$emit('refreshDataList')
              } else {
                this.$modal.msgError(response.msg)
              }
            })
          }
        })
      }
    }
  }
</script>
