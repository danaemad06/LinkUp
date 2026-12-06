package com.linkup.client;

import com.linkup.model.SendRequest;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;

public class OutgoingMessageRepository {

    private final ClientDatabase database;

    public OutgoingMessageRepository(ClientDatabase database) {

        this.database = database;
    }

    // Save an outgoing message before transmission
    public boolean saveMessage(SendRequest message) {

        String sql = """
                INSERT INTO outgoing_messages
                (message_id, sender_id, receiver_id,
                 content, timestamp)
                VALUES (?, ?, ?, ?, ?)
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

            return statement.executeUpdate() > 0;

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Failed to save outgoing message", e
            );
        }
    }

    // Retrieve all pending outgoing messages
    public List<SendRequest> findAll() {

        String sql = """
                SELECT * FROM outgoing_messages
                ORDER BY timestamp ASC, message_id ASC
                """;

        List<SendRequest> messages = new ArrayList<>();

        try (
            Connection connection = database.getConnection();
            PreparedStatement statement =
                    connection.prepareStatement(sql);
            ResultSet result = statement.executeQuery()
        ) {

            while (result.next()) {

                SendRequest message = new SendRequest(
                        result.getString("message_id"),
                        result.getString("sender_id"),
                        result.getString("receiver_id"),
                        result.getString("content"),
                        result.getLong("timestamp")
                );

                messages.add(message);
            }

            return messages;

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Failed to retrieve outgoing messages", e
            );
        }
    }

    // Check whether a message is already queued
    public boolean containsMessage(String messageId) {

        String sql = """
                SELECT 1 FROM outgoing_messages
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
                    "Failed to check outgoing message", e
            );
        }
    }

    // Remove a message after successful server acknowledgment
    public boolean deleteMessage(String messageId) {

        String sql = """
                DELETE FROM outgoing_messages
                WHERE message_id = ?
                """;

        try (
            Connection connection = database.getConnection();
            PreparedStatement statement =
                    connection.prepareStatement(sql)
        ) {

            statement.setString(1, messageId);

            return statement.executeUpdate() > 0;

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Failed to remove outgoing message", e
            );
        }
    }

    // Count pending outgoing messages
    public int countMessages() {

        String sql = """
                SELECT COUNT(*) FROM outgoing_messages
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
                    "Failed to count outgoing messages", e
            );
        }
    }
}