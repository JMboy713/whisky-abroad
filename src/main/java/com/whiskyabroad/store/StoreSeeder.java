package com.whiskyabroad.store;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/**
 * 시작할 때 OSM 매장 목록 파일의 내용을 DB에 맞춘다.
 * 새 매장은 추가하고 이름이나 위치가 바뀐 매장은 고친다. 가격 글이 딸려 있을 수 있으므로 파일에서 빠진 매장을 지우지는 않는다.
 */
@Component
public class StoreSeeder implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(StoreSeeder.class);

	private final StoreRepository stores;
	private final Resource seed;

	StoreSeeder(StoreRepository stores, @Value("${store.seed}") Resource seed) {
		this.stores = stores;
		this.seed = seed;
	}

	@Override
	public void run(ApplicationArguments args) throws IOException {
		Map<String, Store> existing = stores.findAll().stream()
				.filter(s -> s.getOsmId() != null)
				.collect(Collectors.toMap(Store::getOsmId, Function.identity()));
		List<Store> changed = new ArrayList<>();
		for (String line : seed.getContentAsString(StandardCharsets.UTF_8).lines().toList()) {
			String[] f = line.split("\t");
			Store shop = new Store(f[0], f[2], f[3], f[1].equals("mixed"),
					f[4].isEmpty() ? null : Integer.valueOf(f[4]), f[5].isEmpty() ? null : f[5],
					Double.parseDouble(f[6]), Double.parseDouble(f[7]));
			Store current = existing.get(shop.getOsmId());
			if (current == null) {
				changed.add(shop);
			} else if (!current.sameAs(shop)) {
				current.updateFrom(shop);
				changed.add(current);
			}
		}
		stores.saveAll(changed);
		log.info("OSM 매장 {}곳을 추가하거나 고쳤습니다.", changed.size());
	}
}
