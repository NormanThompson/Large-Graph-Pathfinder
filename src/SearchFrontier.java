import java.util.Arrays;

/**
 * This class stores the state and contains operations for one side of the Dijkstra search. Contains current best distances to nodes
 * , status of each node as settled or unsettled, status of each node as seen or unseen, parents of each node (backtraceable as path),
 * number of settled nodes, capability to reach and relax, etc.... Uses an instance of minHeap to pull out and settle the closest unsettled node.
 */
final class SearchFrontier {
    static final long INFINITY = Long.MAX_VALUE / 4;
    final Graph graph;
    private final long[] dist;
    private final int[] parent;
    private final int[] seenStamp;
    private final int[] settledStamp;
    private final MinHeap heap = new MinHeap();
    private int stamp;
    private int settledCount;
    private Landmarks landmarks;
    private int firstLandmark = -1;

    /**
     * searchFrontier constructor that takes in a graph as input, setting up distances array, parent array, and stamp arrays.
     * @param graph  the graph this side searches (the reverse graph for a backward search)
     */
    SearchFrontier(Graph graph) {
        this.graph = graph;
        int n = graph.nodeCount;
        dist = new long[n];
        parent = new int[n];
        seenStamp = new int[n];
        settledStamp = new int[n];
    }

    /**
     * records landmarks
     * @param landmarks  the landmarks to watch for while settling nodes
     */
    void trackLandmarks(Landmarks landmarks) {
        this.landmarks = landmarks;
    }

    /**
     * starts a new search from source, resetting the firstLandmark, settledCount, heap, and stamps.
     * @param source  the source of the search.
     */
    void reset(int source) {
        advanceStamp();
        heap.clear();
        settledCount = 0;
        firstLandmark = -1;
        reach(source, 0, -1);
    }

    /**
     * Moves to a fresh stamp to mark rows, clearing the stamp entirely to prevent overflow.
     */
    private void advanceStamp() {
        if (stamp == Integer.MAX_VALUE) {
            Arrays.fill(seenStamp, 0);
            Arrays.fill(settledStamp, 0);
            stamp = 0;
        }
        stamp++;
    }

    /**
     * finds the smallest distance among unsettled nodes, or infinity if none remain. removes settled nodes from queue before doing this,
     * as nodes may be pushed multiple times as their best distance increases
     * @return long  the distance of the closest unsettled node, or infinity if there are no unsettled nodes remaining
     */
    long minKey() {
        while (!heap.isEmpty() && isSettled(heap.peekNode())) {
            heap.pop();
        }
        return heap.isEmpty() ? INFINITY : heap.peekKey();
    }

    /**
     * pops the closest unsettled node, marks it as settled, and marks it as firstLandmark if it is one.
     * @return int  the node id of the settled node
     */
    int settleNext() {
        int node = heap.peekNode();
        heap.pop();
        settledStamp[node] = stamp;
        settledCount++;
        if (firstLandmark < 0 && landmarks != null && landmarks.contains(node)) {
            firstLandmark = node;
        }
        return node;
    }

    /**
     * returns the first landmark if one has been reached, or -1 if no landmark has been reached yet
     * @return int  the node id of the landmark
     */
    int firstLandmark() {
        return firstLandmark;
    }

    /**
     * Relaxes an edge of a node. Node is the node being relaxed, from is the point we are checking from.
     * @param node  the node being relaxed
     * @param d the new distance
     * @param from the candidate parent node
     */
    void relax(int node, long d, int from) {
        if (d < distanceTo(node)) {
            reach(node, d, from);
        }
    }

    /**
     * records a new best distance for a node and queues it.
     * @param node the node we are recording a distance for
     * @param d the new shortest distance
     * @param from  the new parent node for the node we are recording a new distance for.
     */
    private void reach(int node, long d, int from) {
        seenStamp[node] = stamp;
        dist[node] = d;
        parent[node] = from;
        heap.push(node, d);
    }

    /**
     * Returns the best known distance to a node if it has been seen. If not, it returns infinity
     * @param node the query node we are checking the distance to
     * @return long  the distance to the query node
     */
    long distanceTo(int node) {
        return seenStamp[node] == stamp ? dist[node] : INFINITY;
    }

    /**
     * Calculates the path from the origin to the query node, using the shortest calculated distance so far.
     * @param node  the node we are trying to find the path to
     * @return int[]  the path to the query node
     */
    int[] pathFromOrigin(int node) {
        int length = 0;
        for (int v = node; v >= 0; v = parent[v]) {
            length++;
        }
        int[] path = new int[length];
        for (int v = node; v >= 0; v = parent[v]) {
            path[--length] = v;
        }
        return path;
    }
    /**
     * Answers whether or not the query node has been settled
     * @param node  the node we are checking the status of
     * @return boolean  true if node has been settled, false if not
     */
    boolean isSettled(int node) {
        return settledStamp[node] == stamp;
    }

    /**
     * returns the number of nodes that have been settled in the current search
     * @return int  the number of settled nodes
     */
    int settledCount() {
        return settledCount;
    }
}
