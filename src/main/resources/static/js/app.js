(function () {
    "use strict";

    var state = {
        selectedTeam: "",
        selectedStatus: "",
        searchText: "",
        monitors: [],
        teams: [],
        refreshIntervalSeconds: 60,
        refreshTimer: null,
        currentMonitorId: null,
        lastFocusedElement: null,
        loaded: false
    };

    var elements = {
        applicationName: document.getElementById("application-name"),
        refreshIndicator: document.getElementById("refresh-indicator"),
        refreshButton: document.getElementById("refresh-button"),
        themeToggle: document.getElementById("theme-toggle"),
        menuToggle: document.getElementById("menu-toggle"),
        sidebar: document.getElementById("sidebar"),
        sidebarBackdrop: document.getElementById("sidebar-backdrop"),
        searchInput: document.getElementById("search-input"),
        statusList: document.getElementById("status-list"),
        statusCountAll: document.getElementById("status-count-all"),
        statusCountOk: document.getElementById("status-count-ok"),
        statusCountNotOk: document.getElementById("status-count-not-ok"),
        statusCountAwaiting: document.getElementById("status-count-awaiting"),
        teamList: document.getElementById("team-list"),
        teamCountAll: document.getElementById("team-count-all"),
        healthCountOk: document.getElementById("health-count-ok"),
        healthCountNotOk: document.getElementById("health-count-not-ok"),
        healthCountAwaiting: document.getElementById("health-count-awaiting"),
        cardsGrid: document.getElementById("cards-grid"),
        modal: document.getElementById("details-modal"),
        modalBackdrop: document.getElementById("modal-backdrop"),
        modalContent: document.querySelector(".modal__content"),
        modalClose: document.getElementById("modal-close"),
        modalCloseFooter: document.getElementById("modal-close-footer"),
        modalTitle: document.getElementById("modal-title"),
        modalTeam: document.getElementById("modal-team"),
        modalSeverity: document.getElementById("modal-severity"),
        modalStatusPill: document.getElementById("modal-status-pill"),
        modalBody: document.getElementById("modal-body"),
        modalExecute: document.getElementById("modal-execute")
    };

    var ICONS = {
        check: '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M5 12l4 4 10-10" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/></svg>',
        alert: '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M12 9v4M12 17h.01M10.3 3.86 1.82 18a2 2 0 0 0 1.73 3h16.9a2 2 0 0 0 1.73-3L13.7 3.86a2 2 0 0 0-3.4 0z" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>',
        clock: '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="2"/><path d="M12 7v5l3 2" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>',
        play: '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M6 4v16l14-8z" fill="currentColor"/></svg>',
        info: '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="2"/><path d="M12 8h.01M11 12h1v5h1" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>',
        clockSmall: '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><circle cx="12" cy="12" r="9" fill="none" stroke="currentColor" stroke-width="2"/><path d="M12 7v5l3 2" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>',
        copy: '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><rect x="9" y="9" width="11" height="11" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><path d="M5 15V5a2 2 0 0 1 2-2h10" fill="none" stroke="currentColor" stroke-width="2"/></svg>',
        check2: '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M5 12l4 4 10-10" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/></svg>',
        empty: '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><circle cx="11" cy="11" r="7" fill="none" stroke="currentColor" stroke-width="2"/><path d="m20 20-3.5-3.5" stroke="currentColor" stroke-width="2" stroke-linecap="round" fill="none"/></svg>',
        warning: '<svg viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M12 9v4M12 17h.01M10.3 3.86 1.82 18a2 2 0 0 0 1.73 3h16.9a2 2 0 0 0 1.73-3L13.7 3.86a2 2 0 0 0-3.4 0z" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>'
    };

    var SEVERITY_LABEL = { URGENT: "Urgent", ALERT: "Alert" };
    var STATUS_LABELS = { OK: "OK", NOT_OK: "Falhou", AWAITING: "Aguardando" };

    function init() {
        renderSkeletons(6);
        bindEvents();
        loadDashboardConfig()
            .then(function () { return Promise.all([loadTeams(), loadMonitors()]); })
            .then(function () { startAutoRefresh(); });
    }

    function bindEvents() {
        elements.searchInput.addEventListener("input", function (event) {
            state.searchText = event.target.value.trim().toLowerCase();
            renderMonitors();
        });

        elements.refreshButton.addEventListener("click", function () {
            spinRefreshIcon();
            loadTeams();
            loadMonitors();
        });

        elements.themeToggle.addEventListener("click", function () {
            if (window.Theme && typeof window.Theme.cycle === "function") {
                window.Theme.cycle();
            }
        });

        elements.menuToggle.addEventListener("click", toggleSidebar);
        elements.sidebarBackdrop.addEventListener("click", closeSidebar);

        bindFilterList(elements.statusList, "data-status", function (value) {
            state.selectedStatus = value;
            highlightFilterList(elements.statusList, "data-status", state.selectedStatus);
            renderMonitors();
        });

        elements.modalBackdrop.addEventListener("click", closeModal);
        elements.modalClose.addEventListener("click", closeModal);
        elements.modalCloseFooter.addEventListener("click", closeModal);
        elements.modalExecute.addEventListener("click", function () {
            if (state.currentMonitorId) {
                executeMonitor(state.currentMonitorId).then(function (detail) { renderModal(detail); });
            }
        });

        document.addEventListener("keydown", function (event) {
            if (event.key === "Escape") {
                if (elements.modal.classList.contains("is-open")) {
                    closeModal();
                } else if (elements.sidebar.classList.contains("sidebar--open")) {
                    closeSidebar();
                }
                return;
            }
            if (event.key === "/" && !isEditableFocus()) {
                event.preventDefault();
                elements.searchInput.focus();
                elements.searchInput.select();
                return;
            }
            if (event.key === "Tab" && elements.modal.classList.contains("is-open")) {
                trapFocus(event);
            }
        });
    }

    function bindFilterList(list, attribute, onSelect) {
        list.addEventListener("click", function (event) {
            var item = event.target.closest("[" + attribute + "]");
            if (!item) return;
            onSelect(item.getAttribute(attribute));
        });
        list.addEventListener("keydown", function (event) {
            if (event.key !== "Enter" && event.key !== " ") return;
            var item = event.target.closest("[" + attribute + "]");
            if (!item) return;
            event.preventDefault();
            onSelect(item.getAttribute(attribute));
        });
    }

    function isEditableFocus() {
        var el = document.activeElement;
        if (!el) return false;
        var tag = el.tagName;
        return tag === "INPUT" || tag === "TEXTAREA" || tag === "SELECT" || el.isContentEditable;
    }

    function loadDashboardConfig() {
        return fetchJson("/api/config/dashboard").then(function (config) {
            if (config && config.applicationName) {
                elements.applicationName.textContent = config.applicationName;
                document.title = config.applicationName;
            }
            if (config && typeof config.refreshIntervalSeconds === "number" && config.refreshIntervalSeconds > 0) {
                state.refreshIntervalSeconds = config.refreshIntervalSeconds;
                elements.refreshIndicator.textContent = "Auto-refresh: " + state.refreshIntervalSeconds + "s";
            }
        }).catch(function () {});
    }

    function loadTeams() {
        return fetchJson("/api/teams").then(function (teams) {
            state.teams = Array.isArray(teams) ? teams : [];
            renderTeams();
        }).catch(function () {});
    }

    function loadMonitors() {
        var url = state.selectedTeam
            ? "/api/monitors?team=" + encodeURIComponent(state.selectedTeam)
            : "/api/monitors";
        return fetchJson(url).then(function (monitors) {
            state.monitors = Array.isArray(monitors) ? monitors : [];
            state.loaded = true;
            renderMonitors();
            updateCounters();
        }).catch(function (error) {
            renderError(error);
        });
    }

    function renderTeams() {
        var items = [];
        items.push(createFilterItem("data-team", "", "Todos", totalTeamCount(), null));
        state.teams.forEach(function (team) {
            items.push(createFilterItem("data-team", team.name, team.name, team.monitorCount, null));
        });
        elements.teamList.innerHTML = "";
        items.forEach(function (item) { elements.teamList.appendChild(item); });
        highlightFilterList(elements.teamList, "data-team", state.selectedTeam);
        bindFilterList(elements.teamList, "data-team", function (value) {
            state.selectedTeam = value;
            highlightFilterList(elements.teamList, "data-team", state.selectedTeam);
            closeSidebar();
            loadMonitors();
        });
    }

    function createFilterItem(attribute, value, label, count) {
        var li = document.createElement("li");
        li.className = "filter-list__item";
        li.tabIndex = 0;
        li.setAttribute("role", "button");
        li.setAttribute("aria-pressed", "false");
        li.setAttribute(attribute, value);
        var labelSpan = document.createElement("span");
        labelSpan.className = "filter-list__label";
        labelSpan.textContent = label;
        var countSpan = document.createElement("span");
        countSpan.className = "filter-list__count";
        countSpan.textContent = String(count);
        li.appendChild(labelSpan);
        li.appendChild(countSpan);
        return li;
    }

    function highlightFilterList(list, attribute, currentValue) {
        var items = list.querySelectorAll("[" + attribute + "]");
        items.forEach(function (item) {
            var match = item.getAttribute(attribute) === currentValue;
            item.classList.toggle("filter-list__item--active", match);
            item.setAttribute("aria-pressed", match ? "true" : "false");
        });
    }

    function totalTeamCount() {
        return state.teams.reduce(function (sum, team) { return sum + (team.monitorCount || 0); }, 0);
    }

    function statusKey(monitor) {
        if (monitor.awaitingFirstExecution) return "AWAITING";
        if (monitor.status === "OK") return "OK";
        if (monitor.status === "NOT_OK") return "NOT_OK";
        return "AWAITING";
    }

    function updateCounters() {
        var counts = { OK: 0, NOT_OK: 0, AWAITING: 0 };
        state.monitors.forEach(function (monitor) { counts[statusKey(monitor)] += 1; });
        var total = state.monitors.length;

        elements.healthCountOk.textContent = String(counts.OK);
        elements.healthCountNotOk.textContent = String(counts.NOT_OK);
        elements.healthCountAwaiting.textContent = String(counts.AWAITING);

        elements.statusCountAll.textContent = String(total);
        elements.statusCountOk.textContent = String(counts.OK);
        elements.statusCountNotOk.textContent = String(counts.NOT_OK);
        elements.statusCountAwaiting.textContent = String(counts.AWAITING);

        elements.teamCountAll.textContent = String(totalTeamCount());
    }

    function renderMonitors() {
        if (!state.loaded) return;
        var filtered = filterMonitors(state.monitors);
        elements.cardsGrid.innerHTML = "";
        if (filtered.length === 0) {
            elements.cardsGrid.appendChild(emptyStateElement());
            return;
        }
        filtered.forEach(function (monitor) {
            elements.cardsGrid.appendChild(createCard(monitor));
        });
    }

    function filterMonitors(list) {
        return list.filter(function (monitor) {
            if (state.selectedStatus && statusKey(monitor) !== state.selectedStatus) return false;
            if (state.searchText) {
                var haystack = [monitor.name, monitor.team, monitor.id].filter(Boolean).join(" ").toLowerCase();
                if (haystack.indexOf(state.searchText) === -1) return false;
            }
            return true;
        });
    }

    function emptyStateElement() {
        var wrapper = document.createElement("div");
        wrapper.className = "cards__empty";
        var icon = document.createElement("div");
        icon.className = "cards__empty-icon";
        icon.innerHTML = ICONS.empty;
        var title = document.createElement("p");
        title.className = "cards__empty-title";
        var description = document.createElement("p");
        description.className = "cards__empty-description";

        if (state.searchText) {
            title.textContent = "Sem resultados";
            description.textContent = "Nenhuma monitoria corresponde à busca por \"" + state.searchText + "\".";
        } else if (state.selectedStatus) {
            title.textContent = "Sem monitorias neste status";
            description.textContent = "Tente outro filtro ou aguarde a próxima execução.";
        } else {
            title.textContent = "Nenhuma monitoria cadastrada";
            description.textContent = "Adicione monitores em application.yml para começar.";
        }

        wrapper.appendChild(icon);
        wrapper.appendChild(title);
        wrapper.appendChild(description);
        return wrapper;
    }

    function renderError(error) {
        var message = (error && error.message) ? error.message : "Não foi possível carregar as monitorias.";
        elements.cardsGrid.innerHTML = "";
        var wrapper = document.createElement("div");
        wrapper.className = "cards__error";
        wrapper.setAttribute("role", "alert");

        var icon = document.createElement("div");
        icon.className = "cards__error-icon";
        icon.innerHTML = ICONS.warning;

        var title = document.createElement("p");
        title.className = "cards__error-title";
        title.textContent = "Erro ao carregar";

        var description = document.createElement("p");
        description.className = "cards__error-description";
        description.textContent = message;

        var retry = document.createElement("button");
        retry.type = "button";
        retry.className = "button button--primary";
        retry.textContent = "Tentar novamente";
        retry.addEventListener("click", function () {
            renderSkeletons(6);
            loadMonitors();
        });

        wrapper.appendChild(icon);
        wrapper.appendChild(title);
        wrapper.appendChild(description);
        wrapper.appendChild(retry);
        elements.cardsGrid.appendChild(wrapper);
    }

    function renderSkeletons(count) {
        elements.cardsGrid.innerHTML = "";
        for (var i = 0; i < count; i++) {
            var skeleton = document.createElement("article");
            skeleton.className = "card card--skeleton";
            skeleton.setAttribute("aria-hidden", "true");
            skeleton.innerHTML =
                '<div class="skeleton-line skeleton-line--sm"></div>' +
                '<div class="skeleton-line skeleton-line--md"></div>' +
                '<div class="skeleton-line skeleton-line--lg"></div>' +
                '<div class="skeleton-line skeleton-line--xs"></div>';
            elements.cardsGrid.appendChild(skeleton);
        }
    }

    function createCard(monitor) {
        var status = statusKey(monitor);
        var modifier = status === "OK" ? "ok" : (status === "NOT_OK" ? "not-ok" : "awaiting");
        var card = document.createElement("article");
        card.className = "card " + modifier + (monitor.severity === "URGENT" ? " card--urgent" : "");
        card.tabIndex = 0;
        card.setAttribute("role", "button");
        card.dataset.monitorId = monitor.id;
        card.setAttribute("aria-label", "Detalhes: " + (monitor.name || monitor.id) + " — " + statusLabel(monitor));

        var lastExec = monitor.lastExecutionAt;
        var lastExecTitle = lastExec ? new Date(lastExec).toISOString() : "";

        card.innerHTML =
            '<header class="card__header">' +
                '<span class="card__team"></span>' +
                severityBadge(monitor.severity) +
            '</header>' +
            '<h3 class="card__title"></h3>' +
            '<div class="card__status">' +
                '<span class="card__status-icon">' + iconForStatus(monitor) + '</span>' +
                '<span class="card__status-text"></span>' +
            '</div>' +
            '<div class="card__meta">' +
                '<div class="card__meta-row card__meta-row--last" title="' + escapeAttr(lastExecTitle) + '">' +
                    ICONS.clockSmall +
                    '<span>Última execução:</span>' +
                    '<span class="card__meta-value"></span>' +
                '</div>' +
            '</div>' +
            '<div class="card__actions">' +
                '<button type="button" class="button button--primary button--small" data-action="execute">' + ICONS.play + 'Executar' + '</button>' +
                '<button type="button" class="button button--ghost button--small" data-action="details">Ver detalhes</button>' +
            '</div>';

        card.querySelector(".card__team").textContent = monitor.team || "—";
        card.querySelector(".card__title").textContent = monitor.name || monitor.id;
        card.querySelector(".card__status-text").textContent = statusLabel(monitor);
        card.querySelector(".card__meta-value").textContent = metaValue(monitor);

        card.querySelector('[data-action="execute"]').addEventListener("click", function (event) {
            event.stopPropagation();
            spinRefreshIcon();
            executeMonitor(monitor.id).then(function () { return loadMonitors(); });
        });
        card.querySelector('[data-action="details"]').addEventListener("click", function (event) {
            event.stopPropagation();
            openDetails(monitor.id, card);
        });
        card.addEventListener("click", function () { openDetails(monitor.id, card); });
        card.addEventListener("keydown", function (event) {
            if (event.key === "Enter" || event.key === " ") {
                event.preventDefault();
                openDetails(monitor.id, card);
            }
        });
        return card;
    }

    function severityBadge(severity) {
        if (severity !== "URGENT" && severity !== "ALERT") return "";
        var modifier = severity === "URGENT" ? "urgent" : "alert";
        var label = SEVERITY_LABEL[severity] || severity;
        return '<span class="card__severity card__severity--' + modifier + '"><span class="card__severity-dot"></span>' + label + '</span>';
    }

    function iconForStatus(monitor) {
        var key = statusKey(monitor);
        if (key === "OK") return ICONS.check;
        if (key === "NOT_OK") return ICONS.alert;
        return ICONS.clock;
    }

    function statusLabel(monitor) {
        var key = statusKey(monitor);
        if (key === "AWAITING") return "Aguardando primeira execução";
        return STATUS_LABELS[key] || key;
    }

    function metaValue(monitor) {
        if (monitor.awaitingFirstExecution || !monitor.lastExecutionAt) return "—";
        return formatRelative(monitor.lastExecutionAt);
    }

    function formatRelative(iso) {
        var date = new Date(iso);
        if (isNaN(date.getTime())) return iso;
        var diffSeconds = Math.round((Date.now() - date.getTime()) / 1000);
        if (diffSeconds < 5) return "agora";
        if (diffSeconds < 60) return "há " + diffSeconds + "s";
        var diffMinutes = Math.round(diffSeconds / 60);
        if (diffMinutes < 60) return "há " + diffMinutes + " min";
        var diffHours = Math.round(diffMinutes / 60);
        if (diffHours < 24) return "há " + diffHours + " h";
        var diffDays = Math.round(diffHours / 24);
        if (diffDays <= 7) return "há " + diffDays + " d";
        return date.toLocaleString();
    }

    function escapeAttr(value) {
        return String(value).replace(/"/g, "&quot;");
    }

    function openDetails(monitorId, originElement) {
        state.currentMonitorId = monitorId;
        state.lastFocusedElement = originElement || document.activeElement;
        fetchJson("/api/monitors/" + encodeURIComponent(monitorId)).then(renderModal);
    }

    function renderModal(detail) {
        if (!detail) return;
        state.currentMonitorId = detail.id;

        elements.modalTitle.textContent = detail.name || detail.id;
        elements.modalTeam.textContent = detail.team || "—";

        var status = statusKey(detail);
        var pill = elements.modalStatusPill;
        pill.className = "modal__status-pill " + (status === "OK" ? "ok" : status === "NOT_OK" ? "not-ok" : "awaiting");
        pill.textContent = statusLabel(detail);

        if (detail.severity === "URGENT" || detail.severity === "ALERT") {
            elements.modalSeverity.hidden = false;
            elements.modalSeverity.className = "modal__severity modal__severity--" + (detail.severity === "URGENT" ? "urgent" : "alert");
            elements.modalSeverity.textContent = SEVERITY_LABEL[detail.severity] || detail.severity;
        } else {
            elements.modalSeverity.hidden = true;
        }

        elements.modalBody.innerHTML = "";
        var sections = [
            {
                heading: "Identificação",
                fields: [
                    ["ID", detail.id],
                    ["Time", detail.team],
                    ["Descrição", detail.description],
                    ["Severidade", detail.severity]
                ]
            },
            {
                heading: "Agendamento",
                fields: [
                    ["Habilitado", detail.enabled ? "Sim" : "Não"],
                    ["Cron", detail.cron, { mono: true }]
                ]
            },
            {
                heading: "Requests",
                subcards: buildRequestSubcards(detail.requests)
            },
            {
                heading: "Validação",
                fields: [
                    ["Status esperado", detail.expectedHttpStatus]
                ],
                subcards: buildRuleSubcards(detail.rules)
            },
            {
                heading: "Última execução",
                fields: [
                    ["Status atual", detail.awaitingFirstExecution ? "Aguardando primeira execução" : detail.status],
                    ["Quando", detail.lastExecutionAt ? formatAbsolute(detail.lastExecutionAt) + " (" + formatRelative(detail.lastExecutionAt) + ")" : "—"],
                    ["Duração", typeof detail.durationMillis === "number" ? detail.durationMillis + " ms" : "—"],
                    ["Mensagem", detail.message],
                    ["Erro", detail.errorMessage]
                ]
            }
        ];

        sections.forEach(function (section) { elements.modalBody.appendChild(buildSection(section)); });

        elements.modal.classList.add("is-open");
        elements.modal.setAttribute("aria-hidden", "false");
        window.setTimeout(function () { elements.modalClose.focus(); }, 0);
    }

    function buildSection(section) {
        var element = document.createElement("section");
        element.className = "modal__section";
        var heading = document.createElement("h3");
        heading.className = "modal__section-heading";
        heading.textContent = section.heading;
        element.appendChild(heading);
        if (section.fields && section.fields.length) {
            var list = document.createElement("dl");
            list.className = "modal__field-list";
            section.fields.forEach(function (field) {
                var key = field[0];
                var value = field[1];
                var opts = field[2] || {};
                var dt = document.createElement("dt");
                dt.className = "modal__field-label";
                dt.textContent = key;
                var dd = document.createElement("dd");
                dd.className = "modal__field-value";
                var rendered = renderFieldValue(value, opts);
                rendered.forEach(function (child) { dd.appendChild(child); });
                list.appendChild(dt);
                list.appendChild(dd);
            });
            element.appendChild(list);
        }
        if (section.subcards && section.subcards.length) {
            var container = document.createElement("div");
            container.className = "modal__subcards";
            section.subcards.forEach(function (subcard) { container.appendChild(buildSubcard(subcard)); });
            element.appendChild(container);
        } else if (section.subcards) {
            var empty = document.createElement("p");
            empty.className = "modal__empty";
            empty.textContent = "—";
            element.appendChild(empty);
        }
        return element;
    }

    function buildSubcard(subcard) {
        var card = document.createElement("article");
        card.className = "modal__subcard";
        if (subcard.title) {
            var title = document.createElement("h4");
            title.className = "modal__subcard-title";
            title.textContent = subcard.title;
            card.appendChild(title);
        }
        var list = document.createElement("dl");
        list.className = "modal__field-list";
        subcard.fields.forEach(function (field) {
            var key = field[0];
            var value = field[1];
            var opts = field[2] || {};
            var dt = document.createElement("dt");
            dt.className = "modal__field-label";
            dt.textContent = key;
            var dd = document.createElement("dd");
            dd.className = "modal__field-value";
            var rendered = renderFieldValue(value, opts);
            rendered.forEach(function (child) { dd.appendChild(child); });
            list.appendChild(dt);
            list.appendChild(dd);
        });
        card.appendChild(list);
        return card;
    }

    function buildRequestSubcards(requests) {
        if (!Array.isArray(requests) || !requests.length) {
            return [];
        }
        return requests.map(function (request) {
            return {
                title: request.id,
                fields: [
                    ["Método", request.method],
                    ["URL", request.url, { mono: true, copy: true }],
                    ["Connect timeout", typeof request.connectTimeoutMillis === "number" ? request.connectTimeoutMillis + " ms" : "—"],
                    ["Read timeout", typeof request.readTimeoutMillis === "number" ? request.readTimeoutMillis + " ms" : "—"]
                ]
            };
        });
    }

    function buildRuleSubcards(rules) {
        if (!Array.isArray(rules) || !rules.length) {
            return [];
        }
        return rules.map(function (rule, index) {
            var fields = [
                ["Source", rule.source],
                ["JSON path", rule.jsonPath, { mono: true }],
                ["Operador", rule.operator]
            ];
            if (rule.compare) {
                fields.push(["Compare source", rule.compare.source]);
                fields.push(["Compare path", rule.compare.jsonPath, { mono: true }]);
            } else {
                fields.push(["Valor esperado", rule.expectedValue]);
            }
            if (rule.arrayMode) {
                fields.push(["Array mode", rule.arrayMode]);
            }
            return {
                title: "Rule #" + index,
                fields: fields
            };
        });
    }

    function renderFieldValue(value, opts) {
        var isEmpty = value === null || value === undefined || value === "";
        if (isEmpty) {
            var dash = document.createElement("span");
            dash.textContent = "—";
            return [dash];
        }
        if (opts.mono) {
            var code = document.createElement("code");
            code.textContent = String(value);
            var parts = [code];
            if (opts.copy) {
                parts.push(copyButton(String(value)));
            }
            return parts;
        }
        var span = document.createElement("span");
        span.textContent = String(value);
        return [span];
    }

    function copyButton(text) {
        var button = document.createElement("button");
        button.type = "button";
        button.className = "modal__copy";
        button.setAttribute("aria-label", "Copiar URL");
        button.innerHTML = ICONS.copy;
        button.addEventListener("click", function () {
            copyToClipboard(text, button);
        });
        return button;
    }

    function copyToClipboard(text, feedbackElement) {
        var done = function () {
            if (!feedbackElement) return;
            var original = feedbackElement.innerHTML;
            feedbackElement.classList.add("modal__copy--copied");
            feedbackElement.innerHTML = ICONS.check2;
            window.setTimeout(function () {
                feedbackElement.classList.remove("modal__copy--copied");
                feedbackElement.innerHTML = original;
            }, 1500);
        };
        if (navigator.clipboard && navigator.clipboard.writeText) {
            navigator.clipboard.writeText(text).then(done).catch(done);
        } else {
            var textarea = document.createElement("textarea");
            textarea.value = text;
            textarea.style.position = "fixed";
            textarea.style.opacity = "0";
            document.body.appendChild(textarea);
            textarea.select();
            try { document.execCommand("copy"); } catch (e) {}
            document.body.removeChild(textarea);
            done();
        }
    }

    function formatAbsolute(iso) {
        var date = new Date(iso);
        if (isNaN(date.getTime())) return iso;
        return date.toLocaleString();
    }

    function closeModal() {
        elements.modal.classList.remove("is-open");
        elements.modal.setAttribute("aria-hidden", "true");
        state.currentMonitorId = null;
        if (state.lastFocusedElement && typeof state.lastFocusedElement.focus === "function") {
            state.lastFocusedElement.focus();
        }
        state.lastFocusedElement = null;
    }

    function trapFocus(event) {
        var focusables = elements.modalContent.querySelectorAll(
            'a[href], button:not([disabled]), input:not([disabled]), [tabindex]:not([tabindex="-1"])'
        );
        if (focusables.length === 0) return;
        var first = focusables[0];
        var last = focusables[focusables.length - 1];
        if (event.shiftKey && document.activeElement === first) {
            event.preventDefault();
            last.focus();
        } else if (!event.shiftKey && document.activeElement === last) {
            event.preventDefault();
            first.focus();
        }
    }

    function executeMonitor(monitorId) {
        return fetch("/api/monitors/" + encodeURIComponent(monitorId) + "/execute", {
            method: "POST",
            headers: { "Accept": "application/json" }
        }).then(function (response) {
            if (!response.ok) throw new Error("execute failed");
            return response.json();
        });
    }

    function spinRefreshIcon() {
        elements.refreshButton.classList.remove("refresh-button--spinning");
        void elements.refreshButton.offsetWidth;
        elements.refreshButton.classList.add("refresh-button--spinning");
    }

    function startAutoRefresh() {
        stopAutoRefresh();
        var intervalMillis = state.refreshIntervalSeconds * 1000;
        state.refreshTimer = window.setInterval(function () {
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

    function toggleSidebar() {
        var open = elements.sidebar.classList.toggle("sidebar--open");
        elements.menuToggle.setAttribute("aria-expanded", open ? "true" : "false");
        elements.sidebarBackdrop.hidden = !open;
    }

    function closeSidebar() {
        elements.sidebar.classList.remove("sidebar--open");
        elements.menuToggle.setAttribute("aria-expanded", "false");
        elements.sidebarBackdrop.hidden = true;
    }

    function fetchJson(url) {
        return fetch(url, { headers: { "Accept": "application/json" } }).then(function (response) {
            if (!response.ok) throw new Error("Falha ao carregar " + url + " (HTTP " + response.status + ")");
            return response.json();
        });
    }

    document.addEventListener("DOMContentLoaded", init);
})();
