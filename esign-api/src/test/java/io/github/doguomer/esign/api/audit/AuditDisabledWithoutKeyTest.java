package io.github.doguomer.esign.api.audit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** API anahtarı yoksa denetim kayıtları dışarı açılmaz. */
@SpringBootTest(properties = {"esign.offline=true"})
@AutoConfigureMockMvc
class AuditDisabledWithoutKeyTest {

    @Autowired MockMvc mvc;

    @Test
    void auditEndpointsAreForbidden() throws Exception {
        mvc.perform(get("/api/v1/audit")).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/audit/verify")).andExpect(status().isForbidden());
    }
}
