// Needs a JDK 17+ on the agent.
pipeline {
    agent any
    options { timeout(time: 15, unit: 'MINUTES') }
    stages {
        stage('Test') {
            steps { sh './mvnw -B -ntp test' }
        }
    }
    post {
        always { junit 'target/surefire-reports/*.xml' }
    }
}
