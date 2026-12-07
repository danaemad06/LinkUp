const metricsContainer = document.getElementById("metricsContainer");
const metricsStatus = document.getElementById("metricsStatus");
const lastUpdated = document.getElementById("lastUpdated");

let loadingMetrics = false;

async function loadMetrics() {

    if (loadingMetrics) return;
    loadingMetrics = true;

    try {
        const response = await fetch("/api/metrics");

        if (!response.ok) {
            throw new Error("Failed to load metrics");
        }

        const metrics = await response.json();

        metricsContainer.innerHTML = "";

        Object.entries(metrics).forEach(([key, value]) => {

            const card = document.createElement("div");
            card.className = "metric-card";

            const title = document.createElement("h3");
            title.textContent = key;

            const number = document.createElement("p");
            number.textContent = typeof value === "object"
                ? JSON.stringify(value)
                : value;

            card.appendChild(title);
            card.appendChild(number);

            metricsContainer.appendChild(card);
        });

        metricsStatus.textContent = "Live - Connected";
        metricsStatus.style.color = "green";

        lastUpdated.textContent =
            new Date().toLocaleTimeString();

    } catch (error) {

        metricsStatus.textContent = "Disconnected";
        metricsStatus.style.color = "red";

    } finally {
        loadingMetrics = false;
    }
}

loadMetrics();

setInterval(loadMetrics, 1000);