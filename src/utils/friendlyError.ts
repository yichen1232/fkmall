/**
 * 把异常转成可以展示给用户的文案
 *
 * 后端返回的业务提示一般是中文（如「价格校验失败…」「该手机号已经注册过了」），原样展示即可；
 * Axios 的 "Request failed with status code 500" / "Network Error" / 超时，
 * 以及带异常类名、表名、端口、服务名之类的技术信息，统一换成兜底文案，
 * 避免开发/部署细节出现在页面上。
 */
const TECHNICAL_MESSAGE =
  /Exception|Error:|stack|pms_|oms_|sms_|sku_|skuid|skuId|fkmall-|端口|服务未|未启动|是否启动|是否运行|编译|Nacos|Redis|RabbitMQ|Elasticsearch|NullPointer|Feign|SQL|jdbc/i

export function friendlyError(e: unknown, fallback: string): string {
  const message = e instanceof Error ? e.message.trim() : ''
  if (!message) return fallback
  // 没有中文 = 大概率是框架/网络层的英文报错，不直接展示给用户
  if (!/[\u4e00-\u9fa5]/.test(message)) return fallback
  // 带技术细节的中文提示同样不展示
  if (TECHNICAL_MESSAGE.test(message)) return fallback
  return message
}
