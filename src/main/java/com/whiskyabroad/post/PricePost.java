package com.whiskyabroad.post;

import com.whiskyabroad.member.Member;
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

	@ManyToOne(fetch = FetchType.LAZY)
	private Member member;

	/** 올릴 당시의 닉네임. 로그인 기능이 생기기 전에 올린 글에만 쓴다. */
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

	public PricePost(Store store, Member member) {
		this.store = store;
		this.member = member;
		this.nickname = member.getNickname();
	}

	/** 방문 정보를 새로 쓰고 가격 목록을 비운다. 이어서 addItem으로 가격을 채운다. */
	public void rewrite(LocalDate visitedOn, String memo) {
		this.visitedOn = visitedOn;
		this.memo = memo == null ? "" : memo.strip();
		items.clear();
	}

	public boolean isWrittenBy(Long memberId) {
		return member != null && member.getId().equals(memberId);
	}

	public void addItem(String whiskyName, int volumeMl, int priceJpy, TaxType taxType) {
		items.add(new PriceItem(this, whiskyName, volumeMl, priceJpy, taxType));
	}

	public Long getId() { return id; }
	public Store getStore() { return store; }
	public String getNickname() { return member == null ? nickname : member.getNickname(); }
	public LocalDate getVisitedOn() { return visitedOn; }
	public String getMemo() { return memo; }
	public List<PriceItem> getItems() { return items; }
}
