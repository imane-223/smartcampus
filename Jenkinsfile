// Agent Linux : JDK 17, Node.js 22, Docker, Terraform >= 1.10, Ansible, ansible-lint.
// Identifiants Jenkins utilisés après l'approbation :
//   smartcampus-db-password : texte secret, mot de passe PostgreSQL
//   smartcampus-ssh         : clé SSH privée sans phrase secrète, utilisateur deploy
pipeline {
    agent any

    options {
        timestamps()
        skipDefaultCheckout(true)
        disableConcurrentBuilds()
    }

    triggers {
        pollSCM('H/2 * * * *')
    }

    environment {
        TF_IN_AUTOMATION = 'true'
        ANSIBLE_CONFIG = "${WORKSPACE}/infra/ansible/ansible.cfg"
    }

    stages {
        // ---------- 1. Construire et tester l'application ----------
        stage('Checkout') {
            steps {
                checkout scm
            }
        }
        stage('Build') {
            steps {
                sh 'java -version'
                sh 'sh ./mvnw -B clean package -DskipTests'
            }
        }
        stage('Test') {
            steps {
                sh 'sh ./mvnw -B test'
            }
            post {
                always {
                    junit allowEmptyResults: true, testResults: 'target/surefire-reports/*.xml'
                }
            }
        }
        stage('Archive') {
            steps {
                archiveArtifacts artifacts: 'target/smartcampus-*.jar', fingerprint: true
            }
        }
        stage('Build Frontend') {
            steps {
                dir('frontend') {
                    sh 'npm ci'
                    sh 'npm run build'
                    sh 'npm test'
                }
            }
        }

        // ---------- 2. Contrôler l'infrastructure, sans rien créer ----------
        stage('Terraform Init') {
            steps {
                dir('infra/terraform') {
                    sh 'terraform init -input=false -backend=false'
                }
            }
        }
        stage('Terraform Check') {
            steps {
                dir('infra/terraform') {
                    sh 'terraform fmt -check -recursive'
                    sh 'terraform validate'
                }
            }
        }
        stage('App Terraform Init') {
            steps {
                dir('infra/app/terraform') {
                    // L'état reste hors de l'espace de travail, qui peut être nettoyé.
                    sh '''
                        mkdir -p -m 700 "$HOME/.smartcampus"
                        terraform init -input=false -reconfigure \
                            -backend-config="path=$HOME/.smartcampus/terraform.tfstate"
                    '''
                }
            }
        }
        stage('App Terraform Fmt') {
            steps {
                dir('infra/app/terraform') {
                    sh 'terraform fmt -check -recursive'
                }
            }
        }
        stage('App Terraform Validate') {
            steps {
                dir('infra/app/terraform') {
                    sh 'terraform validate'
                }
            }
        }
        stage('App Ansible Check') {
            steps {
                dir('infra/ansible') {
                    // L'inventaire n'existe qu'après Terraform Apply.
                    sh 'ansible-playbook -i localhost, --syntax-check site.yml'
                    sh 'ansible-lint site.yml'
                }
            }
        }

        // ---------- 3. Déployer après accord, puis vérifier ----------
        stage('App Terraform Apply') {
            options {
                timeout(time: 1, unit: 'HOURS')
            }
            input {
                message 'Appliquer le déploiement ?'
                ok 'Oui, déployer'
            }
            steps {
                dir('infra/app/terraform') {
                    withCredentials([
                        string(credentialsId: 'smartcampus-db-password', variable: 'TF_VAR_db_password'),
                        sshUserPrivateKey(credentialsId: 'smartcampus-ssh', keyFileVariable: 'SSH_KEY')
                    ]) {
                        sh '''
                            TF_VAR_ssh_public_key="$(ssh-keygen -y -f "$SSH_KEY")"
                            export TF_VAR_ssh_public_key
                            terraform apply -input=false -auto-approve
                        '''
                    }
                }
            }
        }
        stage('App Ansible Deploy') {
            steps {
                dir('infra/ansible') {
                    withCredentials([
                        string(credentialsId: 'smartcampus-db-password', variable: 'DB_PASSWORD'),
                        sshUserPrivateKey(credentialsId: 'smartcampus-ssh', keyFileVariable: 'SSH_KEY')
                    ]) {
                        // Le playbook se termine par la vérification de l'interface et de l'API.
                        sh 'ansible-playbook --private-key "$SSH_KEY" site.yml'
                    }
                }
            }
        }
    }
}
