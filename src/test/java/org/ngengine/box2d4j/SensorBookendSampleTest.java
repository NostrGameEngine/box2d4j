package org.ngengine.box2d4j;

import org.ngengine.box2d4j.samples.SensorBookend;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class SensorBookendSampleTest {
    private static final int STEP_COUNT = 2400;

    @Test
    void sampleMatchesUpstreamCSensorBookend() throws Exception {
        String upstream = runProbe(STEP_COUNT);
        String[] parts = upstream.split("\\s+");
        assertEquals("sensorBookend", parts[0]);

        SensorBookend.Result result = SensorBookend.run(STEP_COUNT);
        assertEquals(Integer.parseInt(parts[1]), result.bodyCount);
        assertEquals(Integer.parseInt(parts[2]), result.shapeCount);
        assertEquals(Integer.parseInt(parts[3]), result.contactCount);
        assertEquals(Integer.parseInt(parts[4]), result.jointCount);
        assertEquals(Integer.parseInt(parts[5]), result.awakeBodyCount);
        assertEquals(Integer.parseInt(parts[6]), result.beginTotal);
        assertEquals(Integer.parseInt(parts[7]), result.endTotal);
        assertEquals(Integer.parseInt(parts[8]) != 0, result.isVisiting1);
        assertEquals(Integer.parseInt(parts[9]) != 0, result.isVisiting2);
        assertEquals(Integer.parseInt(parts[10]), result.sensorsOverlapCount);
        assertEquals(Integer.parseInt(parts[11]) != 0, result.sensor1Valid);
        assertEquals(Integer.parseInt(parts[12]) != 0, result.sensor2Valid);
        assertEquals(Integer.parseInt(parts[13]) != 0, result.visitorValid);
        assertEquals(Integer.parseInt(parts[14]), result.sensor1Capacity);
        assertEquals(Integer.parseInt(parts[15]), result.sensor1OverlapCount);
        assertEquals(Integer.parseInt(parts[16]), result.sensor2Capacity);
        assertEquals(Integer.parseInt(parts[17]), result.sensor2OverlapCount);
        assertBody(parts, 18, result.sensor2);
        assertBody(parts, 27, result.visitor);
        assertEquals(parts.length, 36);
    }

    private static void assertBody(String[] parts, int index, SensorBookend.BodyState body) {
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

    private static String runProbe(int stepCount) throws Exception {
        Path root = new File(".").getCanonicalFile().toPath();
        Path outputDir = root.resolve("build/parity");
        Files.createDirectories(outputDir);
        Path probe = outputDir.resolve("box2d_sensor_bookend_sample_probe");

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
        command.addAll(sources);
        command.add(root.resolve("tools/parity/box2d_sensor_bookend_sample_probe.c").toString());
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
