package com.academy.defectlab.review;

import com.academy.defectlab.DbCleaner;
import com.academy.defectlab.member.Member;
import com.academy.defectlab.member.MemberRepository;
import com.academy.defectlab.store.Store;
import com.academy.defectlab.store.StoreRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 리뷰 수정 화면에서 잘못된 내용(공백, 1000자 초과)을 보냈을 때
 * 오류 화면(500)이 아니라 수정 화면으로 돌아가 이유를 보여 줘야 한다.
 * 검증 규칙 자체(Review.edit)는 12-16에 추가했고, 오늘은 그 예외를 '화면에서' 어떻게 받는지 본다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReviewEditInvalidInputTest {

    @Autowired MockMvc mockMvc;
    @Autowired MemberRepository memberRepository;
    @Autowired StoreRepository storeRepository;
    @Autowired ReviewRepository reviewRepository;
    @Autowired JdbcTemplate jdbcTemplate;

    Long reviewId;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbcTemplate);
        Member writer = memberRepository.save(new Member("writer@test.com", "x", "작성자"));
        Store store = storeRepository.save(new Store("검증 맛집", "중구"));
        reviewId = reviewRepository.save(new Review(store, writer, "원래 내용", 5)).getId();
    }

    private MvcResult submit(String content) throws Exception {
        return mockMvc.perform(post("/reviews/{id}/edit", reviewId)
                        .param("content", content)
                        .with(user("writer@test.com"))
                        .with(csrf()))
                .andReturn();
    }

    private String saved() {
        return reviewRepository.findById(reviewId).orElseThrow().getContent();
    }

    @Test // given 본인 리뷰 / when 공백만 제출 / then 수정 화면으로 되돌아가고 이유를 flash로 받는다, 내용 유지
    void 공백만_제출하면_수정_화면으로_돌아가_이유를_보여준다() throws Exception {
        MvcResult result = submit("   ");
        System.out.println("[측정] 공백 제출 → 상태 = " + result.getResponse().getStatus()
                + ", 이동 = " + result.getResponse().getRedirectedUrl()
                + ", 처리되지 않은 예외 = " + result.getResolvedException());

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/reviews/" + reviewId + "/edit");
        assertThat(result.getFlashMap().get("error")).asString().contains("내용");
        assertThat(saved()).isEqualTo("원래 내용");
    }

    @Test // given 본인 리뷰 / when 1001자 제출 / then 같은 화면으로 되돌아가고 내용 유지
    void 천자를_넘기면_수정_화면으로_돌아가_이유를_보여준다() throws Exception {
        MvcResult result = submit("가".repeat(1001));
        System.out.println("[측정] 1001자 제출 → 상태 = " + result.getResponse().getStatus()
                + ", 이동 = " + result.getResponse().getRedirectedUrl());

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/reviews/" + reviewId + "/edit");
        assertThat(result.getFlashMap().get("error")).asString().contains("1000");
        assertThat(saved()).isEqualTo("원래 내용");
    }

    @Test // given flash로 넘어온 오류 / when 수정 화면 열기 / then 오류 문구가 화면에 보인다
    void 수정_화면은_넘겨받은_오류_문구를_보여준다() throws Exception {
        mockMvc.perform(get("/reviews/{id}/edit", reviewId)
                        .flashAttr("error", "리뷰 내용을 입력해 주세요")
                        .with(user("writer@test.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("리뷰 내용을 입력해 주세요")));
    }

    @Test // 정상 수정은 그대로: 맛집 상세로 이동
    void 정상_내용은_저장하고_맛집_상세로_이동한다() throws Exception {
        MvcResult result = submit("  고친 내용  ");
        assertThat(result.getResponse().getRedirectedUrl()).startsWith("/stores/");
        assertThat(saved()).isEqualTo("고친 내용");
    }
}
