// fk-admin 前端 CI：分支 fk-admin，任务名 fkmall-fk-admin
// 流程：Node 构建 dist（build:prod）→ 组装 nginx 镜像 → 推送 → 更新 fk-admin Deployment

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
                // 注意：fk-admin 的 package-lock.json 被 .gitignore 忽略，CI 里用 npm install
                sh 'npm install --no-audit --no-fund --registry=https://registry.npmmirror.com'
            }
        }

        stage('构建前端') {
            steps {
                sh 'npm run build:prod'
                sh 'ls -lh dist/ | head -20'
            }
        }

        stage('构建 nginx 镜像并推送') {
            steps {
                sh '''
                    rm -rf /tmp/fkadmin-image && mkdir -p /tmp/fkadmin-image
                    cp -r dist /tmp/fkadmin-image/dist
                    cp ci/nginx.conf /tmp/fkadmin-image/nginx.conf
                    cat > /tmp/fkadmin-image/Dockerfile <<'EOF'
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY dist /usr/share/nginx/html
EOF
                    docker build -f /tmp/fkadmin-image/Dockerfile -t ${REGISTRY}/fk-admin:${TAG} /tmp/fkadmin-image
                    docker push ${REGISTRY}/fk-admin:${TAG}
                '''
            }
        }

        stage('部署到 k3s') {
            steps {
                sh 'kubectl -n fkmall set image deploy/fk-admin fk-admin=${REGISTRY}/fk-admin:${TAG}'
                sh 'kubectl -n fkmall rollout status deploy/fk-admin --timeout=180s'
            }
        }
    }

    post {
        always {
            sh 'rm -rf node_modules /tmp/fkadmin-image'
        }
    }
}
