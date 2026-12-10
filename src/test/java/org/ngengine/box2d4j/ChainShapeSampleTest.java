package org.ngengine.box2d4j;

import org.ngengine.box2d4j.samples.ChainShape;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ChainShapeSampleTest {
    private static final int STEP_COUNT = 2400;

    @Test
    void sampleMatchesUpstreamCChainShape() throws Exception {
        String upstream = runProbe(STEP_COUNT);
        String[] parts = upstream.split("\\s+");
        assertEquals("chainShape", parts[0]);

        ChainShape.Result result = ChainShape.run(STEP_COUNT);
        int variantCount = Integer.parseInt(parts[1]);
        assertEquals(variantCount, result.variants.length);

        int index = 2;
        for (int i = 0; i < variantCount; ++i) {
            ChainShape.VariantResult variant = result.variants[i];
            assertEquals(Integer.parseInt(parts[index]), variant.shapeType);
            assertEquals(Integer.parseInt(parts[index + 1]), variant.chainSegmentCount);
            assertEquals(Integer.parseInt(parts[index + 2]), variant.bodyCount);
            assertEquals(Integer.parseInt(parts[index + 3]), variant.shapeCount);
            assertEquals(Integer.parseInt(parts[index + 4]), variant.contactCount);
            assertEquals(Integer.parseInt(parts[index + 5]), variant.awakeBodyCount);
            assertBody(parts, index + 6, variant.body);
            index += 12;
        }
        assertEquals(upstream, result.toLine());
    }

    private static void assertBody(String[] parts, int index, ChainShape.BodyState body) {
        assertEquals(Float.parseFloat(parts[index]), body.x, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 1]), body.y, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 2]), body.angle, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 3]), body.velocityX, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 4]), body.velocityY, 0.0f);
        assertEquals(Float.parseFloat(parts[index + 5]), body.angularVelocity, 0.0f);
    }

    private static String runProbe(int stepCount) throws Exception {
        Path root = new File(".").getCanonicalFile().toPath();
        Path outputDir = root.resolve("build/parity");
        Files.createDirectories(outputDir);
        Path probe = outputDir.resolve("box2d_chain_shape_sample_probe");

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
        command.add(root.resolve("tools/parity/box2d_chain_shape_sample_probe.c").toString());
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
