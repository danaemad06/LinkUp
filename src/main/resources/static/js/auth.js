const form = document.getElementById("authForm");
const message = document.getElementById("message");
const registerBtn = document.getElementById("registerBtn");

async function authenticate(action) {

    const username = document.getElementById("username").value.trim();
    const password = document.getElementById("password").value;

    if (!username || !password) {
        message.textContent = "Please fill in all fields.";
        return;
    }

    try {

        const response = await fetch("/api/" + action, {
            method: "POST",
            headers: {
                "Content-Type": "application/json"
            },
            credentials: "same-origin",
            body: JSON.stringify({
                username: username,
                password: password
            })
        });

        if (response.ok) {

            if (action === "login") {
                window.location.href = "chat.html";
            } else {
                message.style.color = "green";
                message.textContent = "Registration successful! Please log in.";
            }

        } else {
            message.style.color = "red";
            message.textContent = await response.text()
                || "Authentication failed.";
        }

    } catch (error) {
        message.style.color = "red";
        message.textContent = "Cannot connect to the server.";
    }
}

form.addEventListener("submit", function(event) {
    event.preventDefault();
    authenticate("login");
});

registerBtn.addEventListener("click", function() {
    authenticate("register");
});