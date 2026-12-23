#!/usr/bin/env bash
# Run on an Ubuntu server, from the project folder:  bash deploy.sh your-name.duckdns.org
# Run it again without a domain after "git pull" to publish a new version.
set -euo pipefail
cd "$(dirname "$0")"

if [ ! -f .env ]; then
  DOMAIN="${1:?Usage: bash deploy.sh your-name.duckdns.org}"
  if [[ ! "$DOMAIN" =~ ^[A-Za-z0-9.-]+$ ]]; then
    echo "Give the name only, without https:// or a slash." >&2
    exit 1
  fi
  umask 077
  cat > .env <<ENV
DOMAIN=$DOMAIN
DB_PASSWORD=$(openssl rand -hex 24)
HTTP_PORT=127.0.0.1:8080
COOKIE_SECURE=true
ENV
elif [ -n "${1:-}" ]; then
  sed -i "s/^DOMAIN=.*/DOMAIN=$1/" .env
fi

if ! sudo docker compose version >/dev/null 2>&1; then
  sudo apt-get update
  sudo apt-get install -y docker.io docker-compose-v2
  sudo systemctl enable --now docker
fi

# Extra memory for the build on a small server
if [ ! -f /swapfile ]; then
  sudo fallocate -l 2G /swapfile
  sudo chmod 600 /swapfile
  sudo mkswap /swapfile
  sudo swapon /swapfile
  echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab >/dev/null
fi

sudo docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --build
echo
echo "Started. Give it a minute, then open https://$(grep '^DOMAIN=' .env | cut -d= -f2)"
