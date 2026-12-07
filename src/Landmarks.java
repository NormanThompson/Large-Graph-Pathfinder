import java.util.Arrays;

/**
 * A small set of well-connected "landmark" nodes plus the shortest route between every
 * pair of them, computed during preprocessing.
 *
 * If a query's search hits its work cap, the answer becomes source -> (landmark nearest the source)
 * -> (landmark nearest the target) -> target. the two outer legs come from the search's own trees,
 * and the middle leg is looked up here.
 *
 * Landmarks are chosen to be central (highest-degree nodes), since every fallback route
 * passes through them and a central node is a small detour for most pairs. They are kept
 * apart by marking nodes connected to landmarks as blocked as we add them. this way, they stay
 * spread out.
 *
 * How many landmarks: when a search hits the cap, each side has settled about cap/2 nodes.
 * With k landmarks among N nodes, a side settles roughly N/k nodes before meeting one.
 * Choosing k = LANDMARKS_PER_CAP * N / cap makes N/k = cap/8, so a landmark has usually
 * been found before the cap is hit, and if not, reaching one costs a small fraction of the
 * cap. Graphs too small for any search to hit the cap get no landmarks at all.
 */
final class Landmarks {
    /** Landmarks per cap's worth of nodes (the 8 in k = 8 * N / cap). */
    static final int LANDMARKS_PER_CAP = 8;
    /**
     * Upper limit on landmarks, bounding memory for the route table (k * k routes).
     * In practice the preprocessing deadline usually limits huge graphs first.
     */
    static final int MAX_LANDMARKS = 512;

    /** Components of the graph, used to skip route searches that cannot succeed. */
    private final Components components;
    /** Whether the graph is directed (routes A->B and B->A then differ). */
    private final boolean directed;
    /** Candidate landmark nodes in order of preference; the first {@code count} are in use. */
    private final int[] nodes;
    /** indexOf[v] = position of node v in {@code nodes} if it is an active landmark, else -1. */
    private final int[] indexOf;
    /** routes[i][j] = shortest path from landmark i to landmark j, or null if unreachable. */
    private final int[][][] routes;
    /** routeLengths[i][j] = total weight of routes[i][j] (INFINITY if unreachable). */
    private final long[][] routeLengths;
    /** Number of landmarks whose routes have been computed and are usable. */
    private int count;


    /**
     * chooses candidate landmarks for the graph. routes aren't computed until computeRoutes is called, so no
     * landmark is active yet
     * @param graph  the input graph
     * @param components  components for the graph
     * @param settleCap  the cap on settled nodes for a search
     */
    Landmarks(Graph graph, Components components, int settleCap) {
        this.components = components;
        this.directed = graph.directed;
        this.nodes = selectNodes(graph, components, settleCap);
        this.indexOf = new int[graph.nodeCount];
        Arrays.fill(indexOf, -1);
        this.routes = new int[nodes.length][nodes.length][];
        this.routeLengths = new long[nodes.length][nodes.length];
    }

    /**
     * calculates remaining landmark routes, connecting each new added landmark with all previous landmarks, and
     * then marking it as a landmark node
     * @param search  the search object completing the routes
     * @param deadlineNanos  the time we have total to complete the setup
     */
    void computeRoutes(BidirectionalDijkstra search, long deadlineNanos) {
        while (count < nodes.length && System.nanoTime() < deadlineNanos) {
            connectToEarlier(count, search);
            indexOf[nodes[count]] = count;
            count++;
        }
    }

    /**
     * Returns how many landmarks have their routes computed and are in use.
     * @return int  the number of active landmarks
     */
    int count() {
        return count;
    }

    /**
     * Returns how many landmarks were selected; count() is lower if time ran out before all were connected.
     * @return int  the target count for landmarks
     */
    int targetCount() {
        return nodes.length;
    }

    /**
     * returns true if the query node is an active landmark, false if not
     * @param v  the query node
     * @return boolean  true if the node at the given index is an active landmark, false if not
     */
    boolean contains(int v) {
        return indexOf[v] >= 0;
    }

