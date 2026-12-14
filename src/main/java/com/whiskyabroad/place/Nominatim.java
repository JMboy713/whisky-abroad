package com.whiskyabroad.place;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/** OSM 장소 검색(Nominatim) 클라이언트. 사용 정책에 맞춰 초당 1회로 제한하고 검색 결과를 캐시한다. */
@Component
public class Nominatim {

	public record Place(String name, String display_name, double lat, double lon) {}

	private record Address(@JsonProperty("ISO3166-2-lvl4") String isoCode) {}
	private record Reverse(Address address) {}

	private static final int CACHE_SIZE = 500;

	private final RestClient client;
	private final Map<String, List<Place>> cache = Collections.synchronizedMap(
			new LinkedHashMap<>(16, 0.75f, true) {
				@Override
				protected boolean removeEldestEntry(Map.Entry<String, List<Place>> eldest) {
					return size() > CACHE_SIZE;
				}
			});
	private long nextRequestAt = System.nanoTime();

	public Nominatim(@Value("${nominatim.base-url}") String baseUrl,
			@Value("${nominatim.user-agent}") String userAgent) {
		var requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(Duration.ofSeconds(5));
		requestFactory.setReadTimeout(Duration.ofSeconds(10));
		this.client = RestClient.builder()
				.baseUrl(baseUrl)
				.defaultHeader("User-Agent", userAgent)
				.requestFactory(requestFactory)
				.build();
	}

	public List<Place> searchInJapan(String query) {
		List<Place> cached = cache.get(query);
		if (cached != null) {
			return cached;
		}
		Place[] found = request(() -> client.get()
				.uri("/search?q={q}&format=jsonv2&countrycodes=jp&accept-language=ko,ja&limit=8", query)
				.retrieve().body(Place[].class));
		List<Place> places = found == null ? List.of() : List.of(found);
		cache.put(query, places);
		return places;
	}

	/** 일본이면 도도부현 코드(1~47), 아니면 빈 값 */
	public Optional<Integer> findPrefecture(double lat, double lng) {
		Reverse result = request(() -> client.get()
				.uri("/reverse?lat={lat}&lon={lng}&format=jsonv2&zoom=5", lat, lng)
				.retrieve().body(Reverse.class));
		return Optional.ofNullable(result).map(Reverse::address).map(Address::isoCode)
				.filter(code -> code.matches("JP-\\d{2}"))
				.map(code -> Integer.valueOf(code.substring(3)));
	}

	private synchronized <T> T request(Supplier<T> call) {
		try {
			long waitNanos = nextRequestAt - System.nanoTime();
			if (waitNanos > 0) {
				Thread.sleep(waitNanos / 1_000_000 + 1);
			}
			return call.get();
		} catch (RestClientException e) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "장소 검색 서버에 연결하지 못했습니다. 잠시 후 다시 시도하세요.", e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "요청이 중단되었습니다.", e);
		} finally {
			nextRequestAt = System.nanoTime() + Duration.ofMillis(1100).toNanos();
		}
	}
}
