<!--
  采购明细 —— 新增/修改弹窗（wms_purchase_detail）

  改造点：
    1. 「采购商品id」手工输入 -> 先选三级分类（省/市/区那套级联的同一套做法，
       只保留真的有商品的分类），再选该分类下的商品（可搜名称，带价格）
    2. 「采购数量」-> 数字输入框：
         · 输入框右侧步进按钮点着加减
         · 鼠标滚轮可以直接微调（±1）
         · 也可以手动键盘输入
         · 左边「常用数量」下拉，一次选 10/20/50/100/200/500 这种整数量
    3. 选中商品时顺手把 sku_price 填成商品当前价格，列表里「采购金额」就不是空了

  数据来源：分类树 / 商品来自商品服务，仓库列表来自 ware 服务。
-->
<template>
  <el-dialog :title="!dataForm.id ? '新增' : '修改'" :close-on-click-modal="false" v-model="visible" width="680px">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" label-width="110px">
      <el-form-item label="商品分类" prop="catalogId">
        <el-cascader v-model="dataForm.catalogId" :options="categoryOptions" :props="cascaderProps"
          placeholder="请选择商品分类（只列有商品的）" filterable clearable style="width: 100%" @change="handleCategoryChange" />
      </el-form-item>
      <el-form-item label="采购商品" prop="skuId">
        <el-select v-model="dataForm.skuId" :disabled="!dataForm.catalogId"
          :no-data-text="dataForm.catalogId ? '该分类下没有商品' : '请先选择商品分类'" placeholder="请选择商品" filterable clearable
          style="width: 100%" @change="handleSkuChange">
          <el-option v-for="sku in skuOptions" :key="sku.skuId" :label="sku.skuName" :value="sku.skuId">
            <span>{{ sku.skuName }}</span>
            <span class="sku-price">¥{{ money(sku.price) }}</span>
          </el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="采购数量" prop="skuNum">
        <div class="num-row">
          <el-select v-model="quickNum" placeholder="常用数量" clearable style="width: 130px" @change="handleQuickNum">
            <el-option v-for="num in quickNums" :key="num" :label="num + ' 件'" :value="num"></el-option>
          </el-select>
          <!-- @wheel.prevent：滚轮在这里调整数量，不滚动页面 -->
          <div class="num-input" @wheel.prevent="handleWheelNum">
            <el-input-number v-model="dataForm.skuNum" :min="1" :max="999999" :step="1" :precision="0"
              controls-position="right" style="width: 100%">
            </el-input-number>
          </div>
        </div>
        <div class="tip">滚轮可直接加减，也可以键盘输入；左边下拉是常用数量快捷选择</div>
      </el-form-item>
      <el-form-item label="仓库" prop="wareId">
        <el-select v-model="dataForm.wareId" placeholder="请选择仓库" clearable style="width: 100%">
          <el-option v-for="ware in wareList" :key="ware.id" :label="ware.name" :value="ware.id"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="采购价" prop="skuPrice">
        <div class="num-row">
          <el-select v-model="priceRatio" :disabled="sellingPrice === null" placeholder="按售价打折" style="width: 150px"
            @change="handleRatioChange">
            <el-option v-for="ratio in ratioOptions" :key="ratio" :label="'按售价 ' + ratioPercent(ratio) + ' 付'"
              :value="ratio">
            </el-option>
            <el-option label="自定义金额" value="custom"></el-option>
          </el-select>
          <div class="num-input">
            <el-input-number v-model="dataForm.skuPrice" :min="0.01"
              :max="sellingPrice === null ? 999999 : sellingPrice" :precision="2" :step="1" :controls="false"
              :disabled="priceRatio !== 'custom'" placeholder="自定义采购价" style="width: 100%">
            </el-input-number>
          </div>
          <el-tag v-if="grossMargin !== null" :type="grossMargin > 0 ? 'success' : 'danger'">
            毛利 {{ grossMargin }}%
          </el-tag>
        </div>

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

// 常用采购数量档位
const QUICK_NUMS = [10, 20, 50, 100, 200, 500, 1000]

