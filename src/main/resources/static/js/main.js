// ホーム画面(main.html): キャリアセンター予約の確認とキャンセル
//   GET    /api/reservations/me        自分の予約(これから先のもの)
//   DELETE /api/reservations/{id}      予約のキャンセル
document.addEventListener("DOMContentLoaded", () => {
    const bookingList = document.getElementById("bookingList");
    if (!bookingList) return;

    const WEEKDAYS = ["日", "月", "火", "水", "木", "金", "土"];

    // 予約の一覧の上に、キャンセル結果などのメッセージを出す場所を作る
    const messageEl = document.createElement("p");
    messageEl.className = "booking-message";
    messageEl.setAttribute("role", "status");
    bookingList.parentNode.insertBefore(messageEl, bookingList);

    function showMessage(text, ok) {
        messageEl.textContent = text;
        messageEl.className = "booking-message" + (text ? (ok ? " msg-ok" : " msg-error") : "");
    }

    function showEmpty(text) {
        bookingList.textContent = "";
        const p = document.createElement("p");
        p.className = "booking-empty";
        p.textContent = text;
        bookingList.appendChild(p);
    }

    // サーバーの返事をJSONとして読む(ログインが切れていると、ログイン画面のHTMLが返る)
    async function fetchJson(url, options) {
        const res = await fetch(url, options);
        const type = res.headers.get("content-type") || "";
        if (res.redirected || !type.includes("application/json")) {
            throw new Error("SESSION");
        }
        return { res, data: await res.json() };
    }

    function handleError(err) {
        if (err.message === "SESSION") {
            showMessage("ログインの有効期限が切れました。ログインし直してください。", false);
            setTimeout(() => { window.location.href = "login.html"; }, 1500);
        } else {
            showMessage("通信に失敗しました。時間をおいてもう一度お試しください。", false);
        }
    }

    function formatDateTime(dateText, timeText) {
        const [y, m, d] = dateText.split("-").map(Number);
        const w = WEEKDAYS[new Date(y, m - 1, d).getDay()];
        return `${y}年${m}月${d}日(${w}) ${timeText}`;
    }

    async function cancelBooking(item, label) {
        if (!window.confirm(`${label} の予約をキャンセルしますか？`)) return;
        showMessage("", true);
        try {
            const { res, data } = await fetchJson(`/api/reservations/${item.id}`, { method: "DELETE" });
            await loadBookings();
            showMessage(data.message || (res.ok ? "予約をキャンセルしました。" : "キャンセルできませんでした。"), res.ok && data.success);
        } catch (err) {
            handleError(err);
        }
    }

    function renderBookings(reservations) {
        if (reservations.length === 0) {
            showEmpty("現在予約はありません。");
            return;
        }
        bookingList.textContent = "";
        reservations.forEach((item) => {
            const label = formatDateTime(item.date, item.time);

            const card = document.createElement("div");
            card.className = "booking-card";

            const badge = document.createElement("span");
            badge.className = "booking-badge";
            badge.textContent = "予約確定";

            const date = document.createElement("span");
            date.className = "booking-date";
            date.textContent = label;

            const cancelBtn = document.createElement("button");
            cancelBtn.type = "button";
            cancelBtn.className = "booking-cancel";
            cancelBtn.textContent = "キャンセル";
            cancelBtn.addEventListener("click", () => cancelBooking(item, label));

            card.appendChild(badge);
            card.appendChild(date);
            card.appendChild(cancelBtn);
            bookingList.appendChild(card);
        });
    }

    async function loadBookings() {
        try {
            const { res, data } = await fetchJson("/api/reservations/me");
            if (!res.ok || !Array.isArray(data.reservations)) {
                showEmpty("予約を取得できませんでした。");
                return;
            }
            renderBookings(data.reservations);
        } catch (err) {
            showEmpty("予約を取得できませんでした。");
            handleError(err);
        }
    }

    loadBookings();
});
