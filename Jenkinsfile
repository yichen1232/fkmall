// fkmall CI/CD：任务名决定构建范围（不再需要参数）
//   fkmall-ci      → 全量：mvn package + 全部镜像 + 全部 Deployment 滚动更新
//   fkmall-xxx     → 单服务：只构建该服务（-pl :svc -am）+ 只更新该 Deployment
//   ruoyi-admin    → 单服务：只构建 RuoYi 后台

def SERVICES = [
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

def jobName = env.JOB_BASE_NAME ?: ''
def SERVICE = (jobName == 'fkmall-ci' || jobName == 'fkmall-all') ? 'ALL' : jobName

pipeline {
    agent any

    options {
        buildDiscarder(logRotator(numToKeepStr: '10'))
        disableConcurrentBuilds()
    }

    environment {
        REGISTRY   = "${env.REGISTRY_HOST ?: 'registry.example.com:5000'}"
        TAG        = "${env.BUILD_NUMBER}"
        MAVEN_OPTS = '-Xmx512m'
    }

    stages {
        stage('参数解析') {
            steps {
                script {
                    if (SERVICE != 'ALL' && !SERVICES.contains(SERVICE)) {
                        error "无法识别任务名 ${jobName}：应为 fkmall-ci（全量）或以下之一：${SERVICES.join(', ')}"
                    }
                    echo "任务 ${jobName} → 构建范围：${SERVICE == 'ALL' ? 'ALL(全量)' : SERVICE}"
                }
            }
        }

        stage('Maven 打包') {
            steps {
                script {
                    if (SERVICE == 'ALL') {
                        sh 'mvn -B -Dmaven.test.skip=true -T 2 package'
                    } else {
                        sh "mvn -B -Dmaven.test.skip=true -pl :${SERVICE} -am package"
                    }
                }
            }
        }

        stage('构建并推送镜像') {
            steps {
                script {
                    def targets = SERVICE == 'ALL' ? SERVICES : [SERVICE]
                    for (int i = 0; i < targets.size(); i++) {
                        def svc = targets[i]
                        def jar = svc == 'ruoyi-admin'
                            ? 'RuoYi/ruoyi-admin/target/ruoyi-admin.jar'
                            : "${svc}/target/${svc}-0.0.1-SNAPSHOT.jar"
                        echo "=== ${svc} -> ${jar}"
                        sh """
                            ls -lh "${jar}"
                            docker build -f ci/Dockerfile --build-arg JAR_FILE=${jar} -t ${REGISTRY}/${svc}:${TAG} .
                            docker push ${REGISTRY}/${svc}:${TAG}
                        """
                    }
                }
            }
        }

        stage('部署到 k3s') {
            steps {
                script {
                    def targets = SERVICE == 'ALL' ? SERVICES : [SERVICE]
                    for (int i = 0; i < targets.size(); i++) {
                        def svc = targets[i]
                        sh "kubectl -n fkmall set image deploy/${svc} ${svc}=${REGISTRY}/${svc}:${TAG}"
                    }
                    for (int i = 0; i < targets.size(); i++) {
                        def svc = targets[i]
                        sh "kubectl -n fkmall rollout status deploy/${svc} --timeout=180s"
                    }
                }
            }
        }
    }
}
