#!/usr/bin/env bash
set -euo pipefail

export AUTH_IMAGE="auth-server:${GITHUB_SHA:?}"
remote=ssh://vultr-deploy
export GRAFANA_PASSWORD="${GRAFANA_PASSWORD:?Set GRAFANA_PASSWORD secret}"
compose=(docker --host "$remote" compose --project-name vultr-auth --file compose.yaml)

server_arch=$(ssh vultr-deploy uname -m)
if [[ "$server_arch" != "$(uname -m)" ]]; then
  echo "Runner and Vultr CPU architectures differ. Set VULTR_BUILD_RUNNER to a matching Linux runner." >&2
  exit 1
fi

docker image save "$AUTH_IMAGE" | gzip -1 | ssh vultr-deploy 'gzip -dc | docker image load'

ssh vultr-deploy 'mkdir -p /opt/auth-server/config'
scp -F ~/.ssh/config config/prometheus.yml vultr-deploy:/opt/auth-server/config/prometheus.yml
scp -F ~/.ssh/config config/promtail.yml vultr-deploy:/opt/auth-server/config/promtail.yml

ssh vultr-deploy "cat > /opt/auth-server/.env << 'EOF'
AUTH_IMAGE=auth-server:${GITHUB_SHA}
GRAFANA_PASSWORD=${GRAFANA_PASSWORD}
EOF"

current=$("${compose[@]}" ps --all --quiet app)
previous_image=
if [[ -n "$current" ]]; then
  previous_image=$(docker --host "$remote" inspect --format '{{.Image}}' "$current")
  docker --host "$remote" image tag "$previous_image" auth-server:rollback
fi

ready() {
  for ((attempt=0; attempt<30; attempt++)); do
    if ssh vultr-deploy 'curl -fsS --max-time 3 http://127.0.0.1:8080/token/public-key' 2>/dev/null |
      jq -e '.result_data.public_key | strings | length > 0' >/dev/null; then
      return 0
    fi
    sleep 3
  done
  return 1
}

"${compose[@]}" up -d prometheus grafana loki promtail

if "${compose[@]}" up -d app && ready; then
  echo "Deployed $GITHUB_SHA"
  exit 0
fi

echo "Deployment failed for $GITHUB_SHA." >&2
if [[ -n "$previous_image" ]]; then
  export AUTH_IMAGE=auth-server:rollback
  "${compose[@]}" up -d app
  ready
  echo "Restored the previous image."
else
  "${compose[@]}" rm --stop --force app
fi
exit 1
