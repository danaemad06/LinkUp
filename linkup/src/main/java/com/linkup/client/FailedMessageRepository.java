package com.linkup.client;

import com.linkup.model.FailedMessage;
import com.linkup.model.SendRequest;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;

public class FailedMessageRepository {

    private final ClientDatabase database;

    public FailedMessageRepository(ClientDatabase database) {

        this.database = database;
    }

    // Move a permanently rejected message
    // from the outgoing queue to failed storage

    public void moveToFailed(
            SendRequest message,
            String reason) {

        String insertSql = """
                INSERT INTO failed_messages
                (
                    message_id,
                    sender_id,
                    receiver_id,
                    content,
                    timestamp,
                    failure_reason,
                    failed_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(message_id) DO NOTHING
                """;

        String deleteSql = """
                DELETE FROM outgoing_messages
                WHERE message_id = ?
                """;

        try (Connection connection =
                database.getConnection()) {

            connection.setAutoCommit(false);

            try (
                PreparedStatement insert =
                        connection.prepareStatement(insertSql);

                PreparedStatement delete =
                        connection.prepareStatement(deleteSql)
            ) {

                insert.setString(
                        1, message.getMessageId()
                );

                insert.setString(
                        2, message.getSenderId()
                );

                insert.setString(
                        3, message.getReceiverId()
                );

                insert.setString(
                        4, message.getContent()
                );

                insert.setLong(
                        5, message.getTimestamp()
                );

                insert.setString(6, reason);

                insert.setLong(
                        7, System.currentTimeMillis()
                );

                int inserted = insert.executeUpdate();

                if (inserted != 1) {

                    throw new SQLException(
                            "Failed message ID already exists"
                    );
                }

                delete.setString(
                        1, message.getMessageId()
                );

                int deleted = delete.executeUpdate();

                if (deleted != 1) {

                    throw new SQLException(
                            "Outgoing message not found"
                    );
                }

                connection.commit();

                System.out.println(
                        "Message moved to failed storage: "
                        + message.getMessageId()
                );

            } catch (SQLException e) {

                connection.rollback();

                throw e;
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Failed to archive rejected message",
                    e
            );
        }
    }

    // Retrieve all permanently rejected messages

    public List<FailedMessage> findAll() {

        String sql = """
                SELECT * FROM failed_messages
                ORDER BY failed_at ASC, message_id ASC
                """;

        List<FailedMessage> messages = new ArrayList<>();

        try (
            Connection connection =
                    database.getConnection();

            PreparedStatement statement =
                    connection.prepareStatement(sql);

            ResultSet result = statement.executeQuery()
        ) {

            while (result.next()) {

                FailedMessage message =
                        new FailedMessage(
                            result.getString("message_id"),
                            result.getString("sender_id"),
                            result.getString("receiver_id"),
                            result.getString("content"),
                            result.getLong("timestamp"),
                            result.getString("failure_reason"),
                            result.getLong("failed_at")
                        );

                messages.add(message);
            }

            return messages;

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Failed to retrieve rejected messages",
                    e
            );
        }
    }

    // Count permanently rejected messages

    public int countMessages() {

        String sql = """
                SELECT COUNT(*) FROM failed_messages
                """;

        try (
            Connection connection =
                    database.getConnection();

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
                    "Failed to count rejected messages",
                    e
            );
        }
    }
}