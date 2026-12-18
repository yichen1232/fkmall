<template>
  <!--
    开发占位页面。菜单已在 fkmall_admin.sys_menu 里（menu_id 3000 段）。
    name 必须和 sys_menu.route_name 一致（ContentIndex），否则标签页 keep-alive 失效 —— 改内容时这个别动。
    后续实现时，把下面的 <dev-placeholder> 换成真正的页面内容。
  -->
  <dev-placeholder title="首页推荐" file-path="content/index" />
</template>

<script>
import DevPlaceholder from '@/components/DevPlaceholder'

export default {
  name: 'ContentIndex',
  components: { DevPlaceholder }
}
</script>