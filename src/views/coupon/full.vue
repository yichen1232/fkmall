<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item>
        <el-input v-model="dataForm.key" placeholder="参数名" clearable></el-input>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
        <el-button v-hasPermi="['coupon:skufullreduction:save']" type="primary" @click="addOrUpdateHandle()">新增</el-button>
        <el-button v-hasPermi="['coupon:skufullreduction:delete']" type="danger" @click="deleteHandle()" :disabled="dataListSelections.length <= 0">批量删除</el-button>
      </el-form-item>
    </el-form>
    <el-table
      :data="dataList"
      border
      v-loading="dataListLoading"
      @selection-change="selectionChangeHandle"
      style="width: 100%;">
      <el-table-column
        type="selection"
        header-align="center"
        align="center"
        width="50">
      </el-table-column>
      <el-table-column
        prop="id"
        header-align="center"
        align="center"
        label="id">
      </el-table-column>
      <!-- 规则表里只有 sku_id，商品名从商品服务查（见下面的 loadSkus） -->
      <el-table-column
        header-align="center"
        align="left"
        min-width="260"
        label="商品">
        <template #default="scope">
          <span>{{ skuName(scope.row.skuId) }}</span>
          <span class="sku-id">#{{ scope.row.skuId }}</span>
        </template>
      </el-table-column>
      <el-table-column
        prop="fullPrice"
        header-align="center"
        align="center"
        label="满多少">
        <template #default="scope">满 ¥{{ money(scope.row.fullPrice) }}</template>
      </el-table-column>
      <el-table-column
        prop="reducePrice"
        header-align="center"
        align="center"
        label="减多少">
        <template #default="scope">减 ¥{{ money(scope.row.reducePrice) }}</template>
      </el-table-column>
      <el-table-column
        prop="addOther"
        header-align="center"
        align="center"
        label="是否参与其他优惠">
        <template #default="scope">
          <el-tag :type="Number(scope.row.addOther) === 1 ? 'success' : 'info'">
            {{ Number(scope.row.addOther) === 1 ? '是' : '否' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column
        fixed="right"
        header-align="center"
        align="center"
        width="150"
        label="操作">
        <template #default="scope">
          <el-button link type="primary" size="small" @click="addOrUpdateHandle(scope.row.id)">修改</el-button>
          <el-button link type="primary" size="small" @click="deleteHandle(scope.row.id)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
      @size-change="sizeChangeHandle"
      @current-change="currentChangeHandle"
      :current-page="pageIndex"
      :page-sizes="[10, 20, 50, 100]"
      :page-size="pageSize"
      :total="totalPage"
      layout="total, sizes, prev, pager, next, jumper">
    </el-pagination>
    <!-- 弹窗, 新增 / 修改 -->
    <add-or-update v-if="addOrUpdateVisible" ref="addOrUpdate" @refreshDataList="getDataList"></add-or-update>
  </div>
</template>

<script>
  import request from '@/utils/request'
  import AddOrUpdate from './skufullreduction-add-or-update'
  export default {
    name: 'CouponFull',
    data () {
      return {
        dataForm: {
          key: ''
        },
        dataList: [],
        // skuId -> skuName，规则表只有 sku_id，商品名去商品服务查一次后缓存
        skuMap: {},
        skuLoaded: false,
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
    created () {
      this.getDataList()
      this.loadSkus()
    },
    methods: {
      // 商品字典：skuId -> skuName（826 个商品一次拉回，约 330KB，之后不再请求）
      loadSkus () {
        if (this.skuLoaded) {
          return Promise.resolve()
        }
        this.skuLoaded = true
        return request({
          url: '/product/skuinfo/list',
          method: 'get',
          params: { 'page': 1, 'limit': 2000 }
        }).then(response => {
          if (response && response.code === 0 && response.page && response.page.list) {
            const map = {}
            response.page.list.forEach(sku => {
              map[sku.skuId] = (sku.skuName || '').trim()
            })
            this.skuMap = map
          }
        }).catch(() => {
          this.skuLoaded = false
        })
      },
      skuName (skuId) {
        return this.skuMap[skuId] || '（未找到该商品）'
      },
      // 300.0000 -> 300、199.9900 -> 199.99
      money (value) {
        if (value === null || value === undefined || value === '') {
          return '-'
        }
        return parseFloat(value)
      },

      // 获取数据列表
      getDataList () {
        this.dataListLoading = true
        request({
          url: '/coupon/skufullreduction/list',
          method: 'get',
          params: {
            'page': this.pageIndex,
            'limit': this.pageSize,
            'key': this.dataForm.key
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
      sizeChangeHandle (val) {
        this.pageSize = val
        this.pageIndex = 1
        this.getDataList()
      },
      // 当前页
      currentChangeHandle (val) {
        this.pageIndex = val
        this.getDataList()
      },
      // 多选
      selectionChangeHandle (val) {
        this.dataListSelections = val
      },
      // 新增 / 修改
      addOrUpdateHandle (id) {
        this.addOrUpdateVisible = true
        this.$nextTick(() => {
          this.$refs.addOrUpdate.init(id)
        })
      },
      // 删除
      deleteHandle (id) {
        var ids = id ? [id] : this.dataListSelections.map(item => {
          return item.id
        })
        this.$modal.confirm(`确定对[id=${ids.join(',')}]进行[${id ? '删除' : '批量删除'}]操作?`).then(() => {
          request({
            url: '/coupon/skufullreduction/delete',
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
</style>
