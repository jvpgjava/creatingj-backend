pipeline {
  agent any

  environment {
    MAVEN_OPTS = '-Xmx1024m'
    DEPLOY_USER = 'jgrando'
    DEPLOY_HOST = '127.0.0.1'
    SSH_KEY = '/opt/jenkins-home/.ssh/id_ed25519_deploy'
    API_PORT = '8092'
    SERVICE_NAME = 'creatingj-backend.service'
  }

  options {
    buildDiscarder(logRotator(numToKeepStr: '10'))
    disableConcurrentBuilds()
    skipDefaultCheckout()
    timestamps()
    timeout(time: 20, unit: 'MINUTES')
  }

  triggers {
    githubPush()
  }

  stages {
    stage('Checkout') {
      steps {
        checkout scm
      }
    }

    stage('Validate and build') {
      steps {
        sh '''
          set -eu
          if [ -x /opt/jdks/jdk-25/bin/java ]; then
            export JAVA_HOME=/opt/jdks/jdk-25
            export PATH="$JAVA_HOME/bin:$PATH"
          elif [ -x /usr/lib/jvm/java-25-openjdk/bin/java ]; then
            export JAVA_HOME=/usr/lib/jvm/java-25-openjdk
            export PATH="$JAVA_HOME/bin:$PATH"
          fi

          java_major=$(java -version 2>&1 | sed -n 's/.*version "\\([0-9][0-9]*\\).*/\\1/p' | head -n 1)
          if [ "${java_major:-0}" -lt 25 ]; then
            echo "Java 25+ obrigatorio em /opt/jdks/jdk-25, /usr/lib/jvm/java-25-openjdk ou PATH (encontrado: ${java_major:-desconhecido})" >&2
            exit 1
          fi

          java -version
          chmod +x ./mvnw

          mvn_extra=""
          if [ ! -f config/checkstyle/checkstyle.xml ]; then
            mvn_extra="-Dcheckstyle.skip=true"
          fi

          ./mvnw -B -ntp $mvn_extra clean verify
        '''
      }
      post {
        always {
          junit allowEmptyResults: true, testResults: 'target/surefire-reports/*.xml,target/failsafe-reports/*.xml'
        }
      }
    }

    stage('Audit contract for secrets') {
      steps {
        sh '''
          set -eu
          if [ -f openapi/openapi-v1.yaml ] && grep -E "(CRJ_API_KEY=|STAC_API_KEY=|passwordHash|-----BEGIN .* PRIVATE KEY-----)" openapi/openapi-v1.yaml; then
            echo "Segredo ou campo proibido encontrado no snapshot OpenAPI!" >&2
            exit 1
          fi
        '''
      }
    }

    stage('Deploy') {
      steps {
        sh '''
          set -eu
          case "${BUILD_NUMBER:-}" in
            ''|*[!0-9]*) echo 'BUILD_NUMBER must be numeric' >&2; exit 1 ;;
          esac

          deploy_root='/var/www/creatingj/backend'
          release="$deploy_root/releases/$BUILD_NUMBER"
          current="$deploy_root/current.jar"
          next_link="$deploy_root/.current.$BUILD_NUMBER.next"
          jar=$(ls target/creatingj-backend-*.jar | grep -v 'original' | head -n 1)
          previous=$(readlink "$current" 2>/dev/null || true)

          remote() {
            ssh -i "$SSH_KEY" \
              -o StrictHostKeyChecking=accept-new \
              -o IdentitiesOnly=yes \
              -o BatchMode=yes \
              "$DEPLOY_USER@$DEPLOY_HOST" "$1"
          }

          rollback() {
            echo 'Backend health check failed; restoring previous release' >&2
            if [ -n "$previous" ]; then
              ln -s "$previous" "$next_link"
              mv -Tf "$next_link" "$current"
              remote "sudo -n /usr/bin/systemctl restart $SERVICE_NAME"
            fi
            exit 1
          }

          test -n "$jar"
          test -f "$jar"
          test ! -e "$release"
          install -d -m 0755 "$release"
          install -m 0644 "$jar" "$release/app.jar"

          ln -s "releases/$BUILD_NUMBER/app.jar" "$next_link"
          mv -Tf "$next_link" "$current"

          if ! remote "sudo -n /usr/bin/systemctl restart $SERVICE_NAME"; then
            rollback
          fi

          attempt=0
          while [ "$attempt" -lt 30 ]; do
            if remote "curl --fail --silent --max-time 2 http://127.0.0.1:$API_PORT/actuator/health >/dev/null"; then
              echo "CreatingJ Backend deployed to $release"
              exit 0
            fi
            attempt=$((attempt + 1))
            sleep 2
          done

          rollback
        '''
      }
    }
  }
}