// 采购价 = 售价 × 这个折扣（进价占比）。0.7 表示按售价的 7 折进货，毛利 30%
const RATIO_OPTIONS = [0.5, 0.6, 0.65, 0.7, 0.75, 0.8, 0.85, 0.9]

export default {
  name: 'PurchasedetailAddOrUpdate',
  data() {
    return {
      visible: false,
      submitting: false,
      wareList: [],
      skus: [],
      categoryOptions: [],
      dictLoaded: false,
      quickNum: '',
      quickNums: QUICK_NUMS,
      ratioOptions: RATIO_OPTIONS,
      // 采购价与售价的比例；'custom' 表示自己填金额
      priceRatio: 0.7,
      cascaderProps: {
        value: 'catId',
        label: 'name',
        children: 'children',
        emitPath: false
      },
      dataForm: {
        id: 0,
        purchaseId: '',
        catalogId: '',
        skuId: '',
        skuNum: 1,
        skuPrice: '',
        wareId: '',
        status: 0
      },
      dataRule: {
        catalogId: [{ required: true, message: '请选择商品分类', trigger: 'change' }],
        skuId: [{ required: true, message: '请选择采购商品', trigger: 'change' }],
        skuNum: [{ required: true, message: '请填写采购数量', trigger: 'change' }],
        skuPrice: [
          { required: true, message: '请填写采购价', trigger: 'change' },
          {
            // 采购价是成本，必须严格低于售价，否则这单没有利润
            validator: (rule, value, callback) => {
              if (value === null || value === undefined || value === '') {
                return callback()
              }
              if (Number(value) <= 0) {
                return callback(new Error('采购价必须大于 0'))
              }
              const selling = this.sellingPrice
              if (selling !== null && Number(value) >= selling) {
                return callback(new Error('采购价必须低于售价 ¥' + selling.toFixed(2) + '，否则没有利润空间'))
              }
              callback()
            },
            trigger: 'change'
          }
        ],
        wareId: [{ required: true, message: '请选择仓库', trigger: 'change' }]
      }
    }
  },
  computed: {
    skuOptions() {
      if (!this.dataForm.catalogId) {
        return []
      }
      return this.skus.filter(sku => String(sku.catalogId) === String(this.dataForm.catalogId))
    },
    // 选中商品的售价
    sellingPrice() {
      if (!this.dataForm.skuId) {
        return null
      }
      const sku = this.skus.find(item => String(item.skuId) === String(this.dataForm.skuId))
      if (!sku || sku.price === null || sku.price === undefined) {
        return null
      }
      return Number(Number(sku.price).toFixed(2))
    },
    // 毛利率 = (售价 - 采购价) / 售价
    grossMargin() {
      const selling = this.sellingPrice
      const cost = this.dataForm.skuPrice
      if (selling === null || cost === '' || cost === null || cost === undefined) {
        return null
      }
      if (selling <= 0) {
        return null
      }
      return Number(((selling - Number(cost)) / selling * 100).toFixed(1))
    }
  },
  created() {
    this.getWares()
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
      }).catch(() => { })
    },
    ensureDict() {
      if (this.dictLoaded) {
        return Promise.resolve()
      }
      return Promise.all([this.loadCategoryTree(), this.loadSkus()]).then(([tree, skus]) => {
        this.skus = skus
        this.categoryOptions = this.pruneCategoryTree(tree)
        this.dictLoaded = true
      })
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
        params: { page: 1, limit: 2000 }
      }).then(response => (response && response.code === 0 && response.page ? response.page.list || [] : [])).catch(() => [])
    },
    // 只保留「叶子分类下真的有商品」的分支
    pruneCategoryTree(nodes) {
      const catalogIdsWithSku = new Set(this.skus.map(sku => String(sku.catalogId)))
      const walk = list => {
        const result = []
          ; (list || []).forEach(node => {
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
      this.dataForm.skuPrice = ''
      this.priceRatio = 0.7
    },
    // 选商品：按当前折扣算出默认采购价（进价永远低于售价）
    handleSkuChange(skuId) {
      if (!skuId) {
        this.dataForm.skuPrice = ''
        return
      }
      if (this.priceRatio === 'custom') {
        return
      }
      this.calcPriceByRatio()
    },
    // 折扣变化：数字按售价算，custom 让用户自己填
    handleRatioChange(value) {
      if (value === 'custom') {
        return
      }
      this.calcPriceByRatio()
    },
    calcPriceByRatio() {
      if (this.sellingPrice === null || typeof this.priceRatio !== 'number') {
        return
      }
      this.dataForm.skuPrice = Number((this.sellingPrice * this.priceRatio).toFixed(2))
    },
    // 0.7 -> 7折
    ratioPercent(ratio) {
      return Number((ratio * 10).toFixed(2)) + ' 折'
    },
    // 滚轮微调数量（向上滚 +1，向下滚 -1）
    handleWheelNum(event) {
      const step = event.deltaY < 0 ? 1 : -1
      const next = Number(this.dataForm.skuNum || 0) + step
      this.dataForm.skuNum = next < 1 ? 1 : next
    },
    // 常用数量快捷选择
    handleQuickNum(value) {
      if (value) {
        this.dataForm.skuNum = Number(value)
      }
    },
    money(value) {
      if (value === null || value === undefined || value === '') {
        return '-'
      }
      return Number(value).toFixed(2)
    },
    async init(id) {
      this.dataForm.id = id || 0
      this.visible = true
      this.submitting = false
      this.quickNum = ''
      this.dataForm.purchaseId = ''
      this.dataForm.catalogId = ''
      this.dataForm.skuId = ''
      this.dataForm.skuNum = 1
      this.dataForm.skuPrice = ''
      this.priceRatio = 0.7
      this.dataForm.wareId = ''
      this.dataForm.status = 0
      await this.ensureDict()
      if (this.dataForm.id) {
        this.loadInfo()
      }
    },
    loadInfo() {
      request({
        url: `/ware/purchasedetail/info/${this.dataForm.id}`,
        method: 'get'
      }).then(response => {
        if (response && response.code === 0 && response.purchaseDetail) {
          const data = response.purchaseDetail
          const sku = this.skus.find(item => String(item.skuId) === String(data.skuId))
          this.dataForm.catalogId = sku ? sku.catalogId : ''
          this.dataForm.purchaseId = data.purchaseId
          this.dataForm.skuId = data.skuId
          this.dataForm.skuNum = data.skuNum === null || data.skuNum === undefined ? 1 : Number(data.skuNum)
          this.dataForm.skuPrice = data.skuPrice === null ? '' : Number(data.skuPrice)
          this.dataForm.wareId = data.wareId
          this.dataForm.status = data.status === null || data.status === undefined ? 0 : Number(data.status)
          // 反推这条记录当初是「按几折进货」还是「自定义金额」
          this.priceRatio = this.matchRatio(this.dataForm.skuPrice)
        }
      })
    },
    // 采购价 / 售价 = 进价占比；对不上预置档位就算自定义金额
    matchRatio(cost) {
      const selling = this.sellingPrice
      if (selling === null || !cost) {
        return 'custom'
      }
      const ratio = Number(cost) / selling
      const matched = RATIO_OPTIONS.find(item => Math.abs(item - ratio) < 0.005)
      return matched === undefined ? 'custom' : matched
    },
    // 表单提交
    dataFormSubmit() {
      this.$refs['dataForm'].validate(valid => {
        if (!valid) {
          return
        }
        this.submitting = true
        request({
          url: `/ware/purchasedetail/${!this.dataForm.id ? 'save' : 'update'}`,
          method: 'post',
          data: {
            id: this.dataForm.id || undefined,
            // 空串不能直接发给 Long 字段，Jackson 会报反序列化失败，空值就不传
            purchaseId: this.dataForm.purchaseId === '' ? undefined : this.dataForm.purchaseId,
            skuId: this.dataForm.skuId,
            skuNum: this.dataForm.skuNum,
            skuPrice: this.dataForm.skuPrice === '' ? undefined : this.dataForm.skuPrice,
            wareId: this.dataForm.wareId,
            status: this.dataForm.status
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
.num-row {
  display: flex;
  gap: 10px;
  align-items: center;
}

.num-input {
  flex: 1;
}

.tip {
  line-height: 1.6;
  color: #909399;
  font-size: 12px;
}

.sku-price {
  float: right;
  color: #f56c6c;
  font-size: 12px;
}
</style>