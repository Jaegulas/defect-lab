package com.academy.defectlab.review;

import com.academy.defectlab.DbCleaner;
import com.academy.defectlab.member.Member;
import com.academy.defectlab.member.MemberRepository;
import com.academy.defectlab.store.Store;
import com.academy.defectlab.store.StoreRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 맛집 상세의 리뷰 목록은 작성자 수와 상관없이 SQL 1번으로 끝나야 한다.
 * (Review의 @ManyToOne이 기본값 EAGER면 작성자·맛집을 따로 조회한다)
 */
@SpringBootTest
class ReviewListQueryCountTest {

    @Autowired ReviewService reviewService;
    @Autowired ReviewRepository reviewRepository;
    @Autowired MemberRepository memberRepository;
    @Autowired StoreRepository storeRepository;
    @Autowired EntityManagerFactory emf;
    @Autowired JdbcTemplate jdbcTemplate;

    Long storeId;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbcTemplate);
        storeId = storeRepository.save(new Store("리뷰 많은 맛집", "중구")).getId();
    }

    private long countSql(Runnable action) {
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        action.run();
        return stats.getPrepareStatementCount();
    }

    @Test // given 작성자 10명이 리뷰 1개씩 / when 리뷰 목록 조회 / then SQL 1번, 작성자 이름 10개
    void 작성자가_10명이어도_리뷰_목록은_SQL_1번이다() {
        Store store = storeRepository.getReferenceById(storeId);
        for (int i = 1; i <= 10; i++) {
            Member writer = memberRepository.save(new Member("w" + i + "@test.com", "x", "작성자" + i));
            reviewRepository.save(new Review(store, writer, "리뷰 " + i, 5));
        }

        List<ReviewView>[] result = new List[1];
        long sql = countSql(() -> result[0] = reviewService.findReviews(storeId));
        System.out.println("[측정] 작성자 10명 리뷰 10개 조회 → SQL " + sql + "번 (목표 1번)");

        assertThat(sql).isEqualTo(1);
        assertThat(result[0]).hasSize(10);
        assertThat(result[0].get(0).writerNickname()).isEqualTo("작성자10"); // 최신순
    }

    @Test // 같은 작성자 5개 → 순서·이름 그대로, SQL 1번
    void 같은_작성자의_리뷰도_최신순으로_나온다() {
        Store store = storeRepository.getReferenceById(storeId);
        Member writer = memberRepository.save(new Member("one@test.com", "x", "단골"));
        for (int i = 1; i <= 5; i++) {
            reviewRepository.save(new Review(store, writer, "리뷰 " + i, 4));
        }

        List<ReviewView>[] result = new List[1];
        long sql = countSql(() -> result[0] = reviewService.findReviews(storeId));
        System.out.println("[측정] 작성자 1명 리뷰 5개 조회 → SQL " + sql + "번");

        assertThat(sql).isEqualTo(1);
        assertThat(result[0]).extracting(ReviewView::content)
                .containsExactly("리뷰 5", "리뷰 4", "리뷰 3", "리뷰 2", "리뷰 1");
    }

    @Test // 리뷰 없음 → 빈 목록, SQL 1번
    void 리뷰가_없으면_빈_목록이다() {
        List<ReviewView>[] result = new List[1];
        long sql = countSql(() -> result[0] = reviewService.findReviews(storeId));

        assertThat(sql).isEqualTo(1);
        assertThat(result[0]).isEmpty();
    }
}
