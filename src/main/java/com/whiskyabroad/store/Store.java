package com.whiskyabroad.store;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Store {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** "node/123" 형식의 OSM ID. 사용자가 직접 등록한 매장은 null */
	@Column(unique = true, length = 40)
	private String osmId;

	@Column(nullable = false, length = 100)
	private String name;

	private double lat;
	private double lng;

	protected Store() {
	}

	public Store(String osmId, String name, double lat, double lng) {
		this.osmId = osmId;
		this.name = name;
		this.lat = lat;
		this.lng = lng;
	}

	public Long getId() { return id; }
	public String getOsmId() { return osmId; }
	public String getName() { return name; }
	public double getLat() { return lat; }
	public double getLng() { return lng; }
}
