package com.whiskyabroad.post;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.util.Locale;

@Entity
public class PriceItem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private PricePost post;

	@Column(nullable = false, length = 100)
	private String whiskyName;

	/** 띄어쓰기/대소문자 차이를 무시하고 찾기 위한 값 */
	@Column(nullable = false, length = 100)
	private String searchKey;

	private int volumeMl;
	private int priceJpy;

	@Enumerated(EnumType.STRING)
	// DB의 ENUM 타입을 쓰면 구분을 추가할 때마다 열을 바꿔야 해서 문자열로 저장한다
	@Column(columnDefinition = "varchar(20) not null")
	private TaxType taxType;

	protected PriceItem() {
	}

	PriceItem(PricePost post, String whiskyName, int volumeMl, int priceJpy, TaxType taxType) {
		this.post = post;
		this.whiskyName = whiskyName.strip();
		this.searchKey = toSearchKey(whiskyName);
		this.volumeMl = volumeMl;
		this.priceJpy = priceJpy;
		this.taxType = taxType;
	}

	public static String toSearchKey(String text) {
		return text.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
	}

	public PricePost getPost() { return post; }
	public String getWhiskyName() { return whiskyName; }
	public String getSearchKey() { return searchKey; }
	public int getVolumeMl() { return volumeMl; }
	public int getPriceJpy() { return priceJpy; }
	public TaxType getTaxType() { return taxType; }
}
