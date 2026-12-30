package com.academy.defectlab.trip;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * AI 응답은 믿을 수 없는 외부 입력이다. "1일 코스"인데 AI가 관광지 번호를 수천 개 돌려줘도
 * 화면에는 최대 10곳만 보여 주고, DB에도 최대 10개 번호만 묻는다.
 */
class AiCourseSizeLimitTest {

    static final int MAX_STOPS = 10; // AiCourseService.MAX_STOPS와 같은 값

    private final PlaceRepository places = mock(PlaceRepository.class);

    @SuppressWarnings("unchecked")
    private final ArgumentCaptor<Iterable<Long>> idsCaptor = ArgumentCaptor.forClass(Iterable.class);

    @Test // given AI가 번호 5000개 / when 추천 / then 화면 10곳, DB 조회 번호도 10개
    void AI가_번호를_수천_개_돌려줘도_10곳까지만_조회하고_보여_준다() {
        List<Long> aiIds = LongStream.rangeClosed(1, 5000).boxed().toList();

        List<PlaceView> course = recommend(aiIds);
        int asked = askedIdCount();
        System.out.println("[측정] AI 번호 5000개 → DB 조회 번호 " + asked + "개, 화면 " + course.size() + "곳");

        assertThat(asked).isLessThanOrEqualTo(MAX_STOPS);
        assertThat(course).hasSize(MAX_STOPS);
    }

    @Test // 경계: 11개면 앞에서부터 10곳(AI가 정한 순서 유지)
    void 열한_개면_앞의_10곳을_순서대로_보여_준다() {
        List<Long> aiIds = LongStream.rangeClosed(1, 11).boxed().toList();

        List<PlaceView> course = recommend(aiIds);
        System.out.println("[측정] AI 번호 11개 → 화면 " + course.size() + "곳");

        assertThat(course).extracting(PlaceView::id)
                .containsExactlyElementsOf(LongStream.rangeClosed(1, 10).boxed().toList());
    }

    @Test // 정상 경계: 딱 10개는 그대로 10곳
    void 딱_10개는_그대로_보여_준다() {
        List<PlaceView> course = recommend(LongStream.rangeClosed(1, 10).boxed().toList());

        assertThat(course).hasSize(10);
    }

    @Test // 정상 경계: 왕복 코스(같은 곳 반복)는 상한 안이면 그대로
    void 상한_안의_왕복_코스는_그대로다() {
        List<PlaceView> course = recommend(List.of(7L, 3L, 7L));

        assertThat(course).extracting(PlaceView::id).containsExactly(7L, 3L, 7L);
    }

    /** 요청받은 번호마다 같은 번호의 관광지가 DB에 있다고 가정한다 */
    private List<PlaceView> recommend(List<Long> aiIds) {
        when(places.findAllById(any())).thenAnswer(inv -> {
            List<Place> found = new ArrayList<>();
            for (Long id : inv.<Iterable<Long>>getArgument(0)) {
                Place p = mock(Place.class);
                when(p.getId()).thenReturn(id);
                when(p.getName()).thenReturn("관광지" + id);
                when(p.getArea()).thenReturn("부산");
                found.add(p);
            }
            return found;
        });
        return new AiCourseService(request -> aiIds, places).recommend("부산 1일 바다 코스");
    }

    private int askedIdCount() {
        verify(places).findAllById(idsCaptor.capture());
        int n = 0;
        for (Long ignored : idsCaptor.getValue()) n++;
        return n;
    }
}
