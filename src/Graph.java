import java.util.Map;

/**
 * A weighted graph stored in compressed sparse row form
 * The entries for node i are target[offset[i]] to target[offset[i+1]-1], with matching
 * weights in weight[]. Nodes are dense indices 0 to
 * Undirected edges are stored in both directions; directed edges only under their source.
 */
final class Graph {
    final int nodeCount;
    final boolean directed;
    final int[] offset;
    final int[] target;
    final int[] weight;
    private final Map<Integer, Integer> idToIndex;
    private Graph reverse;

    /**
     * Creates a graph from CSR arrays as int
     *
     * @param nodeCount   number of nodes
     * @param directed    whether edges are one-way or not
     * @param csr         an array of arrays holding offset, target, and weight
     * @param idToIndex   map from original ID to dense index, or null if IDs are 0 to n-1 since those are just the same.
     */
    Graph(int nodeCount, boolean directed, int[][] csr, Map<Integer, Integer> idToIndex) {
        this.nodeCount = nodeCount;
        this.directed = directed;
        this.offset = csr[0];
        this.target = csr[1];
        this.weight = csr[2];
        this.idToIndex = idToIndex;
        this.reverse = directed ? null : this;
    }

    /**
     * sets the reverse in this class to the input graph
     * @param reverse the graph to set as reversed
     */
    void setReverse(Graph reverse) {
        this.reverse = reverse;
    }

    /**
     * returns reversed graph with all of the edges flipped, for searching backwards from a node such as the second
     * half of the bidirectional Dijkstra search for directed graphs.
     * @return Graph  the reversed graph
     */
    Graph reverse() {
        return reverse;
    }

    /**
     * returns the index for a node's original ID, or -1 if the ID isn't in the graph
     * @param id  the id of the node we are looking for in the converted graph
     * @return int  the index of the node in the graph
     */
    int indexOf(int id) {
        if (idToIndex == null) {
            return (id >= 0 && id < nodeCount) ? id : -1;
        }
        Integer index = idToIndex.get(id);
        return index == null ? -1 : index;
    }

    /**
     * returns the number of edges: length if directed, length/2 if not, because of double listings.
     * @return int  the total edge count for the graph
     */
    int edgeCount() {
        return directed ? target.length : target.length / 2;
    }
}