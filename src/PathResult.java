/**
 * The answer to one path query. contains information about the path
 *
 * @param distance     total weight of the path, or SearchFrontier.INFINITY if none was found
 * @param path         dense node indices from source to target (empty if none was found)
 * @param settledNodes how many nodes the search settled
 * @param exact        true if this is guaranteed to be a shortest path (or, when no path
 *                     was found, that none exists); false for a landmark path
 */
record PathResult(long distance, int[] path, int settledNodes, boolean exact) {

    /**
     * returns a result stating the target can't be reached from source
     * @param settledNodes  number of nodes settled in the search
     * @return PathResult  the PathResult with infinite distance, no path
     */
    static PathResult noPath(int settledNodes) {
        return new PathResult(SearchFrontier.INFINITY, new int[0], settledNodes, true);
    }

    /**
     * returns true if a path was found, and false if not
     * @return boolean  true if found path, false if not
     */
    boolean found() {
        return path.length > 0;
    }

    /**
     * returms the number of edges on the path
     * @return int  the number of edges traversed on the path
     */
    int hops() {
        return Math.max(0, path.length - 1);
    }
}
