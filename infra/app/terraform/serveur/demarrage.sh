#!/bin/sh
# Un conteneur n'a pas systemd : après un redémarrage, on relance les services installés par Ansible.
ssh-keygen -A
mkdir -p /run/sshd

for service in smartcampus-api nginx; do
    if [ -x "/etc/init.d/$service" ]; then
        "/etc/init.d/$service" start || echo "Démarrage de $service impossible" >&2
    fi
done

exec /usr/sbin/sshd -D -e
