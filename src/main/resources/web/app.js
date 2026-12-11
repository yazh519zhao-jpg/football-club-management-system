let state = null;
let activeMainTab = "role";
let activeOverviewSubTab = "players";
let activeManagerSubTab = "teams";
let activeAdminSubTab = "users";
let overviewSearch = "";
let overviewPosition = "ALL";
let selectedContractPlayerId = "";
let selectedTeamCoachTeamId = "";

const toastEl = document.getElementById("toast");
let toastTimer = null;

function showToast(message, isError = false) {
    toastEl.textContent = message;
    toastEl.className = "toast " + (isError ? "toast-error" : "toast-success");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.add("hidden"), 4000);
}

function esc(value) {
    if (value === null || value === undefined) return "";
    return String(value)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;");
}

async function api(url, method = "GET", body = null) {
    const opts = { method, headers: {} };
    if (body !== null) {
        opts.headers["Content-Type"] = "application/json";
        opts.body = JSON.stringify(body);
    }
    const res = await fetch(url, opts);
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
        throw new Error(data.error || "Request failed (" + res.status + ")");
    }
    return data;
}

function updateStorageBadges(cloudConnected, statusText) {
    ["login-storage-badge", "dash-storage-badge"].forEach(id => {
        const el = document.getElementById(id);
        if (!el) return;
        el.textContent = statusText || (cloudConnected ? "Cloud SQL Connected" : "Offline Demo Mode");
        el.className = "badge " + (cloudConnected ? "badge-cloud" : "badge-offline");
    });
}

// ============================================================================
// Boot & Auth Handlers
// ============================================================================

async function init() {
    bindStaticEvents();
    try {
        const status = await api("/api/status");
        updateStorageBadges(status.cloudConnected, status.storageStatus);
        if (status.currentUser) {
            await loadDashboard();
        } else {
            showLoginScreen();
        }
    } catch (err) {
        showToast(err.message, true);
    }
}

function bindStaticEvents() {
    document.querySelectorAll("[data-auth-tab]").forEach(btn => {
        btn.addEventListener("click", () => {
            document.querySelectorAll("[data-auth-tab]").forEach(b => b.classList.remove("active"));
            btn.classList.add("active");
            const tab = btn.dataset.authTab;
            document.getElementById("auth-signin-panel").classList.toggle("hidden", tab !== "signin");
            document.getElementById("auth-register-panel").classList.toggle("hidden", tab !== "register");
        });
    });

    document.getElementById("login-form").addEventListener("submit", async e => {
        e.preventDefault();
        await performLogin(
            document.getElementById("login-email").value.trim(),
            document.getElementById("login-password").value
        );
    });

    document.querySelectorAll(".quick-btn").forEach(btn => {
        btn.addEventListener("click", async () => {
            const email = btn.dataset.email;
            document.getElementById("login-email").value = email;
            document.getElementById("login-password").value = "123456";
            await performLogin(email, "123456");
        });
    });

    document.getElementById("register-form").addEventListener("submit", async e => {
        e.preventDefault();
        try {
            const res = await api("/api/auth/register", "POST", {
                name: document.getElementById("reg-name").value.trim(),
                email: document.getElementById("reg-email").value.trim(),
                password: document.getElementById("reg-password").value,
                role: document.getElementById("reg-role").value
            });
            const banner = document.getElementById("reg-token-banner");
            banner.textContent = "Generated Verification Token: " + res.token + " (auto-filled below)";
            banner.classList.remove("hidden");
            document.getElementById("val-email").value = res.email;
            document.getElementById("val-token").value = res.token;
            showToast("Account registered! Validate your email token in Step 2.");
        } catch (err) {
            showToast(err.message, true);
        }
    });

    document.getElementById("validate-form").addEventListener("submit", async e => {
        e.preventDefault();
        try {
            const email = document.getElementById("val-email").value.trim();
            await api("/api/auth/validate", "POST", {
                email,
                token: document.getElementById("val-token").value.trim()
            });
            document.getElementById("login-email").value = email;
            showToast("Email validated! Switch to Sign In to log in.");
        } catch (err) {
            showToast(err.message, true);
        }
    });

    document.getElementById("logout-btn").addEventListener("click", async () => {
        await api("/api/auth/logout", "POST").catch(() => {});
        state = null;
        showLoginScreen();
        showToast("Signed out.");
    });

    document.getElementById("refresh-data-btn").addEventListener("click", async () => {
        try {
            state = await api("/api/refresh", "POST");
            renderDashboard();
            showToast(state.cloudConnected
                ? "Synchronized latest data from Google Cloud SQL."
                : "Cloud SQL unreachable. Showing local Offline Demo data.");
        } catch (err) {
            showToast(err.message, true);
        }
    });
}

async function performLogin(email, password) {
    try {
        await api("/api/auth/login", "POST", { email, password });
        activeMainTab = "role";
        await loadDashboard();
        showToast("Signed in as " + state.currentUser.name + " (" + state.currentUser.role + ")");
    } catch (err) {
        showToast(err.message, true);
    }
}

async function loadDashboard() {
    state = await api("/api/dashboard");
    document.getElementById("login-screen").classList.add("hidden");
    document.getElementById("dashboard-screen").classList.remove("hidden");
    renderDashboard();
}

function showLoginScreen() {
    document.getElementById("dashboard-screen").classList.add("hidden");
    document.getElementById("login-screen").classList.remove("hidden");
}

// ============================================================================
// Dashboard Rendering
// ============================================================================

function hasOperationalRole(role) {
    return ["Administrator", "ClubManager", "Referee", "TeamCoach", "SubCoach", "HealthCoach"].includes(role);
}

function getRoleTabLabel(role) {
    const labels = {
        Administrator: "Administrator Console",
        ClubManager: "Club Manager Console",
        Referee: "Referee Console",
        TeamCoach: "Team Coach Console",
        SubCoach: "Sub-Coach Console",
        HealthCoach: "Health Coach (Medical Portal)"
    };
    return labels[role] || "Workspace";
}