    /**
     * returns true if a route exists from landmark node from to landmark node to
     * @param from  the source of the route
     * @param to  the destination of the route
     * @return boolean  true if a route exists, false if not
     */
    boolean hasRoute(int from, int to) {
        return routes[indexOf[from]][indexOf[to]] != null;
    }

    /**
     * returns the stored route between two landmark nodes
     * @param from  the index of the node that the landmark route starts at
     * @param to  the index of the node that the landmark route ends at
     * @return int[]  the route of the shortest path between them, or null if there is no route
     */
    int[] route(int from, int to) {
        return routes[indexOf[from]][indexOf[to]];
    }

    /**
     * returns the total route length of a stored route between index from and to using their graph indices
     * @param from  source index
     * @param to  destination index
     * @return long  the length of the route
     */
    long routeLength(int from, int to) {
        return routeLengths[indexOf[from]][indexOf[to]];
    }

    // ------------------------------------------------------------ route building


    /**
     * stores routes between landmark i and each landmark before it. Computes both way routes for directed graphs,
     * and mirrors the route for directed ones (same route is fastest)
     * @param i  the landmark id of the node to be connected
     * @param search  the search object used for computing routes
     */
    private void connectToEarlier(int i, BidirectionalDijkstra search) {
        store(i, i, new int[]{nodes[i]}, 0);
        for (int j = 0; j < i; j++) {
            computeRoute(i, j, search);
            if (directed) {
                computeRoute(j, i, search);
            } else {
                mirrorRoute(i, j);
            }
        }
    }

    /**
     * searches for the shortest route from landmark I to J using BidirectionalDijkstra, and stores it. If no
     * path exists, stores with a null path and infinite distance
     * @param i  source node
     * @param j  target node
     * @param search  the object completing the search
     */
    private void computeRoute(int i, int j, BidirectionalDijkstra search) {
        if (!components.sameComponent(nodes[i], nodes[j])) {
            store(i, j, null, SearchFrontier.INFINITY);
            return;
        }
        PathResult result = search.findPath(nodes[i], nodes[j]);
        store(i, j, result.found() ? result.path() : null, result.distance());
    }

    /**
     * stores the route of j to i instead of i to j, only used for undirected graphs
     * @param i  the starting source (ending dest)
     * @param j  the starting dest (ending src)
     */
    private void mirrorRoute(int i, int j) {
        int[] path = routes[i][j];
        store(j, i, path == null ? null : PathUtils.reversed(path), routeLengths[i][j]);
    }

    /**
     * records one route and its length, used for landmark paths
     * @param i the source node
     * @param j  the target node
     * @param path  the path from i to j
     * @param length the length of the path
     */
    private void store(int i, int j, int[] path, long length) {
        routes[i][j] = path;
        routeLengths[i][j] = length;
    }

    // --------------------------------------------------------- landmark selection


    /**
     * Picks the landmarks: works out how many are wanted and how many each component gets,
     * then walks nodes from highest degree down, taking a node if its component still needs
     * landmarks and it is not next to one already taken.
     * @param graph  the input graph
     * @param components  the components list
     * @param settleCap the cap on settled nodes
     * @return int[] the list of selected landmarks
     */
    private static int[] selectNodes(Graph graph, Components components, int settleCap) {
        long qualifyingNodes = qualifyingNodes(components, settleCap);
        int target = targetCount(qualifyingNodes, settleCap);
        if (target == 0) {
            return new int[0];
        }
        int[] quota = landmarkQuotas(components, settleCap, target, qualifyingNodes);
        boolean[] blocked = new boolean[graph.nodeCount];
        IntList chosen = new IntList();
        for (int v : nodesByDegreeDescending(graph)) {
            if (chosen.size() == target) {
                break;
            }
            int c = components.componentOf(v);
            if (quota[c] > 0 && !blocked[v]) {
                chosen.add(v);
                quota[c]--;
                blockNeighborhood(graph, v, blocked);
            }
        }
        return chosen.toArray();
    }

