<script setup lang="ts">
/**
 * 页脚
 * 老页面根本没有页脚（body 在秒杀楼层后就结束了），这是新增的结构。
 */
const columns = [
  {
    title: '购物指南',
    links: ['购物流程', '会员介绍', '生活旅行', '常见问题', '大家电'],
  },
  {
    title: '配送方式',
    links: ['上门自提', '211限时达', '配送服务查询', '配送费收取标准', '海外配送'],
  },
  {
    title: '支付方式',
    links: ['货到付款', '在线支付', '分期付款', '公司转账', '优惠券'],
  },
  {
    title: '售后服务',
    links: ['售后政策', '价格保护', '退款说明', '返修/退换货', '取消订单'],
  },
]
</script>

<template>
  <footer class="footer">
    <div class="container footer__inner">
      <div class="footer__cols">
        <section v-for="column in columns" :key="column.title" class="footer__col">
          <h3 class="footer__title">{{ column.title }}</h3>
          <ul>
            <li v-for="link in column.links" :key="link">
              <RouterLink
                :to="{ path: '/service', query: { name: link } }"
                class="footer__link"
              >{{ link }}</RouterLink>
            </li>
          </ul>
        </section>

        <section class="footer__col footer__col--contact">
          <h3 class="footer__title">客服热线</h3>
          <p class="footer__phone">400-000-0000</p>
          <p class="footer__time">周一至周日 8:00-18:00</p>
          <p class="footer__note">本项目为仿京东全栈练习，非商业用途</p>
        </section>
      </div>

      <div class="footer__bottom">
        <p>方块商城 FKMALL · Spring Cloud + Vue 3 全栈练习项目</p>
        <p class="footer__copy">© 2024 fkmall.work 仅供学习使用</p>
      </div>
    </div>
  </footer>
</template>

<style scoped>
.footer {
  margin-top: 32px;
  padding: 40px 0 24px;
  background: var(--white);
  border-top: 1px solid var(--line);
}

.footer__cols {
  display: grid;
  grid-template-columns: repeat(4, 1fr) 1.4fr;
  gap: 24px;
}

.footer__title {
  margin-bottom: 12px;
  font-size: 14px;
  font-weight: 600;
}

.footer__link {
  display: inline-block;
  padding: 4px 0;
  font-size: 13px;
  color: var(--text-2);
}

.footer__link:hover {
  color: var(--brand);
}

.footer__phone {
  font-size: 22px;
  font-weight: 700;
  color: var(--brand);
}

.footer__time {
  margin-top: 4px;
  font-size: 12px;
  color: var(--text-3);
}

.footer__note {
  margin-top: 10px;
  font-size: 12px;
  color: var(--text-3);
}

.footer__bottom {
  margin-top: 28px;
  padding-top: 16px;
  border-top: 1px solid var(--line);
  text-align: center;
  font-size: 12px;
  color: var(--text-3);
}

.footer__copy {
  margin-top: 4px;
}
</style>
