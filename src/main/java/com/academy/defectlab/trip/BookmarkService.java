package com.academy.defectlab.trip;

import com.academy.defectlab.member.Member;
import com.academy.defectlab.member.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookmarkService {

    private final BookmarkRepository bookmarkRepository;
    private final PlaceRepository placeRepository;
    private final MemberRepository memberRepository;

    @Transactional
    public void bookmark(Long placeId, Long memberId) {
        // TripController.bookmark()나 테스트(Mission7_BookmarkConcurrencyTest)에서 호출
        if (bookmarkRepository.existsByMemberIdAndPlaceId(memberId, placeId)) {
            throw new IllegalStateException("이미 북마크한 관광지입니다");
        }
        Place place = placeRepository.findById(placeId)
                .orElseThrow(() -> new PlaceNotFoundException(placeId));
        // 기존: getReferenceById는 존재 확인 없이 프록시만 만든다 → 없는 관광지면 insert 때 외래키 위반
        //       → 컨트롤러가 DataIntegrityViolationException을 '이미 북마크함'으로 안내했다
        Member member = memberRepository.getReferenceById(memberId);
        bookmarkRepository.save(new Bookmark(member, place));
    }
}
