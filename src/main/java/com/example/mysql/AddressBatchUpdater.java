package com.example.mysql;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;

public class AddressBatchUpdater {

    public static void main(String[] args) {
        String jdbcUrl = env("DB_URL",
                "jdbc:mysql://127.0.0.1:3306/test?useSSL=false&serverTimezone=UTC&characterEncoding=UTF-8&rewriteBatchedStatements=true");
        String username = env("DB_USER", "root");
        String password = env("DB_PASSWORD", "root");
        String tableName = env("ADDRESS_TABLE", "address");
        int queryLimit = Integer.parseInt(env("QUERY_LIMIT", "1000"));
        int batchSize = Integer.parseInt(env("BATCH_SIZE", "200"));

        validateTableName(tableName);

        String querySql = "SELECT id, province, city, district, detail_address FROM " + tableName + " ORDER BY id LIMIT ?";
        String updateSql = "UPDATE " + tableName + " SET full_address = ?, updated_at = NOW() WHERE id = ?";

        Connection connection = null;
        try {
            connection = DriverManager.getConnection(jdbcUrl, username, password);
            connection.setAutoCommit(false);

            List<AddressRow> rows = queryAddressRows(connection, querySql, queryLimit);
            if (rows.isEmpty()) {
                System.out.println("未查询到可更新的数据。");
                return;
            }

            int affectedRows = batchUpdate(connection, updateSql, rows, batchSize);
            connection.commit();
            System.out.printf("查询到 %d 条，批量更新成功 %d 条。%n", rows.size(), affectedRows);
        } catch (Exception e) {
            System.err.println("执行失败: " + e.getMessage());
            if (connection != null) {
                try {
                    connection.rollback();
                    System.err.println("事务已回滚。");
                } catch (SQLException rollbackEx) {
                    System.err.println("回滚失败: " + rollbackEx.getMessage());
                }
            }
        } finally {
            if (connection != null) {
                try {
                    connection.close();
                } catch (SQLException closeEx) {
                    System.err.println("连接关闭失败: " + closeEx.getMessage());
                }
            }
        }
    }

    private static List<AddressRow> queryAddressRows(Connection connection, String querySql, int queryLimit) throws SQLException {
        List<AddressRow> rows = new ArrayList<>(queryLimit);
        try (PreparedStatement ps = connection.prepareStatement(querySql)) {
            ps.setInt(1, queryLimit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long id = rs.getLong("id");
                    String province = rs.getString("province");
                    String city = rs.getString("city");
                    String district = rs.getString("district");
                    String detailAddress = rs.getString("detail_address");

                    String fullAddress = joinAddress(province, city, district, detailAddress);
                    rows.add(new AddressRow(id, fullAddress));
                }
            }
        }
        return rows;
    }

    private static int batchUpdate(Connection connection, String updateSql, List<AddressRow> rows, int batchSize) throws SQLException {
        int affectedRows = 0;
        int pending = 0;

        try (PreparedStatement ps = connection.prepareStatement(updateSql)) {
            for (AddressRow row : rows) {
                ps.setString(1, row.fullAddress());
                ps.setLong(2, row.id());
                ps.addBatch();
                pending++;

                if (pending % batchSize == 0) {
                    affectedRows += sumAffectedRows(ps.executeBatch());
                }
            }

            if (pending % batchSize != 0) {
                affectedRows += sumAffectedRows(ps.executeBatch());
            }
        }

        return affectedRows;
    }

    private static int sumAffectedRows(int[] batchResult) {
        int total = 0;
        for (int result : batchResult) {
            if (result >= 0) {
                total += result;
            } else if (result == Statement.SUCCESS_NO_INFO) {
                total += 1;
            }
        }
        return total;
    }

    private static String joinAddress(String province, String city, String district, String detailAddress) {
        StringJoiner joiner = new StringJoiner(" ");
        addIfNotBlank(joiner, province);
        addIfNotBlank(joiner, city);
        addIfNotBlank(joiner, district);
        addIfNotBlank(joiner, detailAddress);
        return joiner.toString().trim();
    }

    private static void addIfNotBlank(StringJoiner joiner, String value) {
        if (value != null && !value.trim().isEmpty()) {
            joiner.add(value.trim());
        }
    }

    private static String env(String key, String defaultValue) {
        return Objects.toString(System.getenv(key), defaultValue);
    }

    private static void validateTableName(String tableName) {
        if (!tableName.matches("^[A-Za-z0-9_]+$")) {
            throw new IllegalArgumentException("ADDRESS_TABLE 非法，只允许字母/数字/下划线: " + tableName);
        }
    }

    private record AddressRow(long id, String fullAddress) {
    }
}
