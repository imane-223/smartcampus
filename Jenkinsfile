pipeline {
    agent any

    options {
        timestamps()
    }

    stages {
        stage('Vérifier le projet') {
            parallel {
                stage('Backend') {
                    steps {
                        sh 'java -version'
                        sh 'sh ./mvnw -B verify'
                    }
                    post {
                        always {
                            junit allowEmptyResults: true, testResults: 'target/surefire-reports/*.xml'
                        }
                    }
                }
                stage('Frontend') {
                    steps {
                        dir('frontend') {
                            sh 'npm ci'
                            sh 'npm run build'
                            sh 'npm test'
                        }
                    }
                }
            }
        }
    }
}
