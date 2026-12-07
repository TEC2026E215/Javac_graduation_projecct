// 画面に表示する名前(コード値 → 日本語)。教員用の画面で共通して使う。
// コード値は、口コミ投稿フォーム(review_post.html)の option の value と同じ。
const LABELS = {
    phase: {
        group_discuss: 'グループディスカッション',
        first_interview: '1次面接',
        second_third_interview: '2次面接・3次面接',
        final_interview: '最終面接'
    },
    format: {
        online: 'オンライン',
        office: '対面'
    },
    industry: {
        automotive: '自動車・輸送機器',
        electronics: '電機・電子・半導体',
        chemical: '化学・素材・繊維',
        food: '食品・農林水産',
        machinery: '機械・プラント',
        it_software: 'IT・ソフトウェア・通信',
        web_game: 'Web・インターネット・ゲーム',
        media_ad: 'マスコミ・広告・出版',
        trading_company: '総合商社・専門商社',
        retail_department: '百貨店・スーパー・コンビニ',
        ec: '専門店・EC・アパレル',
        bank_securities: '銀行・証券',
        insurance: '保険（生保・損保）',
        real_estate: '不動産・建設・住宅',
        logistics: '運輸・物流・倉庫',
        energy: '電力・ガス・エネルギー',
        travel_hotel: '旅行・観光・ホテル・外食',
        medical_welfare: '医療・福祉・介護',
        education: '教育・学校・塾',
        consulting: '専門サービス・コンサルティング',
        government: '公務員・団体',
        other_industry: 'その他'
    },
    role: {
        STUDENT: '学生',
        TEACHER: '教員'
    }
};

// コード値に対応する名前を返す。対応がなければ、コード値をそのまま返す
function labelOf(group, code) {
    return (LABELS[group] && LABELS[group][code]) || code || '';
}
