<!--
  采购单（wms_purchase）

  这一页现在能走完整条采购链路：
    分配（选采购员）-> 领取（采购员领单，状态变「已领取」）-> 完成采购（逐条选成功/失败，成功的直接入库）

  后端对应接口：
    POST /ware/purchase/update    分配采购员（写 assignee_* + status=1）
    POST /ware/purchase/received  领取 -> 采购单 2 已领取，明细 2 正在采购
    POST /ware/purchase/done      完成 -> 明细成功 3 并 addStock 入库 / 失败 4；全成功采购单 3，否则 4

  另外「合并采购需求」时后端会回写总金额和仓库（PurchaseServiceImpl.refreshPurchaseSummary），
  所以这里的「仓库」「总金额」列合并之后就有值了。
-->
<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item label="状态">
        <el-select style="width: 130px" v-model="dataForm.status" placeholder="全部状态" clearable>
          <el-option label="新建" :value="0"></el-option>
          <el-option label="已分配" :value="1"></el-option>
          <el-option label="已领取" :value="2"></el-option>
          <el-option label="已完成" :value="3"></el-option>
          <el-option label="有异常" :value="4"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="关键字">
        <el-input style="width: 150px" v-model="dataForm.key" placeholder="采购单号" clearable></el-input>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
        <el-button
          v-hasPermi="['ware:purchase:save']"
          type="primary"
          @click="addOrUpdateHandle()"
        >新增</el-button>
        <el-button
          v-hasPermi="['ware:purchase:delete']"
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
      style="width: 100%;">
      <el-table-column type="selection" header-align="center" align="center" width="50"></el-table-column>
      <el-table-column prop="id" header-align="center" align="center" width="90" label="采购单号"></el-table-column>
      <el-table-column header-align="center" align="center" width="140" label="采购员">
        <template #default="scope">{{ scope.row.assigneeName || '未分配' }}</template>
      </el-table-column>
      <el-table-column prop="phone" header-align="center" align="center" width="130" label="联系方式">
        <template #default="scope">{{ scope.row.phone || '-' }}</template>
      </el-table-column>
      <el-table-column header-align="center" align="center" width="90" label="优先级">
        <template #default="scope">{{ scope.row.priority === null || scope.row.priority === undefined ? '-' : scope.row.priority }}</template>
      </el-table-column>
      <el-table-column header-align="center" align="center" width="110" label="状态">
        <template #default="scope">
          <el-tag v-if="scope.row.status == 0" type="info">新建</el-tag>
          <el-tag v-if="scope.row.status == 1">已分配</el-tag>
          <el-tag v-if="scope.row.status == 2" type="warning">已领取</el-tag>
          <el-tag v-if="scope.row.status == 3" type="success">已完成</el-tag>
          <el-tag v-if="scope.row.status == 4" type="danger">有异常</el-tag>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="center" width="120" label="仓库">
        <template #default="scope">{{ wareName(scope.row.wareId) }}</template>
      </el-table-column>
      <el-table-column header-align="center" align="center" width="130" label="总金额">
        <template #default="scope">
          <span :class="Number(scope.row.amount) > 0 ? 'amount' : ''">{{ money(scope.row.amount) }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" header-align="center" align="center" width="160" label="创建时间"></el-table-column>
      <el-table-column prop="updateTime" header-align="center" align="center" width="160" label="更新时间"></el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="200" label="操作">
        <template #default="scope">
          <el-button
            link
            type="primary"
            size="small"
            v-if="scope.row.status == 0 || scope.row.status == 1"
            @click="assignToMe(scope.row)">分配</el-button>
          <el-button
            link
            type="primary"
            size="small"
            v-if="scope.row.status == 0 || scope.row.status == 1"
            @click="receivePurchase(scope.row)">领取</el-button>
          <el-button
            link
            type="success"
            size="small"
            v-if="scope.row.status == 2"
            @click="openDoneDialog(scope.row)">完成采购</el-button>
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
      layout="total, sizes, prev, pager, next, jumper"></el-pagination>
    <!-- 弹窗, 新增 / 修改 -->
    <add-or-update v-if="addOrUpdateVisible" ref="addOrUpdate" @refreshDataList="getDataList"></add-or-update>

    <!-- 完成采购：逐条选成功/失败 -->
    <el-dialog title="完成采购（成功即入库）" v-model="doneVisible" width="820px">
      <div class="tip">
        采购单 #{{ donePurchase.id }}：把「成功」的明细数量加到对应仓库的库存里，「失败」的标记为采购失败。
      </div>
      <el-table :data="doneItems" border v-loading="doneLoading" size="small" style="width: 100%">
        <el-table-column header-align="left" align="left" min-width="230" label="商品">
          <template #default="scope">{{ skuName(scope.row.skuId) }}</template>
        </el-table-column>
        <el-table-column prop="skuNum" header-align="center" align="center" width="80" label="数量"></el-table-column>
        <el-table-column header-align="center" align="center" width="120" label="入库仓库">
          <template #default="scope">{{ wareName(scope.row.wareId) }}</template>
        </el-table-column>
        <el-table-column header-align="center" align="center" width="170" label="采购结果">
          <template #default="scope">
            <el-radio-group v-model="scope.row.result">
              <el-radio :label="3">成功</el-radio>
              <el-radio :label="4">失败</el-radio>
            </el-radio-group>
          </template>
        </el-table-column>
        <el-table-column header-align="left" align="left" min-width="170" label="失败原因">
          <template #default="scope">
            <el-input
              v-model="scope.row.reason"
              :disabled="scope.row.result !== 4"
              placeholder="失败时填写"></el-input>
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="doneVisible = false">取 消</el-button>
          <el-button type="primary" :loading="doneSubmitting" @click="submitDone()">确认完成</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import request from '@/utils/request'
import { getInfo } from '@/api/login'
import AddOrUpdate from './purchase-add-or-update'

export default {
  name: 'WarePurchase',
  data() {
    return {
      currentRow: {},
      dataForm: {
        key: '',
        status: ''
      },
      dataList: [],
      pageIndex: 1,
      pageSize: 10,
      totalPage: 0,
      dataListLoading: false,
      dataListSelections: [],
      addOrUpdateVisible: false,
      // 当前登录的后台用户（采购员 = 操作人自己）
      currentUser: {},
      // 仓库 / 商品字典，用来把 ware_id、sku_id 显示成名字
      wareList: [],
      skuList: [],
      // 完成采购
      doneVisible: false,
      doneLoading: false,
      doneSubmitting: false,
      donePurchase: {},
      doneItems: []
    }
  },
  components: {
    AddOrUpdate
  },
  created() {
    this.getDataList()
    this.loadWares()
    this.loadSkus()
    this.loadCurrentUser()
  },
  methods: {
    loadWares() {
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
      request({
        url: '/product/skuinfo/list',
        method: 'get',
        params: { page: 1, limit: 2000 }
      }).then(response => {
        if (response && response.code === 0 && response.page) {
          this.skuList = response.page.list || []
        }
      }).catch(() => {})
    },
    wareName(wareId) {
      if (wareId === null || wareId === undefined || wareId === '') {
        return '-'
      }
      const ware = this.wareList.find(item => String(item.id) === String(wareId))
      return ware ? ware.name : '仓库 ' + wareId
    },
    skuName(skuId) {
      const sku = this.skuList.find(item => String(item.skuId) === String(skuId))
      return sku ? (sku.skuName || '').trim() : '（未找到该商品）'
    },
    money(value) {
      if (value === null || value === undefined || value === '') {
        return '-'
      }
      return '¥' + Number(value).toFixed(2)
    },
    opendrawer(row) {
      this.$modal.msgWarning('采购员已改为自动取当前登录用户，无需选择')
    },
    // 分配采购员：直接用当前登录的后台用户，不再从人员列表里挑
    assignToMe(row) {
      const user = this.currentUser
      if (!user || !user.userId) {
        this.$modal.msgWarning('还没拿到当前登录用户信息，请刷新页面再试')
        return
      }
      const displayName = user.nickName || user.name
      this.$modal
        .confirm(`把采购单 #${row.id} 分配给当前登录用户「${displayName}」？`)
        .then(() => {
          request({
            url: `/ware/purchase/update`,
            method: 'post',
            data: {
              id: row.id,
              assigneeId: user.userId,
              assigneeName: user.name,
              phone: user.phone,
              status: 1
            }
          }).then(response => {
            if (response && response.code === 0) {
              this.$modal.msgSuccess(`已分配给 ${displayName}`)
              this.getDataList()
            } else {
              this.$modal.msgError(response.msg)
            }
          })
        })
        .catch(() => {})
    },
    // 当前登录用户（采购员就是操作人自己）
    loadCurrentUser() {
      getInfo().then(res => {
        if (res && res.user) {
          this.currentUser = {
            userId: res.user.userId,
            name: res.user.userName,
            nickName: res.user.nickName,
            phone: res.user.phonenumber
          }
        }
      }).catch(() => {})
    },
    // 领取采购单：采购单 0/1 -> 2 已领取，其下明细 -> 2 正在采购
    receivePurchase(row) {
      this.$modal.confirm(`确认领取采购单 #${row.id}？领取后状态变为「已领取」，才能做完成采购。`).then(() => {
        request({
          url: '/ware/purchase/received',
          method: 'post',
          data: [row.id]
        }).then(response => {
          if (response && response.code === 0) {
            this.$modal.msgSuccess('领取成功')
            this.getDataList()
          } else {
            this.$modal.msgError(response.msg)
          }
        })
      })
    },
    // 打开完成采购弹窗：拉这张采购单下的明细
    openDoneDialog(row) {
      this.donePurchase = row
      this.doneItems = []
      this.doneVisible = true
      this.doneLoading = true
      request({
        url: '/ware/purchasedetail/list',
        method: 'get',
        params: { page: 1, limit: 200, key: row.id }
      }).then(response => {
        if (response && response.code === 0 && response.page) {
          // key 匹配的是 purchase_id 或 sku_id，这里再按 purchaseId 过滤一次，避免把同 id 的 sku 也带进来
          const items = (response.page.list || []).filter(item => String(item.purchaseId) === String(row.id))
          this.doneItems = items.map(item => ({
            ...item,
            // 默认都算成功，失败的单独改
            result: 3,
            reason: ''
          }))
          if (this.doneItems.length === 0) {
            this.$modal.msgWarning('这张采购单下还没有明细，先去「采购需求」里合并需求')
          }
        }
      }).finally(() => {
        this.doneLoading = false
      })
    },
    submitDone() {
      if (this.doneItems.length === 0) {
        this.$modal.msgWarning('没有可提交的明细')
        return
      }
      const items = this.doneItems.map(item => ({
        itemId: item.id,
        status: item.result,
        reason: item.reason
      }))
      this.doneSubmitting = true
      request({
        url: '/ware/purchase/done',
        method: 'post',
        data: {
          id: this.donePurchase.id,
          items
        }
      }).then(response => {
        if (response && response.code === 0) {
          this.$modal.msgSuccess('采购完成，成功的明细已入库')
          this.doneVisible = false
          this.getDataList()
        } else {
          this.$modal.msgError(response.msg)
        }
      }).finally(() => {
        this.doneSubmitting = false
      })
    },
    // 获取数据列表
    getDataList() {
      this.dataListLoading = true
      request({
        url: '/ware/purchase/list',
        method: 'get',
        params: {
          page: this.pageIndex,
          limit: this.pageSize,
          key: this.dataForm.key,
          status: this.dataForm.status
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
            url: '/ware/purchase/delete',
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
.tip {
  line-height: 1.6;
  color: #909399;
  font-size: 12px;
  margin-bottom: 10px;
}

.amount {
  color: #f56c6c;
  font-weight: 600;
}
</style>
