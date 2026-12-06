package com.linkup.client;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class ClientDatabase {

    private final String databaseUrl;

    public ClientDatabase(String userId) {

        if (userId == null
                || !userId.matches("[a-zA-Z0-9_-]{1,100}")) {

            throw new IllegalArgumentException(
                    "Invalid user ID"
            );
        }

        databaseUrl = "jdbc:sqlite:client_" + userId + ".db";

        initializeDatabase();
    }

    public Connection getConnection() throws SQLException {

        return DriverManager.getConnection(databaseUrl);
    }

    private void initializeDatabase() {

        String receivedMessagesTable = """
                CREATE TABLE IF NOT EXISTS received_messages (
                    message_id TEXT PRIMARY KEY,
                    sender_id TEXT NOT NULL,
                    receiver_id TEXT NOT NULL,
                    content TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    status TEXT NOT NULL
                )
                """;

        String outgoingMessagesTable = """
                CREATE TABLE IF NOT EXISTS outgoing_messages (
                    message_id TEXT PRIMARY KEY,
                    sender_id TEXT NOT NULL,
                    receiver_id TEXT NOT NULL,
                    content TEXT NOT NULL,
                    timestamp INTEGER NOT NULL
                )
                """;

        String failedMessagesTable = """
                CREATE TABLE IF NOT EXISTS failed_messages (
                    message_id TEXT PRIMARY KEY,
                    sender_id TEXT NOT NULL,
                    receiver_id TEXT NOT NULL,
                    content TEXT NOT NULL,
                    timestamp INTEGER NOT NULL,
                    failure_reason TEXT NOT NULL,
                    failed_at INTEGER NOT NULL
                )
                """;

        try (
            Connection connection = getConnection();
            Statement statement = connection.createStatement()
        ) {

            statement.execute(receivedMessagesTable);

            statement.execute(outgoingMessagesTable);

            statement.execute(failedMessagesTable);

            System.out.println(
                    "Client database initialized successfully."
            );

            System.out.println(
                    "Database: " + databaseUrl
            );

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Failed to initialize client database",
                    e
            );
        }
    }
}