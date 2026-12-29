package io.github.christophsens.evidence.benchmarks;

import java.io.Reader;
import java.util.Random;

/** Deterministic test documents as JSON text. */
final class Data {

    private static final String[] AUTHORS = {"Nigel Rees", "Evelyn Waugh", "Herman Melville", "J. R. R. Tolkien"};
    private static final String[] CATEGORIES = {"reference", "fiction"};

    private static final String START = "{\"store\":{\"book\":[";
    private static final String END = "],\"bicycle\":{\"color\":\"red\",\"price\":399}}}";

    private Data() {}

    /** A bookstore with the given number of books ({@code Random(9535)}; the shape of the classic example). */
    static String store(int books) {
        Random random = new Random(9535);
        StringBuilder sb = new StringBuilder(books * 160).append(START);
        for (int i = 0; i < books; i++) {
            appendBook(sb, random, i);
        }
        return sb.append(END).toString();
    }

    private static void appendBook(StringBuilder sb, Random random, int i) {
        if (i > 0) {
            sb.append(',');
        }
        sb.append("{\"category\":\"").append(CATEGORIES[random.nextInt(CATEGORIES.length)])
                .append("\",\"author\":\"").append(AUTHORS[random.nextInt(AUTHORS.length)])
                .append("\",\"title\":\"Book ").append(i).append('"');
        if (random.nextInt(3) == 0) {
            sb.append(",\"isbn\":\"0-").append(random.nextInt(1000)).append('-').append(random.nextInt(100000)).append('-')
                    .append(random.nextInt(10)).append('"');
        }
        sb.append(",\"price\":").append(Math.round(random.nextDouble() * 3000) / 100.0)
                .append(",\"tags\":[\"t").append(random.nextInt(5)).append("\",\"t").append(random.nextInt(5)).append("\"]}");
    }

    /** The text of {@link #store}, written while it is read: only one book is in memory at a time. */
    static final class StoreReader extends Reader {

        private final int books;
        private final Random random = new Random(9535);
        private final StringBuilder part = new StringBuilder(START);
        private int position;
        private int nextBook;
        private boolean ended;
        private long charsRead;

        StoreReader(int books) {
            this.books = books;
        }

        @Override
        public int read(char[] buffer, int offset, int length) {
            if (position == part.length() && !nextPart()) {
                return -1;
            }
            int n = Math.min(length, part.length() - position);
            part.getChars(position, position + n, buffer, offset);
            position += n;
            charsRead += n;
            return n;
        }

        private boolean nextPart() {
            if (ended) {
                return false;
            }
            part.setLength(0);
            position = 0;
            if (nextBook < books) {
                appendBook(part, random, nextBook++);
            } else {
                part.append(END);
                ended = true;
            }
            return true;
        }

        long charsRead() {
            return charsRead;
        }

        @Override
        public void close() {}
    }
}
