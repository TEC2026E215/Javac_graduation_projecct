-- 02_seed_dev.sql : 開発用のダミー企業データ(本番では実行しない)
-- 置き場所: src/main/resources/db/02_seed_dev.sql
-- 企業名・URLは全て架空。口コミ一覧の絞り込み(業界・給与)の動作確認用
-- ユーザー(users)のデータはパスワードのハッシュが必要なため、ここには含めない

INSERT INTO companies (company_name, industry, company_location, starting_salary, corporate_url) VALUES
('サンプルソフト株式会社', 'it_software', '東京都', 230000, 'https://example.com/'),
('ダミーウェブ株式会社', 'web_game', '東京都', 250000, 'https://example.com/'),
('テスト製作所株式会社', 'machinery', '愛知県', 215000, 'https://example.com/'),
('モックフーズ株式会社', 'food', '大阪府', 210000, 'https://example.com/'),
('サンプル銀行株式会社', 'bank_securities', '東京都', 220000, 'https://example.com/');
