package com.academy.defectlab.review;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    @Query("select r from Review r join fetch r.writer where r.store.id = :storeId order by r.id desc")
    List<Review> findByStoreIdOrderByIdDesc(@Param("storeId") Long storeId);
    // join fetch r.writer: 화면에 필요한 작성자 닉네임을 리뷰와 함께 SQL 1번으로 가져온다
    // 맛집은 id만 쓰므로(r.getStore().getId()) 가져오지 않는다 → LAZY 프록시의 id는 조회 없이 꺼낼 수 있다

    Optional<Review> findByIdAndWriterId(Long id, Long writerId);
    // review.id = ? and review.member_id = ? → 내가 쓴 리뷰일 때만 결과가 있다 (수정 권한 확인용)
}
