FROM jenkins/jenkins:lts-jdk21

USER root
RUN apt-get update \
    && apt-get install -y --no-install-recommends \
       maven python3 python3-pip python3-venv docker-cli curl ca-certificates \
    && mkdir -p /usr/local/lib/docker/cli-plugins \
    && curl -fsSL https://github.com/docker/compose/releases/download/v2.32.4/docker-compose-linux-x86_64 \
       -o /usr/local/lib/docker/cli-plugins/docker-compose \
    && chmod +x /usr/local/lib/docker/cli-plugins/docker-compose \
    && usermod -aG root jenkins \
    && jenkins-plugin-cli --plugins sonar lockable-resources \
    && rm -rf /var/lib/apt/lists/*

USER jenkins
