// キャリアセンター予約画面(cs_booking.html)
//  ・カレンダー : GET  /api/reservations/availability で、予約できる日(○)とできない日(×)を表示
//  ・日付を選ぶ : GET  /api/reservations/slots で、その日の時間枠を表示
//  ・予約する   : POST /api/reservations

const today = new Date();
const startYear = today.getFullYear();
const startMonth = today.getMonth() + 1;

let currentYear = startYear;
let currentMonth = startMonth;
let selectedDate = null;   // 選んだ日  'YYYY-MM-DD'
let selectedTime = null;   // 選んだ時間 'HH:mm'
let renderSeq = 0;         // 月を素早く切り替えたとき、古い結果で上書きしないための番号
let slotSeq = 0;

const WEEKDAYS = ['日', '月', '火', '水', '木', '金', '土'];
const pad = (n) => String(n).padStart(2, '0');

// ---------- 共通 ----------
function showMessage(id, text, ok) {
    const el = document.getElementById(id);
    if (!el) return;
    el.textContent = text;   // textContent なので、HTMLとして解釈されることはない
    el.className = 'calendar-message' + (text ? (ok ? ' msg-ok' : ' msg-error') : '');
}

// サーバーの返事をJSONとして読む。
// ログインが切れていると、JSONではなくログイン画面のHTMLが返るので、その場合は 'SESSION' を投げる
async function fetchJson(url, options) {
    const res = await fetch(url, options);
    const type = res.headers.get('content-type') || '';
    if (res.redirected || !type.includes('application/json')) {
        throw new Error('SESSION');
    }
    return { res, data: await res.json() };
}

function handleError(err, messageId) {
    if (err.message === 'SESSION') {
        showMessage(messageId, 'ログインの有効期限が切れました。ログインし直してください。', false);
        setTimeout(() => { window.location.href = 'login.html'; }, 1500);
    } else {
        showMessage(messageId, '通信に失敗しました。時間をおいてもう一度お試しください。', false);
    }
}

function formatDate(dateText) {
    const [y, m, d] = dateText.split('-').map(Number);
    const w = WEEKDAYS[new Date(y, m - 1, d).getDay()];
    return `${y}年${m}月${d}日(${w})`;
}

// ---------- カレンダー ----------
async function renderCalendar() {
    const monthYearEl = document.getElementById('monthYear');
    const container = document.getElementById('daysContainer');
    if (!monthYearEl || !container) return;

    const seq = ++renderSeq;
    monthYearEl.textContent = `${currentYear}/${currentMonth}`;
    showMessage('calendarMessage', '', true);

    // その月の ○/× をサーバーから取得する。取得できなかったときは、全部 × にして予約させない
    let monthData = {};
    try {
        const { res, data } = await fetchJson(`/api/reservations/availability?year=${currentYear}&month=${currentMonth}`);
        if (res.ok && data.days) {
            monthData = data.days;
        } else {
            showMessage('calendarMessage', data.message || '予約状況を取得できませんでした。', false);
        }
    } catch (err) {
        handleError(err, 'calendarMessage');
    }
    if (seq !== renderSeq) return;   // 取得している間に、別の月へ切り替えられた

    container.innerHTML = '';

    const firstDay = new Date(currentYear, currentMonth - 1, 1);
    const startDayOfWeek = firstDay.getDay();
    const totalDays = new Date(currentYear, currentMonth, 0).getDate();

    for (let i = 0; i < startDayOfWeek; i++) {
        const emptyCell = document.createElement('div');
        emptyCell.classList.add('grid-item');
        container.appendChild(emptyCell);
    }

    const selectedKey = selectedDate ? selectedDate.slice(0, 7) : null;
    const thisMonthKey = `${currentYear}-${pad(currentMonth)}`;

    for (let day = 1; day <= totalDays; day++) {
        const cell = document.createElement('div');
        cell.classList.add('grid-item', 'day-cell');
        cell.dataset.day = day;

        const numDiv = document.createElement('div');
        numDiv.classList.add('day-num');
        numDiv.textContent = day;
        cell.appendChild(numDiv);

        const status = monthData[day] || 'ng';   // データがない日は予約不可
        const statusDiv = document.createElement('div');
        statusDiv.classList.add('status-icon');

        if (status === 'ok') {
            statusDiv.textContent = '○';
            statusDiv.classList.add('status-ok', 'selectable');
            cell.classList.add('is-ok');
            cell.addEventListener('click', () => selectDay(day));
        } else {
            statusDiv.textContent = '×';
            statusDiv.classList.add('status-ng');
        }
        cell.appendChild(statusDiv);

        if (selectedKey === thisMonthKey && selectedDate === `${thisMonthKey}-${pad(day)}`) {
            cell.classList.add('selected');
        }
        container.appendChild(cell);
    }
}

