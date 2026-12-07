// 教員ホーム(teachar_main.html): キャリアセンター予約の一覧(全員分・これから先)
//   GET /api/teacher/reservations
document.addEventListener('DOMContentLoaded', async () => {
    const box = document.getElementById('teacherBookingList');
    if (!box) return;

    function showText(text) {
        box.textContent = '';
        box.appendChild(TeacherUI.el('p', 'empty-text', text));
    }

    function render(reservations) {
        if (reservations.length === 0) {
            showText('現在、これから先の予約はありません。');
            return;
        }
        box.textContent = '';
        box.appendChild(TeacherUI.el('p', 'count', `これから先の予約: ${reservations.length}件`));

        const wrap = TeacherUI.el('div', 'table-wrap');
        const table = TeacherUI.el('table', 'data-table');
        const head = TeacherUI.el('tr');
        ['日時', '学生', '相談内容'].forEach((h) => head.appendChild(TeacherUI.el('th', null, h)));
        table.appendChild(TeacherUI.el('thead')).appendChild(head);

        const tbody = TeacherUI.el('tbody');
        reservations.forEach((r) => {
            const tr = TeacherUI.el('tr');
            tr.appendChild(TeacherUI.el('td', null, `${TeacherUI.formatDate(r.date)} ${r.time}`));
            tr.appendChild(TeacherUI.el('td', null, `${r.name}(${r.loginId})`));
            tr.appendChild(TeacherUI.el('td', 'pre-wrap', r.content || '—'));
            tbody.appendChild(tr);
        });
        table.appendChild(tbody);
        wrap.appendChild(table);
        box.appendChild(wrap);
    }

    try {
        const { res, data } = await TeacherUI.fetchJson('/api/teacher/reservations');
        if (!res.ok || !Array.isArray(data.reservations)) {
            showText(data.message || '予約を取得できませんでした。');
            return;
        }
        render(data.reservations);
    } catch (err) {
        showText(err.message === 'SESSION'
            ? 'ログインの有効期限が切れました。ログインし直してください。'
            : '予約を取得できませんでした。');
        if (err.message === 'SESSION') {
            setTimeout(() => { window.location.href = 'login.html'; }, 1500);
        }
    }
});
