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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 브라우저는 textarea의 줄바꿈을 제출할 때 CRLF(\r\n, 2글자)로 보낸다.
 * 화면에서 사용자가 보는 줄바꿈은 1글자이므로, 서버도 줄바꿈을 1글자(\n)로 맞춰 세고 저장해야 한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReviewLineBreakLengthTest {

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
        Store store = storeRepository.save(new Store("줄바꿈 맛집", "중구"));
        reviewId = reviewRepository.save(new Review(store, writer, "원래 내용", 5)).getId();
    }

    /** 11줄짜리 글(줄바꿈 10개): 각 줄 글자 수를 정하고 줄 사이를 브라우저처럼 \r\n으로 잇는다 */
    private static String elevenLines(int lettersPerLine) {
        return String.join("\r\n", java.util.Collections.nCopies(11, "가".repeat(lettersPerLine)));
    }

    @Test // given 화면 기준 1000글자(글자 990 + 줄바꿈 10) / when 저장 / then 저장되고 DB엔 \n 1000글자
    void 화면_기준_1000글자는_줄바꿈이_있어도_저장된다() throws Exception {
        String content = elevenLines(90);                       // 990 + \r\n 10개
        int screen = content.replace("\r\n", "\n").length();    // 사용자가 보는 글자 수
        assertThat(screen).isEqualTo(1000);

        String result = submit(content);
        String saved = savedContent();
        System.out.println("[측정] 보낸 길이 " + content.length() + " (화면 " + screen + ") → " + result
                + ", DB 길이 " + saved.length() + ", \\r 포함 = " + saved.contains("\r"));

        assertThat(saved).isEqualTo(content.replace("\r\n", "\n"));
    }

    @Test // 경계: 화면 기준 1001글자는 거절(1000자 규칙 유지)
    void 화면_기준_1001글자는_거절된다() throws Exception {
        String content = elevenLines(90) + "가";                // 화면 1001

        String result = submit(content);
        System.out.println("[측정] 화면 1001글자 → " + result + ", DB = " + savedContent());

        assertThat(savedContent()).isEqualTo("원래 내용");
    }

    @Test // 짧은 글도 줄바꿈은 \n으로 저장 (저장 형식 통일)
    void 짧은_글의_줄바꿈도_LF로_저장된다() throws Exception {
        submit("첫 줄\r\n둘째 줄");

        assertThat(savedContent()).isEqualTo("첫 줄\n둘째 줄");
    }

    @Test // 정상 경계: 줄바꿈 없는 1000글자는 그대로 저장
    void 줄바꿈_없는_1000글자는_저장된다() throws Exception {
        submit("가".repeat(1000));

        assertThat(savedContent()).hasSize(1000);
    }

    private String submit(String content) throws Exception {
        MvcResult r = mockMvc.perform(post("/reviews/{id}/edit", reviewId)
                        .param("content", content)
                        .with(user("writer@test.com"))
                        .with(csrf()))
                .andReturn();
        Object error = r.getFlashMap().get("error");
        return error == null ? "저장(" + r.getResponse().getRedirectedUrl() + ")" : "거절: " + error;
    }

    private String savedContent() {
        return jdbcTemplate.queryForObject("select content from review where id = ?", String.class, reviewId);
    }
}
