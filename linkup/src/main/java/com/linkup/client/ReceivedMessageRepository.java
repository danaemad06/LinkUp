package com.linkup.client;

import com.linkup.model.Message;
import com.linkup.model.MessageStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;

public class ReceivedMessageRepository {

    private final ClientDatabase database;

    public ReceivedMessageRepository(ClientDatabase database) {

        this.database = database;
    }

    // Save a received message without creating duplicates
    public boolean saveMessage(Message message) {

        String sql = """
                INSERT INTO received_messages
                (message_id, sender_id, receiver_id,
                 content, timestamp, status)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(message_id) DO NOTHING
                """;

        try (
            Connection connection = database.getConnection();
            PreparedStatement statement =
                    connection.prepareStatement(sql)
        ) {

            statement.setString(1, message.getMessageId());
            statement.setString(2, message.getSenderId());
            statement.setString(3, message.getReceiverId());
            statement.setString(4, message.getContent());
            statement.setLong(5, message.getTimestamp());
            statement.setString(6, message.getStatus().name());

            return statement.executeUpdate() > 0;

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Failed to save received message", e
            );
        }
    }

    // Check whether a message already exists
    public boolean containsMessage(String messageId) {

        String sql = """
                SELECT 1 FROM received_messages
                WHERE message_id = ?
                """;

        try (
            Connection connection = database.getConnection();
            PreparedStatement statement =
                    connection.prepareStatement(sql)
        ) {

            statement.setString(1, messageId);

            try (ResultSet result = statement.executeQuery()) {

                return result.next();
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Failed to check received message", e
            );
        }
    }

    // Retrieve a specific message
    public Message findById(String messageId) {

        String sql = """
                SELECT * FROM received_messages
                WHERE message_id = ?
                """;

        try (
            Connection connection = database.getConnection();
            PreparedStatement statement =
                    connection.prepareStatement(sql)
        ) {

            statement.setString(1, messageId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {

                    return mapMessage(result);
                }

                return null;
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Failed to retrieve received message", e
            );
        }
    }

    // Retrieve all received messages
    public List<Message> findAll() {

        String sql = """
                SELECT * FROM received_messages
                ORDER BY timestamp ASC, message_id ASC
                """;

        List<Message> messages = new ArrayList<>();

        try (
            Connection connection = database.getConnection();
            PreparedStatement statement =
                    connection.prepareStatement(sql);
            ResultSet result = statement.executeQuery()
        ) {

            while (result.next()) {

                messages.add(mapMessage(result));
            }

            return messages;

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Failed to retrieve received messages", e
            );
        }
    }

    // Count unique received messages
    public int countMessages() {

        String sql = """
                SELECT COUNT(*) FROM received_messages
                """;

        try (
            Connection connection = database.getConnection();
            PreparedStatement statement =
                    connection.prepareStatement(sql);
            ResultSet result = statement.executeQuery()
        ) {

            if (result.next()) {

                return result.getInt(1);
            }

            return 0;

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Failed to count received messages", e
            );
        }
    }

    // Convert a database record into a Message object
    private Message mapMessage(ResultSet result)
            throws SQLException {

        return new Message(
                result.getString("message_id"),
                result.getString("sender_id"),
                result.getString("receiver_id"),
                result.getString("content"),
                result.getLong("timestamp"),
                MessageStatus.valueOf(
                        result.getString("status")
                )
        );
    }
}