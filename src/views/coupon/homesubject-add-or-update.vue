<template>
  <el-dialog :title="!dataForm.id ? '新增' : '修改'" :close-on-click-modal="false" v-model="visible">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" @keyup.enter="dataFormSubmit()" label-width="120px">
      <el-form-item label="专题名字" prop="name">
        <el-input v-model="dataForm.name" placeholder="专题名字" style="width: 360px"></el-input>
      </el-form-item>
      <el-form-item label="专题标题" prop="title">
        <el-input v-model="dataForm.title" placeholder="专题标题" style="width: 360px"></el-input>
      </el-form-item>
      <el-form-item label="专题副标题" prop="subTitle">
        <el-input v-model="dataForm.subTitle" placeholder="专题副标题" style="width: 360px"></el-input>
      </el-form-item>
      <el-form-item label="显示状态" prop="status">
        <el-switch v-model="dataForm.status" :active-value="1" :inactive-value="0"></el-switch>
      </el-form-item>
      <!--
        详情连接改成「先选跳转页面，再填参数」：
        手填 URL 很容易把路径写错（/couopn、/list.html?keyword= 少了等号），
        线上表现是「专题点不动」，而且后台看不出来。
        选项对应的是 C 端 fk-vue 的真实路由，最后拼成 url 存库，后端仍然只存一个字符串。
      -->
      <el-form-item label="详情连接" prop="url">
        <el-select v-model="dataForm.linkType" placeholder="选择跳转页面" style="width: 260px"
          @change="onLinkTypeChange">
          <el-option v-for="item in linkOptions" :key="item.value" :label="item.label" :value="item.value"></el-option>
        </el-select>

        <el-input v-if="needParam" v-model="dataForm.linkParam" :placeholder="paramPlaceholder"
          style="width: 260px; margin-left: 8px"></el-input>

        <el-input v-if="dataForm.linkType === 'custom'" v-model="dataForm.url" placeholder="例如 /list.html?keyword=补贴"
          style="width: 440px; margin-top: 8px"></el-input>

        <div v-if="dataForm.linkType !== 'custom'" class="link-preview">
          最终链接：<span>{{ builtUrl || '（还没填完整）' }}</span>
        </div>
      </el-form-item>
      <el-form-item label="排序" prop="sort">
        <el-select v-model="dataForm.sort" placeholder="请选择排序" style="width: 200px">
          <el-option v-for="item in sortOptions" :key="item.value" :label="item.label" :value="item.value"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="专题图片地址" prop="img">
        <oss-upload v-model="dataForm.img" />
      </el-form-item>
    </el-form>
    <template #footer>
      <span class="dialog-footer">
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" @click="dataFormSubmit()">确定</el-button>
      </span>
    </template>
  </el-dialog>
</template>

