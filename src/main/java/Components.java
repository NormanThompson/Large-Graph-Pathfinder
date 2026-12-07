import java.util.Arrays;

/**
 * The connected components of a graph: every node gets the id of the component it
 * belongs to, and each component's size is recorded.
 *
 * For a directed graph, edges are followed both ways, so these are weak components:
 * different labels prove no path exists, while equal labels only mean one might.
 */
final class Components {
    /**
     *  label[v] = id of the component containing node v (ids are 0, 1, 2, ...). If node 3 has id 2, then label[3] = 2.
     */
    private final int[] label;
    /**
     *  size[c] = number of nodes in component c. If the number of nodes in component 1 is 20, then size[1] = 20.
     */
    private final int[] size;

    /**
     * fills the components array with -1 to signify that no component has been marked for each node.
     * Then, iterates through the array, doing a BFS from each node that doesn't have a component to it and
     * giving the reached nodes the same component.
     * @param graph  the graph we are finding component sections for
     */
    Components(Graph graph) {
        label = new int[graph.nodeCount];
        Arrays.fill(label, -1);
        int[] queue = new int[graph.nodeCount];
        IntList sizes = new IntList();
        for (int start = 0; start < graph.nodeCount; start++) {
            if (label[start] < 0) {
                sizes.add(floodFill(graph, start, sizes.size(), queue));
            }
        }
        size = sizes.toArray();
    }


    /**
     * returns true of two nodes have the same component, false if not
     * @param a  the first node in the comparison
     * @param b  the second node in the comparison
     * @return boolean  true if node a and b share the same comp[onent, false if not
     */
    boolean sameComponent(int a, int b) {
        return label[a] == label[b];
    }

    /**
     * returns the component of node v
     * @param v  the node we are searching for the component of
     * @return int  the component of node v
     */
    int componentOf(int v) {
        return label[v];
    }

    /**
     * returns the number of nodes that share component c
     * @param c  the component we are looking for the size of
     * @return int  the size of component c
     */
    int sizeOf(int c) {
        return size[c];
    }

    /**
     * returns the number of components in the graph
     * @return int  the number of components
     */
    int count() {
        return size.length;
    }


    /**
     * Starts at a node and expands through its edges, giving all nodes around it its component
     * id. Begins by taking the component id and adding it to the label array at the location of
     * the start node. Then, uses a queue array to keep track of what nodes we haven't looked at.
     * Every time we look at a node in the list, we add its neighbors to the end of the list, so that we
     * can grab their neighbors and look at them later. At each iteration, we check the neighbors
     * of the current node, and add them to the queue.
     * @param graph  the graph being labelled
     * @param start  the unlabelled node to start the flood fill from
     * @param id  the component id to give every node reached
     * @param queue  scratch array used as the BFS queue, reused between calls
     * @return int  the number of nodes labelled, which is the size of the component
     */
    private int floodFill(Graph graph, int start, int id, int[] queue) {
        int head = 0;
        int tail = 0;
        label[start] = id;
        queue[tail++] = start;
        while (head < tail) {
            int u = queue[head++];
            tail = enqueueUnlabelled(graph, u, id, queue, tail);
            if (graph.directed) {
                tail = enqueueUnlabelled(graph.reverse(), u, id, queue, tail);
            }
        }
        return tail;
    }

    /**
     * labels and enqueues the neighbors of node u, finding all neighbors of u
     * that haven't been labeled yet, labeling them, and adding them to the queue to
     * check their neighbors later
     * @param g the graph we are searching in
     * @param u the node we are checking the neighbors of
     * @param id the component of node u
     * @param queue  the queue we are modifying
     * @param tail  the start position to add new nodes to the queue
     * @return int  the end of the queue where new nodes are to be added
     */
    private int enqueueUnlabelled(Graph g, int u, int id, int[] queue, int tail) {
        for (int e = g.offset[u]; e < g.offset[u + 1]; e++) {
            int v = g.target[e];
            if (label[v] < 0) {
                label[v] = id;
                queue[tail++] = v;
            }
        }
        return tail;
    }
}
