// HTML elements

const userList = document.getElementById("userList");
const groupList = document.getElementById("groupList");
const messages = document.getElementById("messages");
const chatTitle = document.getElementById("chatTitle");
const messageForm = document.getElementById("messageForm");
const messageInput = document.getElementById("messageInput");
const protocol = document.getElementById("protocol");
const connectionStatus = document.getElementById("connectionStatus");
const chatStatus = document.getElementById("chatStatus");

// Application variables

let currentUser = null;
let availableUsers = [];
let selectedChat = null;
let selectedType = null;
let lastMessageId = 0;
let socket = null;
let pollingTimer = null;

// Store messages without duplicates

const messageHistory = new Map();

// Load the logged-in user

async function loadCurrentUser() {
    const response = await fetch("/api/me", {
        credentials: "same-origin"
    });

    if (response.status === 401 || response.status === 403) {
        window.location.href = "index.html";
        return false;
    }

    if (!response.ok) {
        throw new Error("Unable to load user");
    }

    currentUser = await response.json();

    document.getElementById("currentUser").textContent =
        currentUser.username;

    return true;
}

// Load available users

async function loadUsers() {
    const response = await fetch("/api/users", {
        credentials: "same-origin"
    });

    if (!response.ok) {
        throw new Error("Unable to load users");
    }

    availableUsers = await response.json();
    const users = availableUsers;

    userList.replaceChildren();

    users.forEach(user => {
        if (String(user.id) === String(currentUser.id)) {
            return;
        }

        const button = document.createElement("button");
        button.textContent = user.username;

        button.addEventListener("click", function() {
            selectChat(user.id, user.username, "private");
        });

        userList.appendChild(button);
    });
}

// Load available groups

async function loadGroups() {
    const response = await fetch("/api/groups", {
        credentials: "same-origin"
    });

    if (!response.ok) {
        throw new Error("Unable to load groups");
    }

    const groups = await response.json();

    groupList.replaceChildren();

    groups.forEach(group => {
        const button = document.createElement("button");
        button.textContent = group.name;

        button.addEventListener("click", function() {
            selectChat(group.id, group.name, "group");
        });

        groupList.appendChild(button);
    });
}

// Select a conversation

function selectChat(id, name, type) {
    selectedChat = id;
    selectedType = type;

    chatTitle.textContent = name;

    renderMessages();
    pollMessages();
}

// Display messages for the selected conversation

function renderMessages() {
    messages.replaceChildren();

    if (selectedChat === null) {
        return;
    }

    const history = Array.from(messageHistory.values());

    history.sort((a, b) =>
        Number(a.timestamp) - Number(b.timestamp)
    );

    history.forEach(msg => {
        const isMine =
            String(msg.senderId) === String(currentUser.id);

        let belongsToChat = false;

        if (selectedType === "group") {
            belongsToChat =
                String(msg.groupId) === String(selectedChat);
        } else {
            belongsToChat = msg.groupId == null && (
                (
                    isMine &&
                    String(msg.recipientId) === String(selectedChat)
                )
                ||
                (
                    !isMine &&
                    String(msg.senderId) === String(selectedChat) &&
                    String(msg.recipientId) === String(currentUser.id)
                )
            );
        }

        if (belongsToChat) {
            const bubble = document.createElement("div");

            bubble.className = isMine
                ? "message sent"
                : "message received";

            bubble.textContent = msg.content;

            messages.appendChild(bubble);
        }
    });

    messages.scrollTop = messages.scrollHeight;
}

// Store a message without duplication

function saveMessage(msg) {
    if (!msg) {
        return;
    }

    const normalizedMessage = {
        ...msg,
        id: msg.id ?? msg.messageId,
        recipientId: msg.recipientId ?? msg.receiverId
    };

    if (normalizedMessage.id == null) {
        return;
    }

    messageHistory.set(
        String(normalizedMessage.id),
        normalizedMessage
    );

    renderMessages();
}

// Acknowledge a received message

async function acknowledgeReceivedMessage(msg) {
    const messageId = msg.messageId ?? msg.id;

    if (!messageId) return;

    try {
        await fetch("/api/chat/ack", {
            method: "POST",
            headers: {
                "Content-Type": "application/json"
            },
            credentials: "same-origin",
            body: JSON.stringify({
                messageId: messageId
            })
        });
    } catch (error) {
        console.error("Message acknowledgment failed:", error);
    }
}

// Generate a unique ID for each message

function generateUUID() {
    if (typeof crypto.randomUUID === "function") {
        return crypto.randomUUID();
    }

    return "10000000-1000-4000-8000-100000000000"
        .replace(/[018]/g, c =>
            (
                Number(c) ^ crypto.getRandomValues(
                    new Uint8Array(1)
                )[0] & 15 >> Number(c) / 4
            ).toString(16)
        );
}

// Send a message using HTTP

