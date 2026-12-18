<template>
  <el-dialog :title="!dataForm.id ? '新增' : '修改'" :close-on-click-modal="false" v-model="visible" width="1000px">
    <div class="dialog-body">
      <!--
        过期券只允许"改时间续期"：locked=true 时除两个时间区间外全部禁用。
        把结束时间改到当前时间之后，locked 自动变 false，其余字段随之解锁（见 computed）。
      -->
      <el-alert v-if="locked" type="warning" :closable="false" show-icon class="lock-tip"
        title="该券已过期：只能修改「有效时间 / 领取日期」" description="把任一结束时间改到当前时间之后，其余字段即可解锁" />
      <el-form :model="dataForm" :rules="dataRule" ref="dataForm" @keyup.enter="dataFormSubmit()" label-width="120px">
        <el-form-item label="优惠卷类型" prop="couponType">
          <el-select v-model="dataForm.couponType" placeholder="请选择" :disabled="locked">
            <el-option label="全场赠券" :value="0"></el-option>
            <el-option label="会员赠券" :value="1"></el-option>
            <el-option label="购物赠券" :value="2"></el-option>
            <el-option label="注册赠券" :value="3"></el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="优惠券图片" prop="couponImg">
          <oss-upload v-model="dataForm.couponImg" :class="{ 'is-readonly': locked }" />
        </el-form-item>
        <el-form-item label="优惠卷名字" prop="couponName">
          <el-input v-model="dataForm.couponName" placeholder="优惠卷名字" :disabled="locked"></el-input>
        </el-form-item>
        <el-form-item label="金额" prop="amount">
          <el-input-number :min="0" v-model="dataForm.amount" :precision="2" :disabled="locked"></el-input-number>
        </el-form-item>
        <el-form-item label="每人限领张数" prop="perLimit">
          <el-input-number :min="0" v-model="dataForm.perLimit" :disabled="locked"></el-input-number>
        </el-form-item>
        <el-form-item label="使用门槛（最小积分）" prop="minPoint">
          <el-input-number :min="0" v-model="dataForm.minPoint" :disabled="locked"></el-input-number>
        </el-form-item>
        <el-form-item label="有效时间" prop="useTimeRange">
          <el-date-picker v-model="dataForm.useTimeRange" type="daterange" range-separator="至" start-placeholder="开始时间"
            end-placeholder="结束时间"></el-date-picker>
        </el-form-item>
        <el-form-item label="使用类型" prop="useType">
          <el-select v-model="dataForm.useType" placeholder="请选择" :disabled="locked">
            <el-option :value="0" label="全场通用"></el-option>
            <el-option :value="1" label="指定分类"></el-option>
            <el-option :value="2" label="指定商品"></el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="备注" prop="note">
          <el-input v-model="dataForm.note" placeholder="备注" :disabled="locked"></el-input>
        </el-form-item>
        <el-form-item label="发行总量" prop="publishCount">
          <el-input-number v-model="dataForm.publishCount" :min="0" :disabled="locked"></el-input-number>
        </el-form-item>
        <el-form-item label="领取日期" prop="timeRange">
          <el-date-picker v-model="dataForm.timeRange" type="daterange" range-separator="至" start-placeholder="开始日期"
            end-placeholder="结束日期"></el-date-picker>
        </el-form-item>
        <el-form-item label="优惠码" prop="code">
          <el-input v-model="dataForm.code" placeholder="优惠码" :disabled="locked"></el-input>
        </el-form-item>
        <el-form-item label="领取所需等级" prop="memberLevel">
          <el-select v-model="dataForm.memberLevel" placeholder="请选择" :disabled="locked">
            <el-option :value="0" label="不限制"></el-option>
            <el-option v-for="item in memberLevels" :key="item.id" :label="item.name" :value="item.id"></el-option>
          </el-select>
        </el-form-item>
      </el-form>
    </div>
    <template #footer>
      <span class="dialog-footer">
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" @click="dataFormSubmit()">确定</el-button>
      </span>
    </template>
  </el-dialog>
</template>

<script>
import request from "@/utils/request";
import OssUpload from "@/components/OssUpload";

