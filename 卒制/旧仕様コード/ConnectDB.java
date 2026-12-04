package com.example.demo;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class ConnectDB {
    // 接続に必要な情報
    private static final String PASSWORD = "Pasuwaado-1"; 
    private static final String URL = "jdbc:mysql://graduation-work.chaquiky4sjm.ap-southeast-2.rds.amazonaws.com:3306/gakusyu_db?useSSL=true&requireSSL=true&verifyServerCertificate=false";
    private static final String USER = "master"; 

    /**
     * データベースへの接続（Connection）を確立して返します。
     */
    public static Connection getConnection() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            System.err.println("MySQL JDBC ドライバが見つかりません。");
            e.printStackTrace();
        }
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

        /**
     * 💡 usersテーブルの実際の中身（データ）を確認するための使い捨てメソッド
     */
    public static void javaShowTables() {
        // usersテーブルから最新のデータを最大10件取得するSQL
        String sql = "SELECT * FROM users LIMIT 10";
        //String sql = "SELECT table_name FROM information_schema.tables WHERE table_schema = 'gakusyu_db'";
        
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql);
             ResultSet rs = pstmt.executeQuery()) {
             
            System.out.println("\n=================================");
            System.out.println("📄 テーブルの中身（実際のデータ）");
            System.out.println("=================================");
            
            // 列の数（カラム数）や名前を取得する
            java.sql.ResultSetMetaData metaData = rs.getMetaData();
            int columnCount = metaData.getColumnCount();
            
            boolean hasData = false;
            while (rs.next()) {
                hasData = true;
                System.out.println("--- 👤 ユーザーレコード ---");
                for (int i = 1; i <= columnCount; i++) {
                    String columnName = metaData.getColumnName(i);
                    String value = rs.getString(i);
                    System.out.println("👉 " + columnName + " : " + value);
                }
            }
            
            if (!hasData) {
                System.out.println("⚠️ テーブルは存在しますが、データが1件も入っていません。");
            }
            System.out.println("=================================\n");
            
        } catch (Exception e) {
            System.err.println("❌ データ一覧の取得中にエラーが発生しました。");
            e.printStackTrace();
        }
    }

    /**
     * 💡 RDSの現状を一覧表示する使い捨てメソッド(確認が終わったら削除)
     * パスワードハッシュは表示しない
     */
    public static void showDbOverview() {
        String[][] queries = {
            {"① テーブル一覧(TABLE_ROWSは概算)",
            "SELECT table_name, engine, table_rows, create_time "
        + "FROM information_schema.tables WHERE table_schema = DATABASE() ORDER BY table_name"},

            {"② 列定義",
            "SELECT table_name, ordinal_position AS pos, column_name, column_type, "
        + "is_nullable, column_key, column_default, extra "
        + "FROM information_schema.columns WHERE table_schema = DATABASE() "
        + "ORDER BY table_name, ordinal_position"},

            {"③ インデックス / UNIQUE制約",
            "SELECT table_name, index_name, non_unique, "
        + "GROUP_CONCAT(column_name ORDER BY seq_in_index) AS cols "
        + "FROM information_schema.statistics WHERE table_schema = DATABASE() "
        + "GROUP BY table_name, index_name, non_unique ORDER BY table_name, index_name"},

            {"④ 外部キー",
            "SELECT table_name, column_name, constraint_name, "
        + "referenced_table_name, referenced_column_name "
        + "FROM information_schema.key_column_usage "
        + "WHERE table_schema = DATABASE() AND referenced_table_name IS NOT NULL "
        + "ORDER BY table_name"},

            {"⑤ usersの中身(パスワードは除外)",
            "SELECT user_id, login_id, user_name, user_role FROM users ORDER BY user_id LIMIT 50"},
        };

        try (Connection conn = getConnection()) {
            System.out.println("\n########## RDS 現状確認 ##########");
            for (String[] q : queries) {
                printQuery(conn, q[0], q[1]);
            }

            // ⑥ 各テーブルの正確な件数(テーブル名はDB自身から取得)
            System.out.println("\n===== ⑥ 各テーブルの件数(正確) =====");
            try (Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery(
                    "SELECT table_name FROM information_schema.tables "
                + "WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE' ORDER BY table_name")) {
                java.util.List<String> tables = new java.util.ArrayList<>();
                while (rs.next()) tables.add(rs.getString(1));
                for (String t : tables) {
                    try (Statement st2 = conn.createStatement();
                        ResultSet rs2 = st2.executeQuery("SELECT COUNT(*) FROM `" + t + "`")) {
                        rs2.next();
                        System.out.println("  " + t + " : " + rs2.getLong(1) + " 件");
                    }
                }
            }
            System.out.println("##################################\n");
        } catch (Exception e) {
            System.err.println("❌ 現状確認中にエラーが発生しました。");
            e.printStackTrace();
        }
    }

    private static void printQuery(Connection conn, String title, String sql) {
        System.out.println("\n===== " + title + " =====");
        try (Statement st = conn.createStatement();
            ResultSet rs = st.executeQuery(sql)) {
            java.sql.ResultSetMetaData md = rs.getMetaData();
            int n = md.getColumnCount();

            StringBuilder head = new StringBuilder();
            for (int i = 1; i <= n; i++) {
                head.append(md.getColumnLabel(i)).append(i < n ? " | " : "");
            }
            System.out.println(head);

            int rows = 0;
            while (rs.next()) {
                StringBuilder line = new StringBuilder();
                for (int i = 1; i <= n; i++) {
                    line.append(rs.getString(i)).append(i < n ? " | " : "");
                }
                System.out.println(line);
                rows++;
            }
            if (rows == 0) System.out.println("(0件)");
        } catch (java.sql.SQLException e) {
            System.out.println("  ⚠️ 実行できませんでした: " + e.getMessage());
        }
    }

    public static void runSqlFile(String resourcePath) {
        try (java.io.InputStream in = ConnectDB.class.getResourceAsStream(resourcePath)) {
            if (in == null) { System.out.println("❌ ファイルが見つかりません: " + resourcePath); return; }
            String text = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
    
            StringBuilder sb = new StringBuilder();
            for (String line : text.split("\\R")) {
                if (!line.trim().startsWith("--")) sb.append(line).append('\n');
            }
    
            try (Connection conn = getConnection(); Statement st = conn.createStatement()) {
                for (String sql : sb.toString().split(";")) {
                    if (sql.isBlank()) continue;
                    String shortSql = sql.trim().replaceAll("\\s+", " ");
                    if (shortSql.length() > 80) shortSql = shortSql.substring(0, 80) + "...";
                    try {
                        st.executeUpdate(sql);
                        System.out.println("✅ " + shortSql);
                    } catch (SQLException e) {
                        System.out.println("❌ " + shortSql + "\n   → " + e.getMessage());
                        System.out.println("⚠️ ここで停止しました。残りは実行していません。");
                        return;
                    }
                }
            }
            System.out.println("🎉 完了しました: " + resourcePath);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void showCompanies() {
        try (Connection conn = getConnection()) {
            printQuery(conn, "company", "SELECT * FROM company ORDER BY company_name, company_id");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


}


