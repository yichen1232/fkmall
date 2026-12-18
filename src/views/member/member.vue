<template>
  <div class="mod-config">
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item>
        <el-input v-model="dataForm.key" placeholder="参数名" clearable></el-input>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
        <!-- <el-button v-hasPermi="['member:member:save']" type="primary" @click="addOrUpdateHandle()">新增</el-button>
        <el-button v-hasPermi="['member:member:delete']" type="danger" @click="deleteHandle()" :disabled="dataListSelections.length <= 0">批量删除</el-button>-->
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
      <el-table-column prop="levelId" header-align="center" align="center" label="会员等级"></el-table-column>
      <el-table-column prop="username" header-align="center" align="center" label="用户名"></el-table-column>
      <el-table-column prop="nickname" header-align="center" align="center" label="昵称"></el-table-column>
      <el-table-column prop="mobile" header-align="center" align="center" label="手机号码"></el-table-column>
      <el-table-column prop="email" header-align="center" align="center" label="邮箱"></el-table-column>
      <el-table-column prop="header" header-align="center" align="center" label="头像"></el-table-column>
      <el-table-column prop="gender" header-align="center" align="center" label="性别"></el-table-column>
      <el-table-column prop="birth" header-align="center" align="center" label="生日"></el-table-column>
      <el-table-column prop="city" header-align="center" align="center" label="所在城市"></el-table-column>
      <el-table-column prop="job" header-align="center" align="center" label="职业"></el-table-column>
      <el-table-column prop="sign" header-align="center" align="center" label="个性签名"></el-table-column>
      <el-table-column prop="sourceType" header-align="center" align="center" label="用户来源"></el-table-column>
      <el-table-column prop="integration" header-align="center" align="center" label="积分"></el-table-column>
      <el-table-column prop="growth" header-align="center" align="center" label="成长值"></el-table-column>
      <el-table-column prop="status" header-align="center" align="center" label="启用状态">
        <template #default="scope">
          <el-switch
            v-model="scope.row.status"
            :active-value="1"
            :inactive-value="0"
          ></el-switch>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" header-align="center" align="center" label="注册时间"></el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="150" label="操作">
        <template #default="scope">
          <el-button link type="primary" size="small">送券</el-button>
          <el-button link type="primary" size="small">查订单</el-button>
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
import request from "@/utils/request";
import AddOrUpdate from "./member-add-or-update";
export default {
  name: "MemberMember",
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
      addOrUpdateVisible: false
    };
  },
  components: {
    AddOrUpdate
  },
  created() {
    this.getDataList();
  },
  methods: {
    // 获取数据列表
    getDataList() {
      this.dataListLoading = true;
      request({
        url: "/member/member/list",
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
    }
    // 删除
    //   deleteHandle (id) {
    //     var ids = id ? [id] : this.dataListSelections.map(item => {
    //       return item.id
    //     })
    //     this.$modal.confirm(`确定对[id=${ids.join(',')}]进行[${id ? '删除' : '批量删除'}]操作?`).then(() => {
    //       request({
    //         url: '/member/member/delete',
    //         method: 'post',
    //         data: ids
    //       }).then(response => {
    //         if (response && response.code === 0) {
    //           this.$modal.msgSuccess('操作成功')
    //           this.getDataList()
    //         } else {
    //           this.$modal.msgError(response.msg)
    //         }
    //       })
    //     })
    //   }
  }
};
</script>
