package com.devsuperior.bds04.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "security.client-id=test-client", "security.client-secret=test-secret"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private JwtDecoder decoder;

    private static final String EVENT = """
            {"name":"Evento JWT","date":"2099-01-01","url":"https://example.com","cityId":1}
            """;

    private ResultActions login(String username, String password, String scope) throws Exception {
        return mvc.perform(post("/oauth2/token")
                .with(httpBasic("test-client", "test-secret"))
                .param("grant_type", "password")
                .param("username", username).param("password", password).param("scope", scope));
    }

    private String token(String username) throws Exception {
        String body = login(username, "123456", "read write")
                .andExpect(status().isOk()).andExpect(jsonPath("$.token_type").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("access_token").asText();
    }

    @Test
    void issuesSignedTokensWithUserRoles() throws Exception {
        Jwt operator = decoder.decode(token("alex@gmail.com"));
        Jwt admin = decoder.decode(token("maria@gmail.com"));
        assertEquals("alex@gmail.com", operator.getClaimAsString("username"));
        assertEquals(java.util.List.of("ROLE_OPERATOR"), operator.getClaimAsStringList("authorities"));
        assertEquals("maria@gmail.com", admin.getClaimAsString("username"));
        assertTrue(admin.getClaimAsStringList("authorities").contains("ROLE_ADMIN"));
        assertTrue(admin.getExpiresAt().isAfter(admin.getIssuedAt()));
    }

    @Test
    void rejectsBadPasswordAndUnknownUser() throws Exception {
        login("maria@gmail.com", "wrong", "read").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_grant"));
        login("missing@example.com", "123456", "read").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_grant"));
    }

    @Test
    void rejectsInvalidClient() throws Exception {
        mvc.perform(post("/oauth2/token").with(httpBasic("test-client", "wrong"))
                .param("grant_type", "password").param("username", "maria@gmail.com")
                .param("password", "123456"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsInvalidScopeAndMissingPassword() throws Exception {
        login("maria@gmail.com", "123456", "unknown").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_scope"));
        mvc.perform(post("/oauth2/token").with(httpBasic("test-client", "test-secret"))
                .param("grant_type", "password").param("username", "maria@gmail.com"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("invalid_request"));
    }

    @Test
    void allowsPublicGetButRejectsInvalidBearer() throws Exception {
        mvc.perform(get("/events")).andExpect(status().isOk());
        mvc.perform(get("/events").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void requiresAdminToCreateEvent() throws Exception {
        mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(EVENT))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/events").header("Authorization", "Bearer " + token("alex@gmail.com"))
                .contentType(MediaType.APPLICATION_JSON).content(EVENT)).andExpect(status().isForbidden());
        mvc.perform(post("/events").header("Authorization", "Bearer " + token("maria@gmail.com"))
                .contentType(MediaType.APPLICATION_JSON).content(EVENT)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.cityId").value(1));
    }
}
