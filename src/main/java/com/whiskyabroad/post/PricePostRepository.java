package com.whiskyabroad.post;

import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PricePostRepository extends JpaRepository<PricePost, Long> {

	@Query("""
			select distinct p from PricePost p join fetch p.items left join fetch p.member
			where p.store.id = :storeId order by p.visitedOn desc, p.id desc""")
	List<PricePost> findByStoreNewestFirst(Long storeId);

	@Query("select distinct p.store.id from PricePost p")
	Set<Long> findStoreIdsWithPosts();
}
