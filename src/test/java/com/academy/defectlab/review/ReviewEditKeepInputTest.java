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
import org.springframework.web.servlet.FlashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 리뷰 수정이 검증에 걸려 수정 화면으로 되돌아갈 때(12-23),
 * 입력 칸에는 원래 내용이 아니라 '사용자가 방금 친 내용'이 남아 있어야 한다.
 * 그래야 1000자를 조금 넘긴 긴 글을 처음부터 다시 쓰지 않는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReviewEditKeepInputTest {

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
        Store store = storeRepository.save(new Store("보존 맛집", "중구"));
        reviewId = reviewRepository.save(new Review(store, writer, "원래 내용", 5)).getId();
    }

    /** 잘못된 내용을 제출하고, 되돌아간 수정 화면 HTML을 돌려준다 (브라우저가 redirect를 따라가는 것과 같은 흐름) */
    private String submitAndFollow(String content) throws Exception {
        MvcResult posted = mockMvc.perform(post("/reviews/{id}/edit", reviewId)
                        .param("content", content)
                        .with(user("writer@test.com"))
                        .with(csrf()))
                .andReturn();
        FlashMap flash = posted.getFlashMap();
        System.out.println("[측정] flash 키 = " + flash.keySet());
        var follow = get(posted.getResponse().getRedirectedUrl()).with(user("writer@test.com"));
        flash.forEach(follow::flashAttr);
        return mockMvc.perform(follow).andReturn().getResponse().getContentAsString();
    }

    @Test // given 1001자 글 / when 저장 실패 후 수정 화면 / then 입력 칸에 방금 친 글 그대로
    void 천자를_넘겨_되돌아가도_방금_쓴_글이_입력_칸에_남는다() throws Exception {
        String longText = "정말 맛있었어요 ".repeat(120).strip(); // 1000자를 조금 넘는 글(1079자)
        assertThat(longText.length()).isGreaterThan(1000);

        String html = submitAndFollow(longText);
        boolean kept = html.contains(longText);
        System.out.println("[측정] 1001자 이상 제출 후 입력 칸에 내 글 유지 = " + kept + ", 원래 내용 표시 = " + html.contains(">원래 내용<"));

        assertThat(kept).isTrue();
        assertThat(html).doesNotContain(">원래 내용<");
        assertThat(html).contains("1000자까지");                 // 이유 안내(12-23)는 그대로
        assertThat(reviewRepository.findById(reviewId).orElseThrow().getContent()).isEqualTo("원래 내용");
    }

    @Test // 되돌린 글도 글자로만 출력 (XSS 방지 유지)
    void 되돌린_글의_태그는_글자로만_출력된다() throws Exception {
        String html = submitAndFollow("<script>alert(1)</script>" + "가".repeat(1000));

        assertThat(html).doesNotContain("<script>alert(1)</script>");
        assertThat(html).contains("&lt;script&gt;alert(1)&lt;/script&gt;");
    }

    @Test // 처음 들어온 수정 화면은 원래 내용
    void 처음_열면_원래_내용이_보인다() throws Exception {
        String html = mockMvc.perform(get("/reviews/{id}/edit", reviewId).with(user("writer@test.com")))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains(">원래 내용<");
    }
}
