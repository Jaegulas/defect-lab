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
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * 리뷰 1000자 제한을 자바는 String.length()(UTF-16 칸 수)로, DB는 VARCHAR(1000) utf8mb4(글자 수)로 센다.
 * 이모지 같은 보충 문자는 자바에선 2칸, DB에선 1글자라 기준이 어긋난다.
 * 사용자가 보는 '글자 수'(코드 포인트)로 같은 기준을 써야 한다.
 */
@SpringBootTest
class ReviewContentLengthUnitTest {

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
        Store store = storeRepository.save(new Store("이모지 맛집", "중구"));
        writerId = writer.getId();
        reviewId = reviewRepository.save(new Review(store, writer, "원래 내용", 5)).getId();
    }

    private String savedInDb() {
        return jdbcTemplate.queryForObject("select content from review where id = ?", String.class, reviewId);
    }

    @Test // given 이모지 10개 + 한글 990자 = 1000글자(UTF-16로는 1010칸) / when 수정 / then 저장된다
    void 이모지가_섞여도_천_글자까지는_저장된다() {
        String text = "맛".repeat(990) + "👍".repeat(10);
        System.out.println("[측정] 글자 수(코드 포인트) = " + text.codePointCount(0, text.length())
                + ", String.length() = " + text.length());

        Throwable thrown = catchThrowable(() -> reviewService.edit(reviewId, writerId, text));
        System.out.println("[측정] 1000글자(이모지 10개) 수정 → 예외 = " + (thrown == null ? "없음" : thrown.getMessage()));

        assertThat(thrown).isNull();
        assertThat(savedInDb()).isEqualTo(text);   // DB(VARCHAR(1000), utf8mb4)에도 그대로 들어간다
    }

    @Test // given 이모지만 600개(600글자, 1200칸) / then 저장된다
    void 이모지_600개_리뷰도_저장된다() {
        String text = "😋".repeat(600);

        Throwable thrown = catchThrowable(() -> reviewService.edit(reviewId, writerId, text));
        System.out.println("[측정] 이모지 600글자 수정 → 예외 = " + (thrown == null ? "없음" : thrown.getMessage()));

        assertThat(thrown).isNull();
        assertThat(savedInDb()).isEqualTo(text);
    }

    @Test // given 1001글자(이모지 포함) / then 거절, 원래 내용 유지
    void 천_한_글자는_이모지가_있어도_거절된다() {
        String text = "맛".repeat(991) + "👍".repeat(10);

        Throwable thrown = catchThrowable(() -> reviewService.edit(reviewId, writerId, text));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("1000자");
        assertThat(savedInDb()).isEqualTo("원래 내용");
    }
}
