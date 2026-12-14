package com.whiskyabroad.post;

import com.whiskyabroad.store.Store;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 한 번의 매장 방문에서 본 가격들을 공유하는 글. */
@Entity
public class PricePost {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Store store;

	@Column(nullable = false, length = 30)
	private String nickname;

	@Column(nullable = false)
	private LocalDate visitedOn;

	@Column(nullable = false, length = 1000)
	private String memo;

	@Column(nullable = false)
	private Instant createdAt = Instant.now();

	@OneToMany(mappedBy = "post", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<PriceItem> items = new ArrayList<>();

	protected PricePost() {
	}

	public PricePost(Store store, String nickname, LocalDate visitedOn, String memo) {
		this.store = store;
		this.nickname = nickname.strip();
		this.visitedOn = visitedOn;
		this.memo = memo == null ? "" : memo.strip();
	}

	public void addItem(String whiskyName, int volumeMl, int priceJpy, TaxType taxType) {
		items.add(new PriceItem(this, whiskyName, volumeMl, priceJpy, taxType));
	}

	public Long getId() { return id; }
	public Store getStore() { return store; }
	public String getNickname() { return nickname; }
	public LocalDate getVisitedOn() { return visitedOn; }
	public String getMemo() { return memo; }
	public List<PriceItem> getItems() { return items; }
}
