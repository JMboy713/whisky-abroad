package com.whiskyabroad.web;

import com.whiskyabroad.post.PriceItem;
import com.whiskyabroad.post.PricePost;
import com.whiskyabroad.post.TaxType;
import com.whiskyabroad.store.Prefectures;
import com.whiskyabroad.store.Store;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

final class Dtos {

	private Dtos() {
	}

	record PlaceView(String name, String address, double lat, double lng) {}

	record StoreView(Long id, String osmId, String name, String localName, boolean mixedRetail,
			Integer prefectureCode, String prefecture, String city, double lat, double lng, boolean hasPrices) {
		static StoreView of(Store s, boolean hasPrices) {
			return new StoreView(s.getId(), s.getOsmId(), s.getName(), s.getLocalName(), s.isMixedRetail(),
					s.getPrefecture(), Prefectures.nameOf(s.getPrefecture()), s.getCity(),
					s.getLat(), s.getLng(), hasPrices);
		}
	}

	record ItemView(String whiskyName, int volumeMl, int priceJpy, TaxType taxType) {
		static ItemView of(PriceItem i) {
			return new ItemView(i.getWhiskyName(), i.getVolumeMl(), i.getPriceJpy(), i.getTaxType());
		}
	}

	/** nickname이 null이면 로그인하지 않은 상태 */
	record MeView(String nickname, List<String> providers) {}

	record NewNickname(@NotBlank @Size(min = 2, max = 20) String nickname) {}

	record PostView(Long id, String nickname, boolean mine, LocalDate visitedOn, String memo, List<ItemView> items) {
		static PostView of(PricePost p, Long memberId) {
			return new PostView(p.getId(), p.getNickname(), p.isWrittenBy(memberId), p.getVisitedOn(), p.getMemo(),
					p.getItems().stream().map(ItemView::of).toList());
		}
	}

	/** 매장에서 가장 최근에 확인된 가격 */
	record PriceView(StoreView store, ItemView item, LocalDate visitedOn) {
		static PriceView of(PriceItem i) {
			return new PriceView(StoreView.of(i.getPost().getStore(), true), ItemView.of(i), i.getPost().getVisitedOn());
		}
	}

	record StoreDetail(StoreView store, List<PriceView> latestPrices, List<PostView> posts) {}

	record NewStore(@NotBlank @Size(max = 100) String name, @NotNull @Min(-90) @Max(90) Double lat,
			@NotNull @Min(-180) @Max(180) Double lng) {}

	record NewItem(@NotBlank @Size(max = 100) String whiskyName, @Min(1) @Max(10_000) int volumeMl,
			@Min(1) @Max(100_000_000) int priceJpy, @NotNull TaxType taxType) {}

	record NewPost(@NotNull @PastOrPresent LocalDate visitedOn,
			@Size(max = 1000) String memo, @NotEmpty @Size(max = 50) List<@NotNull @Valid NewItem> items) {}
}
