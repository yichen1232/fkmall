<template>
  <div class="mod-config">
    <!--
      评论管理：审核用户评价。
      隐藏（show_status=0）= 前台不展示，用来屏蔽广告、辱骂、与商品无关的内容；
      评价内容和图片是原始凭证，隐藏只是不展示，不做删除。
    -->
    <el-form :inline="true" :model="dataForm" @keyup.enter="getDataList()">
      <el-form-item label="关键词">
        <el-input v-model="dataForm.key" placeholder="内容/商品名/会员" clearable style="width: 190px"></el-input>
      </el-form-item>
      <el-form-item label="SKU">
        <el-input v-model="dataForm.skuId" placeholder="SKU ID" clearable style="width: 120px"></el-input>
      </el-form-item>
      <el-form-item label="星级">
        <el-select v-model="dataForm.star" placeholder="全部" clearable style="width: 120px">
          <el-option v-for="item in starOptions" :key="item.value" :label="item.label" :value="item.value"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item label="显示状态">
        <el-select v-model="dataForm.showStatus" placeholder="全部" clearable style="width: 130px">
          <el-option label="显示" :value="1"></el-option>
          <el-option label="隐藏" :value="0"></el-option>
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button @click="getDataList()">查询</el-button>
        <el-button @click="resetQuery()">重置</el-button>
        <el-button v-hasPermi="['product:spucomment:audit']" type="primary" :disabled="selections.length === 0"
          @click="batchAudit(1)">批量显示</el-button>
        <el-button v-hasPermi="['product:spucomment:audit']" type="danger" :disabled="selections.length === 0"
          @click="batchAudit(0)">批量隐藏</el-button>
      </el-form-item>
    </el-form>

    <el-table :data="dataList" border v-loading="dataListLoading" @selection-change="onSelectionChange"
      style="width: 100%">
      <el-table-column type="selection" header-align="center" align="center" width="50"></el-table-column>
      <el-table-column prop="id" header-align="center" align="center" label="id" width="80"></el-table-column>
      <el-table-column prop="spuName" header-align="center" align="left" label="商品" min-width="220"
        show-overflow-tooltip></el-table-column>
      <el-table-column prop="memberNickName" header-align="center" align="center" label="会员" width="120">
      </el-table-column>
      <el-table-column header-align="center" align="center" label="星级" width="120">
        <template #default="scope">
          <span class="stars">{{ starText(scope.row.star) }}</span>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="left" label="评价内容" min-width="260">
        <template #default="scope">
          <span class="content">{{ scope.row.content || '-' }}</span>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="图片" width="90">
        <template #default="scope">
          <el-image v-if="firstPic(scope.row)" :src="firstPic(scope.row)" :preview-src-list="pics(scope.row)"
            fit="cover" class="thumb"></el-image>
          <span v-else class="muted">无</span>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="显示状态" width="100">
        <template #default="scope">
          <el-tag :type="scope.row.showStatus === 1 ? 'success' : 'info'">
            {{ scope.row.showStatus === 1 ? '显示' : '隐藏' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column header-align="center" align="center" label="评价时间" width="165">
        <template #default="scope">{{ fmtTime(scope.row.createTime) }}</template>
      </el-table-column>
      <el-table-column fixed="right" header-align="center" align="center" width="130" label="操作">
        <template #default="scope">
          <el-button v-hasPermi="['product:spucomment:audit']" link
            :type="scope.row.showStatus === 1 ? 'danger' : 'primary'" size="small" @click="auditRow(scope.row)">
            {{ scope.row.showStatus === 1 ? '隐藏' : '显示' }}
          </el-button>
          <el-button link type="primary" size="small" @click="detailHandle(scope.row)">详情</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination @size-change="sizeChangeHandle" @current-change="currentChangeHandle" :current-page="pageIndex"
      :page-sizes="[10, 20, 50, 100]" :page-size="pageSize" :total="totalPage"
      layout="total, sizes, prev, pager, next, jumper"></el-pagination>

    <el-dialog v-model="detailVisible" title="评价详情" width="640px">
      <el-descriptions :column="1" border v-if="detail">
        <el-descriptions-item label="商品">{{ detail.spuName }}</el-descriptions-item>
        <el-descriptions-item label="会员">{{ detail.memberNickName }}（{{ detail.memberIp || '-' }}）</el-descriptions-item>
        <el-descriptions-item label="星级">{{ starText(detail.star) }}</el-descriptions-item>
        <el-descriptions-item label="购买规格">{{ detail.spuAttributes || '-' }}</el-descriptions-item>
        <el-descriptions-item label="评价内容">{{ detail.content || '-' }}</el-descriptions-item>
        <el-descriptions-item label="显示状态">
          <el-tag :type="detail.showStatus === 1 ? 'success' : 'info'">
            {{ detail.showStatus === 1 ? '显示' : '隐藏' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="评价时间">{{ fmtTime(detail.createTime) }}</el-descriptions-item>
      </el-descriptions>
      <div v-if="detailPics.length" class="pics">
        <p class="pics__title">评价图片</p>
        <el-image v-for="(src, index) in detailPics" :key="index" :src="src" :preview-src-list="detailPics"
          fit="cover" class="pics__item"></el-image>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import request from '@/utils/request'

export default {
  name: 'ContentComments',
  data() {
    return {
      dataForm: {
        key: '',
        skuId: '',
        star: '',
        showStatus: ''
      },
      starOptions: [
        { value: 1, label: '1 星' },
        { value: 2, label: '2 星' },
        { value: 3, label: '3 星' },
        { value: 4, label: '4 星' },
        { value: 5, label: '5 星' }
      ],
      dataList: [],
      selections: [],
      pageIndex: 1,
      pageSize: 10,
      totalPage: 0,
      dataListLoading: false,
      detailVisible: false,
      detail: {},
      detailPics: []
    }
  },
  created() {
    // 从「商品管理 → 评论/评论」跳过来会带 key（商品名）和 skuId，直接带上做过滤
    if (this.$route.query.key) {
      this.dataForm.key = this.$route.query.key
    }
    if (this.$route.query.skuId) {
      this.dataForm.skuId = String(this.$route.query.skuId)
    }
    this.getDataList()
  },
  methods: {
    getDataList() {
      this.dataListLoading = true
      request({
        url: '/product/spucomment/list',
        method: 'get',
        params: {
          page: this.pageIndex,
          limit: this.pageSize,
          key: this.dataForm.key || undefined,
          // 空串同样不能传，否则会拼成 sku_id = 0
          skuId: this.dataForm.skuId || undefined,
          star: this.dataForm.star === '' ? undefined : this.dataForm.star,
          // 空串不能传：后端把 '' 当"筛 0"（MySQL 里 0 = '' 为真），会变成只看隐藏的
          showStatus: this.dataForm.showStatus === '' ? undefined : this.dataForm.showStatus
        }
      }).then(response => {
        if (response && response.code === 0) {
          this.dataList = response.page.list
          this.totalPage = response.page.totalCount
        } else {
          this.dataList = []
          this.totalPage = 0
        }
        this.dataListLoading = false
      }).catch(() => {
        this.dataListLoading = false
      })
    },
    resetQuery() {
      this.dataForm = { key: '', skuId: '', star: '', showStatus: '' }
      this.pageIndex = 1
      this.getDataList()
    },
    sizeChangeHandle(val) {
      this.pageSize = val
      this.pageIndex = 1
      this.getDataList()
    },
    currentChangeHandle(val) {
      this.pageIndex = val
      this.getDataList()
    },
    onSelectionChange(val) {
      this.selections = val
    },
    auditRow(row) {
      const target = row.showStatus === 1 ? 0 : 1
      this.submitAudit([row.id], target)
    },
    batchAudit(showStatus) {
      const ids = this.selections.map(item => item.id)
      if (!ids.length) {
        return
      }
      const tip = showStatus === 1
        ? `确定显示这 ${ids.length} 条评价？`
        : `确定隐藏这 ${ids.length} 条评价？（前台将不再展示）`
      this.$modal.confirm(tip).then(() => {
        this.submitAudit(ids, showStatus)
      }).catch(() => {})
    },
    submitAudit(ids, showStatus) {
      request({
        url: '/product/spucomment/audit',
        method: 'post',
        data: { ids, showStatus }
      }).then(response => {
        if (response && response.code === 0) {
          this.$modal.msgSuccess(showStatus === 1 ? '已设为显示' : '已设为隐藏')
          this.getDataList()
        }
      })
    },
    detailHandle(row) {
      this.detail = row
      this.detailPics = this.pics(row)
      this.detailVisible = true
    },
    // resources 存的是 [{type:'img',url:'...'}] 这种 JSON 数组，解析失败就当没有
    pics(row) {
      if (!row || !row.resources) {
        return []
      }
      try {
        const arr = JSON.parse(row.resources)
        if (!Array.isArray(arr)) {
          return []
        }
        return arr.map(item => (typeof item === 'string' ? item : item && item.url)).filter(Boolean)
      } catch (e) {
        return []
      }
    },
    firstPic(row) {
      const list = this.pics(row)
      return list.length ? list[0] : ''
    },
    starText(star) {
      const n = Number(star || 0)
      if (!n) {
        return '-'
      }
      return '★'.repeat(n) + '☆'.repeat(Math.max(0, 5 - n))
    },
    fmtTime(value) {
      if (!value) {
        return ''
      }
      const date = new Date(value)
      if (isNaN(date.getTime())) {
        return String(value)
      }
      const pad = n => String(n).padStart(2, '0')
      return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
    }
  }
}
</script>

<style scoped>
.stars {
  color: #ff9900;
  letter-spacing: 1px;
}

.content {
  display: -webkit-box;
  overflow: hidden;
  font-size: 13px;
  line-height: 18px;
  color: #303133;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.thumb {
  width: 40px;
  height: 40px;
  border-radius: 4px;
}

.muted {
  color: #c0c4cc;
}

.pics {
  margin-top: 12px;
}

.pics__title {
  margin: 0 0 8px;
  font-size: 13px;
  color: #606266;
}

.pics__item {
  width: 88px;
  height: 88px;
  margin-right: 8px;
  border: 1px solid #ebeef5;
  border-radius: 4px;
}
</style>
