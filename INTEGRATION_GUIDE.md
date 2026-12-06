# LinkUp — Member 2 Integration Guide

## 1. Purpose

This document explains how to integrate the messaging and reliability component with the remaining LinkUp application components.

## 2. Sending Messages

Use PersistentMessageClient to send messages from the client application.

```java
PersistentMessageClient client =
    new PersistentMessageClient(
        "http://localhost:8080",
        currentUserId
    );

SendRequest message = client.createMessage(
    receiverId,
    messageContent
);

Acknowledgment acknowledgment =
    client.sendMessage(message);
```

The client automatically handles unique message IDs, timestamps, persistent outgoing storage, retransmission, acknowledgment validation and permanent rejection handling.

The user interface should execute network operations on a background thread to avoid freezing.

## 3. Receiving Messages

Use MessageSyncClient to retrieve and store incoming messages.

```java
MessageSyncClient receiver =
    new MessageSyncClient(
        "http://localhost:8080",
        currentUserId
    );

List<Message> newMessages =
    receiver.synchronizeMessages();
```

This operation automatically retrieves undelivered messages, stores them locally, prevents duplicates and acknowledges delivery.

To retrieve previously stored incoming messages:

```java
List<Message> messages =
    receiver.getLocalMessages();
```

## 4. Automatic Connection Management

Create one ConnectionManager instance per active client session.

```java
ConnectionManager manager =
    new ConnectionManager(
        "http://localhost:8080",
        currentUserId
    );

manager.start();
```

Access the outgoing messaging component:

```java
PersistentMessageClient sender =
    manager.getOutgoingClient();
```

Access the incoming messaging component:

```java
MessageSyncClient receiver =
    manager.getIncomingClient();
```

Check the latest known connection status:

```java
boolean connected = manager.isConnected();
```

Stop automatic monitoring when the user logs out or closes the application:

```java
manager.close();
```

The connection manager automatically checks server availability, retransmits pending messages and synchronizes incoming messages.

## 5. HTTP Communication Protocol

### Send Message

Method: POST

Endpoint: /api/messages/send

Example request:

```json
{
    "messageId": "unique-message-id",
    "senderId": "Dana",
    "receiverId": "Ahmed",
    "content": "Hello Ahmed!",
    "timestamp": 1796570000000
}
```

Example successful response:

```json
{
    "messageId": "unique-message-id",
    "success": true,
    "status": "SENT",
    "description": "Message stored successfully in SQLite",
    "timestamp": 1796570000100
}
```

### Delivery Acknowledgment

Method: POST

Endpoint: /api/messages/ack

Example request:

```json
{
    "messageId": "unique-message-id",
    "receiverId": "Ahmed"
}
```

Example successful response:

```json
{
    "messageId": "unique-message-id",
    "success": true,
    "status": "DELIVERED",
    "description": "Message delivered successfully",
    "timestamp": 1796570000200
}
```

### Offline Synchronization

Method: GET

Endpoint: /api/messages/sync/{receiverId}

Returns an array of undelivered messages belonging to the specified recipient.

### Retrieve Individual Message

Method: GET

Endpoint: /api/messages/{messageId}

### Retrieve All Messages

Method: GET

Endpoint: /api/messages

This endpoint is intended for development and testing and must be restricted before deployment.

## 6. HTTP Response Handling

| HTTP Status | Meaning |
|---|---|
| 200 | Successful operation |
| 400 | Invalid request |
| 403 | Invalid recipient for delivery acknowledgment |
| 404 | Message not found |
| 409 | Conflicting message ID or unsuccessful delivery-state update |
| 500 | Internal server error |

## 7. Message Status Integration

| Status | Meaning | Suggested UI Representation |
|---|---|---|
| PENDING | Awaiting transmission | Clock icon |
| SENT | Accepted by the server | Single check mark |
| DELIVERED | Acknowledged by the recipient | Double check mark |
| READ | Reserved for future read receipts | Colored double check mark |

Pending messages can be retrieved using:

```java
sender.getPendingMessages();
```

Permanently rejected messages can be retrieved using:

```java
sender.getFailedMessages();
```

The user interface should display an appropriate failure indicator for permanently rejected messages.

The current implementation does not provide a complete outgoing conversation-history store or automatic sender-side delivery-status notifications. These features require additional integration.

## 8. Authentication Integration

The current messaging implementation uses user identifiers supplied by the client.

After authentication is implemented:

- Obtain the current user ID from the authenticated session.
- Associate outgoing messages with the authenticated user.
- Validate sender identity on the server.
- Restrict synchronization to the authenticated recipient.
- Restrict message retrieval to authorized conversation participants.
- Restrict delivery acknowledgments to the intended recipient.
- Protect development-only endpoints.

The current implementation must not be treated as production-ready authentication or authorization.

## 9. WebSocket Integration

The current connection manager uses HTTP polling.

When integrating WebSocket communication:

- Preserve the original message ID across communication channels.
- Persist messages on the server before confirming acceptance.
- Store received messages locally before acknowledging delivery.
- Reuse persistent duplicate prevention.
- Preserve offline synchronization as a recovery mechanism.
- Avoid creating separate message IDs when retransmitting messages.
- Coordinate WebSocket and HTTP synchronization to avoid duplicate processing.

WebSocket delivery should complement the existing reliability mechanisms rather than replace persistent storage.

## 10. Shared Models

The following models are shared by the messaging components:

- Message
- SendRequest
- MessageStatus
- Acknowledgment
- DeliveryRequest
- FailedMessage

Changes to shared model fields, API endpoints or message status definitions should be coordinated between team members.

## 11. Testing and Verification

Run the Maven goals:

```text
clean verify
```

The Member 2 implementation includes 56 planned automated JUnit tests and additional manual regression tests.

After merging team components, repeat the messaging, authentication, synchronization, duplicate prevention and reconnection tests.

## 12. Integration Checklist

- Connect authenticated user IDs to the messaging client.
- Connect the send-message button to PersistentMessageClient.
- Connect incoming messages to the conversation interface.
- Initialize ConnectionManager when the user logs in.
- Close ConnectionManager when the user logs out.
- Display pending and failed messages appropriately.
- Integrate WebSocket delivery with persistent message storage.
- Verify access control for every messaging endpoint.
- Run all automated tests after merging.