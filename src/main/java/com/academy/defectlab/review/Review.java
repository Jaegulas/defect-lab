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
        // 브라우저는 textarea 줄바꿈을 \r\n(2글자)으로 보낸다. 화면에서 보이는 대로 1글자(\n)로 맞춘 뒤 세고 저장한다
        String normalized = content == null ? "" : content.replace("\r\n", "\n").replace('\r', '\n');
        String trimmed = normalized.strip();
        if (!hasVisibleCharacter(trimmed)) {
            // 기존: trimmed.isEmpty()만 봤다 → strip()이 공백으로 보지 않는 NBSP·폭 없는 공백·한글 채움 문자만 있으면 빈 리뷰가 저장됐다
            throw new IllegalArgumentException("리뷰 내용을 입력해 주세요");
        }
        if (trimmed.codePointCount(0, trimmed.length()) > MAX_CONTENT_LENGTH) {
            // 기존: trimmed.length() → UTF-16 칸 수라 이모지 하나를 2자로 셌다 (이모지 600개 = 1200 → 거절)
            // DB의 VARCHAR(1000)(utf8mb4)은 글자(코드 포인트) 수로 세므로 같은 기준으로 맞춘다
            throw new IllegalArgumentException("리뷰는 " + MAX_CONTENT_LENGTH + "자까지 쓸 수 있습니다");
        }
        this.content = trimmed;
        // 커밋 시점에 변경 감지로 update review set content=? 실행
    }

    // 화면에 보이는 글자가 하나라도 있으면 true
    private static boolean hasVisibleCharacter(String text) {
        return text.codePoints().anyMatch(cp -> !isInvisible(cp));
    }

    // 보이지 않는 문자: 공백류(Character.isWhitespace·isSpaceChar → NBSP 포함),
    // 서식 문자(FORMAT → 폭 없는 공백 U+200B, BOM U+FEFF 등), 한글 채움 문자(ㅤ U+3164 등은 '글자' 분류라 따로 적는다)
    private static boolean isInvisible(int cp) {
        return Character.isWhitespace(cp)
                || Character.isSpaceChar(cp)
                || Character.getType(cp) == Character.FORMAT
                || cp == 0x3164 || cp == 0x115F || cp == 0x1160 || cp == 0xFFA0;
    }
}
