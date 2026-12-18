<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    v-model="visible">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" @keyup.enter="dataFormSubmit()" label-width="120px">
    <el-form-item label="优先级" prop="priority">
      <el-input v-model="dataForm.priority" placeholder="优先级"></el-input>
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
    name: 'PurchaseAddOrUpdate',
    data () {
      return {
        visible: false,
        dataForm: {
          id: 0,
          assigneeId: '',
          assigneeName: '',
          phone: '',
          priority: '',
          status: 0,
          wareId: '',
          amount: '',
          createTime: '',
          updateTime: ''
        },
        dataRule: {
          assigneeId: [
            { required: true, message: '采购人id不能为空', trigger: 'blur' }
          ],
          assigneeName: [
            { required: true, message: '采购人名不能为空', trigger: 'blur' }
          ],
          phone: [
            { required: true, message: '联系方式不能为空', trigger: 'blur' }
          ],
          priority: [
            { required: true, message: '优先级不能为空', trigger: 'blur' }
          ],
          status: [
            { required: true, message: '状态不能为空', trigger: 'blur' }
          ],
          wareId: [
            { required: true, message: '仓库id不能为空', trigger: 'blur' }
          ],
          amount: [
            { required: true, message: '总金额不能为空', trigger: 'blur' }
          ],
          createTime: [
            { required: true, message: '创建日期不能为空', trigger: 'blur' }
          ],
          updateTime: [
            { required: true, message: '更新日期不能为空', trigger: 'blur' }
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
              url: `/ware/purchase/info/${this.dataForm.id}`,
              method: 'get'
            }).then(response => {
              if (response && response.code === 0) {
                this.dataForm.assigneeId = response.purchase.assigneeId
                this.dataForm.assigneeName = response.purchase.assigneeName
                this.dataForm.phone = response.purchase.phone
                this.dataForm.priority = response.purchase.priority
                this.dataForm.status = response.purchase.status
                this.dataForm.wareId = response.purchase.wareId
                this.dataForm.amount = response.purchase.amount
                this.dataForm.createTime = response.purchase.createTime
                this.dataForm.updateTime = response.purchase.updateTime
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
              url: `/ware/purchase/${!this.dataForm.id ? 'save' : 'update'}`,
              method: 'post',
              data: {
                'id': this.dataForm.id || undefined,
                'assigneeId': this.dataForm.assigneeId,
                'assigneeName': this.dataForm.assigneeName,
                'phone': this.dataForm.phone,
                'priority': this.dataForm.priority,
                'status': this.dataForm.status,
                'wareId': this.dataForm.wareId,
                'amount': this.dataForm.amount,
                'createTime': this.dataForm.createTime,
                'updateTime': this.dataForm.updateTime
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
