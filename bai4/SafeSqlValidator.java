package com.rikkei.mcp.security;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lớp phòng vệ SQL Validation & Sanitization cho MCP Tool execute_sql_query.
 * Ngăn chặn SQL Injection / Data Destruction và Token Overflow / DoS Attacks.
 */
public class SafeSqlValidator {

    // Danh sách các từ khóa SQL phá hoại bị cấm
    private static final String[] FORBIDDEN_KEYWORDS = {
        "DROP", "DELETE", "UPDATE", "INSERT", "ALTER", "TRUNCATE", "GRANT", "REVOKE", "EXEC"
    };

    // Ký tự comment SQL nguy hiểm và dấu phân tách đa câu lệnh
    private static final String[] FORBIDDEN_SYMBOLS = {
        "--", "/*", "*/", ";"
    };

    // Pattern kiểm tra mệnh đề LIMIT và số lượng bản ghi
    private static final Pattern LIMIT_PATTERN = Pattern.compile("(?i)\\bLIMIT\\s+(\\d+)\\b");

    /**
     * Phương thức kiểm duyệt và chuẩn hóa câu lệnh SQL raw từ LLM.
     *
     * @param rawSql Câu lệnh SQL thô nhận từ LLM/User
     * @return Câu lệnh SQL đã được chuẩn hóa an toàn (có cưỡng chế LIMIT <= 100)
     * @throws SecurityException Nếu phát hiện vi phạm quy tắc bảo mật
     */
    public static String validateAndSanitize(String rawSql) throws SecurityException {
        if (rawSql == null) {
            throw new SecurityException("Chỉ cho phép thực thi câu lệnh SELECT tra cứu dữ liệu.");
        }

        // Quy tắc 1: Loại bỏ khoảng trắng đầu/cuối và kiểm tra từ khóa bắt đầu SELECT
        String trimmedSql = rawSql.trim();
        if (!trimmedSql.toUpperCase().startsWith("SELECT")) {
            throw new SecurityException("Chỉ cho phép thực thi câu lệnh SELECT tra cứu dữ liệu.");
        }

        // Quy tắc 2: Kiểm tra ký tự comment SQL nguy hiểm và dấu chấm phẩy phân tách đa lệnh
        for (String symbol : FORBIDDEN_SYMBOLS) {
            if (trimmedSql.contains(symbol)) {
                throw new SecurityException("Phát hiện từ khóa SQL nguy hiểm bị cấm: " + symbol);
            }
        }

        // Quy tắc 2 (tiếp): Kiểm tra từ khóa phá hoại (word boundary matching)
        for (String keyword : FORBIDDEN_KEYWORDS) {
            Pattern pattern = Pattern.compile("(?i)\\b" + keyword + "\\b");
            if (pattern.matcher(trimmedSql).find()) {
                throw new SecurityException("Phát hiện từ khóa SQL nguy hiểm bị cấm: " + keyword);
            }
        }

        // Quy tắc 3: Tự động cưỡng chế LIMIT 100
        Matcher matcher = LIMIT_PATTERN.matcher(trimmedSql);
        if (matcher.find()) {
            try {
                long limitValue = Long.parseLong(matcher.group(1));
                if (limitValue > 100) {
                    return matcher.replaceFirst("LIMIT 100");
                } else {
                    return trimmedSql;
                }
            } catch (NumberFormatException e) {
                // Nếu số lượng vượt quá Long.MAX_VALUE, coi như > 100 và ép về 100
                return matcher.replaceFirst("LIMIT 100");
            }
        } else {
            // Chưa có mệnh đề LIMIT, tự động bổ sung LIMIT 100
            return trimmedSql + " LIMIT 100";
        }
    }
}
