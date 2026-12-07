import java.util.Arrays;

/**
 * A binary min-heap of (key, node) pairs, stored in two parallel primitive arrays.
 * It has no decrease-key operation. Instead, a node whose distance improves is simply
 * pushed again, and the outdated copy is skipped when it reaches the top
 */
final class MinHeap {
    /**
     *  Priority of each entry; keys[0] is always the smallest.
     */
    private long[] keys = new long[1024];
    /**
     * Node stored in each entry, parallel to keys.
     */
    private int[] nodes = new int[1024];
    /**
     * Number of entries in the heap.
     */
    private int size;

    /**
     * Removes every entry from the heap
     */
    void clear() {
        size = 0;
    }

    /**
     * Returns true if the heap is empty
     * @return boolean  true if the heap has no entries, false otherwise
     */
    boolean isEmpty() {
        return size == 0;
    }

    /**
     *  Returns the smallest key. Only valid when the heap is not empty.
     * @return long  the smallest key in the heap
     */
    long peekKey() {
        return keys[0];
    }

    /**
     *  Returns the node with the smallest key. Only valid when the heap is not empty.
     * @return int  the node stored with the smallest key
     */
    int peekNode() {
        return nodes[0];
    }

    /**
     * Adds a node with the given key, growing the arrays if they are full.
     * @param node  the node to add
     * @param key  the node's priority (its tentative distance)
     */
    void push(int node, long key) {
        if (size == keys.length) {
            keys = Arrays.copyOf(keys, size * 2);
            nodes = Arrays.copyOf(nodes, size * 2);
        }
        siftUp(size, node, key);
        size++;
    }

    /**
     * Removes the entry with the smallest key, used for settling nodes
     */
    void pop() {
        size--;
        if (size > 0) {
            siftDown(0, nodes[size], keys[size]);
        }
    }

    /**
     * Places (node, key) at index i or above, moving larger parents down until order holds.
     * @param i  the index to start from (the new last slot when pushing)
     * @param node  the node being placed
     * @param key  the node's key
     */
    private void siftUp(int i, int node, long key) {
        while (i > 0) {
            int parent = (i - 1) >>> 1;
            if (keys[parent] <= key) {
                break;
            }
            set(i, nodes[parent], keys[parent]);
            i = parent;
        }
        set(i, node, key);
    }

    /**
     * Places (node, key) at index i or below, moving smaller children up until order holds.
     * @param i  the index to start from (the root when popping)
     * @param node  the node being placed
     * @param key  the node's key
     */
    private void siftDown(int i, int node, long key) {
        int half = size >>> 1; // indices below this have at least one child
        while (i < half) {
            int child = smallerChild(i);
            if (key <= keys[child]) {
                break;
            }
            set(i, nodes[child], keys[child]);
            i = child;
        }
        set(i, node, key);
    }

    /**
     * Returns the index of the smaller child of i (i must have at least one child).
     * @param i  the index of the parent entry
     * @return int  the index of whichever child has the smaller key
     */
    private int smallerChild(int i) {
        int left = 2 * i + 1;
        int right = left + 1;
        return (right < size && keys[right] < keys[left]) ? right : left;
    }

    /**
     * Writes one entry at index i.
     * @param i  the index to write to
     * @param node  the node to store
     * @param key  the node's key
     */
    private void set(int i, int node, long key) {
        nodes[i] = node;
        keys[i] = key;
    }
}
