package com.whiskyabroad.store;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/** 매장이 하나도 없을 때 OSM에서 뽑아 둔 일본 주류 매장을 넣는다. */
@Component
class StoreSeeder implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(StoreSeeder.class);

	private final StoreRepository stores;
	private final Resource seed;

	StoreSeeder(StoreRepository stores, @Value("${store.seed}") Resource seed) {
		this.stores = stores;
		this.seed = seed;
	}

	@Override
	public void run(ApplicationArguments args) throws IOException {
		if (stores.count() > 0) {
			return;
		}
		List<Store> shops = seed.getContentAsString(StandardCharsets.UTF_8).lines()
				.map(line -> line.split("\t"))
				.map(f -> new Store(f[0], f[1], Double.parseDouble(f[2]), Double.parseDouble(f[3])))
				.toList();
		stores.saveAll(shops);
		log.info("OSM 매장 {}곳을 등록했습니다.", shops.size());
	}
}
