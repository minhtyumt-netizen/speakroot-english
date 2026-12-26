#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${TEA_KEY:?Use an absolute path to the private keystore}"
: "${TEA_PASS:?Use an absolute path to the password file}"
bt="${BUILD_TOOLS:-$ANDROID_HOME/build-tools/35.0.0}"
platform="${PLATFORM_JAR:-$ANDROID_HOME/platforms/android-35/android.jar}"
mkdir -p build
out="$(mktemp -d "$PWD/build/work.XXXXXX")"
trap 'rm -rf "$out"' EXIT
mkdir -p "$out"/{assets/web,gen,classes,dex}
cp "${TEA_CHANNEL:-../tea-release.json}" "$out/assets/tea-release.json"
python3 - "$out/assets/web" <<'PY'
import json, pathlib, sys, hashlib
root = pathlib.Path(sys.argv[1])
release=json.loads(json.loads((root.parent/'tea-release.json').read_text())['payload'])
for key, digest in release['files'].items():
    data=(pathlib.Path('..')/key).read_bytes()
    if hashlib.sha256(data).hexdigest()!=digest: sys.exit('Release out of date: '+key)
    (root/key).parent.mkdir(exist_ok=True,parents=True)
    (root/key).write_bytes(data)
PY
"$bt/aapt2" compile --dir res -o "$out/res.zip"
"$bt/aapt2" link -I "$platform" --manifest AndroidManifest.xml --java "$out/gen" -A "$out/assets" -0 mp3 -0 webp -o "$out/base.apk" "$out/res.zip"
sources=(src/*.java "$out/gen/online/mintea/teaenglish/R.java")
if [[ -n "${ECJ:-}" ]]; then
    java -jar "$ECJ" -proc:none -1.8 -bootclasspath "$platform:$bt/core-lambda-stubs.jar" -encoding UTF-8 -d "$out/classes" "${sources[@]}"
else
    javac -source 8 -target 8 -bootclasspath "$platform:$bt/core-lambda-stubs.jar" -encoding UTF-8 -d "$out/classes" "${sources[@]}"
fi
"$bt/d8" --release --min-api 31 --lib "$platform" --output "$out/dex" "$out"/classes/online/mintea/teaenglish/*.class
zip -q -j "$out/base.apk" "$out/dex/classes.dex"
"$bt/zipalign" -f -p 4 "$out/base.apk" "$out/aligned.apk"
"$bt/apksigner" sign --ks "$TEA_KEY" --ks-key-alias teaenglish --ks-pass "file:$TEA_PASS" --v4-signing-enabled false --out build/TeaEnglish.apk "$out/aligned.apk"
"$bt/apksigner" verify --verbose --print-certs build/TeaEnglish.apk
"$bt/zipalign" -c -p 4 build/TeaEnglish.apk
