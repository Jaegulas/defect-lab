package com.academy.defectlab.review;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewService {

    private final ReviewRepository reviewRepository;

    public List<ReviewView> findReviews(Long storeId) {
        // StoreController.detail()에서 호출 → 맛집 상세 화면의 리뷰 목록
        return reviewRepository.findByStoreIdOrderByIdDesc(storeId).stream()
                .map(this::toView)
                .toList();
    }

    public ReviewView findForEdit(Long reviewId, Long loginMemberId) {
        // ReviewController.editForm()에서 호출 → 수정 화면에 보여 줄 리뷰
        return toView(getMyReview(reviewId, loginMemberId));
        // 기존: 작성자 확인 없이 id로만 조회 → loginMemberId를 받기만 하고 쓰지 않아 남의 리뷰 수정 화면도 열렸다
    }

    @Transactional
    public Long edit(Long reviewId, Long loginMemberId, String content) {
        // ReviewController.edit()에서 호출. 수정 후 맛집 id를 리턴해 컨트롤러가 상세 화면으로 리다이렉트
        Review review = getMyReview(reviewId, loginMemberId);
        // 기존: 작성자 확인 없이 id로만 조회 → 주소의 리뷰 번호만 바꾸면 남의 리뷰 내용이 바뀌었다(IDOR)
        review.edit(content);
        return review.getStore().getId();
    }

    private Review getMyReview(Long reviewId, Long loginMemberId) {
        return reviewRepository.findByIdAndWriterId(reviewId, loginMemberId)
                .orElseThrow(() -> new AccessDeniedException("수정 권한이 없는 리뷰입니다"));
        // 조회 조건에 '내가 쓴 리뷰'를 넣는다. 남의 리뷰와 없는 리뷰를 똑같이 403으로 막는다
        // (나누면 그 번호의 리뷰가 존재하는지 알려 주게 된다)
        // 수정 화면(GET)과 저장(POST)이 같은 메서드를 써서 한쪽만 막히는 실수를 없앤다
    }

    private ReviewView toView(Review r) {
        return new ReviewView(r.getId(), r.getStore().getId(), r.getWriter().getId(),
                r.getWriter().getNickname(), r.getContent(), r.getRating());
    }
}
