package com.bingang.common.retry;

import java.time.Duration;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * 학교 서버 요청을 몇 번 다시 시도한다.
 * 학교 서버가 운영 서버의 새 연결을 가끔 400으로 거절하거나 깨진 응답을 보내서, 한 번 실패로 수집 전체를 포기하지 않게 한다 (#84).
 */
@Component
public class CollectRetry {

	private static final Logger log = LoggerFactory.getLogger(CollectRetry.class);

	private final int attempts;

	private final Duration delay;

	public CollectRetry(@Value("${bingang.collect.retry-attempts:5}") int attempts,
			@Value("${bingang.collect.retry-delay:3s}") Duration delay) {
		if (attempts < 1) {
			throw new IllegalArgumentException("bingang.collect.retry-attempts는 1 이상이어야 합니다.");
		}
		this.attempts = attempts;
		this.delay = delay;
	}

	/** 요청 실패(RestClientException)나 읽을 수 없는 응답(IllegalStateException)이면 다시 시도한다 */
	public <T> T call(String name, Supplier<T> action) {
		return call(name, action, () -> {
		});
	}

	/** 실패한 뒤 다시 시도하기 전에 onFailure를 부른다 (예: 세션을 버리고 다시 로그인하게) */
	public <T> T call(String name, Supplier<T> action, Runnable onFailure) {
		for (int attempt = 1;; attempt++) {
			try {
				return action.get();
			}
			catch (RestClientException | IllegalStateException e) {
				if (attempt >= attempts) {
					throw e;
				}
				log.warn("{} 실패 ({}/{}), {} 뒤 다시 시도합니다: {}", name, attempt, attempts, delay, summary(e));
				onFailure.run();
				pause();
			}
		}
	}

	// 400 응답은 메시지에 HTML 페이지가 통째로 들어 있어 앞부분만 남긴다
	private static String summary(RuntimeException e) {
		String message = String.valueOf(e.getMessage()).replaceAll("\\s+", " ");
		return e.getClass().getSimpleName() + ": " + (message.length() > 120 ? message.substring(0, 120) + "…" : message);
	}

	private void pause() {
		try {
			Thread.sleep(delay);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("다시 시도하기 전에 중단됐습니다.", e);
		}
	}

}
