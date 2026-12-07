package com.eitms.dao;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.model.ReferenceOption;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class ReferenceDataDao {
    private final DatabaseConnectionProvider connections;

    public ReferenceDataDao(DatabaseConnectionProvider connections) {
        this.connections = connections;
    }

    public List<ReferenceOption> requestTypes() throws SQLException {
        return query("SELECT request_type_id, type_name FROM ticket_request_types "
                        + "WHERE is_active = TRUE ORDER BY type_name",
                "request_type_id");
    }

    public List<ReferenceOption> categories() throws SQLException {
        return query("SELECT category_id, category_name FROM ticket_categories "
                        + "WHERE is_active = TRUE ORDER BY category_name",
                "category_id");
    }

    public List<ReferenceOption> departments() throws SQLException {
        return query("SELECT department_id, department_name FROM departments "
                        + "WHERE is_active = TRUE ORDER BY department_name",
                "department_id");
    }

    public List<ReferenceOption> classifications() throws SQLException {
        return queryCodes("SELECT classification_code, classification_name "
                + "FROM ticket_classifications ORDER BY classification_code");
    }

    public List<ReferenceOption> priorities() throws SQLException {
        return queryCodes("SELECT priority_code, priority_name "
                + "FROM ticket_priorities ORDER BY priority_rank");
    }

    private List<ReferenceOption> query(String sql, String idColumn) throws SQLException {
        List<ReferenceOption> options = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                options.add(new ReferenceOption(
                        Long.toString(result.getLong(idColumn)),
                        result.getString(2)));
            }
        }
        return List.copyOf(options);
    }

    private List<ReferenceOption> queryCodes(String sql) throws SQLException {
        List<ReferenceOption> options = new ArrayList<>();
        try (Connection connection = connections.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                options.add(new ReferenceOption(result.getString(1), result.getString(2)));
            }
        }
        return List.copyOf(options);
    }
}
