<template>
  <el-dialog :title="!dataForm.id ? '新增' : '修改'" :close-on-click-modal="false" v-model="visible" width="600px"
    top="25vh">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" @keyup.enter="dataFormSubmit()" label-width="120px">
      <el-form-item label="活动标题" prop="title">
        <el-input v-model="dataForm.title" placeholder="活动标题" style="width: 360px"></el-input>
      </el-form-item>
      <el-form-item label="生效日期" prop="timeRange">
        <el-date-picker v-model="dataForm.timeRange" type="datetimerange" range-separator="至" start-placeholder="开始日期"
          end-placeholder="结束日期" style="width: 360px"></el-date-picker>
      </el-form-item>
      <el-form-item label="上下线状态" prop="status">
        <el-select v-model="dataForm.status" placeholder="上下线状态" style="width: 200px">
          <el-option :value="1" label="上线"></el-option>
          <el-option :value="0" label="下线"></el-option>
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
  name: 'CouponSeckillpromotionAddOrUpdate',
  data() {
    return {
      visible: false,
      dataForm: {
        id: 0,
        title: "",
        startTime: "",
        endTime: "",
        status: 1,
        timeRange: []
      },
      dataRule: {
        title: [
          { required: true, message: "活动标题不能为空", trigger: "blur" }
        ],
        timeRange: [
          {
            required: true,
            type: "array",
            message: "请选择活动开始和结束时间",
            trigger: "change"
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
        // timeRange 没挂在 dataForm 的初始值上，resetFields 清不干净；
        // 原来编辑时用的是 push，打开第二次会变成 4 条，这里统一改成赋值
        this.dataForm.timeRange = [];
        this.dataForm.status = 1;
        if (this.dataForm.id) {
          request({
            url: `/coupon/seckillpromotion/info/${this.dataForm.id}`,
            method: "get"
          }).then(response => {
            if (response && response.code === 0) {
              const promotion = response.seckillPromotion;
              this.dataForm.title = promotion.title;
              this.dataForm.startTime = promotion.startTime;
              this.dataForm.endTime = promotion.endTime;
              this.dataForm.status = promotion.status == null ? 0 : promotion.status;
              // 回显成 2 条，别 push（push 会累加）
              this.dataForm.timeRange = promotion.startTime && promotion.endTime
                ? [promotion.startTime, promotion.endTime]
                : [];
            }
          });
        }
      });
    },
    // 表单提交
    dataFormSubmit() {
      this.$refs["dataForm"].validate(valid => {
        if (!valid) {
          return;
        }
        const range = this.dataForm.timeRange || [];
        if (range.length !== 2 || !range[0] || !range[1]) {
          this.$modal.msgWarning("请选择活动开始和结束时间");
          return;
        }
        if (new Date(range[0]).getTime() >= new Date(range[1]).getTime()) {
          this.$modal.msgWarning("结束时间必须晚于开始时间");
          return;
        }
        request({
          url: `/coupon/seckillpromotion/${!this.dataForm.id ? "save" : "update"}`,
          method: "post",
          data: {
            id: this.dataForm.id || undefined,
            title: this.dataForm.title,
            startTime: range[0],
            endTime: range[1],
            status: this.dataForm.status
            // createTime / userId 由后端写，前端不再传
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