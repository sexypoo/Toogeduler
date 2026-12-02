package app.toogeduler.security;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Bearer 헤더 로그인이 아직 쓰이는지 하루 단위로 센다(SEC-011 3단계, #81 시작 전 확인용).
 *
 * <p>값은 메모리에만 두고 매일 Railway 로그에서 {@code auth-bearer-usage}로 찾을 수 있는 한 줄로 남긴 뒤 0으로 되돌린다. 서버가 재시작되면
 * 그날 숫자는 사라진다. 로그에는 개수만 남기고 토큰·이메일·사용자 ID는 넣지 않는다.
 */
@Component
@Slf4j
public class BearerUsage {
    private final AtomicLong requests = new AtomicLong();
    private final AtomicReference<Set<Long>> users =
            new AtomicReference<>(ConcurrentHashMap.newKeySet());
    private final AtomicLong sessionUpgrades = new AtomicLong();

    /** Authorization: Bearer 헤더로 인증에 성공한 요청 하나. */
    public void bearerAuthenticated(Long userId) {
        requests.incrementAndGet();
        users.get().add(userId);
    }

    /** POST /api/auth/session 으로 Bearer 토큰을 쿠키로 바꾼 성공 하나. */
    public void sessionUpgraded() {
        sessionUpgrades.incrementAndGet();
    }

    /** 지금까지 센 값을 로그 한 줄로 만들고 카운터를 0으로 되돌린다. */
    String drain() {
        long bearerUsers = users.getAndSet(ConcurrentHashMap.newKeySet()).size();
        return "auth-bearer-usage bearerRequests=%d bearerUsers=%d sessionUpgrades=%d"
                .formatted(requests.getAndSet(0), bearerUsers, sessionUpgrades.getAndSet(0));
    }

    /** 매일 09:00(서울)에 지난 하루치를 로그로 남긴다. */
    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Seoul")
    public void logDaily() {
        log.info(drain());
    }
}
