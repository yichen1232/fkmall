import request from '@/utils/request'

/**
 * 获取阿里云 OSS 直传凭证。
 *
 * 后端：fkmall-third-party 的 OssController#policy（路径 /oss/policy）。
 * 前端要带 /thirdparty 前缀，因为网关那条 third_party_route 是
 * Path=/api/thirdparty/** + RewritePath 剥掉 /api/thirdparty/
 * （对应 /thirdparty/oss/policy）。
 *
 * request 的 baseURL 已经是 /api，所以这里写 /thirdparty/oss/policy
 * 最终请求地址是 /api/thirdparty/oss/policy。
 *
 * 返回体（和若依的拦截器一致，返回整个 body）：
 *   { code: 0, msg: 'success', data: { accessid, policy, signature, dir, host, expire } }
 */
export function getOssPolicy() {
  return request({
    url: '/thirdparty/oss/policy',
    method: 'get'
  })
}
