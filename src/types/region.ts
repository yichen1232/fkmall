/**
 * 行政区划（省 / 市 / 区）类型
 *
 * 对齐后端 AmapController#district 的返回：
 *   { code:0, name:"中国", level:"country", adcode:"100000",
 *     data:[ { name:"江苏省", adcode:"320000", level:"province",
 *              children:[ { name:"南京市", adcode:"320100", level:"city",
 *                           children:[ { name:"玄武区", adcode:"320102", level:"district" } ] } ] } ] }
 *
 * 高德对缺失字段返回空数组，AmapController 里已经统一转成 null，所以这里字段都是可选的。
 */
export interface RegionNode {
  name: string
  adcode: string
  /** province / city / district */
  level?: string
  /** "经度,纬度" */
  center?: string
  /** 下一级行政区；subdistrict=2 时，市下面直接带 children（区） */
  children?: RegionNode[]
}

/** 选择器产出的值，和 MemberReceiveAddressEntity 的字段一一对应 */
export interface RegionValue {
  province: string
  city: string
  region: string
  /** 区县 adcode（高德行政区划编码），存到地址表 areacode 字段 */
  adcode?: string
}
