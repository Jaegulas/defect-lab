package com.academy.defectlab.store;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
// 이 예외가 컨트롤러 밖으로 나가면 ResponseStatusExceptionResolver가 404로 바꿔 응답한다
// (기존: IllegalArgumentException → 처리기가 없어 서버 오류 500)
public class StoreNotFoundException extends RuntimeException {

    public StoreNotFoundException(Long storeId) {
        super("맛집이 없습니다: " + storeId);
    }
}
