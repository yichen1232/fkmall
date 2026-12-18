<template>
  <div :class="{ 'has-logo': showLogo }" :style="sidebarStyle">
    <logo v-if="showLogo" :collapse="isCollapse" />
    <el-scrollbar :class="sidebarTheme.isLight ? 'theme-light' : 'theme-dark'" wrap-class="scrollbar-wrapper">
      <el-menu
        :default-active="activeMenu"
        :collapse="isCollapse"
        :background-color="sidebarTheme.backgroundColor"
        :text-color="sidebarTheme.textColor"
        :unique-opened="true"
        :active-text-color="theme"
        :collapse-transition="false"
        mode="vertical"
      >
        <sidebar-item
          v-for="(route, index) in sidebarRouters"
          :key="route.path + index"
          :item="route"
          :base-path="route.path"
        />
      </el-menu>
    </el-scrollbar>
  </div>
</template>

<script setup>
import Logo from './Logo'
import SidebarItem from './SidebarItem'
import useAppStore from '@/store/modules/app'
import useSettingsStore from '@/store/modules/settings'
import usePermissionStore from '@/store/modules/permission'
import { resolveSidebarTheme, hasCustomSidebarColor } from '@/utils/sidebarTheme'

const route = useRoute();
const appStore = useAppStore()
const settingsStore = useSettingsStore()
const permissionStore = usePermissionStore()

const sidebarRouters =  computed(() => permissionStore.sidebarRouters);
const showLogo = computed(() => settingsStore.sidebarLogo);
const sideTheme = computed(() => settingsStore.sideTheme);
const theme = computed(() => settingsStore.theme);
const isCollapse = computed(() => !appStore.sidebar.opened);

// 侧边栏实际配色：内置深/浅主题，或用户在「布局设置」里选的独立底色
const sidebarTheme = computed(() => resolveSidebarTheme(sideTheme.value, settingsStore.sidebarColor));

const sidebarStyle = computed(() => {
  const t = sidebarTheme.value
  const style = { backgroundColor: t.backgroundColor }
  // 自定义底色时用 CSS 变量覆盖 sidebar.scss 里写死的深色子菜单/悬停色
  if (hasCustomSidebarColor(settingsStore.sidebarColor)) {
    style['--fk-sidebar-hover-bg'] = t.hoverBg
    style['--fk-sidebar-sub-bg'] = t.subMenuBg
  }
  return style
})

const activeMenu = computed(() => {
  const { meta, path } = route;
  // if set path, the sidebar will highlight the path you set
  if (meta.activeMenu) {
    return meta.activeMenu;
  }
  return path;
})
</script>
