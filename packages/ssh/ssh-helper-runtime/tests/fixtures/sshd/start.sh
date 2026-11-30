#!/bin/sh
set -eu
ssh-keygen -q -t ed25519 -N '' -f /etc/ssh/ssh_host_ed25519_key
install -d -m 700 -o deepersonal -g deepersonal /home/deepersonal/.ssh
install -m 600 -o deepersonal -g deepersonal /fixture-key.pub /home/deepersonal/.ssh/authorized_keys
install -d -m 700 -o deepersonal -g deepersonal /home/deepersonal/workspace
exec /usr/sbin/sshd -D -e -f /etc/ssh/sshd_config
