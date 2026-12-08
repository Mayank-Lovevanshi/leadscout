package com.major.lead_scout;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import com.major.lead_scout.dto.ApiDtos.SearchRequest;
import com.major.lead_scout.entity.AppUser;
import com.major.lead_scout.entity.Company;
import com.major.lead_scout.repository.AppUserRepository;
import com.major.lead_scout.repository.CompanyRepository;
import com.major.lead_scout.repository.LeadRepository;
import com.major.lead_scout.security.JwtService;
import com.major.lead_scout.service.CompanySearchService;
import com.major.lead_scout.service.PipelineService;
import com.major.lead_scout.service.RagService;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
		"leadscout.llm.api-key=test",
		"leadscout.llm.provider=openai-compatible",
		"leadscout.llm.model=test-chat-model",
		"leadscout.embedding.provider=openai-compatible",
		"leadscout.embedding.api-key=test",
		"leadscout.embedding.base-url=http://127.0.0.1:1/v1",
		"leadscout.embedding.model=test-embedding-model",
		"leadscout.research.timeout-ms=250"
})
class LeadScoutApplicationTests {
	@Autowired
	private JwtService jwtService;
	@Autowired
	private RagService ragService;
	@Autowired
	private AppUserRepository users;
	@Autowired
	private CompanyRepository companies;
	@Autowired
	private LeadRepository leads;
	@Autowired
	private PipelineService pipelineService;
	@Autowired
	private PlatformTransactionManager transactionManager;

	@Test
	void contextLoads() {
	}

	@Test
	void jwtRoundTripAndValidation() {
		String token = jwtService.generateToken("maya.lin@leadscout.local");
		assertTrue(jwtService.isValid(token));
		assertEquals("maya.lin@leadscout.local", jwtService.extractEmail(token));
	}

	@Test
	void serperRequiresExplicitApiKey() {
		CompanySearchService search = new CompanySearchService("", 1000, 10);
		IllegalStateException exception = org.junit.jupiter.api.Assertions.assertThrows(
				IllegalStateException.class,
				() -> search.search("logistics", "software", "United States"));
		assertTrue(exception.getMessage().contains("SERPER_API_KEY"));
	}

	@Test
	void serperValidatesHttpUrls() {
		CompanySearchService search = new CompanySearchService("test", 1000, 10);
		assertTrue(search.isValidUrl("https://example.com"));
		assertTrue(!search.isValidUrl("javascript:alert(1)"));
	}

	@Test
	void ragIndexFailureDoesNotMarkCallerTransactionRollbackOnly() {
		TransactionTemplate transaction = new TransactionTemplate(transactionManager);

		assertDoesNotThrow(() -> transaction.execute(status -> {
			String email = UUID.randomUUID() + "@leadscout.local";
			AppUser owner = users.save(new AppUser("Test User", email, "test-hash"));
			Company company = new Company(owner, "Test Company", "test.example");
			company.setDescription("A description that requires embedding.");
			companies.save(company);

			assertThrows(IllegalStateException.class, () -> ragService.indexCompany(company));
			return null;
		}));
	}

	@Test
	void pipelinePersistsLeadsWhenEmbeddingProviderFails() throws IOException {
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/bakery", exchange -> {
			byte[] body = ("<html><head><title>Test Bakery</title>"
					+ "<meta name=\"description\" content=\"A local bakery with fresh bread.\">"
					+ "</head><body><h1>Bakery</h1></body></html>")
					.getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().set("Content-Type", "text/html");
			exchange.sendResponseHeaders(200, body.length);
			exchange.getResponseBody().write(body);
			exchange.close();
		});
		server.start();
		try {
			String email = UUID.randomUUID() + "@leadscout.local";
			AppUser owner = users.save(new AppUser("Pipeline Test", email, "test-hash"));
			var authentication = UsernamePasswordAuthenticationToken.authenticated(email, null, List.of());
			String targetUrl = "http://127.0.0.1:" + server.getAddress().getPort() + "/bakery";

			var response = pipelineService.run(authentication,
					new SearchRequest("Bakery", "Bakery Shop", "Pune", targetUrl));

			assertEquals("COMPLETED", response.status());
			assertEquals(1, response.discoveredCount());
			assertEquals(1, response.leads().size());
			assertEquals(1, leads.findByOwnerOrderByScoreDescCreatedAtDesc(owner).size());
		} finally {
			server.stop(0);
		}
	}

}
