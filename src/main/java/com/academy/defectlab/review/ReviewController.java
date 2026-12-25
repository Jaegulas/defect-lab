package com.academy.defectlab.review;

import com.academy.defectlab.member.MemberService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;
    private final MemberService memberService;

    @GetMapping("/reviews/{id}/edit")
    public String editForm(@PathVariable Long id,
                           @AuthenticationPrincipal UserDetails user,
                           Model model) {
        Long loginMemberId = memberService.idOf(user.getUsername());
        model.addAttribute("review", reviewService.findForEdit(id, loginMemberId));
        // "review"라는 이름으로 ReviewView를 담는다 → reviews/edit.html의 ${review}
        return "reviews/edit";
    }

    @PostMapping("/reviews/{id}/edit")
    public String edit(@PathVariable Long id,
                       @RequestParam String content,
                       @AuthenticationPrincipal UserDetails user,
                       RedirectAttributes redirectAttributes) {
        // @RequestParam: 폼의 name="content" 값을 RequestParamMethodArgumentResolver 객체가 꺼내 넣는다
        Long loginMemberId = memberService.idOf(user.getUsername());
        try {
            Long storeId = reviewService.edit(id, loginMemberId, content);
            return "redirect:/stores/" + storeId;
        } catch (IllegalArgumentException e) {
            // 기존: Review.edit()의 입력 검증 예외(공백, 1000자 초과)를 받지 않아 그대로 밖으로 나갔다 → 오류 화면
            // 사용자가 고칠 수 있는 입력 실수이므로 수정 화면으로 돌려보내고 이유를 한 번만(flash) 보여 준다
            // 트랜잭션은 ReviewService.edit()에서 이미 롤백됐으므로 DB의 원래 내용은 그대로다
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            redirectAttributes.addFlashAttribute("content", content);
            // 사용자가 방금 친 내용도 한 번만 넘긴다 → 수정 화면 입력 칸에 그대로 채워 긴 글을 다시 쓰지 않게 한다
            // (기존: error만 넘겨서 입력 칸에는 DB의 원래 내용이 다시 채워졌다)
            return "redirect:/reviews/" + id + "/edit";
        }
    }
}
