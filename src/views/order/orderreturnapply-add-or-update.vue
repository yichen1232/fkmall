<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    v-model="visible">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" @keyup.enter="dataFormSubmit()" label-width="120px">
    <el-form-item label="order_id" prop="orderId">
      <el-input v-model="dataForm.orderId" placeholder="order_id"></el-input>
    </el-form-item>
    <el-form-item label="退货商品id" prop="skuId">
      <el-input v-model="dataForm.skuId" placeholder="退货商品id"></el-input>
    </el-form-item>
    <el-form-item label="订单编号" prop="orderSn">
      <el-input v-model="dataForm.orderSn" placeholder="订单编号"></el-input>
    </el-form-item>
    <el-form-item label="申请时间" prop="createTime">
      <el-input v-model="dataForm.createTime" placeholder="申请时间"></el-input>
    </el-form-item>
    <el-form-item label="会员用户名" prop="memberUsername">
      <el-input v-model="dataForm.memberUsername" placeholder="会员用户名"></el-input>
    </el-form-item>
    <el-form-item label="退款金额" prop="returnAmount">
      <el-input v-model="dataForm.returnAmount" placeholder="退款金额"></el-input>
    </el-form-item>
    <el-form-item label="退货人姓名" prop="returnName">
      <el-input v-model="dataForm.returnName" placeholder="退货人姓名"></el-input>
    </el-form-item>
    <el-form-item label="退货人电话" prop="returnPhone">
      <el-input v-model="dataForm.returnPhone" placeholder="退货人电话"></el-input>
    </el-form-item>
    <el-form-item label="申请状态[0->待处理；1->退货中；2->已完成；3->已拒绝]" prop="status">
      <el-input v-model="dataForm.status" placeholder="申请状态[0->待处理；1->退货中；2->已完成；3->已拒绝]"></el-input>
    </el-form-item>
    <el-form-item label="处理时间" prop="handleTime">
      <el-input v-model="dataForm.handleTime" placeholder="处理时间"></el-input>
    </el-form-item>
    <el-form-item label="商品图片" prop="skuImg">
      <el-input v-model="dataForm.skuImg" placeholder="商品图片"></el-input>
    </el-form-item>
    <el-form-item label="商品名称" prop="skuName">
      <el-input v-model="dataForm.skuName" placeholder="商品名称"></el-input>
    </el-form-item>
    <el-form-item label="商品品牌" prop="skuBrand">
      <el-input v-model="dataForm.skuBrand" placeholder="商品品牌"></el-input>
    </el-form-item>
    <el-form-item label="商品销售属性(JSON)" prop="skuAttrsVals">
      <el-input v-model="dataForm.skuAttrsVals" placeholder="商品销售属性(JSON)"></el-input>
    </el-form-item>
    <el-form-item label="退货数量" prop="skuCount">
      <el-input v-model="dataForm.skuCount" placeholder="退货数量"></el-input>
    </el-form-item>
    <el-form-item label="商品单价" prop="skuPrice">
      <el-input v-model="dataForm.skuPrice" placeholder="商品单价"></el-input>
    </el-form-item>
    <el-form-item label="商品实际支付单价" prop="skuRealPrice">
      <el-input v-model="dataForm.skuRealPrice" placeholder="商品实际支付单价"></el-input>
    </el-form-item>
    <el-form-item label="原因" prop="reason">
      <el-input v-model="dataForm.reason" placeholder="原因"></el-input>
    </el-form-item>
    <el-form-item label="描述" prop="description述">
      <el-input v-model="dataForm.description述" placeholder="描述"></el-input>
    </el-form-item>
    <el-form-item label="凭证图片，以逗号隔开" prop="descPics">
      <el-input v-model="dataForm.descPics" placeholder="凭证图片，以逗号隔开"></el-input>
    </el-form-item>
    <el-form-item label="处理备注" prop="handleNote">
      <el-input v-model="dataForm.handleNote" placeholder="处理备注"></el-input>
    </el-form-item>
    <el-form-item label="处理人员" prop="handleMan">
      <el-input v-model="dataForm.handleMan" placeholder="处理人员"></el-input>
    </el-form-item>
    <el-form-item label="收货人" prop="receiveMan">
      <el-input v-model="dataForm.receiveMan" placeholder="收货人"></el-input>
    </el-form-item>
    <el-form-item label="收货时间" prop="receiveTime">
      <el-input v-model="dataForm.receiveTime" placeholder="收货时间"></el-input>
    </el-form-item>
    <el-form-item label="收货备注" prop="receiveNote">
      <el-input v-model="dataForm.receiveNote" placeholder="收货备注"></el-input>
    </el-form-item>
    <el-form-item label="收货电话" prop="receivePhone">
      <el-input v-model="dataForm.receivePhone" placeholder="收货电话"></el-input>
    </el-form-item>
    <el-form-item label="公司收货地址" prop="companyAddress">
      <el-input v-model="dataForm.companyAddress" placeholder="公司收货地址"></el-input>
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
    name: 'OrderOrderreturnapplyAddOrUpdate',
    data () {
      return {
        visible: false,
        dataForm: {
          id: 0,
          orderId: '',
          skuId: '',
          orderSn: '',
          createTime: '',
          memberUsername: '',
          returnAmount: '',
          returnName: '',
          returnPhone: '',
          status: '',
          handleTime: '',
          skuImg: '',
          skuName: '',
          skuBrand: '',
          skuAttrsVals: '',
          skuCount: '',
          skuPrice: '',
          skuRealPrice: '',
          reason: '',
          description述: '',
          descPics: '',
          handleNote: '',
          handleMan: '',
          receiveMan: '',
          receiveTime: '',
          receiveNote: '',
          receivePhone: '',
          companyAddress: ''
        },
        dataRule: {
          orderId: [
            { required: true, message: 'order_id不能为空', trigger: 'blur' }
          ],
          skuId: [
            { required: true, message: '退货商品id不能为空', trigger: 'blur' }
          ],
          orderSn: [
            { required: true, message: '订单编号不能为空', trigger: 'blur' }
          ],
          createTime: [
            { required: true, message: '申请时间不能为空', trigger: 'blur' }
          ],
          memberUsername: [
            { required: true, message: '会员用户名不能为空', trigger: 'blur' }
          ],
          returnAmount: [
            { required: true, message: '退款金额不能为空', trigger: 'blur' }
          ],
          returnName: [
            { required: true, message: '退货人姓名不能为空', trigger: 'blur' }
          ],
          returnPhone: [
            { required: true, message: '退货人电话不能为空', trigger: 'blur' }
          ],
          status: [
            { required: true, message: '申请状态[0->待处理；1->退货中；2->已完成；3->已拒绝]不能为空', trigger: 'blur' }
          ],
          handleTime: [
            { required: true, message: '处理时间不能为空', trigger: 'blur' }
          ],
          skuImg: [
            { required: true, message: '商品图片不能为空', trigger: 'blur' }
          ],
          skuName: [
            { required: true, message: '商品名称不能为空', trigger: 'blur' }
          ],
          skuBrand: [
            { required: true, message: '商品品牌不能为空', trigger: 'blur' }
          ],
          skuAttrsVals: [
            { required: true, message: '商品销售属性(JSON)不能为空', trigger: 'blur' }
          ],
          skuCount: [
            { required: true, message: '退货数量不能为空', trigger: 'blur' }
          ],
          skuPrice: [
            { required: true, message: '商品单价不能为空', trigger: 'blur' }
          ],
          skuRealPrice: [
            { required: true, message: '商品实际支付单价不能为空', trigger: 'blur' }
          ],
          reason: [
            { required: true, message: '原因不能为空', trigger: 'blur' }
          ],
          description述: [
            { required: true, message: '描述不能为空', trigger: 'blur' }
          ],
          descPics: [
            { required: true, message: '凭证图片，以逗号隔开不能为空', trigger: 'blur' }
          ],
          handleNote: [
            { required: true, message: '处理备注不能为空', trigger: 'blur' }
          ],
          handleMan: [
            { required: true, message: '处理人员不能为空', trigger: 'blur' }
          ],
          receiveMan: [
            { required: true, message: '收货人不能为空', trigger: 'blur' }
          ],
          receiveTime: [
            { required: true, message: '收货时间不能为空', trigger: 'blur' }
          ],
          receiveNote: [
            { required: true, message: '收货备注不能为空', trigger: 'blur' }
          ],
          receivePhone: [
            { required: true, message: '收货电话不能为空', trigger: 'blur' }
          ],
          companyAddress: [
            { required: true, message: '公司收货地址不能为空', trigger: 'blur' }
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
              url: `/order/orderreturnapply/info/${this.dataForm.id}`,
              method: 'get'
            }).then(response => {
              if (response && response.code === 0) {
                this.dataForm.orderId = response.orderReturnApply.orderId
                this.dataForm.skuId = response.orderReturnApply.skuId
                this.dataForm.orderSn = response.orderReturnApply.orderSn
                this.dataForm.createTime = response.orderReturnApply.createTime
                this.dataForm.memberUsername = response.orderReturnApply.memberUsername
                this.dataForm.returnAmount = response.orderReturnApply.returnAmount
                this.dataForm.returnName = response.orderReturnApply.returnName
                this.dataForm.returnPhone = response.orderReturnApply.returnPhone
                this.dataForm.status = response.orderReturnApply.status
                this.dataForm.handleTime = response.orderReturnApply.handleTime
                this.dataForm.skuImg = response.orderReturnApply.skuImg
                this.dataForm.skuName = response.orderReturnApply.skuName
                this.dataForm.skuBrand = response.orderReturnApply.skuBrand
                this.dataForm.skuAttrsVals = response.orderReturnApply.skuAttrsVals
                this.dataForm.skuCount = response.orderReturnApply.skuCount
                this.dataForm.skuPrice = response.orderReturnApply.skuPrice
                this.dataForm.skuRealPrice = response.orderReturnApply.skuRealPrice
                this.dataForm.reason = response.orderReturnApply.reason
                this.dataForm.description述 = response.orderReturnApply.description述
                this.dataForm.descPics = response.orderReturnApply.descPics
                this.dataForm.handleNote = response.orderReturnApply.handleNote
                this.dataForm.handleMan = response.orderReturnApply.handleMan
                this.dataForm.receiveMan = response.orderReturnApply.receiveMan
                this.dataForm.receiveTime = response.orderReturnApply.receiveTime
                this.dataForm.receiveNote = response.orderReturnApply.receiveNote
                this.dataForm.receivePhone = response.orderReturnApply.receivePhone
                this.dataForm.companyAddress = response.orderReturnApply.companyAddress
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
              url: `/order/orderreturnapply/${!this.dataForm.id ? 'save' : 'update'}`,
              method: 'post',
              data: {
                'id': this.dataForm.id || undefined,
                'orderId': this.dataForm.orderId,
                'skuId': this.dataForm.skuId,
                'orderSn': this.dataForm.orderSn,
                'createTime': this.dataForm.createTime,
                'memberUsername': this.dataForm.memberUsername,
                'returnAmount': this.dataForm.returnAmount,
                'returnName': this.dataForm.returnName,
                'returnPhone': this.dataForm.returnPhone,
                'status': this.dataForm.status,
                'handleTime': this.dataForm.handleTime,
                'skuImg': this.dataForm.skuImg,
                'skuName': this.dataForm.skuName,
                'skuBrand': this.dataForm.skuBrand,
                'skuAttrsVals': this.dataForm.skuAttrsVals,
                'skuCount': this.dataForm.skuCount,
                'skuPrice': this.dataForm.skuPrice,
                'skuRealPrice': this.dataForm.skuRealPrice,
                'reason': this.dataForm.reason,
                'description述': this.dataForm.description述,
                'descPics': this.dataForm.descPics,
                'handleNote': this.dataForm.handleNote,
                'handleMan': this.dataForm.handleMan,
                'receiveMan': this.dataForm.receiveMan,
                'receiveTime': this.dataForm.receiveTime,
                'receiveNote': this.dataForm.receiveNote,
                'receivePhone': this.dataForm.receivePhone,
                'companyAddress': this.dataForm.companyAddress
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
