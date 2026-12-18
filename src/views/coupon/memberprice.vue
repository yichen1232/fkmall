<!--
  会员价格列表（sms_member_price）

  改造点：
    1. sku_id 列换成「商品名」，不再显示内部 id / 会员等级 id
    2. 增加「原价」列（取自商品服务的 sku price），会员价旁边显示相当于几折
    3. 列表里没有商品名和价格，所以这里也用 /product/skuinfo/list 建一份 skuId -> {名称, 价格} 的缓存
-->
<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item>
        <el-input v-model="dataForm.key" placeholder="参数名" clearable></el-input>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
        <el-button
          v-hasPermi="['coupon:memberprice:save']"
          type="primary"
          @click="addOrUpdateHandle()"
        >新增</el-button>
        <el-button
          v-hasPermi="['coupon:memberprice:delete']"
          type="danger"
          @click="deleteHandle()"
          :disabled="dataListSelections.length <= 0"
        >批量删除</el-button>
      </el-form-item>
    </el-form>
    <el-table
      :data="dataList"
      border
      v-loading="dataListLoading"
      @selection-change="selectionChangeHandle"
      style="width: 100%;"
    >
      <el-table-column type="selection" header-align="center" align="center" width="50"></el-table-column>
      <el-table-column header-align="center" align="left" min-width="260" label="商品">
        <template #default="scope">
          <span>{{ skuName(scope.row.skuId) }}</span>
          <span class="sku-id">#{{ scope.row.skuId }}</span>
        </template>
      </el-table-column>
      <el-table-column
        prop="memberLevelName"
        header-align="center"
        align="center"
        width="120"
        label="会员等级"
      ></el-table-column>
      <el-table-column header-align="center" align="center" width="130" label="原价">
        <template #default="scope">{{ skuPrice(scope.row.skuId) }}</template>
      </el-table-column>
      <el-table-column header-align="center" align="center" width="180" label="会员对应价格">
        <template #default="scope">
          <span class="member-price">¥{{ money(scope.row.memberPrice) }}</span>
          <el-tag v-if="discountText(scope.row)" type="warning" size="small" class="discount-tag">
            {{ discountText(scope.row) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column
        prop="addOther"
        header-align="center"
        align="center"
        width="140"
        label="可否叠加其他优惠"
      >
        <template #default="scope">
          <el-tag type="primary" v-if="Number(scope.row.addOther) === 0">不可叠加优惠</el-tag>
          <el-tag type="success" v-else>可叠加优惠</el-tag>
        </template>
      </el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="150" label="操作">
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
      layout="total, sizes, prev, pager, next, jumper"
    ></el-pagination>
    <!-- 弹窗, 新增 / 修改 -->
    <add-or-update v-if="addOrUpdateVisible" ref="addOrUpdate" @refreshDataList="getDataList"></add-or-update>
  </div>
</template>

<script>
import request from '@/utils/request'
import AddOrUpdate from './memberprice-add-or-update'
export default {
  name: 'CouponMemberPrice',
  data() {
    return {
      dataForm: {
        key: ''
      },
      dataList: [],
      // skuId -> { skuName, price }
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
  created() {
    this.getDataList()
    this.loadSkus()
  },
  methods: {
    // 商品字典（826 个商品一次拉回，约 330KB，之后不再请求）
    loadSkus() {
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
            map[sku.skuId] = {
              skuName: (sku.skuName || '').trim(),
              price: sku.price === null || sku.price === undefined ? null : Number(sku.price)
            }
          })
          this.skuMap = map
        }
      }).catch(() => {
        this.skuLoaded = false
      })
    },
    skuName(skuId) {
      const sku = this.skuMap[skuId]
      return sku ? sku.skuName : '（未找到该商品）'
    },
    skuPrice(skuId) {
      const sku = this.skuMap[skuId]
      if (!sku || sku.price === null) {
        return '-'
      }
      return '¥' + sku.price.toFixed(2)
    },
    // 会员价 / 原价 => 几折
    discountText(row) {
      const sku = this.skuMap[row.skuId]
      if (!sku || !sku.price || row.memberPrice === null || row.memberPrice === undefined) {
        return ''
      }
      const ratio = Number(row.memberPrice) / sku.price * 10
      if (!isFinite(ratio)) {
        return ''
      }
      return ratio.toFixed(1).replace(/\.0$/, '') + '折'
    },
    money(value) {
      if (value === null || value === undefined || value === '') {
        return '-'
      }
      return Number(value).toFixed(2)
    },
    // 获取数据列表
    getDataList() {
      this.dataListLoading = true
      request({
        url: '/coupon/memberprice/list',
        method: 'get',
        params: {
          page: this.pageIndex,
          limit: this.pageSize,
          key: this.dataForm.key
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
        .confirm(
          `确定对[id=${ids.join(',')}]进行[${id ? '删除' : '批量删除'}]操作?`
        )
        .then(() => {
          request({
            url: '/coupon/memberprice/delete',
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

.member-price {
  color: #f56c6c;
  font-weight: 600;
}

.discount-tag {
  margin-left: 6px;
}
</style>
