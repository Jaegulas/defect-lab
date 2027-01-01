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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * 리뷰는 줄바꿈을 \n으로 저장한다(12-31). HTML은 기본으로 줄바꿈을 공백 하나로 합쳐 보여 주므로,
 * 맛집 상세 화면의 리뷰 내용 칸은 줄바꿈을 그대로 보여 주는 white-space: pre-line 이어야 한다.
 * 이스케이프(th:text, 12-11 XSS 수정)는 그대로 유지돼야 한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ReviewLineBreakDisplayTest {

    @Autowired MockMvc mockMvc;
    @Autowired MemberRepository memberRepository;
    @Autowired StoreRepository storeRepository;
    @Autowired ReviewRepository reviewRepository;
    @Autowired JdbcTemplate jdbcTemplate;

    Long storeId;
    Member writer;
    Store store;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbcTemplate);
        writer = memberRepository.save(new Member("writer@test.com", "x", "작성자"));
        store = storeRepository.save(new Store("줄바꿈 맛집", "중구"));
        storeId = store.getId();
    }

    @Test // given 세 줄 리뷰 / when 맛집 상세 / then 내용 칸이 줄바꿈을 보여 주는 pre-line
    void 여러_줄_리뷰는_줄바꿈이_보이게_출력된다() throws Exception {
        reviewRepository.save(new Review(store, writer, "국물이 진해요\n면은 보통\n다음엔 만두도", 4));

        String attrs = contentDivAttrs(detailHtml(), "국물이 진해요\n면은 보통\n다음엔 만두도");  // 줄바꿈이 HTML 소스에 그대로 있는 칸
        System.out.println("[측정] 리뷰 내용 칸 속성 = [" + attrs.strip() + "]");

        assertThat(attrs).contains("white-space: pre-line");                     // 화면에서도 줄이 바뀌어야 한다
    }

    @Test // 안전 경계: 줄바꿈과 태그가 함께 있어도 태그는 글자로만 출력 (XSS 방지 유지)
    void 줄바꿈이_있어도_태그는_글자로만_출력된다() throws Exception {
        reviewRepository.save(new Review(store, writer, "맛있어요\n<script>alert(1)</script>", 5));

        String html = detailHtml();

        assertThat(html).doesNotContain("<script>alert(1)</script>");
        contentDivAttrs(html, "맛있어요\n&lt;script&gt;alert(1)&lt;/script&gt;");   // 이스케이프된 글자로 들어 있어야 한다
    }

    private String detailHtml() throws Exception {
        String html = mockMvc.perform(get("/stores/{id}", storeId).with(user("writer@test.com")))
                .andReturn().getResponse().getContentAsString();
        // 브라우저 렌더링 확인용으로 HTML을 남긴다 (build 폴더, 저장소에 올라가지 않음)
        Path out = Path.of("build", "review-linebreak-detail.html");
        Files.createDirectories(out.getParent());
        Files.writeString(out, html);
        return html;
    }

    /** 안쪽 글자가 정확히 inner인 div를 찾아 그 여는 태그의 속성 부분을 돌려준다 */
    private static String contentDivAttrs(String html, String inner) {
        Matcher m = Pattern.compile("<div([^>]*)>" + Pattern.quote(inner) + "</div>").matcher(html);
        assertThat(m.find()).as("리뷰 내용 칸이 HTML에 있어야 한다: " + inner).isTrue();
        return m.group(1);
    }
}
