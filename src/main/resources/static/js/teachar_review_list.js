// 教員用の体験談一覧(teachar_review_list.html): 投稿者つきの一覧と、削除
//   GET    /api/teacher/reviews
//   DELETE /api/teacher/reviews/{id}
document.addEventListener('DOMContentLoaded', () => {
    const listEl = document.getElementById('reviewList');
    if (!listEl) return;
    const keywordEl = document.getElementById('reviewKeyword');
    const countEl = document.getElementById('reviewCount');
    const messageEl = document.getElementById('reviewMessage');

    let reviews = [];

    function posterText(r) {
        return r.posterLoginId ? `${r.posterName || ''}(${r.posterLoginId})` : '(削除されたユーザー)';
    }

    function detailBlock(title, text) {
        const block = TeacherUI.el('div', 'detail-block');
        block.appendChild(TeacherUI.el('div', 'detail-title', title));
        block.appendChild(TeacherUI.el('div', 'pre-wrap', text || '—'));
        return block;
    }

    function card(r) {
        const item = TeacherUI.el('article', 'review-item');

        const head = TeacherUI.el('div', 'review-head');
        const title = TeacherUI.el('div', 'review-title');
        title.appendChild(TeacherUI.el('strong', 'review-company', r.company));
        [labelOf('industry', r.industry), labelOf('phase', r.phase), labelOf('format', r.format)]
            .filter((t) => t)
            .forEach((t) => title.appendChild(TeacherUI.el('span', 'tag', t)));
        head.appendChild(title);

        const delBtn = TeacherUI.el('button', 'danger-btn', '削除');
        delBtn.type = 'button';
        delBtn.addEventListener('click', () => removeReview(r));
        head.appendChild(delBtn);
        item.appendChild(head);

        item.appendChild(TeacherUI.el('div', 'review-meta', `投稿日: ${r.date || '—'} / 投稿者: ${posterText(r)}`));
        item.appendChild(detailBlock('面接の雰囲気、所要時間', r.atmosphere));
        item.appendChild(detailBlock('面接の質問内容', r.questions));
        item.appendChild(detailBlock('後輩へのアドバイス', r.advice));
        return item;
    }

    function matches(r, keyword) {
        if (!keyword) return true;
        const text = [r.company, r.posterName, r.posterLoginId, r.atmosphere, r.questions, r.advice,
            labelOf('industry', r.industry), labelOf('phase', r.phase), labelOf('format', r.format)]
            .filter(Boolean).join('\n').toLowerCase();
        return text.includes(keyword.toLowerCase());
    }

    function render() {
        const keyword = keywordEl ? keywordEl.value.trim() : '';
        const shown = reviews.filter((r) => matches(r, keyword));
        listEl.textContent = '';
        if (shown.length === 0) {
            listEl.appendChild(TeacherUI.el('p', 'empty-text',
                reviews.length === 0 ? '体験談はまだ投稿されていません。' : '該当する体験談はありません。'));
        } else {
            shown.forEach((r) => listEl.appendChild(card(r)));
        }
        countEl.textContent = `${shown.length}件 / 全${reviews.length}件`;
    }

    async function load() {
        try {
            const { res, data } = await TeacherUI.fetchJson('/api/teacher/reviews');
            if (!res.ok || !Array.isArray(data.reviews)) {
                TeacherUI.setMessage(messageEl, data.message || '体験談を取得できませんでした。', false);
                return;
            }
            reviews = data.reviews;
            render();
        } catch (err) {
            TeacherUI.handleError(err, messageEl);
        }
    }

    async function removeReview(r) {
        const label = `「${r.company}」${labelOf('phase', r.phase)}の体験談(投稿者: ${posterText(r)})`;
        if (!window.confirm(`${label}を削除します。元に戻せません。よろしいですか？`)) return;
        TeacherUI.setMessage(messageEl, '', true);
        try {
            const { res, data } = await TeacherUI.fetchJson(`/api/teacher/reviews/${r.id}`, { method: 'DELETE' });
            await load();   // 最新の一覧にする(すでに削除されていた場合も、一覧から消える)
            TeacherUI.setMessage(messageEl, data.message || (res.ok ? '削除しました。' : '削除できませんでした。'), res.ok && data.success);
        } catch (err) {
            TeacherUI.handleError(err, messageEl);
        }
    }

    if (keywordEl) keywordEl.addEventListener('input', render);
    load();
});
