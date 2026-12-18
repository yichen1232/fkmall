<script setup lang="ts">
import HomeHero from '@/components/home/HomeHero.vue'
import ChannelPlaza from '@/components/home/ChannelPlaza.vue'
import SeckillFloor from '@/components/home/SeckillFloor.vue'
import RecommendFloor from '@/components/home/RecommendFloor.vue'
import TrustBar from '@/components/home/TrustBar.vue'

/**
 * 首页
 *
 * 结构（从上到下，对应真京东首页的楼层顺序）：
 *   首屏     -> 分类菜单 | 轮播 + 广告位 | 用户面板 / 特讯 / 服务宫格
 *   频道广场 -> 4 张频道卡（新品首发 / 超级排行榜 / 电脑数码 / 方块精选）
 *   秒杀     -> 倒计时 + 商品卡 + 右侧广告
 *   推荐     -> 10 个商品卡 + 换一批
 *   保障     -> 正品 / 物流 / 售后 / 价格
 *
 * 和旧版 templates/index.html 的对应关系：
 *   .header_main                       -> HomeHero
 *   （真京东有、旧版没有的频道广场）      -> ChannelPlaza
 *   .section_second（秒杀楼层）         -> SeckillFloor
 *   .section_second_list_right（小广告） -> SeckillFloor 里的 .seckill__side
 *   页脚（旧版没有）                    -> SiteFooter（在 DefaultLayout 里）
 */
</script>

<template>
  <div class="home">
    <HomeHero />
    <ChannelPlaza />
    <SeckillFloor />
    <RecommendFloor />
    <TrustBar />
  </div>
</template>

<style scoped>
.home {
  padding-top: 4px;
}
</style>
