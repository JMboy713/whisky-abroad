package com.whiskyabroad.post;

/**
 * 가격표의 세금 구분. 2026-11-01부터 일본의 면세는 매장에서 세금 포함 가격을 내고 출국할 때 돌려받는 방식이라
 * 매장의 '면세가' 대신 세금 별도 가격으로 기록한다.
 */
public enum TaxType {
	TAX_INCLUDED,
	TAX_EXCLUDED,
	/** 공항 등의 면세점(duty free) 가격 */
	DUTY_FREE
}
