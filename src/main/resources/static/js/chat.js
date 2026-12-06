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

    const response = await fetch("/api/users");

    if (!response.ok) {
        throw new Error("Unable to load users");
    }

    const users = await response.json();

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

    const response = await fetch("/api/groups");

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
}

// Display messages for the selected conversation
function renderMessages() {

    messages.replaceChildren();

    if (selectedChat === null) {
        return;
    }

    const history = Array.from(messageHistory.values());

    history.sort((a, b) => a.id - b.id);

    history.forEach(msg => {

        const isMine =
            String(msg.senderId) === String(currentUser.id);

        let belongsToChat = false;

        if (selectedType === "group") {

            belongsToChat =
                String(msg.groupId) === String(selectedChat);

        } else {

            belongsToChat = msg.groupId == null && (

                (isMine &&
                 String(msg.recipientId) === String(selectedChat))

                ||

                (!isMine &&
                 String(msg.senderId) === String(selectedChat) &&
                 String(msg.recipientId) === String(currentUser.id))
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

    if (msg.id == null) {
        return;
    }

    messageHistory.set(String(msg.id), msg);

    renderMessages();
}// Generate a unique ID for each message
	function generateUUID() {

	    if (typeof crypto.randomUUID === "function") {
	        return crypto.randomUUID();
	    }

	    return "10000000-1000-4000-8000-100000000000"
	        .replace(/[018]/g, c =>
	            (Number(c) ^ crypto.getRandomValues(
	                new Uint8Array(1)
	            )[0] & 15 >> Number(c) / 4).toString(16)
	        );
	}

	// Send a message using HTTP
	async function sendHTTP(message) {

	    const response = await fetch("/api/messages", {

	        method: "POST",

	        headers: {
	            "Content-Type": "application/json"
	        },

	        body: JSON.stringify(message)
	    });

	    if (!response.ok) {
	        throw new Error("Message could not be sent");
	    }

	    const savedMessage = await response.json();

	    saveMessage(savedMessage);

	    return savedMessage;
	}

	// Prevent overlapping polling requests
	let isPolling = false;

	// Receive new messages using HTTP
	async function pollMessages() {

	    if (isPolling) {
	        return;
	    }

	    isPolling = true;

	    try {

	        const response = await fetch(
	            "/api/messages?after=" + lastMessageId
	        );

	        if (!response.ok) {
	            throw new Error("Connection failed");
	        }

	        const newMessages = await response.json();

	        newMessages.sort((a, b) => a.id - b.id);

	        newMessages.forEach(msg => {

	            saveMessage(msg);

	            lastMessageId = Math.max(
	                lastMessageId, Number(msg.id)
	            );
	        });

	        connectionStatus.textContent = "HTTP Connected";
	        connectionStatus.style.color = "green";

	    } catch (error) {

	        connectionStatus.textContent = "Disconnected";
	        connectionStatus.style.color = "red";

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

	    const url = scheme + "//" + location.host + "/ws";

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

	        const data = JSON.parse(event.data);

	        switch (data.type) {

	            case "message":
	                saveMessage(data.payload);
	                break;

	            case "syncResult":

	                const history = data.payload;

	                history.sort((a, b) => a.id - b.id);

	                history.forEach(msg => {
	                    saveMessage(msg);
	                });

	                history.forEach(msg => {
	                    lastMessageId = Math.max(
	                        lastMessageId,
	                        Number(msg.id)
	                    );
	                });

	                break;

	            case "ack":
				acknowledgeMessage(data.payload.clientMessageId);
	                chatStatus.textContent =
	                    "Message accepted by server";
	                break;

	            case "error":
	                chatStatus.textContent =
	                    data.message || "Server error";
	                break;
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
	                startWebSocket, delay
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

	    socket.send(JSON.stringify({
	        type: "send",
	        payload: message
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

	async function retryPending() {
	    if (retrying || !currentUser) return;

	    retrying = true;

	    try {
	        for (const msg of pendingMessages.values()) {
	            if (protocol.value === "http") {
	                await sendHTTP(msg);
	                acknowledgeMessage(msg.clientMessageId);
	            } else {
	                sendWebSocket(msg);
	            }
	        }
	    } catch (error) {
	        chatStatus.textContent = "Waiting for connection...";
	    } finally {
	        retrying = false;
	    }
	}

	messageForm.addEventListener("submit", function(e) {
	    e.preventDefault();

	    if (selectedChat === null || !messageInput.value.trim()) {
	        return;
	    }

	    const msg = {
	        clientMessageId: generateUUID(),
	        content: messageInput.value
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

	protocol.addEventListener("change", function() {
	    stopHTTP();
	    stopWebSocket();

	    if (protocol.value === "http") {
	        startHTTP();
	    } else {
	        startWebSocket();
	    }
	});

	setInterval(retryPending, 3000);
	
	
	
	document.getElementById("createGroupBtn")
	    .addEventListener("click", async function() {

	    const name = prompt("Enter group name:");

	    if (!name || !name.trim()) return;

	    try {
	        const response = await fetch("/api/groups", {
	            method: "POST",
	            headers: {
	                "Content-Type": "application/json"
	            },
	            body: JSON.stringify({
	                name: name.trim()
	            })
	        });

	        if (!response.ok) {
	            throw new Error("Could not create group");
	        }

	        await loadGroups();

	        chatStatus.textContent = "Group created successfully";

	    } catch (error) {
	        chatStatus.textContent = error.message;
	    }
	});

	document.getElementById("logoutBtn")
	    .addEventListener("click", async function() {

	    try {
	        const response = await fetch("/api/logout", {
	            method: "POST"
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
	async function initializeApp() {
	    try {
	        await loadCurrentUser();

	        if (!currentUser) return;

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

	initializeApp();