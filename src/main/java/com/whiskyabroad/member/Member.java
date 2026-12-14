package com.whiskyabroad.member;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

/** 카카오·네이버로 로그인한 회원. 이메일이나 실명 없이 로그인 식별자와 닉네임만 보관한다. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"provider", "provider_id"}))
public class Member {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 20)
	private String provider;

	@Column(name = "provider_id", nullable = false, length = 100)
	private String providerId;

	@Column(nullable = false, length = 20)
	private String nickname;

	@Column(nullable = false)
	private Instant createdAt = Instant.now();

	protected Member() {
	}

	public Member(String provider, String providerId, String nickname) {
		this.provider = provider;
		this.providerId = providerId;
		this.nickname = nickname;
	}

	public void changeNickname(String nickname) {
		this.nickname = nickname.strip();
	}

	public Long getId() { return id; }
	public String getNickname() { return nickname; }
}
