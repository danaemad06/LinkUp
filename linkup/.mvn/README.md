# LinkUp — Real-Time Client-Server Messaging System

## Project Overview

LinkUp is a client-server messaging system developed as part of the CSEN 503 course. The system is designed to support reliable communication between users, including message persistence, delivery acknowledgments, duplicate prevention and recovery following connection interruptions.

## Member 2 — Messaging and Reliability

The messaging and reliability component is responsible for transmitting, storing, retrieving and acknowledging messages while minimizing message loss and preventing duplicate processing.

### Implemented Features

- Message encapsulation using structured JSON objects.
- HTTP-based message transmission.
- Unique message identification using UUIDs.
- Server acceptance acknowledgments.
- Recipient delivery acknowledgments.
- Persistent server-side SQLite storage.
- Persistent client-side SQLite storage.
- Server-side and client-side duplicate prevention.
- Offline message synchronization.
- Automatic message retransmission.
- Persistent outgoing message queues.
- Automatic connection monitoring and recovery.
- Permanent message rejection handling.
- Failed message archiving.
- Transaction rollback for failed database operations.

## Technologies Used

| Technology | Purpose |
|---|---|
| Java 17 | Application development |
| Spring Boot | Server-side framework |
| Maven | Dependency and build management |
| SQLite | Persistent message storage |
| JDBC | Database operations |
| JSON | Message encapsulation |
| HTTP | Client-server communication |
| JUnit 5 | Automated testing |
| Mockito | Service-level testing |
| Eclipse | Development environment |
| Git and GitHub | Version control and collaboration |

## Project Architecture

The messaging component is divided into five main packages.

| Package | Responsibility |
|---|---|
| com.linkup.model | Message objects and acknowledgment models |
| com.linkup.controller | HTTP API endpoints |
| com.linkup.service | Messaging business logic |
| com.linkup.repository | Server-side database operations |
| com.linkup.client | Client-side transmission, storage and recovery |

Automated tests are located in src/test/java. Manual testing classes are organized in com.linkup.manual.

## Message Structure

Each message contains the following fields:

| Field | Type | Description |
|---|---|---|
| messageId | String | Unique message identifier |
| senderId | String | Sender identifier |
| receiverId | String | Recipient identifier |
| content | String | Message content |
| timestamp | long | Creation time in Unix milliseconds |
| status | MessageStatus | Current message status |

### Message Statuses

- PENDING: Message awaiting transmission or processing.
- SENT: Message accepted and stored by the server.
- DELIVERED: Message received and acknowledged by the recipient.
- READ: Reserved for read-receipt functionality.

## HTTP API Endpoints

The development server runs on localhost using port 8080.

| Method | Endpoint | Description |
|---|---|---|
| POST | /api/messages/send | Submit a message |
| GET | /api/messages/{messageId} | Retrieve a specific message |
| GET | /api/messages | Retrieve all server messages |
| POST | /api/messages/ack | Acknowledge message delivery |
| GET | /api/messages/sync/{receiverId} | Retrieve undelivered messages for a recipient |

## Reliability Mechanisms

### Message Loss Prevention

Outgoing messages are stored in the local SQLite database before transmission. A message is removed from the outgoing queue only after receiving a valid server acceptance acknowledgment or being safely archived following permanent rejection.

### Duplicate Prevention

Every message has a unique identifier. The server uses the message ID as a database primary key to prevent duplicate storage.

Identical retransmissions return the existing acknowledgment status. Messages containing conflicting information under an existing ID are rejected.

The recipient also maintains persistent message storage to prevent duplicate processing after synchronization or application restart.

### Automatic Retransmission

The client attempts message transmission up to five times per transmission operation, with a two-second delay between retry attempts.

Messages that cannot be transmitted successfully remain in the persistent outgoing queue unless permanently rejected.

### Offline Synchronization

Undelivered messages remain stored on the server until the recipient retrieves and acknowledges them.

The recipient stores messages locally before sending delivery acknowledgments. Previously stored messages are not duplicated when synchronization is repeated.

### Automatic Connection Recovery

The connection manager periodically checks server availability using a five-second delay between monitoring cycles.

When connectivity becomes available, pending outgoing messages are retransmitted and incoming messages are synchronized automatically.

### Permanent Rejection Handling

HTTP 400 and HTTP 409 responses are classified as permanent message rejections.

Rejected messages are transferred from the outgoing queue into failed-message storage using an atomic database transaction.

The original message information, rejection reason and failure timestamp are preserved for review.

## Database Structure

### Server Database

Database file: linkup.db

| Table | Purpose |
|---|---|
| messages | Persistent server-side message storage |

### Client Database

Each client maintains a separate SQLite database identified by its user ID.

| Table | Purpose |
|---|---|
| received_messages | Stores received messages |
| outgoing_messages | Stores messages awaiting successful transmission |
| failed_messages | Stores permanently rejected messages |

Generated SQLite database files are excluded from version control.

## Running the Application

### Prerequisites

- Java Development Kit 17.
- Eclipse IDE or another compatible Java IDE.
- Maven or the included Maven Wrapper.

### Server Setup

1. Clone the LinkUp GitHub repository.
2. Import the project as an existing Maven project.
3. Allow Maven to download the required dependencies.
4. Run LinkupApplication.java as a Java Application.
5. Wait for the embedded Tomcat server to start on port 8080.

The server database and required tables are initialized automatically.

### Client Setup

PersistentMessageClient provides reliable outgoing message transmission.

MessageSyncClient provides incoming message synchronization and delivery acknowledgment.

ConnectionManager provides automatic connection monitoring, outgoing queue recovery and incoming synchronization.

## Testing

The Member 2 test suite contains 56 planned automated JUnit tests covering service logic, database operations, HTTP integration and failed-message storage.

| Test Class | Number of Tests |
|---|---:|
| LinkupApplicationTests | 1 |
| MessageServiceTest | 11 |
| MessageRepositoryTest | 12 |
| ClientDatabaseRepositoryTest | 12 |
| MessageHttpIntegrationTest | 12 |
| FailedMessageRepositoryTest | 8 |
| Total | 56 |

Additional manual regression tests cover connection interruptions, automatic recovery, acknowledgment loss simulation, duplicate prevention and persistent message storage.

The FinalMessagingTest class contains 22 end-to-end regression checks.

To execute the automated test suite in Eclipse, run the Maven goals: clean verify.

## Current Integration Status

The Member 2 messaging and reliability component provides HTTP-based transmission, persistent storage and automatic polling-based recovery.

Integration with user authentication, WebSocket-based real-time communication and the final user interface is coordinated with the other team members.

The current development endpoints must be protected by authentication and authorization before deployment.

## Version Control

Member 2 development branch: member-2

Generated database files, build outputs, environment configuration files and IDE-specific files are excluded from GitHub.