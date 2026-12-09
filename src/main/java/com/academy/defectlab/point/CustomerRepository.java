package com.academy.defectlab.point;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    List<Customer> findByShopOwnerIdOrderByIdAsc(Long ownerId);
    // 메서드 이름을 PartTreeJpaQuery 객체가 해석 → customer.shop.owner.id = ? 조건으로 shop과 join 해서 조회

    Optional<Customer> findByIdAndShopOwnerId(Long id, Long ownerId);
    // customer.id = ? and customer.shop.owner.id = ? → 내 매장 고객일 때만 결과가 있다 (고객 상세 권한 확인용)

    // 포인트 차감 전용 조회: select ... for update 로 해당 고객 행에 쓰기 잠금을 건다.
    // 같은 고객을 동시에 차감하려는 다른 트랜잭션은 앞 트랜잭션이 커밋할 때까지 기다린 뒤 최신 포인트를 읽는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Customer c where c.id = :id")
    Optional<Customer> findByIdForUpdate(@Param("id") Long id);
}
