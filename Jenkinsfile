// fkmall CI/CD：支持【全量】或【单服务】构建部署
//   SERVICE = ALL         → 全量：mvn package + 全部镜像 + 全部 Deployment 滚动更新
//   SERVICE = fkmall-xxx  → 只构建该服务（-pl :svc -am）+ 只更新该 Deployment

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

    parameters {
        choice(name: 'SERVICE', choices: ['ALL'] + SERVICES,
               description: 'ALL = 全量构建；选单个服务则只构建并部署该服务')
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
                    if (params.SERVICE == 'ALL') {
                        sh 'mvn -B -Dmaven.test.skip=true -T 2 package'
                    } else {
                        def module = params.SERVICE == 'ruoyi-admin' ? ':ruoyi-admin' : ":${params.SERVICE}"
                        sh "mvn -B -Dmaven.test.skip=true -pl ${module} -am package"
                    }
                }
            }
        }

        stage('构建并推送镜像') {
            steps {
                script {
                    def targets = params.SERVICE == 'ALL' ? SERVICES : [params.SERVICE]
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
                    def targets = params.SERVICE == 'ALL' ? SERVICES : [params.SERVICE]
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
