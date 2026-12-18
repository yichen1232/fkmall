<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

import { getCities, getDistricts, getProvinces } from '@/api/region'
import type { RegionNode, RegionValue } from '@/types/region'
import { friendlyError } from '@/utils/friendlyError'

/**
 * 省 / 市 / 区 三级选择器（仿京东「选择新地址」那个下拉面板）
 *
 * 形态：
 *   一个输入框样式的触发器（显示 省 / 市 / 区 或占位符）
 *   点开 -> 面板：标题「选择新地址」+ 三个层级 tab（省/市/区）+ 下面宫格选项
 *   点省 → 加载市、自动切到市；点市 → 加载区、自动切到区；点区 → 回填并收起
 *
 * 数据来源：fkmall-third-party 的高德行政区划接口（api/region.ts，带模块级缓存）。
 * 高德没配 key / 服务没起时面板里显示错误，不会让整个地址表单挂掉。
 */

const props = defineProps<{
  /** v-model，对应收货地址的 province / city / region / adcode */
  modelValue: RegionValue
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: RegionValue): void
}>()

type Level = 'province' | 'city' | 'district'

const root = ref<HTMLElement | null>(null)
const open = ref(false)
const level = ref<Level>('province')

const provinces = ref<RegionNode[]>([])
const cities = ref<RegionNode[]>([])
const districts = ref<RegionNode[]>([])

const loading = ref(false)
const error = ref('')
/** 请求序号：连点两个省时只认最后一次的结果 */
let seq = 0

const currentList = computed(() => {
  if (level.value === 'province') return provinces.value
  if (level.value === 'city') return cities.value
  return districts.value
})

const displayText = computed(() =>
  [props.modelValue.province, props.modelValue.city, props.modelValue.region].filter(Boolean).join(' / '),
)

const levelLabel = computed(() => {
  if (level.value === 'province') return props.modelValue.province || '请选择'
  if (level.value === 'city') return props.modelValue.city || '请选择'
  return props.modelValue.region || '请选择'
})

function patch(patchValue: Partial<RegionValue>) {
  emit('update:modelValue', { ...props.modelValue, ...patchValue })
}

async function loadProvinces() {
  if (provinces.value.length > 0) return

  loading.value = true
  error.value = ''
  try {
    provinces.value = await getProvinces()
  } catch (e) {
    error.value = friendlyError(e, '省份数据加载失败')
  } finally {
    loading.value = false
  }
}

async function loadCities(provinceName: string) {
  const mySeq = ++seq
  loading.value = true
  error.value = ''
  try {
    const list = await getCities(provinceName)
    if (mySeq !== seq) return
    cities.value = list
    districts.value = []
  } catch (e) {
    if (mySeq === seq) error.value = friendlyError(e, '城市数据加载失败')
  } finally {
    if (mySeq === seq) loading.value = false
  }
}

async function loadDistricts(city: RegionNode) {
  const mySeq = ++seq
  loading.value = true
  error.value = ''
  try {
    const list = await getDistricts(city)
    if (mySeq !== seq) return
    districts.value = list
  } catch (e) {
    if (mySeq === seq) error.value = friendlyError(e, '区县数据加载失败')
  } finally {
    if (mySeq === seq) loading.value = false
  }
}

async function toggleOpen() {
  if (open.value) {
    open.value = false
    return
  }

  open.value = true
  error.value = ''
  await loadProvinces()

  // 已经选过省市的话，重新打开时直接把下级也带出来，方便改区
  if (props.modelValue.province) {
    await loadCities(props.modelValue.province)
    const city = cities.value.find((item) => item.name === props.modelValue.city)
    if (city) {
      await loadDistricts(city)
    }
    level.value = city ? 'district' : 'city'
  } else {
    level.value = 'province'
  }
}

function close() {
  open.value = false
}

async function pick(node: RegionNode) {
  if (level.value === 'province') {
    patch({ province: node.name, city: '', region: '', adcode: '' })
    await loadCities(node.name)
    level.value = 'city'
    return
  }

  if (level.value === 'city') {
    patch({ city: node.name, region: '', adcode: '' })
    await loadDistricts(node)
    level.value = 'district'
    return
  }

  // 区县：选完就回填并收起
  patch({ region: node.name, adcode: node.adcode })
  close()
}

/** 点面板外面关闭（只在真正点在外面时生效，见 panel 上的 @click.stop） */
function onDocumentClick(event: MouseEvent) {
  const el = root.value
  if (!open.value || !el) return

  // 用 composedPath 而不是 el.contains(event.target)：
  // 选省/市时选项列表会在微任务里被替换，冒泡到 document 时 event.target 那个按钮
  // 已经被移出 DOM，contains 会返回 false → 面板被误关（就是"选完省就自动关闭"的原因）。
  // composedPath 是事件派发那一刻的路径，不受之后 DOM 变化影响。
  const path = typeof event.composedPath === 'function' ? event.composedPath() : []
  if (path.includes(el)) return
  if (event.target instanceof Node && el.contains(event.target)) return

  close()
}

