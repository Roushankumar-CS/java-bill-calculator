(function () {
    const THEME_KEY = "ebill_theme";
    const HISTORY_KEY = "ebill_history_v1";

    if (localStorage.getItem(THEME_KEY) === "dark") {
        document.documentElement.setAttribute("data-theme", "dark");
    }

    window.toggleTheme = function () {
        const current = document.documentElement.getAttribute("data-theme");
        const next = current === "dark" ? "light" : "dark";
        if (next === "dark") {
            document.documentElement.setAttribute("data-theme", "dark");
        } else {
            document.documentElement.removeAttribute("data-theme");
        }
        localStorage.setItem(THEME_KEY, next);
    };

    window.updateWhatIfTotals = function () {
        const container = document.querySelector(".whatif-list");
        if (!container) return;
        const currency = container.getAttribute("data-currency") || "Rs";
        const sliders = container.querySelectorAll(".whatif-slider");
        let totalKwh = 0;
        let totalRs = 0;
        sliders.forEach(function (slider) {
            const hrs = parseFloat(slider.value || "0");
            const kwhPerHr = parseFloat(slider.getAttribute("data-kwh") || "0");
            const rsPerHr = parseFloat(slider.getAttribute("data-rs") || "0");
            const rowLabel = slider.parentElement.querySelector(".slider-val");
            if (rowLabel) {
                rowLabel.textContent = hrs + " hrs/day";
            }
            totalKwh += hrs * kwhPerHr;
            totalRs += hrs * rsPerHr;
        });
        const summary = document.getElementById("whatIfSummary");
        if (summary) {
            summary.textContent = Math.round(totalKwh) + " kWh/mo (~" + currency + " " + totalRs.toFixed(2) + "/mo)";
        }
    };

    window.copyBillSummary = function (btn) {
        const summaryEl = document.getElementById("billShareData");
        if (!summaryEl) return;
        const text = summaryEl.getAttribute("data-summary") || "";
        if (navigator.clipboard && navigator.clipboard.writeText) {
            navigator.clipboard.writeText(text).then(function () {
                const orig = btn.textContent;
                btn.textContent = "Copied!";
                setTimeout(function () { btn.textContent = orig; }, 1800);
            });
        }
    };

    window.clearBillHistory = function () {
        localStorage.removeItem(HISTORY_KEY);
        renderHistory();
    };

    function recordCurrentBill() {
        const el = document.getElementById("billShareData");
        if (!el) return;
        const entry = {
            state: el.getAttribute("data-state"),
            category: el.getAttribute("data-category"),
            units: el.getAttribute("data-units"),
            total: el.getAttribute("data-total"),
            currency: el.getAttribute("data-currency"),
            time: new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })
        };
        let list = [];
        try {
            list = JSON.parse(localStorage.getItem(HISTORY_KEY) || "[]");
        } catch (e) {
            list = [];
        }
        list.unshift(entry);
        list = list.slice(0, 5);
        localStorage.setItem(HISTORY_KEY, JSON.stringify(list));
    }

    function renderHistory() {
        const listEl = document.getElementById("historyList");
        const cardEl = document.getElementById("historyCard");
        if (!listEl || !cardEl) return;
        let list = [];
        try {
            list = JSON.parse(localStorage.getItem(HISTORY_KEY) || "[]");
        } catch (e) {
            list = [];
        }
        if (list.length === 0) {
            cardEl.style.display = "none";
            return;
        }
        cardEl.style.display = "block";
        listEl.innerHTML = "";
        list.forEach(function (item) {
            const li = document.createElement("li");
            const left = document.createElement("span");
            left.textContent = item.state + " • " + item.category + " • " + item.units + " kWh (" + item.time + ")";
            const right = document.createElement("strong");
            right.textContent = item.currency + " " + item.total;
            li.appendChild(left);
            li.appendChild(right);
            listEl.appendChild(li);
        });
    }

    recordCurrentBill();
    renderHistory();
})();

(function () {
    const SENIOR_KEY = "ebill_senior_mode";

    function applySeniorState(enabled) {
        if (enabled) {
            document.documentElement.setAttribute("data-senior", "true");
        } else {
            document.documentElement.removeAttribute("data-senior");
        }
        const btn = document.getElementById("seniorToggle");
        if (btn) {
            btn.setAttribute("aria-pressed", enabled ? "true" : "false");
        }
    }

    applySeniorState(localStorage.getItem(SENIOR_KEY) === "true");

    window.toggleSeniorMode = function () {
        const next = document.documentElement.getAttribute("data-senior") !== "true";
        applySeniorState(next);
        localStorage.setItem(SENIOR_KEY, next ? "true" : "false");
    };
})();
