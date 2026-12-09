package com.academy.defectlab.crm;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PhoneMasker {
// 화면으로 내보내기 전에 전화번호 가운데 자리를 가린다. 원본 번호는 서버 밖으로 나가지 않는다

    private static final Pattern PHONE = Pattern.compile("^(\\d{2,3})(-?)(\\d{3,4})(-?)(\\d{4})$");
    // 그룹: 앞자리(010) / 하이픈 / 가운데(1234) / 하이픈 / 끝 4자리(5678)

    private PhoneMasker() {
    }

    public static String mask(String phone) {
        if (phone == null || phone.isBlank()) {
            return phone;
        }
        Matcher m = PHONE.matcher(phone);
        if (m.matches()) {
            return m.group(1) + m.group(2) + "*".repeat(m.group(3).length()) + m.group(4) + m.group(5);
            // 010-1234-5678 → 010-****-5678, 02-123-4567 → 02-***-4567, 01012345678 → 010****5678
        }
        int keep = Math.min(4, phone.length());
        return "*".repeat(phone.length() - keep) + phone.substring(phone.length() - keep);
        // 형식을 모르는 번호는 끝 4자리만 남기고 모두 가린다 (덜 가리는 것보다 더 가리는 쪽이 안전)
    }
}
