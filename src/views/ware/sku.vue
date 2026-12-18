<!--
  商品库存（wms_ware_sku）

  改造点：把内部的 id / 英文字段换成看得懂的信息
    1. 查询条件：skuId 输入框 -> 「商品」下拉（可搜商品名），仓库仍用下拉
    2. 列表：sku_id + sku_name 两列合成「商品」一列（商品名 + #skuId），
       「仓库id」换成仓库名，另外加一列「可用库存 = 库存数 - 锁定库存」
    3. 表头全部中文，去掉没意义的自增 id 列

  说明：一条记录 = 某个 sku 在某个仓库里的库存。库存数由采购入库维护，
  锁定库存由下单锁库存/解锁流程维护，后台手工改要小心（账实不一致）。
-->
<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item label="仓库">
        <el-select v-model="dataForm.wareId" placeholder="全部仓库" clearable style="width: 170px">
          <el-option v-for="ware in wareList" :key="ware.id" :label="ware.name" :value="ware.id"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="商品">
        <el-select v-model="dataForm.skuId" placeholder="全部商品（可搜名称）" filterable clearable style="width: 300px">
          <el-option v-for="sku in skuList" :key="sku.skuId" :label="sku.skuName" :value="sku.skuId">
            <span>{{ sku.skuName }}</span>
            <span class="sku-price">¥{{ money(sku.price) }}</span>
          </el-option>
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button @click="handleSearch()">查询</el-button>
        <el-button v-hasPermi="['ware:waresku:save']" type="primary" @click="addOrUpdateHandle()">新增</el-button>
        <el-button v-hasPermi="['ware:waresku:delete']" type="danger" @click="deleteHandle()"
          :disabled="dataListSelections.length <= 0">批量删除</el-button>
      </el-form-item>
    </el-form>
    <el-table :data="dataList" border v-loading="dataListLoading" @selection-change="selectionChangeHandle"
      style="width: 100%;">
      <el-table-column type="selection" header-align="center" align="center" width="50"></el-table-column>
      <el-table-column header-align="left" align="left" min-width="280" label="商品">
        <template #default="scope">
          <span>{{ skuName(scope.row) }}</span>
          <span class="sku-id">#{{ scope.row.skuId }}</span>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="center" width="130" label="仓库">
        <template #default="scope">{{ wareName(scope.row.wareId) }}</template>
      </el-table-column>
      <el-table-column prop="stock" header-align="center" align="center" width="110" label="库存数"></el-table-column>
      <el-table-column prop="stockLocked" header-align="center" align="center" width="110"
        label="锁定库存"></el-table-column>
      <el-table-column header-align="center" align="center" width="110" label="可用库存">
        <template #default="scope">
          <span :class="available(scope.row) > 0 ? '' : 'stock-zero'">{{ available(scope.row) }}</span>
        </template>
      </el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="150" label="操作">
        <template #default="scope">
          <el-button link type="primary" size="small" @click="addOrUpdateHandle(scope.row.id)">修改</el-button>
          <el-button link type="primary" size="small" @click="deleteHandle(scope.row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination @size-change="sizeChangeHandle" @current-change="currentChangeHandle" :current-page="pageIndex"
      :page-sizes="[10, 20, 50, 100]" :page-size="pageSize" :total="totalPage"
      layout="total, sizes, prev, pager, next, jumper"></el-pagination>
    <!-- 弹窗, 新增 / 修改 -->
    <add-or-update v-if="addOrUpdateVisible" ref="addOrUpdate" @refreshDataList="getDataList"></add-or-update>
  </div>
</template>

<script>
import request from '@/utils/request'
import AddOrUpdate from './waresku-add-or-update'

