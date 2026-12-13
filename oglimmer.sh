#!/usr/bin/env bash
# Build, push and roll out Code Your Restaurant to https://www.codeyourrestaurant.com/ (Helm chart: helm/cyc).
#   ./oglimmer.sh build                      build both arm64 images (with the private rules), push, restart the pods
#   ./oglimmer.sh helm                       apply the sealed config, then helm upgrade --install the chart
#   ./oglimmer.sh seal <cyc.properties> <img.png>   re-make helm/sealed-config.yaml (settings file, impressum image)
set -euo pipefail
cd "$(dirname "$0")"

REGISTRY="registry.oglimmer.com"
RELEASE="cyc"
NAMESPACE="${NAMESPACE:-default}"
SECRET="cyc-config"
# The private game rules (*RuleImpl.java) replace the open Groovy rules in production.
RULES_REPO="${RULES_REPO:-git@ssh.bitbucket.org:oglimmer/cyc-rules-private.git}"
# Own docker-container builder, not Kiri's kiri-build: its docker.io mirror can give amd64 base
# images, and the cluster is all arm64 Raspberry Pis.
BUILDER="cyc-builder"

ctx() { kubectl config current-context; }

case "${1:-}" in
  build)
    rules="$(mktemp -d)"
    trap 'rm -rf "$rules"' EXIT
    GIT_SSH_COMMAND="ssh -o StrictHostKeyChecking=accept-new" git clone -q --depth 1 "$RULES_REPO" "$rules"
    rm -rf "$rules/.git"
    docker buildx inspect "$BUILDER" >/dev/null 2>&1 || docker buildx create --name "$BUILDER" --driver docker-container
    for target in engine web; do
      docker buildx build --pull --builder "$BUILDER" --platform linux/arm64 --target "$target" \
        --build-context rules-private="$rules" \
        -t "$REGISTRY/cyc-$target:latest" -t "$REGISTRY/cyc-$target:$(git rev-parse --short HEAD)" --push .
    done
    # Check the web Deployment: the old pre-Helm setup also has a "cyc-engine", which must not get the new image.
    if kubectl get deployment "$RELEASE-web" -n "$NAMESPACE" >/dev/null 2>&1; then
      echo "Restarting $RELEASE-engine and $RELEASE-web in $(ctx)/$NAMESPACE"
      kubectl rollout restart "deployment/$RELEASE-engine" "deployment/$RELEASE-web" -n "$NAMESPACE"
      kubectl rollout status "deployment/$RELEASE-engine" -n "$NAMESPACE" --timeout=300s
      kubectl rollout status "deployment/$RELEASE-web" -n "$NAMESPACE" --timeout=300s
    else
      echo "No deployment yet: run ./oglimmer.sh helm"
    fi
    ;;
  helm)
    echo "kubectl apply helm/sealed-config.yaml + helm upgrade --install $RELEASE in $(ctx)/$NAMESPACE"
    kubectl apply -n "$NAMESPACE" -f helm/sealed-config.yaml
    helm upgrade --install "$RELEASE" helm/cyc -n "$NAMESPACE" --wait --timeout 5m
    echo "Done: https://www.codeyourrestaurant.com/"
    ;;
  seal)
    [ $# -eq 3 ] || { echo "usage: $0 seal <cyc.properties> <img.png>"; exit 1; }
    kubectl create secret generic "$SECRET" -n "$NAMESPACE" \
      --from-file=cyc.properties="$2" --from-file=img.png="$3" --dry-run=client -o yaml |
      kubeseal -n "$NAMESPACE" --format yaml > helm/sealed-config.yaml
    echo "Wrote helm/sealed-config.yaml. Roll it out: ./oglimmer.sh helm"
    ;;
  *) sed -n '2,5p' "$0"; exit 1 ;;
esac
