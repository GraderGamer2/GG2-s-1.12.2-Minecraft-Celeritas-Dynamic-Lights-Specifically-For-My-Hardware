# R6 — default configuration (2026-12-08)

R5 CI and release passed (48019730507). Owner reported responsive lighting in initial gameplay using FAST and SIMPLE. This is not a measured benchmark or validation of all newly enabled paths.

Owner explicitly requested enabling the previously opt-in core optimizations by default. R6 enables spatialIndex, batchRebuilds, queryCache and regionalCache when their properties are absent. Regional cache is dependent on queryCache; no indexed path is used when spatialIndex is disabled. All properties accept explicit false overrides. Java25 vectorQueries and lockFreeMembership remain disabled by default. vectorPrune and adaptiveVector default to true only in effect when vectorQueries is enabled, retaining independent false overrides and the 128-candidate threshold. No mandatory Vector API module.

No change to FAST/SIMPLE/REALTIME user settings, timing intervals, radius, attenuation, dependencies, security checks or runtime services. The scalar live path remains available. Spatial snapshots sample at the existing 50ms interval, unlike continuously evaluated live queries; actual gameplay and thermal impact of these new defaults still need testing. Existing regression configurations are retained and adjusted to exercise defaults and explicit opt-outs. No local test result is claimed for this configuration revision; production CI pending. One consolidated build.

Rollback: add `-Dgg2.dynamiclights.spatialIndex=false -Dgg2.dynamiclights.batchRebuilds=false` for R5-style live scalar queries and individual rebuild requests, with optional `-Dgg2.dynamiclights.queryCache=false -Dgg2.dynamiclights.regionalCache=false` to explicitly disable cache settings. R5 release remains available.
