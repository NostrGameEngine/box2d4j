# Performance and allocation

## Method

- JMH 1.37 is the primary repeatable harness. Each case runs in an isolated
  Java 11 fork; `gc.alloc.rate.norm` reports bytes allocated per benchmark
  operation after JIT warmup.
- The JMH matrix covers all 16 upstream Benchmark scenes plus an empty world,
  Large World, all public primitive collision entry points, dynamic-tree
  query/ray/shape/rebuild paths, debug-draw capture, and the viewer scheduler
  with 1/2/4/8 workers.
- Select the JMH `jfr` profiler to inspect CPU and allocation call sites.
  Scene setup runs outside the benchmark method.
- The Bridge GC check runs 1,200 steps with G1, `-Xms256m`, and
  `-Xmx256m`.
- `profileAllocations` uses `com.sun.management.ThreadMXBean` to measure
  allocations on the simulation thread after a fixed warmup.

## December 2026 baseline

The December 10, 2026 run at `756d058` completed all 41 JMH configurations
on an Apple M2 (ARM64, macOS 27.2.1, 8 GiB RAM) with Eclipse Temurin 11.0.28+6.
JMH used one fork per configuration, three one-second warmup iterations,
and five one-second measurement iterations with the `gc` profiler.
Compare timings on the same hardware, JVM, and benchmark configuration.

| Operation | Mean time | Allocation |
| --- | ---: | ---: |
| Empty harness | 0.314 ns/op | 0.0000018 B/op |
| Empty world step | 0.166 µs/op | 0.0034 B/op |
| Large Pyramid frame | 0.764 ms/op | 0.851 MB/op |
| Tumbler frame | 1.472 ms/op | 2.436 MB/op |
| Large World frame | 1.399 ms/op | 2.219 MB/op |
| Polygon–polygon manifold | 113.170 ns/op | 768 B/op |
| Dynamic-tree query | 2.841 µs/op | 24 B/op |
| Dynamic-tree ray cast | 3.832 µs/op | 24 B/op |
| Dynamic-tree shape cast | 3.767 µs/op | 24 B/op |
| Dynamic-tree proxy moves and rebuild | 77.576 µs/op | 6.73 KB/op |
| Debug capture, shapes | 22.379 µs/op | 54.74 KB/op |
| Debug capture, all diagnostics | 0.706 ms/op | 1.113 MB/op |

The scheduler benchmark uses the debugger's `ExecutorService` adapter on a
pyramid of 210 dynamic bodies with sleep disabled. One worker was fastest for
this workload.

| Workers | Mean step time | Allocation |
| ---: | ---: | ---: |
| 1 | 0.757 ms/op | 0.894 MB/op |
| 2 | 1.722 ms/op | 0.981 MB/op |
| 4 | 1.711 ms/op | 0.988 MB/op |
| 8 | 1.854 ms/op | 1.043 MB/op |

The separate `profileAllocations` check measured 11.0 B/step for the empty
world, 2.578 MB/step for Tumbler, and 0.863 MB/step for Large Pyramid after
600 warmup steps and over 1,200 measured steps.

Three fresh 1,200-step Bridge runs each recorded three G1 young collections
and zero full collections with a 256 MB heap.

## July 2026 optimization audit

The allocation pass at commit `d30b8ef` recorded the following Bridge results.

| Stage | Young collections |
| --- | ---: |
| Original implementation | 14 |
| Persistent solver state and constraints | 12 |
| Contact/revolute scratch and in-place integration | 7 |
| Reusable tree stacks and index-based joint filtering | 4 |
| In-place transform commit and force reset | 3 |

During the initial 200/400-step diagnostic, pooling polygon-collision and
tree-rebuild workspaces changed allocation from about 4.40 MB/step to 2.56
MB/step in Tumbler and from 1.49 MB/step to 0.86 MB/step in Large Pyramid.

JMH isolated dynamic-tree traversal allocations that were obscured in whole
world profiles. Reentrant per-thread ray/shape-cast workspaces changed ray cast
from about 7,424 B/op to 24 B/op and shape cast from about 4,688 B/op to 24
B/op. The remaining 24 bytes are the public `b2TreeStats` result. Query was
already at 24 B/op.

The empty-world negative control initially exposed 984 B/step from fresh
profile/event wrappers, empty arrays, temporary contact/sensor collections, and
a captured tree-task lambda. Reusing the per-world outputs and skipping empty
pipelines reduced the measured allocation to approximately 0.004 B/step.

## Implemented changes

- `WorldSlot` retains solver-state lists, contact constraints, graph-color
  lists, and softness records.
- Each body owns one reusable solver state; contacts and joints retain their
  typed solver constraints.
- A `ThreadLocal` solver workspace uses mark/release indices for vectors,
  rotations, and matrices. Parallel Box2D workers therefore never share
  mutable scratch values.
- Dynamic-tree query, ray-cast, shape-cast, and rebuild workspaces are retained
  per thread and nesting depth. Broad-phase body/joint filtering uses indexed
  traversal and creates no iterator.
- Polygon-polygon collision reuses two fully initialized local polygons per
  active thread and nesting depth.
- Integration, transform commit, and force reset mutate retained records.
- Profile and event wrapper objects are retained per world. Empty contact and
  sensor pipelines return without creating collections or arrays; body/contact
  event scratch lists retain capacity until the next step.
- The debugger reuses three world-draw batches and two jMonkeyEngine mesh
  upload buffers. Capacity grows only when a larger scene requires it.

Scratch values must never be assigned to persistent or API-visible fields.
Hot paths copy their final values into the owning body, manifold, joint, or
frame before releasing a mark.

## Remaining work

The audit's JFR traces identified these remaining allocation sites.

1. Collision routines still construct transient `b2Manifold` and
   `b2ManifoldPoint` graphs. A safe next step is an internal output-parameter
   collision API backed by the contact's alternate manifold buffer.
2. Event wrappers and empty outputs are reused, but individual begin/end/hit
   events, body-move records, and non-empty result arrays are still rebuilt.
   Grow-only event object pools could remove this remaining active-event cost.
3. CCD creates sweeps, transforms, contexts, and temporary AABBs for fast
   bodies. This needs a separate reentrant workspace because callbacks can
   execute during tree traversal.
4. Broad-phase move-pair results and sleep-component arrays are sized from the
   current world on each step. Per-world grow-only buffers would remove these
   steady-state arrays.
5. Public value-returning helpers intentionally allocate. Internal code should
   continue moving to private output/scratch variants only where profiling
   proves a frame-loop benefit.

## Commands

Run with JDK 11. The last two commands compile and profile the Bridge sample.

```bash
./gradlew jmh
./gradlew jmh -PjmhIncludes='.*DynamicTreeBenchmark.*'
./gradlew jmh -PjmhIncludes='.*DebugDrawBenchmark.*' -PjmhProfiler=jfr

./gradlew profileAllocations
./gradlew profileAllocations -PprofileWarmupSteps=200 -PprofileMeasuredSteps=400

./gradlew samplesClasses
java -XX:+UseG1GC -Xms256m -Xmx256m \
  -Xlog:gc:file=build/profile-bridge.log:time,level,tags \
  -cp build/classes/java/main:build/classes/java/samples \
  org.ngengine.box2d4j.samples.Bridge 1200
```

JMH writes `results.txt` and `results.json` under `build/reports/jmh`. The JFR
profiler writes a `profile.jfr` file inside a directory named for the benchmark
and its parameters. Pass `-PjmhProfiler='jfr:dir=build/profiles'` to direct
recordings to `build/profiles`.
