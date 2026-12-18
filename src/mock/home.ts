import type {
  CarouselSlide,
  ChannelCard,
  GoodsCard,
  NavLink,
  NewsItem,
  PromoItem,
  SeckillGoods,
  ServiceEntry,
  TrustItem,
} from '@/types/home'

/* ==========================================================================
 * 首页静态数据 / 兜底数据
 *
 * 说明：这些不是"假数据"，来源是旧版 templates/index.html + 商品库真实分类。
 *   - 老页面里写死的轮播、快报、服务宫格、楼层商品，Vue 版先把它们收进这里，
 *     后面接后台广告位 / 商品接口时，逐个替换成 api 调用即可（结构不用动）。
 *   - LEVEL1_NAMES 的依据是 pms_category 的一级分类 id（1~21），
 *     名字取自老 index.html 里被注释掉的那几个 ctg-data 分组。
 * ========================================================================== */

/**
 * 一级分类 id -> 名称
 *
 * 数据来源：`fk_pms.pms_category` 表中 `parent_cid = 0` 的真实记录
 *   1  图书、音像、电子书刊      8  个护化妆        15 珠宝
 *   2  手机                      9  服饰内衣        16 汽车用品
 *   3  家用电器                 10 钟表            17 运动健康
 *   4  数码                     11 鞋靴            18 玩具乐器
 *   5  家居家装                 12 母婴            19 彩票、旅行、充值、票务
 *   6  电脑办公                 13 礼品箱包        20 生鲜
 *   7  厨具                     14 食品饮料、保健食品  21 整车
 *
 * 校对 SQL（改完记得再跑一遍，别凭印象改）：
 *   SELECT cat_id, sort, name FROM fk_pms.pms_category WHERE parent_cid = 0 ORDER BY cat_id;
 *
 * 注意：这里只是"后端还没有 JSON 接口"时的临时兜底。
 * /api/product/web/index/categories 一就绪，前端会自动改用它，本表就不再生效。
 */
export const LEVEL1_NAMES: Record<string, string> = {
  '1': '图书、音像、电子书刊',
  '2': '手机',
  '3': '家用电器',
  '4': '数码',
  '5': '家居家装',
  '6': '电脑办公',
  '7': '厨具',
  '8': '个护化妆',
  '9': '服饰内衣',
  '10': '钟表',
  '11': '鞋靴',
  '12': '母婴',
  '13': '礼品箱包',
  '14': '食品饮料、保健食品',
  '15': '珠宝',
  '16': '汽车用品',
  '17': '运动健康',
  '18': '玩具乐器',
  '19': '彩票、旅行、充值、票务',
  '20': '生鲜',
  '21': '整车',
}

/**
 * 左侧菜单的"行"怎么排（对应真京东首页那种「手机 / 数码」多分类并一行的版式）
 *
 * 为什么要有这层：数据库里是 21 个一级分类，真京东左侧只排十来行，
 * 把语义相近的并成一行（手机+数码、钟表+珠宝…）。
 *
 * 注意：这里只放 **id 分组**，显示文字由 CategoryMenu 用数据库真名拼（多 id 用 " / " 连接），
 * 所以不存在"又手写一遍名字"的问题 —— 名字永远来自 pms_category。
 */
export const CATEGORY_MENU_GROUPS: string[][] = [
  ['2', '4'], // 手机 / 数码
  ['3'], // 家用电器
  ['6'], // 电脑办公
  ['5'], // 家居家装
  ['7'], // 厨具
  ['9'], // 服饰内衣
  ['11', '13'], // 鞋靴 / 礼品箱包
  ['10', '15'], // 钟表 / 珠宝
  ['8'], // 个护化妆
  ['12'], // 母婴
  ['18'], // 玩具乐器
  ['17'], // 运动健康
  ['16', '21'], // 汽车用品 / 整车
  ['14'], // 食品饮料、保健食品
  ['20'], // 生鲜
  ['1'], // 图书、音像、电子书刊
  ['19'], // 彩票、旅行、充值、票务
]

/** 频道广场（对应真京东首页首屏下面的「频道广场」四张卡） */
export const CHANNELS: ChannelCard[] = [
  {
    id: 'ch1',
    title: '新品首发',
    sub: '新品尝鲜 · 早买早享受',
    image: '/img/home/side-01.jpg',
    link: '/list.html?tag=new',
    tone: 'coral',
  },
  {
    id: 'ch2',
    title: '超级排行榜',
    sub: '热销榜单 · 闭眼入不踩坑',
    image: '/img/home/goods-01.jpg',
    link: '/list.html?tag=rank',
    tone: 'rose',
  },
  {
    id: 'ch3',
    title: '电脑数码',
    sub: '值得买低价 · 办公游戏本',
    image: '/img/home/goods-05.jpg',
    link: '/list.html?catalog1Id=6',
    tone: 'blue',
  },
  {
    id: 'ch4',
    title: '方块精选',
    sub: '自有品牌 · 品质好物',
    image: '/img/home/goods-08.jpg',
    link: '/list.html?tag=select',
    tone: 'violet',
  },
]

