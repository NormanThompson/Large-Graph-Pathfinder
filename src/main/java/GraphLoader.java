import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads a graph from a networkx node_link_data JSON file and builds a CSR {@link Graph}.
 * Parsing is streamed, so the file is never held in memory as a whole; edges are collected
 * into primitive lists and then packed into compact arrays.
 */
final class GraphLoader {
    /**
     * Node IDs in the order they appear in the file.
     */
    private final IntList nodeIds = new IntList();
    /**
     * The source node ID of each edge, in file order.
     */
    private final IntList edgeSources = new IntList();
    /**
     * The target node ID of each edge, in file order (matches edgeSources entry for entry).
     */
    private final IntList edgeTargets = new IntList();
    /**
     * The weight of each edge, in file order (matches edgeSources entry for entry).
     */
    private final IntList edgeWeights = new IntList();
    /**
     * Whether the file declares the graph as directed.
     */
    private boolean directed;
    /**
     * Tokenizer over the input file; only set while the file is being parsed.
     */
    private JsonScanner scanner;

    /**
     * Loads the graph stored in the JSON file at the given path.
     * @param path  path to a JSON file produced by graph-generator.py
     * @return Graph  the loaded graph
     * @throws IOException  if the file cannot be read or is malformed
     */
    static Graph load(String path) throws IOException {
        GraphLoader loader = new GraphLoader();
        try (InputStream in = new FileInputStream(path)) {
            loader.scanner = new JsonScanner(in);
            loader.parseTopLevel();
        }
        return loader.buildGraph();
    }

    // ---------------------------------------------------------------- parsing

    /**
     * Reads "directed", "nodes", and "links"/"edges", and skips the rest.
     * Newer networkx versions write "edges" where older ones wrote "links", so both are accepted.
     * @throws IOException  if the file cannot be read or is malformed
     */
    private void parseTopLevel() throws IOException {
        scanner.expect('{');
        while (!scanner.tryConsume('}')) {
            String key = scanner.readString();
            scanner.expect(':');
            switch (key) {
                case "directed" -> directed = scanner.readBool();
                case "nodes" -> readNodes();
                case "links", "edges" -> readEdges();
                default -> scanner.skipValue();
            }
            scanner.tryConsume(',');
        }
    }

    /**
     * Reads the array of node objects, adding each node's "id" to nodeIds.
     * @throws IOException  if the file cannot be read or is malformed
     */
    private void readNodes() throws IOException {
        scanner.expect('[');
        while (!scanner.tryConsume(']')) {
            nodeIds.add(readNodeObject());
            scanner.tryConsume(',');
        }
    }

    /**
     * Reads one node object such as {"id": 5}, skipping any other keys.
     * @return int  the node's id
     * @throws IOException  if the file cannot be read or is malformed
     */
    private int readNodeObject() throws IOException {
        int id = 0;
        scanner.expect('{');
        while (!scanner.tryConsume('}')) {
            String key = scanner.readString();
            scanner.expect(':');
            if (key.equals("id")) {
                id = scanner.readInt();
            } else {
                scanner.skipValue();
            }
            scanner.tryConsume(',');
        }
        return id;
    }

    /**
     * Reads the array of edge objects, adding each one to the edge lists.
     * @throws IOException  if the file cannot be read or is malformed
     */
    private void readEdges() throws IOException {
        scanner.expect('[');
        while (!scanner.tryConsume(']')) {
            readEdgeObject();
            scanner.tryConsume(',');
        }
    }

    /**
     * Reads one edge object such as {"weight": 93, "source": 0, "target": 2} in any key order
     * and appends it to the edge lists. A missing weight defaults to 1.
     * @throws IOException  if the file cannot be read or is malformed
     */
    private void readEdgeObject() throws IOException {
        int source = 0;
        int target = 0;
        int weight = 1;
        scanner.expect('{');
        while (!scanner.tryConsume('}')) {
            String key = scanner.readString();
            scanner.expect(':');
            switch (key) {
                case "source" -> source = scanner.readInt();
                case "target" -> target = scanner.readInt();
                case "weight" -> weight = scanner.readInt();
                default -> scanner.skipValue();
            }
            scanner.tryConsume(',');
        }
        edgeSources.add(source);
        edgeTargets.add(target);
        edgeWeights.add(weight);
    }

    // ------------------------------------------------------------ CSR building

    /**
     * Converts the collected raw data into a CSR graph, plus a reverse graph if directed.
     * If node IDs are exactly 0..n-1 (always true for the generator), no ID map is built.
     * @return Graph  the finished graph, with its reverse attached if directed
     */
    private Graph buildGraph() {
        int n = nodeIds.size();
        int[] ids = nodeIds.toArray();
        boolean identity = idsAreIdentity(ids);
        Map<Integer, Integer> idToIndex = identity ? null : buildIdMap(ids);

        int[] src = edgeSources.toArray();
        int[] dst = edgeTargets.toArray();
        int[] w = edgeWeights.toArray();
        convertToIndices(src, dst, n, idToIndex);

        Graph forward = new Graph(n, directed,
                buildCsr(n, src, dst, w, !directed), idToIndex);
        if (directed) {
            forward.setReverse(new Graph(n, true,
                    buildCsr(n, dst, src, w, false), idToIndex));
        }
        return forward;
    }

