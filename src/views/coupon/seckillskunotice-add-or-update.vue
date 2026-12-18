<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    v-model="visible"
  >
    <el-form
      :model="dataForm"
      :rules="dataRule"
      ref="dataForm"
      @keyup.enter="dataFormSubmit()"
      label-width="120px"
    >
      <el-form-item label="member_id" prop="memberId">
        <el-input v-model="dataForm.memberId" placeholder="member_id"></el-input>
      </el-form-item>
      <el-form-item label="sku_id" prop="skuId">
        <el-input v-model="dataForm.skuId" placeholder="sku_id"></el-input>
      </el-form-item>
      <el-form-item label="活动场次id" prop="sessionId">
        <el-input v-model="dataForm.sessionId" placeholder="活动场次id"></el-input>
      </el-form-item>
      <el-form-item label="订阅时间" prop="subcribeTime">
        <el-input v-model="dataForm.subcribeTime" placeholder="订阅时间"></el-input>
      </el-form-item>
      <el-form-item label="发送时间" prop="sendTime">
        <el-input v-model="dataForm.sendTime" placeholder="发送时间"></el-input>
      </el-form-item>
      <el-form-item label="通知方式" prop="noticeType">
        <el-select v-model="dataForm.noticeType" placeholder="请选择">
          <el-option  label="短信" :value="0"></el-option>
          <el-option  label="邮件" :value="1"></el-option>
        </el-select>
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
export default {
  name: 'CouponSeckillskunoticeAddOrUpdate',
  data() {
    return {
      visible: false,
      dataForm: {
        id: 0,
        memberId: "",
        skuId: "",
        sessionId: "",
        subcribeTime: "",
        sendTime: "",
        noticeType: ""
      },
      dataRule: {
        memberId: [
          { required: true, message: "member_id不能为空", trigger: "blur" }
        ],
        skuId: [{ required: true, message: "sku_id不能为空", trigger: "blur" }],
        sessionId: [
          { required: true, message: "活动场次id不能为空", trigger: "blur" }
        ],
        subcribeTime: [
          { required: true, message: "订阅时间不能为空", trigger: "blur" }
        ],
        sendTime: [
          { required: true, message: "发送时间不能为空", trigger: "blur" }
        ],
        noticeType: [
          {
            required: true,
            message: "通知方式不能为空",
            trigger: "blur"
          }
        ]
      }
    };
  },
  methods: {
    init(id) {
      this.dataForm.id = id || 0;
      this.visible = true;
      this.$nextTick(() => {
        this.$refs["dataForm"].resetFields();
        if (this.dataForm.id) {
          request({
            url: `/coupon/seckillskunotice/info/${this.dataForm.id}`,
            method: "get"
          }).then(response => {
            if (response && response.code === 0) {
              this.dataForm.memberId = response.seckillSkuNotice.memberId;
              this.dataForm.skuId = response.seckillSkuNotice.skuId;
              this.dataForm.sessionId = response.seckillSkuNotice.sessionId;
              this.dataForm.subcribeTime = response.seckillSkuNotice.subcribeTime;
              this.dataForm.sendTime = response.seckillSkuNotice.sendTime;
              this.dataForm.noticeType = response.seckillSkuNotice.noticeType;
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
            url: `/coupon/seckillskunotice/${
              !this.dataForm.id ? "save" : "update"
            }`,
            method: "post",
            data: {
              id: this.dataForm.id || undefined,
              memberId: this.dataForm.memberId,
              skuId: this.dataForm.skuId,
              sessionId: this.dataForm.sessionId,
              subcribeTime: this.dataForm.subcribeTime,
              sendTime: this.dataForm.sendTime,
              noticeType: this.dataForm.noticeType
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
