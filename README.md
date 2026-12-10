# box2d4j

An experimental Java 11 port of the
[Box2D v3.1.1](https://github.com/erincatto/box2d/tree/v3.1.1) 2D physics engine.
The core uses no JNI and preserves Box2D's `b2...` API names. Most functions
are static methods on `org.ngengine.box2d4j.B2`.

> [!WARNING]
> **box2d4j is an experimental, AI-assisted port with limited human review.**
> Treat it as pre-production software and validate it against your own
> workloads before relying on it in an engine or application.
>
> The initial port used GPT-5.5 and GPT-5.6-Sol. Subsequent porting, parity
> work, debugger development, and fixes used GPT-5.6-Sol.

## Quick start

Add the core JAR from `build/libs/` to your classpath and save this example as
`HelloBox2D.java`.

```java
import org.ngengine.box2d4j.*;

import static org.ngengine.box2d4j.B2.*;

public class HelloBox2D {
    public static void main(String[] args) {
        b2WorldId world = b2CreateWorld(b2DefaultWorldDef());
        try {
            b2BodyDef def = b2DefaultBodyDef();
            def.type = b2_dynamicBody;
            def.position = new b2Vec2(0.0f, 4.0f);
            b2BodyId body = b2CreateBody(world, def);
            b2CreatePolygonShape(body, b2DefaultShapeDef(), b2MakeBox(0.5f, 0.5f));

            b2World_Step(world, 1.0f / 60.0f, 4);
            System.out.println(b2Body_GetPosition(body).y);
        } finally {
            b2DestroyWorld(world);
        }
    }
}
```

See the [HelloWorld sample](src/samples/java/org/ngengine/box2d4j/samples/HelloWorld.java)
for a falling box with a ground collider.

## Build and test

Run the Gradle wrapper with JDK 11. The tests use the vendored Box2D submodule,
and `parityTest` requires `clang` and `clang++` on `PATH`.

```bash
git submodule update --init --recursive
./gradlew assemble    # JARs in build/libs/
./gradlew unitTest    # Java, API surface, and debugger unit tests
./gradlew parityTest  # C/C++ comparisons and sample tests
```

`./gradlew test` runs both test groups in one task. On Windows, use `gradlew.bat`.

## Samples and debugger

```bash
./gradlew runSamples
./gradlew runDebugger
```

Both commands cover the 110 active upstream samples and HelloWorld. Headless
runs are finite. The jMonkeyEngine debugger can keep world-based samples
running and exposes interactive bindings in **Sample Controls**.

| Control | Action |
| --- | --- |
| `P` / `N` | Play or pause / step once |
| `R` / `F` | Reset / fit the scene |
| Middle drag / wheel | Pan / zoom |
| Left drag | Move a dynamic body or manipulate the active query |

Use `./gradlew runDebugger -PdebuggerWorkers=4` to set the debugger's worker
count. It defaults to half the available processors, rounded down and clamped
to 1–8 workers.

## Engine integration

**Task scheduling.** Worlds step serially by default. To use your engine's
scheduler, pass a `B2TaskScheduler` to `b2WorldDef.setTaskScheduler` before
creating the world. You can also set `workerCount`, `enqueueTask`, `finishTask`,
and `userTaskContext` directly. The application owns the scheduler and calls
`b2World_Step` from one thread per world. Worker indices must stay exclusive
while callbacks run, and `finish` must wait for every range in its task handle.
Filter, pre-solve, friction, and restitution callbacks must be thread-safe
when workers are enabled. For an executor-based implementation, see the
[debugger's scheduler](src/debugger/java/org/ngengine/box2d4j/debugger/DebuggerTaskScheduler.java).

**Allocation.** Explicit Box2D buffers use `ByteBuffer.allocateDirect` by
default. Install a global `b2AllocFcn`/`b2FreeFcn` pair with `B2.b2SetAllocator`
before creating Box2D objects. The allocator receives the size rounded up to
32 bytes and an alignment of 32 bytes. For JVM-managed buffers, the
`B2Allocator` and `IntFunction<ByteBuffer>` overloads use a no-op free callback.
Java objects and collections remain managed by the JVM.

## Documentation

- [Porting status and feature parity](PORTING_STATUS.md) lists coverage,
  Java adaptations, and verification against Box2D v3.1.1.
- [Performance](PERFORMANCE.md) records allocation measurements and commands
  for `jmh` and `profileAllocations`.
- [Upstream porting guide](UPSTREAM_PORTING_GUIDE.md) documents Java
  adaptations and the upgrade workflow.

## License

box2d4j is a Java port of Erin Catto's Box2D v3.1.1. Nostr Game Engine licenses
its contributions under the [MIT License](LICENSE). Box2D retains its
[original MIT license and copyright notice](LICENSE-BOX2D).
