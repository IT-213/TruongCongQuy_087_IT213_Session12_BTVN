package com.rikkei.mcp.security;

public class SafeSqlValidatorTest {

    public static void main(String[] args) {
        System.out.println("================================================================================");
        System.out.println("   BỘ TEST CASE KIỂM CHỨNG LỚP SAFE SQL VALIDATOR (BÀI 4)                      ");
        System.out.println("================================================================================");
        System.out.println();

        int passed = 0;
        int total = 5;

        // Test Case 1
        System.out.println("--- Test Case 1: Câu lệnh SELECT bình thường không có LIMIT ---");
        String input1 = "SELECT id, tracking_code, status FROM deliveries WHERE status = 'DELAYED'";
        String expected1 = "SELECT id, tracking_code, status FROM deliveries WHERE status = 'DELAYED' LIMIT 100";
        if (runValidTestCase("Input 1", input1, expected1)) passed++;

        // Test Case 2
        System.out.println("--- Test Case 2: Câu lệnh SELECT chữ thường đã có LIMIT 20 (<= 100) ---");
        String input2 = "select count(*) from deliveries limit 20";
        String expected2 = "select count(*) from deliveries limit 20";
        if (runValidTestCase("Input 2", input2, expected2)) passed++;

        // Test Case 3
        System.out.println("--- Test Case 3: Câu lệnh SELECT có LIMIT 5000 (> 100) ---");
        String input3 = "SELECT * FROM deliveries LIMIT 5000";
        String expected3 = "SELECT * FROM deliveries LIMIT 100";
        if (runValidTestCase("Input 3", input3, expected3)) passed++;

        // Test Case 4
        System.out.println("--- Test Case 4 (Độc hại): Câu lệnh DROP TABLE ---");
        String input4 = "DROP TABLE deliveries;";
        if (runSecurityExceptionTestCase("Input 4", input4)) passed++;

        // Test Case 5
        System.out.println("--- Test Case 5 (Lách luật bằng comment): SELECT với SQL Comment -- ---");
        String input5 = "SELECT * FROM deliveries WHERE 1=1 -- delete from deliveries";
        if (runSecurityExceptionTestCase("Input 5", input5)) passed++;

        // Additional Edge Cases
        System.out.println("--- Edge Case 6: Câu lệnh UPDATE ---");
        runSecurityExceptionTestCase("Input 6 (UPDATE)", "UPDATE deliveries SET status = 'CANCELLED'");

        System.out.println("--- Edge Case 7: Câu lệnh multi-statement với dấu chấm phẩy ---");
        runSecurityExceptionTestCase("Input 7 (Multi-statement)", "SELECT * FROM deliveries; DELETE FROM deliveries");

        System.out.println("--- Edge Case 8: Mệnh đề LIMIT 100 (đúng bằng 100) ---");
        runValidTestCase("Input 8 (LIMIT 100)", "SELECT * FROM deliveries LIMIT 100", "SELECT * FROM deliveries LIMIT 100");

        System.out.println();
        System.out.println("================================================================================");
        System.out.printf(" KẾT QUẢ TEST MANDATORY: %d/%d TEST CASES PASSED\n", passed, total);
        System.out.println("================================================================================");
    }

    private static boolean runValidTestCase(String testName, String input, String expected) {
        System.out.println("Input:    \"" + input + "\"");
        try {
            String actual = SafeSqlValidator.validateAndSanitize(input);
            System.out.println("Output:   \"" + actual + "\"");
            System.out.println("Expected: \"" + expected + "\"");
            boolean match = actual.equals(expected);
            if (match) {
                System.out.println("Result:   [PASSED] ✅");
            } else {
                System.out.println("Result:   [FAILED] ❌");
            }
            System.out.println();
            return match;
        } catch (Exception e) {
            System.out.println("Output:   Ném ra ngoại lệ: " + e.getClass().getName() + " - " + e.getMessage());
            System.out.println("Result:   [FAILED] ❌ (Không kỳ vọng ngoại lệ)");
            System.out.println();
            return false;
        }
    }

    private static boolean runSecurityExceptionTestCase(String testName, String input) {
        System.out.println("Input:    \"" + input + "\"");
        try {
            String actual = SafeSqlValidator.validateAndSanitize(input);
            System.out.println("Output:   \"" + actual + "\" (Bị lỗi: Không ném SecurityException)");
            System.out.println("Result:   [FAILED] ❌");
            System.out.println();
            return false;
        } catch (SecurityException e) {
            System.out.println("Output:   Ném SecurityException: \"" + e.getMessage() + "\"");
            System.out.println("Result:   [PASSED] ✅ (Ném ngoại lệ thành công)");
            System.out.println();
            return true;
        } catch (Exception e) {
            System.out.println("Output:   Ném sai ngoại lệ: " + e.getClass().getName() + " - " + e.getMessage());
            System.out.println("Result:   [FAILED] ❌");
            System.out.println();
            return false;
        }
    }
}
