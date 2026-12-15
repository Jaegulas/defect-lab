package com.academy.defectlab.trip;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiCourseService {

    private final AiPlanner aiPlanner;
    private final PlaceRepository placeRepository;

    public List<PlaceView> recommend(String request) {
        // TripController.aiCourse()에서 호출 → AI가 고른 관광지 목록을 리턴
        List<Long> aiIds = aiPlanner.recommendPlaceIds(request);
        if (aiIds == null) {
            // AI 응답 해석에 실패하면 목록 자체가 null일 수 있다 → 화면은 '추천 없음'으로 보여 준다
            return List.of();
        }
        List<Long> ids = aiIds.stream()
                .filter(Objects::nonNull)
                .toList();
        // null 번호만 버린다. 같은 관광지 반복(해운대 → 광안리 → 해운대)은 왕복 코스라 그대로 둔다
        if (ids.isEmpty()) {
            return List.of();
        }

        Map<Long, PlaceView> placesById = new HashMap<>();
        for (Place place : placeRepository.findAllById(ids)) {
            placesById.put(place.getId(), new PlaceView(place.getId(), place.getName(), place.getArea()));
        }
        return ids.stream()
                .map(placesById::get)
                .filter(Objects::nonNull)
                .toList();
    }
}
