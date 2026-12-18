<!--
  会员价格 —— 新增/修改弹窗（sms_member_price）

  改造点：
    1. 不再手填 sku_id：先选「商品分类」(三级级联)，再选该分类下的「商品」
    2. 会员价格：先只读展示商品的「原价」，再用下拉框选「打几折」自动算出会员价，
       也可以切到「自定义金额」直接填一个价格
    3. 会员等级：下拉选等级名（提交时同时带上 member_level_id 和 member_level_name，
       表里这两个字段都存了）

  数据来源：分类树 / 商品（含价格）来自商品服务，会员等级来自会员服务
  （/product/category/list/tree、/product/skuinfo/list、/member/memberlevel/list）。
-->
<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    v-model="visible"
    width="680px"
  >
    <el-form
      :model="dataForm"
      :rules="dataRule"
      ref="dataForm"
      label-width="130px"
    >
      <el-form-item label="商品分类" prop="catalogId">
        <el-cascader
          v-model="dataForm.catalogId"
          :options="categoryOptions"
          :props="cascaderProps"
          placeholder="请选择商品分类"
          filterable
          clearable
          style="width: 100%"
          @change="handleCategoryChange"
        />
      </el-form-item>
      <el-form-item label="商品" prop="skuId">
        <el-select
          v-model="dataForm.skuId"
          :disabled="!dataForm.catalogId"
          :no-data-text="dataForm.catalogId ? '该分类下没有商品' : '请先选择商品分类'"
          placeholder="请选择商品"
          filterable
          clearable
          style="width: 100%"
          @change="handleSkuChange"
        >
          <el-option
            v-for="sku in skuOptions"
            :key="sku.skuId"
            :label="sku.skuName"
            :value="sku.skuId"
          >
            <span>{{ sku.skuName }}</span>
            <span class="sku-price">¥{{ money(sku.price) }}</span>
          </el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="原价">
        <el-input :model-value="originalPrice === null ? '' : '¥' + originalPrice" placeholder="选择商品后自动带出" disabled />
      </el-form-item>
      <el-form-item label="会员等级" prop="memberLevelId">
        <el-select v-model="dataForm.memberLevelId" placeholder="请选择会员等级" style="width: 100%">
          <el-option
            v-for="level in memberLevels"
            :key="level.id"
            :label="level.name"
            :value="level.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="会员对应价格" prop="memberPrice">
        <div class="price-row">
          <el-select
            v-model="dataForm.discount"
            :disabled="originalPrice === null"
            style="width: 150px"
            @change="handleDiscountChange"
          >
            <el-option
              v-for="discount in discountOptions"
              :key="discount"
              :label="discount + ' 折'"
              :value="discount"
            />
            <el-option label="自定义金额" value="custom" />
          </el-select>
          <el-input-number
            v-model="dataForm.memberPrice"
            :min="0.01"
            :precision="2"
            :step="1"
            :controls="false"
            :disabled="dataForm.discount !== 'custom'"
            placeholder="自定义金额"
            style="width: 180px"
          />
          <span class="price-tip" v-if="originalPrice !== null && dataForm.discount !== 'custom'">
            原价 ¥{{ originalPrice }} × {{ dataForm.discount }} 折
          </span>
        </div>
      </el-form-item>
      <el-form-item label="可否叠加其他优惠" prop="addOther">
        <el-switch
          v-model="dataForm.addOther"
          :active-value="1"
          :inactive-value="0"
          active-text="可叠加"
          inactive-text="不可叠加"
        />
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

// 折扣档位（要加档位直接改这个数组）
const DISCOUNT_OPTIONS = [9.5, 9, 8.5, 8, 7.5, 7, 6.5, 6, 5.5, 5]

