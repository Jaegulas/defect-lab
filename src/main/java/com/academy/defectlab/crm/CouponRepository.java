package com.academy.defectlab.crm;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CouponRepository extends JpaRepository<Coupon, Long> {

    @Modifying(clearAutomatically = true)
    // @Modifying: select가 아니라 update 쿼리라는 표시
    // clearAutomatically: 실행 후 1차 캐시를 비워 옛 used 값을 가진 Coupon 객체가 쓰이지 않게 한다
    @Query("update Coupon c set c.used = true where c.id = :id and c.used = false")
        // 자바에서 읽고 검사하지 않는다. MySQL이 행을 잠근 상태에서 'used = false'를 확인하고 바꾸므로
        // 동시에 10건이 와도 조건을 만족하는 건 맨 처음 1건뿐이다
    int markUsedIfUnused(@Param("id") Long id);
    // 리턴값 = 바뀐 행 수. 1이면 이번 요청이 사용 성공, 0이면 이미 사용했거나 없는 쿠폰
}
