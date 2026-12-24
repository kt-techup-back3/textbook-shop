import http from 'k6/http';
import { Counter, Trend } from 'k6/metrics';
import { sleep } from 'k6';

const success = new Counter('order_success');           // 주문 성공
const outOfStock = new Counter('order_out_of_stock');   // 재고부족
const lockTimeout = new Counter('order_lock_timeout');  // 락 대기 3초 초과
const otherError = new Counter('order_other_error');    // 그 외 에러
const orderTime = new Trend('order_time', true);        // 주문 응답 시간만

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const SPREAD = Number(__ENV.SPREAD || 0);

export const options = {
  scenarios: {
    order: {
      executor: 'per-vu-iterations', // 한 사람당 정해진 횟수만 실행
      vus: Number(__ENV.VUS || 100), // 동시에 주문할 사람 수
      iterations: 1,                 // 한 사람당 1번
    },
  },
};

// 시작 전에 딱 1번 실행: 로그인해서 토큰 받기
export function setup() {
  const res = http.post(
    BASE + '/api/members/login',
    JSON.stringify({ email: 'k6@test.com', password: 'test1234' }),
    { headers: { 'Content-Type': 'application/json' } }
  );
  return res.json('data.accessToken');
}

// 사람마다 실행: setup이 return한 값이 token으로 들어와요
export default function (token) {
  if (SPREAD > 0) {
    sleep(Math.random() * SPREAD);
  }
  const res = http.post(
    BASE + '/api/orders',
    JSON.stringify({ items: [{ bookId: Number(__ENV.BOOK_ID), quantity: 1 }] }),
    {
      headers: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer ' + token,
      },
    }
  );
  if (res.status !== 0) orderTime.add(res.timings.duration);

  const code = res.body ? res.json('data.code') : null;

  if (res.status === 201) {
    success.add(1);
  } else if (code === 'OUT_OF_STOCK') {
    outOfStock.add(1);
  } else if (code === 'CONCURRENT_UPDATE') {
    lockTimeout.add(1);
  } else {
    otherError.add(1);
    console.log('기타 에러', res.status, code, res.error);
  }
}