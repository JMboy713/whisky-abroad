package com.whiskyabroad.member;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

/** 로그인한 사람을 회원으로 등록한다. 세션에는 받아온 프로필 대신 회원 번호만 남긴다. */
@Service
public class MemberLoginService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

	private final DefaultOAuth2UserService delegate = new DefaultOAuth2UserService();
	private final MemberRepository members;

	public MemberLoginService(MemberRepository members) {
		this.members = members;
	}

	@Override
	public OAuth2User loadUser(OAuth2UserRequest request) {
		String provider = request.getClientRegistration().getRegistrationId();
		String providerId = providerId(provider, delegate.loadUser(request).getAttributes());
		Member member = members.findByProviderAndProviderId(provider, providerId)
				.orElseGet(() -> members.save(new Member(provider, providerId,
						"여행자" + ThreadLocalRandom.current().nextInt(1000, 10_000))));
		return new DefaultOAuth2User(AuthorityUtils.createAuthorityList(List.of("ROLE_USER")),
				Map.of("memberId", member.getId()), "memberId");
	}

	private static String providerId(String provider, Map<String, Object> attributes) {
		Object id = provider.equals("naver") && attributes.get("response") instanceof Map<?, ?> profile
				? profile.get("id") : attributes.get("id");
		if (id == null) {
			throw new OAuth2AuthenticationException("missing_user_id");
		}
		return id.toString();
	}
}
