<template>
  <div>
    <div class="layout-wrapper">
      <div class="steps-wrapper">
        <el-steps direction="vertical" :active="step" finish-status="success">
          <el-step title="基本信息"></el-step>
          <el-step title="规格参数"></el-step>
          <el-step title="销售属性"></el-step>
          <el-step title="确认商品信息"></el-step>
          <el-step title="保存完成"></el-step>
        </el-steps>
      </div>
      <div class="content-wrapper">
        <div v-show="step == 0">
          <el-card class="box-card" shadow="never">
            <el-form ref="spuBaseForm" :model="spu" label-width="120px" :rules="spuBaseInfoRules" label-position="right"
              class="spu-form">

              <!-- 基础信息 -->
              <div class="form-section-title">基础信息</div>
              <el-form-item prop="spuName">
                <template #label>
                  商品名称
                  <el-tooltip content="商品的完整名称，展示在商品列表和详情页" placement="top">
                    <el-icon class="help-icon">
                      <QuestionFilled />
                    </el-icon>
                  </el-tooltip>
                </template>
                <el-input v-model="spu.spuName" maxlength="100" show-word-limit style="width:500px"
                  placeholder="请输入商品名称"></el-input>
              </el-form-item>
              <el-form-item prop="spuDescription">
                <template #label>
                  商品描述
                  <el-tooltip content="简短的商品卖点描述，显示在商品列表" placement="top">
                    <el-icon class="help-icon">
                      <QuestionFilled />
                    </el-icon>
                  </el-tooltip>
                </template>
                <el-input v-model="spu.spuDescription" maxlength="200" show-word-limit style="width:500px"
                  placeholder="一句话描述商品卖点"></el-input>
              </el-form-item>
              <el-form-item prop="catalogId">
                <template #label>
                  选择分类
                  <el-tooltip content="商品所属的三级分类，用于前台导航" placement="top">
                    <el-icon class="help-icon">
                      <QuestionFilled />
                    </el-icon>
                  </el-tooltip>
                </template>
                <category-cascader style="width:500px"></category-cascader>
              </el-form-item>
              <el-form-item prop="brandId">
                <template #label>
                  选择品牌
                  <el-tooltip content="商品品牌，品牌管理中先添加" placement="top">
                    <el-icon class="help-icon">
                      <QuestionFilled />
                    </el-icon>
                  </el-tooltip>
                </template>
                <brand-select style="width:500px"></brand-select>
              </el-form-item>

              <!-- 物流信息 -->
              <div class="form-section-title">物流信息</div>
              <el-form-item prop="weight">
                <template #label>
                  <span class="inline-label">
                    商品重量(Kg)
                    <el-tooltip content="用于运费计算，精确到克" placement="top">
                      <el-icon class="help-icon">
                        <QuestionFilled />
                      </el-icon>
                    </el-tooltip>
                  </span>
                </template>
                <el-input-number v-model.number="spu.weight" :min="0" :precision="3" :step="0.1" :controls="true"
                  controls-position="right" style="width:200px"></el-input-number>
              </el-form-item>
              <el-form-item prop="freeShipping">
                <template #label>
                  <span class="inline-label">
                    是否包邮
                    <el-tooltip content="包邮=运费由商家承担，买家结算时不付这段运费；不包邮=按运费规则向买家收取"
                      placement="top">
                      <el-icon class="help-icon">
                        <QuestionFilled />
                      </el-icon>
                    </el-tooltip>
                  </span>
                </template>
                <el-switch v-model="spu.freeShipping" :active-value="1" :inactive-value="0" active-text="包邮"
                  inactive-text="不包邮"></el-switch>
              </el-form-item>

              <!-- 营销信息 -->
              <div class="form-section-title">营销信息</div>
              <el-form-item label="设置积分">
                <template #label>
                  设置积分
                  <el-tooltip content="用户购买该商品后获得的金币和成长值" placement="top">
                    <el-icon class="help-icon">
                      <QuestionFilled />
                    </el-icon>
                  </el-tooltip>
                </template>
                <div class="bounds-row">
                  <span class="bounds-label">金币</span>
                  <el-input-number style="width:130px" v-model="spu.bounds.buyBounds" :min="0"
                    controls-position="right"></el-input-number>
                  <span class="bounds-label">成长值</span>
                  <el-input-number style="width:130px" v-model="spu.bounds.growBounds" :min="0"
                    controls-position="right"></el-input-number>
                </div>
              </el-form-item>

              <!-- 内容信息 -->
              <div class="form-section-title">内容信息</div>
              <el-form-item prop="decript">
                <template #label>
                  商品介绍
                  <el-tooltip content="商品详情页的详细描述，支持富文本或纯文本" placement="top">
                    <el-icon class="help-icon">
                      <QuestionFilled />
                    </el-icon>
                  </el-tooltip>
                </template>
                <el-input type="textarea" v-model="spu.decript" :rows="6" maxlength="2000" show-word-limit
                  resize="vertical" style="max-width:600px" placeholder="请输入商品详细介绍..."></el-input>
              </el-form-item>

              <el-form-item prop="images">
                <template #label>
                  商品图集
                  <el-tooltip content="商品主图，建议上传 3-9 张高清图片" placement="top">
                    <el-icon class="help-icon">
                      <QuestionFilled />
                    </el-icon>
                  </el-tooltip>
                </template>
                <ImageUpload v-model="imageUrls" :limit="9" :fileSize="10"></ImageUpload>
              </el-form-item>

              <el-form-item class="form-actions">
                <el-button type="success" :disabled="!baseFormValid" @click="collectSpuBaseInfo">
                  下一步：设置基本参数
                </el-button>
              </el-form-item>
            </el-form>
          </el-card>
        </div>
        <div v-show="step == 1">
          <el-card class="box-card">
            <el-tabs tab-position="left" style="width:98%">
              <el-tab-pane :label="group.attrGroupName" v-for="(group, gidx) in dataResp.attrGroups"
                :key="group.attrGroupId">
                <!-- 遍历属性,每个tab-pane对应一个表单，每个属性是一个表单项  spu.baseAttrs[0] = [{attrId:xx,val:}]-->
                <el-form ref="form" :model="spu">
                  <el-form-item :label="attr.attrName" v-for="(attr, aidx) in group.attrs" :key="attr.attrId">
                    <el-input v-model="dataResp.baseAttrs[gidx][aidx].attrId" type="hidden" v-show="false"></el-input>
                    <el-select v-model="dataResp.baseAttrs[gidx][aidx].attrValues" :multiple="attr.valueType == 1"
                      filterable allow-create default-first-option placeholder="请选择或输入值">
                      <el-option v-for="(val, vidx) in attr.valueSelect.split(';')" :key="vidx" :label="val"
                        :value="val"></el-option>
                    </el-select>
                    <el-checkbox v-model="dataResp.baseAttrs[gidx][aidx].showDesc" :true-label="1"
                      :false-label="0">快速展示</el-checkbox>
                  </el-form-item>
                </el-form>
              </el-tab-pane>
            </el-tabs>
            <div style="margin:auto">
              <el-button type="primary" @click="step = 0">上一步</el-button>
              <el-button type="success" @click="generateSaleAttrs">下一步：设置销售属性</el-button>
            </div>
          </el-card>
        </div>
        <div v-show="step == 2">
          <el-card class="box-card">
            <el-card class="box-card">
              <template #header>
                <div class="clearfix">
                  <span>选择销售属性</span>
                  <el-form ref="saleform" :model="spu">
                    <el-form-item :label="attr.attrName" v-for="(attr, aidx) in dataResp.saleAttrs" :key="attr.attrId">
                      <el-input v-model="dataResp.tempSaleAttrs[aidx].attrId" type="hidden" v-show="false"></el-input>
                      <el-checkbox-group v-model="dataResp.tempSaleAttrs[aidx].attrValues">
                        <el-checkbox v-if="dataResp.saleAttrs[aidx].valueSelect != ''" :label="val"
                          v-for="val in dataResp.saleAttrs[aidx].valueSelect.split(';')" :key="val"></el-checkbox>
                        <div style="margin-left:20px;display:inline">
                          <el-button v-show="!inputVisible[aidx].view" class="button-new-tag" size="small"
                            @click="showInput(aidx)">+自定义</el-button>
                          <el-input v-show="inputVisible[aidx].view" v-model="inputValue[aidx].val"
                            :ref="'saveTagInput' + aidx" size="small" style="width:150px"
                            @keyup.enter="handleInputConfirm(aidx)" @blur="handleInputConfirm(aidx)"></el-input>
                        </div>
                      </el-checkbox-group>
                    </el-form-item>
                  </el-form>
                </div>
              </template>
              <el-button type="primary" @click="step = 1">上一步</el-button>
              <el-button type="success" @click="generateSkus">下一步：确认商品信息</el-button>
            </el-card>
          </el-card>
        </div>
        <div v-show="step == 3">
          <el-card class="box-card">
            <el-table :data="spu.skus" style="width: 100%">
              <el-table-column label="属性组合">
                <el-table-column :label="item.attrName" v-for="(item, index) in dataResp.tableAttrColumn"
                  :key="item.attrId">
                  <template #default="scope">
                    <span style="margin-left: 10px">{{ scope.row.attr[index].attrValue }}</span>
                  </template>
                </el-table-column>
              </el-table-column>
              <el-table-column label="商品名称" prop="skuName">
                <template #default="scope">
                  <el-input v-model="scope.row.skuName"></el-input>
                </template>
              </el-table-column>
              <el-table-column label="标题" prop="skuTitle">
                <template #default="scope">
                  <el-input v-model="scope.row.skuTitle"></el-input>
                </template>
              </el-table-column>
              <el-table-column label="副标题" prop="skuSubtitle">
                <template #default="scope">
                  <el-input v-model="scope.row.skuSubtitle"></el-input>
                </template>
              </el-table-column>
              <el-table-column label="价格" prop="price">
                <template #default="scope">
                  <el-input v-model="scope.row.price"></el-input>
                </template>
              </el-table-column>
              <el-table-column type="expand">
                <template #default="scope">
                  <el-row>
                    <el-col :span="24">
                      <label style="display:block;float:left">选择图集 或</label>
                      <el-input type="textarea" style="float:left;margin-left:10px;" v-model="uploadImages"></el-input>
                    </el-col>
                    <el-col :span="24">
                      <el-divider></el-divider>
                    </el-col>
                    <el-col :span="24">
                      <el-card style="width:170px;float:left;margin-left:15px;margin-top:15px;"
                        :body-style="{ padding: '0px' }" v-for="(img, index) in spu.images" :key="index">
                        <img :src="img" style="width:160px;height:120px" />
                        <div style="padding: 14px;">
                          <el-row>
                            <el-col :span="12">
                              <el-checkbox v-model="scope.row.images[index].imgUrl" :true-label="img"
                                false-label></el-checkbox>
                            </el-col>
                            <el-col :span="12">
                              <el-tag v-if="scope.row.images[index].defaultImg == 1">
                                <input type="radio" checked :name="scope.row.skuName"
                                  @change="checkDefaultImg(scope.row, index, img)" />设为默认
                              </el-tag>
                              <el-tag v-else>
                                <input type="radio" :name="scope.row.skuName"
                                  @change="checkDefaultImg(scope.row, index, img)" />设为默认
                              </el-tag>
                            </el-col>
                          </el-row>
                        </div>
                      </el-card>
                    </el-col>
                  </el-row>
                  <!-- 折扣，满减，会员价 -->
                  <el-form :model="scope.row">
                    <el-row>
                      <el-col :span="24">
                        <el-form-item label="设置折扣">
                          <label>满</label>
                          <el-input-number style="width:160px" :min="0" controls-position="right"
                            v-model="scope.row.fullCount"></el-input-number>
                          <label>件</label>

                          <label style="margin-left:15px;">打</label>
                          <el-input-number style="width:160px" v-model="scope.row.discount" :precision="2" :max="1"
                            :min="0" :step="0.01" controls-position="right"></el-input-number>
                          <label>折</label>
                          <el-checkbox v-model="scope.row.countStatus" :true-label="1"
                            :false-label="0">可叠加优惠</el-checkbox>
                        </el-form-item>
                      </el-col>
                      <el-col :span="24">
                        <el-form-item label="设置满减">
                          <label>满</label>
                          <el-input-number style="width:160px" v-model="scope.row.fullPrice" :step="100" :min="0"
                            controls-position="right"></el-input-number>
                          <label>元</label>
                          <label style="margin-left:15px;">减</label>
                          <el-input-number style="width:160px" v-model="scope.row.reducePrice" :step="10" :min="0"
                            controls-position="right"></el-input-number>
                          <label>元</label>
                          <el-checkbox v-model="scope.row.priceStatus" :true-label="1"
                            :false-label="0">可叠加优惠</el-checkbox>
                        </el-form-item>
                      </el-col>

                      <el-col :span="24">
                        <el-form-item label="设置会员价" v-if="scope.row.memberPrice.length > 0">
                          <br />
                          <!--   @change="handlePriceChange(scope,mpidx,$event)" -->
                          <el-form-item v-for="(mp, mpidx) in scope.row.memberPrice" :key="mp.id">
                            {{ mp.name }}
                            <el-input-number style="width:160px" v-model="scope.row.memberPrice[mpidx].price"
                              :precision="2" :min="0" controls-position="right"></el-input-number>
                          </el-form-item>
                        </el-form-item>
                      </el-col>
                    </el-row>
                  </el-form>
                </template>
              </el-table-column>
            </el-table>
            <el-button type="primary" @click="step = 2">上一步</el-button>
            <el-button type="success" @click="submitSkus">下一步：保存商品信息</el-button>
          </el-card>
        </div>
        <div v-show="step == 4">
          <el-card class="box-card">
            <h1>保存成功</h1>
            <el-button type="primary" @click="addAgian">继续添加</el-button>
          </el-card>
        </div>
      </div>
    </div>
  </div>
