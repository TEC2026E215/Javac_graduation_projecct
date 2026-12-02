-- 01_schema.sql : 学就 テーブル定義(users / companies / reviews / reservations)
-- 置き場所: src/main/resources/db/01_schema.sql
-- 注意: コメントは行頭の「--」のみ使用すること(Javaの実行用メソッドが行単位で読み飛ばすため)
--
-- 関係:  users 1 ─── * reviews * ─── 1 companies
--        users 1 ─── * reservations

-- ユーザー(学生・教員)。列名は既存のJavaコード(SignupController / CustomUserDetailsService)と同じ
-- graduation_year は学生の卒業予定年(教員は NULL)。卒業後の学生を削除する機能で使う
CREATE TABLE users (
  user_id         INT          NOT NULL AUTO_INCREMENT,
  login_id        VARCHAR(50)  NOT NULL,
  user_password   VARCHAR(255) NOT NULL,
  user_name       VARCHAR(100) NOT NULL,
  user_role       VARCHAR(20)  NOT NULL DEFAULT 'STUDENT',
  graduation_year SMALLINT     NULL,
  created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id),
  CONSTRAINT uq_users_login_id UNIQUE (login_id),
  CONSTRAINT chk_users_role CHECK (user_role IN ('STUDENT', 'TEACHER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 企業(口コミの対象)。industry は口コミ投稿フォームの業界コード(it_software など)。starting_salary は月額(円)
CREATE TABLE companies (
  company_id       INT          NOT NULL AUTO_INCREMENT,
  company_name     VARCHAR(100) NOT NULL,
  industry         VARCHAR(30)  NULL,
  company_location VARCHAR(255) NULL,
  starting_salary  INT          NULL,
  corporate_url    VARCHAR(255) NULL,
  created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (company_id),
  CONSTRAINT uq_companies_name UNIQUE (company_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 面接口コミ。ユーザーが削除されても口コミは残す(user_id は NULL になる)
-- selection_phase / interview_format は投稿フォームの選択肢の値と同じ
CREATE TABLE reviews (
  review_id           INT         NOT NULL AUTO_INCREMENT,
  user_id             INT         NULL,
  company_id          INT         NOT NULL,
  selection_phase     VARCHAR(30) NOT NULL,
  interview_format    VARCHAR(20) NOT NULL,
  atmosphere_duration TEXT        NULL,
  interview_questions TEXT        NULL,
  advice_for_juniors  TEXT        NULL,
  created_at          TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (review_id),
  CONSTRAINT fk_reviews_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE SET NULL,
  CONSTRAINT fk_reviews_company FOREIGN KEY (company_id) REFERENCES companies (company_id),
  CONSTRAINT chk_reviews_phase CHECK (selection_phase IN ('group_discuss', 'first_interview', 'second_third_interview', 'final_interview')),
  CONSTRAINT chk_reviews_format CHECK (interview_format IN ('online', 'office')),
  INDEX idx_reviews_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- キャリアセンター予約。同じ日時に有効な予約(BOOKED)は1件だけ
-- active_start_at は BOOKED のときだけ start_at が入る列。CANCELED は NULL になるので、キャンセルした枠はもう一度予約できる(NULLはUNIQUEの重複扱いにならない)
-- ユーザーが削除されたらその人の予約も一緒に削除する
CREATE TABLE reservations (
  reservation_id  INT         NOT NULL AUTO_INCREMENT,
  user_id         INT         NOT NULL,
  start_at        DATETIME    NOT NULL,
  content         TEXT        NULL,
  status          VARCHAR(20) NOT NULL DEFAULT 'BOOKED',
  created_at      TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
  active_start_at DATETIME GENERATED ALWAYS AS (IF(status = 'BOOKED', start_at, NULL)) STORED,
  PRIMARY KEY (reservation_id),
  CONSTRAINT fk_reservations_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
  CONSTRAINT chk_reservations_status CHECK (status IN ('BOOKED', 'CANCELED')),
  CONSTRAINT uq_reservations_active_slot UNIQUE (active_start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
