package com.academy.defectlab.trip;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
// 컨트롤러 밖으로 나가면 ResponseStatusExceptionResolver가 404로 응답한다 (12-18 StoreNotFoundException과 같은 방식)
public class PlaceNotFoundException extends RuntimeException {

    public PlaceNotFoundException(Long placeId) {
        super("관광지가 없습니다: " + placeId);
    }
}
