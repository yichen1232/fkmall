<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item>
        <el-input v-model="dataForm.key" placeholder="参数名" clearable></el-input>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
        <el-button
          v-hasPermi="['coupon:seckillsession:save']"
          type="primary"
          @click="addOrUpdateHandle()"
        >新增</el-button>
        <el-button
          v-hasPermi="['coupon:seckillsession:delete']"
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
      <el-table-column prop="id" header-align="center" align="center" label="id"></el-table-column>
      <el-table-column prop="name" header-align="center" align="center" label="场次名称"></el-table-column>
      <el-table-column header-align="center" align="center" label="每日开始时间">
        <template #default="scope">{{ fmtHm(scope.row.startTime) }}</template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="每日结束时间">
        <template #default="scope">{{ fmtEnd(scope.row) }}</template>
      </el-table-column>
      <el-table-column prop="status" header-align="center" align="center" label="启用状态">
        <template #default="scope">
          <el-button
            link
            :type="scope.row.status === 1 ? 'success' : 'info'"
            size="small"
            @click="statusHandle(scope.row)"
          >{{ scope.row.status === 1 ? "启用" : "关闭" }}</el-button>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="创建时间">
        <template #default="scope">{{ fmtTime(scope.row.createTime) }}</template>
      </el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="150" label="操作">
        <template #default="scope">
          <el-button link type="primary" size="small" @click="relationProduct(scope.row.id)">关联商品</el-button>
          <br/>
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
    <add-or-update v-if="addOrUpdateVisible" ref="addOrUpdate" @refreshDataList="handleRefresh"></add-or-update>
    <div>
      <el-dialog
        append-to-body
        :close-on-click-modal="false"
        v-model="visible"
        title="关联秒杀商品"
        width="60%"
      >
        <seckillsku-relation ref="seckillskuRelation" :sessionId="currentId"></seckillsku-relation>
      </el-dialog>
    </div>
  </div>
</template>

