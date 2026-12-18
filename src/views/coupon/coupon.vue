<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item>
        <el-input v-model="dataForm.key" placeholder="参数名" clearable></el-input>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
        <el-button v-hasPermi="['coupon:coupon:save']" type="primary" @click="addOrUpdateHandle()">新增</el-button>
        <el-button v-hasPermi="['coupon:coupon:delete']" type="danger" @click="deleteHandle()"
          :disabled="dataListSelections.length <= 0">批量删除</el-button>
      </el-form-item>
    </el-form>
    <el-table :data="dataList" border v-loading="dataListLoading" @selection-change="selectionChangeHandle"
      style="width: 100%;">
      <el-table-column type="selection" header-align="center" align="center" width="50"></el-table-column>
      <el-table-column prop="id" header-align="center" align="center" label="id"></el-table-column>
      <el-table-column prop="couponType" header-align="center" align="center" label="优惠卷类型">
        <template #default="scope">
          <el-tag v-if="scope.row.couponType == 0">全场赠券</el-tag>
          <el-tag type="info" v-if="scope.row.couponType == 1">会员赠券</el-tag>
          <el-tag type="success" v-if="scope.row.couponType == 2">购物赠券</el-tag>
          <el-tag type="warning" v-if="scope.row.couponType == 3">注册赠券</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="couponImg" header-align="center" align="center" label="优惠券图片"></el-table-column>
      <el-table-column prop="couponName" header-align="center" align="center" label="优惠卷名字"></el-table-column>
      <el-table-column prop="amount" header-align="center" align="center" label="金额"></el-table-column>
      <el-table-column prop="perLimit" header-align="center" align="center" label="每人限领张数"></el-table-column>
      <el-table-column prop="minPoint" header-align="center" align="center" label="使用门槛"></el-table-column>
      <el-table-column prop="startTime" header-align="center" align="center" label="开始时间">
        <template #default="scope">
          <span v-if="scope.row.startTime">{{ parseTime(scope.row.startTime, '{y}-{m}-{d}') }}</span>
          <span v-else>不限</span>
        </template>
      </el-table-column>
      <el-table-column prop="endTime" header-align="center" align="center" label="结束时间">
        <template #default="scope">
          <span v-if="scope.row.endTime">{{ parseTime(scope.row.endTime, '{y}-{m}-{d}') }}</span>
          <span v-else>不限</span>
        </template>
      </el-table-column>
      <el-table-column prop="useType" header-align="center" align="center" label="使用类型">
        <template #default="scope">
          <el-tag v-if="scope.row.useType == 0">全场通用</el-tag>
          <el-tag type="info" v-if="scope.row.useType == 1">指定分类</el-tag>
          <el-tag type="success" v-if="scope.row.useType == 2">指定商品</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="note" header-align="center" align="center" label="备注"></el-table-column>
      <el-table-column prop="publishCount" header-align="center" align="center" label="发行总量"></el-table-column>
      <el-table-column prop="useCount" header-align="center" align="center" label="已使用数量"></el-table-column>
      <el-table-column prop="receiveCount" header-align="center" align="center" label="领取数量"></el-table-column>
      <el-table-column label="可以领取的日期">
        <el-table-column prop="enableStartTime" header-align="center" align="center" label="开始日期">
          <template #default="scope">
            <span v-if="scope.row.enableStartTime">{{ parseTime(scope.row.enableStartTime, '{y}-{m}-{d}') }}</span>
            <span v-else>不限</span>
          </template>
        </el-table-column>
        <el-table-column prop="enableEndTime" header-align="center" align="center" label="结束日期">
          <template #default="scope">
            <span v-if="scope.row.enableEndTime">{{ parseTime(scope.row.enableEndTime, '{y}-{m}-{d}') }}</span>
            <span v-else>不限</span>
          </template>
        </el-table-column>
      </el-table-column>
      <el-table-column prop="code" header-align="center" align="center" label="优惠码">
        <template #default="scope">
          <span v-if="scope.row.code">{{ scope.row.code }}</span>
          <span v-else>不限</span>
        </template>
      </el-table-column>
      <!--
        发布状态 = 「领取时间窗 + publish 开关」一起算，见 script 里的 pubStatus()：
          已过领取结束时间        -> 已过期（只能改时间续期）
          publish = 2             -> 已下架（手动下架，不会被自动发布覆盖）
          publish = 1             -> 已发布
          publish = 0 且已到开始时间 -> 已发布（到点自动发布；后端定时任务跑过就落库，没跑这里也照样显示）
          其余                     -> 待发布
      -->
      <el-table-column header-align="center" align="center" label="发布状态" width="110">
        <template #default="scope">
          <el-tag v-if="isExpired(scope.row)" type="info">已过期</el-tag>
          <el-tag v-else-if="pubStatus(scope.row) === 2" type="info">已下架</el-tag>
          <el-tag v-else-if="pubStatus(scope.row) === 1" type="success">已发布</el-tag>
          <el-tag v-else type="warning">待发布</el-tag>
        </template>
      </el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="220" label="操作">
        <template #default="scope">
          <!-- 已过期的券只能进「修改」改时间，发布/下架不给点 -->
          <el-button v-if="!isExpired(scope.row)" v-hasPermi="['coupon:coupon:publish']" link type="primary" size="small"
            @click="publishHandle(scope.row)">{{ pubStatus(scope.row) === 1 ? "下架" : "发布" }}</el-button>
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
import request from "@/utils/request";
import AddOrUpdate from "./coupon-add-or-update";
export default {
  name: "CouponCoupon",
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
      memberLevels: {},
      // 当前时间，每 30 秒刷新一次，让状态标签跟着时间走
      now: Date.now(),
      clock: null
    };
  },
  components: {
    AddOrUpdate
  },
  created() {
    this.getDataList();
    this.getMemberLevels();
    // 每 30 秒刷新一次"现在"：让 待发布→已发布、已发布→已过期 自动跟着时间变，不用手动刷新
    this.clock = setInterval(() => {
      this.now = Date.now();
    }, 30000);
  },
  beforeUnmount() {
    clearInterval(this.clock);
  },
  methods: {
    // ---- 发布状态：由「领取时间窗 + publish 开关」共同决定 ----
    // 没填领取日期（enableStartTime/enableEndTime）就退回有效时间（startTime/endTime）
    claimStart(row) {
      return row.enableStartTime || row.startTime;
    },
    claimEnd(row) {
      return row.enableEndTime || row.endTime;
    },
    // 已过领取结束时间
    isExpired(row) {
      const end = this.claimEnd(row);
      return !!end && new Date(end).getTime() < this.now;
    },
    /**
     * 0 待发布 / 1 已发布 / 2 已下架
     * publish=2 是运营手动下架，不会再被"到点自动发布"覆盖；
     * publish=0 但已经到了开始时间 -> 视为已发布（后端定时任务落库之前，列表也这么显示）
     */
    pubStatus(row) {
      if (row.publish == 2) {
        return 2;
      }
      if (row.publish == 1) {
        return 1;
      }
      const start = this.claimStart(row);
      const end = this.claimEnd(row);
      if (start && end && this.now >= new Date(start).getTime() && this.now <= new Date(end).getTime()) {
        return 1;
      }
      return 0;
    },
    // 发布 / 下架：走专用接口，后端会校验时间窗/发行量/金额门槛
    // 目标值只看"是不是已发布"：已发布 -> 2(下架)，其余(待发布/已下架) -> 1(发布)
    publishHandle(row) {
      const target = this.pubStatus(row) === 1 ? 2 : 1;
      const tip = target === 1 ? "发布" : "下架";
      request({
        url: `/coupon/coupon/${row.id}/publish`,
        method: "post",
        data: { publish: target }
      }).then(response => {
        if (response && response.code === 0) {
          this.$modal.msgSuccess(tip + "成功");
          this.getDataList();
        }
      });
    },
    getLevel(level) {
      let name = this.memberLevels["level_" + level];
      if (name) {
        return name;
      } else {
        return "";
      }
    },
    getMemberLevels() {
      //获取所有的会员等级
      request({
        url: "/member/memberlevel/list",
        method: "get",
        params: {
          page: 1,
          limit: 500
        }
      }).then(response => {
        response.page.list.forEach(item => {
          this.memberLevels["level_" + item.id] = item.name;
        });
      });
    },
    // 获取数据列表
    getDataList() {
      this.dataListLoading = true;
      request({
        url: "/coupon/coupon/list",
        method: "get",
        params: {
          page: this.pageIndex,
          limit: this.pageSize,
          key: this.dataForm.key
        }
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
      this.$modal
        .confirm(
          `确定对[id=${ids.join(",")}]进行[${id ? "删除" : "批量删除"}]操作?`
        )
        .then(() => {
          request({
            url: "/coupon/coupon/delete",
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