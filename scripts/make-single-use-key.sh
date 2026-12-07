#!/usr/bin/env bash
# Makes a signing key for one CI run or one local check (change 008): never the release key.
#
#   scripts/make-single-use-key.sh <dir>
#
# Writes <dir>/key.p12 and <dir>/key.env (KEYSTORE_FILE, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD) for the caller to
# source inside one step, so two keys never share variables. In GitHub Actions the password is masked in the log.
set -euo pipefail

dir="${1:?usage: make-single-use-key.sh <dir>}"
mkdir -p "$dir"
rm -f "$dir/key.p12"
PW="$(openssl rand -hex 24)"
export PW
if [[ -n "${GITHUB_ACTIONS:-}" ]]; then echo "::add-mask::$PW"; fi
# PKCS12 uses one password for the store and the key.
keytool -genkeypair -keystore "$dir/key.p12" -storetype PKCS12 -alias zapfast-ci -keyalg RSA -keysize 2048 \
  -validity 1 -dname "CN=ZapFast CI single-use" -storepass:env PW -keypass:env PW > /dev/null 2>&1
cat > "$dir/key.env" <<EOF
KEYSTORE_FILE=$dir/key.p12
KEYSTORE_PASSWORD=$PW
KEY_ALIAS=zapfast-ci
KEY_PASSWORD=$PW
EOF
echo "Single-use key: $dir/key.p12"
