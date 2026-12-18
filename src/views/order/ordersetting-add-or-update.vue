<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    v-model="visible">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" @keyup.enter="dataFormSubmit()" label-width="120px">
    <el-form-item label="秒杀订单超时关闭时间(分)" prop="flashOrderOvertime">
      <el-input v-model="dataForm.flashOrderOvertime" placeholder="秒杀订单超时关闭时间(分)"></el-input>
    </el-form-item>
    <el-form-item label="正常订单超时时间(分)" prop="normalOrderOvertime">
      <el-input v-model="dataForm.normalOrderOvertime" placeholder="正常订单超时时间(分)"></el-input>
    </el-form-item>
    <el-form-item label="发货后自动确认收货时间（天）" prop="confirmOvertime">
      <el-input v-model="dataForm.confirmOvertime" placeholder="发货后自动确认收货时间（天）"></el-input>
    </el-form-item>
    <el-form-item label="自动完成交易时间，不能申请退货（天）" prop="finishOvertime">
      <el-input v-model="dataForm.finishOvertime" placeholder="自动完成交易时间，不能申请退货（天）"></el-input>
    </el-form-item>
    <el-form-item label="订单完成后自动好评时间（天）" prop="commentOvertime">
      <el-input v-model="dataForm.commentOvertime" placeholder="订单完成后自动好评时间（天）"></el-input>
    </el-form-item>
    <el-form-item label="会员等级【0-不限会员等级，全部通用；其他-对应的其他会员等级】" prop="memberLevel">
      <el-input v-model="dataForm.memberLevel" placeholder="会员等级【0-不限会员等级，全部通用；其他-对应的其他会员等级】"></el-input>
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
    name: 'OrderOrdersettingAddOrUpdate',
    data () {
      return {
        visible: false,
        dataForm: {
          id: 0,
          flashOrderOvertime: '',
          normalOrderOvertime: '',
          confirmOvertime: '',
          finishOvertime: '',
          commentOvertime: '',
          memberLevel: ''
        },
        dataRule: {
          flashOrderOvertime: [
            { required: true, message: '秒杀订单超时关闭时间(分)不能为空', trigger: 'blur' }
          ],
          normalOrderOvertime: [
            { required: true, message: '正常订单超时时间(分)不能为空', trigger: 'blur' }
          ],
          confirmOvertime: [
            { required: true, message: '发货后自动确认收货时间（天）不能为空', trigger: 'blur' }
          ],
          finishOvertime: [
            { required: true, message: '自动完成交易时间，不能申请退货（天）不能为空', trigger: 'blur' }
          ],
          commentOvertime: [
            { required: true, message: '订单完成后自动好评时间（天）不能为空', trigger: 'blur' }
          ],
          memberLevel: [
            { required: true, message: '会员等级【0-不限会员等级，全部通用；其他-对应的其他会员等级】不能为空', trigger: 'blur' }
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
              url: `/order/ordersetting/info/${this.dataForm.id}`,
              method: 'get'
            }).then(response => {
              if (response && response.code === 0) {
                this.dataForm.flashOrderOvertime = response.orderSetting.flashOrderOvertime
                this.dataForm.normalOrderOvertime = response.orderSetting.normalOrderOvertime
                this.dataForm.confirmOvertime = response.orderSetting.confirmOvertime
                this.dataForm.finishOvertime = response.orderSetting.finishOvertime
                this.dataForm.commentOvertime = response.orderSetting.commentOvertime
                this.dataForm.memberLevel = response.orderSetting.memberLevel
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
              url: `/order/ordersetting/${!this.dataForm.id ? 'save' : 'update'}`,
              method: 'post',
              data: {
                'id': this.dataForm.id || undefined,
                'flashOrderOvertime': this.dataForm.flashOrderOvertime,
                'normalOrderOvertime': this.dataForm.normalOrderOvertime,
                'confirmOvertime': this.dataForm.confirmOvertime,
                'finishOvertime': this.dataForm.finishOvertime,
                'commentOvertime': this.dataForm.commentOvertime,
                'memberLevel': this.dataForm.memberLevel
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
