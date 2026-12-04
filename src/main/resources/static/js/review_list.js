const resultBarEl = document.getElementById("resultBar");
const reviewListEl = document.getElementById("reviewList");
const resultCountEl = document.getElementById("resultCount");
const detailModal = document.getElementById("detailModal");
const searchBtn = document.getElementById("searchBtn");
const resetBtn = document.getElementById("resetBtn");
const sortSelect = document.getElementById("sortSelect");

let allReviews = [];

const INDUSTRY_LABELS = {
    automotive: "自動車・輸送機器",
    electronics: "電機・電子・半導体",
    chemical: "化学・素材・繊維",
    food: "食品・農林水産",
    machinery: "機械・プラント",
    it_software: "IT・ソフトウェア・通信",
    web_game: "Web・インターネット・ゲーム",
    media_ad: "マスコミ・広告・出版",
    trading_company: "総合商社・専門商社",
    retail_department: "百貨店・スーパー・コンビニ",
    ec: "専門店・EC・アパレル",
    bank_securities: "銀行・証券",
    insurance: "保険（生保・損保）",
    real_estate: "不動産・建設・住宅",
    logistics: "運輸・物流・倉庫",
    energy: "電力・ガス・エネルギー",
    travel_hotel: "旅行・観光・ホテル・外食",
    medical_welfare: "医療・福祉・介護",
    education: "教育・学校・塾",
    consulting: "専門サービス・コンサルティング",
    government: "公務員・団体",
    other_industry: "その他"
};

const INDUSTRY_GROUPS = {
    automotive: "メーカー",
    electronics: "メーカー",
    chemical: "メーカー",
    food: "メーカー",
    machinery: "メーカー",
    it_software: "IT・通信",
    web_game: "IT・通信",
    media_ad: "マスコミ・広告",
    trading_company: "商社",
    retail_department: "商社",
    ec: "商社",
    bank_securities: "金融",
    insurance: "金融",
    real_estate: "金融",
    logistics: "サービス・インフラ",
    energy: "サービス・インフラ",
    travel_hotel: "サービス・インフラ",
    medical_welfare: "サービス・インフラ",
    education: "サービス・インフラ",
    consulting: "サービス・インフラ",
    government: "その他",
    other_industry: "その他"
};

const PHASE_LABELS = {
    group_discuss: "グループディスカッション",
    first_interview: "1次面接",
    second_third_interview: "2次面接・3次面接",
    final_interview: "最終面接"
};

const FORMAT_LABELS = {
    online: "オンライン",
    office: "対面"
};

function normalizeText(value) {
    return String(value ?? "")
        .normalize("NFKC")
        .toLowerCase()
        .trim();
}

function escapeHtml(str) {
    return String(str ?? "")
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
}

async function fetchReviews() {
    try {
        const response = await fetch("/api/reviews");
        if (!response.ok) {
            throw new Error("取得失敗: " + response.status);
        }
        const rawList = await response.json();

        allReviews = rawList.map(item => ({
            id: item.id,
            company: item.company ?? "",
            industry: INDUSTRY_LABELS[item.industry] || item.industry || "未設定",
            industryGroup: INDUSTRY_GROUPS[item.industry] || item.industry || "",
            location: item.location || "未設定",
            salary: Number(item.salary) || 0,
            phase: PHASE_LABELS[item.phase] || item.phase || "未設定",
            format: FORMAT_LABELS[item.format] || item.format || "未設定",
            date: item.date ?? "",
            atmosphere: item.atmosphere ?? "",
            questions: item.questions ?? "",
            advice: item.advice ?? ""
        }));

        searchReviews();
    } catch (error) {
        console.error("体験談の読み込みエラー:", error);
        resultBarEl.classList.remove("hidden");
        reviewListEl.classList.remove("hidden");
        reviewListEl.innerHTML = '<div class="empty-message">データの読み込みに失敗しました。ログイン状態を確認してください。</div>';
    }
}

function searchReviews() {
    const keywords = normalizeText(document.getElementById("searchKeyword").value)
        .split(/\s+/)
        .filter(Boolean);
    const industry = document.getElementById("searchIndustry").value;
    const location = normalizeText(document.getElementById("searchLocation").value);
    const minSalary = Number(document.getElementById("searchSalary").value) || 0;
    const phase = document.getElementById("searchPhase").value;
    const format = document.getElementById("searchFormat").value;
    const sortType = sortSelect.value;

    const filtered = allReviews.filter(item => {
        const searchableText = normalizeText([
            item.company,
            item.industry,
            item.location,
            item.phase,
            item.format,
            item.atmosphere,
            item.questions,
            item.advice
        ].join(" "));

        const matchKeywords = keywords.every(kw => searchableText.includes(kw));
        const matchIndustry = !industry || item.industryGroup === industry || item.industry === industry;
        const matchLocation = !location || normalizeText(item.location).includes(location);
        const matchSalary = item.salary >= minSalary;
        const matchPhase = !phase || item.phase === phase;
        const matchFormat = !format || item.format === format;

        return matchKeywords && matchIndustry && matchLocation && matchSalary && matchPhase && matchFormat;
    });

    if (sortType === "salaryDesc") {
        filtered.sort((a, b) => b.salary - a.salary);
    } else {
        filtered.sort((a, b) => new Date(b.date) - new Date(a.date));
    }

    renderReviews(filtered);
}

