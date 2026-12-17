// fkmall CI/CD：Gitee(master) → Maven 打包 → Docker 构建并推送(本地 registry) → kubectl set image 滚动更新
// Jenkins 用法：新建 Pipeline → Definition: Pipeline script from SCM → Script Path: Jenkinsfile
// 构建时选参数 SERVICE（先试 fkmall-product）
pipeline {
    agent any

    options {
        timestamps()
        buildDiscarder(logRotator(numToKeepStr: '10'))
        disableConcurrentBuilds()
    }

    parameters {
        choice(name: 'SERVICE', choices: [
            'fkmall-product',
            'fkmall-auth-server',
            'fkmall-cart',
            'fkmall-coupon',
            'fkmall-member',
            'fkmall-order',
            'fkmall-search',
            'fkmall-seckill',
            'fkmall-third-party',
            'fkmall-ware',
            'ruoyi-admin'
        ], description: '要构建并部署的服务（gateway 镜像里带前端 dist，暂不在本流水线内）')
    }

    environment {
        REGISTRY   = '162.251.93.215:5000'
        TAG        = "${env.BUILD_NUMBER}"
        MAVEN_OPTS = '-Xmx512m'
    }

    stages {
        stage('Maven 打包') {
            steps {
                script {
                    def module = params.SERVICE == 'ruoyi-admin' ? ':ruoyi-admin' : ":${params.SERVICE}"
                    sh "mvn -B -Dmaven.test.skip=true -pl ${module} -am package"
                }
            }
        }

        stage('Docker 构建并推送') {
            steps {
                script {
                    def svc = params.SERVICE
                    def jar = svc == 'ruoyi-admin'
                        ? 'RuoYi/ruoyi-admin/target/ruoyi-admin.jar'
                        : "${svc}/target/${svc}-0.0.1-SNAPSHOT.jar"
                    sh """
                        ls -lh "${jar}"
                        docker build -f ci/Dockerfile --build-arg JAR_FILE=${jar} -t ${REGISTRY}/${svc}:${TAG} .
                        docker push ${REGISTRY}/${svc}:${TAG}
                    """
                }
            }
        }

        stage('部署到 k3s') {
            steps {
                script {
                    def svc = params.SERVICE
                    sh "kubectl -n fkmall set image deploy/${svc} ${svc}=${REGISTRY}/${svc}:${TAG}"
                    sh "kubectl -n fkmall rollout status deploy/${svc} --timeout=180s"
                }
            }
        }
    }
}
