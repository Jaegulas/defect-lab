package com.academy.defectlab.trip;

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
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 없는 관광지를 북마크하면 "이미 북마크한 관광지입니다"라는 엉뚱한 안내가 아니라 404여야 한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BookmarkMissingPlaceTest {

    static final long MISSING_ID = 999_999L;

    @Autowired MockMvc mockMvc;
    @Autowired PlaceRepository placeRepository;
    @Autowired MemberRepository memberRepository;
    @Autowired BookmarkRepository bookmarkRepository;
    @Autowired JdbcTemplate jdbcTemplate;

    Long placeId;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbcTemplate);
        memberRepository.save(new Member("trip@test.com", "x", "여행자"));
        placeId = placeRepository.save(new Place("해운대해수욕장", "해운대구")).getId();
    }

    @Test // given 없는 관광지 번호 / when 북마크 / then 404, 북마크 0개, '이미 북마크' 안내 없음
    void 없는_관광지_북마크는_404이고_엉뚱한_안내가_없다() throws Exception {
        MvcResult r = mockMvc.perform(post("/places/{id}/bookmark", MISSING_ID)
                .with(user("trip@test.com")).with(csrf())).andReturn();
        Object message = r.getFlashMap().get("message");
        System.out.println("[측정] POST /places/" + MISSING_ID + "/bookmark → " + r.getResponse().getStatus()
                + ", 안내 = " + message + ", 북마크 행 = " + bookmarkRepository.count());

        assertThat(r.getResponse().getStatus()).isEqualTo(404);
        assertThat(message).isNull();
        assertThat(bookmarkRepository.count()).isZero();
    }

    @Test // 정상: 있는 관광지 북마크 → 리다이렉트 + '북마크했습니다'
    void 있는_관광지는_북마크된다() throws Exception {
        MvcResult r = mockMvc.perform(post("/places/{id}/bookmark", placeId)
                .with(user("trip@test.com")).with(csrf())).andReturn();

        assertThat(r.getResponse().getStatus()).isEqualTo(302);
        assertThat(r.getFlashMap().get("message")).isEqualTo("북마크했습니다");
        assertThat(bookmarkRepository.count()).isEqualTo(1);
    }

    @Test // 기존 규칙 유지: 같은 관광지를 두 번 북마크하면 '이미 북마크한 관광지입니다'
    void 두_번_북마크하면_이미_북마크_안내다() throws Exception {
        mockMvc.perform(post("/places/{id}/bookmark", placeId).with(user("trip@test.com")).with(csrf()));
        MvcResult r = mockMvc.perform(post("/places/{id}/bookmark", placeId)
                .with(user("trip@test.com")).with(csrf())).andReturn();

        assertThat(r.getFlashMap().get("message")).isEqualTo("이미 북마크한 관광지입니다");
        assertThat(bookmarkRepository.count()).isEqualTo(1);
    }
}
