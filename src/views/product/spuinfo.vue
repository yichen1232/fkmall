<template>
  <div class="mod-config">
    <el-table
      :data="dataList"
      border
      v-loading="dataListLoading"
      @selection-change="selectionChangeHandle"
      style="width: 100%;"
    >
      <el-table-column type="selection" header-align="center" align="center" width="50"></el-table-column>
      <el-table-column prop="id" header-align="center" align="center" label="id"></el-table-column>
      <el-table-column prop="spuName" header-align="center" align="center" label="名称"></el-table-column>
      <el-table-column prop="spuDescription" header-align="center" align="center" label="描述"></el-table-column>
      <el-table-column prop="catalogId" header-align="center" align="center" label="分类"></el-table-column>
      <el-table-column prop="brandId" header-align="center" align="center" label="品牌"></el-table-column>
      <el-table-column prop="weight" header-align="center" align="center" label="重量"></el-table-column>
      <el-table-column prop="publishStatus" header-align="center" align="center" label="上架状态">
        <template #default="scope">
          <el-tag v-if="scope.row.publishStatus == 0">新建</el-tag>
          <el-tag v-if="scope.row.publishStatus == 1">已上架</el-tag>
          <el-tag v-if="scope.row.publishStatus == 2">已下架</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="freeShipping" header-align="center" align="center" label="包邮" width="90">
        <template #default="scope">
          <el-tag :type="scope.row.freeShipping === 1 ? 'success' : 'info'">
            {{ scope.row.freeShipping === 1 ? '包邮' : '不包邮' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createTime" header-align="center" align="center" label="创建时间"></el-table-column>
      <el-table-column prop="updateTime" header-align="center" align="center" label="修改时间"></el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="230" label="操作">
        <template #default="scope">
          <el-button
            v-if="scope.row.publishStatus == 0"
            link type="primary"
            size="small"
            @click="productUp(scope.row.id)"
          >上架</el-button>
          <el-button link type="primary" size="small" @click="attrUpdateShow(scope.row)">规格</el-button>
          <!-- 包邮是商品维度的运营开关：包邮=运费由商家承担，买家结算不付 -->
          <el-button link type="primary" size="small" @click="toggleFreeShipping(scope.row)">
            {{ scope.row.freeShipping === 1 ? '取消包邮' : '设为包邮' }}
          </el-button>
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
  </div>
</template>

<script>
import PubSub from '@/utils/pubsub'
import request from '@/utils/request'

export default {
  name: "SpuInfo",
  data() {
    return {
      dataSub: null,
      dataForm: {},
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
    catId: {
      type: Number,
      default: 0
    }
  },
  components: {},
  created() {
    this.getDataList();
  },
  methods: {
    productUp(id) {
      request({
        url: "/product/spuinfo/" + id + "/up",
        method: "post"
      }).then(response => {
        if (response && response.code === 0) {
          this.$modal.msgSuccess("操作成功");
          this.getDataList();
        } else {
          this.$modal.msgError(response.msg);
        }
      });
    },
    attrUpdateShow(row) {
      console.log(row);
      this.$router.push({
        path: "/product/attrupdate",
        query: { spuId: row.id, catalogId: row.catalogId }
      });
    },
    // 切换包邮：只改 free_shipping 一列（后端用 LambdaUpdateWrapper 单列更新）
    toggleFreeShipping(row) {
      const target = row.freeShipping === 1 ? 0 : 1;
      request({
        url: "/product/spuinfo/" + row.id + "/free-shipping",
        method: "post",
        params: { freeShipping: target }
      }).then(response => {
        if (response && response.code === 0) {
          this.$modal.msgSuccess(target === 1 ? "已设为包邮" : "已取消包邮");
          this.getDataList();
        }
      });
    },
    // 获取数据列表
    getDataList() {
      this.dataListLoading = true;
      let param = {};
      Object.assign(param, this.dataForm, {
        page: this.pageIndex,
        limit: this.pageSize
      });
      request({
        url: "/product/spuinfo/list",
        method: "get",
        params: param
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
    addOrUpdateHandle(id) {}
  },
  mounted() {
    this.dataSub = PubSub.subscribe("dataForm", (msg, val) => {
      console.log("~~~~~", val);
      this.dataForm = val;
      this.getDataList();
    });
  },
  beforeUnmount() {
    PubSub.unsubscribe(this.dataSub);
  }
};
</script>
