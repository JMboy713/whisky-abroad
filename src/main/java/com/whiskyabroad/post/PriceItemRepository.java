package com.whiskyabroad.post;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PriceItemRepository extends JpaRepository<PriceItem, Long> {

	@EntityGraph(attributePaths = {"post", "post.store"})
	List<PriceItem> findBySearchKeyContainingOrderByPost_VisitedOnDescIdDesc(String searchKey);
}
