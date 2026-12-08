# Changelog

- R6 (candidate): enable spatial index, batching, query and regional caches by default; explicit opt-outs; SIMD and lock-free membership remain optional; SIMD pruning/adaptive defaults on when enabled.
- R5 (CI passed): copy-on-first-write index buckets, exact early distance rejection, unchanged section coverage fast path, shared helper cleanup, atomic item resource map.
- R4 (CI passed): membership-aware incremental indexing, packed cache coordinates, adaptive SIMD and contiguous loads.
- R3 (CI passed): regional cache, sample sharing, lifecycle fixes, smaller logo, routine startup log removal.
- R2 (CI passed): primitive index, generation cache, fixed section tracking, vector pruning and offline benchmark.
- R1 (CI passed): initial spatial index, batched rebuilds, concurrency fixes and isolated Java25 SIMD.

Detailed historical reports:
- [R1](docs/R1-STATUS.md)
- [R2](docs/R2-STATUS.md)
- [R3](docs/R3-STATUS.md)
- [R4](docs/R4-STATUS.md)
- [R5](docs/R5-STATUS.md)
- [R6](docs/R6-STATUS.md)
