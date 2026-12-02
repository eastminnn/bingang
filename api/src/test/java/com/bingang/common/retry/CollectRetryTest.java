package com.bingang.common.retry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

class CollectRetryTest {

	private final CollectRetry retry = new CollectRetry(3, Duration.ZERO);

	@Test
	void 실패하다_성공하면_결과를_돌려준다() {
		AtomicInteger calls = new AtomicInteger();
		AtomicInteger failures = new AtomicInteger();

		String result = retry.call("테스트", () -> {
			if (calls.incrementAndGet() < 3) {
				throw new HttpClientErrorException(HttpStatus.BAD_REQUEST);
			}
			return "ok";
		}, failures::incrementAndGet);

		assertThat(result).isEqualTo("ok");
		assertThat(calls).hasValue(3);
		assertThat(failures).hasValue(2);
	}

	@Test
	void 횟수를_다_쓰면_마지막_예외를_던진다() {
		AtomicInteger calls = new AtomicInteger();

		assertThatThrownBy(() -> retry.call("테스트", () -> {
			calls.incrementAndGet();
			throw new IllegalStateException("읽을 수 없는 응답");
		})).isInstanceOf(IllegalStateException.class).hasMessage("읽을 수 없는 응답");
		assertThat(calls).hasValue(3);
	}

	@Test
	void 요청_실패가_아닌_예외는_다시_시도하지_않는다() {
		AtomicInteger calls = new AtomicInteger();

		assertThatThrownBy(() -> retry.call("테스트", () -> {
			calls.incrementAndGet();
			throw new IllegalArgumentException("버그");
		})).isInstanceOf(IllegalArgumentException.class);
		assertThat(calls).hasValue(1);
	}

}
