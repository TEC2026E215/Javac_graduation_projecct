-- migration_001.sql
-- 対象: gakusyu_db(2026/11/30 時点の現状: careercenter / company / reviews / users)
-- 置き場所: src/main/resources/db/migration_001.sql
-- 注意: 1回だけ実行する。最初のエラーで止める。コメントは行頭の「--」のみ使用すること(Javaの実行用メソッドが行単位で読み飛ばすため)
--
-- ===== Part A: スキーマ変更(データは消えない) =====

-- A-1 company: 業界の列を追加(口コミ投稿フォームの「業界」/一覧の絞り込み用)。企業名の重複を防止
ALTER TABLE company ADD COLUMN industry VARCHAR(50) NULL AFTER company_name;
ALTER TABLE company ADD CONSTRAINT uq_company_name UNIQUE (company_name);

-- A-2 reviews: 外部キーを追加。ユーザー削除後も口コミは残す(user_id は NULL 許可 + SET NULL)
ALTER TABLE reviews MODIFY user_id INT NULL;
ALTER TABLE reviews ADD CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE SET NULL;
ALTER TABLE reviews ADD CONSTRAINT fk_reviews_company FOREIGN KEY (company_id) REFERENCES company (company_id);

-- A-3 careercenter: 同じ日時の二重予約をDB側で防止。予約者は必須
ALTER TABLE careercenter MODIFY user_id INT NOT NULL;
ALTER TABLE careercenter ADD CONSTRAINT uq_reservation_date UNIQUE (reservation_date);

-- A-4 users: ロール値を STUDENT / TEACHER に統一
UPDATE users SET user_role = 'STUDENT' WHERE user_role IN ('student', 'USER');
ALTER TABLE users ADD CONSTRAINT chk_users_role CHECK (user_role IN ('STUDENT', 'TEACHER'));

-- ===== Part B: 旧データの整理(データを消す。コメントを外す前に必ず確認) =====
-- 確認1: SELECT * FROM careercenter;  → user_id が削除対象の users を指していないこと
-- 確認2: 削除してよいデータか、チームで合意すること
--
-- B-1 login_id が空の旧テストデータ(ログインできない行)を削除
-- DELETE FROM users WHERE login_id IS NULL;
-- B-2 login_id を必須化(B-1 の後)
-- ALTER TABLE users MODIFY login_id VARCHAR(50) NOT NULL;
-- B-3 パスワードが公開されている testuser を、本番運用の前に削除
-- DELETE FROM users WHERE login_id = 'testuser';
-- B-4 教員アカウントの作成(BCryptハッシュはローカルで生成し、ハッシュもパスワードもコミットしない)
-- INSERT INTO users (login_id, user_password, user_name, user_role) VALUES ('(教員ID)', '(BCryptハッシュ)', '(氏名)', 'TEACHER');