<template>
  <div class="mod-config">
    <!-- ============ 查询条件 ============ -->
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item label="分类">
        <category-cascader v-model:catelogPath="catelogPath"></category-cascader>
      </el-form-item>
      <el-form-item label="品牌">
        <brand-select style="width: 160px"></brand-select>
      </el-form-item>
      <el-form-item label="价格">
        <el-input-number
          style="width: 130px"
          v-model="dataForm.price.min"
          :min="0"
          :controls="false"
          placeholder="最低"
        ></el-input-number>
        <span class="range-sep">-</span>
        <el-input-number
          style="width: 130px"
          v-model="dataForm.price.max"
          :min="0"
          :controls="false"
          placeholder="最高"
        ></el-input-number>
      </el-form-item>
      <el-form-item label="检索">
        <el-input style="width: 180px" v-model="dataForm.key" placeholder="商品名 / skuId" clearable></el-input>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="searchSkuInfo">查询</el-button>
        <el-button @click="resetSearch">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- ============ 列表 ============ -->
    <el-table
      :data="dataList"
      border
      v-loading="dataListLoading"
      @selection-change="selectionChangeHandle"
      style="width: 100%"
      @expand-change="getSkuDetails"
    >
      <el-table-column type="expand">
        <template #default="scope">
          <el-descriptions :column="2" size="small" border>
            <el-descriptions-item label="商品标题">{{ scope.row.skuTitle }}</el-descriptions-item>
            <el-descriptions-item label="副标题">{{ scope.row.skuSubtitle }}</el-descriptions-item>
            <el-descriptions-item label="商品描述" :span="2">{{ scope.row.skuDesc }}</el-descriptions-item>
            <el-descriptions-item label="分类 ID">{{ scope.row.catalogId }}</el-descriptions-item>
            <el-descriptions-item label="品牌 ID">{{ scope.row.brandId }}</el-descriptions-item>
            <el-descriptions-item label="SPU ID">{{ scope.row.spuId }}</el-descriptions-item>
            <el-descriptions-item label="SKU ID">{{ scope.row.skuId }}</el-descriptions-item>
          </el-descriptions>
        </template>
      </el-table-column>
      <el-table-column type="selection" header-align="center" align="center" width="50"></el-table-column>
      <el-table-column prop="skuName" header-align="center" align="center" label="名称" min-width="260"></el-table-column>
      <el-table-column prop="skuDefaultImg" header-align="center" align="center" label="默认图片" width="110">
        <template #default="scope">
          <el-image
            v-if="scope.row.skuDefaultImg"
            :src="scope.row.skuDefaultImg"
            :preview-src-list="[scope.row.skuDefaultImg]"
            preview-teleported
            fit="cover"
            style="width: 64px; height: 64px; border-radius: 4px"
          />
          <span v-else class="muted">无图</span>
        </template>
      </el-table-column>
      <el-table-column prop="price" header-align="center" align="center" label="价格" width="110">
        <template #default="scope">{{ money(scope.row.price) }}</template>
      </el-table-column>
      <el-table-column prop="saleCount" header-align="center" align="center" label="销量" width="90"></el-table-column>
      <el-table-column label="包邮" header-align="center" align="center" width="140">
        <template #header>
          <div class="th-free">
            <el-tooltip placement="top" content="包邮按 SKU 生效：一行就是一个规格，切哪行只影响哪行">
              <span class="th-tip">包邮</span>
            </el-tooltip>
            <!-- 表头这个开关是「一键设置本页」：行的开关只管自己那一条 -->
            <el-tooltip
              placement="top"
              :content="pageAllFreeShipping ? '一键取消本页所有商品的包邮' : '一键把本页所有商品设为包邮'"
            >
              <el-switch
                :model-value="pageAllFreeShipping"
                :loading="freeShippingBatchLoading"
                size="small"
                @change="togglePageFreeShipping"
              />
            </el-tooltip>
          </div>
        </template>
        <template #default="scope">
          <el-switch
            :model-value="scope.row.freeShipping === 1"
            :loading="freeShippingLoading[scope.row.skuId] === true"
            @change="toggleFreeShipping(scope.row)"
          />
        </template>
      </el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="200" label="操作">
        <template #default="scope">
          <div class="op-cell">
            <el-button link type="primary" size="small" @click="previewHandle(scope.row)">预览</el-button>
            <el-button link type="primary" size="small" @click="commentHandle(scope.row)">评论</el-button>
            <el-dropdown trigger="click" placement="bottom-end" @command="handleCommand($event, scope.row)">
              <el-button link type="primary" size="small" class="op-more">更多 ▾</el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="uploadImages">上传图片</el-dropdown-item>
                  <el-dropdown-item divided command="seckillSettings">参与秒杀</el-dropdown-item>
                  <el-dropdown-item command="reductionSettings">满减设置</el-dropdown-item>
                  <el-dropdown-item command="discountSettings">折扣 / 阶梯价</el-dropdown-item>
                  <el-dropdown-item command="memberPriceSettings">会员价格</el-dropdown-item>
                  <el-dropdown-item divided command="stockSettings">库存管理</el-dropdown-item>
                  <el-dropdown-item command="couponSettings">优惠券</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </div>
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

    <!-- ============ SKU 图片管理 ============ -->
    <el-dialog
      v-model="images.visible"
      :title="`图片管理 - ${images.row ? images.row.skuName : ''}`"
      width="780px"
      append-to-body
      destroy-on-close
    >
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="图片存的是 OSS 地址；排序值越小越靠前，标记为默认的那张会作为列表 / 详情的封面图。"
        style="margin-bottom: 12px"
      />
      <el-form :inline="true" class="images__form">
        <el-form-item label="新增图片">
          <oss-upload v-model="images.form.imgUrl" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="images.form.imgSort" :min="0" :max="99" style="width: 100px" />
        </el-form-item>
        <el-form-item label="设为默认">
          <el-switch v-model="images.form.defaultImg" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="images.saving" @click="addImage">添加</el-button>
        </el-form-item>
      </el-form>

      <el-table v-loading="images.loading" :data="images.list" size="small" border>
        <el-table-column label="图片" width="120" align="center">
          <template #default="scope">
            <el-image
              :src="scope.row.imgUrl"
              :preview-src-list="[scope.row.imgUrl]"
              preview-teleported
              fit="cover"
              style="width: 72px; height: 72px; border-radius: 4px"
            />
          </template>
        </el-table-column>
        <el-table-column prop="imgSort" label="排序" width="80" align="center"></el-table-column>
        <el-table-column label="默认" width="90" align="center">
          <template #default="scope">
            <el-tag v-if="scope.row.defaultImg === 1" type="success" size="small">默认</el-tag>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center">
          <template #default="scope">
            <el-button
              link
              type="primary"
              size="small"
              :disabled="scope.row.defaultImg === 1"
              @click="setDefaultImage(scope.row)"
            >
              设为默认
            </el-button>
            <el-button link type="danger" size="small" @click="removeImage(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <p v-if="!images.loading && !images.list.length" class="images__empty">这个 SKU 还没有图片，先在右上角上传一张</p>
    </el-dialog>
  </div>