</template>

<script>
import PubSub from '@/utils/pubsub'
import { QuestionFilled } from '@element-plus/icons-vue'
import CategoryCascader from "../common/category-cascader";
import BrandSelect from "../common/brand-select";
import request from '@/utils/request'
export default {
  name: "ProductSpuAdd",
  //import引入的组件需要注入到对象中才能使用
  components: { CategoryCascader, BrandSelect },
  props: {},
  data() {
    return {
      catPathSub: null,
      brandIdSub: null,
      uploadDialogVisible: false,
      uploadImages: [],
      imageUrls: '', // 用于 ImageUpload 组件绑定（逗号分隔的字符串）
      step: 0,
      //spu_name  spu_description  catalog_id  brand_id  weight  publish_status
      spu: {
        //要提交的数据
        spuName: "",
        spuDescription: "",
        catalogId: 0,
        brandId: "",
        weight: "",
        publishStatus: 0,
        // 是否包邮[0-不包邮；1-包邮]，字段名和 SpuSaveVo / SpuInfoEntity 保持一致
        freeShipping: 0,
        decript: [], //商品详情
        images: [], //商品图集，最后sku也可以新增
        bounds: {
          //积分
          buyBounds: 0,
          growBounds: 0
        },
        baseAttrs: [], //基本属性
        skus: [] //所有sku信息
      },
      spuBaseInfoRules: {
        spuName: [
          { required: true, message: "请输入商品名字", trigger: "blur" }
        ],
        spuDescription: [
          { required: true, message: "请编写一个简单描述", trigger: "blur" }
        ],
        catalogId: [
          { required: true, message: "请选择一个分类", trigger: "blur" }
        ],
        brandId: [
          { required: true, message: "请选择一个品牌", trigger: "blur" }
        ],
        decript: [
          { required: true, message: "请上传商品详情图集", trigger: "blur" }
        ],
        images: [
          { required: true, message: "请上传商品图片集", trigger: "blur" }
        ],
        weight: [
          {
            type: "number",
            required: true,
            message: "请填写正确的重量值",
            trigger: "blur"
          }
        ]
      },
      dataResp: {
        //后台返回的所有数据
        attrGroups: [],
        baseAttrs: [],
        saleAttrs: [],
        tempSaleAttrs: [],
        tableAttrColumn: [],
        memberLevels: [],
        steped: [false, false, false, false, false]
      },
      inputVisible: [],
      inputValue: []
    };
  },
  //计算属性 类似于data概念
  computed: {
    // 基础表单是否全部校验通过，控制下一步按钮是否可点
    baseFormValid() {
      if (!this.spu.spuName || !this.spu.spuDescription) return false;
      if (!this.spu.catalogId || !this.spu.brandId) return false;
      if (this.spu.weight === '' || this.spu.weight === null || this.spu.weight < 0) return false;
      if (!this.spu.decript || this.spu.decript.length === 0) return false;
      if (!this.spu.images || this.spu.images.length === 0) return false;
      return true;
    }
  },
  //监控data中的数据变化
  watch: {
    // 监听 ImageUpload 组件的输出，将逗号分隔的字符串转为数组赋值给 spu.images
    imageUrls(val) {
      let arr = val ? val.split(',').filter(item => item.trim()) : [];
      this.spu.images = arr;
      // 如果 SKU 已生成，同步更新 SKU 的 images
      if (this.spu.skus.length > 0) {
        this.spu.skus.forEach((item, index) => {
          let len = arr.length - this.spu.skus[index].images.length;
          if (len > 0) {
            let imgs = new Array(len);
            imgs = imgs.fill({ imgUrl: "", defaultImg: 0 });
            this.spu.skus[index].images = item.images.concat(imgs);
          }
        });
      }
    },
    uploadImages(val) {
      //扩展每个skus里面的imgs选项
      let imgArr = Array.from(new Set(this.spu.images.concat(val)));

      //{imgUrl:"",defaultImg:0} 由于concat每次迭代上次，有很多重复。所以我们必须得到上次+这次的总长

      this.spu.skus.forEach((item, index) => {
        let len = imgArr.length - this.spu.skus[index].images.length; //还差这么多
        if (len > 0) {
          let imgs = new Array(len);
          imgs = imgs.fill({ imgUrl: "", defaultImg: 0 });
          this.spu.skus[index].images = item.images.concat(imgs);
        }
      });

      this.spu.images = imgArr; //去重
      // 同步更新 imageUrls
      this.imageUrls = imgArr.join(',');
      console.log("this.spu.skus", this.spu.skus);
    }
  },
  //方法集合
  methods: {
    addAgian() {
      this.step = 0;
      this.resetSpuData();
    },
    resetSpuData() {
      this.spu = {
        spuName: "",
        spuDescription: "",
        catalogId: 0,
        brandId: "",
        weight: "",
        publishStatus: 0,
        decript: [],
        images: [],
        bounds: {
          buyBounds: 0,
          growBounds: 0
        },
        baseAttrs: [],
        skus: []
      };
    },
    handlePriceChange(scope, mpidx, e) {
      this.spu.skus[scope.$index].memberPrice[mpidx].price = e;
    },
    getMemberLevels() {
      request({
        url: "/member/memberlevel/list",
        method: "get",
        params: {
          page: 1,
          limit: 500
        }
      })
        .then(response => {
          this.dataResp.memberLevels = response.page.list;
        })
        .catch(e => {
          console.log(e);
        });
    },
    showInput(idx) {
      console.log("``````", this.view);
      this.inputVisible[idx].view = true;
      // this.$refs['saveTagInput'+idx].$refs.input.focus();
    },
    checkDefaultImg(row, index, img) {
      console.log("默认图片", row, index);
      //这个图片被选中了，
      row.images[index].imgUrl = img; //默认选中
      row.images[index].defaultImg = 1; //修改标志位;
      //修改其他人的标志位
      row.images.forEach((item, idx) => {
        if (idx != index) {
          row.images[idx].defaultImg = 0;
        }
      });
    },
    handleInputConfirm(idx) {
      let inputValue = this.inputValue[idx].val;
      if (inputValue) {
        // this.dynamicTags.push(inputValue);
        if (this.dataResp.saleAttrs[idx].valueSelect == "") {
          this.dataResp.saleAttrs[idx].valueSelect = inputValue;
        } else {
          this.dataResp.saleAttrs[idx].valueSelect += ";" + inputValue;
        }
      }
      this.inputVisible[idx].view = false;
      this.inputValue[idx].val = "";
    },
    collectSpuBaseInfo() {
      //spuBaseForm
      this.$refs.spuBaseForm.validate(valid => {
        if (valid) {
          this.step = 1;
          this.showBaseAttrs();
        } else {
          return false;
        }
      });
    },
    generateSaleAttrs() {
      //把页面绑定的所有attr处理到spu里面,这一步都要做
      this.spu.baseAttrs = [];
      this.dataResp.baseAttrs.forEach(item => {
        item.forEach(attr => {
          let { attrId, attrValues, showDesc } = attr;
          //跳过没有录入值的属性
          if (attrValues != "") {
            if (attrValues instanceof Array) {
              //多个值用;隔开
              attrValues = attrValues.join(";");
            }
            this.spu.baseAttrs.push({ attrId, attrValues, showDesc });
          }
        });
      });
      console.log("baseAttrs", this.spu.baseAttrs);
      this.step = 2;
      this.getShowSaleAttr();
    },
    generateSkus() {
      this.step = 3;

      //根据笛卡尔积运算进行生成sku
      let selectValues = [];
      this.dataResp.tableAttrColumn = [];
      this.dataResp.tempSaleAttrs.forEach(item => {
        if (item.attrValues.length > 0) {
          selectValues.push(item.attrValues);
          this.dataResp.tableAttrColumn.push(item);
        }
      });

      let descartes = this.descartes(selectValues);
      //[["黑色","6GB","移动"],["黑色","6GB","联通"],["黑色","8GB","移动"],["黑色","8GB","联通"],
      //["白色","6GB","移动"],["白色","6GB","联通"],["白色","8GB","移动"],["白色","8GB","联通"],
      //["蓝色","6GB","移动"],["蓝色","6GB","联通"],["蓝色","8GB","移动"],["蓝色","8GB","联通"]]
      console.log("生成的组合", JSON.stringify(descartes));
      //有多少descartes就有多少sku
      let skus = [];

      descartes.forEach((descar, descaridx) => {
        let attrArray = []; //sku属性组
        descar.forEach((de, index) => {
          //构造saleAttr信息
          let saleAttrItem = {
            attrId: this.dataResp.tableAttrColumn[index].attrId,
            attrName: this.dataResp.tableAttrColumn[index].attrName,
            attrValue: de
          };
          attrArray.push(saleAttrItem);
        });
        //先初始化几个images，后面的上传还要加
        let imgs = [];
        this.spu.images.forEach((img, idx) => {
          imgs.push({ imgUrl: "", defaultImg: 0 });
        });

        //会员价，也必须在循环里面生成，否则会导致数据绑定问题
        let memberPrices = [];
        if (this.dataResp.memberLevels.length > 0) {
          for (let i = 0; i < this.dataResp.memberLevels.length; i++) {
            if (this.dataResp.memberLevels[i].priviledgeMemberPrice == 1) {
              memberPrices.push({
                id: this.dataResp.memberLevels[i].id,
                name: this.dataResp.memberLevels[i].name,
                price: 0
              });
            }
          }
        }
        //;descaridx，判断如果之前有就用之前的值;
        let res = this.hasAndReturnSku(this.spu.skus, descar);
        if (res === null) {
          skus.push({
            attr: attrArray,
            skuName: this.spu.spuName + " " + descar.join(" "),
            price: 0,
            skuTitle: this.spu.spuName + " " + descar.join(" "),
            skuSubtitle: "",
            images: imgs,
            descar: descar,
            fullCount: 0,
            discount: 0,
            countStatus: 0,
            fullPrice: 0.0,
            reducePrice: 0.0,
            priceStatus: 0,
            memberPrice: new Array().concat(memberPrices)
          });
        } else {
          skus.push(res);
        }
      });
      this.spu.skus = skus;
      console.log("结果!!!", this.spu.skus, this.dataResp.tableAttrColumn);
    },
    //判断如果包含之前的sku的descar组合，就返回这个sku的详细信息；
    hasAndReturnSku(skus, descar) {
      let res = null;
      if (skus.length > 0) {
        for (let i = 0; i < skus.length; i++) {
          if (skus[i].descar.join(" ") == descar.join(" ")) {
            res = skus[i];
          }
        }
      }
      return res;
    },
    getShowSaleAttr() {
      //获取当前分类可以使用的销售属性
      if (!this.dataResp.steped[1]) {
        request({
          url: `/product/attr/sale/list/${this.spu.catalogId}`,
          method: "get",
          params: {
            page: 1,
            limit: 500
          }
        }).then(response => {
          this.dataResp.saleAttrs = response.page.list;
          response.page.list.forEach(item => {
            this.dataResp.tempSaleAttrs.push({
              attrId: item.attrId,
              attrValues: [],
              attrName: item.attrName
            });
            this.inputVisible.push({ view: false });
            this.inputValue.push({ val: "" });
          });
          this.dataResp.steped[1] = true;
        });
      }
    },
    showBaseAttrs() {
      if (!this.dataResp.steped[0]) {
        request({
          url: `/product/attrgroup/${this.spu.catalogId}/withattr`,
          method: "get",
          params: {}
        }).then(response => {
          //先对表单的baseAttrs进行初始化
          response.data.forEach(item => {
            let attrArray = [];
            item.attrs.forEach(attr => {
              attrArray.push({
                attrId: attr.attrId,
                attrValues: "",
                showDesc: attr.showDesc
              });
            });
            this.dataResp.baseAttrs.push(attrArray);
          });
          this.dataResp.steped[0] = 0;
          this.dataResp.attrGroups = response.data;
        });
      }
    },

    submitSkus() {
      console.log("~~~~~", JSON.stringify(this.spu));
      this.$modal
        .confirm("将要提交商品数据，需要一小段时间，是否继续?")
        .then(() => {
          request({
            url: "/product/spuinfo/save",
            method: "post",
            data: this.spu
          }).then(response => {
            if (response.code == 0) {
              this.$modal.msgSuccess("新增商品成功!");
              this.step = 4;
            } else {
              this.$modal.msgError("保存失败，原因【" + response.msg + "】");
            }
          });
        })
        .catch(e => {
          console.log(e);
          this.$modal.msg("已取消");
        });
    },
    //笛卡尔积运算
    descartes(list) {
      //parent上一级索引;count指针计数
      var point = {};

      var result = [];
      var pIndex = null;
      var tempCount = 0;
      var temp = [];

      //根据参数列生成指针对象
      for (var index in list) {
        if (typeof list[index] == "object") {
          point[index] = { parent: pIndex, count: 0 };
          pIndex = index;
        }
      }

      //单维度数据结构直接返回
      if (pIndex == null) {
        return list;
      }

      //动态生成笛卡尔积
      while (true) {
        for (var index in list) {
          tempCount = point[index]["count"];
          temp.push(list[index][tempCount]);
        }

        //压入结果数组
        result.push(temp);
        temp = [];

        //检查指针最大值问题
        while (true) {
          if (point[index]["count"] + 1 >= list[index].length) {
            point[index]["count"] = 0;
            pIndex = point[index]["parent"];
            if (pIndex == null) {
              return result;
            }

            //赋值parent进行再次检查
            index = pIndex;
          } else {
            point[index]["count"]++;
            break;
          }
        }
      }
    }
  },
  //生命周期 - 创建完成（可以访问当前this实例）
  created() { },
  //生命周期 - 挂载完成（可以访问DOM元素）
  mounted() {
    this.catPathSub = PubSub.subscribe("catPath", (msg, val) => {
      this.spu.catalogId = val[val.length - 1];
    });
    this.brandIdSub = PubSub.subscribe("brandId", (msg, val) => {
      this.spu.brandId = val;
    });
    this.getMemberLevels();
  },
  beforeCreate() { }, //生命周期 - 创建之前
  beforeMount() { }, //生命周期 - 挂载之前
  beforeUpdate() { }, //生命周期 - 更新之前
  updated() { }, //生命周期 - 更新之后
  beforeUnmount() {
    PubSub.unsubscribe(this.catPathSub);
    PubSub.unsubscribe(this.brandIdSub);
  }, //生命周期 - 销毁之前
  unmounted() { }, //生命周期 - 销毁完成
  activated() { } //如果页面有keep-alive缓存功能，这个函数会触发
};
</script>
<style scoped>
.layout-wrapper {
  display: flex;
  align-items: flex-start;
  padding: 20px;
  gap: 24px;
}

