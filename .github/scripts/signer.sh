#!/usr/bin/env bash
# Signe un APK avec la nouvelle clé TVO, rangée dans les secrets GitHub (TVO_CLE_B64 et TVO_CLE_MDP).
# L'ancienne clé signe toujours pour Android 7 et 8 ; à partir d'Android 9, c'est la nouvelle qui compte.
# La « lignée » (tvo-lignee.bin, publique) prouve qu'elle remplace l'ancienne : la mise à jour s'installe sans désinstaller.
# Sans les secrets, l'APK garde la signature actuelle.
set -euo pipefail
if [ -z "${TVO_CLE_B64:-}" ] || [ -z "${TVO_CLE_MDP:-}" ]; then
  echo "::warning::Secrets TVO_CLE_B64 et TVO_CLE_MDP absents : l'APK garde l'ancienne signature."; exit 0
fi
cd "$(dirname "$0")/../.."
outils=$(ls -d "$ANDROID_HOME"/build-tools/3[4-9]* | sort -V | tail -1)
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT; umask 077
printf %s "$TVO_CLE_B64" | tr -d '[:space:]' | base64 -d > "$tmp/cle.p12"
ancien() { sed -nE "s/.*$1 *= *\"([^\"]+)\".*/\1/p" app/build.gradle.kts | head -1; }
ANCIEN_MDP=$(ancien storePassword) ANCIEN_CLE_MDP=$(ancien keyPassword); export ANCIEN_MDP ANCIEN_CLE_MDP
echo "::add-mask::$ANCIEN_MDP"; echo "::add-mask::$ANCIEN_CLE_MDP"
for apk in "$@"; do
  "$outils/apksigner" sign --ks app/tvo-release.jks --ks-key-alias tvo --ks-pass env:ANCIEN_MDP --key-pass env:ANCIEN_CLE_MDP \
    --next-signer --ks "$tmp/cle.p12" --ks-type PKCS12 --ks-key-alias tvo2026 --ks-pass env:TVO_CLE_MDP --key-pass env:TVO_CLE_MDP \
    --lineage "${TVO_LIGNEE:-.github/tvo-lignee.bin}" --rotation-min-sdk-version 28 --out "$tmp/signe.apk" "$apk"
  attendue=$(keytool -exportcert -keystore "$tmp/cle.p12" -storetype PKCS12 -alias tvo2026 -storepass:env TVO_CLE_MDP | sha256sum | cut -d' ' -f1)
  "$outils/apksigner" verify --print-certs --min-sdk-version 28 "$tmp/signe.apk" | grep -qi "$attendue" || { echo "::error::$apk n'est pas signé avec la nouvelle clé"; exit 1; }
  "$outils/apksigner" verify "$tmp/signe.apk"
  cp "$tmp/signe.apk" "$apk"; echo "Signé avec la nouvelle clé : $apk"
done
