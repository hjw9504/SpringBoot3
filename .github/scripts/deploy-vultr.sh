#!/usr/bin/env bash
set -euo pipefail

export AUTH_IMAGE="ghcr.io/${GHCR_OWNER:?}/auth-server:${GITHUB_SHA:?}"
export GRAFANA_PASSWORD="${GRAFANA_PASSWORD:?Set GRAFANA_PASSWORD secret}"
remote=ssh://vultr-deploy
compose=(docker --host "$remote" compose --project-name vultr-auth --file compose.yaml)

# 서버에서 GHCR 로그인
ssh vultr-deploy "echo '${GHCR_TOKEN}' | docker login ghcr.io -u ${GHCR_ACTOR} --password-stdin"

ssh vultr-deploy 'mkdir -p /opt/auth-server/config'
scp -F ~/.ssh/config config/prometheus.yml vultr-deploy:/opt/auth-server/config/prometheus.yml
scp -F ~/.ssh/config config/promtail.yml vultr-deploy:/opt/auth-server/config/promtail.yml
scp -F ~/.ssh/config config/loki.yml vultr-deploy:/opt/auth-server/config/loki.yml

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

monitoring_changed=$(git diff --name-only HEAD~1 HEAD -- config/prometheus.yml config/promtail.yml config/loki.yml compose.yaml 2>/dev/null || echo "changed")

if [[ -n "$monitoring_changed" ]]; then
  echo "모니터링 설정 변경 감지 → 재시작"
  "${compose[@]}" up -d --force-recreate prometheus grafana loki promtail
else
  echo "모니터링 설정 변경 없음 → 유지"
  "${compose[@]}" up -d prometheus grafana loki promtail
fi

if "${compose[@]}" up -d app && ready; then
  echo "Deployed $GITHUB_SHA"
  exit 0
fi

echo "Deployment failed for $GITHUB_SHA." >&2
if [[ -n "$previous_image" ]]; then
  export AUTH_IMAGE="$previous_image"
  "${compose[@]}" up -d --pull never app
  ready
  echo "Restored the previous image."
else
  "${compose[@]}" rm --stop --force app
fi
exit 1
