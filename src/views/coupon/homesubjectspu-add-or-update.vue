<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    v-model="visible">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" @keyup.enter="dataFormSubmit()" label-width="120px">
    <el-form-item label="专题名字" prop="name">
      <el-input v-model="dataForm.name" placeholder="专题名字"></el-input>
    </el-form-item>
    <el-form-item label="专题id" prop="subjectId">
      <el-input v-model="dataForm.subjectId" placeholder="专题id"></el-input>
    </el-form-item>
    <el-form-item label="spu_id" prop="spuId">
      <el-input v-model="dataForm.spuId" placeholder="spu_id"></el-input>
    </el-form-item>
    <el-form-item label="排序" prop="sort">
      <el-input v-model="dataForm.sort" placeholder="排序"></el-input>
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
    name: 'CouponHomesubjectspuAddOrUpdate',
    data () {
      return {
        visible: false,
        dataForm: {
          id: 0,
          name: '',
          subjectId: '',
          spuId: '',
          sort: ''
        },
        dataRule: {
          name: [
            { required: true, message: '专题名字不能为空', trigger: 'blur' }
          ],
          subjectId: [
            { required: true, message: '专题id不能为空', trigger: 'blur' }
          ],
          spuId: [
            { required: true, message: 'spu_id不能为空', trigger: 'blur' }
          ],
          sort: [
            { required: true, message: '排序不能为空', trigger: 'blur' }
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
              url: `/coupon/homesubjectspu/info/${this.dataForm.id}`,
              method: 'get'
            }).then(response => {
              if (response && response.code === 0) {
                this.dataForm.name = response.homeSubjectSpu.name
                this.dataForm.subjectId = response.homeSubjectSpu.subjectId
                this.dataForm.spuId = response.homeSubjectSpu.spuId
                this.dataForm.sort = response.homeSubjectSpu.sort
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
              url: `/coupon/homesubjectspu/${!this.dataForm.id ? 'save' : 'update'}`,
              method: 'post',
              data: {
                'id': this.dataForm.id || undefined,
                'name': this.dataForm.name,
                'subjectId': this.dataForm.subjectId,
                'spuId': this.dataForm.spuId,
                'sort': this.dataForm.sort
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
