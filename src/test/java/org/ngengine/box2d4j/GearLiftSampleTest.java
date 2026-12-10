package org.ngengine.box2d4j;

import org.ngengine.box2d4j.samples.GearLift;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GearLiftSampleTest {
    private static final int PARITY_STEP_COUNT = 2400;

    @Test
    void sampleMatchesUpstreamCGearLift() throws Exception {
        GearLift.Result result = GearLift.run(PARITY_STEP_COUNT);
        assertMatches(runProbe(PARITY_STEP_COUNT, false), result, 0.0f, 0.0f, 0.0f);
        assertMatches(runProbe(PARITY_STEP_COUNT, true), result, 0.0f, 0.0f, 0.0f);
    }

    private static void assertMatches(String upstream, GearLift.Result result, float bodyTolerance,
                                      float jointMetricTolerance, float jointForceTolerance) {
        String[] parts = upstream.split("\\s+");
        assertEquals("gearLift", parts[0]);

        assertEquals(Integer.parseInt(parts[1]), result.bodyCount);
        assertEquals(Integer.parseInt(parts[2]), result.shapeCount);
        assertEquals(Integer.parseInt(parts[3]), result.contactCount);
        assertEquals(Integer.parseInt(parts[4]), result.jointCount);
        assertEquals(Integer.parseInt(parts[5]), result.awakeBodyCount);
        int bodyCount = Integer.parseInt(parts[6]);
        int jointCount = Integer.parseInt(parts[7]);
        assertEquals(bodyCount, result.bodies.length);
        assertEquals(jointCount, result.joints.length);

        int index = 8;
        for (int i = 0; i < bodyCount; ++i) {
            assertBody(parts, index, result.bodies[i], bodyTolerance);
            index += 8;
        }
        for (int i = 0; i < jointCount; ++i) {
            assertJoint(parts, index, result.joints[i], jointMetricTolerance, jointForceTolerance);
            index += 8;
        }
        assertEquals(parts.length, index);
    }

    private static void assertBody(String[] parts, int index, GearLift.BodyState body, float bodyTolerance) {
        assertEquals(Float.parseFloat(parts[index]), body.x, bodyTolerance);
        assertEquals(Float.parseFloat(parts[index + 1]), body.y, bodyTolerance);
        assertEquals(Float.parseFloat(parts[index + 2]), body.cos, bodyTolerance);
        assertEquals(Float.parseFloat(parts[index + 3]), body.sin, bodyTolerance);
        assertEquals(Float.parseFloat(parts[index + 4]), body.velocityX, bodyTolerance);
        assertEquals(Float.parseFloat(parts[index + 5]), body.velocityY, bodyTolerance);
        assertEquals(Float.parseFloat(parts[index + 6]), body.angularVelocity, bodyTolerance);
        assertEquals(Integer.parseInt(parts[index + 7]), body.contactCapacity);
    }

    private static void assertJoint(String[] parts, int index, GearLift.JointState joint,
                                    float jointMetricTolerance, float jointForceTolerance) {
        assertEquals(Integer.parseInt(parts[index]), joint.type);
        assertEquals(Float.parseFloat(parts[index + 1]), joint.linearSeparation, jointMetricTolerance);
        assertEquals(Float.parseFloat(parts[index + 2]), joint.metricA, jointMetricTolerance);
        assertEquals(Float.parseFloat(parts[index + 3]), joint.metricB, jointForceTolerance);
        assertEquals(Float.parseFloat(parts[index + 4]), joint.metricC, jointMetricTolerance);
        assertEquals(Float.parseFloat(parts[index + 5]), joint.forceX, jointForceTolerance);
        assertEquals(Float.parseFloat(parts[index + 6]), joint.forceY, jointForceTolerance);
        assertEquals(Float.parseFloat(parts[index + 7]), joint.torque, jointForceTolerance);
    }

    private static String runProbe(int stepCount, boolean disableSimd) throws Exception {
        Path root = new File(".").getCanonicalFile().toPath();
        Path outputDir = root.resolve("build/parity");
        Files.createDirectories(outputDir);
        Path probe = outputDir.resolve(disableSimd
            ? "box2d_gear_lift_scalar_sample_probe" : "box2d_gear_lift_sample_probe");

        List<String> sources = new ArrayList<>();
        try (java.util.stream.Stream<Path> stream = Files.list(root.resolve("vendor/box2d/src"))) {
            stream.filter(path -> path.getFileName().toString().endsWith(".c"))
                .sorted()
                .forEach(path -> sources.add(path.toString()));
        }

        List<String> command = new ArrayList<>();
        command.add("clang");
        command.add("-D_POSIX_C_SOURCE=200809L");
        if (disableSimd) {
            command.add("-DBOX2D_DISABLE_SIMD");
        }
        command.add("-std=c17");
        command.add("-O2");
        command.add("-ffp-contract=off");
        command.add("-I" + root.resolve("vendor/box2d/include"));
        command.add("-I" + root.resolve("vendor/box2d/src"));
        command.add("-I" + root.resolve("vendor/box2d/shared"));
        command.addAll(sources);
        command.add(root.resolve("vendor/box2d/shared/random.c").toString());
        command.add(root.resolve("tools/parity/box2d_gear_lift_sample_probe.c").toString());
        command.add("-lm");
        command.add("-o");
        command.add(probe.toString());

        Process compile = new ProcessBuilder(command).directory(root.toFile()).redirectErrorStream(true).start();
        String compileOutput = new String(compile.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, compile.waitFor(), compileOutput);

        Process run = new ProcessBuilder(probe.toString(), Integer.toString(stepCount)).directory(root.toFile())
            .redirectErrorStream(true).start();
        String output = new String(run.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        assertEquals(0, run.waitFor(), output);
        return output;
    }
}
