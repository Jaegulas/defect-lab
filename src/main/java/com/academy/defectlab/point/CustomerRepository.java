package com.academy.defectlab.point;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    @Query("select c from Customer c join fetch c.shop s where s.owner.id = :ownerId order by c.id asc")
    List<Customer> findByShopOwnerIdOrderByIdAsc(@Param("ownerId") Long ownerId);
    // 기존: 메서드 이름 쿼리 → shop과 join 하지만 '조건용'일 뿐 shop을 가져오지 않았다
    //       → 화면에서 매장 이름(c.getShop().getName())을 꺼낼 때 매장마다 select가 1번씩 더 나갔다 (매장 3곳 → SQL 4번)
    // join fetch: 같은 join으로 shop까지 함께 읽어 SQL 1번. 고객 1명당 매장은 1곳(@ManyToOne)이라 행 수가 늘지 않는다

    Optional<Customer> findByIdAndShopOwnerId(Long id, Long ownerId);
    // customer.id = ? and customer.shop.owner.id = ? → 내 매장 고객일 때만 결과가 있다 (고객 상세 권한 확인용)

    // 포인트 차감 전용 조회: select ... for update 로 해당 고객 행에 쓰기 잠금을 건다.
    // 같은 고객을 동시에 차감하려는 다른 트랜잭션은 앞 트랜잭션이 커밋할 때까지 기다린 뒤 최신 포인트를 읽는다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Customer c where c.id = :id")
    Optional<Customer> findByIdForUpdate(@Param("id") Long id);
}
