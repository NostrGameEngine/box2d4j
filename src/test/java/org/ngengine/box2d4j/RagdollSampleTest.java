package org.ngengine.box2d4j;

import org.ngengine.box2d4j.samples.Ragdoll;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class RagdollSampleTest {
    private static final int STEP_COUNT = 2400;

    @Test
    void sampleMatchesUpstreamCRagdoll() throws Exception {
        String upstream = runProbe(STEP_COUNT);
        String[] parts = upstream.split("\\s+");
        assertEquals("ragdoll", parts[0]);

        Ragdoll.Result result = Ragdoll.run(STEP_COUNT);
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
            assertBody(parts, index, result.bodies[i]);
            index += 9;
        }
        for (int i = 0; i < jointCount; ++i) {
            assertJoint(parts, index, result.joints[i]);
            index += 8;
        }
        assertEquals(parts.length, index);
    }

    private static void assertBody(String[] parts, int index, Ragdoll.BodyState body) {
        assertEquals(Float.parseFloat(parts[index]), body.x, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 1]), body.y, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 2]), body.cos, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 3]), body.sin, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 4]), body.velocityX, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 5]), body.velocityY, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 6]), body.angularVelocity, 0.0f);
        assertEquals(Integer.parseInt(parts[index + 7]), body.shapeCount);
        assertEquals(Integer.parseInt(parts[index + 8]), body.contactCapacity);
    }

    private static void assertJoint(String[] parts, int index, Ragdoll.JointState joint) {
        assertEquals(Float.parseFloat(parts[index]), joint.angle, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 1]), joint.motorTorque, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 2]), joint.maxMotorTorque, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 3]), joint.springHertz, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 4]), joint.dampingRatio, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 5]), joint.forceX, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 6]), joint.forceY, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 7]), joint.torque, 0.0f);
    }

    private static String runProbe(int stepCount) throws Exception {
        Path root = new File(".").getCanonicalFile().toPath();
        Path outputDir = root.resolve("build/parity");
        Files.createDirectories(outputDir);
        Path probe = outputDir.resolve("box2d_ragdoll_sample_probe");

        List<String> sources = new ArrayList<>();
        try (java.util.stream.Stream<Path> stream = Files.list(root.resolve("vendor/box2d/src"))) {
            stream.filter(path -> path.getFileName().toString().endsWith(".c"))
                .sorted()
                .forEach(path -> sources.add(path.toString()));
        }

        List<String> command = new ArrayList<>();
        command.add("clang");
        command.add("-D_POSIX_C_SOURCE=200809L");
        command.add("-std=c17");
        command.add("-O2");
        command.add("-ffp-contract=off");
        command.add("-I" + root.resolve("vendor/box2d/include"));
        command.add("-I" + root.resolve("vendor/box2d/src"));
        command.add("-I" + root.resolve("vendor/box2d/shared"));
        command.addAll(sources);
        command.add(root.resolve("vendor/box2d/shared/random.c").toString());
        command.add(root.resolve("vendor/box2d/shared/human.c").toString());
        command.add(root.resolve("tools/parity/box2d_ragdoll_sample_probe.c").toString());
        command.add("-lm");
        command.add("-o");
        command.add(probe.toString());

        Process compile = new ProcessBuilder(command).directory(root.toFile()).redirectErrorStream(true).start();
        String compileOutput = new String(compile.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, compile.waitFor(), compileOutput);

        Process run = new ProcessBuilder(probe.toString(), Integer.toString(stepCount))
            .directory(root.toFile()).redirectErrorStream(true).start();
        String output = new String(run.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        assertEquals(0, run.waitFor(), output);
        return output;
    }
}
