package com.academy.defectlab.crm;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CouponService {

    private final CouponRepository couponRepository;

    @Transactional
    public void use(Long couponId) {
        // 매장 화면이나 테스트(Mission5_CouponConcurrencyTest)에서 호출
        if (couponRepository.markUsedIfUnused(couponId) == 1) {
            return;
        }
        // 조건부 UPDATE 한 번으로 "검사 + 사용 처리"를 끝낸다 (기존: findById로 읽고 메모리에서 검사 → 동시 요청이 모두 통과)
        // 바뀐 행이 0이면 실패 이유만 구분한다
        if (!couponRepository.existsById(couponId)) {
            throw new IllegalArgumentException("쿠폰이 없습니다");
        }
        throw new IllegalStateException("이미 사용한 쿠폰입니다");
    }
}
