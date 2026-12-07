import java.util.Arrays;

/**
 * A growable list of primitive ints. Used while parsing so that millions of values can be
 * collected without boxing each one into an Integer object.
 */
final class IntList {
    private int[] data = new int[1024];
    private int size;

    /**
     * adds a value to the data array. doubles in size if the array is full
     * @param value  the value being added
     */
    void add(int value) {
        if (size == data.length) {
            data = Arrays.copyOf(data, size * 2);
        }
        data[size++] = value;
    }

    /**
     * returns the number of values currently stored
     * @return  the number of values stored
     */
    int size() {
        return size;
    }

    /**
     * trims and returns the current data array, removing empty elements at the end.
     * @return  the array copy
     */
    int[] toArray() {
        return Arrays.copyOf(data, size);
    }
}
