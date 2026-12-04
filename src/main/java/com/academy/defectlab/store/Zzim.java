package com.academy.defectlab.store;

import com.academy.defectlab.member.Member;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "zzim",
        uniqueConstraints = @UniqueConstraint(name = "uk_zzim_member_store", columnNames = {"member_id", "store_id"}))
// 같은 회원·같은 맛집 조합이 두 번 저장되면 MySQL이 거부한다
// 스프링은 이 오류를 DataIntegrityViolationException으로 바꿔 던진다
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Zzim {
// 어떤 회원이 어떤 맛집을 찜했는지 한 줄씩 저장

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    // zzim 테이블의 member_id 컬럼이 외래키
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id")
    private Store store;

    public Zzim(Member member, Store store) {
        this.member = member;
        this.store = store;
    }
}