</template>

<script>
import PubSub from "@/utils/pubsub";
import request from "@/utils/request";
import CategoryCascader from "../common/category-cascader";
import BrandSelect from "../common/brand-select";
import OssUpload from "@/components/OssUpload";

/**
 * 商品管理（SKU 维度）
 *
 * 操作列的定位：
 *   预览 / 评论 是「看」——分别是 C 端商品详情页、评论管理页；
 *   更多 是「改」——图片、营销（秒杀/满减/折扣/会员价/优惠券）、库存，
 *   每一项都跳到已经做好的页面对应位置，不再有点了没反应的菜单项。
 */
export default {
  name: "ProductManager",
  components: {
    CategoryCascader,
    BrandSelect,
    OssUpload,
  },
  data() {
    return {
      catPathSub: null,
      brandIdSub: null,
      dataForm: {
        key: "",
        brandId: 0,
        catelogId: 0,
        price: {
          min: 0,
          max: 0,
        },
      },
      dataList: [],
      pageIndex: 1,
      pageSize: 10,
      totalPage: 0,
      dataListLoading: false,
      dataListSelections: [],
      catelogPath: [],
      // 包邮是 SKU 级的：列表接口直接带 freeShipping 字段，行内开关只改自己那一条
      freeShippingLoading: {},
      // 表头「一键设置」的批量请求中状态
      freeShippingBatchLoading: false,
      // SKU 图片弹窗
      images: {
        visible: false,
        loading: false,
        saving: false,
        row: null,
        list: [],
        form: {
          imgUrl: "",
          imgSort: 0,
          defaultImg: 0,
        },
      },
    };
  },
  computed: {
    /** 本页所有 SKU 是否都包邮 —— 决定表头那个一键开关的状态 */
    pageAllFreeShipping() {
      return this.dataList.length > 0 && this.dataList.every((item) => item.freeShipping === 1);
    },
  },
  created() {
    this.getDataList();
  },
  methods: {
    getSkuDetails(row, expand) {
      // 展开行的内容在模板里渲染，这里只留个扩展点（以后要按需查库存/评价可以放这里）
      console.log("展开 sku 行", row.skuId, expand);
    },

    /** 预览：新窗口打开 C 端商品详情。C 端地址可用 VITE_APP_MALL_URL 覆盖，默认本地 5173 */
    previewHandle(row) {
      const base = (import.meta.env.VITE_APP_MALL_URL || "http://localhost:5173").replace(/\/+$/, "");
      window.open(`${base}/item/${row.skuId}`, "_blank");
    },

    /** 评论：跳评论管理并按商品名过滤（评论页的关键词同时匹配内容/商品名/会员） */
    commentHandle(row) {
      this.$router.push({ path: "/content/comments", query: { key: row.skuName, skuId: row.skuId } });
    },

    /** 更多菜单：每一项都对应一个真实页面，统一带上 skuId 方便定位 */
    handleCommand(command, row) {
      const routes = {
        seckillSettings: "/coupon/seckillskurelation", // 秒杀商品：把 SKU 加进秒杀
        reductionSettings: "/coupon/full", // 满减活动：按 SKU 配满减规则
        discountSettings: "/coupon/skuladder", // 阶梯价格：买多越便宜
        memberPriceSettings: "/coupon/memberprice", // 会员价格：按等级定价
        stockSettings: "/ware/sku", // 商品库存：能按 skuId 过滤
        couponSettings: "/coupon/coupon", // 优惠券
      };

      if (command === "uploadImages") {
        this.openImagesDialog(row);
        return;
      }
      const path = routes[command];
      if (!path) {
        return;
      }
      this.$router.push({ path, query: { skuId: row.skuId } });
    },

    // ============ 图片管理 ============
    openImagesDialog(row) {
      this.images.row = row;
      this.images.form = { imgUrl: "", imgSort: 0, defaultImg: 0 };
      this.images.visible = true;
      this.loadImages();
    },
    loadImages() {
      if (!this.images.row) {
        return;
      }
      this.images.loading = true;
      request({
        url: "/product/skuimages/list",
        method: "get",
        params: { page: 1, limit: 100, skuId: this.images.row.skuId },
      })
        .then((response) => {
          this.images.list = response && response.code === 0 && response.page ? response.page.list : [];
        })
        .finally(() => {
          this.images.loading = false;
        });
    },
    addImage() {
      if (!this.images.form.imgUrl) {
        this.$modal.msgWarning("先上传或选择一张图片");
        return;
      }
      this.images.saving = true;
      request({
        url: "/product/skuimages/save",
        method: "post",
        data: {
          skuId: this.images.row.skuId,
          imgUrl: this.images.form.imgUrl,
          imgSort: this.images.form.imgSort,
          defaultImg: this.images.form.defaultImg,
        },
      })
        .then(() => {
          this.$modal.msgSuccess("已添加图片");
          this.images.form = { imgUrl: "", imgSort: 0, defaultImg: 0 };
          this.loadImages();
        })
        .finally(() => {
          this.images.saving = false;
        });
    },
    setDefaultImage(row) {
      request({
        url: "/product/skuimages/update",
        method: "post",
        data: { id: row.id, skuId: row.skuId, imgUrl: row.imgUrl, imgSort: row.imgSort, defaultImg: 1 },
      }).then(() => {
        // 一个 SKU 只能有一张默认图：先把其它的置 0，再把这张置 1
        const others = this.images.list.filter((item) => item.id !== row.id && item.defaultImg === 1);
        if (others.length) {
          this.images.list
            .filter((item) => item.id !== row.id && item.defaultImg === 1)
            .forEach((item) => {
              request({
                url: "/product/skuimages/update",
                method: "post",
                data: { id: item.id, skuId: item.skuId, imgUrl: item.imgUrl, imgSort: item.imgSort, defaultImg: 0 },
              });
            });
        }
        this.$modal.msgSuccess("已设为默认图");
        this.loadImages();
      });
    },
    removeImage(row) {
      this.$confirm("确认删除这张图片？", "提示", { type: "warning" })
        .then(() => {
          request({ url: "/product/skuimages/delete", method: "post", data: [row.id] }).then(() => {
            this.$modal.msgSuccess("已删除");
            this.loadImages();
          });
        })
        .catch(() => {});
    },

    // ============ 列表 ============
    searchSkuInfo() {
      this.pageIndex = 1;
      this.getDataList();
    },
    resetSearch() {
      this.dataForm.key = "";
      this.dataForm.price = { min: 0, max: 0 };
      this.dataForm.catelogId = 0;
      this.catelogPath = [];
      this.searchSkuInfo();
    },
    getDataList() {
      this.dataListLoading = true;
      request({
        url: "/product/skuinfo/list",
        method: "get",
        params: {
          page: this.pageIndex,
          limit: this.pageSize,
          key: this.dataForm.key,
          catelogId: this.dataForm.catelogId,
          brandId: this.dataForm.brandId,
          min: this.dataForm.price.min,
          max: this.dataForm.price.max,
        },
      }).then((response) => {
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

    /** 切包邮：只改当前这一个 SKU（包邮是 SKU 级的，一行就是一个规格） */
    toggleFreeShipping(row) {
      const skuId = row.skuId;
      if (!skuId) {
        return;
      }
      const target = row.freeShipping === 1 ? 0 : 1;
      this.freeShippingLoading = { ...this.freeShippingLoading, [skuId]: true };
      return request({
        url: `/product/skuinfo/${skuId}/free-shipping`,
        method: "post",
        params: { freeShipping: target },
      })
        .then(() => {
          // 列表行是响应式对象，改完开关立刻跟着变
          row.freeShipping = target;
          this.$modal.msgSuccess(target === 1 ? "已设为包邮" : "已取消包邮");
        })
        .catch(() => {
          this.$modal.msgError("设置失败，请稍后重试");
        })
        .finally(() => {
          const next = { ...this.freeShippingLoading };
          delete next[skuId];
          this.freeShippingLoading = next;
        });
    },

    /**
     * 表头一键设置：把**当前页**所有 SKU 统一设为包邮 / 取消包邮
     *
     * 串行发请求：一页最多十条，串行能避免并发写同一张表，
     * 也能让每一条成功后就立刻反映到开关上（失败的那条不影响其它）。
     */
    async togglePageFreeShipping() {
      const rows = this.dataList.slice();
      if (!rows.length || this.freeShippingBatchLoading) {
        return;
      }
      const target = this.pageAllFreeShipping ? 0 : 1;
      this.freeShippingBatchLoading = true;
      let done = 0;
      try {
        for (const row of rows) {
          if (!row.skuId) {
            continue;
          }
          await request({
            url: `/product/skuinfo/${row.skuId}/free-shipping`,
            method: "post",
            params: { freeShipping: target },
          });
          row.freeShipping = target;
          done++;
        }
        this.$modal.msgSuccess((target === 1 ? "已把本页 " : "已取消本页 ") + `${done} 个商品的包邮`);
      } catch (e) {
        this.$modal.msgError(`批量设置中断：成功 ${done} / 共 ${rows.length}`);
      } finally {
        this.freeShippingBatchLoading = false;
      }
    },
    money(value) {
      if (value === null || value === undefined) {
        return "-";
      }
      return "¥" + Number(value).toLocaleString("zh-CN", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    },
    sizeChangeHandle(val) {
      this.pageSize = val;
      this.pageIndex = 1;
      this.getDataList();
    },
    currentChangeHandle(val) {
      this.pageIndex = val;
      this.getDataList();
    },
    selectionChangeHandle(val) {
      this.dataListSelections = val;
    },
  },
  mounted() {
    this.catPathSub = PubSub.subscribe("catPath", (msg, val) => {
      this.dataForm.catelogId = val[val.length - 1];
    });
    this.brandIdSub = PubSub.subscribe("brandId", (msg, val) => {
      this.dataForm.brandId = val;
    });
  },
  beforeUnmount() {
    PubSub.unsubscribe(this.catPathSub);
    PubSub.unsubscribe(this.brandIdSub);
  },
};
</script>

<style scoped>
.range-sep {
  margin: 0 6px;
  color: #c0c4cc;
}

.muted {
  color: #c0c4cc;
  font-size: 12px;
}

/* 表头带 tooltip 的列：虚线提示可悬停 */
.th-tip {
  border-bottom: 1px dashed #c0c4cc;
  cursor: help;
}

/* 操作列：三个动作一行放得下，不再折行 */
.op-cell {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  white-space: nowrap;
}

.op-more {
  padding-left: 0;
}

.images__form {
  margin-bottom: 4px;
}

.images__empty {
  margin: 12px 0 0;
  font-size: 13px;
  color: #909399;
  text-align: center;
}
</style>
/* 表头「包邮 + 一键开关」 */
.th-free {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
}
