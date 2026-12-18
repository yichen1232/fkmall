<!--
  仓库维护 —— 新增/修改弹窗（wms_ware_info）

  改造点（对齐京东那套「先选省 -> 再选市 -> 再选区」的交互）：
    1. 「所在地区」= 省 / 市 / 区 三个联动下拉，数据来自第三方服务的高德行政区划接口
       GET /api/thirdparty/amap/district?keywords=江苏省&subdistrict=2
    2. 「详细地址」只填街道门牌号，保存时把「省+市+区+详细地址」拼成 wms_ware_info.address
    3. 「区域编码」= 选中区县的 adcode，自动填充（也允许手动改，老数据兼容）
    4. 修改老数据时，地址里没有结构化省市区，所以打开弹窗会用高德把它解析回来
       GET /api/thirdparty/amap/geo?address=xxx ，解析不出来时提示、不阻塞保存

  前置条件：fkmall-third-party 已启动，且 Nacos 的 amap.yml 里配好了 fkmall.amap.key。
  key 没配时这一块会显示「省市区数据加载失败」，但详细地址/区域编码手填一样能保存。
-->
<template>
  <el-dialog
    :title="!dataForm.id ? '新增' : '修改'"
    :close-on-click-modal="false"
    v-model="visible"
    width="700px">
    <el-form :model="dataForm" :rules="dataRule" ref="dataForm" label-width="110px">
      <el-form-item label="仓库名" prop="name">
        <el-input v-model="dataForm.name" placeholder="如：北京亦庄仓" clearable></el-input>
      </el-form-item>

      <el-form-item label="所在地区" prop="provinceAdcode">
        <div class="region-row">
          <el-select
            v-model="dataForm.provinceAdcode"
            placeholder="省"
            filterable
            :loading="loadingProvince"
            @change="handleProvinceChange">
            <el-option v-for="item in provinces" :key="item.adcode" :label="item.name" :value="item.adcode"></el-option>
          </el-select>
          <el-select
            v-model="dataForm.cityAdcode"
            placeholder="市"
            filterable
            :disabled="!dataForm.provinceAdcode"
            :loading="loadingCity"
            @change="handleCityChange">
            <el-option v-for="item in cities" :key="item.adcode" :label="item.name" :value="item.adcode"></el-option>
          </el-select>
          <el-select
            v-model="dataForm.districtAdcode"
            placeholder="区/县"
            filterable
            :disabled="!dataForm.cityAdcode"
            :loading="loadingDistrict"
            @change="handleDistrictChange">
            <el-option v-for="item in districts" :key="item.adcode" :label="item.name" :value="item.adcode"></el-option>
          </el-select>
        </div>
        <div class="tip warn" v-if="regionError">{{ regionError }}</div>
      </el-form-item>

      <el-form-item label="详细地址" prop="detail">
        <el-input v-model="dataForm.detail" placeholder="街道、门牌号，如：科创十一街18号" clearable></el-input>
        <div class="tip">保存时自动拼成：{{ addressPreview || '省市区 + 详细地址' }}</div>
      </el-form-item>

      <el-form-item label="区域编码" prop="areacode">
        <el-input v-model="dataForm.areacode" placeholder="选完区县自动填充，也可手动填写" clearable></el-input>
        <div class="tip">高德 adcode：北京 110000、大兴区 110115、朝阳区 110105</div>
      </el-form-item>
    </el-form>
    <template #footer>
      <span class="dialog-footer">
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="dataFormSubmit()">确定</el-button>
      </span>
    </template>
  </el-dialog>
</template>

