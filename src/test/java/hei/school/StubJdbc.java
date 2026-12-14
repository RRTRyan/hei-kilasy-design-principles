package hei.school;

import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

/**
 * Answers the JdbcTemplate calls the code makes, keyed by the first registered
 * SQL fragment the query contains. No database involved.
 */
final class StubJdbc implements Answer<Object> {

    private final Map<String, Object> answers = new LinkedHashMap<>();

    /** SQL text of every update() call, in order. */
    final List<String> updates = new ArrayList<>();

    static JdbcTemplate template(StubJdbc stub) {
        return mock(JdbcTemplate.class, stub);
    }

    /** Builds a mutable row because Map.of rejects null values. */
    static Map<String, Object> row(Object... keysAndValues) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            row.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return row;
    }

    /** A ResultSet fake reading from the given column values, wasNull included. */
    static ResultSet resultSet(Object... keysAndValues) {
        Map<String, Object> row = row(keysAndValues);
        boolean[] wasNull = new boolean[1];
        return mock(ResultSet.class, (Answer<Object>) invocation -> {
            String method = invocation.getMethod().getName();
            if ("wasNull".equals(method)) {
                return wasNull[0];
            }
            if (!method.startsWith("get")) {
                return null;
            }
            Object value = row.get((String) invocation.getArgument(0));
            wasNull[0] = value == null;
            return switch (method) {
                case "getString", "getObject" -> value == null ? null : String.valueOf(value);
                case "getLong" -> value == null ? 0L : ((Number) value).longValue();
                case "getInt" -> value == null ? 0 : ((Number) value).intValue();
                case "getDouble" -> value == null ? 0.0 : ((Number) value).doubleValue();
                case "getBigDecimal" -> value == null ? null
                        : value instanceof BigDecimal decimal ? decimal : new BigDecimal(value.toString());
                case "getDate" -> value;
                case "getTimestamp" -> value;
                default -> value;
            };
        });
    }

    StubJdbc on(String sqlFragment, Object answer) {
        answers.put(sqlFragment, answer);
        return this;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Object answer(InvocationOnMock invocation) throws Throwable {
        String method = invocation.getMethod().getName();
        if ("toString".equals(method)) {
            return "StubJdbc";
        }
        if ("hashCode".equals(method)) {
            return System.identityHashCode(invocation.getMock());
        }
        if ("equals".equals(method)) {
            return invocation.getMock() == invocation.getArgument(0);
        }
        String sql = (String) invocation.getArgument(0);
        switch (method) {
            case "update":
                updates.add(sql);
                return 1;
            case "query":
                return mapRows((List<ResultSet>) lookupOrDefault(sql, List.of()),
                        (RowMapper<Object>) invocation.getArgument(1));
            case "queryForList":
                return lookupOrDefault(sql, List.of());
            case "queryForObject": {
                if (sql.startsWith("INSERT ")) {
                    updates.add(sql);
                }
                Object answer = lookup(sql);
                if (answer == null) {
                    throw new IllegalStateException("No stub for SQL: " + sql);
                }
                return answer;
            }
            default:
                throw new UnsupportedOperationException(method + " is not stubbed");
        }
    }

    private static List<Object> mapRows(List<ResultSet> rows, RowMapper<Object> mapper) {
        return rows.stream().map(row -> {
            try {
                return mapper.mapRow(row, 0);
            } catch (java.sql.SQLException e) {
                throw new IllegalStateException(e);
            }
        }).toList();
    }

    private Object lookup(String sql) {
        for (Map.Entry<String, Object> entry : answers.entrySet()) {
            if (sql.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private Object lookupOrDefault(String sql, Object fallback) {
        Object answer = lookup(sql);
        return answer == null ? fallback : answer;
    }

    /** Convenience for a dated row: java.sql.Date from an ISO string. */
    static Date date(String iso) {
        return Date.valueOf(iso);
    }

    /** Convenience for a timestamp row: java.sql.Timestamp from a SQL string. */
    static Timestamp timestamp(String value) {
        return Timestamp.valueOf(value);
    }
}
