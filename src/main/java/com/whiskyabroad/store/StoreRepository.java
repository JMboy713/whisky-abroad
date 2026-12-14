package com.whiskyabroad.store;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface StoreRepository extends JpaRepository<Store, Long> {

	/** 같은 도도부현에서 가장 가까운 매장. 직접 등록한 매장의 시·구를 추정할 때 쓴다. */
	@Query("""
			select s from Store s where s.prefecture = :prefecture and s.city is not null
			order by (s.lat - :lat) * (s.lat - :lat) + (s.lng - :lng) * (s.lng - :lng) limit 1""")
	Optional<Store> findNearest(int prefecture, double lat, double lng);
}
