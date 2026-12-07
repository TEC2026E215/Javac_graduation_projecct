// ユーザー登録・削除(reg_del.html)
//   GET  /api/teacher/users                       一覧(種別・卒業予定年・キーワードで絞り込み)
//   POST /api/teacher/users                       登録(初期パスワードは自動で作られ、1回だけ返る)
//   POST /api/teacher/users/delete                削除(複数まとめて)
//   POST /api/teacher/users/{id}/reset-password   パスワードの再発行
document.addEventListener('DOMContentLoaded', () => {
    const $ = (id) => document.getElementById(id);
    const roleSel = $('regRole');
    if (!roleSel) return;

    const rowsEl = $('regRows');
    const rowsLabel = $('regRowsLabel');
    const registerBtn = $('registerBtn');
    const registerMsg = $('registerMessage');
    const resultBox = $('registerResult');
    const resultSummary = $('resultSummary');
    const resultBody = $('resultBody');
    const csvBtn = $('csvBtn');
    const filterRole = $('filterRole');
    const filterYear = $('filterYear');
    const filterKeyword = $('filterKeyword');
    const searchBtn = $('searchBtn');
    const userBody = $('userBody');
    const userCount = $('userCount');
    const userMsg = $('userMessage');
    const checkAll = $('checkAll');
    const deleteBtn = $('deleteBtn');
    const notice = $('passwordNotice');

    const JSON_HEADERS = { 'Content-Type': 'application/json' };
    let createdRows = [];   // 登録できた人(CSVに保存する用)

    // ---------- 登録: 入力欄の説明を、種別に合わせて切り替える ----------
    function updateRoleHint() {
        if (roleSel.value === 'STUDENT') {
            rowsLabel.textContent = '1行に1人: 学籍番号, 氏名, 卒業予定年';
            rowsEl.placeholder = '2501001,山田 太郎,2029\n2501002,佐藤 花子,2029';
        } else {
            rowsLabel.textContent = '1行に1人: 教員ID, 氏名';
            rowsEl.placeholder = 'T002,佐藤 先生\nT003,鈴木 先生';
        }
    }

    // 貼り付けた文章を、1人ずつに分ける(空行は無視)
    // 区切りは、タブ(Excelからの貼り付け)があればタブだけ。なければ、カンマ(半角・全角)
    function parseRows(role, text) {
        return text.split(/\r?\n/)
            .map((line) => line.trim())
            .filter((line) => line !== '')
            .map((line) => {
                const parts = line.split(line.includes('\t') ? /\t/ : /,|，/).map((p) => p.trim());
                const yearText = parts[2] || '';
                const year = role === 'STUDENT' && /^\d{4}$/.test(yearText) ? parseInt(yearText, 10) : null;
                return { line, loginId: parts[0] || '', name: parts[1] || '', graduationYear: year };
            });
    }

    // ---------- 登録の結果 ----------
    const STATUS_TEXT = { created: '登録しました', skipped: '登録済みのためスキップ', error: 'エラー' };

    function showResults(results, rows) {
        createdRows = results.filter((r) => r.status === 'created');
        resultBody.textContent = '';
        results.forEach((r) => {
            const tr = TeacherUI.el('tr', 'row-' + r.status);
            tr.appendChild(TeacherUI.el('td', null, r.loginId));
            tr.appendChild(TeacherUI.el('td', null, r.name));
            tr.appendChild(TeacherUI.el('td', null, STATUS_TEXT[r.status] || r.status));
            const last = TeacherUI.el('td');
            if (r.status === 'created') {
                last.appendChild(TeacherUI.el('code', 'password', r.password));
            } else {
                last.textContent = r.message || '';
            }
            tr.appendChild(last);
            resultBody.appendChild(tr);
        });
        resultSummary.textContent = createdRows.length > 0
            ? '初期パスワードは、この画面でしか確認できません。CSVで保存するか、控えてから本人に渡してください。'
            : '';
        csvBtn.disabled = createdRows.length === 0;
        resultBox.hidden = false;

        // 登録できなかった行だけを入力欄に残す(直して、もう一度登録できるように)
        rowsEl.value = rows.filter((row, i) => !results[i] || results[i].status !== 'created')
            .map((row) => row.line).join('\n');
    }

    async function register() {
        const role = roleSel.value;
        const rows = parseRows(role, rowsEl.value);
        if (rows.length === 0) {
            TeacherUI.setMessage(registerMsg, '登録するユーザーを入力してください。', false);
            return;
        }
        registerBtn.disabled = true;   // 二重送信の防止
        TeacherUI.setMessage(registerMsg, '登録しています…', true);
        try {
            const { res, data } = await TeacherUI.fetchJson('/api/teacher/users', {
                method: 'POST',
                headers: JSON_HEADERS,
                body: JSON.stringify({
                    role,
                    users: rows.map((r) => ({ loginId: r.loginId, name: r.name, graduationYear: r.graduationYear }))
                })
            });
            if (Array.isArray(data.results)) {
                showResults(data.results, rows);
                TeacherUI.setMessage(registerMsg, data.message, data.created > 0 && data.failed === 0);
                if (data.created > 0) loadUsers();
            } else {
                TeacherUI.setMessage(registerMsg, data.message || '登録に失敗しました。', false);
            }
        } catch (err) {
            TeacherUI.handleError(err, registerMsg);
        } finally {
            registerBtn.disabled = false;
        }
    }

    // ---------- CSVで保存(初期パスワードの控え) ----------
    function csvCell(value) {
        let s = String(value === null || value === undefined ? '' : value);
        if (/^[=+\-@\t\r]/.test(s)) s = "'" + s;           // Excelで数式として実行されないようにする
        if (/[",\r\n]/.test(s)) s = '"' + s.replace(/"/g, '""') + '"';
        return s;
    }

    function downloadCsv() {
        if (createdRows.length === 0) return;
        const lines = ['ログインID,氏名,初期パスワード']
            .concat(createdRows.map((r) => [r.loginId, r.name, r.password].map(csvCell).join(',')));
        const blob = new Blob(['\uFEFF' + lines.join('\r\n') + '\r\n'], { type: 'text/csv;charset=utf-8' });
        const url = URL.createObjectURL(blob);
        const now = new Date();
        const ymd = `${now.getFullYear()}${String(now.getMonth() + 1).padStart(2, '0')}${String(now.getDate()).padStart(2, '0')}`;
        const a = document.createElement('a');
        a.href = url;
        a.download = `initial_passwords_${ymd}.csv`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        setTimeout(() => URL.revokeObjectURL(url), 1000);
    }

    // ---------- 一覧 ----------
    function selectedIds() {
        return [...userBody.querySelectorAll('input[type="checkbox"]:checked')].map((c) => Number(c.value));
    }

    function updateDeleteButton() {
        const n = selectedIds().length;
        deleteBtn.disabled = n === 0;
        deleteBtn.textContent = n === 0 ? '選択したユーザーを削除' : `選択した${n}人を削除`;
        const boxes = userBody.querySelectorAll('input[type="checkbox"]');
        checkAll.checked = boxes.length > 0 && n === boxes.length;
    }

    function renderUsers(users) {
        userBody.textContent = '';
        userCount.textContent = `${users.length}人`;
        checkAll.checked = false;
        if (users.length === 0) {
            const tr = TeacherUI.el('tr');
            const td = TeacherUI.el('td', 'empty-text', '該当するユーザーはいません。');
            td.colSpan = 6;
            tr.appendChild(td);
            userBody.appendChild(tr);
            updateDeleteButton();
            return;
        }
        users.forEach((u) => {
            const tr = TeacherUI.el('tr');

            const checkTd = TeacherUI.el('td', 'check-cell');
            const box = document.createElement('input');
            box.type = 'checkbox';
            box.value = u.id;
            box.setAttribute('aria-label', `${u.name}を選ぶ`);
            box.addEventListener('change', updateDeleteButton);
            checkTd.appendChild(box);
            tr.appendChild(checkTd);

            tr.appendChild(TeacherUI.el('td', null, u.loginId));
            tr.appendChild(TeacherUI.el('td', null, u.name));
            tr.appendChild(TeacherUI.el('td', null, labelOf('role', u.role)));
            tr.appendChild(TeacherUI.el('td', null, u.graduationYear ? `${u.graduationYear}年` : '—'));

            const opTd = TeacherUI.el('td');
            const resetBtn = TeacherUI.el('button', 'small-btn', 'パスワード再発行');
            resetBtn.type = 'button';
            resetBtn.addEventListener('click', () => resetPassword(u));
            opTd.appendChild(resetBtn);
            tr.appendChild(opTd);

            userBody.appendChild(tr);
        });
        updateDeleteButton();
    }

    async function loadUsers() {
        const params = new URLSearchParams();
        if (filterRole.value) params.set('role', filterRole.value);
        if (/^\d{4}$/.test(filterYear.value.trim())) params.set('graduatedBy', filterYear.value.trim());
        if (filterKeyword.value.trim()) params.set('keyword', filterKeyword.value.trim());
        const query = params.toString();
        try {
            const { res, data } = await TeacherUI.fetchJson('/api/teacher/users' + (query ? '?' + query : ''));
            if (!res.ok || !Array.isArray(data.users)) {
                TeacherUI.setMessage(userMsg, data.message || 'ユーザーを取得できませんでした。', false);
                return;
            }
            renderUsers(data.users);
        } catch (err) {
            TeacherUI.handleError(err, userMsg);
        }
    }

    // ---------- 削除 ----------
    async function deleteSelected() {
        const ids = selectedIds();
        if (ids.length === 0) return;
        const ok = window.confirm(
            `${ids.length}人を削除します。\n・投稿した体験談は残ります(投稿者は空になります)\n・その人のキャリアセンター予約は取り消されます\n・元に戻せません\nよろしいですか？`);
        if (!ok) return;
        deleteBtn.disabled = true;
        TeacherUI.setMessage(userMsg, '', true);
        try {
            const { res, data } = await TeacherUI.fetchJson('/api/teacher/users/delete', {
                method: 'POST',
                headers: JSON_HEADERS,
                body: JSON.stringify({ ids })
            });
            await loadUsers();
            let text = data.message || (res.ok ? '削除しました。' : '削除できませんでした。');
            if (Array.isArray(data.skipped) && data.skipped.length > 0) {
                text += ' ' + data.skipped.map((s) => `${s.loginId || s.id}: ${s.reason}`).join(' / ');
            }
            TeacherUI.setMessage(userMsg, text, res.ok && data.success && !(data.skipped && data.skipped.length));
        } catch (err) {
            TeacherUI.handleError(err, userMsg);
        } finally {
            updateDeleteButton();
        }
    }

    // ---------- パスワードの再発行 ----------
    function showNotice(loginId, password) {
        notice.textContent = '';
        notice.appendChild(TeacherUI.el('div', null, `${loginId} の新しいパスワード(この画面でしか確認できません)`));
        notice.appendChild(TeacherUI.el('code', 'password', password));
        const copyBtn = TeacherUI.el('button', 'small-btn', 'コピー');
        copyBtn.type = 'button';
        copyBtn.addEventListener('click', async () => {
            try {
                await navigator.clipboard.writeText(password);
                copyBtn.textContent = 'コピーしました';
            } catch (e) {
                copyBtn.textContent = 'コピーできませんでした';
            }
        });
        notice.appendChild(copyBtn);
        notice.hidden = false;
    }

    async function resetPassword(u) {
        const ok = window.confirm(`${u.name}(${u.loginId}) のパスワードを再発行します。\n今のパスワードは使えなくなります。よろしいですか？`);
        if (!ok) return;
        TeacherUI.setMessage(userMsg, '', true);
        notice.hidden = true;
        try {
            const { res, data } = await TeacherUI.fetchJson(`/api/teacher/users/${u.id}/reset-password`, { method: 'POST' });
            if (res.ok && data.success) {
                showNotice(data.loginId, data.password);
            } else {
                TeacherUI.setMessage(userMsg, data.message || '再発行できませんでした。', false);
            }
        } catch (err) {
            TeacherUI.handleError(err, userMsg);
        }
    }

    // ---------- 画面の部品をつなぐ ----------
    roleSel.addEventListener('change', updateRoleHint);
    registerBtn.addEventListener('click', register);
    csvBtn.addEventListener('click', downloadCsv);
    searchBtn.addEventListener('click', loadUsers);
    filterKeyword.addEventListener('keydown', (e) => { if (e.key === 'Enter') loadUsers(); });
    deleteBtn.addEventListener('click', deleteSelected);
    checkAll.addEventListener('change', () => {
        userBody.querySelectorAll('input[type="checkbox"]').forEach((c) => { c.checked = checkAll.checked; });
        updateDeleteButton();
    });

    updateRoleHint();
    loadUsers();
});
