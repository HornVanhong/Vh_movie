package com.moviewebsite.api.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.moviewebsite.api.audit.domain.AdminAuditEntryEntity;
import com.moviewebsite.api.audit.repository.AdminAuditRepository;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.CrudRepository;

/** TC-088 (unit part, FR-027): the audit log has no update or delete path in the code base. */
class AdminAuditRepositoryContractTest {

    @Test
    void repositoryExposesNoDeleteOrModifyingMethods_TC088() {
        assertThat(CrudRepository.class.isAssignableFrom(AdminAuditRepository.class)).isFalse();
        for (Method m : AdminAuditRepository.class.getMethods()) {
            assertThat(m.getName()).doesNotStartWith("delete").doesNotStartWith("update").doesNotStartWith("remove");
            assertThat(m.isAnnotationPresent(Modifying.class)).as(m.getName()).isFalse();
        }
    }

    @Test
    void entityIsImmutable_TC088() {
        assertThat(AdminAuditEntryEntity.class.isAnnotationPresent(org.hibernate.annotations.Immutable.class)).isTrue();
        assertThat(Arrays.stream(AdminAuditEntryEntity.class.getDeclaredMethods())
                        .filter(m -> Modifier.isPublic(m.getModifiers()))
                        .map(Method::getName))
                .noneMatch(name -> name.startsWith("set"));
    }
}