<script>
import request from '@/utils/request'
import AddOrUpdate from "./seckillsession-add-or-update";
import SeckillskuRelation from "./seckillskurelation";
export default {
  name: 'CouponSeckillSession',
  data() {
    return {
      dataForm: {
        key: ""
      },
      dataList: [],
      pageIndex: 1,
      pageSize: 10,
      totalPage: 0,
      dataListLoading: false,
      dataListSelections: [],
      addOrUpdateVisible: false,
      visible: false,
      currentId: 0
    };
  },
  components: {
    AddOrUpdate,
    SeckillskuRelation
  },
  created() {
    this.getDataList();
  },
  methods: {
    // 获取数据列表
    getDataList() {
      this.dataListLoading = true;
      request({
        url: "/coupon/seckillsession/list",
        method: "get",
        params: {
          page: this.pageIndex,
          limit: this.pageSize,
          key: this.dataForm.key
        }
      }).then(response => {
        if (response && response.code === 0) {
          // 场次是按「每天的几点」排序的：接口按 id 返回，这里按开始时间（时分）升序再展示
          const list = (response.page.list || []).slice();
          list.sort((a, b) => this.minutesOfDay(a.startTime) - this.minutesOfDay(b.startTime));
          this.dataList = list;
          this.totalPage = response.page.totalCount;
        } else {
          this.dataList = [];
          this.totalPage = 0;
        }
        this.dataListLoading = false;
      });
    },
    minutesOfDay(value) {
      const d = new Date(value);
      if (isNaN(d.getTime())) return 0;
      return d.getHours() * 60 + d.getMinutes();
    },
    // 2026-12-06T00:00:00.000+00:00 → 08:00（按浏览器本地时区，东八区即库里的 08:00）
    fmtHm(value) {
      if (!value) return '-';
      const d = new Date(value);
      if (isNaN(d.getTime())) return '-';
      return String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0');
    },
    fmtTime(value) {
      if (!value) return '-';
      const d = new Date(value);
      if (isNaN(d.getTime())) return '-';
      const p = (n) => String(n).padStart(2, '0');
      return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`;
    },
    // 结束时间跨天了就在前面标「次日」
    fmtEnd(row) {
      if (!row || !row.endTime) return '-';
      const text = this.fmtHm(row.endTime);
      const s = new Date(row.startTime);
      const e = new Date(row.endTime);
      if (!isNaN(s.getTime()) && !isNaN(e.getTime()) && s.toDateString() !== e.toDateString()) {
        return '次日 ' + text;
      }
      return text;
    },
    // 保存/删除后重新链一次：每场的「结束时间 = 下一场开始」，最后一场 = 次日第一场开始
    handleRefresh() {
      this.rechainEndTimes().finally(() => this.getDataList());
    },
    rechainEndTimes() {
      return request({
        url: '/coupon/seckillsession/list',
        method: 'get',
        params: { page: 1, limit: 1000 }
      }).then(response => {
        const list = (response && response.code === 0 && response.page) ? response.page.list || [] : [];
        if (list.length < 2) return;
        const sorted = list.slice().sort((a, b) => this.minutesOfDay(a.startTime) - this.minutesOfDay(b.startTime));
        const tasks = [];
        for (let i = 0; i < sorted.length; i++) {
          const cur = sorted[i];
          const next = sorted[(i + 1) % sorted.length];
          const base = new Date(cur.startTime);
          const nextMin = this.minutesOfDay(next.startTime);
          const end = new Date(base.getTime());
          end.setHours(Math.floor(nextMin / 60), nextMin % 60, 0, 0);
          if (end.getTime() <= base.getTime()) {
            // 下一场时间更早或者相同 → 跨天（最后一场到次日第一场）
            end.setDate(end.getDate() + 1);
          }
          if (this.fmtTime(cur.endTime) !== this.fmtTime(end)) {
            tasks.push(request({
              url: '/coupon/seckillsession/update',
              method: 'post',
              data: { id: cur.id, endTime: end }
            }));
          }
        }
        return Promise.all(tasks);
      }).catch(() => {});
    },
    getRealtionDataList() {},
    // 点击按钮切换启用状态
    statusHandle(row) {
      const status = row.status === 1 ? 0 : 1;
      request({
        url: "/coupon/seckillsession/update",
        method: "post",
        data: {
          id: row.id,
          status: status
        }
      }).then(response => {
        if (response && response.code === 0) {
          row.status = status;
          this.$modal.msgSuccess(status === 1 ? "已启用" : "已关闭");
        } else {
          this.$modal.msgError(response.msg);
        }
      });
    },
    // 每页数
    sizeChangeHandle(val) {
      this.pageSize = val;
      this.pageIndex = 1;
      this.getDataList();
    },
    // 当前页
    currentChangeHandle(val) {
      this.pageIndex = val;
      this.getDataList();
    },
    // 多选
    selectionChangeHandle(val) {
      this.dataListSelections = val;
    },
    // 新增 / 修改
    addOrUpdateHandle(id) {
      this.addOrUpdateVisible = true;
      this.$nextTick(() => {
        this.$refs.addOrUpdate.init(id);
      });
    },
    relationProduct(id) {
      this.visible = true;
      this.currentId = id;
      this.$nextTick(() => {
        this.$refs.seckillskuRelation.getDataList();
      });
    },
    // 删除
    deleteHandle(id) {
      var ids = id
        ? [id]
        : this.dataListSelections.map(item => {
            return item.id;
          });
      this.$modal.confirm(
        `确定对[id=${ids.join(",")}]进行[${id ? "删除" : "批量删除"}]操作?`
      ).then(() => {
        request({
          url: "/coupon/seckillsession/delete",
          method: "post",
          data: ids
        }).then(response => {
          if (response && response.code === 0) {
            this.$modal.msgSuccess("操作成功");
            // 删掉一场后，上一场的结束时间要顺延到下一场开始
            this.rechainEndTimes().finally(() => this.getDataList());
          } else {
            this.$modal.msgError(response.msg);
          }
        });
      });
    }
  }
};
</script>
