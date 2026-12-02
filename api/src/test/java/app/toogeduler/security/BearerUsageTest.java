package app.toogeduler.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import app.toogeduler.domain.User;
import app.toogeduler.repo.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/** SEC-011 3단계 준비: Bearer 헤더 로그인이 아직 쓰이는지 매일 한 줄로 남긴다(#118). */
@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:bearerusage;DB_CLOSE_DELAY=-1",
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "app.seed-demo=false"
        })
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class BearerUsageTest {
    private static final String AUTH = "Authorization";

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired JwtService jwt;
    @Autowired PasswordEncoder passwords;
    @Autowired BearerUsage usage;

    @BeforeEach
    void reset() {
        usage.drain();
    }

    @Test
    void countsBearerRequestsAndDistinctUsers(CapturedOutput output) throws Exception {
        String bearer = "Bearer " + jwt.create(user("twice@toogeduler.app").getId());
        mvc.perform(get("/api/auth/me").header(AUTH, bearer)).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header(AUTH, bearer)).andExpect(status().isOk());

        usage.logDaily();

        assertThat(output.getOut())
                .contains("auth-bearer-usage bearerRequests=2 bearerUsers=1 sessionUpgrades=0");
    }

    @Test
    void ignoresCookieAuthAndBadBearerTokens() throws Exception {
        User u = user("cookie-only@toogeduler.app");
        Cookie at = new Cookie("__Host-tg_at", jwt.create(u.getId()));
        mvc.perform(get("/api/auth/me").cookie(at)).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header(AUTH, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header(AUTH, "Basic abc").cookie(at))
                .andExpect(status().isUnauthorized());

        assertThat(usage.drain())
                .isEqualTo("auth-bearer-usage bearerRequests=0 bearerUsers=0 sessionUpgrades=0");
    }

    @Test
    void countsSessionUpgradesAndResetsAfterLogging(CapturedOutput output) throws Exception {
        User a = user("upgrade-a@toogeduler.app");
        User b = user("upgrade-b@toogeduler.app");
        mvc.perform(post("/api/auth/session").header(AUTH, "Bearer " + jwt.create(a.getId())))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").header(AUTH, "Bearer " + jwt.create(b.getId())))
                .andExpect(status().isOk());

        usage.logDaily();

        assertThat(output.getOut())
                .contains("auth-bearer-usage bearerRequests=2 bearerUsers=2 sessionUpgrades=1");
        assertThat(usage.drain())
                .isEqualTo("auth-bearer-usage bearerRequests=0 bearerUsers=0 sessionUpgrades=0");
    }

    @Test
    void logLineHasNoTokenEmailOrUserId(CapturedOutput output) throws Exception {
        User u = user("secret-person@toogeduler.app");
        String token = jwt.create(u.getId());
        mvc.perform(post("/api/auth/session").header(AUTH, "Bearer " + token))
                .andExpect(status().isNoContent());

        usage.logDaily();

        String line =
                output.getOut()
                        .lines()
                        .filter(l -> l.contains("auth-bearer-usage"))
                        .findFirst()
                        .orElseThrow();
        assertThat(line).doesNotContain(token, u.getEmail(), "secret-person", "id=", "userId");
        String counts = line.substring(line.indexOf("auth-bearer-usage"));
        assertThat(counts)
                .matches(
                        "auth-bearer-usage bearerRequests=\\d+ bearerUsers=\\d+ sessionUpgrades=\\d+");
    }

    private User user(String email) {
        return users.save(new User(email, "베어러 집계", passwords.encode("password-123")));
    }
}
