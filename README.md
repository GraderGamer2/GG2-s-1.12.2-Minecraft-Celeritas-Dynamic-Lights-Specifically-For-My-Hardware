# GG2 Celeritas Dynamic Lights

Optimized Minecraft 1.12.2 Cleanroom Dynamic Lights for Ryzen 7 7735HS / Radeon 680M, Debian 13 Wayland and Java 25. Independent from the core Celeritas fork. Upstream [Karnatour/CeleritasDynamicLights](https://github.com/Karnatour/CeleritasDynamicLights), MIT. Original mod ID and production JAR name retained.

## Installation

Download the latest successful revision from [Releases](../../releases), replace the original Dynamic Lights JAR, and do not install both. R4 is verified by CI; R5 is pending. Physical gameplay validation is still required. Ordinary classes target Java21; the optional vector kernel is compiled with Java25. Existing scalar defaults are unchanged.

## Optional JVM arguments

| Argument | Purpose |
|---|---|
| `-Dgg2.dynamiclights.spatialIndex=true` | Immutable spatial index |
| `-Dgg2.dynamiclights.batchRebuilds=true` | Dirty section coalescing |
| `-Dgg2.dynamiclights.queryCache=true` | Bounded sample cache, requires spatial index |
| `-Dgg2.dynamiclights.regionalCache=true` | Regional cache reuse, requires spatial index and query cache |
| `-Dgg2.dynamiclights.lockFreeMembership=true` | Optional live membership array |
| `--add-modules=jdk.incubator.vector -Dgg2.dynamiclights.vectorQueries=true` | Java25 SIMD, requires spatial index and Vector API module |
| `-Dgg2.dynamiclights.vectorPrune=true` | Optional group pruning |
| `-Dgg2.dynamiclights.vectorMinCandidates=128` | SIMD threshold, 32–4096 |
| `-Dgg2.dynamiclights.adaptiveVector=true` | Optional locality heuristic |

Test optional paths independently; no automatic settings changes. Offline synthetic benchmark: `JAVA_HOME=/path/to/jdk25 bash scripts/benchmark.sh /path/to/optimized.jar`. Actual target hardware performance is unmeasured.

## Development

Persistent exact-context upstream patch policy; hourly upstream release tracking; one consolidated build; no stock fallback on drift. No runtime telemetry, security scanners, persistent profiling or new dependencies. See [roadmap](ROADMAP.md), [agent instructions](AGENTS.md), [changelog](CHANGELOG.md), and revision reports:

- [R1](docs/R1-STATUS.md)
- [R2](docs/R2-STATUS.md)
- [R3](docs/R3-STATUS.md)
- [R4](docs/R4-STATUS.md)
- [R5](docs/R5-STATUS.md)
