package io.github.christophsens.evidence.benchmarks;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The streaming matcher needs a small heap for a large document, in every build. */
class StreamingMemoryTest {

    private static final int BOOKS = 920_000;

    @Test
    void theReaderWritesTheSameTextAsTheString() throws IOException {
        for (int books : new int[] {0, 1, 1000}) {
            StringWriter text = new StringWriter();
            new Data.StoreReader(books).transferTo(text);
            assertEquals(Data.store(books), text.toString());
        }
    }

    /** About 100 MB of JSON text with a heap of 32 MB, which is too small for the tree. */
    @Test
    @Timeout(value = 5, unit = TimeUnit.MINUTES)
    void queriesADocumentLargerThanTheHeap() throws Exception {
        Process process = new ProcessBuilder(
                        Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                        "-Xmx32m",
                        "-cp",
                        System.getProperty("java.class.path"),
                        StreamingMemory.class.getName(),
                        Integer.toString(BOOKS))
                .redirectErrorStream(true)
                .start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, process.waitFor(), output);
        System.out.println(output);

        for (String query : StreamingMemory.QUERIES) {
            List<String> matches = output.lines()
                    .filter(line -> line.startsWith("| `" + query + "` |"))
                    .map(line -> line.split(" \\| ")[4])
                    .collect(Collectors.toList());
            assertEquals(2, matches.size(), output);
            assertEquals(matches.get(0), matches.get(1), "Parsson and Johnzon on " + query);
        }
        assertEquals(2, output.lines().filter(line -> line.endsWith(": OutOfMemoryError")).count(), output);
    }
}
