package com.academy.defectlab.crm;

import com.academy.defectlab.DbCleaner;
import com.academy.defectlab.member.Member;
import com.academy.defectlab.member.MemberRepository;
import com.academy.defectlab.point.Customer;
import com.academy.defectlab.point.CustomerRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 고객 목록은 '내 매장' 조건 때문에 shop과 join 하지만, 그 join은 조건용일 뿐 shop을 가져오지 않는다.
 * 화면에서 매장 이름(c.getShop().getName())을 꺼낼 때 매장마다 select가 더 나가는지 센다.
 */
@SpringBootTest
class CustomerListQueryCountTest {

    @Autowired CustomerService customerService;
    @Autowired CustomerRepository customerRepository;
    @Autowired ShopRepository shopRepository;
    @Autowired MemberRepository memberRepository;
    @Autowired EntityManagerFactory emf;
    @Autowired JdbcTemplate jdbcTemplate;

    Long ownerId;
    Long otherOwnerId;

    @BeforeEach
    void setUp() {
        DbCleaner.clean(jdbcTemplate);
        Member owner = memberRepository.save(new Member("owner@test.com", "x", "사장님"));
        Member other = memberRepository.save(new Member("other@test.com", "x", "옆집 사장님"));
        ownerId = owner.getId();
        otherOwnerId = other.getId();
        // 사장님 한 명이 매장 3곳을 운영, 매장마다 고객 10명
        for (String name : List.of("서면점", "해운대점", "광안리점")) {
            Shop shop = shopRepository.save(new Shop(name, owner));
            for (int i = 1; i <= 10; i++) {
                customerRepository.save(new Customer(shop, name + "손님" + i, String.format("010-1000-%04d", i), 1000));
            }
        }
        Shop otherShop = shopRepository.save(new Shop("옆집", other));
        customerRepository.save(new Customer(otherShop, "옆집손님", "010-9999-0001", 500));
    }

    private <T> long countSql(Supplier<T> action, T[] holder) {
        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();
        holder[0] = action.get();
        // 지연 로딩으로 엔티티를 하나씩 따로 가져온 횟수(여기서는 매장 Shop)
        System.out.println("[측정] 지연 로딩 엔티티 조회 수 = " + stats.getEntityFetchCount());
        return stats.getPrepareStatementCount();
    }

    @Test // given 매장 3곳·고객 30명 / when 고객 목록 / then SQL 1번, 매장 이름 포함
    void 매장이_3곳이어도_고객_목록은_SQL_1번이다() {
        @SuppressWarnings("unchecked") List<CustomerView>[] holder = new List[1];
        long sql = countSql(() -> customerService.findMyCustomers(ownerId), holder);
        System.out.println("[측정] 매장 3곳·고객 30명 → SQL = " + sql);

        assertThat(holder[0]).hasSize(30);
        assertThat(holder[0]).extracting(CustomerView::shopName).containsOnly("서면점", "해운대점", "광안리점");
        assertThat(sql).isEqualTo(1L);
    }

    @Test // 정렬·권한 유지: id 오름차순, 옆집 고객 제외, 전화번호 가림
    void 목록은_id순이고_내_매장_고객만_가려진_번호로_나온다() {
        List<CustomerView> list = customerService.findMyCustomers(ownerId);

        assertThat(list).extracting(CustomerView::id).isSorted();
        assertThat(list).extracting(CustomerView::name).doesNotContain("옆집손님");
        assertThat(list).extracting(CustomerView::phone).allMatch(p -> p.contains("*"));
    }

    @Test // 고객이 없는 사장님 → 빈 목록, SQL 1번
    void 고객이_없으면_빈_목록이다() {
        Member nobody = memberRepository.save(new Member("new@test.com", "x", "새 사장님"));
        @SuppressWarnings("unchecked") List<CustomerView>[] holder = new List[1];
        long sql = countSql(() -> customerService.findMyCustomers(nobody.getId()), holder);

        assertThat(holder[0]).isEmpty();
        assertThat(sql).isEqualTo(1L);
    }
}
