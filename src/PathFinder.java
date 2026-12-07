/**
 * Entry point for path queries. Holds the graph's preprocessed data and decides how each
 * query is answered.
 * This search make some accuracy tradeoffs for efficiency:
 * 1. Nodes in different components answer no path instantly.
 * 2. Run a bidirectional Dijkstra, capped at settleCap settled nodes.
 * Most queries finish  under the cap and get the true shortest path.
 * If the cap is hit, build source to nearest landmark to nearest landmark of the target
 * to target, and return it or the best direct path found so far, whichever is shorter.
 * If no landmark route exists either, force the exact search to finish.
 */
final class PathFinder {
    /**
     * Using a settle cap allows the search to spend enough time searching for an exact route without hogging too much from
     * the rest of the search. We use the fallbacks of landmark routes and known direct routes if settle cap wasn't reached
     */
    static final int DEFAULT_SETTLE_CAP = 250_000;
    private final Components components;
    private final BidirectionalDijkstra search;
    private final Landmarks landmarks;
    private final int settleCap;


    /**
     * instantiates preprocessing
     * @param graph  the input graph
     * @param deadlineNanos  the deadline by which landmark preprocessing must stop
     */
    PathFinder(Graph graph, long deadlineNanos) {
        this(graph, DEFAULT_SETTLE_CAP, deadlineNanos);
    }
    /**
     * Labels components, computes landmarks, computes routes between landmarks, stores landmark routes, creates bidirectional search, etc....
     * this is all just preprocessing
     * @param graph the input graph
     * @param settleCap the cap on settled nodes for each search
     * @param deadlineNanos the deadline for computing landmarks, set lower than 60s because
     * of the rest of the precomputation
     */
    PathFinder(Graph graph, int settleCap, long deadlineNanos) {
        this.settleCap = settleCap;
        this.components = new Components(graph);
        this.search = new BidirectionalDijkstra(graph);
        this.landmarks = new Landmarks(graph, components, settleCap);
        landmarks.computeRoutes(search, deadlineNanos);
        search.trackLandmarks(landmarks);
    }

    /**
     * returns the best path found between two node indices. Checks for component match first. Then, it runs a search between the source and the target
     * using the settleCap. If the cap is hit, the condition evaluates to false, and we use the fallBack instead to find a path. Otherwise, it returns the
     * exact shortest path.
     * @param source  the graph index of the node the path starts at
     * @param target  the graph index of the node the path ends at
     * @return PathResult  the path found, marked exact or estimate, or a "no path" result
     */
    PathResult findPath(int source, int target) {
        if (!components.sameComponent(source, target)) {
            return PathResult.noPath(0);
        }
        if (search.search(source, target, settleCap)) {
            return search.bestResult();
        }
        return fallBack();
    }

    /**
     * if the limit on settled nodes for the exact search has hit its limit, then this method returns the better
     * of the two results between the shortest known direct path or the current landMarks path. If there is no landmark route,
     * and there is no direct path, then the search is forced to finish past the practical cap.
     * @return PathResult  the best found path in order of priority with exact -> better between landMark route and known direct -> force finish search
     */
    private PathResult fallBack() {
        PathResult viaLandmarks = landmarkRoute();
        // Reaching the landmarks may have improved the direct path or even proved it optimal.
        PathResult direct = search.bestResult();
        if (direct.exact()) {
            return direct;
        }
        PathResult shorter = shorterOf(viaLandmarks, direct);
        if (shorter != null) {
            return shorter;
        }
        search.finish();
        return search.bestResult();
    }


    /**
     * Calculates the shortest landmark route, only if the source search has found a landmark,
     * the target search has found a landmark, and the landmarks have a route to each other
     * @return PathResult  the shortest landmark route, or null if none found
     */
    private PathResult landmarkRoute() {
        int from = search.forwardLandmark();
        int to = search.backwardLandmark();
        if (from < 0 || to < 0 || !landmarks.hasRoute(from, to)) {
            return null;
        }
        long length = search.distanceFromSource(from)
                + landmarks.routeLength(from, to)
                + search.distanceToTarget(to);
        int[] path = PathUtils.join(search.pathFromSource(from),
                landmarks.route(from, to), search.pathToTarget(to));
        return new PathResult(length, path, search.settledCount(), false);
    }

    /**
     * returns either the PathResult a or the PathResult b, depending on which path is shorter. used
     * with a as a candidate landmark path, and b as a candidate direct path that hasn't been finalized
     * as exact
     * PathResult a may be null if no landmark path was found. In this case, if b is usable, that
     * path is returned.
     * @param a in practice, the landmark path
     * @param b in practice, a direct path
     * @return PathResult the shorter path of the two, or null if neither exist
     */
    private static PathResult shorterOf(PathResult a, PathResult b) {
        boolean aUsable = a != null && a.found();
        if (!b.found()) {
            return aUsable ? a : null;
        }
        return (aUsable && a.distance() < b.distance()) ? a : b;
    }

    /**
     * returns the number of connected components found during preprocessing
     * @return int  the total count of components
     */
    int componentCount() {
        return components.count();
    }

    /**
     * returns the number of landmarks currently in use (whose paths were calculated)
     * @return int  the total count of landmarks
     */
    int landmarkCount() {
        return landmarks.count();
    }

    /**
     * returns how many landmarks the goal was for the current graph
     * @return int  the target for landmarks
     */
    int landmarkTarget() {
        return landmarks.targetCount();
    }

    /**
     * returns the cap for settled nodes
     * @return int  the settleCap
     */
    int settleCap() {
        return settleCap;
    }
}