export default {
  name: "CouponAddOrUpdate",
  components: { OssUpload },
  data() {
    return {
      visible: false,
      memberLevels: [],
      // 打开时该券是否已过期：过期后只允许改时间续期，其余字段全锁
      expired: false,
      dataForm: {
        id: 0,
        couponType: "",
        couponImg: "",
        couponName: "",
        amount: "",
        perLimit: "",
        minPoint: "",
        startTime: "",
        endTime: "",
        useType: "",
        note: "",
        publishCount: "",
        useCount: "",
        receiveCount: "",
        enableStartTime: "",
        enableEndTime: "",
        code: "",
        memberLevel: "",
        publish: 0,
        timeRange: [],
        useTimeRange: []
      },
      dataRule: {
        couponType: [
          {
            required: true,
            message:
              "优惠卷类型不能为空",
            trigger: "change"
          }
        ],
        couponImg: [
          // 上传是选文件后由组件回填地址，不会触发 blur，必须用 change
          { required: false, message: "优惠券图片不能为空", trigger: "change" }
        ],
        couponName: [
          { required: true, message: "优惠卷名字不能为空", trigger: "blur" }
        ],
        amount: [{ required: true, message: "金额不能为空", trigger: "blur" }],
        perLimit: [
          { required: true, message: "每人限领张数不能为空", trigger: "blur" }
        ],
        minPoint: [
          { required: true, message: "使用门槛不能为空", trigger: "blur" }
        ],
        useType: [
          {
            required: true,
            message: "使用类型不能为空",
            // 下拉选完只触发 change，不触发 blur：用 blur 的话红字要等失焦才消失
            trigger: "change"
          }
        ],
        note: [{ required: false, message: "备注不能为空", trigger: "blur" }],
        publishCount: [
          { required: true, message: "发行总量不能为空", trigger: "blur" }
        ],
        // 日期区间改成校验"数组本身"。
        // 原来这两条 rules 挂在 enableStartTime / enableEndTime 上，但选择器 v-model 的是
        // timeRange / useTimeRange，那两个字段根本不会变 —— 等于完全没有校验，
        // 用户不选日期时提交，下面 dataFormSubmit 里 timeRange[0] 会直接抛 TypeError。
        useTimeRange: [
          {
            required: false,
            type: "array",
            message: "有效时间不能为空",
            trigger: "change"
          }
        ],
        timeRange: [
          {
            required: false,
            type: "array",
            message: "领取日期不能为空",
            trigger: "change"
          }
        ],
        code: [{ required: false, message: "优惠码不能为空", trigger: "blur" }],
        memberLevel: [
          {
            required: true,
            message: "可以领取的会员等级不能为空",
            trigger: "change"
          }
        ]
      }
    };
  },
  computed: {
    /**
     * 已过期的券进入只读模式：除「有效时间 / 领取日期」外全部禁用。
     * 把结束时间改到当前时间之后，locked 会自动变回 false，其余字段随之解锁。
     */
    locked() {
      if (!this.expired) {
        return false;
      }
      return !this.endTimeAfterNow();
    }
  },
  created() {
    this.getMemberLevels();
  },
  methods: {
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
        this.memberLevels = response.page.list;
      });
    },
    init(id) {
      this.dataForm.id = id || 0;
      this.visible = true;
      this.expired = false;
      this.$nextTick(() => {
        this.$refs["dataForm"].resetFields();
        // 两个日期区间没挂在 dataForm 的初始值里（是后来赋的），resetFields() 清不干净：
        // 编辑 A 再点新增，会残留 A 的日期范围。这里显式清一次。
        this.dataForm.timeRange = [];
        this.dataForm.useTimeRange = [];
        if (this.dataForm.id) {
          request({
            url: `/coupon/coupon/info/${this.dataForm.id}`,
            method: "get"
          }).then(response => {
            if (response && response.code === 0) {
              this.dataForm.couponType = response.coupon.couponType;
              this.dataForm.couponImg = response.coupon.couponImg;
              this.dataForm.couponName = response.coupon.couponName;
              this.dataForm.amount = response.coupon.amount;
              this.dataForm.perLimit = response.coupon.perLimit;
              this.dataForm.minPoint = response.coupon.minPoint;
              this.dataForm.startTime = response.coupon.startTime;
              this.dataForm.endTime = response.coupon.endTime;
              this.dataForm.useType = response.coupon.useType;
              this.dataForm.note = response.coupon.note;
              this.dataForm.publishCount = response.coupon.publishCount;
              this.dataForm.useCount = response.coupon.useCount;
              this.dataForm.receiveCount = response.coupon.receiveCount;
              this.dataForm.enableStartTime = response.coupon.enableStartTime;
              this.dataForm.enableEndTime = response.coupon.enableEndTime;
              this.dataForm.code = response.coupon.code;
              this.dataForm.memberLevel = response.coupon.memberLevel;
              this.dataForm.publish = response.coupon.publish;
              // 领取日期对应 enableStartTime / enableEndTime。
              // 原来这里错写成 startTime / endTime（复制粘贴），编辑时"领取日期"会显示成"有效时间"。
              this.dataForm.timeRange = [
                this.dataForm.enableStartTime,
                this.dataForm.enableEndTime
              ];
              // 有效时间之前漏了回显：编辑时 useTimeRange 一直是空数组，
              // 一提交就在 dataFormSubmit 里读 useTimeRange[0] 抛 TypeError
              this.dataForm.useTimeRange = [
                this.dataForm.startTime,
                this.dataForm.endTime
              ];
              // 领取结束时间（没填领取日期就退回有效时间的结束时间）
              const claimEnd = this.dataForm.enableEndTime || this.dataForm.endTime;
              this.expired = !!claimEnd && new Date(claimEnd).getTime() < Date.now();
            }
          });
        }
      });
    },
    // 表单里的结束时间是否已晚于当前时间（过期券靠它判断能不能解锁）
    endTimeAfterNow() {
      const pick = (range) => (range && range.length === 2 ? range[1] : null);
      const end = pick(this.dataForm.timeRange) || pick(this.dataForm.useTimeRange);
      return !!end && new Date(end).getTime() > Date.now();
    },
    // 区间校验：结束必须晚于开始
    checkRange(range, label) {
      if (range && range.length === 2 && range[0] && range[1]) {
        if (new Date(range[1]).getTime() <= new Date(range[0]).getTime()) {
          this.$modal.msgError(label + "的结束时间必须晚于开始时间");
          return false;
        }
      }
      return true;
    },
    // 表单提交
    dataFormSubmit() {
      this.$refs["dataForm"].validate(valid => {
        if (!valid) {
          return;
        }
        // 已过期的券只允许"改时间续期"：新的结束时间必须晚于当前时间
        if (this.expired && !this.endTimeAfterNow()) {
          this.$modal.msgError("该券已过期，请先把「领取日期」或「有效时间」的结束时间改到当前时间之后");
          return;
        }
        if (!this.checkRange(this.dataForm.useTimeRange, "有效时间")) {
          return;
        }
        if (!this.checkRange(this.dataForm.timeRange, "领取日期")) {
          return;
        }
        request({
          url: `/coupon/coupon/${!this.dataForm.id ? "save" : "update"}`,
          method: "post",
          data: {
            id: this.dataForm.id || undefined,
            couponType: this.dataForm.couponType,
            couponImg: this.dataForm.couponImg,
            couponName: this.dataForm.couponName,
            amount: this.dataForm.amount,
            perLimit: this.dataForm.perLimit,
            minPoint: this.dataForm.minPoint,
            startTime: this.dataForm.useTimeRange[0],
            endTime: this.dataForm.useTimeRange[1],
            useType: this.dataForm.useType,
            note: this.dataForm.note,
            publishCount: this.dataForm.publishCount,
            useCount: this.dataForm.useCount,
            receiveCount: this.dataForm.receiveCount,
            enableStartTime: this.dataForm.timeRange[0],
            enableEndTime: this.dataForm.timeRange[1],
            code: this.dataForm.code,
            memberLevel: this.dataForm.memberLevel,
            publish: this.dataForm.publish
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
      });
    }
  }
};
</script>

<style scoped>
.dialog-body {
  max-height: 60vh;
  overflow-y: auto;
}

.lock-tip {
  margin-bottom: 16px;
}

/* 过期只读时，图片上传整块不可点 */
.is-readonly {
  pointer-events: none;
  opacity: 0.5;
}
</style>