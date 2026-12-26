package com.academy.defectlab.review;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * 12-16에 공백만 있는 리뷰를 막았다(strip + isEmpty).
 * 그런데 String.strip()이 '공백'으로 보지 않는 '보이지 않는 문자'도 있다.
 * 그런 문자만으로 된 리뷰는 화면에 빈 칸으로 보이므로 공백과 똑같이 막아야 한다.
 */
class ReviewInvisibleContentTest {

    private Review review() {
        return new Review(null, null, "원래 내용", 5); // 엔티티 규칙만 보므로 맛집·작성자는 필요 없다
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @ValueSource(strings = {
            "\u00A0\u00A0\u00A0",   // NBSP(줄바꿈 없는 공백): 웹 폼 복사·붙여넣기에서 자주 섞인다
            "\u200B\u200B",         // 폭 없는 공백(zero-width space)
            "\u3164\u3164",         // 한글 채움 문자(ㅤ): '빈 닉네임' 만들 때 쓰이는 문자
            "\uFEFF",               // BOM(바이트 순서 표시)
            " \u00A0\u200B\u3164 "  // 여러 가지가 섞인 경우
    })
    void 보이지_않는_문자만_있는_내용은_수정할_수_없다(String invisible) {
        Review review = review();

        Throwable thrown = catchThrowable(() -> review.edit(invisible));
        System.out.println("[측정] 코드 " + codes(invisible) + " → 예외 = "
                + (thrown == null ? "없음, 저장된 내용 길이 " + review.getContent().length() : thrown.getClass().getSimpleName()));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("리뷰 내용을 입력해 주세요");
        assertThat(review.getContent()).isEqualTo("원래 내용");
    }

    @Test // 정상 글 안의 NBSP·이모지·한글은 그대로 둔다 (보이는 글자가 하나라도 있으면 통과)
    void 보이는_글자가_있으면_그대로_저장한다() {
        Review review = review();

        review.edit("  맛있어요\u00A0👍  ");

        assertThat(review.getContent()).isEqualTo("맛있어요\u00A0👍");
    }

    private static String codes(String s) {
        StringBuilder sb = new StringBuilder();
        s.codePoints().forEach(c -> sb.append(String.format("U+%04X ", c)));
        return sb.toString().strip();
    }
}
