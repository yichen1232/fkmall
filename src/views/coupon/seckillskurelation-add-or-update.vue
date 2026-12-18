<!--
  秒杀商品 —— 新增/修改弹窗（sms_seckill_sku_relation）

  改造点：
    1. 活动场次：不显示 id，改成「HH:mm ~ HH:mm」（场次开始~结束），
       从「秒杀场次 → 关联商品」进来时该场次是固定的（禁用），独立菜单可下拉选
    2. 商品：先选三级分类、再选商品（可搜索，选项带原价），不再手填 skuId
    3. 秒杀价格：先只读展示原价，用「折扣」下拉自动算（和会员价一个套路），也可以切「自定义金额」
    4. 排序：改成下拉框（第 1 ~ 第 10 位）
-->
<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    append-to-body
    v-model="visible"
    width="700px"
  >
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" label-width="120px">
      <el-form-item label="活动场次" prop="promotionSessionId">
        <el-select
          v-model="dataForm.promotionSessionId"
          :disabled="!!sessionId"
          placeholder="请选择秒杀场次"
          style="width: 100%"
        >
          <el-option
            v-for="s in sessions"
            :key="s.id"
            :label="sessionLabel(s)"
            :value="s.id"
          />
        </el-select>
      </el-form-item>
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
          <el-option v-for="sku in skuOptions" :key="sku.skuId" :label="sku.skuName" :value="sku.skuId">
            <span>{{ sku.skuName }}</span>
            <span class="sku-price">¥{{ money(sku.price) }}</span>
          </el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="原价">
        <el-input :model-value="originalPrice === null ? '' : '¥' + originalPrice" placeholder="选择商品后自动带出" disabled />
      </el-form-item>
      <el-form-item label="秒杀价格" prop="seckillPrice">
        <div class="price-row">
          <el-select
            v-model="dataForm.discount"
            :disabled="originalPrice === null"
            style="width: 150px"
            @change="handleDiscountChange"
          >
            <el-option v-for="d in discountOptions" :key="d" :label="d + ' 折'" :value="d" />
            <el-option label="自定义金额" value="custom" />
          </el-select>
          <el-input-number
            v-model="dataForm.seckillPrice"
            :min="0.01"
            :precision="2"
            :step="1"
            :controls="false"
            :disabled="dataForm.discount !== 'custom'"
            placeholder="自定义金额"
            style="width: 160px"
          />
          <span class="price-tip" v-if="originalPrice !== null && dataForm.discount !== 'custom'">
            原价 ¥{{ originalPrice }} × {{ dataForm.discount }} 折
          </span>
        </div>
      </el-form-item>
      <el-form-item label="秒杀总量" prop="seckillCount">
        <el-input-number v-model="dataForm.seckillCount" :min="1" label="秒杀总量"></el-input-number>
      </el-form-item>
      <el-form-item label="每人限购数量" prop="seckillLimit">
        <el-input-number v-model="dataForm.seckillLimit" :min="1" label="每人限购数量"></el-input-number>
      </el-form-item>
      <el-form-item label="排序" prop="seckillSort">
        <el-select v-model="dataForm.seckillSort" placeholder="请选择排序" style="width: 100%">
          <el-option v-for="n in sortOptions" :key="n" :label="'第 ' + n + ' 位'" :value="n" />
        </el-select>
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
// 排序下拉：第 N 位
const SORT_OPTIONS = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10]

// 分类/商品/场次字典是全局数据，弹窗反复打开时只拉一次
let dictCache = null