function renderDashboard() {
    const user = state.currentUser;
    updateStorageBadges(state.cloudConnected, state.storageStatus);
    document.getElementById("dash-user-name").textContent = "Signed in as: " + user.name;

    const roleBadge = document.getElementById("dash-role-badge");
    roleBadge.textContent = user.role;
    roleBadge.className = "badge badge-" + user.role;

    const showRoleTab = hasOperationalRole(user.role);
    if (!showRoleTab) {
        activeMainTab = "overview";
    }

    const tabsNav = document.getElementById("main-tabs");
    tabsNav.innerHTML = "";
    if (showRoleTab) {
        tabsNav.appendChild(createMainTabBtn("role", getRoleTabLabel(user.role)));
    }
    tabsNav.appendChild(createMainTabBtn("overview", "Club & Tournament Overview (Read-Only)"));

    const content = document.getElementById("dashboard-content");
    if (activeMainTab === "overview") {
        renderOverview(content);
    } else {
        switch (user.role) {
            case "Administrator": renderAdminConsole(content); break;
            case "ClubManager": renderManagerConsole(content); break;
            case "Referee": renderRefereeConsole(content); break;
            case "TeamCoach": renderTeamCoachConsole(content); break;
            case "SubCoach": renderSubCoachConsole(content); break;
            case "HealthCoach": renderHealthCoachConsole(content); break;
            default: renderOverview(content);
        }
    }
}

function createMainTabBtn(key, label) {
    const btn = document.createElement("button");
    btn.type = "button";
    btn.className = "main-tab-btn" + (activeMainTab === key ? " active" : "");
    btn.textContent = label;
    btn.addEventListener("click", () => {
        activeMainTab = key;
        renderDashboard();
    });
    return btn;
}

// ============================================================================
// Shared Read-Only Overview Tab (All Roles)
// ============================================================================