    /**
     * Checks whether the node in position i has id i for every i, in which case no ID map is needed.
     * @param ids  the node IDs in file order
     * @return boolean  true if every ID equals its position, false otherwise
     */
    private boolean idsAreIdentity(int[] ids) {
        for (int i = 0; i < ids.length; i++) {
            if (ids[i] != i) {
                return false;
            }
        }
        return true;
    }

    /**
     * Builds a map from each original node ID to its dense index (its position in the file).
     * @param ids  the node IDs in file order
     * @return Map  the map from original ID to dense index
     */
    private Map<Integer, Integer> buildIdMap(int[] ids) {
        Map<Integer, Integer> map = new HashMap<>(ids.length * 2);
        for (int i = 0; i < ids.length; i++) {
            map.put(ids[i], i);
        }
        return map;
    }

    /**
     * Rewrites the edge endpoint arrays in place, from original IDs to dense indices.
     * Endpoints that are not known nodes become -1.
     * @param src  the source of each edge, converted in place
     * @param dst  the target of each edge, converted in place
     * @param n  the number of nodes
     * @param map  the ID-to-index map, or null if IDs are already 0..n-1
     */
    private void convertToIndices(int[] src, int[] dst, int n, Map<Integer, Integer> map) {
        for (int i = 0; i < src.length; i++) {
            src[i] = lookup(src[i], n, map);
            dst[i] = lookup(dst[i], n, map);
        }
    }

    /**
     * Converts one original ID to its dense index.
     * @param id  the original node ID
     * @param n  the number of nodes
     * @param map  the ID-to-index map, or null if IDs are already 0 ton-1
     * @return int  the dense index, or -1 if the ID is not a known node
     */
    private int lookup(int id, int n, Map<Integer, Integer> map) {
        if (map == null) {
            return (id >= 0 && id < n) ? id : -1;
        }
        Integer index = map.get(id);
        return index == null ? -1 : index;
    }

    /**
     * Builds the CSR arrays offset, target, and weight from the edges from[i] -> to[i].
     * Edges that reference an unknown node (-1) are dropped.
     * @param n  the number of nodes
     * @param from  the source index of each edge
     * @param to  the target index of each edge
     * @param w  the weight of each edge
     * @param mirror  true to also store each edge in the opposite direction (undirected graphs)
     * @return int[][]  an array holding offset, target, and weight
     */
    private int[][] buildCsr(int n, int[] from, int[] to, int[] w, boolean mirror) {
        int[] offset = countDegrees(n, from, to, mirror);
        int[] target = new int[offset[n]];
        int[] weight = new int[offset[n]];
        int[] cursor = Arrays.copyOf(offset, n);
        for (int i = 0; i < from.length; i++) {
            if (from[i] < 0 || to[i] < 0) {
                continue;
            }
            place(cursor, target, weight, from[i], to[i], w[i]);
            if (mirror) {
                place(cursor, target, weight, to[i], from[i], w[i]);
            }
        }
        return new int[][]{offset, target, weight};
    }

    /**
     * Counts each node's edges, then turns the counts into start offsets using prefix sums.
     * @param n  the number of nodes
     * @param from  the source index of each edge
     * @param to  the target index of each edge
     * @param mirror  true to also count each edge under its target (undirected graphs)
     * @return int[]  the offset array, with n+1 entries; offset[n] is the total number of stored edges
     */
    private int[] countDegrees(int n, int[] from, int[] to, boolean mirror) {
        int[] offset = new int[n + 1];
        for (int i = 0; i < from.length; i++) {
            if (from[i] < 0 || to[i] < 0) {
                continue;
            }
            offset[from[i] + 1]++;
            if (mirror) {
                offset[to[i] + 1]++;
            }
        }
        for (int i = 0; i < n; i++) {
            offset[i + 1] += offset[i];
        }
        return offset;
    }

    /**
     * Writes one edge into node from's section of the CSR arrays, at the next free slot.
     * @param cursor  the next free slot for each node, advanced by one for node from
     * @param target  the CSR target array being filled
     * @param weight  the CSR weight array being filled
     * @param from  the node the edge leaves
     * @param to  the node the edge goes to
     * @param w  the edge's weight
     */
    private void place(int[] cursor, int[] target, int[] weight, int from, int to, int w) {
        int slot = cursor[from]++;
        target[slot] = to;
        weight[slot] = w;
    }
}
