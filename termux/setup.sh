#!/data/data/com.termux/files/usr/bin/bash
# One-time Termux setup for PocketAgent. Read it before you run it (it is short).
# It installs only Termux packages and flips ONE setting. It does not download
# or run anything from outside the Termux package repo.
set -e

echo "[1/3] Installing ttyd, tmux, git, curl, nodejs from the Termux repo..."
pkg update -y
pkg install -y ttyd tmux git curl nodejs

echo "[2/3] Allowing the PocketAgent app to start commands in Termux..."
mkdir -p "$HOME/.termux"
PROPS="$HOME/.termux/termux.properties"
touch "$PROPS"
if grep -q '^[#[:space:]]*allow-external-apps' "$PROPS"; then
  sed -i 's/^[#[:space:]]*allow-external-apps.*/allow-external-apps = true/' "$PROPS"
else
  echo "allow-external-apps = true" >> "$PROPS"
fi
termux-reload-settings 2>/dev/null || true

echo "[3/3] Checking that this ttyd build has the flags the app uses..."
if ttyd --help 2>&1 | grep -qi 'writable' \
   && ttyd --help 2>&1 | grep -qi 'interface' \
   && ttyd --help 2>&1 | grep -qi 'credential'; then
  echo "ttyd flags OK."
else
  echo "WARNING: ttyd --help did not list writable/interface/credential."
  echo "         The app may not start the server. Run: ttyd --help"
fi

cat <<'EOF'

Done. Next:
  1. Open PocketAgent, allow the Termux permission when asked.
  2. Install your agents INSIDE the terminal (see README).
  3. Run `termux-wake-lock` once per boot so Android does not kill long jobs.

SECURITY: allow-external-apps means any app that holds the Termux RUN_COMMAND
permission can run commands as you. Grant that permission to PocketAgent only.
EOF