async function sendHTTP(message) {
    let url;
    let body;

    if (message.groupId != null) {
        url = `/api/groups/${encodeURIComponent(message.groupId)}/messages`;

        body = {
            clientMessageId: message.clientMessageId,
            content: message.content
        };
    } else {
        url = "/api/chat/send";

        body = {
            clientMessageId: message.clientMessageId,
            recipientId: message.recipientId,
            content: message.content
        };
    }

    const response = await fetch(url, {
        method: "POST",
        headers: {
            "Content-Type": "application/json"
        },
        credentials: "same-origin",
        body: JSON.stringify(body)
    });

    if (!response.ok) {
        const errorText = await response.text();
        throw new Error(errorText || "Message could not be sent");
    }

    const result = await response.json();

    if (message.groupId != null) {
        saveMessage(result);
    } else if (!result.success) {
        throw new Error(result.description || "Message was rejected");
    }

    return result;
}

// Prevent overlapping polling requests

let isPolling = false;

// Receive new messages using HTTP

async function pollMessages() {
    if (selectedChat === null) return;

    if (isPolling) return;

    isPolling = true;

    try {
        let url;

        if (selectedType === "group") {
            url = `/api/groups/${encodeURIComponent(selectedChat)}/messages`;
        } else {
            url = `/api/chat/history?with=${encodeURIComponent(selectedChat)}`;
        }

        const response = await fetch(url, {
            method: "GET",
            credentials: "same-origin"
        });

        if (!response.ok) {
            throw new Error("Could not load message history");
        }

        const receivedMessages = await response.json();

        receivedMessages.forEach(message => {
            saveMessage(message);
        });

    } catch (error) {
        console.error("Message history error:", error);
    } finally {
        isPolling = false;
    }
}

// Start HTTP polling

function startHTTP() {
    stopHTTP();

    pollMessages();

    pollingTimer = setInterval(pollMessages, 1000);
}

// Stop HTTP polling

function stopHTTP() {
    if (pollingTimer !== null) {
        clearInterval(pollingTimer);
        pollingTimer = null;
    }
}

// WebSocket reconnection variables

let reconnectTimer = null;
let reconnectAttempts = 0;

// Start WebSocket connection

function startWebSocket() {
    stopHTTP();
    stopWebSocket();

    const scheme = location.protocol === "https:"
        ? "wss:"
        : "ws:";

    const url = scheme + "//" + location.host +
        "/ws?userId=" + encodeURIComponent(currentUser.id);

    connectionStatus.textContent = "Connecting...";

    socket = new WebSocket(url);

    const activeSocket = socket;

    // When connection opens

    socket.onopen = function() {
        if (socket !== activeSocket) return;

        reconnectAttempts = 0;

        connectionStatus.textContent = "WebSocket Connected";
        connectionStatus.style.color = "green";

        socket.send(JSON.stringify({
            type: "sync",
            after: lastMessageId
        }));
    };

    // When a message arrives

    socket.onmessage = function(event) {
        if (socket !== activeSocket) return;

        let data;

        try {
            data = JSON.parse(event.data);
        } catch (error) {
            console.error("Invalid WebSocket response:", error);
            return;
        }

        switch (data.type) {
            case "message":
                saveMessage(data.payload);
                acknowledgeReceivedMessage(data.payload);
                break;

            case "syncResult": {
                const history = data.payload || [];

                history.forEach(msg => {
                    saveMessage(msg);
                    acknowledgeReceivedMessage(msg);
                });

                break;
            }

            case "ack":
                if (data.payload && data.payload.messageId) {
                    acknowledgeMessage(data.payload.messageId);
                }

                chatStatus.textContent =
                    "Message accepted by server";
                break;

            case "error":
                chatStatus.textContent =
                    data.message || "Server error";
                break;

            default:
                console.warn("Unknown WebSocket message type:", data.type);
        }
    };

    // When connection closes

    socket.onclose = function() {
        if (socket !== activeSocket) return;

        connectionStatus.textContent = "Disconnected";
        connectionStatus.style.color = "red";

        if (protocol.value === "websocket") {
            const delay = Math.min(
                1000 * Math.pow(2, reconnectAttempts),
                10000
            );

            reconnectAttempts++;

            reconnectTimer = setTimeout(
                startWebSocket,
                delay
            );
        }
    };

    socket.onerror = function() {
        if (socket !== activeSocket) return;

        connectionStatus.textContent = "Connection error";
        connectionStatus.style.color = "red";
    };
}

// Send using WebSocket

function sendWebSocket(message) {
    if (!socket || socket.readyState !== WebSocket.OPEN) {
        throw new Error("WebSocket is disconnected");
    }

    if (message.groupId != null) {
        throw new Error("Group messages must use HTTP");
    }

    const payload = {
        messageId: message.clientMessageId,
        senderId: String(currentUser.id),
        receiverId: String(message.recipientId),
        content: message.content,
        timestamp: Date.now()
    };

    socket.send(JSON.stringify({
        type: "send",
        payload: payload
    }));
}

// Close WebSocket connection

function stopWebSocket() {
    clearTimeout(reconnectTimer);

    reconnectTimer = null;

    if (socket !== null) {
        const oldSocket = socket;

        socket = null;

        oldSocket.close();
    }
}

// Pending messages

let pendingMessages = new Map();
let retrying = false;

function pendingKey() {
    return "linkup_pending_" + currentUser.id;
}

