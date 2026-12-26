package javacombat.judge;

import java.lang.reflect.Method;
import java.sql.*;
import java.util.*;

/**
 * Initializes H2 in MySQL-compatible mode with Unit 11's exact `book` table
 * (trailing comma typo in PDF SQL fixed), snapshots rows before & after running
 * the student's main class, and prints JSON between <<<JDBC_JSON_START>>> and <<<JDBC_JSON_END>>>.
 */
public class JdbcHarness {
    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }

    private static void initSchema(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("DROP TABLE IF EXISTS book");
            st.execute(
                "CREATE TABLE book (" +
                "id INT," +
                "name VARCHAR(64)," +
                "press VARCHAR(64)," +
                "author VARCHAR(64)," +
                "pagination INT," +
                "price DECIMAL(8, 2)," +
                "uploadtime DATE" +
                ")"
            );
            st.execute("INSERT INTO book VALUES (1, 'Java 基础案例教程（第2 版）', '人民邮电出版社', '传智播客', 291, 59.00, '2022-07-11')");
            st.execute("INSERT INTO book VALUES (2, 'JavaWeb 程序设计任务教程', '人民邮电出版社', '传智播客', 419, 56.00, '2022-07-14')");
            st.execute("INSERT INTO book VALUES (3, 'Java 基础入门（第2 版）', '清华大学出版社', '传智播客', 413, 59.00, '2022-07-15')");
        }
    }

    private static String snapshotRows(Connection conn) throws SQLException {
        StringBuilder sb = new StringBuilder("[");
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, name, press, author, pagination, price, uploadtime FROM book ORDER BY id")) {
            boolean first = true;
            while (rs.next()) {
                if (!first) sb.append(",");
                sb.append("{")
                  .append("\"id\":").append(rs.getInt("id")).append(",")
                  .append("\"name\":\"").append(esc(rs.getString("name"))).append("\",")
                  .append("\"press\":\"").append(esc(rs.getString("press"))).append("\",")
                  .append("\"author\":\"").append(esc(rs.getString("author"))).append("\",")
                  .append("\"pagination\":").append(rs.getInt("pagination")).append(",")
                  .append("\"price\":").append(rs.getBigDecimal("price") == null ? "0" : rs.getBigDecimal("price").toPlainString()).append(",")
                  .append("\"uploadtime\":\"").append(esc(String.valueOf(rs.getDate("uploadtime")))).append("\"")
                  .append("}");
                first = false;
            }
        }
        sb.append("]");
        return sb.toString();
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) throw new IllegalArgumentException("Missing main class name");
        String mainClass = args[0];
        String beforeJson;
        String afterJson;
        String err = null;

        try (Connection conn = SandboxDB.getConnection()) {
            initSchema(conn);
            beforeJson = snapshotRows(conn);
        }

        try {
            Class<?> cls = Class.forName(mainClass);
            Method m = cls.getMethod("main", String[].class);
            m.invoke(null, (Object) new String[0]);
        } catch (java.lang.reflect.InvocationTargetException ite) {
            Throwable cause = ite.getCause() != null ? ite.getCause() : ite;
            err = cause.getClass().getSimpleName() + ": " + cause.getMessage();
        } catch (Throwable t) {
            err = t.getClass().getSimpleName() + ": " + t.getMessage();
        }

        try (Connection conn = SandboxDB.getConnection()) {
            afterJson = snapshotRows(conn);
        }

        System.out.println("<<<JDBC_JSON_START>>>");
        System.out.println(
            "{\"ok\":" + (err == null) +
            (err != null ? ",\"error\":\"" + esc(err) + "\"" : "") +
            ",\"beforeRows\":" + beforeJson +
            ",\"afterRows\":" + afterJson + "}"
        );
        System.out.println("<<<JDBC_JSON_END>>>");
    }
}
