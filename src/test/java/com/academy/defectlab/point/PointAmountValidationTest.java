package com.academy.defectlab.point;

import com.academy.defectlab.DbCleaner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 2026-12-17 · 포인트 사용 금액 검증.
 * 사용 금액은 1 이상이어야 한다. 0이나 음수가 들어오면 포인트가 그대로여야 한다.
 */
@SpringBootTest
class PointAmountValidationTest {

    @Autowired PointService pointService;
    @Autowired CustomerRepository customerRepository;
    @Autowired JdbcTemplate jdbcTemplate;

    Long customerId;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbcTemplate);
        customerId = customerRepository.save(new Customer("고객C", "010-0000-0003", 1000)).getId();
    }

    @Test // given 1000점 / when -500점 사용 / then 예외, 포인트 1000 그대로
    void 음수_금액으로_사용하면_거절되고_포인트는_그대로다() {
        Throwable thrown = catchAndReturn(() -> pointService.use(customerId, -500));
        int point = pointOf(customerId);
        System.out.println("[측정] 1000점에 -500점 사용 → 예외 = " + name(thrown) + ", 남은 포인트 = " + point);

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        assertThat(point).isEqualTo(1000);
    }

    @Test // given 1000점 / when 0점 사용 / then 예외, 포인트 그대로
    void 영점_사용은_거절된다() {
        Throwable thrown = catchAndReturn(() -> pointService.use(customerId, 0));
        int point = pointOf(customerId);
        System.out.println("[측정] 1000점에 0점 사용 → 예외 = " + name(thrown) + ", 남은 포인트 = " + point);

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        assertThat(point).isEqualTo(1000);
    }

    @Test // 정상 경계: 보유 포인트 전부(1000점) 사용은 성공해야 한다 (과잉 차단 확인)
    void 보유_포인트_전부_사용은_성공한다() {
        pointService.use(customerId, 1000);
        int point = pointOf(customerId);
        System.out.println("[측정] 1000점에 1000점 사용 → 남은 포인트 = " + point);

        assertThat(point).isZero();
    }

    @Test // 기존 규칙 유지: 부족하면 IllegalStateException
    void 보유보다_많이_사용하면_부족_예외다() {
        assertThatThrownBy(() -> pointService.use(customerId, 1001))
                .isInstanceOf(IllegalStateException.class);
        assertThat(pointOf(customerId)).isEqualTo(1000);
    }

    private int pointOf(Long id) {
        return customerRepository.findById(id).orElseThrow().getPoint();
    }

    private Throwable catchAndReturn(Runnable r) {
        try { r.run(); return null; } catch (Throwable t) { return t; }
    }

    private String name(Throwable t) {
        return t == null ? "없음" : t.getClass().getSimpleName();
    }
}
