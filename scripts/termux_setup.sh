#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

echo "==> 1. Enabling Termux external app commands for PocketAgent..."
mkdir -p "$HOME/.termux"
if ! grep -q "^allow-external-apps=true" "$HOME/.termux/termux.properties" 2>/dev/null; then
  echo "allow-external-apps=true" >> "$HOME/.termux/termux.properties"
fi
termux-reload-settings || true

echo "==> 2. Installing base Termux packages (git, nodejs-lts, curl)..."
pkg update -y
pkg install -y git nodejs-lts curl

echo ""
echo "==> Done! Next steps inside Termux:"
echo "  - For OpenCode: install your preferred official/native Termux OpenCode build, then run:"
echo "      opencode serve --port 4096"
echo "  - For Antigravity CLI: install Google's official agy CLI, then run:"
echo "      agy --hub --port 1235"
echo "  - Or use the built-in 'Antigravity Web' tab inside PocketAgent for official Remote Agents."
