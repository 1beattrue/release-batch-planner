#!/usr/bin/env bash
set -euo pipefail
umask 077
required=(DEPLOY_HOST DEPLOY_USER DEPLOY_SSH_KEY DEPLOY_KNOWN_HOSTS APP_IMAGE RUNNER_TEMP)
for name in "${required[@]}"; do
  test -n "${!name:-}" || { echo "Missing required deployment setting: $name"; exit 1; }
done
private_dir=$(mktemp -d "$RUNNER_TEMP/planner-ssh.XXXXXX")
trap 'rm -rf "$private_dir"' EXIT
printf '%s
' "$DEPLOY_SSH_KEY" > "$private_dir/key"
printf '%s
' "$DEPLOY_KNOWN_HOSTS" > "$private_dir/known_hosts"
export DEPLOY_KEY_FILE="$private_dir/key"
export DEPLOY_SSH_ARGS="-o BatchMode=yes -o StrictHostKeyChecking=yes -o UserKnownHostsFile=$private_dir/known_hosts"
export ANSIBLE_HOST_KEY_CHECKING=True
export ANSIBLE_NOCOLOR=1
export ANSIBLE_DISPLAY_ARGS_TO_STDOUT=False
export ANSIBLE_COLLECTIONS_PATH="$private_dir/collections"
python3 -m venv "$private_dir/venv"
"$private_dir/venv/bin/pip" --disable-pip-version-check install -q -r automation/requirements-deploy.txt
"$private_dir/venv/bin/ansible-galaxy" collection install -r ansible/requirements.yml > "$private_dir/galaxy.log"
mkdir -p target/deploy
"$private_dir/venv/bin/ansible-playbook" -i ansible/inventory.yml ansible/deploy.yml | tee target/deploy/first-run.txt
"$private_dir/venv/bin/ansible-playbook" -i ansible/inventory.yml ansible/deploy.yml | tee target/deploy/second-run.txt
python3 - <<'PY'
import pathlib,re
text=pathlib.Path('target/deploy/second-run.txt').read_text()
recaps=re.findall(r'release_host\s+:\s+ok=(\d+)\s+changed=(\d+)\s+unreachable=(\d+)\s+failed=(\d+)',text)
assert len(recaps)==1 and int(recaps[0][0])>=4 and recaps[0][1:]==('0','0','0'), 'Ansible idempotency verification failed'
print('Second Ansible run verified: changed=0, unreachable=0, failed=0')
PY
python3 scripts/e2e.py --base-url "http://$DEPLOY_HOST:${APP_PORT:-8082}" --report target/deploy/e2e-results.xml
printf '%s
' "$APP_IMAGE" > target/deploy/image.txt
