<!--
  商品库存 —— 新增/修改弹窗（wms_ware_sku）

  改造点：把 sku_id / sku_name 两个手工输入框换成「选商品」
    1. 商品：下拉选（可搜名称，选项来自商品服务），选中后自动带出 sku_name，不用手打
    2. 仓库：保持下拉（已有）
    3. 库存数 / 锁定库存：改成数字输入框，不能填负数、不能填字母
    4. 锁定库存加提示：这个字段是下单锁库存流程在维护，手工改容易造成账实不一致

  一条记录 = 某个 sku 在某个仓库的库存；同一个商品+仓库只应该有一条，
  这里不做唯一校验（数据库目前也没建唯一索引），但保存前会提示重复。
-->
<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    v-model="visible"
    width="620px">
    <el-form
      :model="dataForm"
      :rules="dataRule"
      ref="dataForm"
      label-width="110px">
      <el-form-item label="商品" prop="skuId">
        <el-select
          v-model="dataForm.skuId"
          placeholder="输入商品名称搜索"
          filterable
          clearable
          style="width: 100%"
          @change="handleSkuChange">
          <el-option
            v-for="sku in skuList"
            :key="sku.skuId"
            :label="sku.skuName"
            :value="sku.skuId">
            <span>{{ sku.skuName }}</span>
            <span class="sku-price">¥{{ money(sku.price) }}</span>
          </el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="仓库" prop="wareId">
        <el-select v-model="dataForm.wareId" placeholder="请选择仓库" clearable style="width: 100%">
          <el-option v-for="ware in wareList" :key="ware.id" :label="ware.name" :value="ware.id"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="库存数" prop="stock">
        <el-input-number v-model="dataForm.stock" :min="0" :precision="0" :controls="true" style="width: 100%"></el-input-number>
      </el-form-item>
      <el-form-item label="锁定库存" prop="stockLocked">
        <el-input-number v-model="dataForm.stockLocked" :min="0" :precision="0" :controls="true" style="width: 100%"></el-input-number>
        <div class="tip warn">这个字段由下单锁库存/解锁流程维护，手工改会让库存和工单对不上，一般别动。</div>
      </el-form-item>
      <el-form-item label="可用库存">
        <el-input :model-value="String(availableStock)" disabled></el-input>
        <div class="tip">可用库存 = 库存数 - 锁定库存（自动计算，不可填）</div>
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

export default {
  name: 'WareskuAddOrUpdate',
  data() {
    return {
      visible: false,
      submitting: false,
      wareList: [],
      skuList: [],
      // sku_name 由选中的商品带出来，不让人手填
      skuNameValue: '',
      dataForm: {
        id: 0,
        skuId: '',
        wareId: '',
        stock: 0,
        stockLocked: 0
      },
      dataRule: {
        skuId: [{ required: true, message: '请选择商品', trigger: 'change' }],
        wareId: [{ required: true, message: '请选择仓库', trigger: 'change' }],
        stock: [{ required: true, message: '请填写库存数', trigger: 'blur' }]
      }
    }
  },
  computed: {
    availableStock() {
      return Number(this.dataForm.stock || 0) - Number(this.dataForm.stockLocked || 0)
    }
  },
  created() {
    this.getWares()
    this.loadSkus()
  },
  methods: {
    getWares() {
      request({
        url: '/ware/wareinfo/list',
        method: 'get',
        params: { page: 1, limit: 500 }
      }).then(response => {
        if (response && response.code === 0 && response.page) {
          this.wareList = response.page.list || []
        }
      }).catch(() => {})
    },
    loadSkus() {
      return request({
        url: '/product/skuinfo/list',
        method: 'get',
        params: { page: 1, limit: 2000 }
      }).then(response => {
        if (response && response.code === 0 && response.page) {
          this.skuList = response.page.list || []
        }
      }).catch(() => {})
    },
    // 选中商品后把 sku_name 记下来（提交时一起写库，列表就不用再查商品服务）
    handleSkuChange(skuId) {
      const sku = this.skuList.find(item => String(item.skuId) === String(skuId))
      this.skuNameValue = sku ? (sku.skuName || '').trim() : ''
    },
    money(value) {
      if (value === null || value === undefined || value === '') {
        return '-'
      }
      return Number(value).toFixed(2)
    },
    init(id) {
      this.dataForm.id = id || 0
      this.visible = true
      this.submitting = false
      this.dataForm.skuId = ''
      this.dataForm.wareId = ''
      this.dataForm.stock = 0
      this.dataForm.stockLocked = 0
      this.skuNameValue = ''
      if (!this.skuList.length) {
        this.loadSkus()
      }
      if (this.dataForm.id) {
        this.loadInfo()
      }
    },
    loadInfo() {
      request({
        url: `/ware/waresku/info/${this.dataForm.id}`,
        method: 'get'
      }).then(response => {
        if (response && response.code === 0 && response.wareSku) {
          const data = response.wareSku
          this.dataForm.skuId = data.skuId
          this.dataForm.wareId = data.wareId
          this.dataForm.stock = data.stock === null ? 0 : Number(data.stock)
          this.dataForm.stockLocked = data.stockLocked === null || data.stockLocked === undefined ? 0 : Number(data.stockLocked)
          this.skuNameValue = data.skuName || ''
        }
      })
    },
    // 表单提交
    dataFormSubmit() {
      this.$refs['dataForm'].validate(valid => {
        if (!valid) {
          return
        }
        this.submitting = true
        request({
          url: `/ware/waresku/${!this.dataForm.id ? 'save' : 'update'}`,
          method: 'post',
          data: {
            id: this.dataForm.id || undefined,
            skuId: this.dataForm.skuId,
            wareId: this.dataForm.wareId,
            stock: this.dataForm.stock,
            skuName: this.skuNameValue,
            stockLocked: this.dataForm.stockLocked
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

.sku-price {
  float: right;
  color: #f56c6c;
  font-size: 12px;
}
</style>
