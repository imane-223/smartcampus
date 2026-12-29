# Serveur Ubuntu vierge : seulement ce dont Ansible a besoin (SSH, Python, sudo).
FROM ubuntu:24.04

RUN apt-get update \
    && apt-get install -y --no-install-recommends openssh-server python3 sudo \
    && rm -rf /var/lib/apt/lists/* /etc/ssh/ssh_host_* \
    && useradd --create-home --shell /bin/bash deploy \
    && install -d -m 0700 -o deploy -g deploy /home/deploy/.ssh \
    && echo 'deploy ALL=(ALL) NOPASSWD:ALL' > /etc/sudoers.d/deploy \
    && chmod 0440 /etc/sudoers.d/deploy \
    && printf 'PasswordAuthentication no\nPermitRootLogin no\n' > /etc/ssh/sshd_config.d/smartcampus.conf

COPY demarrage.sh /usr/local/sbin/demarrage.sh
RUN chmod 0755 /usr/local/sbin/demarrage.sh

EXPOSE 22
CMD ["/usr/local/sbin/demarrage.sh"]
