#!/usr/bin/env bash
# Usage (as root, once):  ./server-setup.sh "<admin public key>" "<ci deploy public key>"
# Each argument is the whole single line from a .pub file, e.g. "ssh-ed25519 AAAA... me@laptop".
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "Run as root." >&2; exit 1; }
ADMIN_KEY="${1:?admin public key missing}"
DEPLOY_KEY="${2:?ci deploy public key missing}"
HERE="$(cd "$(dirname "$0")" && pwd)"

export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get -y upgrade
apt-get -y install ufw fail2ban unattended-upgrades chrony curl ca-certificates gnupg rsync

# ---- Docker, from Docker's own repository ----
install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" > /etc/apt/sources.list.d/docker.list
apt-get update
apt-get -y install docker-ce docker-ce-cli containerd.io docker-compose-plugin
cat > /etc/docker/daemon.json <<'JSON'
{
  "log-driver": "json-file",
  "log-opts": { "max-size": "10m", "max-file": "5" },
  "live-restore": true
}
JSON
systemctl enable --now docker
systemctl restart docker

# ---- people: "admin" can sudo, "deploy" can run the deploy script and nothing else ----
id admin >/dev/null 2>&1 || adduser --disabled-password --gecos "" admin
usermod -aG sudo admin
echo "admin ALL=(ALL) NOPASSWD:ALL" > /etc/sudoers.d/90-admin
chmod 440 /etc/sudoers.d/90-admin
install -d -m 700 -o admin -g admin /home/admin/.ssh
echo "$ADMIN_KEY" > /home/admin/.ssh/authorized_keys
chown admin:admin /home/admin/.ssh/authorized_keys && chmod 600 /home/admin/.ssh/authorized_keys

id deploy >/dev/null 2>&1 || adduser --disabled-password --gecos "" deploy
usermod -aG docker deploy
install -d -m 700 -o deploy -g deploy /home/deploy/.ssh
echo "command=\"/opt/duka/deploy-entry.sh\",no-port-forwarding,no-agent-forwarding,no-X11-forwarding,no-pty $DEPLOY_KEY" > /home/deploy/.ssh/authorized_keys
chown deploy:deploy /home/deploy/.ssh/authorized_keys && chmod 600 /home/deploy/.ssh/authorized_keys

install -d -m 750 -o deploy -g deploy /opt/duka
install -d -m 755 /var/log/duka/caddy

# ---- SSH: keys only, no root, only our two people ----
cat > /etc/ssh/sshd_config.d/99-duka.conf <<'CONF'
PermitRootLogin no
PasswordAuthentication no
KbdInteractiveAuthentication no
PubkeyAuthentication yes
AllowUsers admin deploy
MaxAuthTries 3
LoginGraceTime 30
X11Forwarding no
CONF
sshd -t
systemctl reload ssh

# ---- firewall: only SSH, HTTP and HTTPS come in ----
ufw default deny incoming
ufw default allow outgoing
ufw limit 22/tcp
ufw allow 80/tcp
ufw allow 443/tcp
ufw --force enable

# ---- fail2ban: SSH (built in) and repeated failed sign-ins seen in Caddy's log ----
install -m 644 "$HERE/fail2ban/filter.d/duka-caddy.conf" /etc/fail2ban/filter.d/duka-caddy.conf
install -m 644 "$HERE/fail2ban/jail.d/duka.local" /etc/fail2ban/jail.d/duka.local
touch /var/log/duka/caddy/access.log
systemctl enable --now fail2ban
systemctl restart fail2ban

# ---- automatic security updates, with a reboot at 01:00 UTC (04:00 in Nairobi) when one is needed ----
cat > /etc/apt/apt.conf.d/52duka-unattended <<'CONF'
Unattended-Upgrade::Automatic-Reboot "true";
Unattended-Upgrade::Automatic-Reboot-Time "01:00";
CONF
dpkg-reconfigure -f noninteractive unattended-upgrades
timedatectl set-timezone UTC

# ---- a little swap, so a memory spike does not kill the database ----
if ! swapon --show | grep -q .; then
  fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
  echo "/swapfile none swap sw 0 0" >> /etc/fstab
fi

echo
echo "DONE. Do NOT close this root session yet."
echo "Open a SECOND terminal and check:   ssh admin@<this server>"
echo "Only when that works is it safe to log out of root."