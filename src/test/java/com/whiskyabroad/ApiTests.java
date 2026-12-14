package com.whiskyabroad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.whiskyabroad.place.Nominatim;
import com.whiskyabroad.store.Store;
import com.whiskyabroad.store.StoreRepository;
import com.whiskyabroad.store.StoreSeeder;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:test", "store.seed=classpath:test-shops.tsv"})
@AutoConfigureMockMvc
@Transactional
class ApiTests {

	@Autowired MockMvc mvc;
	@Autowired StoreRepository stores;
	@Autowired StoreSeeder seeder;
	@MockitoBean Nominatim places;

	private Store store(String name) {
		return stores.save(new Store(name, 13, "신주쿠구", 35.69, 139.7));
	}

	private ResultActions postJson(String path, String json) throws Exception {
		return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private ResultActions share(Store store, String whisky, int price, String visitedOn) throws Exception {
		return postJson("/api/stores/" + store.getId() + "/posts", """
				{"nickname":"테스터","visitedOn":"%s","memo":"","items":[
				{"whiskyName":"%s","volumeMl":700,"priceJpy":%d,"taxType":"TAX_EXCLUDED"}]}"""
				.formatted(visitedOn, whisky, price));
	}

	@Test
	void registersOnlyStoresInJapan() throws Exception {
		store("이웃 매장");
		when(places.findPrefecture(35.69, 139.7)).thenReturn(Optional.of(13));
		postJson("/api/stores", "{\"name\":\"테스트 리쿼\",\"lat\":35.69,\"lng\":139.7}")
				.andExpect(status().isCreated()).andExpect(jsonPath("$.hasPrices").value(false))
				.andExpect(jsonPath("$.prefecture").value("도쿄도")).andExpect(jsonPath("$.city").value("신주쿠구"));
		postJson("/api/stores", "{\"name\":\"한국 매장\",\"lat\":37.5,\"lng\":127}")
				.andExpect(status().isBadRequest());
		postJson("/api/stores", "{\"name\":\"위치 없음\"}").andExpect(status().isBadRequest());
	}

	@Test
	void marksStoresThatHavePrices() throws Exception {
		Store withPrice = store("a");
		store("b");
		share(withPrice, "야마자키", 100, "2026-11-01");
		mvc.perform(get("/api/stores"))
				.andExpect(jsonPath("$[?(@.name=='a')].hasPrices").value(true))
				.andExpect(jsonPath("$[?(@.name=='b')].hasPrices").value(false));
	}

	@Test
	void loadsSeedStores() {
		assertThat(stores.findAll()).extracting(Store::getOsmId).containsExactly("node/1", "way/2");
	}

	@Test
	void seedingAgainUpdatesNamesButKeepsPosts() throws Exception {
		Store shop = stores.findAll().get(0);
		share(shop, "야마자키", 100, "2026-11-01").andExpect(status().isCreated());
		ReflectionTestUtils.setField(shop, "name", "テスト");

		seeder.run(null);

		assertThat(stores.count()).isEqualTo(2);
		mvc.perform(get("/api/stores/" + shop.getId()))
				.andExpect(jsonPath("$.store.name").value("테스트 주류점"))
				.andExpect(jsonPath("$.store.prefecture").value("홋카이도"))
				.andExpect(jsonPath("$.store.localName").value("テスト酒店"))
				.andExpect(jsonPath("$.posts", hasSize(1)));
	}

	@Test
	void showsPriceFromMostRecentVisitNotMostRecentPost() throws Exception {
		Store store = store("a");
		share(store, "야마자키 12년", 20000, "2026-11-01").andExpect(status().isCreated());
		share(store, "야마자키12년", 15000, "2026-01-01").andExpect(status().isCreated());
		mvc.perform(get("/api/stores/" + store.getId()))
				.andExpect(jsonPath("$.posts", hasSize(2)))
				.andExpect(jsonPath("$.latestPrices", hasSize(1)))
				.andExpect(jsonPath("$.latestPrices[0].item.priceJpy").value(20000));
	}

	@Test
	void searchIgnoresSpacingAndSortsStoresByPrice() throws Exception {
		Store expensive = store("a");
		Store cheap = store("b");
		share(expensive, "Yamazaki 12", 20000, "2026-11-01");
		share(cheap, "yamazaki12", 15000, "2026-10-01");
		mvc.perform(get("/api/prices").param("q", "YAMAZAKI 12"))
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].store.id").value(cheap.getId()));
	}

	@Test
	void keepsPricesWithDifferentTaxTypesSeparate() throws Exception {
		Store store = store("a");
		postJson("/api/stores/" + store.getId() + "/posts", """
				{"nickname":"테스터","visitedOn":"2026-11-01","items":[
				{"whiskyName":"야마자키","volumeMl":700,"priceJpy":1100,"taxType":"TAX_INCLUDED"},
				{"whiskyName":"야마자키","volumeMl":700,"priceJpy":1000,"taxType":"TAX_EXCLUDED"},
				{"whiskyName":"야마자키","volumeMl":700,"priceJpy":900,"taxType":"DUTY_FREE"}]}""")
				.andExpect(status().isCreated());
		mvc.perform(get("/api/stores/" + store.getId())).andExpect(jsonPath("$.latestPrices", hasSize(3)));
	}

	@Test
	void rejectsInvalidPost() throws Exception {
		share(store("a"), "야마자키", 0, "2026-11-01").andExpect(status().isBadRequest());
		share(store("b"), "야마자키", 100, "2999-01-01").andExpect(status().isBadRequest());
	}

	@Test
	void retriesStationSearchWithoutKoreanSuffix() throws Exception {
		when(places.searchInJapan("신주쿠역")).thenReturn(List.of());
		when(places.searchInJapan("신주쿠")).thenReturn(List.of(new Nominatim.Place("신주쿠", "신주쿠, 일본", 35.69, 139.7)));
		mvc.perform(get("/api/places").param("q", "신주쿠역")).andExpect(jsonPath("$[0].name").value("신주쿠"));
	}
}
