<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item v-if="!sessionId">
        <el-select v-model="dataForm.promotionSessionId" placeholder="全部场次" clearable style="width: 200px" @change="search">
          <el-option
            v-for="s in sessions"
            :key="s.id"
            :label="sessionLabel(s)"
            :value="s.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-input v-model="dataForm.key" placeholder="参数名" clearable></el-input>
      </el-form-item>
      <el-form-item>
        <el-button @click="search">查询</el-button>
        <el-button
          v-hasPermi="['coupon:seckillskurelation:save']"
          type="primary"
          @click="addOrUpdateHandle()"
        >新增</el-button>
        <el-button
          v-hasPermi="['coupon:seckillskurelation:delete']"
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
      <el-table-column prop="id" header-align="center" align="center" label="id" width="70"></el-table-column>
      <el-table-column header-align="center" align="center" label="活动场次" width="150">
        <template #default="scope">
          <el-tag size="small">{{ sessionRange(scope.row.promotionSessionId) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="left" min-width="260" label="商品">
        <template #default="scope">
          <span>{{ skuName(scope.row.skuId) }}</span>
          <span class="sku-id">#{{ scope.row.skuId }}</span>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="秒杀价格" width="130">
        <template #default="scope">¥{{ money(scope.row.seckillPrice) }}</template>
      </el-table-column>
      <el-table-column prop="seckillCount" header-align="center" align="center" label="秒杀总量" width="90"></el-table-column>
      <el-table-column prop="seckillLimit" header-align="center" align="center" label="每人限购" width="90"></el-table-column>
      <el-table-column prop="seckillSort" header-align="center" align="center" label="排序" width="80"></el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="150" label="操作">
        <template #default="scope">
          <el-button link type="primary" size="small" @click="addOrUpdateHandle(scope.row.id)">修改</el-button>
          <el-button link type="danger" size="small" @click="deleteHandle(scope.row.id)">删除</el-button>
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
    <div>
      <add-or-update :sessionId="sessionId" v-if="addOrUpdateVisible" ref="addOrUpdate" @refreshDataList="getDataList"></add-or-update>
    </div>
  </div>
</template>

<script>
import request from '@/utils/request'
import AddOrUpdate from "./seckillskurelation-add-or-update";
export default {
  name: 'CouponSeckillskurelation',
  data() {
    return {
      dataForm: {
        key: "",
        promotionSessionId: ''
      },
      // 当前会话（从「秒杀场次 → 关联商品」进入时才有值）
      promoSessionId: '',
      sessions: [],
      skuMap: {},
      skuLoaded: false,
      dataList: [],
      pageIndex: 1,
      pageSize: 10,
      totalPage: 0,
      dataListLoading: false,
      dataListSelections: [],
      addOrUpdateVisible: false
    };
  },
  props: {
    sessionId: {
      type: Number,
      default: 0
    }
  },
  components: {
    AddOrUpdate
  },
  created() {
    this.loadSessions();
    this.loadSkus();
    this.getDataList();
  },
  methods: {
    loadSessions() {
      request({
        url: "/coupon/seckillsession/list",
        method: "get",
        params: { page: 1, limit: 100 }
      }).then(response => {
        this.sessions = (response && response.code === 0 && response.page) ? response.page.list || [] : [];
      });
    },
    // 商品名：product 服务单页最多 1000 条，分页拉全
    loadSkus() {
      const pageSize = 1000;
      const fetchPage = (page) => request({
        url: "/product/skuinfo/list",
        method: "get",
        params: { page, limit: pageSize }
      }).then(response => (response && response.code === 0 && response.page)
        ? { list: response.page.list || [], total: response.page.totalCount || 0 }
        : { list: [], total: 0 }).catch(() => ({ list: [], total: 0 }));

      fetchPage(1).then(first => {
        const all = first.list.slice();
        const pages = Math.ceil(first.total / pageSize);
        const tasks = [];
        for (let p = 2; p <= pages; p++) {
          tasks.push(fetchPage(p));
        }
        return Promise.all(tasks).then(items => {
          items.forEach(item => all.push(...item.list));
          return all;
        });
      }).then(all => {
        const map = {};
        all.forEach(sku => { map[sku.skuId] = (sku.skuName || '').trim(); });
        this.skuMap = map;
        this.skuLoaded = true;
      });
    },
    skuName(skuId) {
      return this.skuMap[skuId] || ('SKU #' + skuId);
    },
    money(value) {
      if (value === null || value === undefined || value === '') return '-';
      return Number(value).toFixed(2);
    },
    fmtHm(value) {
      const d = new Date(value);
      if (isNaN(d.getTime())) return '-';
      return String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0');
    },
    sessionLabel(s) {
      return this.fmtHm(s.startTime) + ' ~ ' + this.fmtHm(s.endTime);
    },
    sessionRange(id) {
      const s = this.sessions.find(item => String(item.id) === String(id));
      return s ? this.sessionLabel(s) : ('场次 #' + id);
    },
    search() {
      this.pageIndex = 1;
      this.getDataList();
    },
    // 获取数据列表
    getDataList() {
      this.dataListLoading = true;
      const params = {
        page: this.pageIndex,
        limit: this.pageSize,
        key: this.dataForm.key
      };
      // 从场次页进来时按该场次过滤；独立菜单进入时按顶部下拉过滤
      const sid = this.sessionId || this.dataForm.promotionSessionId;
      if (sid) {
        params.promotionSessionId = sid;
      }
      request({
        url: "/coupon/seckillskurelation/list",
        method: "get",
        params
      }).then(response => {
        if (response && response.code === 0) {
          this.dataList = response.page.list;
          this.totalPage = response.page.totalCount;
        } else {
          this.dataList = [];
          this.totalPage = 0;
        }
        this.dataListLoading = false;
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
          url: "/coupon/seckillskurelation/delete",
          method: "post",
          data: ids
        }).then(response => {
          if (response && response.code === 0) {
            this.$modal.msgSuccess("操作成功");
            this.getDataList();
          } else {
            this.$modal.msgError(response.msg);
          }
        });
      });
    }
  }
};
</script>

<style scoped>
.sku-id {
  margin-left: 8px;
  color: #909399;
  font-size: 12px;
}
</style>
