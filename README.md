# New City — XCity web port

Development build / alpha, **not** an official or parity-certified release.
Upstream: [XCity](https://github.com/nikvn2105/XCity), read-only, pinned to 2f49ab9abbca53d950a22a1687f93f821e09d062.
The browser runs the original Unity-free C# simulation using .NET WebAssembly; graphics and controls are a separate WebGL implementation, not Unity or an APK emulator. No Unity license is required.

## Build
Linux: .NET 8 SDK, wasm-tools workload, Node 22, Python 3 and Git.
```sh
dotnet workload install wasm-tools
bash scripts/build.sh
python3 -m http.server 8080 --directory dist
```
Open http://localhost:8080. CI runs upstream simulation tests and a Chromium smoke test, then uploads a static site artifact. No automatic public deployment.
The upstream checkout is generated locally, not vendored. The original repository lacks a root license at the pinned revision; verify distribution rights and authorization before publishing a derived build or calling it official.

## Scope
Original simulation: same source list as upstream tests. New browser bridge exposes map, build, undo, tick, budget, taxes, loan and snapshot import/export. WebGL graphics are provisional; detailed procedural models, Unity shaders, traffic/citizen visuals, menus and full tools need porting. See docs/PORT.md.
