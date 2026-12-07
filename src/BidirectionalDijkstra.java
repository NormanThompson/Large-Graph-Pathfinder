
/**
 * Bidirectional dijkstra implementation that runs dijkstra's forward from a source node and backwards from the target node.
 * We record the meeting nodes as we go and update the best known paths until any alterations to the path would be worse, at which point we
 * finalize the path as the exact best path. Implements possibilities for uncapped and capped searches, with potential to search all available
 * nodes, as well as to cap the search to a smaller number of settled nodes. If the exact best path is found, we return as such. If no best path is found,
 * the field in the bestResult  PathResult return will be false, as which point approximation can be used instead (not found in this class). I chose to use
 * bidirectional disjkstra here, as one instance of dijkstra's takes much more work than two of half the radius.
 */
final class BidirectionalDijkstra {
    private final SearchFrontier forward;
    private final SearchFrontier backward;
    private long best;
    private int meetingNode;

    /**
     * Creates a searcher for the graph that only allocates working arrays for each side one time
     * @param graph  the graph we are searching from
     */
    BidirectionalDijkstra(Graph graph) {
        forward = new SearchFrontier(graph);
        backward = new SearchFrontier(graph.reverse());
    }

    /**
     * tracks the first landmark each side runs into, in case we need to do an approximation
     * @param landmarks  the potential landmark node that we might end up marking as firstLandmark if it is.
     */
    void trackLandmarks(Landmarks landmarks) {
        forward.trackLandmarks(landmarks);
        backward.trackLandmarks(landmarks);
    }

    /**
     * searches for an exact path with no cap on settled nodes. Returns the best result path marked
     * as exact if it is exact.
     * @param source  the source node for the search
     * @param target  the target node for the search
     * @return  PathResult  the best resulting path found.
     */
    PathResult findPath(int source, int target) {
        search(source, target, Integer.MAX_VALUE);
        return bestResult();
    }

    /**
     * Starts a new search with a cap for settled nodes. handles searches where source and destination
     * are the same, too.
     * @param source  the source node for our search
     * @param target  the target node for our search
     * @param settleCap  the cap for settled nodes in total between the two sides
     * @return boolean true if best path is found, false if not
     */
    boolean search(int source, int target, int settleCap) {
        forward.reset(source);
        backward.reset(target);
        best = SearchFrontier.INFINITY;
        meetingNode = -1;
        if (source == target) {
            best = 0;
            meetingNode = source;
            return true;
        }
        return advance(settleCap);
    }


    /**
     * This just calls the search to advance until we know the shortest path guaranteed (if one exists).
     */
    void finish() {
        advance(Integer.MAX_VALUE);
    }

    /**
     * If we've found the exact path, then this will return true. forward.minkey is
     * the distance from the source to the closest unsettled node, and backward.minkey is the same,
     * so if the sum of those two distances is more than our current best known path, then continuing to settle nodes
     * cannot improve on that score, thus returning true, that the current best is the exact best path. Checking this
     * is necessary, as there is no guarantee that the first node both sides reach is the shortest path between source and destination,
     * as each side doesn't have information about the other side, only about its own expansion.
     * @return boolean true if we've found the exact best path or false if not
     */
    boolean isExact() {
        return forward.minKey() + backward.minKey() >= best;
    }

    /**
     * expands and settles nodes until the result is exact or we hit a cap on settled nodes
     * @param settleCap the cap on the number of nodes we reasonably will settle before giving up
     * @return boolean true if we find exact path, false if not
     */
    private boolean advance(int settleCap) {
        while (!isExact()) {
            if (settledCount() >= settleCap) {
                return false;
            }
            expandCloserSide();
        }
        return true;
    }

