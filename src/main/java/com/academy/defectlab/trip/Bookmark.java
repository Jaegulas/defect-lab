package com.academy.defectlab.trip;

import com.academy.defectlab.member.Member;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "bookmark",
        uniqueConstraints = @UniqueConstraint(name = "uk_bookmark_member_place", columnNames = {"member_id", "place_id"}))
// 같은 회원·같은 관광지 조합은 DB가 한 번만 받아 준다 (Zzim과 같은 방식)
// existsBy... 확인만으로는 동시 요청이 모두 "없음"을 보고 함께 저장할 수 있어서, 마지막 방어선을 DB에 둔다
// 중복이면 스프링이 DataIntegrityViolationException으로 바꿔 던지고, TripController가 "이미 북마크" 안내로 처리한다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Bookmark {
// 어떤 회원이 어떤 관광지를 북마크했는지 한 줄씩 저장

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id")
    private Place place;

    public Bookmark(Member member, Place place) {
        this.member = member;
        this.place = place;
    }
}
