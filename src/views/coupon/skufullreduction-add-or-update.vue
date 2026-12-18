<!--
  满减折扣 —— 新增/修改弹窗（sms_sku_full_reduction）

  改造点：
    1. 不再手填 sku_id：先选「商品分类」(三级分类级联)，再选该分类下的「商品」(下拉、可搜索)
    2. 「满多少 / 减多少」改成下拉框（预置档位），避免填错金额格式
    3. 「是否参与其他优惠」改成单选：是(1) / 否(0)

  说明：满减规则是挂在 sku 上的，而 coupon 服务只有 sku_id，没有分类和商品名，
  所以分类树和商品列表都来自商品服务（/product/category/list/tree、/product/skuinfo/list），
  分类树只保留「下面真的有商品」的分支，免得在 1400 多个分类里瞎找。
-->
<template>
  <div class="mod-config">
    <el-dialog :title="!dataForm.id ? '新增' : '修改'" :close-on-click-modal="false" v-model="visible"
      :append-to-body="true" width="640px">
      <el-form :model="dataForm" :rules="dataRule" ref="dataForm" label-width="130px">
        <el-form-item label="商品分类" prop="catalogId">
          <el-cascader v-model="dataForm.catalogId" :options="categoryOptions" :props="cascaderProps"
            placeholder="请选择商品分类" filterable clearable style="width: 100%" @change="handleCategoryChange" />
        </el-form-item>
        <el-form-item label="商品" prop="skuId">
          <el-select v-model="dataForm.skuId" :disabled="!dataForm.catalogId"
            :no-data-text="dataForm.catalogId ? '该分类下没有商品' : '请先选择商品分类'" placeholder="请选择商品" filterable clearable
            style="width: 100%">
            <el-option v-for="sku in skuOptions" :key="sku.skuId" :label="sku.skuName" :value="sku.skuId">
              <span>{{ sku.skuName }}</span>
              <span class="sku-price">¥{{ sku.price }}</span>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="满多少" prop="fullPrice">
          <el-select v-model="dataForm.fullPrice" placeholder="请选择或输入满减门槛" filterable allow-create default-first-option
            style="width: 100%">
            <el-option v-for="value in fullPriceOptions" :key="value" :label="'满 ¥' + value" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item label="减多少" prop="reducePrice">
          <el-select v-model="dataForm.reducePrice" placeholder="请选择或输入减免金额" filterable allow-create
            default-first-option style="width: 100%">
            <el-option v-for="value in reducePriceOptions" :key="value" :label="'减 ¥' + value" :value="value" />
          </el-select>
        </el-form-item>
        <el-form-item label="是否参与其他优惠" prop="addOther">
          <el-radio-group v-model="dataForm.addOther">
            <el-radio :label="1">是</el-radio>
            <el-radio :label="0">否</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="visible = false">取消</el-button>
          <el-button type="primary" @click="dataFormSubmit()">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import request from '@/utils/request'

// 满减档位预置（要加档位直接改这两个数组）
const FULL_PRICE_OPTIONS = [10, 20, 30, 50, 100, 200, 300, 500, 1000, 2000]
const REDUCE_PRICE_OPTIONS = [5, 10, 20, 30, 50, 100, 200, 500]

