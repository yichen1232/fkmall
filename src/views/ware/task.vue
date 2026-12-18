<!--
  库存工作单（wms_ware_order_task）

  改造点：把一串 id / 英文字段名换成看得懂的信息
    1. 表头全部中文（order_id -> 订单号，create_time -> 创建时间，ware_id -> 仓库 …）
    2. 仓库 id -> 仓库名（wms_ware_info）
    3. 任务状态 / 付款方式 -> 中文标签（原来是裸数字 0/1/2）
    4. 订单号那一列不再被挤成三行，加了宽度 + 自动换行
    5. 新增「商品明细」列：从 wms_ware_order_task_detail 聚合出「几件 / 几种」，
       鼠标悬停能看到具体是哪些 sku

  说明：这张表本来由下单流程（锁定库存）自动写入，很多时候收货人/地址这些字段是空的，
  空值统一显示「-」，不装作有数据。
-->
<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item>
        <el-input v-model="dataForm.key" placeholder="参数名" clearable></el-input>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
        <el-button v-hasPermi="['ware:wareordertask:save']" type="primary" @click="addOrUpdateHandle()">新增</el-button>
        <el-button v-hasPermi="['ware:wareordertask:delete']" type="danger" @click="deleteHandle()" :disabled="dataListSelections.length <= 0">批量删除</el-button>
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
        width="90"
        label="工单号">
      </el-table-column>
      <el-table-column
        prop="orderSn"
        header-align="center"
        align="left"
        min-width="230"
        label="订单号">
        <template #default="scope">
          <!-- 订单号是 36 位时间戳串，一行放不下；固定按两行显示，比被挤成三行好看 -->
          <div class="order-sn">{{ snLine(scope.row.orderSn, 0) }}</div>
          <div class="order-sn" v-if="snLine(scope.row.orderSn, 1)">{{ snLine(scope.row.orderSn, 1) }}</div>
          <div class="sub-text" v-if="scope.row.orderId">订单ID {{ scope.row.orderId }}</div>
        </template>
      </el-table-column>
      <el-table-column
        prop="consignee"
        header-align="center"
        align="center"
        width="100"
        label="收货人">
        <template #default="scope">{{ scope.row.consignee || '-' }}</template>
      </el-table-column>
      <el-table-column
        prop="consigneeTel"
        header-align="center"
        align="center"
        width="130"
        label="收货人电话">
        <template #default="scope">{{ scope.row.consigneeTel || '-' }}</template>
      </el-table-column>
      <el-table-column
        prop="deliveryAddress"
        header-align="center"
        align="left"
        min-width="200"
        label="配送地址">
        <template #default="scope">{{ scope.row.deliveryAddress || '-' }}</template>
      </el-table-column>
      <el-table-column
        header-align="center"
        align="center"
        width="110"
        label="商品明细">
        <template #default="scope">
          <el-tooltip :content="detailTip(scope.row.id)" placement="top" :disabled="!detailTip(scope.row.id)">
            <span>{{ detailSummary(scope.row.id) }}</span>
          </el-tooltip>
        </template>
      </el-table-column>
      <el-table-column
        header-align="center"
        align="center"
        width="120"
        label="付款方式">
        <template #default="scope">
          <el-tag v-if="Number(scope.row.paymentWay) === 1" type="success">在线付款</el-tag>
          <el-tag v-else-if="Number(scope.row.paymentWay) === 2" type="warning">货到付款</el-tag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column
        header-align="center"
        align="center"
        width="110"
        label="任务状态">
        <template #default="scope">
          <el-tag v-if="Number(scope.row.taskStatus) === 0" type="warning">锁定中</el-tag>
          <el-tag v-else-if="Number(scope.row.taskStatus) === 1" type="info">已解锁</el-tag>
          <el-tag v-else-if="Number(scope.row.taskStatus) === 2" type="success">已扣减</el-tag>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column
        header-align="center"
        align="center"
        width="120"
        label="仓库">
        <template #default="scope">{{ wareName(scope.row.wareId) }}</template>
      </el-table-column>
      <el-table-column
        prop="trackingNo"
        header-align="center"
        align="center"
        width="150"
        label="物流单号">
        <template #default="scope">{{ scope.row.trackingNo || '-' }}</template>
      </el-table-column>
      <el-table-column
        prop="createTime"
        header-align="center"
        align="center"
        width="160"
        label="创建时间">
        <template #default="scope">{{ scope.row.createTime || '-' }}</template>
      </el-table-column>
      <el-table-column
        prop="modifyTime"
        header-align="center"
        align="center"
        width="160"
        label="修改时间">
        <template #default="scope">{{ scope.row.modifyTime || '-' }}</template>
      </el-table-column>
      <el-table-column
        prop="taskComment"
        header-align="center"
        align="left"
        min-width="150"
        label="工作单备注">
        <template #default="scope">{{ scope.row.taskComment || '-' }}</template>
      </el-table-column>
      <el-table-column
        fixed="right"
        header-align="center"
        align="center"
        width="150"
        label="操作">
        <template #default="scope">
          <!--
            单据规则：只有「锁定中」(task_status=0) 的工单可改可删。
            已解锁 / 已扣减 = 已执行/已过账，库存已经按这张单动过了，不允许再改。
            后端 WareOrderTaskController 里也有同样的校验，这里是 UI 上先拦一层。

            注意：disabled 的 button 不触发鼠标事件，原生 title 提示不会显示，
            所以必须用 el-tooltip 包一层 <span>，让鼠标事件落在 span 上。
          -->
          <el-tooltip
            :disabled="isLocked(scope.row)"
            content="已执行/已过账的工单不允许修改"
            placement="top">
            <span class="op-btn-wrap">
              <el-button
                link
                type="primary"
                size="small"
                :disabled="!isLocked(scope.row)"
                @click="addOrUpdateHandle(scope.row.id)">修改</el-button>
            </span>
          </el-tooltip>
          <el-tooltip
            :disabled="isLocked(scope.row)"
            content="已执行/已过账的工单不允许删除"
            placement="top">
            <span class="op-btn-wrap">
              <el-button
                link
                type="danger"
                size="small"
                :disabled="!isLocked(scope.row)"
                @click="deleteHandle(scope.row.id)">删除</el-button>
            </span>
          </el-tooltip>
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
    <add-or-update v-if="addOrUpdateVisible" ref="addOrUpdate" @refreshDataList="reloadAll"></add-or-update>
  </div>