    /**
     * Expands only the side that has the closer unsettled node, keeping radius approximately the same to prevent
     * one side from expanding much faster than the other.
     */
    private void expandCloserSide() {
        if (forward.minKey() <= backward.minKey()) {
            expandNext(forward, backward);
        } else {
            expandNext(backward, forward);
        }
    }
    /**
     * Settles the closest unsettled node on source frontier and target frontier, relaxes the
     * settled node's edges
     * @param self  the frontier of the source side
     * @param other the frontier of the target side
     */
    private void expandNext(SearchFrontier self, SearchFrontier other) {
        int u = self.settleNext();
        long du = self.distanceTo(u);
        Graph g = self.graph;
        for (int e = g.offset[u]; e < g.offset[u + 1]; e++) {
            int v = g.target[e];
            self.relax(v, du + g.weight[e], u);
            considerMeeting(v, self.distanceTo(v) + other.distanceTo(v));
        }
    }
    /**
     * changes the best known meeting point between the source and target only if going through
     * that node gives a better distance.
     * @param node  the node we are considering
     * @param totalDistance  the distance to the node from the source + the node to the end
     */
    private void considerMeeting(int node, long totalDistance) {
        if (totalDistance < best) {
            best = totalDistance;
            meetingNode = node;
        }
    }

    // ------------------------------------------------- landmark fallback support

    /**
     * returns the landmark nearest to the source
     * @return int  the node number for the closest landmark to the source
     */
    int forwardLandmark() {
        return continueUntilLandmark(forward, backward);
    }

    /**
     * returns the closest landmark to target node (hence backwards)
     * @return int  the node number for the closest landmark to the target
     */
    int backwardLandmark() {
        return continueUntilLandmark(backward, forward);
    }

    /**
     * continues a search from the start node until it finds a landmark node to go through.
     * @param self the search frontier to expand from
     * @param other the search frontier of the target node. Using this here to compare the nodes
     * of self frontier with other in case they meet
     * @return int  the graph index of the nearest landmark, or -1 if self runs out of nodes first
     */
    private int continueUntilLandmark(SearchFrontier self, SearchFrontier other) {
        while (self.firstLandmark() < 0 && self.minKey() < SearchFrontier.INFINITY) {
            expandNext(self, other);
        }
        return self.firstLandmark();
    }

    /**
     * Returns the distance from the source to a node, as found by the forward search.
     * @param node  the node we are querying to find the distance to the source node
     * @return long  the shortest distance from the source node to the query node
     */
    long distanceFromSource(int node) {
        return forward.distanceTo(node);
    }

    /**
     * Returns the distance from a node to the target, as found by the backward search.
     * @param node  the node we are querying to find the distance to the target node
     * @return long  the shortest distance from the given settled node to the target node
     */
    long distanceToTarget(int node) {
        return backward.distanceTo(node);
    }

    /**
     * Returns the path the forward search found from the source to a node.
     * @param node  the node at the midpoint between the two searches, or a landmark the forward search reached
     * @return int[]  the path from the start node to the given node as an array
     */
    int[] pathFromSource(int node) {
        return forward.pathFromOrigin(node);
    }

    /**
     * Returns the path the backward search found from a node to the target.
     * @param node  the node at the midpoint between the two searches, or a landmark the backward search reached
     * @return int[]  the path from the given node to the target node, using the backwards
     * path and reversing it
     */
    int[] pathToTarget(int node) {
        return PathUtils.reversed(backward.pathFromOrigin(node));
    }

    /**
     * returns the number of nodes settled during the search so far, from either direction
     * @return int the number of settled nodes from the frontier in the current search
     */
    int settledCount() {

        return forward.settledCount() + backward.settledCount();
    }

    /**
     * returns the best path found for the search. If the path is the exact best path, then
     * it is marked as such.
     * @return PathResult  the best path found
     */
    PathResult bestResult() {
        boolean exact = isExact();
        if (meetingNode < 0) {
            return new PathResult(SearchFrontier.INFINITY, new int[0], settledCount(), exact);
        }
        int[] path = PathUtils.join(pathFromSource(meetingNode), pathToTarget(meetingNode));
        return new PathResult(best, path, settledCount(), exact);
    }
}
