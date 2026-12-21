package com.academy.defectlab.review;

import com.academy.defectlab.member.Member;
import com.academy.defectlab.store.Store;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "review")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 1000)
    private String content;

    private int rating;

    @ManyToOne(fetch = FetchType.LAZY)
    // 기존: fetch 생략 → @ManyToOne 기본값 EAGER. 리뷰를 조회할 때마다 맛집·작성자를 따로 select했다
    @JoinColumn(name = "store_id")
    // review 테이블의 store_id 컬럼이 외래키. 이 필드가 연관관계의 주인
    private Store store;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member writer;

    public Review(Store store, Member writer, String content, int rating) {
        this.store = store;
        this.writer = writer;
        this.content = content;
        this.rating = rating;
    }

    private static final int MAX_CONTENT_LENGTH = 1000; // @Column(length = 1000)과 같은 값

    public void edit(String content) {
        // 빈 내용·1000자 초과는 DB까지 가기 전에 입력 검증으로 거절한다
        // (초과분을 그대로 두면 커밋 시점에 MySQL이 DataIntegrityViolationException → 500)
        String trimmed = content == null ? "" : content.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("리뷰 내용을 입력해 주세요");
        }
        if (trimmed.length() > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("리뷰는 " + MAX_CONTENT_LENGTH + "자까지 쓸 수 있습니다");
        }
        this.content = trimmed;
        // 커밋 시점에 변경 감지로 update review set content=? 실행
    }
}