.steps-wrapper {
  flex-shrink: 0;
  width: 140px;
  padding-top: 20px;
}

/* 竖向步骤条：拉开盘与间距，让 5 个步骤分散开 */
.steps-wrapper :deep(.el-step.is-vertical) {
  padding-bottom: 20px;
}

.steps-wrapper :deep(.el-step.is-vertical:last-child) {
  padding-bottom: 0;
}

.content-wrapper {
  flex: 1;
  min-width: 0;
}

/* 卡片样式 */
:deep(.box-card) {
  border-radius: 8px;
  border: 1px solid #ebeef5;
  box-shadow: 0 1px 4px rgba(0, 21, 41, 0.05);
}

/* 表单分组标题 */
.form-section-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  margin: 24px 0 16px 0;
  padding-left: 10px;
  border-left: 3px solid #67c23a;
}

.form-section-title:first-child {
  margin-top: 0;
}

/* label 内联容器，保证文字和图标在同一行 */
.inline-label {
  display: inline-flex;
  align-items: center;
  white-space: nowrap;
}

/* tooltip 帮助图标 */
.help-icon {
  margin-left: 4px;
  color: #909399;
  font-size: 14px;
  cursor: help;
}

.help-icon:hover {
  color: #409eff;
}

/* 积分输入行 */
.bounds-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.bounds-label {
  color: #606266;
  font-size: 14px;
}

/* 表单底部按钮 */
.form-actions {
  margin-top: 32px;
  padding-top: 24px;
  border-top: 1px solid #ebeef5;
}

/* 按钮禁用状态优化 */
:deep(.el-button.is-disabled) {
  opacity: 0.5;
}
</style>