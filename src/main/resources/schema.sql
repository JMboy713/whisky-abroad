-- 예전 버전이 ENUM으로 만든 열을 문자열로 바꾼다. 이미 바뀌었거나 테이블이 없으면 아무 일도 하지 않는다.
alter table if exists price_item alter column tax_type set data type varchar(20);