onMounted(() => document.addEventListener('click', onDocumentClick))
onBeforeUnmount(() => document.removeEventListener('click', onDocumentClick))
</script>

<template>
  <div ref="root" class="region">
    <button
      type="button"
      class="region__trigger"
      :class="{ 'is-open': open }"
      @click="toggleOpen()"
    >
      <span v-if="displayText" class="region__value">{{ displayText }}</span>
      <span v-else class="region__placeholder">请选择省 / 市 / 区</span>
      <span class="region__caret">▾</span>
    </button>

    <!-- 面板：@click.stop 让面板内的点击不要冒泡到 document，
         否则选省/市后选项列表一换，document 上的"点外面关闭"会把面板误关 -->
    <div v-if="open" class="panel" @click.stop>
      <header class="panel__head">
        <span class="panel__title">选择新地址</span>
        <button type="button" class="panel__close" aria-label="关闭" @click="close()">×</button>
      </header>

      <div class="panel__tabs">
        <button
          type="button"
          class="panel__tab"
          :class="{ 'is-active': level === 'province' }"
          @click="level = 'province'"
        >
          {{ modelValue.province || '请选择' }}
        </button>
        <button
          type="button"
          class="panel__tab"
          :class="{ 'is-active': level === 'city' }"
          :disabled="!modelValue.province"
          @click="level = 'city'"
        >
          {{ modelValue.city || '请选择' }}
        </button>
        <button
          type="button"
          class="panel__tab"
          :class="{ 'is-active': level === 'district' }"
          :disabled="!modelValue.city"
          @click="level = 'district'"
        >
          {{ modelValue.region || '请选择' }}
        </button>
      </div>

      <p v-if="error" class="panel__error">
        {{ error }}
        <button type="button" class="panel__retry" @click="loadProvinces()">重试</button>
      </p>

      <p v-else-if="loading" class="panel__loading">加载中…</p>

      <p v-else-if="level !== 'province' && currentList.length === 0" class="panel__loading">
        这一级没有数据
      </p>

      <ul v-else class="panel__grid">
        <li v-for="node in currentList" :key="node.adcode">
          <button
            type="button"
            class="panel__item"
            :class="{ 'is-active': node.name === levelLabel }"
            @click="pick(node)"
          >
            {{ node.name }}
          </button>
        </li>
      </ul>
    </div>
  </div>
</template>

<style scoped>
.region {
  position: relative;
}

.region__trigger {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  width: 100%;
  height: 34px;
  padding: 0 10px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius-sm);
  background: var(--white);
  font-size: 13px;
  text-align: left;
  transition: border-color 0.15s;
}

.region__trigger:hover,
.region__trigger.is-open {
  border-color: var(--brand);
}

.region__value {
  color: var(--text);
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}

.region__placeholder {
  color: var(--text-3);
}

.region__caret {
  flex: 0 0 auto;
  font-size: 10px;
  color: var(--text-3);
}

/* ---------- 面板 ---------- */
.panel {
  position: absolute;
  top: calc(100% + 6px);
  left: 0;
  z-index: 60;
  width: 520px;
  max-width: 90vw;
  padding: 12px 14px 14px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: var(--white);
  box-shadow: var(--shadow-md);
}

.panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--line);
}

.panel__title {
  font-size: 15px;
  font-weight: 700;
  color: var(--brand);
}

.panel__close {
  font-size: 20px;
  line-height: 1;
  color: var(--text-3);
}

.panel__close:hover {
  color: var(--text);
}

.panel__tabs {
  display: flex;
  gap: 6px;
  margin: 10px 0 12px;
}

.panel__tab {
  flex: 1;
  height: 30px;
  padding: 0 8px;
  border-radius: var(--radius-sm);
  background: var(--bg-soft);
  font-size: 13px;
  color: var(--text-2);
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  transition: background 0.15s, color 0.15s;
}

.panel__tab:hover:not(:disabled) {
  color: var(--brand);
}

.panel__tab.is-active {
  background: var(--brand-tint);
  color: var(--brand);
  font-weight: 600;
}

.panel__tab:disabled {
  color: var(--text-3);
  opacity: 0.6;
  cursor: not-allowed;
}

.panel__error {
  padding: 10px 0;
  font-size: 12px;
  color: var(--brand);
}

.panel__retry {
  margin-left: 6px;
  text-decoration: underline;
}

.panel__loading {
  padding: 14px 0;
  font-size: 12px;
  color: var(--text-3);
}

.panel__grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 2px 10px;
  margin: 0;
  padding: 0;
  max-height: 260px;
  overflow-y: auto;
  list-style: none;
  scrollbar-width: thin;
}

.panel__item {
  width: 100%;
  padding: 6px 8px;
  border-radius: var(--radius-sm);
  font-size: 13px;
  color: var(--text);
  text-align: left;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  transition: background 0.15s, color 0.15s;
}

.panel__item:hover {
  background: var(--bg-soft);
  color: var(--brand);
}

.panel__item.is-active {
  background: var(--brand-tint);
  color: var(--brand);
  font-weight: 600;
}
</style>
