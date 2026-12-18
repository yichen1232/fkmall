<template>
  <div class="oss-upload">
    <!--
      OSS 签名直传：文件不经过网关、也不经过 fkmall-third-party，前端直接 POST 到 OSS。
      action 和 data 都来自 beforeUpload 里拿到的 policy，所以这里必须绑成响应式。
      （常见写法会把 action 硬编码成某个 bucket 的地址，
        换 bucket 就得改代码；这里改成从后端返回的 host，换 bucket 不用动前端。）

      Vue3 差异：Vue2 写法是 value + input + slot="tip" + :visible.sync，
      这里换成 v-model 的 modelValue / update:modelValue 和具名插槽。
    -->
    <el-upload
      :action="action"
      :data="dataObj"
      :multiple="false"
      :show-file-list="false"
      :before-upload="beforeUpload"
      :on-success="handleSuccess"
      :on-error="handleError"
    >
      <img v-if="modelValue" :src="modelValue" class="oss-upload__pic" alt="" />
      <el-icon v-else class="oss-upload__plus"><Plus /></el-icon>
    </el-upload>
    <div class="oss-upload__tip">只能上传 jpg/png，且不超过 10MB</div>
  </div>
</template>

<script>
import { Plus } from '@element-plus/icons-vue'
import { getOssPolicy } from '@/api/thirdparty/oss'

// 生成一段短随机串，避免同名文件互相覆盖。
// 没用 crypto.randomUUID()：它要求安全上下文（https 或 localhost），
// 用局域网 http 访问后台时会拿不到。
function randomStr() {
  return Date.now().toString(36) + Math.random().toString(36).slice(2, 8)
}

export default {
  name: 'OssUpload',
  components: { Plus },
  props: {
    // 上传成功后的完整图片地址；外层用 v-model 绑定业务表单字段
    modelValue: {
      type: String,
      default: ''
    }
  },
  emits: ['update:modelValue'],
  data() {
    return {
      // OSS 的地址，来自 policy 接口返回的 host
      action: '',
      // el-upload 会把这些字段作为额外的 form 字段一起 POST 给 OSS
      dataObj: {
        key: '',
        policy: '',
        // 字段名是 OSSAccessKeyId，大小写敏感，别改。
        // （也有写法用小写 ossaccessKeyId，这里按阿里云文档写。
        //  el-upload 默认的文件字段名是 file，和 OSS 要求的一致，不用额外配置。）
        OSSAccessKeyId: '',
        signature: '',
        // 让 OSS 返回 200 而不是默认的 204，el-upload 才好判定成功
        success_action_status: '200'
      }
    }
  },
  methods: {
    /**
     * el-upload 会等这个函数 resolve 之后才真正发请求，
     * 所以在这里取 policy 是安全的：请求发出时 action / dataObj 一定已经填好。
     * 返回 false 表示中止本次上传。
     */
    async beforeUpload(file) {
      if (!/^image\/(jpeg|png|jpg|gif|webp)$/.test(file.type)) {
        this.$modal.msgError('只能上传 jpg / png 格式的图片')
        return false
      }
      if (file.size / 1024 / 1024 > 10) {
        this.$modal.msgError('图片大小不能超过 10MB')
        return false
      }

      let policy = null
      try {
        const response = await getOssPolicy()
        policy = response && response.data
      } catch (e) {
        policy = null
      }
      if (!policy) {
        this.$modal.msgError('获取 OSS 上传凭证失败')
        return false
      }

      this.action = policy.host
      this.dataObj.policy = policy.policy
      this.dataObj.signature = policy.signature
      this.dataObj.OSSAccessKeyId = policy.accessid
      // key = 日期目录 + 随机串 + 原文件名。
      // 另一种写法是在 key 里留 ${filename} 让 OSS 自己替换、再由前端 replace 回来，
      // 这里直接把真实文件名拼进去，返回的地址不用再做字符串替换。
      this.dataObj.key = policy.dir + randomStr() + '_' + file.name
      return true
    },
    handleSuccess() {
      // 上传成功后，可访问地址就是 host + '/' + key
      const url = this.action + '/' + this.dataObj.key
      this.$emit('update:modelValue', url)
      this.$modal.msgSuccess('上传成功')
    },
    handleError() {
      // 最常见的原因是 bucket 没配跨域（CORS），浏览器会把请求拦掉
      this.$modal.msgError('上传到 OSS 失败：检查 bucket 是否配置了跨域(CORS)')
    }
  }
}
</script>

<style scoped>
.oss-upload :deep(.el-upload) {
  width: 148px;
  height: 148px;
  border: 1px dashed var(--el-border-color);
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  cursor: pointer;
  transition: border-color 0.2s;
}

.oss-upload :deep(.el-upload:hover) {
  border-color: var(--el-color-primary);
}

.oss-upload__pic {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.oss-upload__plus {
  font-size: 28px;
  color: #8c939d;
}

.oss-upload__tip {
  font-size: 12px;
  line-height: 1.6;
  color: #909399;
}
</style>
