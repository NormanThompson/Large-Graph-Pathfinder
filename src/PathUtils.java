/**
 * This class features some small helpers for paths stored as arrays of node indices.
 */
final class PathUtils {
    private PathUtils() {
    }



    /**
     * Joins paths end to end to create one large path. takes any
     * number of int[] as input, then joins their paths together,
     * taking each element in each array, using each leg, starting at their second
     * position, into the full path, starting at the next position (starting at 1 and then
     * leg.length), and copying over leg.length - 1 entries. path[0] is taken from legs[0][0] manually,
     * as the first entry in each array is removed since that comes from the last entry in the previous
     * array. So join([1, 3, 9], [9, 4, 2]) would first calculate the length of the joined array as 1 + 2 + 2 = 5,
     * would set path[0] = legs[0][0] = 1, and would then copy over path[1] = 3, path[2] = 9. next would then become 3,
     * and we would do path[3] = 4, path[4] = 2, finishing the path. It's worth noting that when calling this method,
     * each int[] consecutive input must end with the first node of the next array, so [1, 3, 9] joins with [9, 3, 2] as [1, 3, 9, 2]
     * @param legs  the arrays to be joined together
     * @return int[]  the joined path
     */
    static int[] join(int[]... legs) {
        int length = 1;
        for (int[] leg : legs) {
            length += leg.length - 1;
        }
        int[] path = new int[length];
        path[0] = legs[0][0];
        int next = 1;
        for (int[] leg : legs) {
            System.arraycopy(leg, 1, path, next, leg.length - 1);
            next += leg.length - 1;
        }
        return path;
    }

    /**
     * returns a new array with the path reversed
     * @param path  the path to be reversed
     * @return int[]  the reversed path
     */
    static int[] reversed(int[] path) {
        int[] result = new int[path.length];
        for (int i = 0; i < path.length; i++) {
            result[i] = path[path.length - 1 - i];
        }
        return result;
    }
}
