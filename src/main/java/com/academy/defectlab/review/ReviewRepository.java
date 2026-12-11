package com.academy.defectlab.review;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByStoreIdOrderByIdDesc(Long storeId);
    // select ... from review where store_id = ? order by id desc

    Optional<Review> findByIdAndWriterId(Long id, Long writerId);
    // review.id = ? and review.member_id = ? → 내가 쓴 리뷰일 때만 결과가 있다 (수정 권한 확인용)
}
