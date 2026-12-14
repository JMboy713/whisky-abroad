package com.whiskyabroad.store;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.util.Objects;

@Entity
public class Store {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** "node/123" 형식의 OSM ID. 사용자가 직접 등록한 매장은 null */
	@Column(unique = true, length = 40)
	private String osmId;

	/** 화면에 보여줄 한국어 이름 */
	@Column(nullable = false, length = 200)
	private String name;

	/** 간판과 지도에서 찾을 때 쓰는 현지 이름. 사용자가 직접 등록한 매장은 null */
	@Column(length = 200)
	private String localName;

	/** 전자제품점, 백화점처럼 주류 전문점이 아니라서 지점마다 주류 취급 여부가 다를 수 있는 매장 */
	@Column(columnDefinition = "boolean default false not null")
	private boolean mixedRetail;

	/** 도도부현 코드 ({@link Prefectures}) */
	private Integer prefecture;

	/** 한국어 시·구 이름 */
	@Column(length = 100)
	private String city;

	private double lat;
	private double lng;

	protected Store() {
	}

	public Store(String name, Integer prefecture, String city, double lat, double lng) {
		this.name = name;
		this.prefecture = prefecture;
		this.city = city;
		this.lat = lat;
		this.lng = lng;
	}

	public Store(String osmId, String name, String localName, boolean mixedRetail, Integer prefecture,
			String city, double lat, double lng) {
		this(name, prefecture, city, lat, lng);
		this.osmId = osmId;
		this.localName = localName;
		this.mixedRetail = mixedRetail;
	}

	void updateFrom(Store other) {
		this.name = other.name;
		this.localName = other.localName;
		this.mixedRetail = other.mixedRetail;
		this.prefecture = other.prefecture;
		this.city = other.city;
		this.lat = other.lat;
		this.lng = other.lng;
	}

	boolean sameAs(Store other) {
		return name.equals(other.name) && Objects.equals(localName, other.localName)
				&& Objects.equals(prefecture, other.prefecture) && Objects.equals(city, other.city)
				&& mixedRetail == other.mixedRetail && lat == other.lat && lng == other.lng;
	}

	public Long getId() { return id; }
	public String getOsmId() { return osmId; }
	public String getName() { return name; }
	public String getLocalName() { return localName; }
	public boolean isMixedRetail() { return mixedRetail; }
	public Integer getPrefecture() { return prefecture; }
	public String getCity() { return city; }
	public double getLat() { return lat; }
	public double getLng() { return lng; }
}
