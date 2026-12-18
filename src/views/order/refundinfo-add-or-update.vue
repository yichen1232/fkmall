<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    v-model="visible">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" @keyup.enter="dataFormSubmit()" label-width="120px">
    <el-form-item label="退款的订单" prop="orderReturnId">
      <el-input v-model="dataForm.orderReturnId" placeholder="退款的订单"></el-input>
    </el-form-item>
    <el-form-item label="退款金额" prop="refund">
      <el-input v-model="dataForm.refund" placeholder="退款金额"></el-input>
    </el-form-item>
    <el-form-item label="退款交易流水号" prop="refundSn">
      <el-input v-model="dataForm.refundSn" placeholder="退款交易流水号"></el-input>
    </el-form-item>
    <el-form-item label="退款状态" prop="refundStatus">
      <el-input v-model="dataForm.refundStatus" placeholder="退款状态"></el-input>
    </el-form-item>
    <el-form-item label="退款渠道[1-支付宝，2-微信，3-银联，4-汇款]" prop="refundChannel">
      <el-input v-model="dataForm.refundChannel" placeholder="退款渠道[1-支付宝，2-微信，3-银联，4-汇款]"></el-input>
    </el-form-item>
    <el-form-item label="" prop="refundContent">
      <el-input v-model="dataForm.refundContent" placeholder=""></el-input>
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
    name: 'OrderRefundinfoAddOrUpdate',
    data () {
      return {
        visible: false,
        dataForm: {
          id: 0,
          orderReturnId: '',
          refund: '',
          refundSn: '',
          refundStatus: '',
          refundChannel: '',
          refundContent: ''
        },
        dataRule: {
          orderReturnId: [
            { required: true, message: '退款的订单不能为空', trigger: 'blur' }
          ],
          refund: [
            { required: true, message: '退款金额不能为空', trigger: 'blur' }
          ],
          refundSn: [
            { required: true, message: '退款交易流水号不能为空', trigger: 'blur' }
          ],
          refundStatus: [
            { required: true, message: '退款状态不能为空', trigger: 'blur' }
          ],
          refundChannel: [
            { required: true, message: '退款渠道[1-支付宝，2-微信，3-银联，4-汇款]不能为空', trigger: 'blur' }
          ],
          refundContent: [
            { required: true, message: '不能为空', trigger: 'blur' }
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
              url: `/order/refundinfo/info/${this.dataForm.id}`,
              method: 'get'
            }).then(response => {
              if (response && response.code === 0) {
                this.dataForm.orderReturnId = response.refundInfo.orderReturnId
                this.dataForm.refund = response.refundInfo.refund
                this.dataForm.refundSn = response.refundInfo.refundSn
                this.dataForm.refundStatus = response.refundInfo.refundStatus
                this.dataForm.refundChannel = response.refundInfo.refundChannel
                this.dataForm.refundContent = response.refundInfo.refundContent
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
              url: `/order/refundinfo/${!this.dataForm.id ? 'save' : 'update'}`,
              method: 'post',
              data: {
                'id': this.dataForm.id || undefined,
                'orderReturnId': this.dataForm.orderReturnId,
                'refund': this.dataForm.refund,
                'refundSn': this.dataForm.refundSn,
                'refundStatus': this.dataForm.refundStatus,
                'refundChannel': this.dataForm.refundChannel,
                'refundContent': this.dataForm.refundContent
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
