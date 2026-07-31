package com.b204.datame;

import com.b204.datame.user.auth.service.EmailSender;
import com.b204.datame.user.auth.service.EmailVerificationCodeStore;
import com.b204.datame.user.repository.UserRepository;
import com.b204.datame.user.repository.SocialLoginRepository;
import com.b204.datame.relation.repository.RelationTypeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {
		"spring.autoconfigure.exclude="
				+ "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
				+ "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration,"
				+ "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration",
		"datame.auth.email-verification.code-length=6",
		"datame.auth.email-verification.expires=5m",
		"datame.auth.jwt.issuer=datame",
		"datame.auth.jwt.secret=nn+peyxNiNeHuafPgwoBeDdXgBfMQ7nTFF0FTMjGfYk=",
		"datame.auth.jwt.access-token-expires=1h",
		"datame.auth.refresh-token.cookie-name=refresh_token",
		"datame.auth.refresh-token.cookie-path=/auth",
		"datame.auth.refresh-token.same-site=Strict",
		"datame.auth.refresh-token.expires=14d"
})
class DatameApplicationTests {

	@MockitoBean
	private UserRepository userRepository;

	@MockitoBean
	private SocialLoginRepository socialLoginRepository;

	@MockitoBean
	private RelationTypeRepository relationTypeRepository;

	@MockitoBean
	private EmailSender emailSender;

	@MockitoBean
	private EmailVerificationCodeStore emailVerificationCodeStore;

	@Test
	void contextLoads() {
	}

}
