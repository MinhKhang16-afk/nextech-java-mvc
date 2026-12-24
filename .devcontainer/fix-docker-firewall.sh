#!/usr/bin/env bash
# Re-apply the scoped NexTech Docker egress rules whenever the Codespace starts.
# This modifies only the NexTech Compose bridge subnet, not the whole host firewall.
set -Eeuo pipefail

log() { printf '[nextech-firewall] %s\n' "$*"; }

NETWORK_NAME="${DOCKER_FIREWALL_NETWORK:-nextech-java-mvc_appnet}"
DOCKER_WAIT_SECONDS="${DOCKER_FIREWALL_WAIT_SECONDS:-60}"

if ! command -v docker >/dev/null 2>&1; then
  log "Docker CLI is not available yet; skip this startup."
  exit 0
fi
if ! command -v iptables-legacy >/dev/null 2>&1; then
  log "iptables-legacy is unavailable; no rules were changed."
  exit 0
fi
if ! sudo -n true >/dev/null 2>&1; then
  log "Passwordless sudo is unavailable; cannot configure iptables automatically."
  exit 0
fi

# Wait for the Codespaces Docker daemon.
elapsed=0
until docker info >/dev/null 2>&1; do
  if (( elapsed >= DOCKER_WAIT_SECONDS )); then
    log "Docker daemon did not become ready within ${DOCKER_WAIT_SECONDS}s; skip."
    exit 0
  fi
  sleep 2
  elapsed=$((elapsed + 2))
done

# Prefer the exact network previously observed. If Compose generated another
# project prefix, find the network labelled as this Compose project's appnet.
NETWORK_ID=""
elapsed=0
while (( elapsed <= DOCKER_WAIT_SECONDS )); do
  NETWORK_ID="$(docker network inspect "$NETWORK_NAME" --format '{{.Id}}' 2>/dev/null || true)"
  if [[ -n "$NETWORK_ID" ]]; then
    break
  fi

  CANDIDATE_ID="$(docker network ls -q --filter 'label=com.docker.compose.network=appnet' | head -n 1 || true)"
  if [[ -n "$CANDIDATE_ID" ]]; then
    NETWORK_ID="$CANDIDATE_ID"
    NETWORK_NAME="$(docker network inspect "$NETWORK_ID" --format '{{.Name}}')"
    break
  fi

  sleep 2
  elapsed=$((elapsed + 2))
done

if [[ -z "$NETWORK_ID" ]]; then
  log "Docker network appnet is not present. Start the Compose stack, then run this script once."
  exit 0
fi

SUBNET="$(docker network inspect "$NETWORK_ID" --format '{{(index .IPAM.Config 0).Subnet}}' 2>/dev/null || true)"
BRIDGE="$(docker network inspect "$NETWORK_ID" --format '{{index .Options "com.docker.network.bridge.name"}}' 2>/dev/null || true)"
if [[ -z "$BRIDGE" || "$BRIDGE" == "<no value>" ]]; then
  BRIDGE="br-${NETWORK_ID:0:12}"
fi

WAN_IF="$(ip -4 route get 8.8.8.8 2>/dev/null | awk '{for (i=1;i<=NF;i++) if ($i=="dev") {print $(i+1); exit}}' || true)"

if [[ -z "$SUBNET" || -z "$BRIDGE" || -z "$WAN_IF" ]]; then
  log "Could not determine subnet, bridge or Internet interface; no rules were changed."
  exit 0
fi

# Keep one baseline backup before the first change. Reopening Codespaces will
# not create repeated backups or duplicate rules.
BACKUP="$HOME/nextech-iptables-legacy-before-auto.rules"
if [[ ! -f "$BACKUP" ]]; then
  sudo iptables-legacy-save > "$BACKUP"
  chmod 600 "$BACKUP"
fi

# Docker normally creates this chain. These checks also cover a daemon restart
# where the chain has not yet been attached.
if ! sudo iptables-legacy -w 5 -S DOCKER-USER >/dev/null 2>&1; then
  sudo iptables-legacy -w 5 -N DOCKER-USER
fi
sudo iptables-legacy -w 5 -C FORWARD -j DOCKER-USER 2>/dev/null || \
  sudo iptables-legacy -w 5 -I FORWARD 1 -j DOCKER-USER

# Permit only outbound traffic from this Compose bridge and its return traffic.
sudo iptables-legacy -w 5 -C DOCKER-USER \
  -i "$BRIDGE" -o "$WAN_IF" -s "$SUBNET" \
  -m conntrack --ctstate NEW,ESTABLISHED,RELATED -j ACCEPT 2>/dev/null || \
  sudo iptables-legacy -w 5 -I DOCKER-USER 1 \
  -i "$BRIDGE" -o "$WAN_IF" -s "$SUBNET" \
  -m conntrack --ctstate NEW,ESTABLISHED,RELATED -j ACCEPT

sudo iptables-legacy -w 5 -C DOCKER-USER \
  -i "$WAN_IF" -o "$BRIDGE" -d "$SUBNET" \
  -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT 2>/dev/null || \
  sudo iptables-legacy -w 5 -I DOCKER-USER 2 \
  -i "$WAN_IF" -o "$BRIDGE" -d "$SUBNET" \
  -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT

# NAT only the NexTech Compose subnet when it exits through the detected WAN.
sudo iptables-legacy -w 5 -t nat -C POSTROUTING \
  -s "$SUBNET" -o "$WAN_IF" -j MASQUERADE 2>/dev/null || \
  sudo iptables-legacy -w 5 -t nat -I POSTROUTING 1 \
  -s "$SUBNET" -o "$WAN_IF" -j MASQUERADE

log "Rules are ready: network=$NETWORK_NAME bridge=$BRIDGE subnet=$SUBNET wan=$WAN_IF"
log "DOCKER-USER rules:"
sudo iptables-legacy -L DOCKER-USER -n -v