/** 顶部主导航（对应老页面 .header_form_nav） */
export const NAV_LINKS: NavLink[] = [
  // 秒杀直接进秒杀页（以前指向 /list.html?tag=seckill，会落到搜索页上，和 /seckill 成了两个界面）
  { label: '秒杀', to: '/seckill', hot: true },
  { label: '领券中心', to: '/coupon', hot: true },
  // TODO: 待接入对应页面后恢复
  // { label: 'PLUS会员', to: '/plus' },
  // { label: '品牌闪购', to: '/list.html?tag=brand' },
  // { label: '企业购', to: '/enterprise' },
  // { label: '数码电器', to: '/list.html?catalog1Id=3' },
  // { label: '超市生鲜', to: '/list.html?catalog1Id=20' },
  // { label: '服饰美妆', to: '/list.html?catalog1Id=8' },
  // { label: '客户服务', to: '/service' },
]

/** 轮播图，images 来自 html/首页资源/index/img（已拷到 public/img/home） */
export const CAROUSEL: CarouselSlide[] = [
  { id: 'c1', image: '/img/home/carousel-1.png', title: '英雄集结 换我上场', link: '/list.html?keyword=超级英雄' },
  { id: 'c2', image: '/img/home/carousel-2.png', title: '全场每满 199 减 100', link: '/list.html?tag=quanman' },
  { id: 'c3', image: '/img/home/carousel-3.png', title: '爆品直降 限时抢购', link: '/list.html?tag=flash' },
  { id: 'c4', image: '/img/home/carousel-4.png', title: '品牌好物 天天低价', link: '/list.html?tag=brand' },
]

/** 轮播右侧两个小广告位（390x130） */
export const PROMOS: PromoItem[] = [
  { id: 'p1', image: '/img/home/promo-a.jpg', title: '网络产品 好路由 信号强', link: '/list.html?keyword=路由器' },
  { id: 'p2', image: '/img/home/promo-b.jpg', title: '智能生活 品质之选', link: '/list.html?keyword=智能家居' },
]

/** 快报 - 促销 */
export const NEWS_PROMOTION: NewsItem[] = [
  { id: 'n1', text: '全民纸巾大作战，整箱直降', time: '10:20' },
  { id: 'n2', text: '家具建材满 999 减 300 元', time: '09:45' },
  { id: 'n3', text: '黑科技冰箱，下单立减千元', time: '昨天' },
  { id: 'n4', text: '抢 102 减 101 神券！', time: '昨天' },
]

/** 快报 - 公告 */
export const NEWS_NOTICE: NewsItem[] = [
  { id: 'a1', text: '关于双节期间物流时效的说明', time: '10:02' },
  { id: 'a2', text: '平台价格保护规则更新公告', time: '昨天' },
  { id: 'a3', text: '新增 7 天无理由退货类目', time: '3天前' },
  { id: 'a4', text: '系统维护通知（每周三 02:00）', time: '3天前' },
]

/** 服务宫格 12 宫格 */
export const SERVICES: ServiceEntry[] = [
  { id: 's1', label: '话费', short: '充', color: '#ff7a45' },
  { id: 's2', label: '机票', short: '机', color: '#40a9ff' },
  { id: 's3', label: '酒店', short: '住', color: '#36cfc9' },
  { id: 's4', label: '游戏', short: '游', color: '#9254de' },
  { id: 's5', label: '火车票', short: '票', color: '#73d13d' },
  { id: 's6', label: '电影票', short: '影', color: '#f759ab' },
  { id: 's7', label: '理财', short: '财', color: '#ffa940' },
  { id: 's8', label: '众筹', short: '筹', color: '#b37feb' },
  { id: 's9', label: '白条', short: '条', color: '#ffc53d' },
  { id: 's10', label: '企业购', short: '企', color: '#597ef7' },
  { id: 's11', label: '礼品卡', short: '礼', color: '#ff85c0' },
  { id: 's12', label: '更多', short: '…', color: '#bfbfbf' },
]

/**
 * 秒杀商品
 *
 * 真实链路：seckill 服务的定时任务把场次商品预热进 Redis，
 * 老首页用 $.get('https://seckill.fkmall.work/getCurrentSeckillSkus') 拉取。
 * Vue 版接接口时，把这里换成 api/home.ts 里的 getSeckillSkus() 即可（数据结构已对齐）。
 */
