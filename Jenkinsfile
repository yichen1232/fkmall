// fkmall CI/CD：一键全量构建并部署后端服务
// 流程：拉代码 → mvn package（全量）→ 逐个 docker build & push（本地 registry）→ kubectl set image → rollout

def SERVICES = [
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

pipeline {
    agent any

    options {
        buildDiscarder(logRotator(numToKeepStr: '10'))
        disableConcurrentBuilds()
    }

    environment {
        REGISTRY   = '162.251.93.215:5000'
        TAG        = "${env.BUILD_NUMBER}"
        MAVEN_OPTS = '-Xmx512m'
    }

    stages {
        stage('Maven 全量打包') {
            steps {
                sh 'mvn -B -Dmaven.test.skip=true package'
            }
        }

        stage('构建并推送镜像') {
            steps {
                script {
                    for (int i = 0; i < SERVICES.size(); i++) {
                        def svc = SERVICES[i]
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
                    for (int i = 0; i < SERVICES.size(); i++) {
                        def svc = SERVICES[i]
                        sh "kubectl -n fkmall set image deploy/${svc} ${svc}=${REGISTRY}/${svc}:${TAG}"
                    }
                    for (int i = 0; i < SERVICES.size(); i++) {
                        def svc = SERVICES[i]
                        sh "kubectl -n fkmall rollout status deploy/${svc} --timeout=180s"
                    }
                }
            }
        }
    }
}
