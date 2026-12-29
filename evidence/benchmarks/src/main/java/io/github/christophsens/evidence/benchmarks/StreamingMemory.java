package io.github.christophsens.evidence.benchmarks;

import jakarta.json.JsonPath;
import jakarta.json.stream.JsonParser;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Runs the streaming matcher over a document that is much larger than the heap. JMH measures time and allocation,
 * not the memory a query needs at one time; this program shows an upper bound for it, the heap it is started with:
 *
 * <pre>{@code
 * java -Xmx32m -cp target/benchmarks.jar io.github.christophsens.evidence.benchmarks.StreamingMemory 9200000
 * }</pre>
 *
 * The argument is the number of books; 9,200,000 are about 1 GB of JSON text. The text is written while the parser
 * reads it ({@link Data.StoreReader}), so it is never in memory. For every match the program takes the Normalized Path
 * and the value. At the end it loads the same document as a tree, which has to fail: otherwise the heap would be large
 * enough for the document, and the rest would show nothing.
 */
public final class StreamingMemory {

    /** Two queries that need no buffering, two with bounded buffering. */
    static final List<String> QUERIES =
            List.of(Query.WILDCARD.rfc(), Query.DESCENDANT.rfc(), Query.FILTER.rfc(), "$.store.book[-1].title");

    private static final List<Impl> IMPLEMENTATIONS = List.of(Impl.PARSSON, Impl.JOHNZON);

    private StreamingMemory() {}

    public static void main(String[] args) {
        int books = args.length > 0 ? Integer.parseInt(args[0]) : 9_200_000;
        System.out.printf(Locale.ROOT, "Java %s, heap limit %d MB, %,d books%n%n", Runtime.version(),
                Runtime.getRuntime().maxMemory() >> 20, books);
        System.out.println("| Query | Class | Implementation | JSON text | Matches | Time |");
        System.out.println("|---|---|---|---:|---:|---:|");
        for (String query : QUERIES) {
            for (Impl impl : IMPLEMENTATIONS) {
                stream(impl, query, books);
            }
        }
        System.out.println();
        for (Impl impl : IMPLEMENTATIONS) {
            tree(impl, books);
        }
    }

    private static void stream(Impl impl, String query, int books) {
        // The document has more nodes than the default limit for visited nodes allows.
        JsonPath path = impl.provider.createPath(query, Map.of(JsonPath.MAX_VISITED_NODES, Long.MAX_VALUE));
        Data.StoreReader text = new Data.StoreReader(books);
        long start = System.nanoTime();
        long matches = 0;
        long length = 0;
        try (JsonParser parser = parser(impl, text)) {
            JsonPath.Matcher matcher = path.matcher(parser);
            while (matcher.find()) {
                matches++;
                length += matcher.getPath().length() + matcher.getValue().toString().length();
            }
        }
        if (length == 0) {
            throw new IllegalStateException("no matches for " + query);
        }
        System.out.printf(Locale.ROOT, "| `%s` | `%s` | %s | %,d MB | %,d | %.1f s |%n", query, path.getBuffering(), impl,
                text.charsRead() / 1_000_000, matches, (System.nanoTime() - start) / 1e9);
    }

    private static void tree(Impl impl, int books) {
        Data.StoreReader text = new Data.StoreReader(books);
        try (JsonParser parser = parser(impl, text)) {
            parser.next();
            int size = parser.getValue().asJsonObject().size();
            System.out.println("Tree with " + impl + ": loaded, " + size + " member(s)");
        } catch (OutOfMemoryError e) {
            System.out.println("Tree with " + impl + ": OutOfMemoryError");
        }
    }

    /** A parser without Parsson's default limit of 15 million characters per document. */
    private static JsonParser parser(Impl impl, Data.StoreReader text) {
        Map<String, ?> config = impl == Impl.PARSSON
                ? Map.of("org.eclipse.parsson.maxParsingLimit", Integer.MAX_VALUE)
                : Map.of();
        return impl.provider.createParserFactory(config).createParser(text);
    }
}
