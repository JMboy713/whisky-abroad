package com.whiskyabroad.member;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.stereotype.Component;

/** 키가 설정된 로그인 방식만 등록한다. 키가 하나도 없어도 앱은 조회 전용으로 실행된다. */
@Component
public class LoginProviders implements ClientRegistrationRepository {

	private final Map<String, ClientRegistration> registrations = new LinkedHashMap<>();

	public LoginProviders(
			@Value("${login.kakao.client-id}") String kakaoId, @Value("${login.kakao.client-secret}") String kakaoSecret,
			@Value("${login.kakao.auth-url}") String kakaoAuth, @Value("${login.kakao.user-url}") String kakaoUser,
			@Value("${login.naver.client-id}") String naverId, @Value("${login.naver.client-secret}") String naverSecret,
			@Value("${login.naver.auth-url}") String naverAuth, @Value("${login.naver.user-url}") String naverUser) {
		register("kakao", kakaoId, kakaoSecret, kakaoAuth, kakaoUser, "id");
		register("naver", naverId, naverSecret, naverAuth, naverUser, "response");
	}

	private void register(String name, String clientId, String secret, String authUrl, String userUrl, String userNameAttribute) {
		if (clientId.isBlank() || secret.isBlank()) {
			return;
		}
		registrations.put(name, ClientRegistration.withRegistrationId(name)
				.clientId(clientId)
				.clientSecret(secret)
				.clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
				.authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
				.redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
				.authorizationUri(authUrl + "/authorize")
				.tokenUri(authUrl + "/token")
				.userInfoUri(userUrl)
				.userNameAttributeName(userNameAttribute)
				// 카카오·네이버 로그인 문서에 없는 PKCE 값은 보내지 않는다 (서버 비밀 키와 state로 보호)
				.clientSettings(ClientRegistration.ClientSettings.builder().requireProofKey(false).build())
				.build());
	}

	@Override
	public ClientRegistration findByRegistrationId(String registrationId) {
		return registrations.get(registrationId);
	}

	public List<String> names() {
		return List.copyOf(registrations.keySet());
	}
}
