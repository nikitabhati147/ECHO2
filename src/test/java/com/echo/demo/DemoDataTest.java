package com.echo.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.echo.problem.ProblemRepository;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Has its own database, so the sample problems don't show up in other tests. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:echo-demo;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password="})
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "h2", "demo"})
class DemoDataTest {

    @Autowired DemoData demo;
    @Autowired ProblemRepository problems;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;

    @Test
    void addsSamplesOnceAndReplacesOldOnes() throws Exception {
        demo.refresh();
        demo.refresh();
        assertThat(problems.count()).isEqualTo(3);
        mvc.perform(get("/api/v1/problems")).andExpect(jsonPath("$.items[0].voiceCount").value(2));

        jdbc.update("UPDATE problems SET created_at = DATEADD('DAY', -2, created_at), status = 'CLOSED'");
        demo.refresh();
        assertThat(problems.count()).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM problems WHERE status = 'OPEN'", Integer.class))
                .isEqualTo(3);
    }

    @Test
    void servesThePageAndItsSettings() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Echo")));
        mvc.perform(get("/api/v1/config"))
                .andExpect(jsonPath("$.voiceThreshold").value(3))
                .andExpect(jsonPath("$.demo").value(true));
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/problems']").exists());
    }
}
