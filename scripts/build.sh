#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
pin=2f49ab9abbca53d950a22a1687f93f821e09d062
if [[ ! -d upstream/.git ]]; then
  git init upstream
  git -C upstream remote add origin https://github.com/nikvn2105/XCity.git
fi
git -C upstream fetch --depth 1 origin "$pin"
git -C upstream checkout --detach "$pin"
test "$(git -C upstream rev-parse HEAD)" = "$pin"
python3 scripts/sync-core.py
dotnet test upstream/Tests/XCity.Simulation.Tests/XCity.Simulation.Tests.csproj -c Release
dotnet publish web/NewCity.csproj -c Release
bundle="$(find web/bin/Release -name dotnet.js -path '*/_framework/*' -print | head -n1)"
test -n "$bundle"
rm -rf dist
mkdir -p dist/vendor
cp -a "$(dirname "$(dirname "$bundle")")/." dist/
cp web/index.html web/main.js web/style.css dist/
npm install --no-save --ignore-scripts three@0.170.0
cp node_modules/three/build/three.module.js dist/vendor/
cp node_modules/three/examples/jsm/controls/OrbitControls.js dist/vendor/
cp node_modules/three/LICENSE dist/vendor/THREE-LICENSE.txt
test -f dist/_framework/dotnet.js
