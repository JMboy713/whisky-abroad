package com.whiskyabroad.web;

import com.whiskyabroad.member.LoginProviders;
import com.whiskyabroad.member.Member;
import com.whiskyabroad.member.MemberRepository;
import com.whiskyabroad.web.Dtos.MeView;
import com.whiskyabroad.web.Dtos.NewNickname;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/me")
public class MemberController {

	private final MemberRepository members;
	private final LoginProviders providers;

	public MemberController(MemberRepository members, LoginProviders providers) {
		this.members = members;
		this.providers = providers;
	}

	/** 로그인하지 않았으면 nickname이 null이다. */
	@GetMapping
	public MeView me(Principal principal) {
		String nickname = principal == null ? null
				: members.findById(Long.valueOf(principal.getName())).map(Member::getNickname).orElse(null);
		return new MeView(nickname, providers.names());
	}

	@PutMapping
	@Transactional
	public MeView changeNickname(Principal principal, @Valid @RequestBody NewNickname request) {
		Member member = members.findById(Long.valueOf(principal.getName()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요."));
		member.changeNickname(request.nickname());
		return new MeView(member.getNickname(), providers.names());
	}
}
