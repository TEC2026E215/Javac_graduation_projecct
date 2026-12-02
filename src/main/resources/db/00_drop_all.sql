-- 00_drop_all.sql
-- 全テーブルを削除する(データも全て消える)。テスト用データだけの今の段階でのみ使うこと
-- 置き場所: src/main/resources/db/00_drop_all.sql
-- 子テーブル(外部キーを持つ側)から順に削除する。旧名(company / careercenter)も含む
-- 注意: コメントは行頭の「--」のみ使用すること(Javaの実行用メソッドが行単位で読み飛ばすため)

DROP TABLE IF EXISTS reviews;
DROP TABLE IF EXISTS reservations;
DROP TABLE IF EXISTS careercenter;
DROP TABLE IF EXISTS companies;
DROP TABLE IF EXISTS company;
DROP TABLE IF EXISTS users;