<script>
  import request from '@/utils/request'

  // 省级列表全国通用，模块级缓存，反复打开弹窗不重复请求高德
  let provinceCache = null
  // 本地省市区数据（RuoYi-Vue3/public/china-area.json，由 tools/region/gen-china-area.mjs 生成）
  // 有它时完全不走高德接口：不消耗配额、断网也能用
  let regionTree = null
  let regionTreeLoaded = false

  export default {
    name: 'WareinfoAddOrUpdate',
    data () {
      return {
        visible: false,
        submitting: false,
        // 级联数据
        provinces: [],
        cities: [],
        districts: [],
        loadingProvince: false,
        loadingCity: false,
        loadingDistrict: false,
        regionError: '',
        // 修改时库里的原地址，解析失败时兜底用
        originAddress: '',
        dataForm: {
          id: 0,
          name: '',
          provinceAdcode: '',
          cityAdcode: '',
          districtAdcode: '',
          detail: '',
          areacode: ''
        },
        dataRule: {
          name: [
            { required: true, message: '仓库名不能为空', trigger: 'blur' }
          ],
          provinceAdcode: [
            { required: true, message: '请选择所在地区', trigger: 'change' }
          ],
          detail: [
            { required: true, message: '详细地址不能为空', trigger: 'blur' }
          ],
          areacode: [
            { required: true, message: '区域编码不能为空', trigger: 'blur' }
          ]
        }
      }
    },
    computed: {
      provinceNode () {
        return this.provinces.find(item => item.adcode === this.dataForm.provinceAdcode) || null
      },
      cityNode () {
        return this.cities.find(item => item.adcode === this.dataForm.cityAdcode) || null
      },
      districtNode () {
        return this.districts.find(item => item.adcode === this.dataForm.districtAdcode) || null
      },
      // 拼接后的完整地址，给用户一个确认
      addressPreview () {
        const parts = [this.provinceNode, this.cityNode, this.districtNode]
          .filter(Boolean)
          .map(item => item.name)
        if (parts.length === 0 && !this.dataForm.detail) {
          return ''
        }
        return parts.join('') + (this.dataForm.detail || '')
      }
    },
    methods: {
      async init (id) {
        this.dataForm.id = id || 0
        this.visible = true
        this.submitting = false
        this.regionError = ''
        this.originAddress = ''
        this.resetForm()
        await this.ensureProvinces()
        if (this.dataForm.id) {
          this.loadInfo()
        }
      },
      resetForm () {
        this.cities = []
        this.districts = []
        this.dataForm.provinceAdcode = ''
        this.dataForm.cityAdcode = ''
        this.dataForm.districtAdcode = ''
        this.dataForm.detail = ''
        this.dataForm.areacode = ''
      },
      // ---------- 行政区划（高德） ----------
      ensureProvinces () {
        if (provinceCache) {
          this.provinces = provinceCache
          return Promise.resolve()
        }
        this.loadingProvince = true
        // subdistrict=1：只要「中国」的下一级（省/直辖市），别把全国的市和区一次拉下来
        return this.loadLocalTree().then(() => this.fetchDistrict('', 1)).then(list => {
          this.provinces = list
          provinceCache = list
        }).finally(() => {
          this.loadingProvince = false
        })
      },
      // 优先读本地静态数据；文件不存在（还没跑生成脚本）时返回 null，后面回退去调高德
      loadLocalTree () {
        if (regionTreeLoaded) {
          return Promise.resolve(regionTree)
        }
        regionTreeLoaded = true
        return fetch('/china-area.json').then(res => (res.ok ? res.json() : null)).then(json => {
          regionTree = json && json.children && json.children.length > 0 ? json : null
          return regionTree
        }).catch(() => null)
      },
      // 按名字在本地树里找节点（省/市名都是唯一的，够用）
      findRegionNode (node, name) {
        if (!node || !name) {
          return null
        }
        if (node.name === name) {
          return node
        }
        for (const child of node.children || []) {
          const hit = this.findRegionNode(child, name)
          if (hit) {
            return hit
          }
        }
        return null
      },
      // 拉下级行政区：keywords 留空 = 全国省列表
      fetchDistrict (keywords, subdistrict) {
        // 本地有全量三级树就本地取，零请求、零配额
        if (regionTree) {
          if (!keywords) {
            return Promise.resolve(regionTree.children || [])
          }
          const node = this.findRegionNode(regionTree, keywords)
          return Promise.resolve(node ? (node.children || []) : [])
        }
        const params = { subdistrict }
        if (keywords) {
          params.keywords = keywords
        }
        return request({
          url: '/thirdparty/amap/district',
          method: 'get',
          params
        }).then(response => {
          if (response && response.code === 0 && response.data) {
            this.regionError = ''
            return response.data
          }
          this.regionError = (response && response.msg) ? response.msg : '省市区数据加载失败'
          return []
        }).catch(() => {
          this.regionError = '省市区数据加载失败：确认 fkmall-third-party 已启动、Nacos 的 amap.yml 已配置 key'
          return []
        })
      },
      // 省变化：一次拿「市 + 市下的区」，直辖市直接返回区
      handleProvinceChange () {
        this.dataForm.cityAdcode = ''
        this.dataForm.districtAdcode = ''
        this.cities = []
        this.districts = []
        const province = this.provinceNode
        if (!province) {
          return
        }
        this.loadingCity = true
        this.fetchDistrict(province.name, 2).then(list => {
          if (list.length > 0 && list[0].level === 'district') {
            // 直辖市/特别行政区：高德直接返回区，中间垫一个「市」
            this.cities = [{ name: province.name, adcode: province.adcode, children: list }]
            this.dataForm.cityAdcode = province.adcode
            this.districts = list
          } else {
            this.cities = list
          }
        }).finally(() => {
          this.loadingCity = false
        })
      },
      // 市变化：优先用省那一把已经拿到的 children，没有再单独请求
      handleCityChange () {
        this.dataForm.districtAdcode = ''
        const city = this.cityNode
        if (!city) {
          this.districts = []
          return
        }
        if (city.children && city.children.length > 0) {
          this.districts = city.children
          return
        }
        this.loadingDistrict = true
        this.fetchDistrict(city.name, 1).then(list => {
          this.districts = list
        }).finally(() => {
          this.loadingDistrict = false
        })
      },
      handleDistrictChange () {
        const district = this.districtNode
        if (district && district.adcode) {
          this.dataForm.areacode = district.adcode
        }
      },
      // ---------- 老数据：用高德把整段地址反解成省市区 ----------
      loadInfo () {
        request({
          url: `/ware/wareinfo/info/${this.dataForm.id}`,
          method: 'get'
        }).then(response => {
          if (!(response && response.code === 0)) {
            return
          }
          const info = response.wareInfo
          this.dataForm.name = info.name
          this.dataForm.areacode = info.areacode
          this.originAddress = info.address || ''
          this.dataForm.detail = info.address || ''
          this.resolveAddress(info.address)
        })
      },
      resolveAddress (address) {
        if (!address) {
          return
        }
        request({
          url: '/thirdparty/amap/geo',
          method: 'get',
          params: { address }
        }).then(response => {
          if (response && response.code === 0 && response.data && response.data.length > 0) {
            this.applyRegion(response.data[0], address)
          } else if (response && response.code !== 0) {
            this.regionError = (response.msg || '地址解析失败') + '（可直接手选省市区）'
          }
        }).catch(() => {
          this.regionError = '地址解析失败：确认 fkmall-third-party 已启动、Nacos 的 amap.yml 已配置 key（可直接手选省市区）'
        })
      },
      // 把高德解析出来的省/市/区逐级定位到下拉里
      async applyRegion (hit, fullAddress) {
        const province = this.matchByName(this.provinces, [hit.province])
        if (!province) {
          return
        }
        this.dataForm.provinceAdcode = province.adcode
        this.loadingCity = true
        const cityList = await this.fetchDistrict(province.name, 2)
        this.loadingCity = false
        if (cityList.length > 0 && cityList[0].level === 'district') {
          this.cities = [{ name: province.name, adcode: province.adcode, children: cityList }]
          this.dataForm.cityAdcode = province.adcode
          this.districts = cityList
        } else {
          this.cities = cityList
          const city = this.matchByName(cityList, [hit.city, hit.province])
          if (city) {
            this.dataForm.cityAdcode = city.adcode
            this.districts = city.children && city.children.length > 0 ? city.children : []
          }
        }
        const district = this.matchByName(this.districts, [hit.district])
        if (district) {
          this.dataForm.districtAdcode = district.adcode
          this.dataForm.areacode = district.adcode
        } else if (hit.adcode) {
          this.dataForm.areacode = hit.adcode
        }
        // 详细地址：从完整地址里去掉省市区前缀，剩下街道门牌
        if (fullAddress) {
          const regionNames = [this.provinceNode, this.cityNode, this.districtNode]
            .filter(Boolean)
            .map(item => item.name)
          let detail = fullAddress
          regionNames.forEach(name => {
            detail = detail.replace(name, '')
          })
          this.dataForm.detail = detail.trim() || fullAddress
        }
      },
      // 高德返回的省市名可能带「省/市/自治区」后缀，做个宽松匹配
      matchByName (list, names) {
        const candidates = (names || []).filter(Boolean)
        for (const name of candidates) {
          const exact = list.find(item => item.name === name)
          if (exact) {
            return exact
          }
        }
        for (const name of candidates) {
          const short = name.replace(/(省|市|自治区|特别行政区|自治州|地区|盟)$/, '')
          const fuzzy = list.find(item => {
            const itemShort = (item.name || '').replace(/(省|市|自治区|特别行政区|自治州|地区|盟)$/, '')
            return itemShort === short || (item.name || '').indexOf(short) === 0
          })
          if (fuzzy) {
            return fuzzy
          }
        }
        return null
      },
      // ---------- 提交 ----------
      dataFormSubmit () {
        this.$refs['dataForm'].validate((valid) => {
          if (!valid) {
            return
          }
          this.submitting = true
          // 三级都没选（老数据解析失败又没手选）时，保留库里原来的地址
          const regionNames = [this.provinceNode, this.cityNode, this.districtNode]
            .filter(Boolean)
            .map(item => item.name)
          const address = regionNames.length > 0
            ? regionNames.join('') + (this.dataForm.detail || '')
            : (this.originAddress || this.dataForm.detail)
          request({
            url: `/ware/wareinfo/${!this.dataForm.id ? 'save' : 'update'}`,
            method: 'post',
            data: {
              'id': this.dataForm.id || undefined,
              'name': this.dataForm.name,
              'address': address,
              'areacode': this.dataForm.areacode
            }
          }).then(response => {
            if (response && response.code === 0) {
              this.$modal.msgSuccess('操作成功')
              this.visible = false
              this.$emit('refreshDataList')
            } else {
              this.$modal.msgError(response.msg)
            }
          }).finally(() => {
            this.submitting = false
          })
        })
      }
    }
  }
</script>

<style scoped>
.region-row {
  display: flex;
  gap: 10px;
}

.region-row :deep(.el-select) {
  flex: 1;
}

.tip {
  line-height: 1.6;
  color: #909399;
  font-size: 12px;
}

.tip.warn {
  color: #e6a23c;
}
</style>
