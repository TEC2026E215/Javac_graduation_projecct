// 教員用の画面で共通して使う処理
const TeacherUI = {
    WEEKDAYS: ['日', '月', '火', '水', '木', '金', '土'],

    // サーバーの返事をJSONとして読む。
    // ログインが切れていると、JSONではなくログイン画面のHTMLが返るので、その場合は 'SESSION' を投げる
    async fetchJson(url, options) {
        const res = await fetch(url, options);
        const type = res.headers.get('content-type') || '';
        if (res.redirected || !type.includes('application/json')) {
            throw new Error('SESSION');
        }
        return { res, data: await res.json() };
    },

    // メッセージの表示(textContent なので、入力内容がHTMLとして解釈されることはない)
    setMessage(el, text, ok) {
        if (!el) return;
        el.textContent = text || '';
        el.className = 'message' + (text ? (ok ? ' msg-ok' : ' msg-error') : '');
    },

    handleError(err, el) {
        if (err && err.message === 'SESSION') {
            TeacherUI.setMessage(el, 'ログインの有効期限が切れました。ログインし直してください。', false);
            setTimeout(() => { window.location.href = 'login.html'; }, 1500);
        } else {
            TeacherUI.setMessage(el, '通信に失敗しました。時間をおいてもう一度お試しください。', false);
        }
    },

    // "2026-12-10" → "2026年12月10日(木)"
    formatDate(dateText) {
        const [y, m, d] = dateText.split('-').map(Number);
        return `${y}年${m}月${d}日(${TeacherUI.WEEKDAYS[new Date(y, m - 1, d).getDay()]})`;
    },

    // 要素を作る(テキストは textContent で入れる)
    el(tag, className, text) {
        const node = document.createElement(tag);
        if (className) node.className = className;
        if (text !== undefined && text !== null) node.textContent = text;
        return node;
    }
};
