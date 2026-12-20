pipeline {
    agent any

    stages {
        stage('clone-code') {
            steps {
                sh 'git clone https://github.com/Mr-Dusara/Project-Doom.git -b feature'
            }
        }
        stage('Parallel Scanning') {
            // failFast true // Optional: aborts all parallel branches if one fails
            parallel {
                stage('chekovscan-terraform') {
                    steps {
                        sh 'checkov -d Project-Doom/Terraform/ --framework terraform --compact --quiet'
                    }
                }
                stage('chekovscan-k8s') {
                    // agent { label 'linux' } // Optional: run on a specific agent
                    steps {
                        sh 'checkov -d Project-Doom/kubernets/ --framework kubernetes --compact --quiet'
                    }
                }
                stage('chekovscan-Docker') {
                    // agent { label 'linux' } // Optional: run on a specific agent
                    steps {
                        sh '''checkov -f Project-Doom/frontend/Dockerfile --framework dockerfile --compact --quiet
                              checkov -f Project-Doom/backend/Dockerfile --framework dockerfile --compact --quiet''' 
                        echo 'scan running ...'
                    }
                }
                stage('trivyscan-frontend') {
                    // agent { label 'linux' } // Optional: run on a specific agent
                    steps {
                        sh 'trivy fs --severity HIGH,CRITICAL --ignore-unfixed --exit-code 1 Project-Doom/frontend'
                    }
                }
                stage('trivyscan-backend') {
                    // agent { label 'linux' } // Optional: run on a specific agent
                    steps {
                        sh 'trivy fs --severity HIGH,CRITICAL --ignore-unfixed --exit-code 1 Project-Doom/frontend'
                    }
                }
            }
        }
        stage('SonarQube analysis') {
            steps {
                script {
                    dir('Project-Doom/frontend') {
                        withSonarQubeEnv('sonarqube') {
                            sh "/var/lib/jenkins/tools/hudson.plugins.sonar.SonarRunnerInstallation/sonar-scanner/bin/sonar-scanner -Dsonar.projectKey=client-portal-frontend"
                        }
                        timeout(time: 5, unit: 'MINUTES') {
                            waitForQualityGate abortPipeline: true
                        }
                    }
                    dir('Project-Doom/backend') {
                        withSonarQubeEnv('sonarqube') {
                            sh '/var/lib/jenkins/tools/hudson.plugins.sonar.SonarRunnerInstallation/sonar-scanner/bin/sonar-scanner -Dsonar.projectKey=client-portal-frontend'
                        }
                        timeout(time: 5, unit: 'MINUTES') {
                            waitForQualityGate abortPipeline: true
                        }
                    }
                }
            }
        }
        stage('DockerBuild') {
            steps {
                script {
                    dir('Project-Doom/frontend') {
                     sh "docker build -t dooms002/frontend:latest ."
                     echo 'imagge building'
                    }
                    dir('Project-Doom/backend') {
                     sh "docker build -t dooms002/backend:latest ."
                     echo 'imagge building'
                    }
                }
            }
        }
        stage('ImageScane') {
           parallel {
                stage('FrontendImagescan') {
                    steps {
                        sh 'trivy image dooms002/frontend:latest'
                    }
                }
                stage('BackendImagescan') {
                    steps {
                        sh 'trivy image dooms002/backend:latest'
                    }
                }
           }
        }
       stage('DockerPush') {
            steps {
                
                sh '''
                   docker tag dooms002/frontend:latest dooms002/frontend:V${BUILD_NUMBER}
                   docker tag dooms002/backend:latest dooms002/backend:V${BUILD_NUMBER}
                '''
                withCredentials([usernamePassword(
                    credentialsId: 'docker',
                    usernameVariable: 'DOCKER_USER',
                    passwordVariable: 'DOCKER_PASS'
                )]) {
                    sh '''
                        echo "$DOCKER_PASS" | docker login -u "$DOCKER_USER" --password-stdin
                        docker push dooms002/frontend:latest
                        docker push dooms002/backend:latest
                        docker push dooms002/frontend:V${BUILD_NUMBER}
                        docker push dooms002/backend:V${BUILD_NUMBER}
                        docker logout
                    '''
                }
            }
        } 
        stage('Deployment') {
            steps {
                
                // sh '''
                //    docker tag dooms002/frontend:latest dooms002/frontend:V${BUILD_NUMBER}
                //    docker tag dooms002/backend:latest dooms002/backend:V${BUILD_NUMBER}
                // '''
                withCredentials([string(credentialsId: 'github', variable: 'git_tokan')]) {
                    sh '''
                        cd Project-Doom
                        sed -i "s|image: .*/frontend:.*|image: dooms002/frontend:V${BUILD_NUMBER}|" kubernets/frontend.yaml
                        sed -i "s|image: .*/backend:.*|image: dooms002/backend:V${BUILD_NUMBER}|"   kubernets/backend.yaml

                        git config user.name "jenkins-bot"
                        git config user.email "jenkins-bot@example.com"
                        git add kubernets/
                        git diff --cached --quiet || git commit -m "ci: deploy $IMAGE_TAG to feature [skip ci]"
                        git push https://jenkins:$git_tokan@github.com/Mr-Dusara/Project-Doom.git feature
                    '''
                }
            }
        } 
    }
    post {
        always {
            // Deletes the entire workspace regardless of build result
            cleanWs()
        }
    }
}