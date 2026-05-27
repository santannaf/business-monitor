(function () {
    "use strict";

    var STORAGE_KEY = "theme";
    var VALID = ["light", "dark", "auto"];

    function readPreference() {
        try {
            var stored = window.localStorage.getItem(STORAGE_KEY);
            if (stored && VALID.indexOf(stored) >= 0) {
                return stored;
            }
        } catch (e) {}
        return "auto";
    }

    function systemPrefersDark() {
        return window.matchMedia && window.matchMedia("(prefers-color-scheme: dark)").matches;
    }

    function resolveTheme(preference) {
        if (preference === "dark") return "dark";
        if (preference === "light") return "light";
        return systemPrefersDark() ? "dark" : "light";
    }

    function apply(preference) {
        var resolved = resolveTheme(preference);
        document.documentElement.setAttribute("data-theme", resolved);
        document.documentElement.setAttribute("data-theme-preference", preference);
    }

    function cycle() {
        var current = readPreference();
        var next;
        if (current === "auto") next = "light";
        else if (current === "light") next = "dark";
        else next = "auto";
        try {
            window.localStorage.setItem(STORAGE_KEY, next);
        } catch (e) {}
        apply(next);
        return { preference: next, resolved: resolveTheme(next) };
    }

    function current() {
        var preference = readPreference();
        return { preference: preference, resolved: resolveTheme(preference) };
    }

    apply(readPreference());

    if (window.matchMedia) {
        var media = window.matchMedia("(prefers-color-scheme: dark)");
        var listener = function () {
            if (readPreference() === "auto") {
                apply("auto");
            }
        };
        if (media.addEventListener) {
            media.addEventListener("change", listener);
        } else if (media.addListener) {
            media.addListener(listener);
        }
    }

    window.Theme = {
        cycle: cycle,
        current: current,
        apply: apply
    };
})();
