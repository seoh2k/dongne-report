-- 첫 화면의 "최근 거래가 많은 단지"는 최근 3개월 거래를 센다.
-- 서울·경기 거래가 수십만 건이 되어도 기간으로 바로 거를 수 있게 계약일 인덱스를 둔다. 해제 거래는 세지 않는다.
CREATE INDEX idx_apt_trade_deal_date ON apt_trade (deal_date) WHERE NOT cancelled;
