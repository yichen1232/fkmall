<!--
  积分维护（商品 SPU 积分规则，只读页）

-->
<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="handleSearch()" style="padding-left: 20px">
      <el-form-item label="商品品牌">
        <el-select v-model="dataForm.brandId" placeholder="全部品牌" clearable filterable style="width: 220px"
          @change="handleSearch()">
          <el-option v-for="brand in brandList" :key="brand.brandId" :label="brand.name" :value="brand.brandId">
          </el-option>
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleSearch()">查询</el-button>
      </el-form-item>
    </el-form>
    <el-table :data="dataList" border v-loading="dataListLoading" style="width: 100%;">
      <el-table-column prop="id" header-align="center" align="center" width="80" label="id">
      </el-table-column>
      <el-table-column header-align="center" align="left" min-width="240" label="商品">
        <template #default="scope">
          <span>{{ scope.row.spuName }}</span>
          <span class="spu-id">#{{ scope.row.spuId }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="brandName" header-align="center" align="center" width="140" label="品牌">
      </el-table-column>
      <el-table-column prop="growBounds" header-align="center" align="center" label="成长积分">
      </el-table-column>
      <el-table-column prop="buyBounds" header-align="center" align="center" label="购物积分">
      </el-table-column>
      <el-table-column prop="work" header-align="center" align="center" label="优惠生效情况">
        <template #default="scope">
          <el-tooltip :content="workTip" placement="top">
            <span>{{ workBits(scope.row.work) }}</span>
          </el-tooltip>
        </template>
      </el-table-column>
    </el-table>
    <div style="display: flex; justify-content: center; margin-top: 16px">
      <el-pagination @size-change="sizeChangeHandle" @current-change="currentChangeHandle" :current-page="pageIndex"
        :page-sizes="[10, 20, 50, 100]" :page-size="pageSize" :total="totalPage"
        layout="total, sizes, prev, pager, next, jumper">
      </el-pagination>
    </div>
  </div>
</template>

<script>
import request from '@/utils/request'
export default {
  name: 'CouponBounds',
  data() {
    return {
      dataForm: {
        brandId: ''
      },
      brandList: [],
      // spuId -> { spuName, brandId }，商品名和品牌都从商品服务来
      spuMap: {},
      // 全部积分规则（已补上 spuName / brandId / brandName），查询和分页都在本地做
      allRows: [],
      dataList: [],
      workTip: '从右往左四位：bit0 无优惠送成长 / bit1 无优惠送购物 / bit2 有优惠送成长 / bit3 有优惠送购物（1 送，0 不送）',
      pageIndex: 1,
      pageSize: 10,
      totalPage: 0,
      dataListLoading: false
    }
  },
  created() {
    this.init()
  },
  methods: {
    // 先把品牌字典和商品索引准备好，再拉积分规则
    async init() {
      this.dataListLoading = true
      await Promise.all([this.loadBrands(), this.loadSpus()])
      await this.loadBounds()
      this.dataListLoading = false
    },
    // 品牌下拉字典
    loadBrands() {
      return request({
        url: '/product/brand/list',
        method: 'get',
        params: { 'page': 1, 'limit': 500 }
      }).then(response => {
        if (response && response.code === 0 && response.page) {
          this.brandList = response.page.list || []
        }
      }).catch(() => {
        this.brandList = []
      })
    },
    // 商品索引：spuId -> 商品名 + 所属品牌
    loadSpus() {
      return request({
        url: '/product/spuinfo/list',
        method: 'get',
        params: { 'page': 1, 'limit': 1000 }
      }).then(response => {
        if (response && response.code === 0 && response.page && response.page.list) {
          const map = {}
          response.page.list.forEach(spu => {
            map[spu.id] = {
              spuName: (spu.spuName || '').trim(),
              brandId: spu.brandId
            }
          })
          this.spuMap = map
        }
      }).catch(() => {
        this.spuMap = {}
      })
    },
    // 积分规则全量拉回（目前量很小），本地拼商品名/品牌后再做筛选和分页
    loadBounds() {
      return request({
        url: '/coupon/spubounds/list',
        method: 'get',
        params: { 'page': 1, 'limit': 2000 }
      }).then(response => {
        if (response && response.code === 0 && response.page) {
          const brandNameMap = {}
          this.brandList.forEach(brand => {
            brandNameMap[brand.brandId] = brand.name
          })
          this.allRows = (response.page.list || []).map(row => {
            const spu = this.spuMap[row.spuId] || {}
            return {
              ...row,
              spuName: spu.spuName || '（未找到该商品）',
              brandId: spu.brandId,
              brandName: brandNameMap[spu.brandId] || '未知品牌'
            }
          })
        } else {
          this.allRows = []
        }
        this.applyFilter()
      })
    },
    // 按品牌过滤 + 本地分页
    applyFilter() {
      const brandId = this.dataForm.brandId
      const filtered = (brandId === '' || brandId === null || brandId === undefined)
        ? this.allRows
        : this.allRows.filter(row => String(row.brandId) === String(brandId))
      this.totalPage = filtered.length
      const start = (this.pageIndex - 1) * this.pageSize
      this.dataList = filtered.slice(start, start + this.pageSize)
    },
    // 查询：回到第一页再过滤
    handleSearch() {
      this.pageIndex = 1
      this.applyFilter()
    },
    // work 位 -> 四位的二进制字符串，例如 15 -> 1111、3 -> 0011
    workBits(work) {
      if (work === null || work === undefined || work === '') {
        return '-'
      }
      return (Number(work) & 15).toString(2).padStart(4, '0')
    },
    // 每页数
    sizeChangeHandle(val) {
      this.pageSize = val
      this.pageIndex = 1
      this.applyFilter()
    },
    // 当前页
    currentChangeHandle(val) {
      this.pageIndex = val
      this.applyFilter()
    }
  }
}
</script>

<style scoped>
.spu-id {
  margin-left: 8px;
  color: #909399;
  font-size: 12px;
}
</style>