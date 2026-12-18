package com.academy.defectlab.store;

import com.academy.defectlab.DbCleaner;
import com.academy.defectlab.member.Member;
import com.academy.defectlab.member.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 없는 맛집 번호로 들어오면 서버 오류(500)가 아니라 404로 답해야 한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class StoreNotFoundTest {

    static final long MISSING_ID = 999_999L;

    @Autowired MockMvc mockMvc;
    @Autowired StoreRepository storeRepository;
    @Autowired MemberRepository memberRepository;
    @Autowired ZzimRepository zzimRepository;
    @Autowired JdbcTemplate jdbcTemplate;

    Long storeId;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbcTemplate);
        memberRepository.save(new Member("user1@test.com", "x", "사용자1"));
        storeId = storeRepository.save(new Store("있는 맛집", "중구")).getId();
    }

    @Test // given 없는 맛집 번호 / when 상세 화면 요청 / then 404
    void 없는_맛집_상세는_404다() {
        int status = statusOf(() -> mockMvc.perform(get("/stores/{id}", MISSING_ID).with(user("user1@test.com")))
                .andReturn().getResponse().getStatus());
        System.out.println("[측정] GET /stores/" + MISSING_ID + " → " + status);

        assertThat(status).isEqualTo(404);
    }

    @Test // given 없는 맛집 번호 / when 찜 요청 / then 404, 찜 행 0개
    void 없는_맛집_찜은_404이고_찜이_생기지_않는다() {
        int status = statusOf(() -> mockMvc.perform(post("/stores/{id}/zzim", MISSING_ID)
                        .with(user("user1@test.com")).with(csrf()))
                .andReturn().getResponse().getStatus());
        long zzims = zzimRepository.count();
        System.out.println("[측정] POST /stores/" + MISSING_ID + "/zzim → " + status + ", 찜 행 = " + zzims);

        assertThat(status).isEqualTo(404);
        assertThat(zzims).isZero();
    }

    @Test // 정상 경계: 있는 맛집 상세는 그대로 200 (과잉 차단 확인)
    void 있는_맛집_상세는_200이다() throws Exception {
        int status = mockMvc.perform(get("/stores/{id}", storeId).with(user("user1@test.com")))
                .andReturn().getResponse().getStatus();

        assertThat(status).isEqualTo(200);
    }

    /** 처리되지 않은 예외는 MockMvc 밖으로 던져진다. 실제 서버에서는 500이 되므로 500으로 기록한다. */
    private int statusOf(ThrowingSupplier s) {
        try {
            return s.get();
        } catch (Exception e) {
            System.out.println("[측정] 처리되지 않은 예외 = " + rootName(e));
            return 500;
        }
    }

    private String rootName(Throwable t) {
        Throwable c = t;
        while (c.getCause() != null) c = c.getCause();
        return c.getClass().getSimpleName() + ": " + c.getMessage();
    }

    @FunctionalInterface
    interface ThrowingSupplier { int get() throws Exception; }
}