function renderReviews(data) {
    resultBarEl.classList.remove("hidden");
    reviewListEl.classList.remove("hidden");
    resultCountEl.textContent = data.length;
    reviewListEl.innerHTML = "";

    if (data.length === 0) {
        reviewListEl.innerHTML = '<div class="empty-message">条件に一致する体験談が見つかりませんでした。検索条件を変更してお試しください。</div>';
        return;
    }

    data.forEach(item => {
        const card = document.createElement("article");
        card.className = "review-card";
        card.innerHTML = `
            <div class="card-top">
                <div>
                    <span class="badge badge-industry">${escapeHtml(item.industry)}</span>
                    <span class="badge badge-phase">${escapeHtml(item.phase)}</span>
                    <span class="badge badge-format">${escapeHtml(item.format)}</span>
                </div>
                <span class="post-date">${escapeHtml(item.date)} 投稿</span>
            </div>
            <h3 class="company-name">${escapeHtml(item.company)}</h3>
            <div class="company-sub">
                <span><i class="fas fa-map-marker-alt"></i> ${escapeHtml(item.location)}</span>
                <span><i class="fas fa-yen-sign"></i> 初任給：${item.salary.toLocaleString()}円</span>
            </div>
            <div class="card-preview">
                <p><strong>【質問内容】</strong>${escapeHtml(item.questions.replace(/\n/g, " / "))}</p>
                <p><strong>【アドバイス】</strong>${escapeHtml(item.advice)}</p>
            </div>
            <div class="card-footer">
                <span class="detail-link">詳細を見る <i class="fas fa-chevron-right"></i></span>
            </div>
        `;
        card.addEventListener("click", () => openModal(item));
        reviewListEl.appendChild(card);
    });
}

function openModal(item) {
    document.getElementById("modalCompany").textContent = item.company;
    document.getElementById("modalMeta").innerHTML = `
        <span><strong>業界：</strong>${escapeHtml(item.industry)}</span>
        <span><strong>所在地：</strong>${escapeHtml(item.location)}</span>
        <span><strong>初任給：</strong>${item.salary.toLocaleString()}円</span>
        <span><strong>選考フェーズ：</strong>${escapeHtml(item.phase)}</span>
        <span><strong>形式：</strong>${escapeHtml(item.format)}</span>
    `;
    document.getElementById("modalAtmosphere").textContent = item.atmosphere;
    document.getElementById("modalQuestions").textContent = item.questions;
    document.getElementById("modalAdvice").textContent = item.advice;
    detailModal.classList.add("active");
}

searchBtn.addEventListener("click", searchReviews);
sortSelect.addEventListener("change", searchReviews);

["searchKeyword", "searchLocation"].forEach(id => {
    document.getElementById(id).addEventListener("keydown", (e) => {
        if (e.key === "Enter") {
            e.preventDefault();
            searchReviews();
        }
    });
});

resetBtn.addEventListener("click", () => {
    document.getElementById("searchKeyword").value = "";
    document.getElementById("searchIndustry").value = "";
    document.getElementById("searchLocation").value = "";
    document.getElementById("searchSalary").value = "0";
    document.getElementById("searchPhase").value = "";
    document.getElementById("searchFormat").value = "";
    sortSelect.value = "newest";
    searchReviews();
});

document.getElementById("closeModalBtn").addEventListener("click", () => {
    detailModal.classList.remove("active");
});
detailModal.addEventListener("click", (e) => {
    if (e.target === detailModal) {
        detailModal.classList.remove("active");
    }
});

const scrollTopBtn = document.getElementById("scrollTopBtn");

window.addEventListener("scroll", () => {
    const scrollY = window.scrollY || document.documentElement.scrollTop || document.body.scrollTop;
    if (scrollY > 200) {
        scrollTopBtn.classList.add("show");
    } else {
        scrollTopBtn.classList.remove("show");
    }
});

scrollTopBtn.addEventListener("click", () => {
    window.scrollTo({
        top: 0,
        behavior: "smooth"
    });
});

document.addEventListener("DOMContentLoaded", fetchReviews);
