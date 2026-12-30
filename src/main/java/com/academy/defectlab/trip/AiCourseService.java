package com.academy.defectlab.trip;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
// 클래스 단위 @Transactional을 두지 않는다 (기존: readOnly 트랜잭션 안에서 AI를 호출 → AI를 기다리는 동안 DB 커넥션을 붙잡았다)
// AI 호출은 트랜잭션 밖에서 하고, DB 조회(findAllById)는 SimpleJpaRepository의 자체 읽기 전용 트랜잭션에서 짧게 끝난다
public class AiCourseService {

    // 1일 코스로 보여 줄 최대 관광지 수. AI 응답은 믿을 수 없는 외부 입력이라 개수에 상한을 둔다
    // (10은 "하루에 둘러볼 수 있는 곳" 기준으로 정한 실습용 값이다)
    static final int MAX_STOPS = 10;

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
                .limit(MAX_STOPS) // AI가 수천 개를 돌려줘도 앞에서부터 10개만 쓴다 → DB IN 조건도 최대 10개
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
