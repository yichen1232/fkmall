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
      <el-form-item label="spu_id" prop="skuId">
        <el-input v-model="dataForm.skuId" placeholder="spu_id"></el-input>
      </el-form-item>
      <el-form-item label="满几件" prop="fullCount">
        <el-input v-model="dataForm.fullCount" placeholder="满几件"></el-input>
      </el-form-item>
      <el-form-item label="打几折" prop="discount">
        <el-input v-model="dataForm.discount" placeholder="打几折"></el-input>
      </el-form-item>
      <el-form-item label="折后价" prop="price">
        <el-input v-model="dataForm.price" placeholder="折后价"></el-input>
      </el-form-item>
      <el-form-item label="是否叠加其他优惠" prop="addOther">
        <el-select v-model="dataForm.addOther" placeholder="请选择">
          <el-option label="不可叠加" :value="0"></el-option>
          <el-option label="不可叠加" :value="1"></el-option>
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
import request from "@/utils/request";
export default {
  name: "SkuladderAddOrUpdate",
  data() {
    return {
      visible: false,
      dataForm: {
        id: 0,
        skuId: "",
        fullCount: "",
        discount: "",
        price: "",
        addOther: ""
      },
      dataRule: {
        skuId: [{ required: true, message: "spu_id不能为空", trigger: "blur" }],
        fullCount: [
          { required: true, message: "满几件不能为空", trigger: "blur" }
        ],
        discount: [
          { required: true, message: "打几折不能为空", trigger: "blur" }
        ],
        price: [{ required: true, message: "折后价不能为空", trigger: "blur" }],
        addOther: [
          {
            required: true,
            message: "是否叠加其他优惠[0-不可叠加，1-可叠加]不能为空",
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
            url: `/coupon/skuladder/info/${this.dataForm.id}`,
            method: "get"
          }).then(response => {
            if (response && response.code === 0) {
              this.dataForm.skuId = response.skuLadder.skuId;
              this.dataForm.fullCount = response.skuLadder.fullCount;
              this.dataForm.discount = response.skuLadder.discount;
              this.dataForm.price = response.skuLadder.price;
              this.dataForm.addOther = response.skuLadder.addOther;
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
            url: `/coupon/skuladder/${!this.dataForm.id ? "save" : "update"}`,
            method: "post",
            data: {
              id: this.dataForm.id || undefined,
              skuId: this.dataForm.skuId,
              fullCount: this.dataForm.fullCount,
              discount: this.dataForm.discount,
              price: this.dataForm.price,
              addOther: this.dataForm.addOther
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
