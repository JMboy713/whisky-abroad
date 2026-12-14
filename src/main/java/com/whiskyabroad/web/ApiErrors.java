package com.whiskyabroad.web;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
class ApiErrors {

	@ExceptionHandler
	ResponseEntity<Map<String, String>> handle(ResponseStatusException e) {
		return ResponseEntity.status(e.getStatusCode()).body(Map.of("message", String.valueOf(e.getReason())));
	}

	@ExceptionHandler
	ResponseEntity<Map<String, String>> handle(MethodArgumentNotValidException e) {
		return ResponseEntity.badRequest().body(Map.of("message", "입력값을 확인해 주세요."));
	}
}
