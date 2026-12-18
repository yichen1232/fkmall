/**
 * 极简事件总线 —— 替代 renren 用的 pubsub-js。
 *
 * 为什么需要它：跨组件通信靠 PubSub（category-cascader → catPath、
 * brand-select → brandId、spu → dataForm 等），但项目里既没有 pubsub-js 依赖，
 * main.js 也没注册过全局 PubSub，运行时会直接 ReferenceError。
 *
 * 这里只实现实际用到的那三个 API，调用写法完全不用改：
 *   const token = PubSub.subscribe('catPath', (msg, val) => { ... })
 *   PubSub.publish('catPath', value)
 *   PubSub.unsubscribe(token)
 * 回调签名和 pubsub-js 一致：第一个参数是 topic，第二个才是数据。
 *
 * main.js 里已把它挂到全局（app.config.globalProperties.PubSub），
 * 所以 `this.PubSub.publish(...)` 和 import 后直接用的 `PubSub.subscribe(...)` 都能工作。
 */

/** topic -> Set<token> */
const topics = new Map()

export function subscribe(topic, callback) {
  const token = { topic, callback }
  if (!topics.has(topic)) {
    topics.set(topic, new Set())
  }
  topics.get(topic).add(token)
  return token
}

export function unsubscribe(token) {
  if (!token) {
    return
  }
  const set = topics.get(token.topic)
  if (set) {
    set.delete(token)
    if (set.size === 0) {
      topics.delete(token.topic)
    }
  }
}

export function publish(topic, data) {
  const set = topics.get(topic)
  if (!set) {
    return
  }
  // 先复制一份再遍历：允许回调内部取消订阅而不影响本次派发
  Array.from(set).forEach(token => {
    try {
      token.callback(topic, data)
    } catch (e) {
      console.error('[pubsub] 处理 topic "' + topic + '" 的回调时出错', e)
    }
  })
}

const pubsub = { subscribe, unsubscribe, publish }

export default pubsub
