import { fileURLToPath, URL } from 'node:url'

import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')

  // 后端入口（本地开发时改 .env.development 即可，不用动这个文件）
  const gateway = env.VITE_GATEWAY_URL || 'http://127.0.0.1:88'
  const product = env.VITE_PRODUCT_URL || 'http://127.0.0.1:10000'
  const searchService = env.VITE_SEARCH_URL || 'http://127.0.0.1:12000'
  const authService = env.VITE_AUTH_URL || 'http://127.0.0.1:20000'
  const cartService = env.VITE_CART_URL || 'http://127.0.0.1:40000'
  const orderService = env.VITE_ORDER_URL || 'http://127.0.0.1:9010'
  const memberService = env.VITE_MEMBER_URL || 'http://127.0.0.1:8000'
  const wareService = env.VITE_WARE_URL || 'http://127.0.0.1:11000'
  const seckillService = env.VITE_SECKILL_URL || 'http://127.0.0.1:25000'
  const couponService = env.VITE_COUPON_URL || 'http://127.0.0.1:7000'

  return {
    plugins: [vue(), vueDevTools()],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url)),
      },
    },
    server: {
      port: 5173,
      // 启动后自动打开浏览器（Vite 默认 false，因为 CI/服务器上没有 GUI）
      open: true,
      proxy: {
        // 商品服务的 BFF 接口直连 10000，开发期免启动网关。
        // 剥掉 /api 是为了和网关行为一致：网关路由 /api/product/** 也是剥 /api，
        // 所以 /api/product/web/item/1 → /product/web/item/1，开发与线上路径完全一样。
        '/api/product': {
          target: product,
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api/, ''),
        },
        // 检索服务同理：/api/search/web/list -> /search/web/list
        '/api/search': {
          target: searchService,
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api/, ''),
        },
        // 认证服务：/api/auth/auth/web/login -> /auth/web/login
        // cookieDomainRewrite 是关键：后端 Spring Session 把 Cookie 写在 Domain=fkmall.work 上，
        // 浏览器在 localhost:5173 会直接丢弃（域名不匹配）。这里把 Domain 改写成当前主机，
        // 开发期不用改 hosts、也不用动后端 SessionConfig，生产环境不走这个代理所以无影响。
        '/api/auth': {
          target: authService,
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api/, ''),
          cookieDomainRewrite: { '*': '' },
        },
        // 购物车：/api/cart/web/list -> /cart/web/list
        // 和 auth 一样需要 cookieDomainRewrite：购物车靠 FKMSESSION 认人（以及游客 user-key Cookie）
        '/api/cart': {
          target: cartService,
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api/, ''),
          cookieDomainRewrite: { '*': '' },
        },
        // 订单确认页：/api/order/web/confirm -> /order/web/confirm
        '/api/order': {
          target: orderService,
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api/, ''),
          cookieDomainRewrite: { '*': '' },
        },
        // 会员收货地址：/api/member/web/address/** -> /member/web/address/**
        '/api/member': {
          target: memberService,
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api/, ''),
          cookieDomainRewrite: { '*': '' },
        },
        // 库存/运费：结算页要自己查一次运费（订单服务算的是「商品总额+运费」，
        // 而 confirm 返回的 payPrice 不含运费，页面不查就会价格校验失败）
        '/api/ware': {
          target: wareService,
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api/, ''),
          cookieDomainRewrite: { '*': '' },
        },
        // 优惠券（领券中心 / 我的券）：/api/coupon/coupon/web/** -> /coupon/coupon/web/**
        // 开发期直连 7000 免起网关；线上由网关 coupon_route 做同样的事。
        // cookieDomainRewrite 必须和其他服务一致：后端把 FKMSESSION 写到 fkmall.work 域，
        // 不改写的话 localhost:5173 收不到这个 Cookie，永远提示未登录。
        '/api/coupon': {
          target: couponService,
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api/, ''),
          cookieDomainRewrite: { '*': '' },
        },
        // 秒杀：剥掉的是 /api/seckill（不是 /api），因为秒杀服务的映射不对称：
        //   /api/seckill/getCurrentSeckillSkus      -> /getCurrentSeckillSkus    (SeckillController)
        //   /api/seckill/seckill/web/kill|warm      -> /seckill/web/kill|warm    (WebSeckillController)
        '/api/seckill': {
          target: seckillService,
          changeOrigin: true,
          rewrite: (path) => path.replace(/^\/api\/seckill/, ''),
          cookieDomainRewrite: { '*': '' },
        },
        // 其他 /api/** 仍走网关（以后补的接口、后台管理接口都在这条上）
        '/api': {
          target: gateway,
          changeOrigin: true,
        },
        // 老首页接口（product 服务的 /index/catalog.json）：
        // 走网关要靠 Host=fkmall.work 命中路由，直连商品服务 10000 端口最省事
        '/index/': {
          target: product,
          changeOrigin: true,
        },
        // 老静态资源兜底：某张图还没搬进 public/img 时，走 nginx 那份 /static
        '/static/': {
          target: product,
          changeOrigin: true,
        },
      },
    },
  }
})
