package com.whiskyabroad.web;

import com.whiskyabroad.member.Member;
import com.whiskyabroad.member.MemberRepository;
import com.whiskyabroad.place.Nominatim;
import com.whiskyabroad.post.PriceItem;
import com.whiskyabroad.post.PriceItemRepository;
import com.whiskyabroad.post.PricePost;
import com.whiskyabroad.post.PricePostRepository;
import com.whiskyabroad.store.Store;
import com.whiskyabroad.store.StoreRepository;
import com.whiskyabroad.web.Dtos.NewPost;
import com.whiskyabroad.web.Dtos.NewStore;
import com.whiskyabroad.web.Dtos.PlaceView;
import com.whiskyabroad.web.Dtos.PostView;
import com.whiskyabroad.web.Dtos.PriceView;
import com.whiskyabroad.web.Dtos.StoreDetail;
import com.whiskyabroad.web.Dtos.StoreView;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class ApiController {

	private final StoreRepository stores;
	private final PricePostRepository posts;
	private final PriceItemRepository items;
	private final MemberRepository members;
	private final Nominatim places;

	public ApiController(StoreRepository stores, PricePostRepository posts, PriceItemRepository items,
			MemberRepository members, Nominatim places) {
		this.stores = stores;
		this.posts = posts;
		this.items = items;
		this.members = members;
		this.places = places;
	}

	@GetMapping("/places")
	public List<PlaceView> searchPlaces(@RequestParam String q) {
		if (q.isBlank() || q.length() > 100) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어는 1~100자로 입력하세요.");
		}
		String query = q.strip();
		List<Nominatim.Place> found = places.searchInJapan(query);
		// OSM의 한국어 역 이름에는 "역"이 붙지 않는다 (신주쿠역 → 신주쿠)
		if (found.isEmpty() && query.length() > 1 && query.endsWith("역")) {
			found = places.searchInJapan(query.substring(0, query.length() - 1));
		}
		return found.stream()
				.map(p -> new PlaceView(p.name(), p.display_name(), p.lat(), p.lon()))
				.toList();
	}

	@GetMapping("/stores")
	public List<StoreView> stores() {
		Set<Long> withPosts = posts.findStoreIdsWithPosts();
		return stores.findAll().stream().map(s -> StoreView.of(s, withPosts.contains(s.getId()))).toList();
	}

	@PostMapping("/stores")
	@ResponseStatus(HttpStatus.CREATED)
	public StoreView addStore(@Valid @RequestBody NewStore request) {
		double lat = request.lat();
		double lng = request.lng();
		int prefecture = places.findPrefecture(lat, lng).orElseThrow(() -> new ResponseStatusException(
				HttpStatus.BAD_REQUEST, "지금은 일본 매장만 등록할 수 있습니다. 지도에서 육지를 눌렀는지도 확인해 주세요."));
		String city = stores.findNearest(prefecture, lat, lng).map(Store::getCity).orElse(null);
		return StoreView.of(stores.save(new Store(request.name().strip(), prefecture, city, lat, lng)), false);
	}

	@GetMapping("/stores/{id}")
	@Transactional(readOnly = true)
	public StoreDetail store(@PathVariable Long id, Principal principal) {
		Long memberId = principal == null ? null : Long.valueOf(principal.getName());
		Store store = findStore(id);
		List<PricePost> storePosts = posts.findByStoreNewestFirst(id);
		List<PriceView> latest = latestPerStore(storePosts.stream().flatMap(p -> p.getItems().stream())).stream()
				.map(PriceView::of)
				.sorted(Comparator.comparing(p -> p.item().whiskyName()))
				.toList();
		return new StoreDetail(StoreView.of(store, !storePosts.isEmpty()), latest,
				storePosts.stream().map(p -> PostView.of(p, memberId)).toList());
	}

	@PostMapping("/stores/{id}/posts")
	@ResponseStatus(HttpStatus.CREATED)
	@Transactional
	public PostView addPost(@PathVariable Long id, @Valid @RequestBody NewPost request, Principal principal) {
		Member member = members.findById(Long.valueOf(principal.getName()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요."));
		PricePost post = new PricePost(findStore(id), member);
		fill(post, request);
		return PostView.of(posts.save(post), member.getId());
	}

	@PutMapping("/posts/{id}")
	@Transactional
	public PostView editPost(@PathVariable Long id, @Valid @RequestBody NewPost request, Principal principal) {
		PricePost post = findOwnPost(id, principal);
		fill(post, request);
		return PostView.of(post, Long.valueOf(principal.getName()));
	}

	@DeleteMapping("/posts/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Transactional
	public void deletePost(@PathVariable Long id, Principal principal) {
		posts.delete(findOwnPost(id, principal));
	}

	private static void fill(PricePost post, NewPost request) {
		post.rewrite(request.visitedOn(), request.memo());
		request.items().forEach(i -> post.addItem(i.whiskyName(), i.volumeMl(), i.priceJpy(), i.taxType()));
	}

	private PricePost findOwnPost(Long id, Principal principal) {
		PricePost post = posts.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "글을 찾을 수 없습니다."));
		if (!post.isWrittenBy(Long.valueOf(principal.getName()))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "내가 쓴 글만 고치거나 지울 수 있습니다.");
		}
		return post;
	}

	/** 위스키 이름으로 매장별 최신 가격을 찾아 싼 순서로 돌려준다. */
	@GetMapping("/prices")
	@Transactional(readOnly = true)
	public List<PriceView> searchPrices(@RequestParam String q) {
		String key = PriceItem.toSearchKey(q);
		if (key.isEmpty()) {
			return List.of();
		}
		return latestPerStore(items.findBySearchKeyContainingOrderByPost_VisitedOnDescIdDesc(key).stream()).stream()
				.map(PriceView::of)
				.sorted(Comparator.comparingInt(p -> p.item().priceJpy()))
				.toList();
	}

	private Store findStore(Long id) {
		return stores.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "매장을 찾을 수 없습니다."));
	}

	/** 최신순으로 들어온 가격에서 매장·위스키·용량·세금 구분별로 첫 번째만 남긴다. */
	private static Collection<PriceItem> latestPerStore(Stream<PriceItem> newestFirst) {
		Map<List<Object>, PriceItem> latest = new LinkedHashMap<>();
		newestFirst.forEach(i -> latest.putIfAbsent(
				List.of(i.getPost().getStore().getId(), i.getSearchKey(), i.getVolumeMl(), i.getTaxType()), i));
		return latest.values();
	}
}
