package Common.http;

import java.lang.reflect.Constructor;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JsonUtil {

    private JsonUtil() {
    }

    public static <T> T fromJson(String json, Class<T> type) {
        try {
            return convert(new Parser(json).parse(), type);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("JSON invalido", exception);
        }
    }

    public static byte[] toJsonBytes(Object payload) {
        return stringify(payload).getBytes(StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    private static <T> T convert(Object value, Class<T> type) {
        if (value == null) {
            return null;
        }
        if (type == Object.class || type.isInstance(value)) {
            return (T) value;
        }
        if (type == String.class) {
            return (T) String.valueOf(value);
        }
        if (type == int.class || type == Integer.class) {
            return (T) Integer.valueOf(((Number) value).intValue());
        }
        if (type == long.class || type == Long.class) {
            return (T) Long.valueOf(((Number) value).longValue());
        }
        if (type == double.class || type == Double.class) {
            return (T) Double.valueOf(((Number) value).doubleValue());
        }
        if (type == boolean.class || type == Boolean.class) {
            return (T) value;
        }
        if (Map.class.isAssignableFrom(type) && value instanceof Map<?, ?>) {
            return (T) value;
        }
        if (!type.isRecord() || !(value instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("Tipo JSON nao suportado: " + type.getName());
        }

        try {
            RecordComponent[] components = type.getRecordComponents();
            Class<?>[] parameterTypes = new Class<?>[components.length];
            Object[] arguments = new Object[components.length];
            for (int i = 0; i < components.length; i++) {
                RecordComponent component = components[i];
                parameterTypes[i] = component.getType();
                arguments[i] = convertValue(map.get(component.getName()), component.getType(), component.getGenericType());
            }
            Constructor<T> constructor = type.getDeclaredConstructor(parameterTypes);
            return constructor.newInstance(arguments);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalArgumentException("Falha ao mapear JSON para " + type.getName(), exception);
        }
    }

    private static Object convertValue(Object value, Class<?> type, Type genericType) {
        if (value == null) {
            return null;
        }
        if (List.class.isAssignableFrom(type) && value instanceof List<?> values) {
            List<Object> converted = new ArrayList<>();
            Class<?> itemType = Object.class;
            if (genericType instanceof ParameterizedType parameterized
                    && parameterized.getActualTypeArguments()[0] instanceof Class<?> actualType) {
                itemType = actualType;
            }
            for (Object item : values) {
                converted.add(convert(item, itemType));
            }
            return converted;
        }
        return convert(value, type);
    }

    private static String stringify(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String text) {
            return "\"" + escape(text) + "\"";
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof Map<?, ?> map) {
            StringBuilder json = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) {
                    json.append(',');
                }
                first = false;
                json.append(stringify(String.valueOf(entry.getKey()))).append(':').append(stringify(entry.getValue()));
            }
            return json.append('}').toString();
        }
        if (value instanceof Iterable<?> values) {
            StringBuilder json = new StringBuilder("[");
            boolean first = true;
            for (Object item : values) {
                if (!first) {
                    json.append(',');
                }
                first = false;
                json.append(stringify(item));
            }
            return json.append(']').toString();
        }
        if (value.getClass().isRecord()) {
            try {
                Map<String, Object> fields = new LinkedHashMap<>();
                for (RecordComponent component : value.getClass().getRecordComponents()) {
                    fields.put(component.getName(), component.getAccessor().invoke(value));
                }
                return stringify(fields);
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Falha ao serializar JSON", exception);
            }
        }
        throw new IllegalStateException("Tipo JSON nao suportado: " + value.getClass().getName());
    }

    private static String escape(String value) {
        StringBuilder escaped = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\b' -> escaped.append("\\b");
                case '\f' -> escaped.append("\\f");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (character < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
                }
            }
        }
        return escaped.toString();
    }

    private static final class Parser {
        private final String json;
        private int position;

        private Parser(String json) {
            this.json = json == null ? "" : json;
        }

        private Object parse() {
            Object value = parseValue();
            skipWhitespace();
            if (position != json.length()) {
                throw new IllegalArgumentException("Conteudo extra no JSON");
            }
            return value;
        }

        private Object parseValue() {
            skipWhitespace();
            if (position >= json.length()) {
                throw new IllegalArgumentException("JSON vazio");
            }
            char character = json.charAt(position);
            return switch (character) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't' -> parseLiteral("true", Boolean.TRUE);
                case 'f' -> parseLiteral("false", Boolean.FALSE);
                case 'n' -> parseLiteral("null", null);
                default -> parseNumber();
            };
        }

        private Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> object = new LinkedHashMap<>();
            skipWhitespace();
            if (peek('}')) {
                position++;
                return object;
            }
            while (true) {
                String key = parseString();
                skipWhitespace();
                expect(':');
                object.put(key, parseValue());
                skipWhitespace();
                if (peek('}')) {
                    position++;
                    return object;
                }
                expect(',');
            }
        }

        private List<Object> parseArray() {
            expect('[');
            List<Object> array = new ArrayList<>();
            skipWhitespace();
            if (peek(']')) {
                position++;
                return array;
            }
            while (true) {
                array.add(parseValue());
                skipWhitespace();
                if (peek(']')) {
                    position++;
                    return array;
                }
                expect(',');
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder text = new StringBuilder();
            while (position < json.length()) {
                char character = json.charAt(position++);
                if (character == '"') {
                    return text.toString();
                }
                if (character != '\\') {
                    text.append(character);
                    continue;
                }
                if (position >= json.length()) {
                    throw new IllegalArgumentException("Escape JSON incompleto");
                }
                char escaped = json.charAt(position++);
                switch (escaped) {
                    case '"' -> text.append('"');
                    case '\\' -> text.append('\\');
                    case '/' -> text.append('/');
                    case 'b' -> text.append('\b');
                    case 'f' -> text.append('\f');
                    case 'n' -> text.append('\n');
                    case 'r' -> text.append('\r');
                    case 't' -> text.append('\t');
                    case 'u' -> text.append(parseUnicode());
                    default -> throw new IllegalArgumentException("Escape JSON invalido");
                }
            }
            throw new IllegalArgumentException("String JSON incompleta");
        }

        private char parseUnicode() {
            if (position + 4 > json.length()) {
                throw new IllegalArgumentException("Unicode JSON incompleto");
            }
            int value = Integer.parseInt(json.substring(position, position + 4), 16);
            position += 4;
            return (char) value;
        }

        private Object parseNumber() {
            int start = position;
            if (peek('-')) {
                position++;
            }
            while (position < json.length() && Character.isDigit(json.charAt(position))) {
                position++;
            }
            boolean decimal = false;
            if (peek('.')) {
                decimal = true;
                position++;
                while (position < json.length() && Character.isDigit(json.charAt(position))) {
                    position++;
                }
            }
            if (position < json.length() && (json.charAt(position) == 'e' || json.charAt(position) == 'E')) {
                decimal = true;
                position++;
                if (position < json.length() && (json.charAt(position) == '+' || json.charAt(position) == '-')) {
                    position++;
                }
                while (position < json.length() && Character.isDigit(json.charAt(position))) {
                    position++;
                }
            }
            String number = json.substring(start, position);
            return decimal ? Double.parseDouble(number) : Long.parseLong(number);
        }

        private Object parseLiteral(String literal, Object value) {
            if (!json.startsWith(literal, position)) {
                throw new IllegalArgumentException("Literal JSON invalido");
            }
            position += literal.length();
            return value;
        }

        private void skipWhitespace() {
            while (position < json.length() && Character.isWhitespace(json.charAt(position))) {
                position++;
            }
        }

        private boolean peek(char expected) {
            return position < json.length() && json.charAt(position) == expected;
        }

        private void expect(char expected) {
            skipWhitespace();
            if (!peek(expected)) {
                throw new IllegalArgumentException("Esperado '" + expected + "'");
            }
            position++;
        }
    }
}