export default {
  name: 'WareSku',
  data() {
    return {
      wareList: [],
      // 商品字典：下拉选项 + 名称兜底（列表里 sku_name 为空时用它）
      skuList: [],
      dataForm: {
        wareId: '',
        skuId: ''
      },
      dataList: [],
      pageIndex: 1,
      pageSize: 10,
      totalPage: 0,
      dataListLoading: false,
      dataListSelections: [],
      addOrUpdateVisible: false
    }
  },
  components: {
    AddOrUpdate
  },
  created() {
    // 从商品上架页跳过来会带 skuId，直接按这个商品过滤
    if (this.$route.query.skuId) {
      this.dataForm.skuId = this.$route.query.skuId
    }
    this.getWares()
    this.loadSkus()
    this.getDataList()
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
    // 商品字典：826 个商品一次拉回（约 330KB），用来做查询下拉和名称兜底
    loadSkus() {
      return request({
        url: '/product/skuinfo/list',
        method: 'get',
        params: { page: 1, limit: 2000 }
      }).then(response => {
        if (response && response.code === 0 && response.page) {
          this.skuList = response.page.list || []
        }
      }).catch(() => { })
    },
    // 列表里的商品名：优先用库存表里存的 sku_name，没有再查商品字典
    skuName(row) {
      if (row.skuName && row.skuName.trim() !== '') {
        return row.skuName.trim()
      }
      const sku = this.skuList.find(item => String(item.skuId) === String(row.skuId))
      return sku ? (sku.skuName || '').trim() : '（未找到该商品）'
    },
    wareName(wareId) {
      if (!wareId && wareId !== 0) {
        return '-'
      }
      const ware = this.wareList.find(item => String(item.id) === String(wareId))
      return ware ? ware.name : '仓库 ' + wareId
    },
    // 可用库存 = 库存数 - 锁定库存
    available(row) {
      const stock = Number(row.stock || 0)
      const locked = Number(row.stockLocked || 0)
      return stock - locked
    },
    money(value) {
      if (value === null || value === undefined || value === '') {
        return '-'
      }
      return Number(value).toFixed(2)
    },
    handleSearch() {
      this.pageIndex = 1
      this.getDataList()
    },
    // 获取数据列表
    getDataList() {
      this.dataListLoading = true
      request({
        url: '/ware/waresku/list',
        method: 'get',
        params: {
          page: this.pageIndex,
          limit: this.pageSize,
          skuId: this.dataForm.skuId,
          wareId: this.dataForm.wareId
        }
      }).then(response => {
        if (response && response.code === 0) {
          this.dataList = response.page.list
          this.totalPage = response.page.totalCount
        } else {
          this.dataList = []
          this.totalPage = 0
        }
        this.dataListLoading = false
      })
    },
    // 每页数
    sizeChangeHandle(val) {
      this.pageSize = val
      this.pageIndex = 1
      this.getDataList()
    },
    // 当前页
    currentChangeHandle(val) {
      this.pageIndex = val
      this.getDataList()
    },
    // 多选
    selectionChangeHandle(val) {
      this.dataListSelections = val
    },
    // 新增 / 修改
    addOrUpdateHandle(id) {
      this.addOrUpdateVisible = true
      this.$nextTick(() => {
        this.$refs.addOrUpdate.init(id)
      })
    },
    // 删除
    deleteHandle(id) {
      var ids = id
        ? [id]
        : this.dataListSelections.map(item => {
          return item.id
        })
      this.$modal
        .confirm(`确定对[id=${ids.join(',')}]进行[${id ? '删除' : '批量删除'}]操作?`)
        .then(() => {
          request({
            url: '/ware/waresku/delete',
            method: 'post',
            data: ids
          }).then(response => {
            if (response && response.code === 0) {
              this.$modal.msgSuccess('操作成功')
              this.getDataList()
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
.sku-id {
  margin-left: 8px;
  color: #909399;
  font-size: 12px;
}

.sku-price {
  float: right;
  color: #f56c6c;
  font-size: 12px;
}

.stock-zero {
  color: #f56c6c;
  font-weight: 600;
}
</style>
