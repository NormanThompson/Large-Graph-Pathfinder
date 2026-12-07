import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * Command-line path finder.
 * Used an argument including the path to the input graph in the run configuration passed in directly to
 * process the input graph.
 * Used -Xmx1024m to limit the memory usage to 1GB during runtime
 * 1. Starts the 60-second preprocessing clock, loads the graph, and preprocesses it.
 *    If the graph does not fit in memory, says so and exits without asking for queries.
 * 2. Asks for a query file: one "sourceId targetId" pair per line.
 * 3. For each pair, prints the path length (total weight and hop count) and the time taken.
 *    Answers from the landmark fallback are marked as estimate, all others are exact.
 */
public class Main {
    /** Preprocessing must finish within this many seconds. */
    static final double PREPROCESS_LIMIT_SECONDS = 60.0;
    /**
     * Landmark route computation stops starting new work after this many seconds from
     * program start. The landmark in progress still finishes, so this can run slightly past it.
     */

    static final double LANDMARK_DEADLINE_SECONDS = 59.0;
    /**
     *  The Unicode byte-order mark (U+FEFF), written numerically because it is invisible.
     */
    private static final char BYTE_ORDER_MARK = (char) 0xFEFF;

    /**
     * Runs preprocessing, then answers the queries in the file the user names.
     * @param args  the command-line arguments; args[0] is the path to the graph JSON file
     * @throws IOException  if the graph file or the query file cannot be read
     */
    public static void main(String[] args) throws IOException {
        long start = System.nanoTime(); // the 60-second clock starts here
        if (args.length < 1) {
            System.err.println("Usage: java -Xmx1g Main <graph.json>");
            return;
        }

        Graph graph;
        PathFinder finder;
        try {
            graph = GraphLoader.load(args[0]);
            long landmarkDeadline = start + (long) (LANDMARK_DEADLINE_SECONDS * 1e9);
            finder = new PathFinder(graph, landmarkDeadline);
        } catch (OutOfMemoryError e) {
            // Everything allocated inside the try is now unreachable, so there is
            // enough memory again to print the message and exit cleanly.
            reportOutOfMemory();
            return;
        }
        reportPreprocessing(graph, finder, secondsSince(start));

        BufferedReader console = new BufferedReader(new InputStreamReader(System.in));
        Path queryFile = promptForQueryFile(console);
        if (queryFile != null) {
            runQueries(graph, finder, queryFile);
        }
    }

    /**
     * reports all information about preprocessing, including graph size, preprocessing time, memory use, and a warning
     * if limit was exceeded.
     * @param graph the input graph
     * @param finder  the PathFinder for the search
     * @param seconds  The time elapsed
     */
    private static void reportPreprocessing(Graph graph, PathFinder finder, double seconds) {
        System.out.printf("Loaded %,d nodes and %,d edges (%s), %,d connected components.%n",
                graph.nodeCount, graph.edgeCount(),
                graph.directed ? "directed" : "undirected", finder.componentCount());
        reportLandmarks(finder);
        System.out.printf("Preprocessing finished in %.2f s, heap in use: %d MB.%n",
                seconds, usedHeapMb());
        if (seconds > PREPROCESS_LIMIT_SECONDS) {
            System.out.println("WARNING: preprocessing exceeded the 60-second limit.");
        }
    }


    /**
     * tells the user the graph is too large to hold in available memory
     */
    private static void reportOutOfMemory() {
        long maxMb = Runtime.getRuntime().maxMemory() / (1024 * 1024);
        System.out.printf("Out of memory: this graph is too large to load and preprocess within"
                + " the %d MB memory limit. No queries can be answered.%n", maxMb);
    }

    /**
     * prints how many landmarks were prepared, or that the graph is small enough that no search can reach the work cap,
     * and none are needed.
     * @param finder  the search finder containing information about the search
     */
    private static void reportLandmarks(PathFinder finder) {
        if (finder.landmarkTarget() == 0) {
            System.out.printf("No landmarks needed: no search can reach the %,d-node cap,"
                    + " so every answer is exact.%n", finder.settleCap());
            return;
        }
        System.out.printf("%d of %d landmarks ready; searches fall back to them after"
                + " %,d settled nodes.%n", finder.landmarkCount(), finder.landmarkTarget(),
                finder.settleCap());
    }

    /**
     * Asks for the query file path until an existing file is given. returns null if input ends.
     * @param console  the input terminal reading the path
     * @return  the path object for the file
     * @throws IOException  throws exception for error handling in reading and writing
     */
    private static Path promptForQueryFile(BufferedReader console) throws IOException {
        while (true) {
            System.out.print("Enter the path to the query file: ");
            String line = console.readLine();
            if (line == null) {
                return null;
            }
            String text = clean(line).replace("\"", "");
            Path path = toExistingFile(text);
            if (path != null) {
                return path;
            }
            System.out.println("No such file: " + text);
        }
    }

    /**
     * returns text as a path if it names an existing file, or null if not
     * @param text the input path to the file
     * @return Path  object pointint to a file
     */
    private static Path toExistingFile(String text) {
        try {
            Path path = Path.of(text);
            return Files.isRegularFile(path) ? path : null;
        } catch (InvalidPathException e) {
            return null;
        }
    }

