# Port inventory and acceptance gates

Pinned source tree: 253 entries, 70 scripts under Assets/Scripts, 28 test C# files, 6 shaders; Unity 2022.3.47f1. Tree inventory is not equivalent to line-by-line audit. The source test project explicitly includes the Unity-independent C# simulation. Use that list without substituting fabricated simulation. The original runtime constructs scenes and geometry in code.

| Subsystem | Current port scope | Release gate |
|---|---|---|
| CitySimulation partials, map, road graph, save | Original source compiled by WASM pipeline | Original test suite passes, compare seeded tick and snapshot traces |
| Building catalog, budgets, roads, land tools | Bridge and initial web controls | Verify every action on browser and compare save snapshots |
| BuildingMeshFactory, IndustrialMeshFactory, TreeMeshFactory, MeshBuilder | Provisional WebGL primitives only | Port all procedural meshes/materials; image comparison |
| CityChunkRenderer, water, curved roads, terrain | Local terrain geometry and straight road tiles | Full chunk LOD, coast, rivers, segments, bridges, road markings |
| Vehicle/Citizen/Watercraft/Helicopter/Emergency/Construction | Not ported visually | Real entities and motion, not decorative fake agents |
| Sky/Water/VertexColor/Overlay/Glow/World shaders, day/night, postprocessing | Not ported | Reproduce lighting, water, shadows, effects |
| Bootstrap UI, map picker, tutorial, save slots, overlays, audio | Initial browser UI and local storage | Complete parity including touch and accessibility |
| Distribution | No verified public release | Confirm rights from original author; run browser, physical mobile and APK comparisons |

Never claim an official release or 1:1 visual/functional parity based only on compilation. CI artifact is an alpha, not proof of mobile performance.
