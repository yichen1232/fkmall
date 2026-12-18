// fk-vue 前端 CI：分支 fk-vue，任务名 fkmall-fk-vue
// 流程：Node 构建 dist → 基于 registry 里 fkmall-gateway:base 覆盖 /app/dist → 推送新 tag → 更新 fkmall-gateway
// 注意：base 镜像里的 jar 是网关后端 jar，不含 dist 之外的变更；
//       网关后端代码有更新时，需在服务器重建并推送 fkmall-gateway:base（见部署说明）。

pipeline {
    agent any

    options {
        buildDiscarder(logRotator(numToKeepStr: '10'))
        disableConcurrentBuilds()
    }

    environment {
        REGISTRY = "${env.REGISTRY_HOST ?: 'registry.example.com:5000'}"
        TAG      = "${env.BUILD_NUMBER}"
    }

    stages {
        stage('安装依赖') {
            steps {
                sh 'node -v && npm -v'
                sh 'npm ci --no-audit --no-fund --registry=https://registry.npmmirror.com'
            }
        }

        stage('构建前端') {
            steps {
                sh 'npm run build-only'
                sh 'ls -lh dist/ | head -20'
            }
        }

        stage('构建网关镜像并推送') {
            steps {
                sh '''
                    rm -rf /tmp/fkvue-image && mkdir -p /tmp/fkvue-image
                    cp -r dist /tmp/fkvue-image/dist
                    cat > /tmp/fkvue-image/Dockerfile <<EOF
FROM ${REGISTRY}/fkmall-gateway:base
RUN rm -rf /app/dist
COPY --chown=app:app dist /app/dist
EOF
                    docker build -f /tmp/fkvue-image/Dockerfile -t ${REGISTRY}/fkmall-gateway:${TAG} /tmp/fkvue-image
                    docker push ${REGISTRY}/fkmall-gateway:${TAG}
                '''
            }
        }

        stage('部署到 k3s') {
            steps {
                sh 'kubectl -n fkmall set image deploy/fkmall-gateway fkmall-gateway=${REGISTRY}/fkmall-gateway:${TAG}'
                sh 'kubectl -n fkmall rollout status deploy/fkmall-gateway --timeout=180s'
            }
        }
    }

    post {
        always {
            sh 'rm -rf node_modules /tmp/fkvue-image'
        }
    }
}
