package com.academy.defectlab.review;

import com.academy.defectlab.DbCleaner;
import com.academy.defectlab.member.Member;
import com.academy.defectlab.member.MemberRepository;
import com.academy.defectlab.store.Store;
import com.academy.defectlab.store.StoreRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 리뷰 수정 내용 검증.
 * 빈 내용(공백만)과 1000자 초과는 서비스에서 IllegalArgumentException으로 거절하고, 원래 내용은 그대로여야 한다.
 */
@SpringBootTest
class ReviewContentValidationTest {

    @Autowired ReviewService reviewService;
    @Autowired ReviewRepository reviewRepository;
    @Autowired MemberRepository memberRepository;
    @Autowired StoreRepository storeRepository;
    @Autowired JdbcTemplate jdbcTemplate;

    Long writerId;
    Long reviewId;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbcTemplate);
        Member writer = memberRepository.save(new Member("writer@test.com", "x", "작성자"));
        Store store = storeRepository.save(new Store("검증 맛집", "중구"));
        writerId = writer.getId();
        reviewId = reviewRepository.save(new Review(store, writer, "원래 내용", 5)).getId();
    }

    @Test // given 원래 내용 / when 공백만 입력 / then 거절, 원래 내용 유지
    void 공백만_있는_내용으로는_수정할_수_없다() {
        Throwable thrown = catchAndReturn(() -> reviewService.edit(reviewId, writerId, "   "));
        String content = contentOf(reviewId);
        System.out.println("[측정] 공백 3칸으로 수정 → 예외 = " + name(thrown) + ", 저장된 내용 = '" + content + "'");

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        assertThat(content).isEqualTo("원래 내용");
    }

    @Test // given 원래 내용 / when 1001자 입력 / then 입력 검증 예외(DB 오류 아님), 원래 내용 유지
    void 천자를_넘는_내용은_입력_검증에서_거절된다() {
        Throwable thrown = catchAndReturn(() -> reviewService.edit(reviewId, writerId, "가".repeat(1001)));
        String content = contentOf(reviewId);
        System.out.println("[측정] 1001자로 수정 → 예외 = " + name(thrown) + ", 저장된 내용 길이 = " + content.length());

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        assertThat(content).isEqualTo("원래 내용");
    }

    @Test // 정상 경계: 정확히 1000자는 저장되어야 한다 (과잉 차단 확인)
    void 정확히_천자는_저장된다() {
        reviewService.edit(reviewId, writerId, "가".repeat(1000));
        System.out.println("[측정] 1000자로 수정 → 저장된 내용 길이 = " + contentOf(reviewId).length());

        assertThat(contentOf(reviewId)).hasSize(1000);
    }

    @Test // 앞뒤 공백은 지우고 저장한다
    void 앞뒤_공백은_지우고_저장한다() {
        reviewService.edit(reviewId, writerId, "  고친 내용  ");

        assertThat(contentOf(reviewId)).isEqualTo("고친 내용");
    }

    private String contentOf(Long id) {
        return reviewRepository.findById(id).orElseThrow().getContent();
    }

    private Throwable catchAndReturn(Runnable r) {
        try { r.run(); return null; } catch (Throwable t) { return t; }
    }

    private String name(Throwable t) {
        return t == null ? "없음" : t.getClass().getSimpleName();
    }
}
