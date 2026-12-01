import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small dependency-free JSON reader/writer for the limited AI REST payloads. */
final class JsonMini {
    private JsonMini() { }

    static String quote(String s) {
        if (s == null) return "null";
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 32) out.append(String.format("\\u%04x", (int)c));
                    else out.append(c);
                }
            }
        }
        return out.append('"').toString();
    }

    static Object parse(String text) {
        if (text == null || text.length() > 1_000_000)
            throw new IllegalArgumentException("Invalid or oversized AI response");
        Parser parser = new Parser(text);
        Object result = parser.value(0);
        parser.spaces();
        if (parser.pos != text.length()) throw new IllegalArgumentException("Trailing JSON content");
        return result;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> object(Object v) {
        if (!(v instanceof Map<?, ?>)) return Map.of();
        return (Map<String, Object>) v;
    }

    @SuppressWarnings("unchecked")
    static List<Object> array(Object v) {
        if (!(v instanceof List<?>)) return List.of();
        return (List<Object>) v;
    }

    static String string(Object v) { return v instanceof String s ? s : null; }

    private static class Parser {
        private final String s;
        private int pos;
        Parser(String s) { this.s = s; }
        void spaces() { while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++; }
        char peek() { spaces(); if (pos >= s.length()) throw error("Unexpected end"); return s.charAt(pos); }
        RuntimeException error(String message) { return new IllegalArgumentException(message + " at " + pos); }
        void expect(char c) { if (peek() != c) throw error("Expected " + c); pos++; }

        Object value(int depth) {
            if (depth > 40) throw error("JSON is too deep");
            char c = peek();
            if (c == '"') return string();
            if (c == '{') {
                pos++;
                Map<String,Object> map = new LinkedHashMap<>();
                if (peek() == '}') { pos++; return map; }
                while (true) {
                    if (peek() != '"') throw error("Expected string key");
                    String key = string(); expect(':');
                    map.put(key, value(depth + 1));
                    char next = peek(); pos++;
                    if (next == '}') return map;
                    if (next != ',') throw error("Expected comma or object end");
                }
            }
            if (c == '[') {
                pos++;
                List<Object> list = new ArrayList<>();
                if (peek() == ']') { pos++; return list; }
                while (true) {
                    list.add(value(depth + 1));
                    char next = peek(); pos++;
                    if (next == ']') return list;
                    if (next != ',') throw error("Expected comma or array end");
                }
            }
            for (String literal : List.of("true", "false", "null")) {
                if (s.startsWith(literal, pos)) {
                    pos += literal.length();
                    return literal.equals("null") ? null : Boolean.valueOf(literal);
                }
            }
            int start = pos;
            while (pos < s.length() && "0123456789+-.eE".indexOf(s.charAt(pos)) >= 0) pos++;
            if (pos == start) throw error("Invalid JSON value");
            try { return new java.math.BigDecimal(s.substring(start, pos)); }
            catch (NumberFormatException e) { throw error("Invalid JSON number"); }
        }

        String string() {
            expect('"');
            StringBuilder out = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') return out.toString();
                if (c != '\\') { out.append(c); continue; }
                if (pos >= s.length()) throw error("Bad escape");
                char e = s.charAt(pos++);
                switch (e) {
                    case '"', '\\', '/' -> out.append(e);
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case 'b' -> out.append('\b');
                    case 'f' -> out.append('\f');
                    case 'u' -> {
                        if (pos + 4 > s.length()) throw error("Bad Unicode escape");
                        try { out.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16)); }
                        catch (NumberFormatException ex) { throw error("Bad Unicode escape"); }
                        pos += 4;
                    }
                    default -> throw error("Bad escape");
                }
            }
            throw error("Unterminated string");
        }
    }
}