</template>

<script>
  import request from '@/utils/request'
  import AddOrUpdate from './wareordertask-add-or-update'
  export default {
    name: 'WareTask',
    data () {
      return {
        dataForm: {
          key: ''
        },
        dataList: [],
        // wareId -> 仓库名
        wareMap: {},
        // taskId -> { kinds, total, items: [] } 商品明细聚合
        detailMap: {},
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
      this.loadWarehouses()
      this.loadDetails()
      this.getDataList()
    },
    methods: {
      // 仓库字典
      loadWarehouses () {
        return request({
          url: '/ware/wareinfo/list',
          method: 'get',
          params: { 'page': 1, 'limit': 200 }
        }).then(response => {
          if (response && response.code === 0 && response.page && response.page.list) {
            const map = {}
            response.page.list.forEach(item => {
              map[item.id] = item.name
            })
            this.wareMap = map
          }
        }).catch(() => {})
      },
      // 工单明细聚合：一单锁了几个 sku、总共几件
      loadDetails () {
        return request({
          url: '/ware/wareordertaskdetail/list',
          method: 'get',
          params: { 'page': 1, 'limit': 2000 }
        }).then(response => {
          if (response && response.code === 0 && response.page && response.page.list) {
            const map = {}
            response.page.list.forEach(item => {
              const key = item.taskId
              if (!map[key]) {
                map[key] = { kinds: 0, total: 0, items: [] }
              }
              const skuNum = Number(item.skuNum) || 0
              map[key].kinds += 1
              map[key].total += skuNum
              map[key].items.push({
                name: item.skuName || ('skuId ' + item.skuId),
                num: skuNum
              })
            })
            this.detailMap = map
          }
        }).catch(() => {})
      },
      wareName (wareId) {
        if (!wareId) {
          return '-'
        }
        return this.wareMap[wareId] || ('仓库 ' + wareId)
      },
      detailSummary (taskId) {
        const detail = this.detailMap[taskId]
        if (!detail) {
          return '-'
        }
        return detail.total + ' 件 / ' + detail.kinds + ' 种'
      },
      detailTip (taskId) {
        const detail = this.detailMap[taskId]
        if (!detail) {
          return ''
        }
        return detail.items.map(item => item.name + ' × ' + item.num).join('；')
      },
      // 只有「锁定中」的工单才允许改/删（已解锁、已扣减都算已执行/已过账）
      isLocked (row) {
        return Number(row.taskStatus) === 0
      },
      // 订单号按固定长度切行：36 位的串切成 18 + 18，正好两行
      snLine (orderSn, lineIndex) {
        if (!orderSn) {
          return lineIndex === 0 ? '-' : ''
        }
        const size = 18
        return orderSn.slice(lineIndex * size, (lineIndex + 1) * size)
      },
      // 获取数据列表
      getDataList () {
        this.dataListLoading = true
        request({
          url: '/ware/wareordertask/list',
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
      // 弹窗保存后：列表和明细都要重拉（明细可能新增）
      reloadAll () {
        this.loadDetails()
        this.getDataList()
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
            url: '/ware/wareordertask/delete',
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
.order-sn {
  word-break: break-all;
  line-height: 1.5;
  font-variant-numeric: tabular-nums;
  letter-spacing: 0.2px;
}

.sub-text {
  color: #909399;
  font-size: 12px;
}

/* 包住操作按钮，让置灰按钮也能触发 el-tooltip 的 hover */
.op-btn-wrap {
  display: inline-block;
  margin-right: 8px;
  line-height: 1;
}

.op-btn-wrap:last-child {
  margin-right: 0;
}
</style>
