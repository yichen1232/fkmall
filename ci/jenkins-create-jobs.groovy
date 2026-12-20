// 在 Jenkins → Manage Jenkins → Script Console 里整段粘贴执行：
// 以 fkmall-ci 为模板，批量创建单服务流水线任务，并移除旧参数定义
import jenkins.model.Jenkins
import hudson.model.ParametersDefinitionProperty

def jenkins = Jenkins.instance
def template = jenkins.getItem('fkmall-ci')
assert template != null : '找不到模板任务 fkmall-ci'

def names = [
    'fkmall-ci',
    'fkmall-aigc',
    'fkmall-auth-server',
    'fkmall-cart',
    'fkmall-coupon',
    'fkmall-member',
    'fkmall-order',
    'fkmall-product',
    'fkmall-search',
    'fkmall-seckill',
    'fkmall-third-party',
    'fkmall-ware',
    'ruoyi-admin'
]

names.each { name ->
    def job = jenkins.getItem(name)
    if (job == null) {
        job = jenkins.copy(template, name)
        println "创建 ${name}"
    } else {
        println "已存在 ${name}（跳过创建）"
    }
    try {
        def prop = job.getProperty(ParametersDefinitionProperty)
        if (prop != null) {
            job.removeProperty(prop)
            println "  ${name}: 已移除参数定义"
        }
    } catch (Exception e) {
        println "  ${name}: 移除参数失败(${e.message})，请手动到 Configure 取消 'This project is parameterized'"
    }
    job.setDescription(name == 'fkmall-ci' ? '全量构建：全部 12 个服务 + RuoYi' : "单服务构建：${name}")
    job.save()
}
println '=== 完成：' + names.size() + ' 个任务 ==='
