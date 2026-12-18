<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    v-model="visible">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" @keyup.enter="dataFormSubmit()" label-width="120px">
    <el-form-item label="优惠券id" prop="couponId">
      <el-input v-model="dataForm.couponId" placeholder="优惠券id"></el-input>
    </el-form-item>
    <el-form-item label="产品分类id" prop="categoryId">
      <el-input v-model="dataForm.categoryId" placeholder="产品分类id"></el-input>
    </el-form-item>
    <el-form-item label="产品分类名称" prop="categoryName">
      <el-input v-model="dataForm.categoryName" placeholder="产品分类名称"></el-input>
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
    name: 'CouponspucategoryrelationAddOrUpdate',
    data () {
      return {
        visible: false,
        dataForm: {
          id: 0,
          couponId: '',
          categoryId: '',
          categoryName: ''
        },
        dataRule: {
          couponId: [
            { required: true, message: '优惠券id不能为空', trigger: 'blur' }
          ],
          categoryId: [
            { required: true, message: '产品分类id不能为空', trigger: 'blur' }
          ],
          categoryName: [
            { required: true, message: '产品分类名称不能为空', trigger: 'blur' }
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
              url: `/coupon/couponspucategoryrelation/info/${this.dataForm.id}`,
              method: 'get'
            }).then(response => {
              if (response && response.code === 0) {
                this.dataForm.couponId = response.couponSpuCategoryRelation.couponId
                this.dataForm.categoryId = response.couponSpuCategoryRelation.categoryId
                this.dataForm.categoryName = response.couponSpuCategoryRelation.categoryName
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
              url: `/coupon/couponspucategoryrelation/${!this.dataForm.id ? 'save' : 'update'}`,
              method: 'post',
              data: {
                'id': this.dataForm.id || undefined,
                'couponId': this.dataForm.couponId,
                'categoryId': this.dataForm.categoryId,
                'categoryName': this.dataForm.categoryName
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
