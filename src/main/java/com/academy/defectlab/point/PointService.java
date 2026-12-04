package com.academy.defectlab.point;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PointService {

    private final CustomerRepository customerRepository;

    @Transactional
    public void use(Long customerId, int amount) {
        // 매장 화면이나 테스트(PointConcurrencyTest)에서 호출
        // findById는 잠금 없이 읽어서, 동시 요청들이 같은 잔액을 읽고 서로의 차감을 덮어썼다(갱신 손실).
        // 행 잠금(select ... for update)으로 읽어 차감이 한 건씩 순서대로 반영되게 한다.
        Customer customer = customerRepository.findByIdForUpdate(customerId)
                .orElseThrow(() -> new IllegalArgumentException("고객이 없습니다"));
        customer.usePoint(amount);
    }
}
