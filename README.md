# GG2 Celeritas Dynamic Lights

Minecraft 1.12.2 Cleanroom; Ryzen 7 7735HS/Radeon 680M, Debian 13, Java25 runtime. Separate from core Celeritas. Upstream [Karnatour/CeleritasDynamicLights](https://github.com/Karnatour/CeleritasDynamicLights), MIT. Persistent guarded patch policy, original mod ID and release JAR name. See [roadmap](ROADMAP.md), [R1 status](docs/R1-STATUS.md), [agent instructions](AGENTS.md). Automated hourly upstream release check; successful candidates only published as prereleases. No hardware speedup claimed before physical validation.

# R1 implementation status

29 exact-context changes against v1.2.11 (4b61a0b40f300582dd0471e11bc75936a32bb931). All contexts checked against tagged source. JDK25 builds and runs a mandatory pure Java exact-reference/concurrency test; Java21 class output retained pending Cleanroom/Mixin/ASM Java25-class compatibility. CI pinned Celeritas R13 asset and SHA256; actual full compilation and game test pending.

Implemented: exception-safe membership locks, O(1) active count, direct removal, all matching removal, callbacks outside update lock, monotonic timing, one item luminance evaluation, primitive coordinate query, safe exact upper-bound pruning, disabled/empty path, lazy/reused entity tracking, eye height movement detection, tile position invalidation, optional immutable section light index and optional per-update dirty section deduplication. The spatial snapshot is opt-in because live sampling cadence differs; invalidates on membership changes, captures at 50ms update gate; flat fallback for small/large/out-of-range sets. Batch is opt-in and uses same renderer/world. Original mode delays and attenuation preserved. No cache of arbitrary item properties. No new dependency.

Not completed: physical validation, actual whole-game performance, exhaustive lifecycle/mixin tests, explicit AVX2 kernel, auto-tuning, GPU specialization, due-source scheduling and generation cache. Predicate callbacks still under write lock; third-party callback reentrancy/exception semantics need additional audit. No claim of zero allocations in all paths. Snapshot capture reads source coordinates under read lock on render thread; old samples may be observed during races. CI may expose dependency/remap issues. Upstream failure suppression limited to retained attempt artifacts/recent 100 completed runs; manual push/dispatch allowed. No changes to core Celeritas, DH or JRE.

Optional JVM flags (test independently): -Dgg2.dynamiclights.spatialIndex=true and -Dgg2.dynamiclights.batchRebuilds=true. Both disabled by default.
