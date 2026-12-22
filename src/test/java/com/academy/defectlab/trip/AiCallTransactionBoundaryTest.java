package com.academy.defectlab.trip;

import com.academy.defectlab.DbCleaner;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

/**
 * AI 호출(수 초 걸릴 수 있는 외부 호출)은 DB 트랜잭션 밖에서 해야 한다.
 * 트랜잭션 안에서 부르면 AI를 기다리는 동안 DB 커넥션을 붙잡는다.
 */
@SpringBootTest
class AiCallTransactionBoundaryTest {

    @MockitoBean AiPlanner aiPlanner;   // 실제 AI 대신, 호출되는 순간의 상태를 기록하는 가짜
    @Autowired AiCourseService aiCourseService;
    @Autowired PlaceRepository placeRepository;
    @Autowired DataSource dataSource;
    @Autowired JdbcTemplate jdbcTemplate;

    Long haeundae;
    Long gwangalli;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbcTemplate);
        haeundae = placeRepository.save(new Place("해운대해수욕장", "해운대구")).getId();
        gwangalli = placeRepository.save(new Place("광안리해수욕장", "수영구")).getId();
    }

    @Test // given AI 호출 / when 코스 추천 / then AI를 부르는 동안 트랜잭션 없음, 커넥션 0개 사용
    void AI를_기다리는_동안_DB_커넥션을_잡고_있지_않는다() {
        boolean[] txActive = new boolean[1];
        int[] activeConnections = new int[1];
        given(aiPlanner.recommendPlaceIds(anyString())).willAnswer(inv -> {
            txActive[0] = TransactionSynchronizationManager.isActualTransactionActive();
            activeConnections[0] = dataSource.unwrap(HikariDataSource.class).getHikariPoolMXBean().getActiveConnections();
            return List.of(haeundae, gwangalli);
        });

        List<PlaceView> course = aiCourseService.recommend("부산 1일 바다 코스");
        System.out.println("[측정] AI 호출 순간 → 트랜잭션 = " + txActive[0] + ", 사용 중 커넥션 = " + activeConnections[0]);

        assertThat(txActive[0]).isFalse();
        assertThat(activeConnections[0]).isZero();
        assertThat(course).extracting(PlaceView::name).containsExactly("해운대해수욕장", "광안리해수욕장");
    }

    @Test // 정상 동작 유지: 없는 번호는 빼고 AI 순서대로
    void 트랜잭션을_빼도_없는_번호는_빠지고_순서는_유지된다() {
        given(aiPlanner.recommendPlaceIds(anyString())).willReturn(List.of(gwangalli, 9999L, haeundae));

        assertThat(aiCourseService.recommend("부산")).extracting(PlaceView::name)
                .containsExactly("광안리해수욕장", "해운대해수욕장");
    }
}
