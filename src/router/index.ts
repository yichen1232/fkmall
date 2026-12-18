import { createRouter, createWebHistory } from 'vue-router'
import type { RouteLocationNormalized, RouteRecordRaw } from 'vue-router'

import DefaultLayout from '@/layouts/DefaultLayout.vue'

/**
 * 老地址兼容：`/list.html?tag=seckill` 以前是导航里"秒杀"的落点，但它会打开搜索页，
 * 和真正的秒杀页 `/seckill` 变成两个界面。这里在进入路由前直接换掉，页面不会闪一下。
 *
 * 注意只拦 tag=seckill：tag=brand / tag=flash 这些仍然按普通搜索页处理。
 */
function redirectSeckillTag(to: RouteLocationNormalized) {
  if (to.query.tag === 'seckill') {
    return { path: '/seckill', replace: true }
  }
  return true
}

/**
 * 路由表
 *
 * 约定：
 * - 已迁移到 Vue 的页面 -> 真实组件
 * - 还在 fkmall 的 Thymeleaf 模板里渲染的页面 -> PlaceholderView（占位 + 指向旧地址）
 *   这样首页所有链接都能点，不会因为"还没做"而跳 404
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/',
    component: DefaultLayout,
    children: [
      {
        path: '',
        name: 'home',
        component: () => import('@/views/home/HomeView.vue'),
        meta: { title: '方块商城 - 正品低价、品质保障' },
      },
      // ----- 以下页面尚未迁移，先占位（旧实现仍在 templates/*.html）-----
      { path: 'seckill', name: 'seckill', component: () => import('@/views/seckill/SeckillView.vue'), meta: { title: '方块秒杀' } },
      { path: 'coupon', name: 'coupon-center', component: () => import('@/views/coupon/CouponCenterView.vue'), meta: { title: '领券中心' } },
      { path: 'search', name: 'search', component: () => import('@/views/search/SearchView.vue'), meta: { title: '搜索结果' }, beforeEnter: redirectSeckillTag },
      { path: 'item/:skuId', name: 'item', component: () => import('@/views/item/ItemView.vue'), meta: { title: '商品详情' } },
      { path: 'cart', name: 'cart', component: () => import('@/views/cart/CartView.vue'), meta: { title: '我的购物车' } },
      { path: 'confirm', name: 'confirm', component: () => import('@/views/order/ConfirmView.vue'), meta: { title: '确认订单' } },
      { path: 'pay/success', name: 'pay-success', component: () => import('@/views/order/PayResultView.vue'), meta: { title: '支付结果' } },
      { path: 'pay/:orderSn', name: 'pay', component: () => import('@/views/order/PayView.vue'), meta: { title: '收银台' } },
      { path: 'order', name: 'order', component: () => import('@/views/order/OrderListView.vue'), meta: { title: '我的订单' } },
      { path: 'order/detail/:orderSn', name: 'order-detail', component: () => import('@/views/order/OrderDetailView.vue'), meta: { title: '订单详情' } },
      { path: 'login', name: 'login', component: () => import('@/views/auth/LoginView.vue'), meta: { title: '会员登录' } },
      { path: 'register', name: 'register', component: () => import('@/views/auth/RegisterView.vue'), meta: { title: '免费注册' } },

      /*
       * ===== 老地址兼容（老版 Thymeleaf 的 URL 形式）=====
       *
       * 各模块的 templates/*.html 已经删了，但地址形式保留下来，全部由这个 SPA 接管：
       *   /index.html            -> 首页           （老 product: fkmall.work/index.html）
       *   /123.html              -> 商品详情       （老 item: item.fkmall.work/{skuId}.html）
       *   /list.html?keyword=x   -> 搜索结果       （老 search: search.fkmall.work/list.html）
       *   /cart.html             -> 购物车         （老 cart: cart.fkmall.work/cart.html）
       *   /toTrade               -> 确认订单       （老 order: order.fkmall.work/toTrade）
       *   /paySuccess            -> 支付结果       （老 order: order.fkmall.work/paySuccess）
       *   /memberOrder.html      -> 我的订单       （老 member: member.fkmall.work/memberOrder.html）
       *   /login.html /reg.html  -> 登录 / 注册    （老 auth: auth.fkmall.work/login.html）
       *
       * 参数名沿用老页面（keyword / catalog3Id / sort / hasStock / out_trade_no 等），
       * 因为 SearchView / PayResultView 本来就是按老参数写的，直接复用即可。
       * 注意：这些地址是**前端**的老形式；后端模板删掉后，直连各微服务域名的老地址不再渲染页面。
       */
      { path: 'index.html', name: 'legacy-home', component: () => import('@/views/home/HomeView.vue'), meta: { title: '方块商城 - 正品低价、品质保障' } },
      { path: ':skuId(\\d+).html', name: 'legacy-item', component: () => import('@/views/item/ItemView.vue'), meta: { title: '商品详情' } },
      { path: 'list.html', name: 'legacy-search', component: () => import('@/views/search/SearchView.vue'), meta: { title: '搜索结果' }, beforeEnter: redirectSeckillTag },
      { path: 'category.html', name: 'legacy-category', component: () => import('@/views/home/CategoryView.vue'), meta: { title: '全部商品分类' } },
      { path: 'cart.html', name: 'legacy-cart', component: () => import('@/views/cart/CartView.vue'), meta: { title: '我的购物车' } },
      { path: 'addToCartSuccess.html', name: 'legacy-add-cart-success', component: () => import('@/views/cart/AddToCartSuccessView.vue'), meta: { title: '商品已成功加入购物车' } },
      { path: 'seckillSuccess.html', name: 'legacy-seckill-success', component: () => import('@/views/seckill/SeckillResultView.vue'), meta: { title: '秒杀结果' } },
      { path: 'toTrade', name: 'legacy-confirm', component: () => import('@/views/order/ConfirmView.vue'), meta: { title: '确认订单' } },
      { path: 'orderSuccess.html', name: 'legacy-order-success', component: () => import('@/views/order/OrderWaitPayView.vue'), meta: { title: '订单提交成功' } },
      { path: 'paySuccess', name: 'legacy-pay-success', component: () => import('@/views/order/PayResultView.vue'), meta: { title: '支付结果' } },
      { path: 'memberOrder.html', name: 'legacy-orders', component: () => import('@/views/order/OrderListView.vue'), meta: { title: '我的订单' } },
      { path: 'login.html', name: 'legacy-login', component: () => import('@/views/auth/LoginView.vue'), meta: { title: '会员登录' } },
      { path: 'reg.html', name: 'legacy-register', component: () => import('@/views/auth/RegisterView.vue'), meta: { title: '免费注册' } },

      { path: 'plus', name: 'plus', component: () => import('@/views/PlaceholderView.vue'), meta: { title: 'PLUS 会员' } },
      { path: 'service', name: 'service', component: () => import('@/views/PlaceholderView.vue'), meta: { title: '客户服务' } },
      { path: 'enterprise', name: 'enterprise', component: () => import('@/views/PlaceholderView.vue'), meta: { title: '企业采购' } },
      { path: 'member', name: 'member', component: () => import('@/views/PlaceholderView.vue'), meta: { title: '我的会员中心' } },
      { path: 'sitemap', name: 'sitemap', component: () => import('@/views/PlaceholderView.vue'), meta: { title: '网站导航' } },
      { path: 'app', name: 'app', component: () => import('@/views/PlaceholderView.vue'), meta: { title: '手机方块商城' } },
      { path: ':pathMatch(.*)*', name: 'not-found', component: () => import('@/views/PlaceholderView.vue'), meta: { title: '页面不存在' } },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  // 切页面回到顶部；首页里做锚点跳转时会覆盖这个行为
  scrollBehavior: () => ({ top: 0 }),
})

router.afterEach((to) => {
  const title = to.meta.title as string | undefined
  if (title) document.title = title
})

export default router
