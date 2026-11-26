package com.qlhp.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Đọc số tiền thành tiếng Việt cho dòng "Bằng chữ" trên biên lai. */
public final class NumberToWords {
    private NumberToWords() {}

    public static String convert(BigDecimal amount) {
        if (amount == null) return "Không đồng";
        long number = amount.setScale(0, RoundingMode.HALF_UP).longValue();
        if (number == 0) return "Không đồng chẵn";
        if (number < 0) return "Âm " + convert(amount.abs());

        String[] units = {"", "nghìn", "triệu", "tỷ", "nghìn tỷ", "triệu tỷ"};
        StringBuilder result = new StringBuilder();
        int unitIndex = 0;

        while (number > 0) {
            int block = (int) (number % 1000);
            if (block > 0) {
                String blockText = readThreeDigits(block, number >= 1000);
                if (result.length() == 0) {
                    result.insert(0, blockText + (units[unitIndex].isEmpty() ? "" : " " + units[unitIndex]));
                } else {
                    result.insert(0, blockText + (units[unitIndex].isEmpty() ? "" : " " + units[unitIndex]) + " ");
                }
            }
            number /= 1000;
            unitIndex++;
        }

        String res = result.toString().trim() + " đồng chẵn";
        return Character.toUpperCase(res.charAt(0)) + res.substring(1);
    }

    private static String readThreeDigits(int n, boolean hasHigherGroup) {
        int hundreds = n / 100;
        int tens = (n % 100) / 10;
        int ones = n % 10;

        StringBuilder sb = new StringBuilder();
        String[] digits = {"không", "một", "hai", "ba", "bốn", "năm", "sáu", "bảy", "tám", "chín"};

        if (hundreds > 0 || hasHigherGroup) {
            sb.append(digits[hundreds]).append(" trăm");
        }

        if (tens > 1) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(digits[tens]).append(" mươi");
            if (ones == 1) sb.append(" mốt");
            else if (ones == 5) sb.append(" lăm");
            else if (ones > 0) sb.append(" ").append(digits[ones]);
        } else if (tens == 1) {
            if (sb.length() > 0) sb.append(" ");
            sb.append("mười");
            if (ones == 5) sb.append(" lăm");
            else if (ones > 0) sb.append(" ").append(digits[ones]);
        } else {
            if (hundreds > 0 && ones > 0) {
                sb.append(" linh ").append(digits[ones]);
            } else if (ones > 0) {
                if (sb.length() > 0) sb.append(" ");
                sb.append(digits[ones]);
            }
        }
        return sb.toString().trim();
    }
}
