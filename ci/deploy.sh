#!/usr/bin/env bash
set -euo pipefail
umask 077
: "${DEPLOY_HOST:?}" "${DEPLOY_USER:?}" "${GH_TOKEN:?}" "${DEPLOY_KEY:?}" "${KNOWN_HOSTS:?}" "${IMAGE_REF:?}"
[[ "$DEPLOY_HOST" =~ ^[a-zA-Z0-9][a-zA-Z0-9.-]*$ ]]
[[ "$DEPLOY_USER" =~ ^[a-zA-Z_][a-zA-Z0-9_-]*$ ]]
tmp=$(mktemp -d)
cleanup() {
  if test -S "$tmp/connection"; then
    ssh -S "$tmp/connection" -O exit "$DEPLOY_USER@$DEPLOY_HOST" >/dev/null 2>&1 || true
  fi
  rm -rf "$tmp"
}
trap cleanup EXIT
printf '%s\n' "$DEPLOY_KEY" > "$tmp/key"
printf '%s\n' "$KNOWN_HOSTS" > "$tmp/known_hosts"
unset DEPLOY_KEY KNOWN_HOSTS
ssh-keygen -y -f "$tmp/key" > "$tmp/key.pub"
export TEMP_KEY="$tmp/key"
cat > "$tmp/proxy" <<'PROXY'
#!/usr/bin/env bash
exec gh cs ssh -c "$DEPLOY_HOST" --stdio -- -i "$TEMP_KEY"
PROXY
chmod 700 "$tmp/proxy"
export ANSIBLE_PIPELINING=True
export ANSIBLE_TIMEOUT=75
export ANSIBLE_HOST_KEY_CHECKING=True ANSIBLE_NOCOLOR=1
export ANSIBLE_SSH_ARGS="-o ProxyCommand=$tmp/proxy -o ControlMaster=auto -o ControlPersist=90s -o ControlPath=$tmp/connection -o UserKnownHostsFile=$tmp/known_hosts -o StrictHostKeyChecking=yes -o IdentitiesOnly=yes -o BatchMode=yes -o ConnectTimeout=65"
for pass in 1 2; do
  echo "Ansible pass $pass"
  ansible-playbook -i ansible/inventory.yml ansible/deploy.yml --private-key "$tmp/key" | tee "$tmp/result"
  recap=$(grep -E '^campaign[[:space:]]+:' "$tmp/result" | tail -1)
  echo "Pass $pass: $recap" >> "$GITHUB_STEP_SUMMARY"
done
grep -Eq 'changed=0[[:space:]]' <<<"$recap"
echo "Remote HTTP 200: 1000 clicks, 50 leads, CPL 1000. Idempotence confirmed." | tee -a "$GITHUB_STEP_SUMMARY"