<script>
import request from '@/utils/request'
import OssUpload from '@/components/OssUpload'
export default {
  name: 'CouponHomesubjectAddOrUpdate',
  components: { OssUpload },
  data() {
    // 选项里的 param 表示该页面需要额外参数（null = 不需要）
    const linkOptions = [
      { value: 'coupon', label: '领券中心', param: null, build: () => '/coupon' },
      { value: 'seckill', label: '秒杀会场', param: null, build: () => '/seckill' },
      { value: 'home', label: '商城首页', param: null, build: () => '/' },
      { value: 'category', label: '全部分类', param: null, build: () => '/category.html' },
      { value: 'search', label: '搜索结果页（按关键词）', param: 'keyword', build: (p) => `/list.html?keyword=${encodeURIComponent(p)}` },
      { value: 'catalog', label: '搜索结果页（按分类 id）', param: 'catalogId', build: (p) => `/list.html?catalog3Id=${encodeURIComponent(p)}` },
      { value: 'sku', label: '商品详情页（按 skuId）', param: 'skuId', build: (p) => `/${encodeURIComponent(p)}.html` },
      { value: 'custom', label: '自定义链接', param: 'custom', build: (p) => String(p || '').trim() }
    ]

    // 校验用：链接是否"填完整"（选类型 + 该填的参数填了）
    const validateLink = (rule, value, callback) => {
      if (!this.dataForm.linkType) {
        return callback(new Error('请选择跳转页面'))
      }
      if (this.dataForm.linkType === 'custom') {
        return String(value || '').trim() ? callback() : callback(new Error('请填写自定义链接'))
      }
      if (this.needParam && !String(this.dataForm.linkParam || '').trim()) {
        return callback(new Error('请填写' + this.paramLabel))
      }
      callback()
    }

    return {
      visible: false,
      linkOptions,
      sortOptions: [
        { value: 1, label: '1' },
        { value: 2, label: '2' },
        { value: 3, label: '3' },
        { value: 5, label: '5' },
        { value: 10, label: '10' },
        { value: 20, label: '20' },
        { value: 50, label: '50' },
        { value: 99, label: '99' }
      ],
      dataForm: {
        id: 0,
        name: "",
        title: "",
        subTitle: "",
        status: 1,
        // url 仍是最终存库的值；linkType / linkParam 只是编辑用的中间态
        url: "",
        linkType: "coupon",
        linkParam: "",
        sort: "",
        img: ""
      },
      dataRule: {
        name: [
          { required: true, message: "专题名字不能为空", trigger: "blur" }
        ],
        title: [
          { required: true, message: "专题标题不能为空", trigger: "blur" }
        ],
        subTitle: [
          { required: true, message: "专题副标题不能为空", trigger: "blur" }
        ],
        status: [
          { required: false, message: "显示状态不能为空", trigger: "blur" }
        ],
        url: [{ required: true, validator: validateLink, trigger: "change" }],
        sort: [{ required: false, message: "排序不能为空", trigger: "change" }],
        img: [
          { required: false, message: "专题图片地址不能为空", trigger: "change" }
        ]
      }
    };
  },
  computed: {
    currentOption() {
      return this.linkOptions.find(item => item.value === this.dataForm.linkType) || null
    },
    // custom 用自己的输入框，不再显示参数输入框
    needParam() {
      const opt = this.currentOption
      return !!(opt && opt.param && opt.param !== 'custom')
    },
    paramLabel() {
      switch (this.dataForm.linkType) {
        case 'search': return '关键词'
        case 'catalog': return '三级分类 id'
        case 'sku': return 'skuId'
        default: return '参数'
      }
    },
    paramPlaceholder() {
      switch (this.dataForm.linkType) {
        case 'search': return '例如：补贴'
        case 'catalog': return '例如：225（三级分类 id）'
        case 'sku': return '例如：3'
        default: return ''
      }
    },
    // 实时回显最终会存成什么，免得运营填完不知道效果
    builtUrl() {
      return this.buildUrl()
    }
  },
  methods: {
    // 由「类型 + 参数」拼出最终 url
    buildUrl() {
      const opt = this.currentOption
      if (!opt) {
        return ''
      }
      if (opt.value === 'custom') {
        return String(this.dataForm.url || '').trim()
      }
      if (!opt.param) {
        return opt.build()
      }
      const param = String(this.dataForm.linkParam || '').trim()
      return param ? opt.build(param) : ''
    },
    // 回显时把库里的 url 反解成「类型 + 参数」，认不出来的就走自定义
    parseUrl(url) {
      const raw = String(url || '').trim()
      if (!raw) {
        return { type: 'coupon', param: '' }
      }
      if (raw === '/' || raw === '/index.html') {
        return { type: 'home', param: '' }
      }
      if (raw === '/coupon' || raw === '/coupon.html') {
        return { type: 'coupon', param: '' }
      }
      if (raw === '/seckill' || raw === '/seckill.html') {
        return { type: 'seckill', param: '' }
      }
      if (raw === '/category.html') {
        return { type: 'category', param: '' }
      }
      let matched = raw.match(/^\/list\.html\?keyword=(.+)$/)
      if (matched) {
        return { type: 'search', param: decodeURIComponent(matched[1]) }
      }
      matched = raw.match(/^\/list\.html\?catalog3Id=(\d+)$/)
      if (matched) {
        return { type: 'catalog', param: matched[1] }
      }
      matched = raw.match(/^\/(\d+)\.html$/)
      if (matched) {
        return { type: 'sku', param: matched[1] }
      }
      return { type: 'custom', param: '' }
    },
    onLinkTypeChange() {
      // 切换类型时清掉上一类型的参数，避免把关键词带到 skuId 里去
      this.dataForm.linkParam = ''
      this.$nextTick(() => {
        this.$refs["dataForm"].validateField("url")
      })
    },
    init(id) {
      this.dataForm.id = id || 0;
      this.visible = true;
      this.$nextTick(() => {
        this.$refs["dataForm"].resetFields();
        // resetFields 不会清 linkType/linkParam（没挂在 prop 上），手动归位
        this.dataForm.linkType = "coupon";
        this.dataForm.linkParam = "";
        this.dataForm.status = 1;
        if (this.dataForm.id) {
          request({
            url: `/coupon/homesubject/info/${this.dataForm.id}`,
            method: "get"
          }).then(response => {
            if (response && response.code === 0) {
              const subject = response.homeSubject;
              this.dataForm.name = subject.name;
              this.dataForm.title = subject.title;
              this.dataForm.subTitle = subject.subTitle;
              this.dataForm.status = subject.status == null ? 0 : subject.status;
              this.dataForm.sort = subject.sort;
              this.dataForm.img = subject.img;
              // 收藏的 url 反解成「类型 + 参数」，运营改的时候不用再手抄链接
              this.dataForm.url = subject.url || "";
              const parsed = this.parseUrl(subject.url);
              this.dataForm.linkType = parsed.type;
              this.dataForm.linkParam = parsed.param;
            }
          });
        }
      });
    },
    // 表单提交
    dataFormSubmit() {
      this.$refs["dataForm"].validate(valid => {
        if (valid) {
          request({
            url: `/coupon/homesubject/${!this.dataForm.id ? "save" : "update"}`,
            method: "post",
            data: {
              id: this.dataForm.id || undefined,
              name: this.dataForm.name,
              title: this.dataForm.title,
              subTitle: this.dataForm.subTitle,
              status: this.dataForm.status,
              // 只提交拼好的 url，linkType/linkParam 是纯前端中间态
              url: this.buildUrl(),
              sort: this.dataForm.sort,
              img: this.dataForm.img
            }
          }).then(response => {
            if (response && response.code === 0) {
              this.$modal.msgSuccess("操作成功");
              this.visible = false;
              this.$emit("refreshDataList");
            } else {
              this.$modal.msgError(response.msg);
            }
          });
        }
      });
    }
  }
};
</script>

<style scoped>
.link-preview {
  margin-top: 6px;
  font-size: 12px;
  line-height: 18px;
  color: #909399;
}

.link-preview span {
  color: #e1251b;
  word-break: break-all;
}
</style>
