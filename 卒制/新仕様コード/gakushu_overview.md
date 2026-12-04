# 学就(がくしゅう)構成と仕組み

> 最終更新: 2026-12-03 / 対象: GitHub `Javac_graduation_projecct` の **`feature-backend` ブランチ**
> ⚠️ 最新のDB定義・Javaは `feature-backend` にあり、**`main` にはまだ入っていない**(`main` は 11/20 時点のまま)。
> ⚠️ このドキュメントやgist、リポジトリには **ID・パスワード・EC2のIP・RDSの接続先・鍵ファイル** を書かない。

## 目次

1. [サービス概要と実装状況](#1-サービス概要と実装状況)
2. [システム構成](#2-システム構成)
3. [リポジトリ構成とブランチ](#3-リポジトリ構成とブランチ)
4. [認証の仕組み](#4-認証の仕組み)
5. [データベース](#5-データベース)
6. [API一覧](#6-api一覧)
7. [画面(フロント)構成](#7-画面フロント構成)
8. [開発・デプロイ手順](#8-開発デプロイ手順)
9. [今回の仕様変更まとめ(旧→新)](#9-今回の仕様変更まとめ旧新)
10. [Gistコメントの案と現行DBの対応](#10-gistコメントの案と現行dbの対応)
11. [未実装・要合意](#11-未実装要合意)

---

## 1. サービス概要と実装状況

就活に役立つ **面接口コミの投稿・閲覧** と **キャリアセンター予約** を、学内の学生・教員だけが使えるサービス。
利用者は `STUDENT`(学生)と `TEACHER`(教員)の2種類。

| # | 機能 | 優先度 | 状況 | 補足 |
|---|---|---|---|---|
| 1 | ログイン | ◎ | ✅ 実装済み | Spring Security |
| 2 | キャリアセンター予約 | ◎ | 🟡 画面のみ | カレンダーは仮データ。API案はGistコメントにあり |
| 3 | 予約確認 | ◎ | ⬜ 未着手 | ホーム画面はサンプル表示 |
| 4 | 口コミ投稿 | ◎ | 🟡 画面のみ | フォームはあるが送信処理なし |
| 5 | 口コミ閲覧 | ◎ | 🟡 画面のみ | 一覧はサンプルデータ。API案はGistコメントにあり |
| 6 | 口コミ削除(教員) | ○ | ⬜ 未着手 | 画面のみ |
| 7 | 学生・教員の登録(教員) | ○ | 🟡 暫定 | `/api/signup` が暫定版。教員専用に置き換える予定 |
| 8 | 学生・教員の削除(教員) | ○ | ⬜ 未着手 | 画面のみ |

凡例: ✅ 実装済み / 🟡 一部(画面のみ・案あり) / ⬜ 未着手

---

## 2. システム構成

```mermaid
flowchart LR
    B["ブラウザ<br/>(学生・教員)"] -->|HTTP| SB

    subgraph EC2["AWS EC2"]
        direction TB
        SB["Spring Boot (Java 17)"]
        SB --> ST["静的ファイル配信<br/>static/html, css, js, img"]
        SB --> SEC["Spring Security<br/>ログイン・認可"]
        SB --> API["Controller (REST API)<br/>/api/..."]
        API --> CDB["JdbcTemplate<br/>(DataSource / 接続プール)"]
        SEC --> UDS["CustomUserDetailsService"]
        UDS --> CDB
    end

    CDB -->|SQL| RDS[("AWS RDS (MySQL)<br/>DB名: gakusyu_db")]
```

| 層 | 技術 | 役割 |
|---|---|---|
| フロント | HTML / CSS / JavaScript(`static/` 配下) | 画面表示。Spring Boot がそのまま配信する |
| サーバ | Spring Boot(Java 17)、Spring Security | 認証、REST API、静的ファイル配信 |
| DB接続 | Spring JDBC(`JdbcTemplate`)+ 接続プール(HikariCP)、MySQL Connector/J | 接続情報は `application.properties` と環境変数で設定。APIやログイン処理は `JdbcTemplate` でSQLを実行 |
| DB | AWS RDS(MySQL) | 本番DB。DB名は `gakusyu_db`(仕様書の `gakushu_db` と綴りが違うので注意) |
| 実行環境 | AWS EC2 | `./mvnw spring-boot:run` でアプリを起動 |

---

## 3. リポジトリ構成とブランチ

```
Javac_graduation_projecct/
├─ pom.xml
├─ src/main/java/com/example/demo/
│   ├─ DemoApplication.java          起動クラス(main)
│   ├─ SecurityConfig.java           認可ルール・ログイン/ログアウト設定・BCrypt
│   ├─ CustomUserDetailsService.java ログイン時にDBからユーザーを取得
│   └─ SignupController.java         /api/signup(暫定の会員登録)
├─ src/main/resources/
│   ├─ application.properties        DB接続設定(接続情報は環境変数から読む)
│   ├─ application-local.properties.example  ローカル用の設定の見本(実物は各自作成・Git管理外)
│   ├─ db/                           ★DB作成SQL(feature-backend)
│   │   ├─ 00_drop_all.sql           全テーブル削除(データも消える)
│   │   ├─ 01_schema.sql             テーブル作成
│   │   ├─ 02_seed_dev.sql           開発用のダミー企業
│   │   └─ migration_001*.sql        旧DB用の移行SQL(今は使わない)
│   └─ static/                       画面 → URL は /html/xxx.html など
│       ├─ html/  login, main, cs_booking, review_post, review_list,
│       │         reg_del, teachar_main, teachar_review_list
│       ├─ css/
│       ├─ js/    login, main, cs_booking, review_list
│       └─ img/
└─ 卒制/書類/                        仕様書・調査書・計画書(docx)など
```

- ブランチ運用: `feature-xxx` で作業 → Pull Request → `main` にマージ
- 現在: DB刷新と新仕様対応は `feature-backend` で作業中(12/03 時点で `main` 未マージ)

---

## 4. 認証の仕組み

ログイン処理は **Spring Security の `formLogin` が自動で行う**。`/api/login` を処理するコントローラーは自作しない(旧 `LoginController` は削除済み)。

```mermaid
sequenceDiagram
    actor U as ブラウザ
    participant S as Spring Security
    participant C as CustomUserDetailsService
    participant D as RDS users

    U->>S: GET /html/main.html (未ログイン)
    S-->>U: /html/login.html へリダイレクト
    U->>S: POST /api/login (loginId, password)
    S->>C: loadUserByUsername(loginId)
    C->>D: SELECT login_id, user_password, user_role WHERE login_id = ?
    D-->>C: ユーザー情報 (パスワードはハッシュ)
    C-->>S: UserDetails (ROLE_STUDENT か ROLE_TEACHER)
    S->>S: BCryptでパスワードを照合
    alt 一致
        S-->>U: セッション発行 → /html/main.html へ
    else 不一致
        S-->>U: /html/login.html?error へ
    end
```

| 項目 | 内容 |
|---|---|
| ログインフォーム | `login.html`。入力欄の `name` は **`loginId`** と **`password`** |
| ログイン処理URL | `POST /api/login`(Spring Securityが処理) |
| 成功時 / 失敗時 | `/html/main.html` / `/html/login.html?error`(`login.js` がエラーを表示) |
| ログアウト | `/api/logout` → `/html/login.html` |
| ログイン状態の保持 | セッション(Cookie: `JSESSIONID`) |
| パスワード | DBには **BCryptのハッシュのみ**を保存(平文は保存しない) |
| ロール | `users.user_role` の値(`STUDENT` / `TEACHER`)をそのまま権限にする(`roles(dbRole)`) |

**ログイン不要のURL**(それ以外はすべてログイン必須): `/`, `/html/login.html`, `/api/signup`(暫定), `/css/**`, `/js/**`, `/img/**`

**教員アカウント**: 初期の教員アカウントは作成済み(ID・パスワードはチーム内で別途共有)。BCryptハッシュは `new BCryptPasswordEncoder().encode("パスワード")` で作り、`users` に `TEACHER` として INSERT する。ハッシュもパスワードもコミットしない。

---

## 5. データベース

### 5-1. ER図

```mermaid
erDiagram
    users ||--o{ reviews : "投稿"
    companies ||--o{ reviews : "対象企業"
    users ||--o{ reservations : "予約"

    users {
        int user_id PK
        varchar login_id UK
        varchar user_password
        varchar user_name
        varchar user_role
        smallint graduation_year
        timestamp created_at
    }
    companies {
        int company_id PK
        varchar company_name UK
        varchar industry
        varchar company_location
        int starting_salary
        varchar corporate_url
        timestamp created_at
    }
    reviews {
        int review_id PK
        int user_id FK
        int company_id FK
        varchar selection_phase
        varchar interview_format
        text atmosphere_duration
        text interview_questions
        text advice_for_juniors
        timestamp created_at
    }
    reservations {
        int reservation_id PK
        int user_id FK
        datetime start_at
        text content
        varchar status
        datetime active_start_at UK
        timestamp created_at
    }
```

### 5-2. テーブルの説明

**users(ユーザー)**

| 列 | 説明 |
|---|---|
| `user_id` | 内部ID(自動採番)。他のテーブルから参照する用 |
| `login_id` | **ログイン用のID**(重複不可)。学籍番号など |
| `user_password` | BCryptのハッシュ |
| `user_name` | 氏名 |
| `user_role` | `STUDENT` か `TEACHER` のみ |
| `graduation_year` | 学生の卒業予定年(教員は空)。卒業後の学生の削除に使う |

**companies(企業)**

| 列 | 説明 |
|---|---|
| `company_name` | 企業名(重複不可) |
| `industry` | 業界コード(下の「コード値」を参照) |
| `company_location` | 所在地 |
| `starting_salary` | 初任給(**月額・円**) |
| `corporate_url` | 企業サイトのURL |

**reviews(面接口コミ)**

| 列 | 説明 |
|---|---|
| `user_id` | 投稿者。**ユーザーが削除されても口コミは残り、NULLになる** |
| `company_id` | 存在する企業のみ指定できる(外部キー) |
| `selection_phase` / `interview_format` | 決められた値のみ(下の「コード値」を参照) |
| `atmosphere_duration` | 面接の雰囲気・所要時間 |
| `interview_questions` | 面接の質問内容 |
| `advice_for_juniors` | 後輩へのアドバイス |

**reservations(キャリアセンター予約)**

| 列 | 説明 |
|---|---|
| `user_id` | 予約した人。ユーザーが削除されると、その人の予約も一緒に削除される |
| `start_at` | 予約の開始日時 |
| `content` | 相談内容 |
| `status` | `BOOKED`(予約中)か `CANCELED`(キャンセル) |
| `active_start_at` | 自動で計算される列。`BOOKED` のときだけ `start_at` が入る(`CANCELED` は空) |

### 5-3. 予約の仕組み(1枠に1人)

「**同じ日時に有効な予約は1件だけ**」を、アプリではなく **DBのUNIQUE制約(`active_start_at`)** で保証している。
同時に2人が同じ枠を押しても、片方はDBに拒否されるので二重予約にならない。

```mermaid
flowchart TD
    A["○の枠をクリック"] --> B["予約API (日時, 相談内容)"]
    B --> C["INSERT INTO reservations (status = BOOKED)"]
    C -->|"成功"| D["予約完了"]
    C -->|"UNIQUE違反"| E["この枠は埋まりました、と返す"]
    F["キャンセル"] --> G["status を CANCELED に更新"]
    G --> H["active_start_at が空になり、枠が再び空く"]
```

- キャンセルした枠は、別の人がもう一度予約できる
- 「件数を数えてから登録する」方式は、同時に押されると上限を超える。UNIQUE違反の例外をキャッチする方式にすること

```java
try {
    // INSERT INTO reservations ...
} catch (java.sql.SQLIntegrityConstraintViolationException e) {
    // 同じ枠が先に予約済み(UNIQUE違反) → 「この枠は埋まりました」を返す
}
```

### 5-4. コード値(画面の選択肢 = DBに入る値)

**選考フェーズ `selection_phase`**

| 値 | 表示 |
|---|---|
| `group_discuss` | グループディスカッション |
| `first_interview` | 1次面接 |
| `second_third_interview` | 2次面接・3次面接 |
| `final_interview` | 最終面接 |

**形式 `interview_format`**

| 値 | 表示 |
|---|---|
| `online` | オンライン |
| `office` | 対面 |

**業界 `industry`**(`review_post.html` の選択肢と同じ)

| グループ | 値 : 表示 |
|---|---|
| メーカー | `automotive`:自動車・輸送機器 / `electronics`:電機・電子・半導体 / `chemical`:化学・素材・繊維 / `food`:食品・農林水産 / `machinery`:機械・プラント |
| IT・通信・マスコミ | `it_software`:IT・ソフトウェア・通信 / `web_game`:Web・インターネット・ゲーム / `media_ad`:マスコミ・広告・出版 |
| 商社・流通・小売 | `trading_company`:総合商社・専門商社 / `retail_department`:百貨店・スーパー・コンビニ / `ec`:専門店・EC・アパレル |
| 金融・不動産 | `bank_securities`:銀行・証券 / `insurance`:保険 / `real_estate`:不動産・建設・住宅 |
| サービス・インフラ | `logistics`:運輸・物流・倉庫 / `energy`:電力・ガス・エネルギー / `travel_hotel`:旅行・観光・ホテル・外食 / `medical_welfare`:医療・福祉・介護 / `education`:教育・学校・塾 / `consulting`:専門サービス・コンサルティング |
| その他 | `government`:公務員・団体 / `other_industry`:その他 |

`selection_phase` と `interview_format` はDBの制約で、上の値以外は登録できない。`industry` は制約なし(アプリ側で上の値だけを受け付ける)。

### 5-5. DBを作り直す・変更する手順

`src/main/resources/db/` のSQLを、**この順番で**DBeaver(またはMySQL Workbench)から実行する。

| 順 | ファイル | 内容 |
|---|---|---|
| 1 | `00_drop_all.sql` | 全テーブル削除。**データも全部消えるので、テストデータだけの間だけ使う** |
| 2 | `01_schema.sql` | 4テーブルを作成 |
| 3 | `02_seed_dev.sql` | ダミー企業5件(開発用。本番では実行しない) |

- ユーザー(`users`)は、パスワードのハッシュが必要なので `02` には含めていない(4章の教員アカウント参照)
- 今後の変更は、SQLファイルをリポジトリに追加して、全員が同じ手順で反映する(各自がバラバラにテーブルを変更しない)
- DBの確認・変更はDBeaverなどのツールで行う(アプリのコードにDB操作用の一時的なコードを入れない)

---

## 6. API一覧

| メソッド | URL | 用途 | 状態 |
|---|---|---|---|
| POST | `/api/login` | ログイン(Spring Securityが処理) | ✅ |
| ─ | `/api/logout` | ログアウト | ✅ |
| POST | `/api/signup` | 会員登録(`username`, `password`, `name`)。`STUDENT` で登録 | 🟡 暫定(教員専用に置換予定) |
| GET | `/api/reviews` | 口コミ一覧(企業情報つき) | 📝 案あり(Gistコメント・未マージ) |
| GET | `/api/bookings/counts?year=&month=` | 月ごとの予約件数 | 📝 案あり(要修正・10章参照) |
| POST | `/api/bookings` | 予約の登録 | 📝 案あり(要修正・10章参照) |
| ─ | 口コミ投稿 / 削除、予約確認・キャンセル、学生・教員の登録・削除 | ─ | ⬜ 未設計 |

- 通信形式は JSON。画面側は `fetch('/api/...')` で呼ぶ
- DBアクセスは `JdbcTemplate` をコンストラクタで受け取って使う(`jdbc.query(...)` で取得、`jdbc.update(...)` で登録・更新・削除)。SQLの値は文字列連結せず `?` に渡す
- `ConnectDB` は削除した。新しく書くコードは `JdbcTemplate` を使う(10章に書き換え例)

---

## 7. 画面(フロント)構成

`src/main/resources/static/` 配下のファイルは、`/html/xxx.html`、`/css/xxx.css` のように、そのままURLになる(HTMLからは `../css/…`、`../js/…` で参照)。

| 画面 | ファイル | 対象 | JS | 状態 |
|---|---|---|---|---|
| ログイン | `login.html` | 全員 | `login.js` | ✅ 動作(エラー表示) |
| ホーム | `main.html` | 学生 | `main.js` | 🟡 予約確認はサンプル |
| キャリアセンター予約 | `cs_booking.html` | 学生 | `cs_booking.js` | 🟡 カレンダーは仮データ |
| 口コミ投稿 | `review_post.html` | 学生 | なし | 🟡 送信未実装 |
| 口コミ一覧 | `review_list.html` | 学生 | `review_list.js` | 🟡 サンプルデータ |
| 教員ホーム | `teachar_main.html` | 教員 | なし | 🟡 画面のみ |
| 口コミ一覧(教員用) | `teachar_review_list.html` | 教員 | なし | 🟡 画面のみ |
| 学生・教員の登録/削除 | `reg_del.html` | 教員 | なし | 🟡 画面のみ |

```mermaid
flowchart LR
    L["login.html"] -->|"ログイン成功"| M["main.html<br/>(現状は学生・教員とも)"]
    M --> CS["cs_booking.html"]
    M --> RP["review_post.html"]
    M --> RL["review_list.html"]
    TM["teachar_main.html"] --> TRL["teachar_review_list.html"]
    TM --> RD["reg_del.html"]
```

- ファイル名の `teachar` は `teacher` の綴り間違い。リンクが増える前に直したい(11章)
- ログイン後は、学生・教員の区別なく `main.html` に遷移する(教員を `teachar_main.html` に振り分ける処理は未実装)

---

## 8. 開発・デプロイ手順

**ローカルで実行**(Java 17 と、DBに接続できる環境が必要)

1. `application-local.properties.example` をコピーして `src/main/resources/application-local.properties` を作り、接続情報を入れる(Git管理外。コミットしない)
2. 次のコマンドで起動する

```
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```
起動後に `http://localhost:8080/html/login.html` を開く(`application.properties` にポート指定がないので既定の8080)。

※ `application.properties` は `DB_HOST` `DB_NAME` `DB_USER` `DB_PASSWORD` の環境変数を読む。環境変数を設定すれば、上の手順1は不要。

**EC2への反映・再起動**

1. SSHでEC2に接続する(IPと鍵ファイルはチーム内で別途共有。**公開の場所には書かない**)
2. `cd Javac_graduation_projecct`
3. (最新のコードを反映するとき)`git pull`
4. 起動中のアプリを止める: `ps aux | grep java` でPIDを調べて `kill <PID>`
5. DB接続の環境変数を読み込む: `source ~/gakushu.env`
6. 起動: `nohup ./mvnw spring-boot:run > app.log 2>&1 &`
7. ログ確認: `tail -f app.log`

`~/gakushu.env` は、EC2上に1回だけ作るファイル(`chmod 600` にして、他の人が読めないようにする)。中身は次の4行で、値はチーム内で別途共有する。

```
export DB_HOST=(RDSのエンドポイント)
export DB_NAME=(DB名)
export DB_USER=(DBユーザー名)
export DB_PASSWORD=(DBパスワード)
```

**Git**

- `main` に直接pushせず、`feature-xxx` → Pull Request → `main` で進める
- `*.class`、`application-local.properties`、`.env` は `.gitignore` に入れてある。ID・パスワード・接続先を含むファイルはコミットしない

---

## 9. 今回の仕様変更まとめ(旧→新)

DBを作り直したので、**各自のコードで古い名前を使っている箇所を直す**こと。

| 項目 | 旧 | 新 |
|---|---|---|
| 企業テーブル | `company` | **`companies`** |
| 予約テーブル | `careercenter` | **`reservations`** |
| 予約の日時 | `reservation_date` | **`start_at`**(DATETIME) |
| 予約の状態 | `reservation_status`(自由入力) | **`status`**(`BOOKED` / `CANCELED`) |
| 予約の考え方 | 日単位の○×(1日の上限件数) | **時間枠ごとに1人**(同じ日時は1件だけ) |
| ログインID | `user_id`(数値) | **`login_id`**(ログイン用の文字列。`user_id` は内部ID) |
| ロール | `student` / `USER` が混在 | **`STUDENT` / `TEACHER`**(これ以外は登録不可) |
| users の追加列 | ─ | `graduation_year`, `created_at` |
| 企業の追加列 | ─ | `industry`(業界コード), `created_at` |
| 口コミの制約 | なし | 企業は存在するものだけ。フェーズ・形式は決まった値のみ。投稿者削除後も口コミは残る |
| ログインフォーム | ─ | 入力欄の名前は `loginId` / `password` |

---

## 10. Gistコメントの案と現行DBの対応

Gistのコメント(TEC2026E210さん、11/20)にあった案を、現行DBに合わせるための変更点。

### ReviewController(`GET /api/reviews`)

| 案 | 現行 |
|---|---|
| `c.location` | **`c.company_location`** |
| `companies.industry` は `NOT NULL` | 現行は **NULL可**(企業を先に登録して後から業界を入れられる) |
| `companies` テーブルの `CREATE` 文 | 現行の `01_schema.sql` が正。案のCREATE文は使わない |
| `reviews.user_id` は `NOT NULL` | 現行は **NULL可**(投稿者削除後も口コミを残すため) |

`INNER JOIN companies ... ORDER BY r.created_at DESC` の形はそのまま使える。

**`ConnectDB` を使っているコードは `JdbcTemplate` に書き換える**(`ConnectDB` は削除したため、そのままではコンパイルが通らない)。

```java
@RestController
public class ReviewController {

    private final JdbcTemplate jdbc;

    public ReviewController(JdbcTemplate jdbc) {   // Springが自動で渡してくれる
        this.jdbc = jdbc;
    }

    @GetMapping("/api/reviews")
    public List<Review> getReviews() {
        String sql = "SELECT r.review_id, ... FROM reviews r INNER JOIN companies c ON ... ORDER BY r.created_at DESC";
        // 1行ずつ Review に詰め替える(try-with-resources や close は不要)
        return jdbc.query(sql, (rs, rowNum) -> {
            Review review = new Review();
            review.setId(rs.getInt("review_id"));
            review.setCompanyName(rs.getString("company_name"));
            // …(他の項目も同じ)
            return review;
        });
    }
}
```

条件を渡すときは `jdbc.query(sql, rowMapper, 値1, 値2)` の形で、`?` に順番に入る。DBの例外は `DataAccessException`(実行時例外)なので、必要なところだけ `catch` する。

### BookingController / cs_booking.js(`bookings` → `reservations`)

| 案 | 現行 |
|---|---|
| テーブル `bookings`(`booking_date` + `time_slot`) | **`reservations`(`start_at` 1列)**。時間枠は `start_at` の時刻で表す |
| 1日の上限5件(`maxCapacityPerDay`) | **1枠に1人**(決定事項)。「1日に何枠あるか」は要合意(11章) |
| 件数を数えてからINSERT | INSERTして **UNIQUE違反をキャッチ**(5-3参照)。同時に押されても二重にならない |
| `userId` をリクエストの中身から受け取る(JSは `userId: 1` 固定) | **ログイン中のユーザーから取得**(`Authentication` の名前 = `login_id` → `users.user_id`)。画面から送られた値は信用しない |
| 時間帯 `14:00-15:00` を固定 | 枠の一覧を決めて、画面で選べるようにする(11章) |
| 月ごとの件数 → ○× を判定 | 「その日に空き枠が1つでもあれば○」とするAPIに変更 |

---

## 11. 未実装・要合意

**要合意**(決めてから実装する)

| 項目 | 内容 |
|---|---|
| 予約の時間枠 | 1枠1人は決定済み。1日の枠(例: 10:00, 11:00, …)を **コードの定数にするか、テーブルで持つか** |
| 休館日・予約不可日 | カレンダーの「×」を、満員だけでなく教員が設定できるようにするか |
| 初任給の単位 | 月額・円で作った。画面・検索側(`review_list.js` など)と単位を合わせる |
| 企業の登録方法 | 口コミ投稿時に企業名を自由入力するか、既存の企業から選ばせるか。重複を避けるため選択式が安全 |

**実装**

| 項目 | 補足 |
|---|---|
| 口コミ投稿API | `review_post.html` の送信処理も |
| 口コミ一覧API(検索つき) | `review_list.js` のサンプルを置き換え |
| 口コミ削除(教員) | |
| 予約API、予約確認、キャンセル | 5-3の仕組みで実装 |
| 学生・教員の登録・削除(教員専用) | `/api/signup` の置き換え。`reg_del.html` から呼ぶ |
| 教員専用画面・APIのロール制限 | `TEACHER` のみ許可 |
| ログイン後の遷移 | 教員は `teachar_main.html` へ |
| 入力チェック・エラー表示 | |
| ヘッダーの共通化 | 全HTMLにコピペされているため |
| `teachar` → `teacher` のファイル名修正 | リンクが増える前に |
| `feature-backend` を `main` にマージ | 全員のコードをこの構成に合わせてから |