export default {
  name: 'SkufullreductionAddOrUpdate',
  data() {
    return {
      visible: false,
      dataForm: {
        id: 0,
        // 商品分类（三级 catId）只用于筛选商品，不提交给后端
        catalogId: '',
        skuId: '',
        fullPrice: '',
        reducePrice: '',
        addOther: 1
      },
      dataRule: {
        catalogId: [{ required: true, message: '请选择商品分类', trigger: 'change' }],
        skuId: [{ required: true, message: '请选择商品', trigger: 'change' }],
        fullPrice: [{ required: true, message: '请选择满减门槛', trigger: 'change' }],
        fullPrice: [
          { required: true, message: '请选择或输入满减门槛', trigger: 'change' },
          {
            validator: (rule, value, callback) => {
              const num = Number(value)
              if (!value && value !== 0) return callback()
              if (isNaN(num) || num <= 0) return callback(new Error('请输入有效的金额'))
              callback()
            }, trigger: 'change'
          }
        ],
        reducePrice: [
          { required: true, message: '请选择或输入减免金额', trigger: 'change' },
          {
            validator: (rule, value, callback) => {
              const num = Number(value)
              if (!value && value !== 0) return callback()
              if (isNaN(num) || num < 1 || num > 100) return callback(new Error('减免金额需在 1 ~ 100 之间'))
              callback()
            }, trigger: 'change'
          }
        ],
        addOther: [{ required: true, message: '请选择是否参与其他优惠', trigger: 'change' }]
      },
      fullPriceOptions: FULL_PRICE_OPTIONS,
      reducePriceOptions: REDUCE_PRICE_OPTIONS,
      cascaderProps: {
        value: 'catId',
        label: 'name',
        children: 'children',
        // 只取最后选中的那一级的 catId，不要父子路径数组
        emitPath: false
      },
      skus: [],
      categoryOptions: [],
      dictLoaded: false
    }
  },
  computed: {
    // 当前分类下的商品
    skuOptions() {
      if (!this.dataForm.catalogId) {
        return []
      }
      return this.skus.filter(sku => String(sku.catalogId) === String(this.dataForm.catalogId))
    }
  },
  methods: {
    async init(id) {
      this.dataForm.id = id || 0
      this.visible = true
      this.resetForm()
      // 字典只拉一次，后面反复打开弹窗不再请求
      await this.ensureDict()
      if (this.dataForm.id) {
        this.loadInfo()
      }
    },
    resetForm() {
      this.dataForm.catalogId = ''
      this.dataForm.skuId = ''
      this.dataForm.fullPrice = ''
      this.dataForm.reducePrice = ''
      this.dataForm.addOther = 1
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
    // 分类树（三级）
    loadCategoryTree() {
      return request({
        url: '/product/category/list/tree',
        method: 'get'
      }).then(response => {
        if (response && response.code === 0 && response.data) {
          return response.data
        }
        return []
      }).catch(() => [])
    },
    // 商品（拿 skuId / skuName / catalogId / price）
    loadSkus() {
      return request({
        url: '/product/skuinfo/list',
        method: 'get',
        params: { 'page': 1, 'limit': 2000 }
      }).then(response => {
        if (response && response.code === 0 && response.page && response.page.list) {
          return response.page.list
        }
        return []
      }).catch(() => [])
    },
    // 只保留「叶子分类下真的有商品」的分支，把没有商品的分类剪掉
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
    // 换分类后清掉已选商品
    handleCategoryChange() {
      this.dataForm.skuId = ''
    },
    loadInfo() {
      request({
        url: `/coupon/skufullreduction/info/${this.dataForm.id}`,
        method: 'get'
      }).then(response => {
        if (response && response.code === 0 && response.skuFullReduction) {
          const data = response.skuFullReduction
          const sku = this.skus.find(item => String(item.skuId) === String(data.skuId))
          this.dataForm.catalogId = sku ? sku.catalogId : ''
          this.dataForm.skuId = data.skuId
          // 历史数据可能不在预置档位里，补进选项，否则下拉框会显示空白
          this.dataForm.fullPrice = data.fullPrice === null || data.fullPrice === undefined
            ? '' : Number(data.fullPrice)
          this.dataForm.reducePrice = data.reducePrice === null || data.reducePrice === undefined
            ? '' : Number(data.reducePrice)
          this.dataForm.addOther = data.addOther === null || data.addOther === undefined
            ? 1 : Number(data.addOther)
          this.mergeOption(this.fullPriceOptions, this.dataForm.fullPrice)
          this.mergeOption(this.reducePriceOptions, this.dataForm.reducePrice)
        }
      })
    },
    // 老数据的金额如果不在预置档位里，补一个选项
    mergeOption(options, value) {
      if (value !== '' && value !== null && !options.includes(value)) {
        options.push(value)
        options.sort((a, b) => a - b)
      }
    },
    // 表单提交
    dataFormSubmit() {
      this.$refs['dataForm'].validate(valid => {
        if (!valid) {
          return
        }
        request({
          url: `/coupon/skufullreduction/${!this.dataForm.id ? 'save' : 'update'}`,
          method: 'post',
          data: {
            id: this.dataForm.id || undefined,
            skuId: this.dataForm.skuId,
            fullPrice: Number(this.dataForm.fullPrice),
            reducePrice: Number(this.dataForm.reducePrice),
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
.sku-price {
  float: right;
  color: #f56c6c;
  font-size: 12px;
}
</style>