function renderOverview(container) {
    container.innerHTML = `
        <div class="card">
            <div class="subtab-bar">
                <button class="subtab-btn ${activeOverviewSubTab === "players" ? "active" : ""}" data-ov="players">Players Directory</button>
                <button class="subtab-btn ${activeOverviewSubTab === "teams" ? "active" : ""}" data-ov="teams">Teams Overview</button>
                <button class="subtab-btn ${activeOverviewSubTab === "matches" ? "active" : ""}" data-ov="matches">Fixtures &amp; Results</button>
                <button class="subtab-btn ${activeOverviewSubTab === "history" ? "active" : ""}" data-ov="history">Transfer &amp; Card History (NFR-05)</button>
            </div>
            <div id="overview-body"></div>
        </div>
    `;
    container.querySelectorAll("[data-ov]").forEach(btn => {
        btn.addEventListener("click", () => {
            activeOverviewSubTab = btn.dataset.ov;
            renderOverview(container);
        });
    });

    const body = document.getElementById("overview-body");
    if (activeOverviewSubTab === "players") {
        const filtered = state.players.filter(p => {
            const matchesPos = overviewPosition === "ALL" || p.position === overviewPosition;
            const kw = overviewSearch.toLowerCase();
            const matchesKw = !kw || p.name.toLowerCase().includes(kw) || p.playerId.toLowerCase().includes(kw)
                || (p.location || "").toLowerCase().includes(kw);
            return matchesPos && matchesKw;
        });
        body.innerHTML = `
            <div class="inline-form" style="margin-top:0; margin-bottom:10px;">
                <input id="ov-search" type="text" placeholder="Search player by name, ID, or location..." value="${esc(overviewSearch)}" style="min-width:260px;">
                <select id="ov-pos">
                    <option value="ALL" ${overviewPosition === "ALL" ? "selected" : ""}>ALL POSITIONS</option>
                    ${["FORWARD", "MIDFIELDER", "DEFENCE", "GOALKEEPER"].map(pos =>
                        `<option value="${pos}" ${overviewPosition === pos ? "selected" : ""}>${pos}</option>`
                    ).join("")}
                </select>
            </div>
            <div class="table-wrap">
                <table>
                    <thead>
                        <tr>
                            <th>Player ID</th><th>Name</th><th>Team</th><th>Position</th><th>Rating</th>
                            <th>Active Contract</th><th>Medical Condition (NFR-02)</th><th>Tactical Description</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${filtered.map(p => `
                            <tr>
                                <td>${esc(p.playerId)}</td>
                                <td><strong>${esc(p.name)}</strong> ${p.isCaptain ? '<span class="pill pill-captain">CAPTAIN</span>' : ""}</td>
                                <td>${esc(p.teamName)}</td>
                                <td>${esc(p.position)}</td>
                                <td>${Number(p.rating).toFixed(1)}</td>
                                <td>${p.activeContract ? esc(p.activeContract.contractType) + " ($" + Number(p.activeContract.salary).toLocaleString() + ")" : "None"}</td>
                                <td>${p.medicalCondition.includes("Restricted")
                                    ? `<span class="pill pill-restricted">${esc(p.medicalCondition)}</span>`
                                    : esc(p.medicalCondition)}</td>
                                <td>${esc(p.playerDescription)}</td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
        `;
        document.getElementById("ov-search").addEventListener("input", e => {
            overviewSearch = e.target.value;
            renderOverview(container);
        });
        document.getElementById("ov-pos").addEventListener("change", e => {
            overviewPosition = e.target.value;
            renderOverview(container);
        });
    } else if (activeOverviewSubTab === "teams") {
        body.innerHTML = `
            <div class="table-wrap">
                <table>
                    <thead>
                        <tr>
                            <th>Team ID</th><th>Team Name</th><th>Category</th><th>Formation</th>
                            <th>Captain</th><th>Squad</th><th>W-D-L</th><th>Win Ratio</th><th>Status</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${state.teams.map(t => `
                            <tr>
                                <td>${esc(t.teamId)}</td>
                                <td><strong>${esc(t.teamName)}</strong></td>
                                <td>${esc(t.teamCategory)}</td>
                                <td>${esc(t.formation)}</td>
                                <td>${esc(t.captainName)}</td>
                                <td>${t.squadSize}</td>
                                <td>${t.wins}-${t.draws}-${t.losses}</td>
                                <td>${t.winRatio}%</td>
                                <td>${esc(t.status)}</td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
        `;
    } else if (activeOverviewSubTab === "matches") {
        body.innerHTML = `
            <div class="table-wrap">
                <table>
                    <thead>
                        <tr>
                            <th>Match ID</th><th>Tournament</th><th>Club Team</th><th>Opponent</th>
                            <th>Date &amp; Time</th><th>Stadium</th><th>Score</th><th>Status</th><th>Cards</th>
                        </tr>
                    </thead>
                    <tbody>
                        ${state.matches.map(m => `
                            <tr>
                                <td>${esc(m.matchId)}</td>
                                <td>${esc(m.tournamentName)}</td>
                                <td>${esc(m.teamName)}</td>
                                <td>${esc(m.opponentName)}</td>
                                <td>${esc(m.matchDateTime)}</td>
                                <td>${esc(m.stadiumArea)}</td>
                                <td><strong>${m.goalsFor} - ${m.goalsAgainst}</strong></td>
                                <td>${esc(m.resultStatus)}</td>
                                <td>${m.cards.length}</td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
        `;
    } else {
        body.innerHTML = `
            <h3 class="section-title">Player Transfer History (Append-Only)</h3>
            <div class="table-wrap" style="margin-bottom:20px;">
                <table>
                    <thead>
                        <tr><th>Transfer ID</th><th>Player</th><th>Current Team</th><th>Season</th><th>Fee ($)</th><th>Sale / Buy ID</th><th>Completed</th></tr>
                    </thead>
                    <tbody>
                        ${state.transfers.map(tr => `
                            <tr>
                                <td>${esc(tr.transferId)}</td>
                                <td>${esc(tr.playerName)}</td>
                                <td>${esc(tr.currentTeam)}</td>
                                <td>${esc(tr.seasonYear)}</td>
                                <td>$${Number(tr.transferFee).toLocaleString()}</td>
                                <td>${esc(tr.saleId || tr.buyId || "-")}</td>
                                <td>${tr.completed ? "Yes" : "No"}</td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
            <h3 class="section-title">Disciplinary Card History (Append-Only)</h3>
            <div class="table-wrap">
                <table>
                    <thead>
                        <tr><th>Card ID</th><th>Player</th><th>Card Type</th><th>Minute</th><th>Reason</th><th>Summary</th></tr>
                    </thead>
                    <tbody>
                        ${state.cards.map(c => `
                            <tr>
                                <td>${esc(c.cardId)}</td>
                                <td>${esc(c.playerName)}</td>
                                <td>${esc(c.cardType)}</td>
                                <td>${c.minuteIssued}'</td>
                                <td>${esc(c.reason)}</td>
                                <td>${esc(c.summary)}</td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
        `;
    }
}

// ============================================================================
// Administrator Console (FR-05 & FR-11)
// ============================================================================

function renderAdminConsole(container) {
    container.innerHTML = `
        <div class="card">
            <div class="subtab-bar">
                <button class="subtab-btn ${activeAdminSubTab === "users" ? "active" : ""}" data-ad="users">Users &amp; Role Permissions (FR-05)</button>
                <button class="subtab-btn ${activeAdminSubTab === "tournaments" ? "active" : ""}" data-ad="tournaments">Tournaments &amp; Fixtures (FR-11)</button>
            </div>
            <div id="admin-body"></div>
        </div>
    `;
    container.querySelectorAll("[data-ad]").forEach(btn => {
        btn.addEventListener("click", () => {
            activeAdminSubTab = btn.dataset.ad;
            renderAdminConsole(container);
        });
    });

    const body = document.getElementById("admin-body");
    if (activeAdminSubTab === "users") {
        body.innerHTML = `
            <h3 class="section-title">Manage User Access Roles</h3>
            <div class="table-wrap">
                <table>
                    <thead>
                        <tr><th>User ID</th><th>Name</th><th>Email</th><th>Current Role</th><th>Verified</th><th>Reassign Role</th></tr>
                    </thead>
                    <tbody>
                        ${state.users.map(u => `
                            <tr>
                                <td>${esc(u.userId)}</td>
                                <td>${esc(u.name)}</td>
                                <td>${esc(u.email)}</td>
                                <td><span class="badge badge-${esc(u.role)}">${esc(u.role)}</span></td>
                                <td>${u.emailValidated ? "Yes" : "No"}</td>
                                <td>
                                    ${u.userId === state.currentUser.userId ? "<em>Current Session</em>" : `
                                        <div class="inline-form" style="margin:0;">
                                            <select id="role-sel-${esc(u.userId)}">
                                                ${["Administrator", "ClubManager", "Referee", "TeamCoach", "SubCoach", "HealthCoach", "Staff", "Player"]
                                                    .map(r => `<option value="${r}" ${u.role === r ? "selected" : ""}>${r}</option>`).join("")}
                                            </select>
                                            <button class="btn btn-primary btn-sm" data-update-role="${esc(u.userId)}">Update</button>
                                        </div>
                                    `}
                                </td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
        `;
        body.querySelectorAll("[data-update-role]").forEach(btn => {
            btn.addEventListener("click", async () => {
                const userId = btn.dataset.updateRole;
                const role = document.getElementById("role-sel-" + userId).value;
                try {
                    state = await api("/api/admin/users/role", "POST", { userId, role });
                    renderDashboard();
                    showToast("Updated role for " + userId + " to " + role);
                } catch (err) {
                    showToast(err.message, true);
                }
            });
        });
    } else {
        body.innerHTML = `
            <h3 class="section-title">Tournaments (Composition Owner of Matches)</h3>
            <div class="table-wrap">
                <table>
                    <thead><tr><th>ID</th><th>Name</th><th>Format</th><th>Season</th><th>Fixtures</th><th>Action</th></tr></thead>
                    <tbody>
                        ${state.tournaments.map(t => `
                            <tr>
                                <td>${esc(t.tournamentId)}</td>
                                <td><strong>${esc(t.tournamentName)}</strong></td>
                                <td>${esc(t.format)}</td>
                                <td>${esc(t.season)}</td>
                                <td>${t.fixtureCount}</td>
                                <td>
                                    <button class="btn btn-danger btn-sm" data-del-tourn="${esc(t.tournamentId)}" data-tourn-name="${esc(t.tournamentName)}" data-tourn-count="${t.fixtureCount}">Delete (Cascade)</button>
                                </td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
            <form id="create-tourn-form" class="inline-form">
                <input id="t-name" placeholder="Tournament Name" required>
                <input id="t-format" placeholder="Format (e.g. Knockout)" value="Knockout">
                <input id="t-season" placeholder="Season" value="2026-2027">
                <button type="submit" class="btn btn-primary">Create Tournament</button>
            </form>

            <hr class="divider">

            <h3 class="section-title">Schedule Match Fixture</h3>
            <form id="schedule-match-form" class="inline-form">
                <select id="m-tourn">${state.tournaments.map(t => `<option value="${esc(t.tournamentId)}">${esc(t.tournamentName)}</option>`).join("")}</select>
                <select id="m-team">${state.teams.map(t => `<option value="${esc(t.teamId)}">${esc(t.teamName)}</option>`).join("")}</select>
                <select id="m-ref">${state.referees.map(r => `<option value="${esc(r.userId)}">${esc(r.name)}</option>`).join("")}</select>
                <input id="m-opp" placeholder="Opponent Name" required>
                <input id="m-stadium" placeholder="Stadium" value="Stade de Paris">
                <input id="m-type" placeholder="Stage" value="League Match">
                <input id="m-days" type="number" value="7" style="width:75px;" title="Days from today">
                <button type="submit" class="btn btn-secondary">Schedule Match</button>
            </form>
        `;

        document.getElementById("create-tourn-form").addEventListener("submit", async e => {
            e.preventDefault();
            try {
                state = await api("/api/admin/tournaments", "POST", {
                    tournamentName: document.getElementById("t-name").value.trim(),
                    format: document.getElementById("t-format").value.trim(),
                    season: document.getElementById("t-season").value.trim()
                });
                renderDashboard();
                showToast("Tournament created.");
            } catch (err) {
                showToast(err.message, true);
            }
        });

        body.querySelectorAll("[data-del-tourn]").forEach(btn => {
            btn.addEventListener("click", async () => {
                const ok = confirm(
                    "Composition Warning: Deleting tournament '" + btn.dataset.tournName
                    + "' will cascade-delete all " + btn.dataset.tournCount
                    + " composed match fixture(s) and their disciplinary card records. Continue?"
                );
                if (!ok) return;
                try {
                    state = await api("/api/admin/tournaments/" + encodeURIComponent(btn.dataset.delTourn), "DELETE");
                    renderDashboard();
                    showToast("Tournament and composed fixtures deleted.");
                } catch (err) {
                    showToast(err.message, true);
                }
            });
        });

        document.getElementById("schedule-match-form").addEventListener("submit", async e => {
            e.preventDefault();
            try {
                state = await api("/api/admin/matches", "POST", {
                    tournamentId: document.getElementById("m-tourn").value,
                    teamId: document.getElementById("m-team").value,
                    refereeUserId: document.getElementById("m-ref").value,
                    opponentName: document.getElementById("m-opp").value.trim(),
                    stadiumArea: document.getElementById("m-stadium").value.trim(),
                    matchType: document.getElementById("m-type").value.trim(),
                    daysAhead: document.getElementById("m-days").value
                });
                renderDashboard();
                showToast("Match fixture scheduled.");
            } catch (err) {
                showToast(err.message, true);
            }
        });
    }
}

// ============================================================================
// ClubManager Console (FR-06 to FR-10)
// ============================================================================

function renderManagerConsole(container) {
    container.innerHTML = `
        <div class="card">
            <div class="subtab-bar">
                <button class="subtab-btn ${activeManagerSubTab === "teams" ? "active" : ""}" data-mg="teams">Teams CRUD (FR-06)</button>
                <button class="subtab-btn ${activeManagerSubTab === "players" ? "active" : ""}" data-mg="players">Players &amp; Contracts (FR-07, FR-09)</button>
                <button class="subtab-btn ${activeManagerSubTab === "staff" ? "active" : ""}" data-mg="staff">Coaches &amp; Staff (FR-08)</button>
                <button class="subtab-btn ${activeManagerSubTab === "transfers" ? "active" : ""}" data-mg="transfers">Transfer Window (FR-10)</button>
            </div>
            <div id="manager-body"></div>
        </div>
    `;
    container.querySelectorAll("[data-mg]").forEach(btn => {
        btn.addEventListener("click", () => {
            activeManagerSubTab = btn.dataset.mg;
            renderManagerConsole(container);
        });
    });

    const body = document.getElementById("manager-body");
    if (activeManagerSubTab === "teams") {
        body.innerHTML = `
            <h3 class="section-title">Teams Management (Aggregation with Players &amp; Coaches)</h3>
            <div class="table-wrap">
                <table>
                    <thead><tr><th>ID</th><th>Name</th><th>Category</th><th>Formation</th><th>Status</th><th>Players</th><th>Action</th></tr></thead>
                    <tbody>
                        ${state.teams.map(t => `
                            <tr>
                                <td>${esc(t.teamId)}</td>
                                <td><strong>${esc(t.teamName)}</strong></td>
                                <td>${esc(t.teamCategory)}</td>
                                <td>${esc(t.formation)}</td>
                                <td>${esc(t.status)}</td>
                                <td>${t.squadSize}</td>
                                <td>
                                    <button class="btn btn-danger btn-sm" data-del-team="${esc(t.teamId)}" data-team-name="${esc(t.teamName)}" data-team-players="${t.squadSize}">Delete Team</button>
                                </td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
            <form id="create-team-form" class="inline-form">
                <input id="tm-name" placeholder="Team Name" required>
                <input id="tm-cat" placeholder="Category" value="Senior Men">
                <input id="tm-form" placeholder="Formation" value="4-3-3">
                <select id="tm-status">
                    ${["ACTIVE", "PENDING", "INACTIVE", "ARCHIVED"].map(s => `<option value="${s}">${s}</option>`).join("")}
                </select>
                <button type="submit" class="btn btn-primary">Create Team</button>
            </form>
        `;
        document.getElementById("create-team-form").addEventListener("submit", async e => {
            e.preventDefault();
            try {
                state = await api("/api/manager/teams", "POST", {
                    teamName: document.getElementById("tm-name").value.trim(),
                    teamCategory: document.getElementById("tm-cat").value.trim(),
                    formation: document.getElementById("tm-form").value.trim(),
                    status: document.getElementById("tm-status").value
                });
                renderDashboard();
                showToast("Team created.");
            } catch (err) {
                showToast(err.message, true);
            }
        });
        body.querySelectorAll("[data-del-team]").forEach(btn => {
            btn.addEventListener("click", async () => {
                const ok = confirm(
                    "Aggregation Notice: Deleting '" + btn.dataset.teamName
                    + "' will NOT delete its " + btn.dataset.teamPlayers
                    + " player(s) or coaches — they will remain in the system as unassigned. Proceed?"
                );
                if (!ok) return;
                try {
                    state = await api("/api/manager/teams/" + encodeURIComponent(btn.dataset.delTeam), "DELETE");
                    renderDashboard();
                    showToast("Team deleted; players and coaches preserved.");
                } catch (err) {
                    showToast(err.message, true);
                }
            });
        });
    } else if (activeManagerSubTab === "players") {
        if (!selectedContractPlayerId && state.players.length > 0) {
            selectedContractPlayerId = state.players[0].playerId;
        }
        const activePlayer = state.players.find(p => p.playerId === selectedContractPlayerId) || state.players[0];

        body.innerHTML = `
            <h3 class="section-title">Players CRUD</h3>
            <div class="table-wrap">
                <table>
                    <thead><tr><th>ID</th><th>Name</th><th>Team</th><th>Position</th><th>Rating</th><th>Active Contract</th><th>Action</th></tr></thead>
                    <tbody>
                        ${state.players.map(p => `
                            <tr>
                                <td>${esc(p.playerId)}</td>
                                <td><strong>${esc(p.name)}</strong></td>
                                <td>${esc(p.teamName)}</td>
                                <td>${esc(p.position)}</td>
                                <td>${Number(p.rating).toFixed(1)}</td>
                                <td>${p.activeContract ? esc(p.activeContract.contractType) + " ($" + Number(p.activeContract.salary).toLocaleString() + ")" : "None"}</td>
                                <td><button class="btn btn-danger btn-sm" data-del-player="${esc(p.playerId)}">Delete</button></td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
            <form id="create-player-form" class="inline-form">
                <input id="pl-name" placeholder="Player Name" required>
                <input id="pl-email" type="email" placeholder="Email" required>
                <input id="pl-age" type="number" value="23" style="width:70px;" required>
                <select id="pl-pos">
                    ${["FORWARD", "MIDFIELDER", "DEFENCE", "GOALKEEPER"].map(pos => `<option value="${pos}">${pos}</option>`).join("")}
                </select>
                <button type="submit" class="btn btn-primary">Add Player</button>
            </form>

            <hr class="divider">

            <h3 class="section-title">Contract Renewal &amp; Preserved Contract History (FR-09 &amp; NFR-05)</h3>
            <form id="renew-contract-form" class="inline-form">
                <select id="con-player">
                    ${state.players.map(p => `<option value="${esc(p.playerId)}" ${activePlayer && p.playerId === activePlayer.playerId ? "selected" : ""}>${esc(p.name)} (${esc(p.playerId)})</option>`).join("")}
                </select>
                <input id="con-type" value="Full-Time Renewal" placeholder="Contract Type">
                <input id="con-salary" type="number" value="160000" placeholder="Salary" style="width:120px;">
                <input id="con-bonus" type="number" value="20000" placeholder="Bonus" style="width:110px;">
                <input id="con-months" type="number" value="24" placeholder="Months" style="width:80px;">
                <button type="submit" class="btn btn-secondary">Assign / Renew Contract</button>
            </form>

            <div style="margin-top:12px;">
                <strong>Archived Previous Contracts for ${activePlayer ? esc(activePlayer.name) : "-"}:</strong>
                <ul class="history-list">
                    ${activePlayer && activePlayer.contractHistory.length > 0
                        ? activePlayer.contractHistory.map(c =>
                            `<li>${esc(c.contractId)} | ${esc(c.contractType)} | Salary: $${Number(c.salary).toLocaleString()} | ${esc(c.startDate)} to ${esc(c.endDate)} | Active: ${c.active ? "Yes" : "No"}</li>`
                        ).join("")
                        : `<li>No archived contracts yet. Renew a contract above to see previous contracts preserved automatically.</li>`}
                </ul>
            </div>
        `;

        document.getElementById("create-player-form").addEventListener("submit", async e => {
            e.preventDefault();
            try {
                state = await api("/api/manager/players", "POST", {
                    name: document.getElementById("pl-name").value.trim(),
                    email: document.getElementById("pl-email").value.trim(),
                    age: document.getElementById("pl-age").value,
                    position: document.getElementById("pl-pos").value
                });
                renderDashboard();
                showToast("Player created.");
            } catch (err) {
                showToast(err.message, true);
            }
        });

        body.querySelectorAll("[data-del-player]").forEach(btn => {
            btn.addEventListener("click", async () => {
                if (!confirm("Delete player " + btn.dataset.delPlayer + "?")) return;
                try {
                    state = await api("/api/manager/players/" + encodeURIComponent(btn.dataset.delPlayer), "DELETE");
                    renderDashboard();
                    showToast("Player deleted.");
                } catch (err) {
                    showToast(err.message, true);
                }
            });
        });

        document.getElementById("con-player").addEventListener("change", e => {
            selectedContractPlayerId = e.target.value;
            renderManagerConsole(container);
        });

        document.getElementById("renew-contract-form").addEventListener("submit", async e => {
            e.preventDefault();
            selectedContractPlayerId = document.getElementById("con-player").value;
            try {
                state = await api("/api/manager/contracts", "POST", {
                    playerId: selectedContractPlayerId,
                    contractType: document.getElementById("con-type").value.trim(),
                    salary: document.getElementById("con-salary").value,
                    bonus: document.getElementById("con-bonus").value,
                    durationMonths: document.getElementById("con-months").value
                });
                renderDashboard();
                showToast("Contract renewed and previous contract archived.");
            } catch (err) {
                showToast(err.message, true);
            }
        });
    } else if (activeManagerSubTab === "staff") {
        body.innerHTML = `
            <h3 class="section-title">Coaches &amp; Team Assignment</h3>
            <div class="table-wrap">
                <table>
                    <thead><tr><th>Coach ID</th><th>Name</th><th>Role</th><th>Designation</th><th>Assigned Team</th><th>Assign</th></tr></thead>
                    <tbody>
                        ${state.coaches.map(c => `
                            <tr>
                                <td>${esc(c.coachId)}</td>
                                <td>${esc(c.name)}</td>
                                <td>${esc(c.roleType)}</td>
                                <td>${esc(c.designation)}</td>
                                <td>${esc(c.assignedTeamName)}</td>
                                <td>
                                    <div class="inline-form" style="margin:0;">
                                        <select id="coach-team-${esc(c.coachId)}">
                                            ${state.teams.map(t => `<option value="${esc(t.teamId)}" ${c.assignedTeamId === t.teamId ? "selected" : ""}>${esc(t.teamName)}</option>`).join("")}
                                        </select>
                                        <button class="btn btn-primary btn-sm" data-assign-coach="${esc(c.coachId)}">Assign</button>
                                    </div>
                                </td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>

            <hr class="divider">

            <h3 class="section-title">Club Staff CRUD</h3>
            <div class="table-wrap">
                <table>
                    <thead><tr><th>Staff ID</th><th>Name</th><th>Email</th><th>Staff Role</th><th>Leave Days</th><th>Action</th></tr></thead>
                    <tbody>
                        ${state.staff.map(s => `
                            <tr>
                                <td>${esc(s.staffId)}</td>
                                <td>${esc(s.name)}</td>
                                <td>${esc(s.email)}</td>
                                <td>${esc(s.staffRole)}</td>
                                <td>${s.leaveDays}</td>
                                <td><button class="btn btn-danger btn-sm" data-del-staff="${esc(s.staffId)}">Delete</button></td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
            <form id="add-staff-form" class="inline-form">
                <input id="st-name" placeholder="Staff Name" required>
                <input id="st-email" type="email" placeholder="Email" required>
                <input id="st-role" placeholder="Role (e.g. Logistics)" value="Club Staff">
                <button type="submit" class="btn btn-secondary">Add Staff</button>
            </form>
        `;

        body.querySelectorAll("[data-assign-coach]").forEach(btn => {
            btn.addEventListener("click", async () => {
                const coachId = btn.dataset.assignCoach;
                const teamId = document.getElementById("coach-team-" + coachId).value;
                try {
                    state = await api("/api/manager/coaches/assign", "POST", { coachId, teamId });
                    renderDashboard();
                    showToast("Coach assigned to team.");
                } catch (err) {
                    showToast(err.message, true);
                }
            });
        });

        document.getElementById("add-staff-form").addEventListener("submit", async e => {
            e.preventDefault();
            try {
                state = await api("/api/manager/staff", "POST", {
                    name: document.getElementById("st-name").value.trim(),
                    email: document.getElementById("st-email").value.trim(),
                    staffRole: document.getElementById("st-role").value.trim()
                });
                renderDashboard();
                showToast("Staff member added.");
            } catch (err) {
                showToast(err.message, true);
            }
        });

        body.querySelectorAll("[data-del-staff]").forEach(btn => {
            btn.addEventListener("click", async () => {
                try {
                    state = await api("/api/manager/staff/" + encodeURIComponent(btn.dataset.delStaff), "DELETE");
                    renderDashboard();
                    showToast("Staff member removed.");
                } catch (err) {
                    showToast(err.message, true);
                }
            });
        });
    } else {
        body.innerHTML = `
            <h3 class="section-title">Initiate Player Transfer (FR-10 &amp; NFR-05)</h3>
            <form id="transfer-form" class="inline-form" style="margin-bottom:16px;">
                <select id="tr-player">${state.players.map(p => `<option value="${esc(p.playerId)}">${esc(p.name)} (${esc(p.teamName)})</option>`).join("")}</select>
                <select id="tr-mode">
                    <option value="BUY">BUY / INTERNAL TRANSFER</option>
                    <option value="SELL">SELL TO EXTERNAL CLUB</option>
                </select>
                <select id="tr-team">${state.teams.map(t => `<option value="${esc(t.teamId)}">${esc(t.teamName)}</option>`).join("")}</select>
                <input id="tr-season" value="2026-2027" style="width:100px;">
                <input id="tr-fee" type="number" value="5000000" style="width:120px;">
                <input id="tr-contract" value="Full-Time Senior" style="width:140px;">
                <button type="submit" class="btn btn-primary">Initiate Transfer</button>
            </form>
            <div class="table-wrap">
                <table>
                    <thead><tr><th>Transfer ID</th><th>Player</th><th>Current Team</th><th>Season</th><th>Fee ($)</th><th>Sale / Buy ID</th><th>Completed</th></tr></thead>
                    <tbody>
                        ${state.transfers.map(tr => `
                            <tr>
                                <td>${esc(tr.transferId)}</td>
                                <td>${esc(tr.playerName)}</td>
                                <td>${esc(tr.currentTeam)}</td>
                                <td>${esc(tr.seasonYear)}</td>
                                <td>$${Number(tr.transferFee).toLocaleString()}</td>
                                <td>${esc(tr.saleId || tr.buyId || "-")}</td>
                                <td>${tr.completed ? "Yes" : "No"}</td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
        `;
        document.getElementById("transfer-form").addEventListener("submit", async e => {
            e.preventDefault();
            try {
                state = await api("/api/manager/transfers", "POST", {
                    playerId: document.getElementById("tr-player").value,
                    mode: document.getElementById("tr-mode").value,
                    targetTeamId: document.getElementById("tr-team").value,
                    seasonYear: document.getElementById("tr-season").value.trim(),
                    transferFee: document.getElementById("tr-fee").value,
                    contractType: document.getElementById("tr-contract").value.trim()
                });
                renderDashboard();
                showToast("Transfer recorded and player team synchronized.");
            } catch (err) {
                showToast(err.message, true);
            }
        });
    }
}

// ============================================================================
// Referee Console (FR-12 & FR-13)
// ============================================================================

function renderRefereeConsole(container) {
    container.innerHTML = `
        <div class="card">
            <h3 class="section-title">Matches &amp; Officiating Overview</h3>
            <div class="table-wrap">
                <table>
                    <thead><tr><th>Match ID</th><th>Tournament</th><th>Team vs Opponent</th><th>Date</th><th>Score</th><th>Status</th><th>Cards Issued</th></tr></thead>
                    <tbody>
                        ${state.matches.map(m => `
                            <tr>
                                <td>${esc(m.matchId)}</td>
                                <td>${esc(m.tournamentName)}</td>
                                <td><strong>${esc(m.teamName)}</strong> vs ${esc(m.opponentName)}</td>
                                <td>${esc(m.matchDateTime)}</td>
                                <td><strong>${m.goalsFor} - ${m.goalsAgainst}</strong></td>
                                <td>${esc(m.resultStatus)}</td>
                                <td>${m.cards.length > 0 ? m.cards.map(c => esc(c.summary)).join("<br>") : "None"}</td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
        </div>

        <div class="grid-2-cols">
            <div class="card">
                <h3 class="section-title">Record Match Result (FR-12)</h3>
                <form id="score-form" class="form-stack">
                    <select id="sc-match">${state.matches.map(m => `<option value="${esc(m.matchId)}">${esc(m.matchId)}: ${esc(m.teamName)} vs ${esc(m.opponentName)} (${esc(m.resultStatus)})</option>`).join("")}</select>
                    <div class="inline-form" style="margin:0;">
                        <input id="sc-gf" type="number" min="0" value="2" placeholder="Goals For" required>
                        <input id="sc-ga" type="number" min="0" value="1" placeholder="Goals Against" required>
                        <button type="submit" class="btn btn-primary">Save Match Score</button>
                    </div>
                </form>
            </div>

            <div class="card">
                <h3 class="section-title">Issue Disciplinary Card (FR-13)</h3>
                <form id="card-form" class="form-stack">
                    <div class="inline-form" style="margin:0;">
                        <select id="cd-match">${state.matches.map(m => `<option value="${esc(m.matchId)}">${esc(m.matchId)} (${esc(m.opponentName)})</option>`).join("")}</select>
                        <select id="cd-player">${state.players.map(p => `<option value="${esc(p.playerId)}">${esc(p.name)}</option>`).join("")}</select>
                        <select id="cd-type">
                            <option value="YELLOW">YELLOW</option>
                            <option value="RED">RED</option>
                            <option value="SECOND_YELLOW">SECOND_YELLOW</option>
                        </select>
                    </div>
                    <div class="inline-form" style="margin:0;">
                        <input id="cd-min" type="number" min="0" max="130" value="65" style="width:90px;" placeholder="Minute" required>
                        <input id="cd-reason" placeholder="Reason (e.g. Reckless tackle)" style="flex:1;">
                        <button type="submit" class="btn btn-danger">Issue Card</button>
                    </div>
                </form>
            </div>
        </div>
    `;

    document.getElementById("score-form").addEventListener("submit", async e => {
        e.preventDefault();
        const matchId = document.getElementById("sc-match").value;
        try {
            state = await api("/api/referee/matches/" + encodeURIComponent(matchId) + "/score", "POST", {
                goalsFor: document.getElementById("sc-gf").value,
                goalsAgainst: document.getElementById("sc-ga").value
            });
            renderDashboard();
            showToast("Match score recorded and status updated.");
        } catch (err) {
            showToast(err.message, true);
        }
    });

    document.getElementById("card-form").addEventListener("submit", async e => {
        e.preventDefault();
        const matchId = document.getElementById("cd-match").value;
        try {
            state = await api("/api/referee/matches/" + encodeURIComponent(matchId) + "/cards", "POST", {
                playerId: document.getElementById("cd-player").value,
                cardType: document.getElementById("cd-type").value,
                minute: document.getElementById("cd-min").value,
                reason: document.getElementById("cd-reason").value.trim()
            });
            renderDashboard();
            showToast("Disciplinary card issued and appended to history.");
        } catch (err) {
            showToast(err.message, true);
        }
    });
}

// ============================================================================
// TeamCoach Console (FR-14)
// ============================================================================

function renderTeamCoachConsole(container) {
    if (!selectedTeamCoachTeamId) {
        selectedTeamCoachTeamId = state.currentUser.assignedTeamId || (state.teams[0] ? state.teams[0].teamId : "");
    }
    const team = state.teams.find(t => t.teamId === selectedTeamCoachTeamId) || state.teams[0];
    const roster = team ? state.players.filter(p => p.teamId === team.teamId) : [];
    const available = team ? state.players.filter(p => p.teamId !== team.teamId) : [];

    container.innerHTML = `
        <div class="card">
            <h3 class="section-title">Formation &amp; Captain Control (FR-14)</h3>
            <div class="inline-form" style="margin-top:0;">
                <label><strong>Team:</strong></label>
                <select id="tc-team">
                    ${state.teams.map(t => `<option value="${esc(t.teamId)}" ${team && t.teamId === team.teamId ? "selected" : ""}>${esc(t.teamName)}</option>`).join("")}
                </select>
                <label><strong>Formation:</strong></label>
                <input id="tc-formation" value="${team ? esc(team.formation) : "4-3-3"}" style="width:110px;">
                <button id="tc-save-form" class="btn btn-primary">Update Formation</button>
                <span style="margin-left:10px; font-weight:700; color:#1b6b46;">Current Captain: ${team ? esc(team.captainName) : "-"}</span>
            </div>
        </div>

        <div class="card">
            <h3 class="section-title">Active Squad Roster</h3>
            <div class="table-wrap">
                <table>
                    <thead><tr><th>Player ID</th><th>Name</th><th>Position</th><th>Rating</th><th>Medical (NFR-02)</th><th>Actions</th></tr></thead>
                    <tbody>
                        ${roster.map(p => `
                            <tr>
                                <td>${esc(p.playerId)}</td>
                                <td><strong>${esc(p.name)}</strong> ${p.isCaptain ? '<span class="pill pill-captain">CAPTAIN</span>' : ""}</td>
                                <td>${esc(p.position)}</td>
                                <td>${Number(p.rating).toFixed(1)}</td>
                                <td><span class="pill pill-restricted">${esc(p.medicalCondition)}</span></td>
                                <td>
                                    <button class="btn btn-secondary btn-sm" data-cap="${esc(p.playerId)}">Set Captain</button>
                                    <button class="btn btn-danger btn-sm" data-rem="${esc(p.playerId)}">Remove</button>
                                </td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
            <div class="inline-form">
                <select id="tc-add-player">
                    ${available.map(p => `<option value="${esc(p.playerId)}">${esc(p.name)} (${esc(p.teamName)})</option>`).join("")}
                </select>
                <button id="tc-add-btn" class="btn btn-primary" ${available.length === 0 ? "disabled" : ""}>Add Player to Roster</button>
            </div>
        </div>
    `;

    document.getElementById("tc-team").addEventListener("change", e => {
        selectedTeamCoachTeamId = e.target.value;
        renderTeamCoachConsole(container);
    });

    document.getElementById("tc-save-form").addEventListener("click", async () => {
        try {
            state = await api("/api/teamcoach/formation", "POST", {
                teamId: team.teamId,
                formation: document.getElementById("tc-formation").value.trim()
            });
            renderDashboard();
            showToast("Formation updated.");
        } catch (err) {
            showToast(err.message, true);
        }
    });

    container.querySelectorAll("[data-cap]").forEach(btn => {
        btn.addEventListener("click", async () => {
            try {
                state = await api("/api/teamcoach/captain", "POST", { teamId: team.teamId, playerId: btn.dataset.cap });
                renderDashboard();
                showToast("Team captain appointed.");
            } catch (err) {
                showToast(err.message, true);
            }
        });
    });

    container.querySelectorAll("[data-rem]").forEach(btn => {
        btn.addEventListener("click", async () => {
            try {
                state = await api("/api/teamcoach/roster/remove", "POST", { teamId: team.teamId, playerId: btn.dataset.rem });
                renderDashboard();
                showToast("Player removed from roster.");
            } catch (err) {
                showToast(err.message, true);
            }
        });
    });

    document.getElementById("tc-add-btn").addEventListener("click", async () => {
        const playerId = document.getElementById("tc-add-player").value;
        if (!playerId) return;
        try {
            state = await api("/api/teamcoach/roster/add", "POST", { teamId: team.teamId, playerId });
            renderDashboard();
            showToast("Player added to roster.");
        } catch (err) {
            showToast(err.message, true);
        }
    });
}

// ============================================================================
// SubCoach Console (FR-15)
// ============================================================================

function renderSubCoachConsole(container) {
    container.innerHTML = `
        <div class="card">
            <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:10px; margin-bottom:10px;">
                <h3 class="section-title" style="margin:0;">Player Technical Notes &amp; Rating Suggestions (FR-15)</h3>
                <button id="sc-training-btn" class="btn btn-secondary">Log Tactical Training Session</button>
            </div>
            <div class="table-wrap">
                <table>
                    <thead><tr><th>Player</th><th>Team</th><th>Rating (0-100)</th><th>Technical Description</th><th>Medical (NFR-02)</th><th>Save</th></tr></thead>
                    <tbody>
                        ${state.players.map(p => `
                            <tr>
                                <td><strong>${esc(p.name)}</strong><br><small>${esc(p.position)}</small></td>
                                <td>${esc(p.teamName)}</td>
                                <td><input id="sub-rat-${esc(p.playerId)}" type="number" step="0.5" min="0" max="100" value="${Number(p.rating).toFixed(1)}" style="width:80px;"></td>
                                <td><input id="sub-desc-${esc(p.playerId)}" value="${esc(p.playerDescription)}" style="min-width:260px; width:100%;"></td>
                                <td><span class="pill pill-restricted">${esc(p.medicalCondition)}</span></td>
                                <td>
                                    <button class="btn btn-primary btn-sm" data-sub-save="${esc(p.playerId)}">Save</button>
                                </td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
        </div>
    `;

    document.getElementById("sc-training-btn").addEventListener("click", async () => {
        try {
            state = await api("/api/subcoach/training", "POST");
            renderDashboard();
            showToast("Logged tactical training session for assigned team.");
        } catch (err) {
            showToast(err.message, true);
        }
    });

    container.querySelectorAll("[data-sub-save]").forEach(btn => {
        btn.addEventListener("click", async () => {
            const playerId = btn.dataset.subSave;
            try {
                await api("/api/subcoach/players/" + encodeURIComponent(playerId) + "/description", "POST", {
                    description: document.getElementById("sub-desc-" + playerId).value.trim()
                });
                state = await api("/api/subcoach/players/" + encodeURIComponent(playerId) + "/rating", "POST", {
                    rating: document.getElementById("sub-rat-" + playerId).value
                });
                renderDashboard();
                showToast("Updated technical notes and suggested rating.");
            } catch (err) {
                showToast(err.message, true);
            }
        });
    });
}

// ============================================================================
// HealthCoach Restricted Medical Portal (FR-15 & NFR-02)
// ============================================================================

function renderHealthCoachConsole(container) {
    container.innerHTML = `
        <div class="card">
            <h3 class="section-title section-title-danger">
                Restricted Player Medical Portal (NFR-02) — Cert: ${esc(state.currentUser.medicalCertId || "MED")}
            </h3>
            <div class="table-wrap">
                <table>
                    <thead><tr><th>Player</th><th>Team</th><th>Fitness Evaluation</th><th>Private Medical Notes</th><th>Action</th></tr></thead>
                    <tbody>
                        ${state.players.map(p => `
                            <tr>
                                <td><strong>${esc(p.name)}</strong><br><small>${esc(p.position)}</small></td>
                                <td>${esc(p.teamName)}</td>
                                <td>
                                    <span class="pill ${p.fitnessStatus === "FIT TO PLAY" ? "pill-fit" : "pill-unfit"}">
                                        ${esc(p.fitnessStatus)}
                                    </span>
                                </td>
                                <td><input id="med-p-${esc(p.playerId)}" value="${esc(p.medicalCondition)}" style="min-width:280px; width:100%;"></td>
                                <td><button class="btn btn-danger btn-sm" data-med-player="${esc(p.playerId)}">Update Notes</button></td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
        </div>

        <div class="card">
            <h3 class="section-title">Restricted Staff Medical Records</h3>
            <div class="table-wrap">
                <table>
                    <thead><tr><th>Staff ID</th><th>Name</th><th>Role</th><th>Private Medical Condition</th><th>Action</th></tr></thead>
                    <tbody>
                        ${state.staff.map(s => `
                            <tr>
                                <td>${esc(s.staffId)}</td>
                                <td><strong>${esc(s.name)}</strong></td>
                                <td>${esc(s.staffRole)}</td>
                                <td><input id="med-s-${esc(s.staffId)}" value="${esc(s.medicalCondition)}" style="min-width:260px; width:100%;"></td>
                                <td><button class="btn btn-primary btn-sm" data-med-staff="${esc(s.staffId)}">Update Notes</button></td>
                            </tr>
                        `).join("")}
                    </tbody>
                </table>
            </div>
        </div>
    `;

    container.querySelectorAll("[data-med-player]").forEach(btn => {
        btn.addEventListener("click", async () => {
            const playerId = btn.dataset.medPlayer;
            try {
                state = await api("/api/healthcoach/players/" + encodeURIComponent(playerId) + "/medical", "POST", {
                    notes: document.getElementById("med-p-" + playerId).value.trim()
                });
                renderDashboard();
                showToast("Updated protected medical record and recalculated fitness.");
            } catch (err) {
                showToast(err.message, true);
            }
        });
    });

    container.querySelectorAll("[data-med-staff]").forEach(btn => {
        btn.addEventListener("click", async () => {
            const staffId = btn.dataset.medStaff;
            try {
                state = await api("/api/healthcoach/staff/" + encodeURIComponent(staffId) + "/medical", "POST", {
                    notes: document.getElementById("med-s-" + staffId).value.trim()
                });
                renderDashboard();
                showToast("Updated protected staff medical record.");
            } catch (err) {
                showToast(err.message, true);
            }
        });
    });
}

init();
