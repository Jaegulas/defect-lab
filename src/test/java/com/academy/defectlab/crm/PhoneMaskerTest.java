package com.academy.defectlab.crm;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneMaskerTest {
// 스프링·DB 없이 바로 실행되는 순수 단위 테스트

    @Test
    void 휴대폰_번호는_가운데_4자리를_가린다() {
        assertThat(PhoneMasker.mask("010-1234-5678")).isEqualTo("010-****-5678");
    }

    @Test
    void 지역번호와_하이픈_없는_번호도_가운데를_가린다() {
        assertThat(PhoneMasker.mask("02-123-4567")).isEqualTo("02-***-4567");
        assertThat(PhoneMasker.mask("01012345678")).isEqualTo("010****5678");
    }

    @Test
    void 형식을_모르는_번호는_끝_4자리만_남긴다() {
        assertThat(PhoneMasker.mask("+82 10 1234 5678")).isEqualTo("************5678");
        assertThat(PhoneMasker.mask("123")).isEqualTo("123");
    }

    @Test
    void 빈_값은_그대로_둔다() {
        assertThat(PhoneMasker.mask(null)).isNull();
        assertThat(PhoneMasker.mask("")).isEmpty();
    }
}
