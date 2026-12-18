<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item>
        <el-input v-model="dataForm.key" placeholder="参数名" clearable></el-input>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
        <el-button v-hasPermi="['coupon:seckillpromotion:save']" type="primary" @click="addOrUpdateHandle()">新增</el-button>
        <el-button v-hasPermi="['coupon:seckillpromotion:delete']" type="danger" @click="deleteHandle()" :disabled="dataListSelections.length <= 0">批量删除</el-button>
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
      <el-table-column
        prop="title"
        header-align="center"
        align="center"
        label="活动标题">
      </el-table-column>
      <el-table-column
        prop="startTime"
        header-align="center"
        align="center"
        label="开始日期"
        width="170">
        <template #default="scope">{{ fmtTime(scope.row.startTime) }}</template>
      </el-table-column>
      <el-table-column
        prop="endTime"
        header-align="center"
        align="center"
        label="结束日期"
        width="170">
        <template #default="scope">{{ fmtTime(scope.row.endTime) }}</template>
      </el-table-column>
      <el-table-column
        prop="status"
        header-align="center"
        align="center"
        label="上下线状态"
        width="110">
        <template #default="scope">
          <el-tag v-if="scope.row.status === 1" type="success">上线</el-tag>
          <el-tag v-else type="info">下线</el-tag>
        </template>
      </el-table-column>
      <el-table-column
        prop="createTime"
        header-align="center"
        align="center"
        label="创建时间"
        width="170">
        <template #default="scope">{{ fmtTime(scope.row.createTime) || '-' }}</template>
      </el-table-column>
      <el-table-column
        prop="userId"
        header-align="center"
        align="center"
        label="创建人"
        width="100">
        <template #default="scope">{{ fmtUser(scope.row.userId) }}</template>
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
  import AddOrUpdate from './seckillpromotion-add-or-update'
  export default {
    name: 'CouponSeckill',
    data () {
      return {
        dataForm: {
          key: ''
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
    created () {
      this.getDataList()
    },
    methods: {
      // 获取数据列表
      getDataList () {
        this.dataListLoading = true
        request({
          url: '/coupon/seckillpromotion/list',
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
      // 后端返回的是 ISO 字符串（2026-12-09T16:00:00.000+00:00），
      // RuoYi 的 parseTime 会把 '-' 换成 '/'、还带时区后缀，解析不可靠，这里自己按本地时区格式化
      fmtTime (value) {
        if (!value) return ''
        const date = new Date(value)
        if (isNaN(date.getTime())) return String(value)
        const pad = (n) => String(n).padStart(2, '0')
        return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
      },
      // 库里只存了 user_id（若依的 sys_user 在另一个库，联不了表），1 = admin
      fmtUser (userId) {
        if (userId === null || userId === undefined || userId === '') return '-'
        return Number(userId) === 1 ? 'admin' : `用户#${userId}`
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
            url: '/coupon/seckillpromotion/delete',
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
