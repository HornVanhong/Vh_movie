package com.moviewebsite.api.audit;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** FR-028: read-only, filterable audit log (TC-089, TC-090). */
class AdminAuditLogIT extends AdminIntegrationTestBase {

    private Session admin;
    private UUID adminId;
    private UUID otherActor;
    private final UUID userTarget = UUID.randomUUID();
    private final UUID reviewTarget = UUID.randomUUID();
    private UUID newestHidden;

    @BeforeEach
    void seedEntries() throws Exception {
        admin = adminSession("auditor@example.com");
        adminId = userId("auditor@example.com");
        otherActor = UUID.randomUUID();
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        entry(null, "ADMIN_BOOTSTRAPPED", "USER", adminId, null, t0);
        entry(adminId, "USER_SUSPENDED", "USER", userTarget, "Spam", t0.plusSeconds(10));
        entry(adminId, "REVIEW_HIDDEN", "REVIEW", reviewTarget, "Abuse", t0.plusSeconds(20));
        newestHidden = entry(otherActor, "REVIEW_HIDDEN", "REVIEW", UUID.randomUUID(), "Spoilers", t0.plusSeconds(30));
    }

    @Test
    void filtersReturnMatchingEntriesNewestFirst_TC089() throws Exception {
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(4))
                .andExpect(jsonPath("$.items[0].id").value(newestHidden.toString()))
                .andExpect(jsonPath("$.items[3].action").value("ADMIN_BOOTSTRAPPED"))
                .andExpect(jsonPath("$.items[3].actorId").doesNotExist());

        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("action", "REVIEW_HIDDEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].reason", contains("Spoilers", "Abuse")));

        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log")
                        .param("targetType", "USER").param("targetId", userTarget.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].action").value("USER_SUSPENDED"))
                .andExpect(jsonPath("$.items[0].beforeState").value("ACTIVE"));

        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("actorId", otherActor.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1));

        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("size", "2").param("page", "2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items[1].action").value("ADMIN_BOOTSTRAPPED"));

        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("targetId", userTarget.toString())))
                .andExpect(status().isBadRequest());
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("action", "DROP")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("actorId", "bad")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("size", "51")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void writeMethodsAreRefusedWithoutServerErrors_TC090() throws Exception {
        for (var builder : new org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder[] {
                put("/api/v1/admin/audit-log"), patch("/api/v1/admin/audit-log"), delete("/api/v1/admin/audit-log")}) {
            mockMvc.perform(admin.apply(builder))
                    .andExpect(status().isMethodNotAllowed())
                    .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
        }
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log/" + newestHidden)))
                .andExpect(status().isNotFound());
        mockMvc.perform(admin.apply(delete("/api/v1/admin/audit-log/" + newestHidden)))
                .andExpect(status().isNotFound());
        Assertions.assertThat(auditCount()).isEqualTo(4);
    }

    @Test
    void everyActionWritesOneCompleteEntryWithoutPersonalData_TC088() throws Exception {
        jdbc.update("DELETE FROM admin_audit_log");
        auth.register("boot.person@example.com", "Boot Person");
        new com.moviewebsite.api.admin.bootstrap.AdminBootstrapRunner(bootstrapService, "boot.person@example.com").run(null);
        UUID target = insertUser("target.person@example.com", "Target Person", "USER", "ACTIVE", Instant.now());
        UUID review = insertReview(target, 550L, 1, "Very personal review text", false, Instant.now());

        patchJson("/api/v1/admin/users/" + target + "/status", "{\"status\":\"SUSPENDED\",\"reason\":\"r1\"}");
        patchJson("/api/v1/admin/users/" + target + "/status", "{\"status\":\"ACTIVE\",\"reason\":\"r2\"}");
        patchJson("/api/v1/admin/reviews/" + review + "/visibility", "{\"visibility\":\"HIDDEN\",\"reason\":\"r3\"}");
        patchJson("/api/v1/admin/reviews/" + review + "/visibility", "{\"visibility\":\"VISIBLE\",\"reason\":\"r4\"}");

        var rows = jdbc.queryForList("SELECT * FROM admin_audit_log ORDER BY created_at, action");
        Assertions.assertThat(rows).extracting(r -> r.get("action")).containsExactlyInAnyOrder(
                "ADMIN_BOOTSTRAPPED", "USER_SUSPENDED", "USER_REACTIVATED", "REVIEW_HIDDEN", "REVIEW_RESTORED");
        UUID bootId = userId("boot.person@example.com");
        for (var row : rows) {
            String action = (String) row.get("action");
            switch (action) {
                case "ADMIN_BOOTSTRAPPED" -> Assertions.assertThat(row).containsEntry("target_id", bootId)
                        .containsEntry("before_state", "USER").containsEntry("after_state", "ADMIN");
                case "USER_SUSPENDED" -> Assertions.assertThat(row).containsEntry("actor_id", adminId)
                        .containsEntry("target_id", target).containsEntry("reason", "r1")
                        .containsEntry("before_state", "ACTIVE").containsEntry("after_state", "SUSPENDED");
                case "USER_REACTIVATED" -> Assertions.assertThat(row).containsEntry("reason", "r2")
                        .containsEntry("before_state", "SUSPENDED").containsEntry("after_state", "ACTIVE");
                case "REVIEW_HIDDEN" -> Assertions.assertThat(row).containsEntry("target_type", "REVIEW")
                        .containsEntry("target_id", review).containsEntry("reason", "r3")
                        .containsEntry("before_state", "VISIBLE").containsEntry("after_state", "HIDDEN");
                default -> Assertions.assertThat(row).containsEntry("reason", "r4")
                        .containsEntry("before_state", "HIDDEN").containsEntry("after_state", "VISIBLE");
            }
            Assertions.assertThat(row.values()).noneMatch(v -> v != null && (v.toString().contains("@")
                    || v.toString().contains("Person") || v.toString().contains("personal review")));
        }
    }

    @Test
    void movieActionsAreFilterableAndCarryNoCatalogueText_TC124() throws Exception {
        jdbc.update("DELETE FROM admin_audit_log");
        String create = "{\"title\":\"Secret Title\",\"overview\":\"Secret overview\",\"reason\":\"c1\"}";
        String created = mockMvc.perform(admin.apply(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .post("/api/v1/admin/movies"))
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(create))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID movie = UUID.fromString(com.jayway.jsonpath.JsonPath.read(created, "$.id"));
        mockMvc.perform(admin.apply(imageUpload(movie, "poster",
                        com.moviewebsite.api.support.TestImages.jpeg(30, 45), "image/jpeg", "true", "Secret Credit")))
                .andExpect(status().isOk());
        mockMvc.perform(admin.apply(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .put("/api/v1/admin/movies/" + movie))
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Secret Title 2\",\"overview\":\"Secret overview 2\",\"version\":1}"))
                .andExpect(status().isOk());
        patchJson("/api/v1/admin/movies/" + movie + "/status", "{\"status\":\"PUBLISHED\",\"reason\":\"p\",\"version\":2}");
        patchJson("/api/v1/admin/movies/" + movie + "/status", "{\"status\":\"ARCHIVED\",\"reason\":\"a\",\"version\":3}");
        patchJson("/api/v1/admin/movies/" + movie + "/status", "{\"status\":\"PUBLISHED\",\"reason\":\"r\",\"version\":4}");
        UUID draft = createMovie(admin, "Secret Draft");
        mockMvc.perform(admin.apply(delete("/api/v1/admin/movies/" + draft))
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"d\"}"))
                .andExpect(status().isNoContent());

        java.util.Map<String, Integer> expected = java.util.Map.of(
                "MOVIE_CREATED", 2, "MOVIE_UPDATED", 2, "MOVIE_PUBLISHED", 1,
                "MOVIE_ARCHIVED", 1, "MOVIE_RESTORED", 1, "MOVIE_DELETED", 1);
        for (var e : expected.entrySet()) {
            mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("action", e.getKey())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalItems").value(e.getValue()))
                    .andExpect(jsonPath("$.items[*].action", org.hamcrest.Matchers.everyItem(
                            org.hamcrest.Matchers.is(e.getKey()))))
                    .andExpect(jsonPath("$.items[*].targetType", org.hamcrest.Matchers.everyItem(
                            org.hamcrest.Matchers.is("MOVIE"))));
        }
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("targetType", "MOVIE")))
                .andExpect(jsonPath("$.totalItems").value(8));
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log")
                        .param("action", "MOVIE_UPDATED").param("targetType", "MOVIE").param("targetId", movie.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].changedFields[0]").value("title"))
                .andExpect(jsonPath("$.items[0].changedFields[1]").value("overview"))
                .andExpect(jsonPath("$.items[1].changedFields[0]").value("poster"));
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("action", "MOVIE_CREATED")))
                .andExpect(jsonPath("$.items[0].changedFields.length()").value(0));

        for (var row : jdbc.queryForList("SELECT * FROM admin_audit_log")) {
            Assertions.assertThat(row.values()).noneMatch(v -> v != null && v.toString().contains("Secret"));
        }
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.moviewebsite.api.admin.bootstrap.AdminBootstrapService bootstrapService;

    private void patchJson(String path, String json) throws Exception {
        mockMvc.perform(admin.apply(patch(path))
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());
    }

    private UUID entry(UUID actor, String action, String targetType, UUID target, String reason, Instant at) {
        UUID id = UUID.randomUUID();
        String before = action.equals("ADMIN_BOOTSTRAPPED") ? "USER" : action.startsWith("USER") ? "ACTIVE" : "VISIBLE";
        String after = action.equals("ADMIN_BOOTSTRAPPED") ? "ADMIN" : action.startsWith("USER") ? "SUSPENDED" : "HIDDEN";
        jdbc.update(
                "INSERT INTO admin_audit_log (id, actor_id, action, target_type, target_id, reason, before_state, after_state, created_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                id, actor, action, targetType, target, reason, before, after, Timestamp.from(at));
        return id;
    }
}
