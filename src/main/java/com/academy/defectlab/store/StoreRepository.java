package com.academy.defectlab.store;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StoreRepository extends JpaRepository<Store, Long> {

    @Query("""
            select new com.academy.defectlab.store.StoreListDto(s.id, s.name, s.area, s.zzimCount, count(r))
            from Store s left join s.reviews r
            group by s.id, s.name, s.area, s.zzimCount
            order by s.id
            """)
        // select new: 엔티티가 아니라 StoreListDto 생성자를 바로 호출해 목록 화면에 필요한 값만 담는다
        // left join + count(r): 리뷰가 없는 맛집도 0으로 나오고, 리뷰 수는 MySQL이 한 번에 센다 → SQL 1번
    List<StoreListDto> findStoreList();

    @Modifying(clearAutomatically = true)
    // @Modifying: select가 아니라 update 쿼리라는 표시
    // clearAutomatically: 실행 후 EntityManager의 1차 캐시를 비워 옛 zzimCount를 가진 Store 객체가 쓰이지 않게 한다
    @Query("update Store s set s.zzimCount = s.zzimCount + 1 where s.id = :id")
        // 자바에서 읽고 더하지 않는다. MySQL이 행을 잠근 상태에서 +1을 계산하므로 동시에 와도 하나씩 차례로 더해진다
    int increaseZzimCount(@Param("id") Long id);
    // 리턴값 = 바뀐 행 수. 0이면 그 id의 맛집이 없다
    }
