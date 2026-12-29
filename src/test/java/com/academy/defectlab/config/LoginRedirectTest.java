package com.academy.defectlab.config;

import com.academy.defectlab.DbCleaner;
import com.academy.defectlab.member.Member;
import com.academy.defectlab.member.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.util.UriComponentsBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 로그인하지 않은 채 특정 화면(예: 고객 목록)을 열면 로그인 화면으로 간다.
 * 로그인에 성공하면 "원래 가려던 화면"으로 돌아가야 한다. 처음부터 로그인 화면으로 왔다면 맛집 목록(/stores)으로 간다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class LoginRedirectTest {

    @Autowired MockMvc mockMvc;
    @Autowired MemberRepository memberRepository;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbcTemplate);
        // 실제 로그인 필터를 거치므로 비밀번호를 BCrypt로 저장한다 (테스트 전용 값)
        memberRepository.save(new Member("user1@test.com", passwordEncoder.encode("1234"), "사용자1"));
    }

    @Test // given 로그인 없이 GET /customers → 로그인 화면 / when 로그인 성공 / then /customers로 돌아간다
    void 로그인_후_원래_가려던_화면으로_돌아간다() throws Exception {
        // given: 보호된 화면에 먼저 들어가면 302 /login. 이때 세션에 원래 요청(SavedRequest)이 저장된다
        MvcResult first = mockMvc.perform(get("/customers")).andReturn();
        MockHttpSession session = (MockHttpSession) first.getRequest().getSession(false);
        System.out.println("[측정] GET /customers(비로그인) → " + first.getResponse().getStatus()
                + " " + first.getResponse().getRedirectedUrl());

        // when: 같은 세션으로 로그인
        String target = login(session);

        // then
        assertThat(pathOf(target)).isEqualTo("/customers");
    }

    @Test // 정상 경계: 처음부터 로그인 화면으로 왔으면 기본 화면 /stores
    void 바로_로그인하면_맛집_목록으로_간다() throws Exception {
        String target = login(new MockHttpSession());

        assertThat(pathOf(target)).isEqualTo("/stores");
    }

    @Test // 안전 경계: 원래 요청이 POST(찜)였다면 로그인 후 그 POST를 다시 보내지 않고 /stores로 간다
    void 원래_요청이_POST면_다시_보내지_않고_맛집_목록으로_간다() throws Exception {
        MvcResult first = mockMvc.perform(post("/stores/1/zzim").with(csrf())).andReturn();
        MockHttpSession session = (MockHttpSession) first.getRequest().getSession(false);
        System.out.println("[측정] POST /stores/1/zzim(비로그인) → " + first.getResponse().getStatus()
                + " " + first.getResponse().getRedirectedUrl());

        String target = login(session == null ? new MockHttpSession() : session);

        assertThat(pathOf(target)).isEqualTo("/stores");
    }

    private String login(MockHttpSession session) throws Exception {
        MvcResult result = mockMvc.perform(post("/login").session(session).with(csrf())
                        .param("username", "user1@test.com")
                        .param("password", "1234"))
                .andReturn();
        String target = result.getResponse().getRedirectedUrl();
        System.out.println("[측정] 로그인 성공 후 이동 → " + result.getResponse().getStatus() + " " + target);
        return target;
    }

    /** http://localhost/customers?continue 같은 주소에서 경로(/customers)만 꺼낸다 */
    private static String pathOf(String url) {
        return UriComponentsBuilder.fromUriString(url).build().getPath();
    }
}
