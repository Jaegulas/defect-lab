package com.academy.defectlab.store;

import com.academy.defectlab.member.Member;
import com.academy.defectlab.member.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
// 이 클래스의 public 메서드가 호출되면 StoreService 대신 주입된 CGLIB 프록시 객체가
// TransactionInterceptor를 거쳐 JpaTransactionManager에게 읽기 전용 트랜잭션 시작을 요청한다
public class StoreService {

    private final StoreRepository storeRepository;
    private final ZzimRepository zzimRepository;
    private final MemberRepository memberRepository;

    public List<StoreListDto> findStoreList() {
        // StoreController.list()에서 호출 → 결과를 컨트롤러로 리턴

        return storeRepository.findStoreList();
        // 맛집마다 reviews를 꺼내지 않고, 리뷰 수까지 집계한 SQL 1번으로 끝낸다
    }

    public Store findStore(Long storeId) {
        return storeRepository.findById(storeId)
                .orElseThrow(() -> new IllegalArgumentException("맛집이 없습니다"));
    }

    @Transactional
    // 쓰기 작업이므로 readOnly가 아닌 트랜잭션으로 덮어쓴다
    public void zzim(Long storeId, Long memberId) {
        // StoreController.zzim()에서 호출
        if (zzimRepository.existsByMemberIdAndStoreId(memberId, storeId)) {
            throw new IllegalStateException("이미 찜한 맛집입니다");
        }
        if (storeRepository.increaseZzimCount(storeId) == 0) {
            throw new IllegalArgumentException("맛집이 없습니다");
        }
        // 찜 수 +1을 먼저 실행한다. 이 update가 store 행을 잠그므로 같은 맛집의 찜 요청은 여기서 한 줄로 선다
        Store store = storeRepository.getReferenceById(storeId);
        Member member = memberRepository.getReferenceById(memberId);
        // getReferenceById: select 없이 id만 가진 프록시 객체를 만든다 (외래키 저장용)
        zzimRepository.save(new Zzim(member, store));
        // 같은 회원이 이미 찜했다면 유니크 제약 위반 → DataIntegrityViolationException
        // 예외가 나가면 트랜잭션 전체가 롤백되어 위의 +1도 함께 취소된다
    }
}