export default {
  name: 'CouponSeckillskurelationAddOrUpdate',
  data() {
    return {
      visible: false,
      dataForm: {
        id: 0,
        promotionId: 1,
        promotionSessionId: '',
        catalogId: '',
        skuId: '',
        seckillPrice: null,
        seckillCount: 1,
        seckillLimit: 1,
        seckillSort: 1,
        // 折扣：数字表示几折，'custom' 表示自己填金额
        discount: 8.5
      },
      dataRule: {
        promotionSessionId: [
          { required: true, message: '请选择活动场次', trigger: 'change' }
        ],
        catalogId: [{ required: true, message: '请选择商品分类', trigger: 'change' }],
        skuId: [{ required: true, message: '请选择商品', trigger: 'change' }],
        seckillPrice: [
          { required: true, message: '请填写秒杀价格', trigger: 'change' },
          {
            validator: (rule, value, callback) => {
              if (value === null || value === undefined || value === '') {
                return callback()
              }
              if (Number(value) <= 0) {
                return callback(new Error('秒杀价格必须大于 0'))
              }
              if (this.originalPrice !== null && Number(value) >= this.originalPrice) {
                return callback(new Error('秒杀价格必须低于原价 ¥' + this.originalPrice))
              }
              callback()
            },
            trigger: 'change'
          }
        ],
        seckillCount: [{ required: true, message: '秒杀总量不能为空', trigger: 'blur' }],
        seckillLimit: [{ required: true, message: '每人限购数量不能为空', trigger: 'blur' }],
        seckillSort: [{ required: true, message: '请选择排序', trigger: 'change' }]
      },
      discountOptions: DISCOUNT_OPTIONS,
      sortOptions: SORT_OPTIONS,
      cascaderProps: {
        value: 'catId',
        label: 'name',
        children: 'children',
        emitPath: false
      },
      sessions: [],
      skus: [],
      categoryOptions: [],
      dictLoaded: false
    }
  },
  props: {
    sessionId: {
      type: Number,
      default: 0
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
      // 从场次页进来时默认就是这个场次
      if (this.sessionId) {
        this.dataForm.promotionSessionId = this.sessionId
      }
      await this.ensureDict()
      if (this.dataForm.id) {
        this.loadInfo()
      }
    },
    resetForm() {
      this.dataForm.catalogId = ''
      this.dataForm.skuId = ''
      this.dataForm.seckillPrice = null
      this.dataForm.seckillCount = 1
      this.dataForm.seckillLimit = 1
      this.dataForm.seckillSort = 1
      this.dataForm.discount = 8.5
      this.dataForm.promotionId = 1
    },
    ensureDict() {
      if (this.dictLoaded) {
        return Promise.resolve()
      }
      if (!dictCache) {
        dictCache = Promise.all([this.loadSessions(), this.loadCategoryTree(), this.loadSkus()])
          .then(([sessions, tree, skus]) => {
            const catalogIdsWithSku = new Set(skus.map(sku => String(sku.catalogId)))
            return { sessions, skus, categoryOptions: this.pruneCategoryTree(tree, catalogIdsWithSku) }
          })
          .catch(err => {
            // 失败不缓存，下次打开重试
            dictCache = null
            throw err
          })
      }
      return dictCache.then(dict => {
        this.sessions = dict.sessions
        this.skus = dict.skus
        this.categoryOptions = dict.categoryOptions
        this.dictLoaded = true
      })
    },
    loadSessions() {
      return request({
        url: '/coupon/seckillsession/list',
        method: 'get',
        params: { page: 1, limit: 100 }
      }).then(response => (response && response.code === 0 && response.page ? response.page.list || [] : [])).catch(() => [])
    },
    loadCategoryTree() {
      return request({
        url: '/product/category/list/tree',
        method: 'get'
      }).then(response => (response && response.code === 0 && response.data ? response.data : [])).catch(() => [])
    },
    // 商品列表：product 服务单页最多 1000 条，这里分页把全部商品拉回来
    loadSkus() {
      const pageSize = 1000
      const fetchPage = (page) => request({
        url: '/product/skuinfo/list',
        method: 'get',
        params: { page, limit: pageSize }
      }).then(response => {
        if (response && response.code === 0 && response.page) {
          return {
            list: response.page.list || [],
            total: response.page.totalCount || 0
          }
        }
        return { list: [], total: 0 }
      }).catch(() => ({ list: [], total: 0 }))

      return fetchPage(1).then(first => {
        const all = first.list.slice()
        const pages = Math.ceil(first.total / pageSize)
        if (pages <= 1) {
          return all
        }
        const rest = []
        for (let p = 2; p <= pages; p++) {
          rest.push(fetchPage(p))
        }
        return Promise.all(rest).then(items => {
          items.forEach(item => all.push(...item.list))
          return all
        })
      })
    },
    pruneCategoryTree(nodes, catalogIdsWithSku) {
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
      this.dataForm.seckillPrice = null
    },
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
      this.dataForm.seckillPrice = Number((this.originalPrice * this.dataForm.discount / 10).toFixed(2))
    },
    loadInfo() {
      request({
        url: `/coupon/seckillskurelation/info/${this.dataForm.id}`,
        method: 'get'
      }).then(response => {
        if (response && response.code === 0 && response.seckillSkuRelation) {
          const data = response.seckillSkuRelation
          this.dataForm.promotionId = data.promotionId || 1
          this.dataForm.promotionSessionId = data.promotionSessionId
          this.dataForm.skuId = data.skuId
          // 反查分类：sku 有 catalogId
          const sku = this.skus.find(item => String(item.skuId) === String(data.skuId))
          this.dataForm.catalogId = sku ? sku.catalogId : ''
          this.dataForm.seckillPrice = data.seckillPrice === null || data.seckillPrice === undefined ? null : Number(data.seckillPrice)
          this.dataForm.seckillCount = data.seckillCount
          this.dataForm.seckillLimit = data.seckillLimit
          // 排序如果不在 1..10 里，补一个选项，避免显示空白
          const sort = data.seckillSort === null || data.seckillSort === undefined ? 1 : Number(data.seckillSort)
          if (!this.sortOptions.includes(sort)) {
            this.sortOptions.push(sort)
            this.sortOptions.sort((a, b) => a - b)
          }
          this.dataForm.seckillSort = sort
          // 反推折扣档位
          this.dataForm.discount = this.matchDiscount(this.dataForm.seckillPrice)
        }
      })
    },
    matchDiscount(price) {
      if (this.originalPrice === null || !price) {
        return 'custom'
      }
      const ratio = Number(price) / this.originalPrice * 10
      const matched = DISCOUNT_OPTIONS.find(discount => Math.abs(discount - ratio) < 0.05)
      return matched === undefined ? 'custom' : matched
    },
    money(value) {
      if (value === null || value === undefined || value === '') return '-'
      return parseFloat(value)
    },
    fmtHm(value) {
      const d = new Date(value)
      if (isNaN(d.getTime())) return '-'
      return String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0')
    },
    sessionLabel(s) {
      return this.fmtHm(s.startTime) + ' ~ ' + this.fmtHm(s.endTime)
    },
    // 表单提交
    dataFormSubmit() {
      this.$refs['dataForm'].validate(valid => {
        if (!valid) {
          return
        }
        request({
          url: `/coupon/seckillskurelation/${!this.dataForm.id ? 'save' : 'update'}`,
          method: 'post',
          data: {
            id: this.dataForm.id || undefined,
            promotionId: this.dataForm.promotionId || 1,
            promotionSessionId: this.dataForm.promotionSessionId,
            skuId: this.dataForm.skuId,
            seckillPrice: this.dataForm.seckillPrice,
            seckillCount: this.dataForm.seckillCount,
            seckillLimit: this.dataForm.seckillLimit,
            seckillSort: this.dataForm.seckillSort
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