    /**
     * trims whitespace at start and end of string, and removes leading byte-order mark
     * @param text  the input text
     * @return String the trimmed text
     */
    private static String clean(String text) {
        String trimmed = text.trim();
        boolean hasMark = !trimmed.isEmpty() && trimmed.charAt(0) == BYTE_ORDER_MARK;
        return hasMark ? trimmed.substring(1).trim() : trimmed;
    }


    /**
     *Answers every line of the query file in order, and then prints a summary at the end.
     * @param graph the input graph
     * @param finder the finder to complete the searches
     * @param queryFile the query input file
     * @throws IOException throws exceptions for reading
     */
    private static void runQueries(Graph graph, PathFinder finder, Path queryFile) throws IOException {
        Summary summary = new Summary();
        int lineNumber = 0;
        try (BufferedReader reader = Files.newBufferedReader(queryFile)) {
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                answerQuery(graph, finder, line, lineNumber, summary);
            }
        }
        summary.print();
    }


    /**
     * Parses and answers one query line, printing the result and adding it to the summary. Blank
     * lines are ignored, and invalid lines get a message explaining the issue.
     * @param graph  the input graph
     * @param finder  the finder that runs the search itself
     * @param line  the input line
     * @param lineNumber  the input line's number in the input txt, for error handling
     * @param summary  the shared summary to update upon the completion of this single search.
     */
    private static void answerQuery(Graph graph, PathFinder finder, String line,
                                    int lineNumber, Summary summary) {
        String[] parts = clean(line).split("\\s+");
        if (parts.length == 1 && parts[0].isEmpty()) {
            return; // blank line
        }
        int[] ids = parseIds(parts);
        if (ids == null) {
            System.out.printf("Line %d: expected two integer node IDs, got \"%s\"%n", lineNumber, line);
            return;
        }
        int source = graph.indexOf(ids[0]);
        int target = graph.indexOf(ids[1]);
        if (source < 0 || target < 0) {
            System.out.printf("%d -> %d: unknown node ID%n", ids[0], ids[1]);
            return;
        }

        long begin = System.nanoTime();
        PathResult result = finder.findPath(source, target);
        long nanos = System.nanoTime() - begin;
        printResult(ids[0], ids[1], result, nanos);
        summary.add(result, nanos);
    }

    /**
     * converts two tokens into node IDs. Returns null if that isn't possible
     * @param parts  the candidate tokens
     * @return int[]  an int[] with two elements, ideally two ints, or null if not.
     */
    private static int[] parseIds(String[] parts) {
        if (parts.length != 2) {
            return null;
        }
        try {
            return new int[]{Integer.parseInt(parts[0]), Integer.parseInt(parts[1])};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * prints the outcome of a query, including the source and destination, the number of hops required, the distance
     * for the shortest path, the time it took, and whether or not a path exists
     * @param sourceId  the source node for the search
     * @param targetId  the target node
     * @param result  the path storing information about the search
     * @param nanos  the time it took to complete the search
     */
    private static void printResult(int sourceId, int targetId, PathResult result, long nanos) {
        double ms = nanos / 1e6;
        if (result.found()) {
            System.out.printf("%d -> %d: length %d (%d hops%s), %.3f ms%n",
                    sourceId, targetId, result.distance(), result.hops(),
                    result.exact() ? "" : ", estimate", ms);
        } else {
            System.out.printf("%d -> %d: no path exists, %.3f ms%n", sourceId, targetId, ms);
        }
    }

    /**
     * Running totals over all answered queries, printed once at the end.
     */
    private static final class Summary {
        /**
         * Number of queries answered.
         */
        private int answered;
        /**
         * How many answers came from the landmark fallback instead of an exact search.
         */
        private int estimates;

        /**
         * Total search time over all answered queries.
         */
        private long totalNanos;

        /**
         * adds one answered query to the totals. Not storing it or printing it here, but rather just
         * checkign whether it was an estimated path, and accumulating the system time it took to complete
         * @param result  the resultant path from the search
         * @param nanos  the time it took to answer the query
         */
        void add(PathResult result, long nanos) {
            answered++;
            totalNanos += nanos;
            if (!result.exact()) {
                estimates++;
            }
        }

        /**
         * Prints the query count, how many were estimates, and total and average time.
         */
        void print() {
            double totalMs = totalNanos / 1e6;
            double averageMs = answered == 0 ? 0 : totalMs / answered;
            System.out.printf("Answered %d queries (%d exact, %d estimates) in %.1f ms total"
                    + " (%.3f ms average).%n", answered, answered - estimates, estimates,
                    totalMs, averageMs);
        }
    }

    /**
     *  Returns the seconds elapsed since a System.nanoTime() reading.
     * @param startNanos  the start time we are comparing to
     * @return double  the total elapsed time between the input startNanos and the current time
     */
    private static double secondsSince(long startNanos) {
        return (System.nanoTime() - startNanos) / 1e9;
    }

    /**
     * Returns the currently used heap in megabytes.
     * @return long  the total used Heap in Mb
     */
    private static long usedHeapMb() {
        Runtime rt = Runtime.getRuntime();
        return (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
    }
}
