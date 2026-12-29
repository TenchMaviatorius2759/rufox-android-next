(() => {
    "use strict";
    const docUri = document.documentURI || window.location.href || "";
    const qIdx = docUri.indexOf("?");
    const queryStr = qIdx >= 0 ? docUri.slice(qIdx + 1) : (window.location.search || "").replace(/^\?/, "");
    const params = new URLSearchParams(queryStr);
    const theme = params.get("theme") || "dark";
    document.documentElement.setAttribute("data-theme", theme);

    const failedUrl = params.get("url") || "";
    const autoMinistry = params.get("autoMinistry") === "1";
    const showSsl = params.get("showSsl") === "1";
    const httpsOnly = params.get("httpsOnly") === "1";

    const rootCard = document.getElementById("rootCard");
    const titleEl = document.getElementById("title");
    const descEl = document.getElementById("desc");
    const urlBox = document.getElementById("urlBox");
    const badgeEl = document.getElementById("badge");
    const retryBtn = document.getElementById("retryBtn");
    const backBtn = document.getElementById("backBtn");
    const httpBtn = document.getElementById("httpBtn");
    const advBtn = document.getElementById("advBtn");
    const advPanel = document.getElementById("advPanel");
    const advText = document.getElementById("advText");
    const acceptBtn = document.getElementById("acceptBtn");

    function revealUi(customTitle, customDesc, customBadge) {
        if (customBadge) badgeEl.textContent = customBadge;
        titleEl.textContent = customTitle || params.get("title") || "Не удалось загрузить страницу";
        descEl.textContent = customDesc || params.get("desc") || "";
        if (failedUrl) {
            urlBox.textContent = failedUrl;
            urlBox.classList.remove("hidden");
        }
        rootCard.classList.remove("hidden");
    }

    retryBtn.addEventListener("click", () => {
        window.location.reload();
    });

    if (window.history.length <= 1) {
        backBtn.classList.add("hidden");
    } else {
        backBtn.addEventListener("click", () => window.history.back());
    }

    if (httpsOnly && typeof document.reloadWithHttpsOnlyException === "function") {
        httpBtn.classList.remove("hidden");
        httpBtn.addEventListener("click", () => {
            document.reloadWithHttpsOnlyException();
        });
    }

    const canAddException = typeof document.addCertException === "function";

    if (autoMinistry && showSsl && canAddException) {
        let hostKey = "rufox_ministry_try";
        try {
            hostKey = "rufox_ministry_try_" + new URL(failedUrl).host;
        } catch {}
        let alreadyTried = false;
        try {
            alreadyTried = sessionStorage.getItem(hostKey) === "1";
        } catch {}
        if (!alreadyTried) {
            try {
                sessionStorage.setItem(hostKey, "1");
            } catch {}
            document.addCertException(true).then(() => {
                window.location.reload();
            }).catch(() => {
                revealUi(
                    "Сертификат Минцифры проверен",
                    "Автоматическое добавление исключения отклонено. Нажмите «Продолжить» или установите корневой сертификат в Настройки → Сертификаты Минцифры.",
                    "УЦ Минцифры"
                );
                advBtn.classList.remove("hidden");
                advText.textContent = "Цепочка Russian Trusted Sub CA → Root CA криптографически подтверждена.";
            });
            return;
        }
    } else if (autoMinistry && (!showSsl || !canAddException)) {
        revealUi(
            "Требуется системная установка УЦ Минцифры",
            "Цепочка Russian Trusted Sub CA → Root CA подтверждена, но сайт защищён HSTS. Откройте Настройки → Конфиденциальность → Сертификаты Минцифры и установите корень в Android.",
            "УЦ Минцифры"
        );
        return;
    }

    if (showSsl && canAddException) {
        advBtn.classList.remove("hidden");
        advBtn.addEventListener("click", () => {
            advPanel.classList.toggle("open");
        });
        acceptBtn.addEventListener("click", async () => {
            try {
                await document.addCertException(true);
                window.location.reload();
            } catch {}
        });
    }

    revealUi(null, null, null);
})();
