<template>
  <div class="sidebar-logo-container" :class="{ 'collapse': collapse }" :style="{ backgroundColor: sidebarTheme.backgroundColor }">
    <router-link class="sidebar-logo-link" to="/">
      <!-- 锁定版排版放在 <a> 内部的 span 里：
           全局 sidebar.scss 有 `#app .sidebar-container a { display:inline-block; width:100%; overflow:hidden }`，
           ID 级选择器会压掉 <a> 上的 flex，所以不在 <a> 上做布局。 -->
      <span class="sidebar-lockup" :class="{ 'is-collapse': collapse }">
        <brand-mark :size="32" />
        <span class="sidebar-brand">
          <strong class="sidebar-brand__name" :style="{ color: sidebarTheme.logoNameColor }">{{ title }}</strong>
          <small class="sidebar-brand__sub" :style="{ color: sidebarTheme.logoSubColor }">FKMALL ADMIN</small>
        </span>
      </span>
    </router-link>
  </div>
</template>

<script setup>
import BrandMark from '@/components/BrandMark'
import useSettingsStore from '@/store/modules/settings'
import { resolveSidebarTheme } from '@/utils/sidebarTheme'

defineProps({
  collapse: {
    type: Boolean,
    required: true
  }
})

// 系统名称统一来自 .env.* 的 VITE_APP_TITLE，改名只需要动配置文件
const title = import.meta.env.VITE_APP_TITLE
const settingsStore = useSettingsStore()
// 与 Sidebar/index.vue 共用同一套解析逻辑：底色变了，字标颜色跟着变
const sidebarTheme = computed(() => resolveSidebarTheme(settingsStore.sideTheme, settingsStore.sidebarColor))
</script>

<style lang="scss" scoped>
.sidebar-logo-container {
  position: relative;
  width: 100%;
  height: 50px;
  line-height: 50px;
  background: #2b2f3a;
  overflow: hidden;

  & .sidebar-logo-link {
    display: block;
    width: 100%;
  }

  // 真正的布局容器（全局样式不会作用于 span）
  .sidebar-lockup {
    display: flex;
    align-items: center;
    gap: 10px;
    box-sizing: border-box;
    width: 100%;
    height: 50px;
    padding: 0 10px 0 14px;
    white-space: nowrap;
    line-height: 1.14;
  }

  .sidebar-brand {
    display: flex;
    flex-direction: column;
    justify-content: center;
    flex: 0 1 auto;
    min-width: 0;
  }

  .sidebar-brand__name {
    font-size: 15px;
    font-weight: 600;
    letter-spacing: 0.5px;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .sidebar-brand__sub {
    margin-top: 2px;
    font-size: 9px;
    font-weight: 500;
    letter-spacing: 2.2px;
    font-family: Avenir, Helvetica Neue, Arial, Helvetica, sans-serif;
  }

  // 折叠成 54px 时：只留标记，水平垂直都居中
  .sidebar-lockup.is-collapse {
    justify-content: center;
    gap: 0;
    padding: 0;

    .sidebar-brand {
      display: none;
    }
  }
}
</style>
