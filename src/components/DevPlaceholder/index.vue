<template>
  <!--
    开发占位组件：菜单已经在 fkmall_admin.sys_menu（3000 段）里建好了，但页面还没写。
    每个待开发页面都是一个薄壳，只负责传标题和文件路径，真正的内容后续再填。
  -->
  <div class="app-container">
    <el-card shadow="never">
      <el-result icon="info" :title="title + '：页面待开发'">
        <template #sub-title>
          <div style="line-height: 2">
            <div>菜单已经在 <code>fkmall_admin.sys_menu</code> 里建好了，但页面还没开发。</div>
            <div>要开发这个页面，编辑：<code>src/views/{{ filePath }}.vue</code></div>
            <div>把该文件里的 <code>&lt;dev-placeholder&gt;</code> 换成真正的页面内容即可，<code>name</code> 不要改。</div>
          </div>
        </template>
        <template #extra>
          <el-button type="primary" @click="$router.push('/index')">回首页</el-button>
        </template>
      </el-result>
    </el-card>
  </div>
</template>

<script>
export default {
  name: 'DevPlaceholder',
  props: {
    title: { type: String, default: '' },
    filePath: { type: String, default: '' }
  }
}
</script>