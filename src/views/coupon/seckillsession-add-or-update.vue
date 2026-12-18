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
      <el-form-item label="场次名称" prop="name">
        <el-input v-model="dataForm.name" placeholder="场次名称"></el-input>
      </el-form-item>
      <el-form-item label="每日开始时间" prop="startTime">
        <el-date-picker type="datetime" placeholder="每日开始时间" v-model="dataForm.startTime"></el-date-picker>
      </el-form-item>
      <el-form-item label="每日结束时间" prop="endTime">
        <el-date-picker
          type="datetime"
          placeholder="每日结束时间"
          v-model="dataForm.endTime"
          @visible-change="endTimeVisibleChange"
        ></el-date-picker>
        <div class="form-tip">保存后自动改成「下一场开始时间」，最后一场为次日第一场开始（不用手工对齐）</div>
      </el-form-item>
      <el-form-item label="启用状态" prop="status">
        <el-switch
          v-model="dataForm.status"
          :active-value="1"
          :inactive-value="0"
        ></el-switch>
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
  name: 'CouponSeckillsessionAddOrUpdate',
  data() {
    return {
      visible: false,
      dataForm: {
        id: 0,
        name: "",
        startTime: "",
        endTime: "",
        status: "",
        createTime: ""
      },
      dataRule: {
        name: [
          { required: true, message: "场次名称不能为空", trigger: "blur" }
        ],
        startTime: [
          { required: true, message: "每日开始时间不能为空", trigger: "blur" }
        ],
        endTime: [
          { required: true, message: "每日结束时间不能为空", trigger: "blur" }
        ],
        status: [
          { required: true, message: "启用状态不能为空", trigger: "change" }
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
            url: `/coupon/seckillsession/info/${this.dataForm.id}`,
            method: "get"
          }).then(response => {
            if (response && response.code === 0) {
              this.dataForm.name = response.seckillSession.name;
              this.dataForm.startTime = response.seckillSession.startTime;
              this.dataForm.endTime = response.seckillSession.endTime;
              this.dataForm.status = response.seckillSession.status;
              this.dataForm.createTime = response.seckillSession.createTime;
            }
          });
        }
      });
    },
    // 点击结束时间时，若还没选结束时间，默认为开始时间的一小时后
    endTimeVisibleChange(visible) {
      if (!visible) return;
      if (this.dataForm.endTime) return;
      if (!this.dataForm.startTime) return;
      this.dataForm.endTime = new Date(
        new Date(this.dataForm.startTime).getTime() + 60 * 60 * 1000
      );
    },
    // 表单提交
    dataFormSubmit() {
      this.$refs["dataForm"].validate(valid => {
        if (valid) {
          request({
            url: `/coupon/seckillsession/${!this.dataForm.id ? "save" : "update"}`,
            method: "post",
            data: {
              id: this.dataForm.id || undefined,
              name: this.dataForm.name,
              startTime: this.dataForm.startTime,
              endTime: this.dataForm.endTime,
              status: this.dataForm.status,
              createTime: new Date()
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
.form-tip {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
  line-height: 18px;
}
</style>