function changeMonth(offset) {
    let targetYear = currentYear;
    let targetMonth = currentMonth + offset;

    if (targetMonth > 12) {
        targetMonth = 1;
        targetYear += 1;
    } else if (targetMonth < 1) {
        targetMonth = 12;
        targetYear -= 1;
    }

    const diffMonths = (targetYear - startYear) * 12 + (targetMonth - startMonth);

    // 表示できるのは、今月を含めて3か月(サーバー側の予約できる期間と同じ)
    if (diffMonths >= 0 && diffMonths < 3) {
        currentYear = targetYear;
        currentMonth = targetMonth;
        renderCalendar();
    }
}

// ---------- 日付を選ぶ → 時間枠 ----------
function selectDay(day) {
    selectedDate = `${currentYear}-${pad(currentMonth)}-${pad(day)}`;
    document.querySelectorAll('.day-cell.selected').forEach((c) => c.classList.remove('selected'));
    const cell = document.querySelector(`.day-cell[data-day="${day}"]`);
    if (cell) cell.classList.add('selected');
    return loadSlots();
}

function updateBookButton() {
    const btn = document.getElementById('bookBtn');
    if (!btn) return;
    if (selectedDate && selectedTime) {
        btn.disabled = false;
        btn.textContent = `${formatDate(selectedDate)} ${selectedTime} で予約する`;
    } else {
        btn.disabled = true;
        btn.textContent = '時間を選んでください';
    }
}

async function loadSlots() {
    const panel = document.getElementById('slotPanel');
    const title = document.getElementById('slotTitle');
    const list = document.getElementById('slotList');
    if (!panel || !selectedDate) return;

    const seq = ++slotSeq;
    const date = selectedDate;
    selectedTime = null;
    panel.hidden = false;
    title.textContent = formatDate(date);
    list.textContent = '読み込み中…';
    showMessage('bookingMessage', '', true);
    updateBookButton();

    try {
        const { res, data } = await fetchJson(`/api/reservations/slots?date=${date}`);
        if (seq !== slotSeq) return;
        if (!res.ok || !data.slots) {
            list.textContent = '';
            showMessage('bookingMessage', data.message || '時間枠を取得できませんでした。', false);
            return;
        }
        renderSlots(data.slots);
    } catch (err) {
        if (seq !== slotSeq) return;
        list.textContent = '';
        handleError(err, 'bookingMessage');
    }
}

function renderSlots(slots) {
    const list = document.getElementById('slotList');
    list.textContent = '';
    slots.forEach((slot) => {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'slot-btn';
        btn.dataset.time = slot.time;
        btn.disabled = !slot.available;
        btn.textContent = slot.available ? slot.time : `${slot.time} ×`;
        btn.addEventListener('click', () => selectSlot(slot.time));
        list.appendChild(btn);
    });
}

function selectSlot(time) {
    selectedTime = time;
    document.querySelectorAll('.slot-btn').forEach((b) => {
        b.classList.toggle('selected', b.dataset.time === time);
    });
    updateBookButton();
}

// ---------- 予約する ----------
async function book() {
    if (!selectedDate || !selectedTime) return;

    const btn = document.getElementById('bookBtn');
    const contentEl = document.getElementById('bookingContent');
    btn.disabled = true;   // 二重送信の防止
    showMessage('bookingMessage', '', true);

    const body = { date: selectedDate, time: selectedTime, content: contentEl.value };

    try {
        const { res, data } = await fetchJson('/api/reservations', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(body)
        });

        if (res.ok && data.success) {
            contentEl.value = '';
            await Promise.all([loadSlots(), renderCalendar()]);   // 埋まった枠と、○/× を最新にする
            showMessage('bookingMessage', data.message || '予約しました。', true);
        } else {
            const message = data.message || '予約に失敗しました。';
            if (res.status === 409) {
                await loadSlots();            // 先に取られた枠を、最新の状態に更新する
                renderCalendar();
            }
            showMessage('bookingMessage', message, false);
        }
    } catch (err) {
        handleError(err, 'bookingMessage');
    } finally {
        updateBookButton();
    }
}

document.addEventListener('DOMContentLoaded', () => {
    const prevBtn = document.getElementById('prevBtn');
    const nextBtn = document.getElementById('nextBtn');
    const bookBtn = document.getElementById('bookBtn');

    if (prevBtn) prevBtn.addEventListener('click', () => changeMonth(-1));
    if (nextBtn) nextBtn.addEventListener('click', () => changeMonth(1));
    if (bookBtn) bookBtn.addEventListener('click', book);

    renderCalendar();
});
