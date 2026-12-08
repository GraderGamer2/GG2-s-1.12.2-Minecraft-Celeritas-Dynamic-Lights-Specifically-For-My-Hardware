# GG2 Celeritas Dynamic Lights

Optimized Minecraft 1.12.2 Cleanroom Dynamic Lights for Ryzen 7 7735HS / Radeon 680M, Debian 13 Wayland and Java 25. Independent from the core Celeritas fork. Upstream [Karnatour/CeleritasDynamicLights](https://github.com/Karnatour/CeleritasDynamicLights), MIT. Original mod ID and production JAR name retained.

## Installation

Download the latest successful revision from [Releases](../../releases), replace the original Dynamic Lights JAR, and do not install both. R5 passed CI and the owner reported responsive initial gameplay. R6 enables the core optimizations by default; R6 CI and gameplay validation are pending. Ordinary classes target Java21; the optional vector kernel is compiled with Java25. No extra JVM arguments are required for the core optimizations.

## Defaults and optional overrides

| Argument (property suffix after `-Dgg2.dynamiclights.`) | Default | Purpose |
|---|---|---|
| `spatialIndex` | true | Immutable spatial index |
| `batchRebuilds` | true | Dirty section coalescing |
| `queryCache` | true | Bounded sample cache, requires spatial index |
| `regionalCache` | true | Regional reuse, requires spatial index and query cache |
| `lockFreeMembership` | false | Optional live membership array |
| `vectorQueries` | false | Java25 SIMD, requires spatial index and `--add-modules=jdk.incubator.vector` |
| `vectorPrune` | true | Group pruning when SIMD enabled |
| `vectorMinCandidates` | 128 | SIMD threshold, 32–4096 |
| `adaptiveVector` | true | Locality heuristic when SIMD enabled |

No extra arguments needed. To restore the R5 live scalar path and individual rebuild requests, use `-Dgg2.dynamiclights.spatialIndex=false -Dgg2.dynamiclights.batchRebuilds=false`. Every boolean setting can be overridden with `=false`. FAST/SIMPLE and other game settings are unchanged. Snapshot queries use the existing 50ms sampling interval, not continuous live evaluation.

Test optional paths independently; no automatic settings changes. Offline synthetic benchmark: `JAVA_HOME=/path/to/jdk25 bash scripts/benchmark.sh /path/to/optimized.jar`. Actual target hardware performance is unmeasured.

## Development

Persistent exact-context upstream patch policy; hourly upstream release tracking; one consolidated build; no stock fallback on drift. No runtime telemetry, security scanners, persistent profiling or new dependencies. See [roadmap](ROADMAP.md), [agent instructions](AGENTS.md), [changelog](CHANGELOG.md), and revision reports:

- [R1](docs/R1-STATUS.md)
- [R2](docs/R2-STATUS.md)
- [R3](docs/R3-STATUS.md)
- [R4](docs/R4-STATUS.md)
- [R5](docs/R5-STATUS.md)
- [R6](docs/R6-STATUS.md)
