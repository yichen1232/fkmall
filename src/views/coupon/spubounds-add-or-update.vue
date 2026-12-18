<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    v-model="visible">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" @keyup.enter="dataFormSubmit()" label-width="120px">
    <el-form-item label="spuId" prop="spuId">
      <el-input v-model="dataForm.spuId" placeholder=""></el-input>
    </el-form-item>
    <el-form-item label="成长积分" prop="growBounds">
      <el-input v-model="dataForm.growBounds" placeholder="成长积分"></el-input>
    </el-form-item>
    <el-form-item label="购物积分" prop="buyBounds">
      <el-input v-model="dataForm.buyBounds" placeholder="购物积分"></el-input>
    </el-form-item>
    <!-- [1111（四个状态位，从右到左）;0 - 无优惠，成长积分是否赠送;1 - 无优惠，购物积分是否赠送;2 - 有优惠，成长积分是否赠送;3 - 有优惠，购物积分是否赠送【状态位0：不赠送，1：赠送】] -->
    <el-form-item label="优惠生效情况" prop="work">
      <el-input v-model="dataForm.work" placeholder="优惠生效情况"></el-input>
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
    name: 'SpuboundsAddOrUpdate',
    data () {
      return {
        visible: false,
        dataForm: {
          id: 0,
          spuId: '',
          growBounds: '',
          buyBounds: '',
          work: ''
        },
        dataRule: {
          spuId: [
            { required: true, message: '不能为空', trigger: 'blur' }
          ],
          growBounds: [
            { required: true, message: '成长积分不能为空', trigger: 'blur' }
          ],
          buyBounds: [
            { required: true, message: '购物积分不能为空', trigger: 'blur' }
          ],
          work: [
            { required: true, message: '优惠生效情况[1111（四个状态位，从右到左）;0 - 无优惠，成长积分是否赠送;1 - 无优惠，购物积分是否赠送;2 - 有优惠，成长积分是否赠送;3 - 有优惠，购物积分是否赠送【状态位0：不赠送，1：赠送】]不能为空', trigger: 'blur' }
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
              url: `/coupon/spubounds/info/${this.dataForm.id}`,
              method: 'get'
            }).then(response => {
              if (response && response.code === 0) {
                this.dataForm.spuId = response.spuBounds.spuId
                this.dataForm.growBounds = response.spuBounds.growBounds
                this.dataForm.buyBounds = response.spuBounds.buyBounds
                this.dataForm.work = response.spuBounds.work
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
              url: `/coupon/spubounds/${!this.dataForm.id ? 'save' : 'update'}`,
              method: 'post',
              data: {
                'id': this.dataForm.id || undefined,
                'spuId': this.dataForm.spuId,
                'growBounds': this.dataForm.growBounds,
                'buyBounds': this.dataForm.buyBounds,
                'work': this.dataForm.work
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
