package com.academy.defectlab.crm;

import com.academy.defectlab.point.Customer;
import com.academy.defectlab.point.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customerRepository;

    public List<CustomerView> findMyCustomers(Long ownerId) {
        // CustomerController.list()에서 호출 → 로그인한 사장님 매장의 고객만 조회
        return customerRepository.findByShopOwnerIdOrderByIdAsc(ownerId).stream()
                .map(this::toView)
                .toList();
    }

    public CustomerView findCustomer(Long customerId, Long ownerId) {
        // CustomerController.detail()에서 호출 → 고객 한 명 상세
        Customer customer = customerRepository.findByIdAndShopOwnerId(customerId, ownerId)
                .orElseThrow(() -> new AccessDeniedException("조회 권한이 없는 고객입니다"));
        // 기존: findById(customerId)만 하고 ownerId는 받기만 했다 → 주소의 번호만 바꾸면 남의 매장 고객이 보였다(IDOR)
        // 조회 조건에 '내 매장' 을 넣어서, 남의 매장 고객과 없는 고객을 똑같이 403으로 막는다
        // (404와 403을 나누면 "그 번호의 고객이 존재한다"는 정보가 새어 나간다)
        // AccessDeniedException은 Spring Security의 ExceptionTranslationFilter가 받아 403 응답으로 바꾼다
        return toView(customer);
    }

    private CustomerView toView(Customer c) {
        return new CustomerView(c.getId(), c.getName(), PhoneMasker.mask(c.getPhone()), c.getPoint(), c.getShop().getName());
        // 전화번호는 화면용 DTO에 담기 전에 가린다 → 템플릿 실수로도 원본이 나가지 않는다
        // c.getShop()은 LAZY 프록시. getName()을 부를 때 Hibernate가 shop을 조회한다
    }
}