export default {
  name: 'MemberpriceAddOrUpdate',
  data() {
    return {
      visible: false,
      dataForm: {
        id: 0,
        // 商品分类（三级 catId）只用于筛选商品，不提交
        catalogId: '',
        skuId: '',
        memberLevelId: '',
        memberPrice: null,
        // 折扣：数字表示几折，'custom' 表示自己填金额
        discount: 9,
        addOther: 1
      },
      dataRule: {
        catalogId: [{ required: true, message: '请选择商品分类', trigger: 'change' }],
        skuId: [{ required: true, message: '请选择商品', trigger: 'change' }],
        memberLevelId: [{ required: true, message: '请选择会员等级', trigger: 'change' }],
        memberPrice: [
          { required: true, message: '请填写会员价格', trigger: 'change' },
          {
            validator: (rule, value, callback) => {
              if (value === null || value === undefined || value === '') {
                return callback()
              }
              if (Number(value) <= 0) {
                return callback(new Error('会员价格必须大于 0'))
              }
              if (this.originalPrice !== null && Number(value) > this.originalPrice) {
                return callback(new Error('会员价格不能高于原价 ¥' + this.originalPrice))
              }
              callback()
            },
            trigger: 'change'
          }
        ]
      },
      discountOptions: DISCOUNT_OPTIONS,
      cascaderProps: {
        value: 'catId',
        label: 'name',
        children: 'children',
        emitPath: false
      },
      skus: [],
      memberLevels: [],
      categoryOptions: [],
      dictLoaded: false
    }
  },
  computed: {
    skuOptions() {
      if (!this.dataForm.catalogId) {
        return []
      }
      return this.skus.filter(sku => String(sku.catalogId) === String(this.dataForm.catalogId))
    },
    currentSku() {
      if (!this.dataForm.skuId) {
        return null
      }
      return this.skus.find(sku => String(sku.skuId) === String(this.dataForm.skuId)) || null
    },
    // 商品原价，没选商品时是 null
    originalPrice() {
      if (!this.currentSku || this.currentSku.price === null || this.currentSku.price === undefined) {
        return null
      }
      return Number(Number(this.currentSku.price).toFixed(2))
    }
  },
  methods: {
    async init(id) {
      this.dataForm.id = id || 0
      this.visible = true
      this.resetForm()
      await this.ensureDict()
      if (this.dataForm.id) {
        this.loadInfo()
      }
    },
    resetForm() {
      this.dataForm.catalogId = ''
      this.dataForm.skuId = ''
      this.dataForm.memberLevelId = ''
      this.dataForm.memberPrice = null
      this.dataForm.discount = 9
      this.dataForm.addOther = 1
    },
    ensureDict() {
      if (this.dictLoaded) {
        return Promise.resolve()
      }
      return Promise.all([this.loadCategoryTree(), this.loadSkus(), this.loadMemberLevels()]).then(
        ([tree, skus, levels]) => {
          this.skus = skus
          this.memberLevels = levels
          this.categoryOptions = this.pruneCategoryTree(tree)
          this.dictLoaded = true
        }
      )
    },
    loadCategoryTree() {
      return request({
        url: '/product/category/list/tree',
        method: 'get'
      }).then(response => (response && response.code === 0 && response.data ? response.data : [])).catch(() => [])
    },
    loadSkus() {
      return request({
        url: '/product/skuinfo/list',
        method: 'get',
        params: { 'page': 1, 'limit': 2000 }
      }).then(response => (response && response.code === 0 && response.page ? response.page.list || [] : [])).catch(() => [])
    },
    loadMemberLevels() {
      return request({
        url: '/member/memberlevel/list',
        method: 'get',
        params: { 'page': 1, 'limit': 200 }
      }).then(response => (response && response.code === 0 && response.page ? response.page.list || [] : [])).catch(() => [])
    },
    // 只保留「下面真的有商品」的分类分支
    pruneCategoryTree(nodes) {
      const catalogIdsWithSku = new Set(this.skus.map(sku => String(sku.catalogId)))
      const walk = list => {
        const result = []
        ;(list || []).forEach(node => {
          if (node.children && node.children.length > 0) {
            const children = walk(node.children)
            if (children.length > 0) {
              result.push({ catId: node.catId, name: node.name, children })
            }
          } else if (catalogIdsWithSku.has(String(node.catId))) {
            result.push({ catId: node.catId, name: node.name })
          }
        })
        return result
      }
      return walk(nodes)
    },
    handleCategoryChange() {
      this.dataForm.skuId = ''
      this.dataForm.memberPrice = null
    },
    // 换商品：按当前折扣重新算会员价
    handleSkuChange() {
      if (this.dataForm.discount !== 'custom') {
        this.calcPriceByDiscount()
      }
    },
    handleDiscountChange(value) {
      if (value === 'custom') {
        return
      }
      this.calcPriceByDiscount()
    },
    calcPriceByDiscount() {
      if (this.originalPrice === null || typeof this.dataForm.discount !== 'number') {
        return
      }
      this.dataForm.memberPrice = Number((this.originalPrice * this.dataForm.discount / 10).toFixed(2))
    },
    loadInfo() {
      request({
        url: `/coupon/memberprice/info/${this.dataForm.id}`,
        method: 'get'
      }).then(response => {
        if (response && response.code === 0 && response.memberPrice) {
          const data = response.memberPrice
          const sku = this.skus.find(item => String(item.skuId) === String(data.skuId))
          this.dataForm.catalogId = sku ? sku.catalogId : ''
          this.dataForm.skuId = data.skuId
          this.dataForm.memberLevelId = data.memberLevelId
          this.dataForm.memberPrice = data.memberPrice === null ? null : Number(data.memberPrice)
          this.dataForm.addOther = data.addOther === null || data.addOther === undefined ? 1 : Number(data.addOther)
          // 反推这条记录是「几折」还是「自定义金额」
          this.dataForm.discount = this.matchDiscount(this.dataForm.memberPrice)
        }
      })
    },
    // 会员价 / 原价 = 折扣；对不上预置档位就算自定义金额
    matchDiscount(price) {
      if (this.originalPrice === null || !price) {
        return 'custom'
      }
      const ratio = Number(price) / this.originalPrice * 10
      const matched = DISCOUNT_OPTIONS.find(discount => Math.abs(discount - ratio) < 0.05)
      return matched === undefined ? 'custom' : matched
    },
    money(value) {
      if (value === null || value === undefined || value === '') {
        return '-'
      }
      return parseFloat(value)
    },
    dataFormSubmit() {
      this.$refs['dataForm'].validate(valid => {
        if (!valid) {
          return
        }
        const level = this.memberLevels.find(item => String(item.id) === String(this.dataForm.memberLevelId))
        request({
          url: `/coupon/memberprice/${!this.dataForm.id ? 'save' : 'update'}`,
          method: 'post',
          data: {
            id: this.dataForm.id || undefined,
            skuId: this.dataForm.skuId,
            memberLevelId: this.dataForm.memberLevelId,
            memberLevelName: level ? level.name : '',
            memberPrice: this.dataForm.memberPrice,
            addOther: this.dataForm.addOther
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
      })
    }
  }
}
</script>

<style scoped>
.price-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.sku-price {
  float: right;
  color: #f56c6c;
  font-size: 12px;
}

.price-tip {
  color: #909399;
  font-size: 12px;
}
</style>