function savePending() {
    localStorage.setItem(
        pendingKey(),
        JSON.stringify([...pendingMessages.values()])
    );
}

function loadPending() {
    const saved = JSON.parse(
        localStorage.getItem(pendingKey()) || "[]"
    );

    saved.forEach(msg => {
        pendingMessages.set(msg.clientMessageId, msg);
    });
}

function acknowledgeMessage(id) {
    pendingMessages.delete(id);
    savePending();
}

// Retry pending messages

async function retryPending() {
    if (retrying || !currentUser) return;

    retrying = true;

    try {
        for (const msg of pendingMessages.values()) {
            if (protocol.value === "http" || msg.groupId != null) {
                await sendHTTP(msg);
                acknowledgeMessage(msg.clientMessageId);
            } else {
                sendWebSocket(msg);
            }
        }
    } catch (error) {
        console.error("Pending message retry failed:", error);
        chatStatus.textContent = "Waiting for connection...";
    } finally {
        retrying = false;
    }
}

// Send message form

messageForm.addEventListener("submit", function(e) {
    e.preventDefault();

    if (selectedChat === null || !messageInput.value.trim()) {
        return;
    }

    const msg = {
        clientMessageId: generateUUID(),
        content: messageInput.value.trim()
    };

    if (selectedType === "group") {
        msg.groupId = selectedChat;
    } else {
        msg.recipientId = selectedChat;
    }

    pendingMessages.set(msg.clientMessageId, msg);
    savePending();

    messageInput.value = "";

    retryPending();
});

// Change communication protocol

protocol.addEventListener("change", function() {
    stopHTTP();
    stopWebSocket();

    if (protocol.value === "http") {
        startHTTP();
    } else {
        startWebSocket();
    }
});

// Retry pending messages periodically

setInterval(retryPending, 3000);

// Create a group

document.getElementById("createGroupBtn")
    .addEventListener("click", async function() {

        const nameInput = prompt("Enter group name:");

        if (nameInput === null) return;

        const name = nameInput.trim();

        if (!name) {
            chatStatus.textContent = "Please enter a group name.";
            return;
        }

        try {
            // Refresh users before displaying member options

            await loadUsers();

            const selectableUsers = availableUsers.filter(
                user => String(user.id) !== String(currentUser.id)
            );

            if (selectableUsers.length === 0) {
                chatStatus.textContent =
                    "No other users are available to add.";
                return;
            }

            // Display available users

            const userOptions = selectableUsers
                .map(user => `${user.id}: ${user.username}`)
                .join("\n");

            const selectedInput = prompt(
                "Enter the ID(s) of the member(s) to add, separated by commas:\n\n" +
                userOptions
            );

            if (selectedInput === null || !selectedInput.trim()) {
                chatStatus.textContent =
                    "Group creation cancelled. Select at least one member.";
                return;
            }

            // Validate selected member IDs

            const allowedIds = new Set(
                selectableUsers.map(user => Number(user.id))
            );

            const memberIds = [...new Set(
                selectedInput.split(",")
                    .map(value => Number(value.trim()))
                    .filter(id =>
                        Number.isInteger(id) &&
                        allowedIds.has(id)
                    )
            )];

            if (memberIds.length === 0) {
                chatStatus.textContent =
                    "No valid members selected. Enter the ID of at least one listed user.";
                return;
            }

            // Send group creation request

            const response = await fetch("/api/groups", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                credentials: "same-origin",
                body: JSON.stringify({
                    name: name,
                    memberIds: memberIds
                })
            });

            if (!response.ok) {
                let errorMessage = "Could not create group.";

                try {
                    const errorBody = await response.json();

                    errorMessage =
                        errorBody.message ||
                        errorBody.description ||
                        errorMessage;

                } catch (_) {
                    errorMessage = "Could not create group. Please try again.";
                }

                throw new Error(errorMessage);
            }

            const createdGroup = await response.json();

            await loadGroups();

            chatStatus.textContent = "Group created successfully.";

            if (createdGroup && createdGroup.id != null) {
                selectChat(
                    createdGroup.id,
                    createdGroup.name || name,
                    "group"
                );
            }

        } catch (error) {
            console.error("Group creation failed:", error);

            chatStatus.textContent =
                error.message || "Could not create group.";
        }
    });

// Logout

document.getElementById("logoutBtn")
    .addEventListener("click", async function() {

        try {
            const response = await fetch("/api/logout", {
                method: "POST",
                credentials: "same-origin"
            });

            if (!response.ok) {
                throw new Error("Logout failed");
            }

            stopHTTP();
            stopWebSocket();

            window.location.href = "index.html";

        } catch (error) {
            chatStatus.textContent = error.message;
        }
    });

// Initialize application

async function initializeApp() {
    try {
        const loggedIn = await loadCurrentUser();

        if (!loggedIn || !currentUser) return;

        loadPending();

        await loadUsers();
        await loadGroups();

        if (protocol.value === "http") {
            startHTTP();
        } else {
            startWebSocket();
        }

        retryPending();

    } catch (error) {
        chatStatus.textContent = "Failed to load application";
        console.error(error);
    }
}

// Start the application

initializeApp();