import java.io.IOException;
import java.io.InputStream;

/**
 * A minimal streaming JSON tokenizer. It reads the input through a fixed 64 KB buffer and
 * exposes just enough operations (expect, readString, readInt, skipValue, etc...) for
 * GraphLoader to walk the file without building a full JSON tree in memory.
 */
final class JsonScanner {
    /**
     * The underlying input stream the file is read from.
     */
    private final InputStream in;
    /**
     * Read buffer (64 KB); bytes buffer[pos..len-1] have not been consumed yet.
     */
    private final byte[] buffer = new byte[1 << 16];
    /**
     * Index of the next unread byte in the buffer.
     */
    private int pos;
    /**
     * Number of valid bytes currently in the buffer.
     */
    private int len;

    /**
     * Creates a scanner over the given stream. Buffering is handled internally.
     * @param in  the stream to read the JSON from
     */
    JsonScanner(InputStream in) {
        this.in = in;
    }

    /**
     * Reads one byte, refilling the buffer from the stream when it runs out.
     * The 0xFF mask matters: since bytes are signed, so without it the byte 0xFF would read
     * as -1 and be mistaken for the end of input.
     * @return int  the byte as 0..255, or -1 at the end of input
     * @throws IOException  if the stream cannot be read
     */
    private int read() throws IOException {
        if (pos == len) {
            len = in.read(buffer, 0, buffer.length);
            pos = 0;
            if (len <= 0) {
                len = 0;
                return -1;
            }
        }
        return buffer[pos++] & 0xFF;
    }

    /**
     * Skips whitespace and looks at the next byte without consuming it.
     * @return int  the next non-whitespace byte, or -1 at the end of input
     * @throws IOException  if the stream cannot be read
     */
    private int peek() throws IOException {
        int c;
        do {
            c = read();
        } while (c == ' ' || c == '\n' || c == '\r' || c == '\t');
        if (c != -1) {
            pos--; // safe: read() just advanced pos by one
        }
        return c;
    }

    /**
     * Consumes the next non-whitespace character, which must be the expected one.
     * @param expected  the character that must come next
     * @throws IOException  if a different character (or the end of the file) comes next
     */
    void expect(char expected) throws IOException {
        int c = peek();
        if (c != expected) {
            throw new IOException("Malformed JSON: expected '" + expected + "' but found "
                    + (c == -1 ? "end of file" : "'" + (char) c + "'"));
        }
        pos++;
    }

    /**
     * Consumes the next non-whitespace character only if it matches.
     * @param c  the character to look for
     * @return boolean  true if the character matched and was consumed, false otherwise
     * @throws IOException  if the stream cannot be read
     */
    boolean tryConsume(char c) throws IOException {
        if (peek() == c) {
            pos++;
            return true;
        }
        return false;
    }

    /**
     * Reads a quoted string. Escape sequences are kept as the escaped character
     * (for example \" becomes ").
     * @return String  the text between the quotes
     * @throws IOException  if the next value is not a string or the stream cannot be read
     */
    String readString() throws IOException {
        expect('"');
        StringBuilder sb = new StringBuilder();
        int c = read();
        while (c != '"' && c != -1) {
            if (c == '\\') {
                c = read();
            }
            sb.append((char) c);
            c = read();
        }
        return sb.toString();
    }

    /**
     * Reads a number as an int. Any fractional or exponent part is skipped (truncating),
     * so a weight written as 93.0 still parses as 93.
     * @return int  the number's whole-number part
     * @throws IOException  if the stream cannot be read
     */
    int readInt() throws IOException {
        int c = peek();
        boolean negative = (c == '-');
        if (negative) {
            read();
        }
        int value = 0;
        c = read();
        while (c >= '0' && c <= '9') {
            value = value * 10 + (c - '0');
            c = read();
        }
        while (c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-' || (c >= '0' && c <= '9')) {
            c = read();
        }
        if (c != -1) {
            pos--;
        }
        return negative ? -value : value;
    }

    /**
     * Reads a JSON boolean literal (true or false).
     * @return boolean  the value read
     * @throws IOException  if the stream cannot be read
     */
    boolean readBool() throws IOException {
        boolean value = (peek() == 't');
        skipLiteral();
        return value;
    }

    /**
     * Skips over any JSON value (string, number, literal, object, or array) without storing it.
     * @throws IOException  if the stream cannot be read
     */
    void skipValue() throws IOException {
        int c = peek();
        if (c == '"') {
            readString();
        } else if (c == '{' || c == '[') {
            skipContainer();
        } else {
            skipLiteral();
        }
    }

    /**
     * Skips a whole object or array, tracking how deeply nested it is and ignoring
     * brackets that appear inside strings.
     * @throws IOException  if the stream cannot be read
     */
    private void skipContainer() throws IOException {
        int depth = 0;
        do {
            int c = peek();
            if (c == '"') {
                readString();
                continue;
            }
            pos++;
            if (c == '{' || c == '[') {
                depth++;
            } else if (c == '}' || c == ']') {
                depth--;
            }
        } while (depth > 0);
    }

    /**
     * Skips a bare literal such as a number, true, false, or null, stopping before the
     * comma, brace, bracket, or whitespace that ends it.
     * @throws IOException  if the stream cannot be read
     */
    private void skipLiteral() throws IOException {
        int c = read();
        while (c != -1 && c != ',' && c != '}' && c != ']' && c > ' ') {
            c = read();
        }
        if (c != -1) {
            pos--;
        }
    }

}