export const SECKILL_GOODS: SeckillGoods[] = [
  {
    id: '1001',
    title: '花王 (Merries) 妙而舒 纸尿裤 大号 L54 片（9-14kg）',
    image: '/img/home/goods-01.jpg',
    price: 83.9,
    seckillPrice: 83.9,
    originPrice: 99.9,
    soldPercent: 68,
  },
  {
    id: '1002',
    title: '华为 智能手机 4GB+32GB 月光银 移动联通电信4G',
    image: '/img/home/goods-02.jpg',
    price: 17.9,
    seckillPrice: 17.9,
    originPrice: 29.9,
    soldPercent: 82,
  },
  {
    id: '1003',
    title: '超能 植翠低泡洗衣液（鲜艳亮丽）2kg 袋装',
    image: '/img/home/goods-03.jpg',
    price: 20.7,
    seckillPrice: 20.7,
    originPrice: 44.9,
    soldPercent: 45,
  },
  {
    id: '1004',
    title: '长城 特选5年橡木桶解百纳干红葡萄酒 整箱装',
    image: '/img/home/goods-04.jpg',
    price: 399,
    seckillPrice: 399,
    originPrice: 599,
    soldPercent: 31,
  },
  {
    id: '1005',
    title: '惠普 暗影精灵 2代 Pro 15.6 英寸游戏笔记本',
    image: '/img/home/goods-05.jpg',
    price: 5999,
    seckillPrice: 5999,
    originPrice: 6499,
    soldPercent: 12,
  },
  {
    id: '1006',
    title: 'Apple iMac 21.5 英寸一体机 4K 屏',
    image: '/img/home/goods-06.jpg',
    price: 9588,
    seckillPrice: 9588,
    originPrice: 10288,
    soldPercent: 8,
  },
  {
    id: '1007',
    title: '中柏 EZpad 4S Pro 10.6 英寸二合一平板电脑',
    image: '/img/home/goods-07.jpg',
    price: 848,
    seckillPrice: 848,
    originPrice: 899,
    soldPercent: 56,
  },
  {
    id: '1008',
    title: '飞利浦 电动牙刷 HX6761/03 亮白型 声波震动',
    image: '/img/home/goods-08.jpg',
    price: 379,
    seckillPrice: 379,
    originPrice: 698,
    soldPercent: 74,
  },
  {
    id: '1009',
    title: '美的 258 升 变频智能三门冰箱 一级能效',
    image: '/img/home/goods-09.jpg',
    price: 3088,
    seckillPrice: 3088,
    originPrice: 3299,
    soldPercent: 23,
  },
  {
    id: '1010',
    title: '蒙羊 内蒙古羔羊羊肋排 2.4 斤 原切',
    image: '/img/home/goods-10.jpg',
    price: 99.9,
    seckillPrice: 99.9,
    originPrice: 199,
    soldPercent: 91,
  },
]

/** 为你推荐：先用同一批商品（后续接 search 服务的推荐接口） */
export const RECOMMEND_GOODS: GoodsCard[] = [
  { id: '2001', title: '花王 妙而舒 纸尿裤 大号 L54 片', image: '/img/home/goods-01.jpg', price: 83.9, originPrice: 99.9 },
  { id: '2002', title: '华为 智能手机 4GB+32GB 月光银', image: '/img/home/goods-02.jpg', price: 17.9, originPrice: 29.9 },
  { id: '2003', title: '超能 植翠低泡洗衣液 2kg 袋装', image: '/img/home/goods-03.jpg', price: 20.7, originPrice: 44.9 },
  { id: '2004', title: '长城 解百纳干红葡萄酒 整箱装', image: '/img/home/goods-04.jpg', price: 399, originPrice: 599 },
  { id: '2005', title: '惠普 暗影精灵 2代 Pro 游戏本', image: '/img/home/goods-05.jpg', price: 5999, originPrice: 6499 },
  { id: '2006', title: 'Apple iMac 21.5 英寸 4K 一体机', image: '/img/home/goods-06.jpg', price: 9588, originPrice: 10288 },
  { id: '2007', title: '中柏 EZpad 4S Pro 二合一平板', image: '/img/home/goods-07.jpg', price: 848, originPrice: 899 },
  { id: '2008', title: '飞利浦 电动牙刷 HX6761/03 亮白型', image: '/img/home/goods-08.jpg', price: 379, originPrice: 698 },
  { id: '2009', title: '美的 258 升 变频三门冰箱', image: '/img/home/goods-09.jpg', price: 3088, originPrice: 3299 },
  { id: '2010', title: '蒙羊 内蒙古羔羊羊肋排 2.4 斤', image: '/img/home/goods-10.jpg', price: 99.9, originPrice: 199 },
]

/** 服务保障条 */
export const TRUST_ITEMS: TrustItem[] = [
  { id: 't1', title: '正品保障', desc: '品牌授权 · 假一赔十', short: '正' },
  { id: 't2', title: '极速物流', desc: '211 限时达 · 次日达', short: '速' },
  { id: 't3', title: '无忧售后', desc: '7 天无理由 · 上门取件', short: '退' },
  { id: 't4', title: '天天低价', desc: '价格保护 · 买贵必赔', short: '价' },
]