    /**
     * returns the total size of all components where a search could hit the SettleCap
     * @param components the list of components
     * @param settleCap  the cap for the search
     * @return  long the number of all qualifyingNodes in large component areas
     */
    private static long qualifyingNodes(Components components, int settleCap) {
        long total = 0;
        for (int c = 0; c < components.count(); c++) {
            if (needsLandmarks(components.sizeOf(c), settleCap)) {
                total += components.sizeOf(c);
            }
        }
        return total;
    }

    /**
     * Returns how many landmarks to aim for: LANDMARKS_PER_CAP * N / cap rounded up, where
     * N is the number of qualifying nodes, kept between 1 and MAX_LANDMARKS (0 if N is 0).
     * @param qualifyingNodes  the number of nodes among all components that are big enough to need landmarks
     * @param settleCap  the cap for settled nodes
     * @return int  the number of landmarks to aim for
     */
    private static int targetCount(long qualifyingNodes, int settleCap) {
        if (qualifyingNodes == 0) {
            return 0;
        }
        long wanted = (LANDMARKS_PER_CAP * qualifyingNodes + settleCap - 1) / settleCap;
        return (int) Math.min(MAX_LANDMARKS, Math.max(1, wanted));
    }

    /**
     * Decides how many landmarks each component gets
     * @param components  the list of components
     * @param settleCap  the settleCap for the search
     * @param target  total number of landmarks to aim for across the entire graph
     * @param qualifyingNodes the number of nodes in components that need landmarks
     * @return int[]  the number of landmarks for each component, indexed by component id (0 if it needs none)
     */
    private static int[] landmarkQuotas(Components components, int settleCap,
                                        int target, long qualifyingNodes) {
        int[] quota = new int[components.count()];
        for (int c = 0; c < components.count(); c++) {
            if (needsLandmarks(components.sizeOf(c), settleCap)) {
                double share = (double) target * components.sizeOf(c) / qualifyingNodes;
                quota[c] = (int) Math.max(1, Math.round(share));
            }
        }
        return quota;
    }

    /**
     * returns true if a search inside this component could reach the cap. The forward and backward searches both
     * settle at most component size nodes, so if those two searches combined are greater than the settleCap, then
     * we could certainly use a landmark (since we could run out of settled node space potentially).
     * @param componentSize  the number of elements in the given component
     * @param settleCap  the cap on our settled nodes
     * @return  boolean true if the search could reach the settled cap, false if not
     */
    private static boolean needsLandmarks(int componentSize, int settleCap) {
        return 2L * componentSize > settleCap;
    }

    /**
     * Marks a node and all its neighbors as unavailable for future landmarks so that landmarks stay spread out.
     * @param graph  the input graph
     * @param v  the node to be marked unavailable
     * @param blocked  the boolean marking nodes as blocked.
     */
    private static void blockNeighborhood(Graph graph, int v, boolean[] blocked) {
        blocked[v] = true;
        for (int e = graph.offset[v]; e < graph.offset[v + 1]; e++) {
            blocked[graph.target[e]] = true;
        }
    }

    /**
     * returns all nodes ordered from highest to lowest degree, using a counting sort
     * @param graph  the graph whose nodes are sorted
     * @return int[] the nodes sorted descending by degree
     */
    private static int[] nodesByDegreeDescending(Graph graph) {
        int n = graph.nodeCount;
        int maxDegree = 0;
        for (int v = 0; v < n; v++) {
            maxDegree = Math.max(maxDegree, degree(graph, v));
        }
        // start[d] = first output position for degree d; higher degrees come first
        int[] start = new int[maxDegree + 2];
        for (int v = 0; v < n; v++) {
            start[maxDegree - degree(graph, v) + 1]++;
        }
        for (int d = 1; d < start.length; d++) {
            start[d] += start[d - 1];
        }
        int[] order = new int[n];
        for (int v = 0; v < n; v++) {
            order[start[maxDegree - degree(graph, v)]++] = v;
        }
        return order;
    }

    /**
     * returns degree of a node
     * @param graph  the input graph
     * @param v  the node we are finding the degree of
     * @return int  the degree of the given node
     */
    private static int degree(Graph graph, int v) {
        return graph.offset[v + 1] - graph.offset[v];
    }
}
