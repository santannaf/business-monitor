(function () {
    "use strict";

    const state = {
        selectedTeam: "",
        searchText: "",
        monitors: [],
        teams: [],
        refreshIntervalSeconds: 60,
        refreshTimer: null,
        currentMonitorId: null
    };

    const elements = {
        applicationName: document.getElementById("application-name"),
        refreshIndicator: document.getElementById("refresh-indicator"),
        searchInput: document.getElementById("search-input"),
        teamList: document.getElementById("team-list"),
        teamCountAll: document.getElementById("team-count-all"),
        cardsGrid: document.getElementById("cards-grid"),
        cardsEmpty: document.getElementById("cards-empty"),
        modal: document.getElementById("details-modal"),
        modalBackdrop: document.getElementById("modal-backdrop"),
        modalClose: document.getElementById("modal-close"),
        modalTitle: document.getElementById("modal-title"),
        modalDetails: document.getElementById("modal-details"),
        modalExecute: document.getElementById("modal-execute")
    };

    function init() {
        bindEvents();
        loadDashboardConfig()
            .then(() => Promise.all([loadTeams(), loadMonitors()]))
            .then(() => startAutoRefresh());
    }

    function bindEvents() {
        elements.searchInput.addEventListener("input", function (event) {
            state.searchText = event.target.value.trim().toLowerCase();
            renderMonitors();
        });
        elements.modalBackdrop.addEventListener("click", closeModal);
        elements.modalClose.addEventListener("click", closeModal);
        elements.modalExecute.addEventListener("click", function () {
            if (state.currentMonitorId) {
                executeMonitor(state.currentMonitorId).then(detail => renderModal(detail));
            }
        });
        document.addEventListener("keydown", function (event) {
            if (event.key === "Escape") {
                closeModal();
            }
        });
    }

    function loadDashboardConfig() {
        return fetchJson("/api/config/dashboard").then(config => {
            if (config && config.applicationName) {
                elements.applicationName.textContent = config.applicationName;
                document.title = config.applicationName;
            }
            if (config && typeof config.refreshIntervalSeconds === "number" && config.refreshIntervalSeconds > 0) {
                state.refreshIntervalSeconds = config.refreshIntervalSeconds;
                elements.refreshIndicator.textContent = "Auto-refresh: " + state.refreshIntervalSeconds + "s";
            }
        }).catch(() => {});
    }

    function loadTeams() {
        return fetchJson("/api/teams").then(teams => {
            state.teams = Array.isArray(teams) ? teams : [];
            renderTeams();
        });
    }

    function loadMonitors() {
        const url = state.selectedTeam
            ? "/api/monitors?team=" + encodeURIComponent(state.selectedTeam)
            : "/api/monitors";
        return fetchJson(url).then(monitors => {
            state.monitors = Array.isArray(monitors) ? monitors : [];
            renderMonitors();
            updateTeamCounts();
        });
    }

    function renderTeams() {
        const items = [];
        items.push(createTeamItem("", "Todos", totalMonitorCount()));
        state.teams.forEach(team => {
            items.push(createTeamItem(team.name, team.name, team.monitorCount));
        });
        elements.teamList.innerHTML = "";
        items.forEach(item => elements.teamList.appendChild(item));
        highlightSelectedTeam();
    }

    function createTeamItem(value, label, count) {
        const li = document.createElement("li");
        li.className = "team-list__item";
        li.tabIndex = 0;
        li.dataset.team = value;
        li.innerHTML = "<span class=\"team-list__name\"></span><span class=\"team-list__count\"></span>";
        li.querySelector(".team-list__name").textContent = label;
        li.querySelector(".team-list__count").textContent = String(count);
        li.addEventListener("click", () => selectTeam(value));
        li.addEventListener("keydown", function (event) {
            if (event.key === "Enter" || event.key === " ") {
                event.preventDefault();
                selectTeam(value);
            }
        });
        return li;
    }

    function totalMonitorCount() {
        return state.teams.reduce((sum, team) => sum + (team.monitorCount || 0), 0);
    }

    function updateTeamCounts() {
        elements.teamCountAll.textContent = String(totalMonitorCount());
    }

    function selectTeam(team) {
        state.selectedTeam = team;
        loadMonitors();
        highlightSelectedTeam();
    }

    function highlightSelectedTeam() {
        const items = elements.teamList.querySelectorAll(".team-list__item");
        items.forEach(item => {
            if (item.dataset.team === state.selectedTeam) {
                item.classList.add("team-list__item--active");
            } else {
                item.classList.remove("team-list__item--active");
            }
        });
    }

    function renderMonitors() {
        const filtered = filterMonitors(state.monitors);
        elements.cardsGrid.innerHTML = "";
        if (filtered.length === 0) {
            const message = document.createElement("p");
            message.className = "cards__empty";
            message.textContent = state.searchText
                ? "Nenhuma monitoria corresponde à busca."
                : "Nenhuma monitoria encontrada.";
            elements.cardsGrid.appendChild(message);
            return;
        }
        filtered.forEach(monitor => elements.cardsGrid.appendChild(createCard(monitor)));
    }

    function filterMonitors(list) {
        if (!state.searchText) {
            return list;
        }
        return list.filter(monitor => {
            const haystack = [monitor.name, monitor.team, monitor.id]
                .filter(Boolean)
                .join(" ")
                .toLowerCase();
            return haystack.includes(state.searchText);
        });
    }

    function createCard(monitor) {
        const card = document.createElement("article");
        card.className = "card " + cardModifier(monitor);
        card.tabIndex = 0;
        card.dataset.monitorId = monitor.id;
        card.innerHTML =
            "<div class=\"card__team\"></div>" +
            "<h3 class=\"card__title\"></h3>" +
            "<div class=\"card__status\"></div>" +
            "<div class=\"card__meta\"></div>" +
            "<div class=\"card__actions\">" +
            "<button type=\"button\" class=\"card__button\" data-action=\"execute\">Executar agora</button>" +
            "<button type=\"button\" class=\"card__button card__button--secondary\" data-action=\"details\">Ver detalhes</button>" +
            "</div>";
        card.querySelector(".card__team").textContent = monitor.team || "";
        card.querySelector(".card__title").textContent = monitor.name || monitor.id;
        card.querySelector(".card__status").textContent = statusLabel(monitor);
        card.querySelector(".card__meta").textContent = metaLabel(monitor);

        card.querySelector("[data-action=\"execute\"]").addEventListener("click", function (event) {
            event.stopPropagation();
            executeMonitor(monitor.id).then(() => loadMonitors());
        });
        card.querySelector("[data-action=\"details\"]").addEventListener("click", function (event) {
            event.stopPropagation();
            openDetails(monitor.id);
        });
        card.addEventListener("click", () => openDetails(monitor.id));
        return card;
    }

    function cardModifier(monitor) {
        if (monitor.awaitingFirstExecution) {
            return "awaiting";
        }
        if (monitor.status === "OK") {
            return "ok";
        }
        if (monitor.status === "NOT_OK") {
            return "not-ok";
        }
        return "awaiting";
    }

    function statusLabel(monitor) {
        if (monitor.awaitingFirstExecution) {
            return "Aguardando primeira execução";
        }
        if (monitor.status === "OK") {
            return "OK";
        }
        if (monitor.status === "NOT_OK") {
            return "NOT_OK";
        }
        return "Aguardando primeira execução";
    }

    function metaLabel(monitor) {
        if (monitor.awaitingFirstExecution || !monitor.lastExecutionAt) {
            return "Última execução: --";
        }
        return "Última execução: " + formatInstant(monitor.lastExecutionAt);
    }

    function formatInstant(value) {
        try {
            const date = new Date(value);
            return date.toLocaleString();
        } catch (e) {
            return value;
        }
    }

    function openDetails(monitorId) {
        state.currentMonitorId = monitorId;
        fetchJson("/api/monitors/" + encodeURIComponent(monitorId)).then(renderModal);
    }

    function renderModal(detail) {
        if (!detail) {
            return;
        }
        state.currentMonitorId = detail.id;
        elements.modalTitle.textContent = detail.name || detail.id;
        elements.modalDetails.innerHTML = "";
        const entries = [
            ["ID", detail.id],
            ["Time", detail.team],
            ["Descrição", detail.description || "—"],
            ["Severidade", detail.severity],
            ["Habilitada", detail.enabled ? "Sim" : "Não"],
            ["Cron", detail.cron || "—"],
            ["Método", detail.method || "—"],
            ["URL", detail.url || "—"],
            ["Status esperado", detail.expectedHttpStatus],
            ["JSON path", detail.jsonPath || "—"],
            ["Operador", detail.operator || "—"],
            ["Valor esperado", detail.expectedValue || "—"],
            ["Status atual", detail.awaitingFirstExecution ? "Aguardando primeira execução" : detail.status],
            ["Última execução", detail.lastExecutionAt ? formatInstant(detail.lastExecutionAt) : "—"],
            ["Duração (ms)", typeof detail.durationMillis === "number" ? detail.durationMillis : "—"],
            ["Mensagem", detail.message || "—"],
            ["Erro", detail.errorMessage || "—"]
        ];
        entries.forEach(([label, value]) => {
            const dt = document.createElement("dt");
            dt.textContent = label;
            const dd = document.createElement("dd");
            dd.textContent = value === null || value === undefined ? "—" : String(value);
            elements.modalDetails.appendChild(dt);
            elements.modalDetails.appendChild(dd);
        });
        elements.modal.classList.add("is-open");
        elements.modal.setAttribute("aria-hidden", "false");
    }

    function closeModal() {
        elements.modal.classList.remove("is-open");
        elements.modal.setAttribute("aria-hidden", "true");
        state.currentMonitorId = null;
    }

    function executeMonitor(monitorId) {
        return fetch("/api/monitors/" + encodeURIComponent(monitorId) + "/execute", {
            method: "POST",
            headers: { "Accept": "application/json" }
        }).then(response => {
            if (!response.ok) {
                throw new Error("execute failed");
            }
            return response.json();
        });
    }

    function startAutoRefresh() {
        stopAutoRefresh();
        const intervalMillis = state.refreshIntervalSeconds * 1000;
        state.refreshTimer = window.setInterval(() => {
            loadTeams();
            loadMonitors();
        }, intervalMillis);
    }

    function stopAutoRefresh() {
        if (state.refreshTimer) {
            window.clearInterval(state.refreshTimer);
            state.refreshTimer = null;
        }
    }

    function fetchJson(url) {
        return fetch(url, { headers: { "Accept": "application/json" } }).then(response => {
            if (!response.ok) {
                throw new Error("request failed: " + url);
            }
            return response.json();
        });
    }

    document.addEventListener("DOMContentLoaded", init);
})();
